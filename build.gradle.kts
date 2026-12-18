import groovy.json.JsonSlurper
import java.net.HttpURLConnection
import java.net.URI
import java.util.zip.ZipInputStream
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.html.HtmlGenerator
import org.intellij.markdown.html.TrimmingInlineHolderProvider
import org.intellij.markdown.parser.LinkMap
import org.intellij.markdown.parser.MarkdownParser
import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType
import org.jetbrains.intellij.platform.gradle.TestFrameworkType
import org.jetbrains.intellij.platform.gradle.models.ProductRelease
import org.jetbrains.intellij.platform.gradle.tasks.PrepareSandboxTask
import org.jetbrains.intellij.platform.gradle.tasks.VerifyPluginTask

buildscript {
    repositories {
        mavenCentral()
    }
    dependencies {
        classpath(libs.markdown)
    }
}

plugins {
    alias(libs.plugins.kotlin) // Kotlin support
    alias(libs.plugins.intelliJPlatform) // IntelliJ Platform Gradle Plugin
    alias(libs.plugins.ktlint)
    jacoco
    alias(libs.plugins.kotlinSerialization)
}

group = providers.gradleProperty("pluginGroup").get()
val basePluginVersion = providers.gradleProperty("pluginVersion")
val effectivePluginVersion = providers.gradleProperty("releaseVersion").orElse(basePluginVersion)
version = effectivePluginVersion.get()

val codeSceneExtensionAPIVersion = providers.gradleProperty("codeSceneExtensionAPIVersion").get()
val codeSceneRepository = providers.gradleProperty("codeSceneRepository").get()
val mockkVersion = providers.gradleProperty("mockkVersion").get()
val kotlinxSerializationVersion = providers.gradleProperty("kotlinxSerializationVersion").get()
val slf4jNopVersion = providers.gradleProperty("slf4jNopVersion").get()
val kotlinxCoroutinesVersion = providers.gradleProperty("kotlinxCoroutinesVersion").get()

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

val cwfTokenEnvName =
    if (System.getenv("CI") == "true") {
        "CODESCENE_IDE_DOCS_AND_WEBVIEW_TOKEN"
    } else {
        "GH_PACKAGE_TOKEN"
    }

fun parseCwfVersion(
    text: String,
    source: String,
): String {
    val value = text.removePrefix("\uFEFF").trim()
    if (!Regex("v?[0-9]+\\.[0-9]+\\.[0-9]+").matches(value)) {
        throw GradleException(
            "Invalid CWF version '$value' from $source. Expected a version like 2.5.8 or v2.5.8.",
        )
    }
    return value.removePrefix("v")
}

fun resolveCwfVersion(pinFile: File): String {
    val fromEnv = optionalEnv("CWF_VERSION")?.removePrefix("\uFEFF")?.trim()?.takeIf { it.isNotEmpty() }
    if (fromEnv != null) {
        return parseCwfVersion(fromEnv, "CWF_VERSION")
    }
    if (!pinFile.isFile) {
        throw GradleException(
            "No CWF version configured: ${pinFile.name} not found at ${pinFile.absolutePath} " +
                "and CWF_VERSION is not set.",
        )
    }
    return parseCwfVersion(pinFile.readText(), pinFile.name)
}

class CodeSceneMarkdownFlavour : GFMFlavourDescriptor() {
    override fun createHtmlGeneratingProviders(
        linkMap: LinkMap,
        baseURI: URI?,
    ) = super.createHtmlGeneratingProviders(linkMap, baseURI) +
        mapOf(MarkdownElementTypes.MARKDOWN_FILE to TrimmingInlineHolderProvider())
}

fun markdownToHtml(input: String): String {
    val flavour = CodeSceneMarkdownFlavour()
    val lineBreak = "\\R".toRegex()
    val text = input.replace(lineBreak, "\n")
    val tree = MarkdownParser(flavour).buildMarkdownTreeFromString(text)
    return HtmlGenerator(text, tree, flavour, false).generateHtml().replace(lineBreak, "\n")
}

fun githubHttpFailure(
    step: String,
    code: Int,
): GradleException {
    val hint =
        if (code == 401 || code == 403) {
            " Check that the token has access to the empear-analytics/cs-webview repository."
        } else {
            ""
        }
    return GradleException("GitHub $step failed with HTTP $code.$hint")
}

requireGithubPackageCredentialsForDependencyResolution()

// Set the JVM language level used to build the project.
kotlin {
    jvmToolchain(21)
    compilerOptions {
        apiVersion.set(org.jetbrains.kotlin.gradle.dsl.KotlinVersion.KOTLIN_2_0)
        freeCompilerArgs.add("-Xjvm-default=all")
    }
}

// Configure project's dependencies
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

    // IntelliJ Platform Gradle Plugin Repositories Extension - read more: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-repositories-extension.html
    intellijPlatform {
        defaultRepositories()
    }
}

// Dependencies are managed with Gradle version catalog - read more: https://docs.gradle.org/current/userguide/platforms.html#sub:version-catalog
dependencies {
    implementation(project(":core"))
    implementation("codescene.extension:api:$codeSceneExtensionAPIVersion")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:$kotlinxSerializationVersion")

    testImplementation(libs.junit)
    testImplementation("io.mockk:mockk:$mockkVersion")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:$kotlinxCoroutinesVersion")

    // Provide a no-op SLF4J binding during tests to avoid "No binding found" errors.
    // Some libraries (e.g., MockK or IntelliJ SDK components) rely on SLF4J at runtime.
    testRuntimeOnly("org.slf4j:slf4j-nop:$slf4jNopVersion")

    // IntelliJ Platform Gradle Plugin Dependencies Extension - read more: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-dependencies-extension.html
    intellijPlatform {
        create(providers.gradleProperty("platformType"), providers.gradleProperty("platformVersion"))

        // Plugin Dependencies. Uses `platformBundledPlugins` property from the gradle.properties file for bundled IntelliJ Platform plugins.
        bundledPlugins(providers.gradleProperty("platformBundledPlugins").map { it.split(',') })

        // Plugin Dependencies. Uses `platformPlugins` property from the gradle.properties file for plugin from JetBrains Marketplace.
        plugins(providers.gradleProperty("platformPlugins").map { it.split(',') })

        pluginVerifier()
        zipSigner()
        testFramework(TestFrameworkType.Platform)
    }
}

// Configure IntelliJ Platform Gradle Plugin - read more: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-extension.html
intellijPlatform {
    pluginConfiguration {
        version = effectivePluginVersion

        // Extract the <!-- Plugin description --> section from README.md and provide for the plugin's manifest
        description =
            providers.fileContents(layout.projectDirectory.file("README.md")).asText.map {
                val start = "<!-- Plugin description -->"
                val end = "<!-- Plugin description end -->"

                with(it.lines()) {
                    if (!containsAll(listOf(start, end))) {
                        throw GradleException("Plugin description section not found in README.md:\n$start ... $end")
                    }
                    subList(indexOf(start) + 1, indexOf(end)).joinToString("\n").let(::markdownToHtml)
                }
            }

        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
            untilBuild = provider { null }
        }
    }

    signing {
        certificateChain = providers.environmentVariable("CERTIFICATE_CHAIN")
        privateKey = providers.environmentVariable("PRIVATE_KEY")
        password = providers.environmentVariable("PRIVATE_KEY_PASSWORD")
    }

    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN")
        // The pluginVersion is based on the SemVer (https://semver.org) and supports pre-release labels, like 2.1.7-custom-channel
        // Specify pre-release label to publish the plugin in a custom Release Channel automatically. Read more:
        // https://plugins.jetbrains.com/docs/intellij/deployment.html#specifying-a-release-channel
        channels =
            effectivePluginVersion
                .map { listOf(it.substringAfter('-', "").ifEmpty { "default" }) }
        hidden = true
    }

    pluginVerification {
        failureLevel.set(
            listOf(
                VerifyPluginTask.FailureLevel.COMPATIBILITY_PROBLEMS,
                VerifyPluginTask.FailureLevel.INTERNAL_API_USAGES,
            ),
        )
        ides {
            create(IntelliJPlatformType.IntellijIdeaCommunity, "2024.3.7") { useInstaller = true }
            create(IntelliJPlatformType.IntellijIdea, "2025.3.2") { useInstaller = true }
            create(IntelliJPlatformType.IntellijIdea, "2026.2.1") { useInstaller = true }
            latest {
                // 2026.1 and later
                sinceBuild = "261"
                types = listOf(IntelliJPlatformType.IntellijIdea)
                channels = listOf(ProductRelease.Channel.EAP)
            }
        }
    }
}

val ktlintFailOnError =
    providers
        .gradleProperty("ktlintFailOnError")
        .map(String::toBoolean)
        .orElse(false)

ktlint {
    // Keep default warning-only behavior unless explicitly overridden via -PktlintFailOnError=true.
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

tasks {
    wrapper {
        gradleVersion = providers.gradleProperty("gradleVersion").get()
    }

    runIde {
        classpath += sourceSets["main"].runtimeClasspath

        val devMode = project.properties["FEATURE_CWF_DEVMODE"]?.toString()?.toBoolean() ?: false

        systemProperty("FEATURE_CWF_DEVMODE", devMode)
    }

    withType<PrepareSandboxTask>().matching { !it.name.contains("Test") }.configureEach {
        val ownPlugin = pluginName
        preserve {
            include("**")
            exclude { it.relativePath.segments.firstOrNull() == ownPlugin.get() }
        }
    }

    register<JavaExec>("run") {
        mainClass.set("com.codescene.Main")
        classpath += sourceSets["main"].runtimeClasspath
    }

    buildPlugin {
        dependsOn("fetchCwf")
        dependsOn("processResources")
    }

    withType<Test>().configureEach {
        extensions.configure<org.gradle.testing.jacoco.plugins.JacocoTaskExtension> {
            isIncludeNoLocationClasses = true
            excludes = listOf("jdk.internal.*")
        }
    }

    jacocoTestReport {
        reports {
            xml.required.set(true)
        }
        val instrumentCodeTask = named("instrumentCode").get()
        classDirectories.setFrom(instrumentCodeTask.outputs.files)
    }

    jacocoTestCoverageVerification {
        classDirectories.setFrom(named("instrumentCode").get().outputs.files)
    }

    register<JacocoReport>("jacocoMergedReport") {
        dependsOn(test, ":core:test")

        val rootTestTask = test.get()
        val coreTestTask = project(":core").tasks.named<Test>("test").get()

        executionData(rootTestTask, coreTestTask)

        val instrumentCodeTask = named("instrumentCode").get()
        classDirectories.setFrom(
            instrumentCodeTask.outputs.files,
            project(":core").the<SourceSetContainer>()["main"].output,
        )
        sourceDirectories.setFrom(
            sourceSets["main"].allSource,
            project(":core").the<SourceSetContainer>()["main"].allSource,
        )

        reports {
            xml.required.set(true)
            html.required.set(true)
        }
    }
}

intellijPlatformTesting {
    runIde {
        register("runIdeForUiTests") {
            task {
                jvmArgumentProviders +=
                    CommandLineArgumentProvider {
                        listOf(
                            "-Drobot-server.port=8082",
                            "-Dide.mac.message.dialogs.as.sheets=false",
                            "-Djb.privacy.policy.text=<!--999.999-->",
                            "-Djb.consents.confirmation.enabled=false",
                        )
                    }
            }

            plugins {
                robotServerPlugin()
            }
        }

        register("runRiderIde") {
            val riderHome =
                providers.gradleProperty("riderHome").map { it.trim() }.orElse("")
            localPath =
                riderHome.map { path ->
                    if (path.isEmpty()) {
                        throw GradleException(
                            "riderHome is required for runRiderIde, for example " +
                                "-PriderHome=\"C:/Program Files/JetBrains/JetBrains Rider 2026.1.1\"",
                        )
                    }
                    file(path)
                }
            task {
                val devMode = project.properties["FEATURE_CWF_DEVMODE"]?.toString()?.toBoolean() ?: false
                systemProperty("FEATURE_CWF_DEVMODE", devMode)
            }
        }
    }
}

// Replace placeholders in feature-flags.properties with actual Gradle properties
// so that the plugin can read configured flags at runtime.
tasks.processResources {
    // Only use properties if explicitly set via -P flag, default to "false" otherwise
    val cwfDevmodeProperty = project.findProperty("FEATURE_CWF_DEVMODE")

    inputs.property("FEATURE_CWF_DEVMODE", cwfDevmodeProperty ?: "false")

    filesMatching("feature-flags.properties") {
        val featureCwfDevMode =
            cwfDevmodeProperty?.let { devMode ->
                devMode.toString().takeIf { it.isNotBlank() } ?: "false"
            } ?: "false"

        expand(
            "FEATURE_CWF_DEVMODE" to featureCwfDevMode,
        )
    }
}

val cwfSchemaFiles = listOf("webview-schema.json", "message-schema.json")

tasks.register("fetchCwf") {
    group = "codescene assets"
    description = "Get the CWF (webview) asset from the GitHub release pinned in cwf.version."

    val assetType = "cs-cwf"
    val user = "empear-analytics"
    val repo = "cs-webview"
    val pinFile = layout.projectDirectory.file("cwf.version").asFile
    val cwfDir = File("src/main/resources/cs-cwf")

    doLast {
        val version = resolveCwfVersion(pinFile)
        val stamp = File(cwfDir, ".cwf-version")
        val indexJs = File(cwfDir, "index.js")
        val schemasPresent = cwfSchemaFiles.all { File(cwfDir, it).isFile }
        if (stamp.isFile && stamp.readText().trim() == version && indexJs.isFile && schemasPresent) {
            logger.lifecycle("CWF $version already present, skipping download")
            return@doLast
        }
        val token = requiredEnv(cwfTokenEnvName)
        val apiUrl = "https://api.github.com/repos/$user/$repo/releases/tags/v$version"

        val releaseJson =
            run {
                val url = URI.create(apiUrl).toURL()
                val connection = url.openConnection() as HttpURLConnection
                connection.setRequestProperty("Authorization", "token $token")
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                val code = connection.responseCode
                if (code == 404) {
                    throw GradleException("CWF release tag v$version not found in $user/$repo.")
                }
                if (code !in 200..299) {
                    throw githubHttpFailure("release lookup", code)
                }
                connection.inputStream.reader().use { it.readText() }
            }

        val assetUrl = selectCwfAssetUrl(releaseJson, version)
        saveAsset("v$version", assetUrl, token, assetType)
        if (!indexJs.isFile) {
            throw GradleException("CWF $version is missing src/main/resources/cs-cwf/index.js after download.")
        }
        val missingSchemas = cwfSchemaFiles.filterNot { File(cwfDir, it).isFile }
        if (missingSchemas.isNotEmpty()) {
            throw GradleException(
                "CWF $version is missing $missingSchemas in src/main/resources/cs-cwf after download.",
            )
        }
        stamp.writeText("$version\n")
    }
}

tasks.register("verifyCwfImportantLinks") {
    group = "codescene assets"
    description = "Verify important external links in the generated CWF bundle."

    dependsOn("fetchCwf")

    doLast {
        val bundleFile = File("src/main/resources/cs-cwf/index.js")
        if (!bundleFile.isFile) {
            throw GradleException(
                "Expected generated CWF bundle at ${bundleFile.absolutePath}. " +
                    "Run fetchCwf before verifying CWF links.",
            )
        }

        val bundle = bundleFile.readText()
        val expectedLinks =
            listOf(
                "Documentation" to "https://codescene.io/docs",
                "Terms and Policies" to "https://codescene.com/policies",
                "AI Privacy Principles" to "https://codescene.com/product/ace/principles",
                "Contact CodeScene" to "https://codescene.com/company/contact-us",
                "Help Center" to "https://helpcenter.codescene.com/",
                "Report a Bug" to (
                    "https://forms.clickup.com/9015696197/f/" +
                        "8cp16u5-7955/P24KVTPFDHW9G36D17"
                ),
            )

        val objectPattern = Regex("""\{[^{}]{0,1500}}""")

        expectedLinks.forEach { (label, url) ->
            val labelPattern = Regex("""label\s*:\s*["']${Regex.escape(label)}["']""")
            val linkPattern = Regex("""link\s*:\s*["']${Regex.escape(url)}["']""")
            val hasMatchingObject =
                objectPattern.findAll(bundle).any { match ->
                    val item = match.value
                    labelPattern.containsMatchIn(item) && linkPattern.containsMatchIn(item)
                }

            if (!hasMatchingObject) {
                throw GradleException(
                    "Expected generated CWF bundle to contain important link " +
                        "[$label] -> [$url].",
                )
            }
        }
    }
}

tasks.named("buildPlugin") {
    dependsOn("verifyCwfImportantLinks")
}

@Suppress("UNCHECKED_CAST")
fun selectCwfAssetUrl(
    releaseJson: String,
    version: String,
): String {
    val release = JsonSlurper().parseText(releaseJson) as Map<String, Any>
    val assets = release["assets"] as? List<Map<String, Any>> ?: emptyList()
    val assetName = "cs-webview-v$version.zip"
    val asset =
        assets.find { it["name"] == assetName }
            ?: throw GradleException("Asset $assetName not found in CWF release v$version.")

    return asset["url"] as String
}

fun saveAsset(
    tag: String,
    assetUrl: String,
    token: String,
    assetType: String = "",
) {
    logger.lifecycle("Downloading '$assetType' assets for release: $tag")

    val resources = File("src/main/resources")
    val assetFolder = File(resources, assetType)
    val outputFile = File(assetFolder, "$tag.zip")

    if (assetFolder.exists()) {
        assetFolder.listFiles()?.forEach { it.deleteRecursively() }
        logger.debug("Deleted old asset files: ${assetFolder.absolutePath}")
    } else {
        assetFolder.mkdirs()
        logger.debug("Created asset folder: ${assetFolder.absolutePath}")
    }

    val url = URI.create(assetUrl).toURL()
    val assets =
        (url.openConnection() as HttpURLConnection).apply {
            setRequestProperty("Authorization", "token $token")
            setRequestProperty("Accept", "application/octet-stream")
            connect()
        }

    val code = assets.responseCode
    if (code !in 200..299) {
        throw githubHttpFailure("asset download", code)
    }

    outputFile.outputStream().use {
        assets.inputStream.use { input ->
            input.copyTo(it)
        }
    }

    logger.lifecycle("Download completed: ${outputFile.absolutePath}")

    unzip(outputFile, assetFolder)
}

fun unzip(
    zipFile: File,
    outputDir: File,
) {
    logger.info("Unzipping ${zipFile.name}...")

    ZipInputStream(zipFile.inputStream()).use { zis ->
        var entry = zis.nextEntry

        while (entry != null) {
            val relativePath =
                entry.name
                    .split("/")
                    .drop(1)
                    .joinToString("/")
                    .takeIf { it.isNotEmpty() }
                    ?: entry.name

            val outFile = File(outputDir, relativePath)
            val outDirCanonical = outputDir.canonicalPath
            val outCanonical = outFile.canonicalPath

            require(outCanonical == outDirCanonical || outCanonical.startsWith(outDirCanonical + File.separator)) {
                "Zip entry escapes target directory: ${entry.name}"
            }

            if (entry.isDirectory) {
                outFile.mkdirs()
            } else {
                outFile.parentFile.mkdirs()
                outFile.outputStream().use { fos -> zis.copyTo(fos) }
            }

            zis.closeEntry()
            entry = zis.nextEntry
        }
    }

    logger.info("Unzip completed to: ${outputDir.absolutePath}")

    if (zipFile.exists() && zipFile.delete()) {
        logger.debug("Cleaned up ZIP file: ${zipFile.absolutePath}")
    } else {
        logger.warn("Failed to delete ZIP file: ${zipFile.absolutePath}")
    }
}
