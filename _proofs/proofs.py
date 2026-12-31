#!/usr/bin/env python3
"""Check the invariant index, the Lean proofs and the Kotlin checks.

    proofs.py refs                    the index, the references in the code and the files of each invariant
    proofs.py lean                    the Lean proofs (needs tools.sh)
    proofs.py kotlin [directory...]   the Kotlin checks, or those under the given directories
"""

from __future__ import annotations

import os
import re
import shutil
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from typing import NamedTuple
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
PROOFS = ROOT / "_proofs"
JVM_MODULE = "core/domain"
TARGET = re.compile(r"// proof:target (\S+)\n")
REFERENCE = re.compile(r"Proof: `([a-z0-9-]+/[a-z0-9-]+)`")
STRING = r'(?>"""[\s\S]*?"""+|"(?:\\.|[^"\\\n])*")'
ARGUMENTS = rf"\((?:{STRING}|[^()\"]|\((?:{STRING}|[^()\"])*\))*\)"
ANNOTATIONS = re.compile(rf"(?:\s*@[\w.:]+(?:{ARGUMENTS})?)*\s*")
UNFINISHED = re.compile(r"\b(?:sorry|axiom|native_decide)\b")


class Row(NamedTuple):
    """One line of an index: an invariant and a function it holds for."""

    reference: str
    proof: str
    file: str
    function: str


def rows() -> list[Row]:
    """Return every line of every index."""
    found = []
    for index in sorted(PROOFS.glob("[a-z]*/invariants.tsv")):
        for line in index.read_text().splitlines():
            if line and not line.startswith("#"):
                identifier, proof, file, function, _ = line.split("\t")
                found.append(Row(f"{index.parent.name}/{identifier}", proof, file, function))
    return found


def docs_of(source: str, function: str) -> list[str]:
    """Return the KDoc of every declaration of ``function`` in ``source``, empty for one without."""
    declaration = re.compile(rf"^[^\n/*]*\b(?:fun|val|var|class|object)\s(?:<[^>\n]*>\s)?[^\n(=:]*?\b{re.escape(function)}\b", re.MULTILINE)
    found = []
    for match in declaration.finditer(source):
        before = source[: match.start()]
        start, end = before.rfind("/**"), before.rfind("*/")
        attached = -1 < start < end and ANNOTATIONS.fullmatch(before, end + 2)
        found.append(before[start:end] if attached else "")
    return found


def check_refs() -> list[str]:
    """Return what the index, the code and the proof directories disagree on."""
    failures = []
    index = rows()
    for row in index:
        path = ROOT / row.file
        docs = docs_of(path.read_text(), row.function) if path.is_file() else []
        if not docs:
            failures.append(f"{row.reference}: {row.function} is not in {row.file}")
        elif not any(row.reference in REFERENCE.findall(doc) for doc in docs):
            failures.append(f"{row.reference}: the KDoc of {row.function} lacks Proof: `{row.reference}`")
        directory = PROOFS / row.reference
        document = {"lean": "Proof.lean", "written": "README.md"}.get(row.proof)
        if document is None:
            failures.append(f"{row.reference}: unknown proof {row.proof}")
        elif not (directory / document).is_file():
            failures.append(f"{row.reference}: no {document}")
        if not list(directory.glob("*Proof.kt")):
            failures.append(f"{row.reference}: no Kotlin check")

    known = {row.reference for row in index}
    for directory in PROOFS.glob("[a-z]*/*/"):
        reference = str(directory.relative_to(PROOFS))
        if reference not in known:
            failures.append(f"_proofs/{reference} has no index entry")
    for module in ("app", "core", "feature"):
        for file in (ROOT / module).glob("**/src/main/**/*.kt"):
            for reference in set(REFERENCE.findall(file.read_text())) - known:
                failures.append(f"{file.relative_to(ROOT)}: {reference} has no index entry")
    return failures


def check_lean() -> list[str]:
    """Return the Lean files that do not prove what they state."""
    lean = Path(os.environ.get("PROOF_TOOLS", PROOFS / ".tools")) / "lean/bin/lean"
    if not lean.is_file():
        sys.exit("missing Lean, run _proofs/tools.sh")

    def check(file: Path) -> str | None:
        run = subprocess.run([lean, "-DwarningAsError=true", file], capture_output=True, text=True, check=False)
        if run.returncode or UNFINISHED.search(file.read_text()):
            return f"{file.relative_to(ROOT)}: {run.stdout + run.stderr or 'unfinished proof'}"
        return None

    files = sorted(PROOFS.glob("[a-z]*/*/Proof.lean"))
    with ThreadPoolExecutor(max_workers=4) as pool:
        failures = [failure for failure in pool.map(check, files) if failure]
    print(f"{len(files) - len(failures)} of {len(files)} Lean proofs hold")
    return failures


def ran(module: str, task: str, name: str) -> bool:
    """Return whether the last ``task`` of ``module`` ran a test of the class ``name``."""
    reports = (ROOT / module / "build/test-results" / task).glob(f"TEST-*.{name}.xml")
    suites = [ElementTree.parse(report).getroot() for report in reports]
    return any(int(suite.get("tests", 0)) > int(suite.get("skipped", 0)) for suite in suites)


def check_kotlin(directories: list[str]) -> list[str]:
    """Run the Kotlin checks under ``directories`` in the module each one names."""
    selected = [Path(directory).resolve() for directory in directories] or [PROOFS]
    modules: dict[str, list[Path]] = {}
    for file in sorted(PROOFS.glob("[a-z]*/*/*Proof.kt")):
        source = file.read_text()
        target = TARGET.match(source)
        if target is None or not (ROOT / target[1]).is_dir():
            return [f"{file}: the first line must be // proof:target <module directory>"]
        if not re.search(rf"^(?:internal\s+)?class {re.escape(file.stem)}\b", source, re.MULTILINE):
            return [f"{file}: no class {file.stem}"]
        if any(file.is_relative_to(directory) for directory in selected):
            modules.setdefault(target[1], []).append(file)
    if not modules:
        return ["no checks found"]

    copies = [ROOT / module / "build/proof-checks" for module in modules]
    arguments = []
    checks = []
    try:
        for (module, files), copy in zip(modules.items(), copies):
            shutil.rmtree(copy, ignore_errors=True)
            copy.mkdir(parents=True)
            for file in files:
                destination = copy / file.relative_to(PROOFS)
                destination.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy(file, destination)
            task = "test" if module == JVM_MODULE else "testDebugUnitTest"
            arguments.append(f":{module.replace('/', ':')}:{task}")
            for file in files:
                arguments += ["--tests", f"*.{file.stem}"]
                checks.append((module, task, file.stem))
        command = [ROOT / "gradlew", "-I", PROOFS / "checks.init.gradle", *arguments]
        extra = os.environ.get("PROOF_GRADLE_ARGS", "").split()
        if subprocess.run([*command, *extra], cwd=ROOT, check=False).returncode:
            return ["Kotlin checks"]
        return [f"{module}: {name} ran no test" for module, task, name in checks if not ran(module, task, name)]
    finally:
        for copy in copies:
            shutil.rmtree(copy, ignore_errors=True)


def main(arguments: list[str]) -> int:
    """Run the check ``arguments`` names and return the exit code."""
    match arguments:
        case ["refs"]:
            failures = check_refs()
        case ["lean"]:
            failures = check_lean()
        case ["kotlin", *directories]:
            failures = check_kotlin(directories)
        case _:
            sys.exit(__doc__)
    for failure in failures:
        print(f"FAIL: {failure}", file=sys.stderr)
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
