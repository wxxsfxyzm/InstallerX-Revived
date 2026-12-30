import java.time.LocalDate
import java.time.format.DateTimeFormatter
import org.gradle.api.Project

object BuildConfig {
    const val COMPILE_SDK = 37
    const val COMPILE_SDK_MINOR = 2
    const val TARGET_SDK = 37
    const val MIN_SDK = 26
    const val JDK_VERSION = 25

    const val VERSION_CODE = 520
}

// Get git commit count safely, compatible with configuration cache
fun Project.getGitCommitCount(): Int = try {
    providers.exec {
        commandLine("git", "rev-list", "--count", "HEAD")
    }.standardOutput.asText.get().trim().toInt()
} catch (_: Exception) {
    BuildConfig.VERSION_CODE
}

// Get git commit hash safely, compatible with configuration cache
fun Project.getGitHash(): String = try {
    providers.exec {
        commandLine("git", "rev-parse", "--short=7", "HEAD")
    }.standardOutput.asText.get().trim()
} catch (_: Exception) {
    "unknown"
}

// Get the date of the latest commit directly formatted as yy.MM
fun Project.getGitDate(): String = try {
    providers.exec {
        commandLine("git", "log", "-1", "--format=%cd", "--date=format:%y.%m")
    }.standardOutput.asText.get().trim()
} catch (_: Exception) {
    // Fallback to current date if git command fails
    LocalDate.now().format(DateTimeFormatter.ofPattern("yy.MM"))
}

// Combine the manual version name or dynamic git date
fun Project.getBaseVersionName(): String {
    val manualVersionName = findProperty("VERSION_NAME") as String?
    return manualVersionName ?: getGitDate()
}

// Get the locale qualifiers of the module's values-* directories, plus English for the unqualified resources
fun Project.getTranslatedLocales(): Set<String> {
    val localeQualifier = Regex("[a-z]{2,3}(-r[A-Z]{2})?|b\\+[A-Za-z0-9+]+")
    return file("src/main/res").listFiles().orEmpty()
        .filter { it.isDirectory && it.name.startsWith("values-") }
        .map { it.name.removePrefix("values-") }
        .filter(localeQualifier::matches)
        .toSet() + "en"
}
