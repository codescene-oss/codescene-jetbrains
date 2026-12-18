# CodeScene - Code Analysis and Refactoring

<!-- Plugin description -->
[CodeScene](https://www.codescene.com) is the only code analysis tool with a **proven business impact**. 

## What is CodeScene for JetBrains? ##
It serves as a **safeguard** against introducing code changes that could negatively affect your business outcomes.

CodeScene promotes **healthy, maintainable code** by providing clear, actionable insights and guidance on how to improve your codebase.

By using CodeScene, developers can spend less time deciphering and refactoring code, and more time focusing on what truly matters: **solving problems and delivering value**.

## The CodeScene CodeHealth™ metric ##
CodeScene’s [CodeHealth™](https://codescene.io/docs/guides/technical/code-health.html) metric is the software industry’s only code-level metric with proven business impact, measured through fact-based, winning research. It’s a metric that you can trust. The extension analyses and scores your code as you type, and adds diagnostic items that highlights any [code smells](#code-smells).
CodeScene supports [most popular languages](https://codescene.io/docs/usage/language-support.html#supported-programming-languages).

## Safeguarding your code changes ##
Instant feedback is vital for maintaining high-quality code during development. By analyzing code as it’s written, developers may identify issues immediately. This interactive feedback loop encourages better coding habits, speeds up learning, and reduces the need for extensive rework later. 

Continuous feedback fosters a sense of flow and confidence, as you instantly can see the impact of your changes on overall code health. In short, interactive monitoring turns code quality from a delayed review process into a **continuous, integrated part of writing code**, ensuring long-term maintainability and faster, safer development.

The **Code Health Monitor** flags for drops in code health in real time and offers instant recommendations to keep your code maintainable.

> **_NOTE:_** _The Code Health Monitor is currently available to all users for a limited time period. However, this capability will become accessible only to CodeScene customers in future_.

## Overview of Available Features ##
| Feature | Description |
|---------|-------------|
| **Code Health Monitor*** | The Code Health Monitor continuously tracks changes in your code, highlighting any improvements or degradations you introduce. Each file displays both its previous and current Code Health score, along with a clear delta value showing the overall change. You can easily see the impact of your modifications at the file or function level, including the status of any associated Code Smells—whether you’ve introduced new ones or resolved existing issues. With this level of visibility, there’s no longer any excuse for allowing Code Health to decline in your codebase. |
| **Inline Code Smell detection** | Code smells often lead to issues such as increased technical debt, more bugs, and reduced overall quality of the software. You can find detailed information for each code smell by either clicking the corresponding inline action notation in the editor, by examining the diagnostics (squigglies, Code Vision or in the Problems view).|
| **Refactoring Guidance** | Our mission is to educate and raise awareness about Code Health and its impact on your efficiency as a developer. The CodeScene extension equips you with rich insights into Code Smells and provides clear, actionable guidance on how to address issues that may exist in your codebase. We include relevant examples that illustrate the essence of Code Smells, along with common patterns and practical solutions to help you write cleaner, more maintainable code. |
| **Fix with your AI assistant** | Hand a code smell or a Goal to your own AI assistant. **Send to chat** copies a prompt that names the file, the function, the code smells and CodeScene's guidance for them, and opens it in Air, GitHub Copilot Chat or JetBrains AI Assistant, ready for you to send. **Copy prompt to clipboard** copies the same prompt for any other assistant. See Fixing issues with your AI assistant. |
| **Problems View** | When a file is opened in the editor, it is instantly scanned for existing Code Health issues. All discovered issues are then listed as warnings in the IDE Problems View. This way you instantly get an overview of all opportunities a file has for improvements. |
| **Custom Code Health rules** | To customize the code analysis you can either use local [Code Comment Directives](https://codescene.io/docs/guides/technical/code-health.html#disable-local-smells-via-code-comment-directives) or create a `code-health-rules.json` file which applies to the entire project. |


## Configuration ##

You can add configuration files to the git repository to customize and control behavior in the Extension. They should be located in a `.codescene` folder, at the repository root. In addition, we also have a Settings page for personalized configuration of the extension.

### code-health-rules.json ###

Location: `.codescene/code-health-rules.json`

You can find more documentation on its content [here](https://codescene.io/docs/guides/technical/code-health.html#customize-the-code-health-rules-via-json)

### config.json ###

Location: `.codescene/config.json`

Example configuration:
```json
{
  "baseline_branch": "develop"
}
```
| Property | Type | Default | Description |
|----------|------|---------|-------------|
| **baseline_branch** | String | origin/HEAD (default branch) | The name of the branch that the Code Health Monitor should compare against when running its delta analysis. If no origin/HEAD or config present, it will look for the nearest merge-base among common shared branches (main, master, develop etc)

### Settings ###

Location: `Code Health Monitor` > `Extension Settings`

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| **Enable Review Code Vision** | Boolean | true | Enables/Disables showing Code Health Score and Code Smells in the active documents |
| **Auth Token** | String | - | CodeScene PAT token for authentication. |
| **AI Prompt: Show AI prompt buttons** | Boolean | true | Shows the **Send to chat** and **Copy prompt to clipboard** buttons. They need you to be signed in to CodeScene, or to have set an **Auth Token**. |
| **AI Prompt: Personal Instructions** | String | - | Your own instructions, added to every prompt from **Send to chat** and **Copy prompt to clipboard**. See Fixing issues with your AI assistant. |
| **AI Prompt: Send To Chat** | `auto`, `air`, `copilot`, `ai-assistant`, `clipboard` | `auto` | Where **Send to chat** sends the prompt: `auto` opens the first one installed of Air, GitHub Copilot Chat and JetBrains AI Assistant. `air`, `copilot` and `ai-assistant` always open that chat. `clipboard` always only copies the prompt. |
| **Statistics** | Boolean | true | Enable/Disable collecting anonymized telemetry for tracking usage and feature engagement. |

### Fixing issues with your AI assistant ###

When you are signed in to CodeScene, or have set an **Auth Token**, two buttons appear next to code smells in the Code Health Monitor, in the code smell documentation and on Goals:

- **Send to chat** opens Air, GitHub Copilot Chat or JetBrains AI Assistant with a prompt that names the file, the function, the code smells and CodeScene's guidance for them. The prompt is typed into the chat's input but not sent, so you can edit it first. If the input already has text in it, or the prompt can't be typed in, paste it from the clipboard instead. If no AI chat is available, the prompt is only copied.
- **Copy prompt to clipboard** only copies the prompt, for use with any other AI assistant.

To hide both buttons, turn off **AI Prompt: Show AI prompt buttons**.

**Send to chat** works with these AI chats in JetBrains IDEs:

| AI chat | Plugin | Where the prompt goes |
|---------|--------|-----------------------|
| **Air** | [Air](https://plugins.jetbrains.com/search?search=Air) by JetBrains | Air's prompt window opens with the prompt in it. Air works with several AI agents, so pick the agent there before you send. |
| **GitHub Copilot Chat** | [GitHub Copilot](https://plugins.jetbrains.com/plugin/17718-github-copilot) | The **GitHub Copilot Chat** tool window opens with the prompt in its input. |
| **JetBrains AI Assistant** | [JetBrains AI Assistant](https://plugins.jetbrains.com/plugin/22282-jetbrains-ai-assistant) | The **AI Assistant** tool window opens with the prompt in its input. |

With **AI Prompt: Send To Chat** set to `auto`, the first one installed is used, in the order of the table. If you have more than one installed, choose the one you use with `air`, `copilot` or `ai-assistant`. If you use an AI assistant with its own chat, such as Claude Code, set it to `clipboard`.

To add your own instructions to every prompt, use **AI Prompt: Personal Instructions**. For instructions everyone working in a repository should share, commit them to `.codescene/ai-prompt.md`; they are added before your personal instructions. Each is limited to 4000 characters, and neither replaces CodeScene's own instructions.

If the [CodeScene CodeHealth MCP server](https://github.com/codescene-oss/codescene-mcp-server) is installed, the prompt asks your AI assistant to use it to check the result.

### Debug logging ###

CodeScene follows Jetbrains internal configuration for Log level. Check with your IDE and version on how to set it

## Android Studio Support

To use the CodeScene plugin in Android Studio, you must enable JCEF (Java Chromium Embedded Framework). The plugin
relies on JCEF, but it is not bundled with the default IDE runtime. Follow these steps to enable JCEF and view
documentation: [Markdown Editor and Preview Not Working in Android Studio](https://stackoverflow.com/questions/69171807/markdown-editor-and-preview-not-working-in-android-studio).

## Rider Support

The plugin is expected to work with Rider, but the level of support has not been fully assessed. Some features may
function as intended, while others could have limitations. If you encounter any issues, please open a support ticket
[here](https://supporthub.codescene.com/kb-tickets/new).

_* Available time-limited for non CodeScene customers._

<!-- Plugin description end -->

## Table of contents

- [Getting started](#getting-started)
- [Documentation management](#documentation-management)
- [Project structure](#project-structure)
- [Predefined Run/Debug configurations](#predefined-rundebug-configurations)
- [Useful links](#useful-links)
- [License](#license)

## Getting started

### Clone the repository

Run the following command to clone the repository:

```bash
git clone git@github.com:empear-analytics/codescene-jetbrains.git
```

### Set JDK version to 21

After opening your project in *IntelliJ IDEA Community Edition* or *IntelliJ IDEA Ultimate*, the next step is to set the
proper SDK to Java in version `21` within the [Project Structure settings](https://www.jetbrains.com/help/idea/project-settings-and-structure.html).

For `make` and `./gradlew` from a terminal (Windows, macOS, or Linux), set `JAVA_HOME` to a JDK 17-25 install (JDK 21 recommended).
Gradle runs on that JVM and compiles with the build's `jvmToolchain(21)`, which Gradle provisions automatically when no
local JDK 21 is found.

Project Structure — SDK

### Build the project

To install dependencies and build the project, run the following Gradle command:

```bash
./gradlew build
```

You can also run the build task from the Gradle menu in your IDE.

### Make targets (requires Babashka)

The Makefile is a thin wrapper around the Babashka tasks in `bb.edn`, so `make iter` and `bb iter` do the same thing. [Babashka](https://babashka.org) must be installed first. Run `bb tasks` to list them all.

| Target                                  | Description                                        |
| --------------------------------------- | -------------------------------------------------- |
| `make iter`                             | Format, lint and test what the current Git changes touch |
| `make iter-all`                         | Run every `iter` check regardless of changes       |
| `make build`                            | Build the plugin                                   |
| `make test`                             | Run all tests                                      |
| `make format`                           | Format all Kotlin files with ktlint (both modules) |
| `make format-check`                     | Check format of all Kotlin files                   |
| `make install-cli`                      | Install CodeScene CLI (`cs`)                       |
| `make test-release [BUMP=patch|minor|major]` | Create a test-release tag from the latest published stable release |

The checks print one line when each step starts and finishes, a progress line every minute while a step runs, and only the relevant errors when a step fails. The full output of each step is written to `.logs/<step>.log` as it runs, so `tail -f` shows what a slow step is doing. A task is stopped, with all its processes, after 9 minutes; set `TIMEOUT_MINUTES` to change that, e.g. `make iter TIMEOUT_MINUTES=20`. Gradle steps check that `JAVA_HOME` is a JDK 17-25 before starting.

### Release commands

The release flow is tag-driven. A stable release is made by pushing an annotated `vX.Y.Z` tag on a `master` commit that has a green `Build` run; GitHub Actions then builds the plugin, creates the GitHub release with generated notes, publishes to JetBrains Marketplace and marks the release latest. Test releases are made with `make test-release`, which tags the current commit as a `vX.Y.Z-test.<sha>` prerelease based on the latest published stable release, without any commit or Marketplace publish.

See [Releasing CodeScene for JetBrains](.github/RELEASING.md) for the tagging rules, what the workflow does, release notes, recovery, and test-plugin installation.

### Run the plugin

#### Gradle configuration

The recommended method for plugin development involves using the [Gradle](https://gradle.org) setup with
the [gradle-intellij-plugin](https://github.com/JetBrains/gradle-intellij-plugin) installed.
The `gradle-intellij-plugin` makes it possible to run the IDE with the plugin and publish it to JetBrains Marketplace.

A project built using the IntelliJ Platform Plugin Template includes a Gradle configuration already set up. To run the
project, start the *Run Plugin* task:

Run/Debug configurations

> **Note**
>
> Make sure to always upgrade to the latest version of `gradle-intellij-plugin`.

Alternatively, you can run the following command:

```bash
./gradlew runIde
```

To debug against a local Rider install without touching your normal Rider profile, use the `runRiderIde` task and pass the IDE install directory (sandbox config stays under `build/idea-sandbox`). The project still compiles against IntelliJ Community; only the sandbox launch uses Rider.

```bash
./gradlew runRiderIde -PriderHome="C:/Program Files/JetBrains/JetBrains Rider 2026.1.1"
```

On Windows you can also use `make run-rider` (override `RIDER_HOME` if needed). Do not pass `-PriderHome` to `test` or `build`.

## IDE contract tests

The tests in `core` validate payloads against the CodeScene IDE contract (JSON Schemas and shared fixtures). The contract is resolved as `codescene.extension:api:<codeSceneExtensionAPIVersion>:contract@zip`, the artifact published next to the extension API jar, and unpacked to `core/build/cs-ide-contract` by the `unpackCliContract` task before `test` runs. A missing bundle fails the test run.

Before that protocol version is published, or to try a local protocol change:

1. In the `codescene-ide-protocol` checkout run `make install-local`, which installs the jar and the contract zip to `~/.m2` under the version `make` derives from the checkout's commit.
2. Set `codeSceneExtensionAPIVersion` in `gradle.properties` to that version.
3. Run Gradle with `-PuseMavenLocal` (or put `useMavenLocal=true` in `~/.gradle/gradle.properties`), which lists `mavenLocal()` first in the repositories. CI never sets it.

To use a bundle that is not published (for example `cli/target/cs-ide-contract` in the CLI checkout), set `CS_IDE_CONTRACT_BUNDLE` to an unpacked bundle directory or a bundle zip. It overrides the contract artifact; the protocol classes still come from `codeSceneExtensionAPIVersion`.

## Webview Framework (CWF) management

The Centralized Webviews Framework (CWF) used by the extension, which provides shared webview components across all supported IDEs, is maintained in a private repository.

To fetch the CWF version pinned in `cwf.version` (overridable with the `CWF_VERSION` environment variable), necessary for **local** development, run the following command:

```bash
./gradlew fetchCwf
```

**Note:** Access to the CWF repository requires appropriate permissions.

The CWF download must keep `webview-schema.json` and `message-schema.json` in `src/main/resources/cs-cwf`; `fetchCwf` fails if either is missing. The `core` tests validate the payloads sent to the webview and the messages received from it against these two files (`ContractWebviewTest`), and `core:test` runs `fetchCwf` first. To validate against a CWF build that is not released yet (for example `build/` in the `cs-webview` checkout after `npm run schema:generate`), set `CS_CWF_SCHEMA_DIR` to the directory holding the two files; it replaces the downloaded CWF for the test run only and skips the `fetchCwf` dependency.

## Feature Flags

This plugin supports simple feature flags that can be controlled at build time or when running the plugin in the IDE sandbox.
Feature flags allow you to enable or disable experimental functionality without modifying the source code.

### How feature flags work

Feature flags are defined in `src/main/resources/feature-flags.properties` using placeholders.

During the build, Gradle replaces these placeholders with actual values. This is done in the `processResources` task.

The generated file is packaged inside the plugin. At runtime, the plugin reads these values using the `RuntimeFlags` object.

### Using feature flags during development (runIde)

To test feature flags locally using the JetBrains Gradle plugin, pass the flags when launching the sandboxed IDE:

```bash
./gradlew runIde -PFEATURE_CWF_DEVMODE=true
```

### Using feature flags when building the plugin (buildPlugin)

Feature flags can also be set during the plugin build so that the resulting plugin artifact contains the desired configuration. For example:

```bash
./gradlew buildPlugin -PFEATURE_CWF_DEVMODE=false
```

If a property is not provided, it defaults to false.


| Flag name           | Description                                                                        |
| ------------------- | ---------------------------------------------------------------------------------- |
| FEATURE_CWF_DEVMODE | Allows easier debugging of CWF payloads, enables opening devtools in the webviews. |


## Project structure

The CodeScene project uses a multi-module architecture with a clear separation between core business logic and platform-specific code:

```
.
├── .github/                GitHub Actions workflows and Dependabot configuration files
├── .run/                   Predefined Run/Debug Configurations
├── build/                  Output build directory
├── core/                   Core module - platform-independent business logic
│   ├── src/main/kotlin/    Core production sources (contracts, models, services)
│   └── src/test/kotlin/    Core tests and test doubles
├── gradle
│   ├── wrapper/            Gradle Wrapper
│   └── libs.versions.toml  Gradle version catalog
├── src                     Platform module - IntelliJ Platform integration
│   ├── main
│   │   ├── kotlin/         Platform-specific Kotlin sources
│   │   └── resources/      Resources - plugin.xml, icons, messages, docs
│   └── test
│       ├── kotlin/         Platform-specific test sources
│       └── testData/       Test data used by tests
├── .gitignore              Git ignoring rules
├── build.gradle.kts        Gradle configuration
├── DECISIONLOG.md          Full decision history
├── gradle.properties       Gradle configuration properties
├── gradlew                 *nix Gradle Wrapper script
├── gradlew.bat             Windows Gradle Wrapper script
├── LICENSE                 License
├── README.md               README
└── settings.gradle.kts     Gradle project settings
```

### Architecture overview

- `**core/**` - Contains all platform-independent business logic, including:
  - `contracts/` - Interfaces for dependency inversion (services, caches, etc.)
  - `models/` - Data models, settings, and view data
  - `review/` - Code review and analysis orchestration
  - `delta/` - Delta analysis services
  - `handler/` - Message routing and action handling
  - `mapper/` - Data transformation logic
  - `util/` - Shared utilities
  - `testdoubles/` - In-memory implementations for testing
- `**src/**` - Contains IntelliJ Platform-specific code in `com.codescene.jetbrains.platform`:
  - IDE service implementations
  - Editor integrations (annotators, code vision, intentions)
  - UI components (settings, tool windows, webviews)
  - Platform-specific utilities

The plugin manifest is located at [plugin.xml](./src/main/resources/META-INF/plugin.xml).

## Predefined Run/Debug configurations

Within the default project structure, there is a `.run` directory provided containing predefined *Run/Debug
configurations* that expose corresponding Gradle tasks:


| Configuration name   | Description                                                                                                                                                                                                                           |
| -------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Run Plugin           | Runs `[:runIde](https://plugins.jetbrains.com/docs/intellij/tools-gradle-intellij-plugin.html#tasks-runide)` Gradle IntelliJ Plugin task. Use the *Debug* icon for plugin debugging.                                                  |
| Run Verifications    | Runs `[:runPluginVerifier](https://plugins.jetbrains.com/docs/intellij/tools-gradle-intellij-plugin.html#tasks-runpluginverifier)` Gradle IntelliJ Plugin task to check the plugin compatibility against the specified IntelliJ IDEs. |
| Run Tests            | Runs `[:test](https://docs.gradle.org/current/userguide/java_plugin.html#lifecycle_tasks)` Gradle task.                                                                                                                               |
| Run IDE for UI Tests | Runs [`:runIdeForUiTests`][gh:intellij-ui-test-robot] Gradle IntelliJ Plugin task to allow for running UI tests within the IntelliJ IDE running instance.                                                                             |


> **Note**
>
> You can find the logs from the running task in the `idea.log` tab.
>
> Run/Debug configuration logs

## Useful links

- [IntelliJ Platform SDK Plugin SDK](https://plugins.jetbrains.com/docs/intellij?from=IJPluginTemplate)
- [Gradle IntelliJ Plugin Documentation](https://plugins.jetbrains.com/docs/intellij/tools-gradle-intellij-plugin.html)
- [Kotlin UI DSL](https://plugins.jetbrains.com/docs/intellij/kotlin-ui-dsl-version-2.html?from=IJPluginTemplate)
- [IntelliJ SDK Code Samples](https://github.com/JetBrains/intellij-sdk-code-samples)
- [GitHub Actions](https://help.github.com/en/actions)

## License

See LICENSE file.