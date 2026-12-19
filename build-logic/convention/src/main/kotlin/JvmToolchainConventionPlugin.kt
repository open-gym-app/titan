import com.titan.buildlogic.catalogVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaToolchainService
import org.gradle.jvm.toolchain.JavaToolchainSpec
import org.gradle.jvm.toolchain.JvmVendorSpec
import org.gradle.kotlin.dsl.findByType
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension

/** `titan.jvm.toolchain` — the JDK a module's Kotlin and Java compile with. */
class JvmToolchainConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            val kotlin =
                checkNotNull(extensions.findByType<KotlinProjectExtension>()) {
                    "$path applies titan.jvm.toolchain before its Kotlin or Android plugin; list it after them"
                }
            kotlin.jvmToolchain { titanJdk(target) }

            val toolchains = extensions.getByType<JavaToolchainService>()
            tasks.withType<JavaCompile>().configureEach {
                javaCompiler.set(toolchains.compilerFor { titanJdk(target) })
            }
        }
}

/** The JDK every module compiles against: `jdk` from `jdkVendor`, both in the version catalog. */
private fun JavaToolchainSpec.titanJdk(project: Project) {
    languageVersion.set(JavaLanguageVersion.of(project.catalogVersion("jdk")))
    vendor.set(jvmVendor(project.catalogVersion("jdkVendor")))
}

/** The `JvmVendorSpec` constant called [name], or a configuration failure that names it. */
private fun jvmVendor(name: String): JvmVendorSpec =
    runCatching { JvmVendorSpec::class.java.getField(name).get(null) as JvmVendorSpec }.getOrElse {
        throw IllegalStateException(
            "jdkVendor = \"$name\" in gradle/libs.versions.toml is not a JvmVendorSpec constant",
            it,
        )
    }
