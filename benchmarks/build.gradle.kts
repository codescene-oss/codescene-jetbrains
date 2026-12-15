import org.gradle.api.file.DuplicatesStrategy

plugins {
    alias(libs.plugins.kotlin)
    alias(libs.plugins.jmh)
    alias(libs.plugins.ktlint)
}

group = rootProject.group
version = rootProject.version

kotlin {
    jvmToolchain(21)
}

val codeSceneExtensionAPIVersion = rootProject.providers.gradleProperty("codeSceneExtensionAPIVersion").get()
val codeSceneRepository = rootProject.providers.gradleProperty("codeSceneRepository").get()
val slf4jNopVersion = rootProject.providers.gradleProperty("slf4jNopVersion").get()

fun requiredEnv(name: String): String =
    System
        .getenv(name)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: throw GradleException("Missing required environment variable: $name")

fun optionalEnv(name: String): String? =
    System
        .getenv(name)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

fun requireGithubPackageCredentialsForDependencyResolution() {
    configurations.configureEach {
        incoming.beforeResolve {
            requiredEnv("GH_USERNAME")
            requiredEnv("GH_PACKAGE_TOKEN")
        }
    }
}

requireGithubPackageCredentialsForDependencyResolution()

repositories {
    if (providers.gradleProperty("useMavenLocal").isPresent) {
        mavenLocal()
    }
    mavenCentral()
    maven {
        url = uri(codeSceneRepository)
        credentials {
            username = optionalEnv("GH_USERNAME")
            password = optionalEnv("GH_PACKAGE_TOKEN")
        }
    }
}

val extensionApiJar: Configuration =
    configurations.create("extensionApiJar") {
        isCanBeConsumed = false
        isCanBeResolved = true
    }

dependencies {
    add("jmh", project(":core"))
    add("jmh", kotlin("stdlib"))
    add("jmh", "codescene.extension:api:$codeSceneExtensionAPIVersion")
    add("extensionApiJar", "codescene.extension:api:$codeSceneExtensionAPIVersion") {
        isTransitive = false
    }
    add("jmhRuntimeOnly", "org.slf4j:slf4j-nop:$slf4jNopVersion")
}

jmh {
    benchmarkMode = listOf("avgt")
    timeUnit = "ms"
    warmupIterations = 2
    iterations = 5
    fork = 1
    resultFormat = "JSON"
    resultsFile = project.file("${layout.buildDirectory.get().asFile}/reports/jmh/results.json")
    duplicateClassesStrategy = DuplicatesStrategy.WARN
    jvmArgs.add(
        extensionApiJar.elements.map { jars ->
            "-Dcodescene.extension.api.jar=${jars.single().asFile.absolutePath}"
        },
    )
}

val ktlintFailOnError =
    rootProject.providers
        .gradleProperty("ktlintFailOnError")
        .map(String::toBoolean)
        .orElse(false)

ktlint {
    ignoreFailures.set(ktlintFailOnError.map { failOnError -> !failOnError })
    version.set("1.8.0")
    android.set(false)
    outputToConsole.set(true)
    enableExperimentalRules.set(false)
    filter {
        exclude("**/generated/**")
        exclude("**/build/**")
    }
}
