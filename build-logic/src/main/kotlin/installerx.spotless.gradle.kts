import com.diffplug.gradle.spotless.FormatExtension
import com.diffplug.spotless.LineEnding
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

plugins {
    id("com.diffplug.spotless")
}

val versions = extensions.getByType<VersionCatalogsExtension>().named("libs")

// Spotless cannot load ktlint 2 yet (diffplug/spotless#3156), so the ktlint CLI runs
// in its own tasks, which are wired into spotlessCheck and spotlessApply below.
val ktlintCli = configurations.create("ktlintCli") {
    isCanBeConsumed = false
    isTransitive = false
}

dependencies {
    ktlintCli(variantOf(versions.findLibrary("ktlint-cli").get()) { classifier("all") })
    ktlintCli(versions.findLibrary("compose-ktlint-rules").get())
}

val kotlinSources = fileTree(rootDir) {
    include("**/src/**/*.kt")
    exclude("**/build/**", "**/generated/**")
}
val gradleScripts = fileTree(rootDir) {
    include("**/*.gradle.kts")
    exclude("**/build/**", "**/.gradle/**")
}
val ktlintMain = "io.github.ktlint.core.Main"
val ktlintConfig = rootProject.file(".editorconfig")
val ideHook = providers.gradleProperty("spotlessIdeHook").orNull

// The IDE hook formats the editor buffer through Spotless and never runs the ktlint tasks.
fun FormatExtension.ktlintForIdeHook() {
    val paths = ideHook ?: return
    val java = ProcessHandle.current().info().command().orElseThrow()
    val arguments = mutableListOf("-cp", ktlintCli.asPath, ktlintMain, "--format", "--stdin", "--log-level=none")
    if (',' in paths) {
        arguments.addAll(listOf("--editorconfig", ktlintConfig.path))
    } else {
        arguments.add("--stdin-path=${paths.trim()}")
    }
    nativeCmd("ktlint", java, arguments)
}

spotless {
    lineEndings = LineEnding.UNIX

    kotlin {
        target(kotlinSources)
        ktlintForIdeHook()
    }

    kotlinGradle {
        target(gradleScripts)
        ktlintForIdeHook()
    }
}

fun registerKtlintTask(name: String, format: Boolean) = tasks.register<JavaExec>(name) {
    classpath = ktlintCli
    mainClass.set(ktlintMain)
    val sources = kotlinSources + gradleScripts
    inputs.files(sources).skipWhenEmpty()
    inputs.file(ktlintConfig)
    args("--patterns-from-stdin")
    doFirst {
        (this as JavaExec).standardInput = sources.joinToString("\u0000") { it.absolutePath }.byteInputStream()
    }
    if (format) {
        args("--format")
    } else {
        val report = layout.buildDirectory.file("reports/ktlint/checkstyle.xml").get().asFile
        outputs.file(report)
        args("--reporter=plain", "--reporter=checkstyle,output=$report")
        mustRunAfter("ktlintFormat", "spotlessKotlinApply", "spotlessKotlinGradleApply")
    }
}

if (ideHook == null) {
    val ktlintFormat = registerKtlintTask("ktlintFormat", format = true)
    val ktlintCheck = registerKtlintTask("ktlintCheck", format = false)
    listOf("spotlessKotlin", "spotlessKotlinGradle").forEach { name ->
        tasks.named(name) { mustRunAfter(ktlintFormat) }
        tasks.named("${name}Apply") { dependsOn(ktlintFormat) }
        tasks.named("${name}Check") { dependsOn(ktlintCheck) }
    }
}
