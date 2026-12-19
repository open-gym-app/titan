"""Tests for the comment-length checker."""

import unittest

import check


def kdoc(*lines: str) -> str:
    return "/**\n" + "".join(f" * {line}\n" for line in lines) + " */\nclass A\n"


class OversizedTest(unittest.TestCase):
    def test_a_kdoc_at_the_limit_passes(self):
        self.assertEqual([], check.oversized(kdoc(*["text"] * check.LIMIT)))

    def test_a_kdoc_over_the_limit_is_reported_at_its_first_line(self):
        source = "package a\n\n" + kdoc(*["text"] * (check.LIMIT + 1))
        self.assertEqual([(3, check.LIMIT + 1)], check.oversized(source))

    def test_blank_lines_do_not_count(self):
        self.assertEqual([], check.oversized(kdoc(*["text", ""] * check.LIMIT)))

    def test_only_the_continuation_lines_of_a_tag_count(self):
        self.assertEqual([], check.oversized(kdoc(*["@param a text"] * 20)))
        self.assertEqual([(1, 20)], check.oversized(kdoc(*["@param a text", "more"] * 20)))

    def test_a_run_of_line_comments_is_one_block(self):
        self.assertEqual([(1, 9)], check.oversized("// text\n" * 9 + "val a = 1\n"))
        self.assertEqual([], check.oversized("// text\nval a = 1\n" * 9))

    def test_a_run_that_ends_the_file_is_checked(self):
        self.assertEqual([(1, 9)], check.oversized("// text\n" * 9))

    def test_a_block_comment_counts_text_on_its_delimiter_lines(self):
        self.assertEqual([(1, 9)], check.oversized("/* text\n" + "text\n" * 7 + "text */\n"))

    def test_code_after_a_comment_is_not_part_of_it(self):
        self.assertEqual([], check.oversized("/** text */\n" + "val a = 1\n" * 20))


class BaselineTest(unittest.TestCase):
    def test_reads_a_count_and_a_path_per_line(self):
        self.assertEqual({"a/B.kt": 2, "c d.kt": 1}, check.read_baseline("2 a/B.kt\n1 c d.kt\n"))


if __name__ == "__main__":
    unittest.main()
