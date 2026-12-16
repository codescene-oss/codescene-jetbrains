# CodeScene Plugin Decision Log

The purpose of this Decision Log is to document important decisions made during the development of the CodeScene 
plugin. It helps provide clarity and rationale for each decision, making it easier to understand why certain
choices were made and to review them later if needed. This log serves as a reference for current and future team
members, ensuring transparency and consistency throughout the project lifecycle.

---

## Table of Contents

1. [DEC-2024-09-12-001: Choose Kotlin for Plugin Development](#dec-2024-09-12-001-choose-kotlin-for-plugin-development)
2. [DEC-2024-09-12-002: Determine Supported Product Versions for the Plugin](#dec-2024-09-12-002-determine-supported-product-versions-for-the-plugin)
3. [DEC-2024-09-12-003: Choose JDK 17 for Plugin Development](#dec-2024-09-12-003-choose-jdk-17-for-plugin-development)
4. [DEC-2024-09-18-001: Update Supported Product Versions for the Plugin](#dec-2024-09-18-001-update-supported-product-versions-for-the-plugin)
5. [DEC-2024-10-04-001: Multiple CodeVision Providers for Distinct Code Smells](#dec-2024-10-04-001-multiple-codevision-providers-for-distinct-code-smells)
6. [DEC-2025-01-03-001: Code Smell Documentation Location Update](#dec-2025-01-03-001-code-smell-documentation-location-update)
7. [DEC-2026-10-13-001: Run analysis through cs-ide JSON-RPC child process](#dec-2026-10-13-001-run-analysis-through-cs-ide-json-rpc-child-process)
8. [DEC-2026-10-14-001: Let cs-ide own git watching and baselines](#dec-2026-10-14-001-let-cs-ide-own-git-watching-and-baselines)
9. [DEC-2026-10-14-002: Hash saved open files from disk for watch matching](#dec-2026-10-14-002-hash-saved-open-files-from-disk-for-watch-matching)
10. [DEC-2026-12-15-001: Target JDK 21 and Kotlin 2.2](#dec-2026-12-15-001-target-jdk-21-and-kotlin-22)

---

## DEC-2024-09-12-001: Choose Kotlin for Plugin Development

[Back to Top](#table-of-contents)

**Date**: 2024-09-12

**Decision Maker(s)**: Dzenan Granulo, Selma Copra

**Status**: Accepted

**Decision**:
The project will use Kotlin for developing the plugin.

**Context**:
We needed a language that is fully supported by JetBrains IDEs and provides modern features for plugin development.
Kotlin is known for its concise syntax and compatibility with existing Java code.

**Rationale**:
Kotlin was chosen because it is officially supported by JetBrains and provides better type safety and null-safety
features compared to Java. Although the Platform API was written in Java, Kotlin is fully interoperable with the API and
is preferred for its modern features. Many Platform features require Kotlin to function effectively, and understanding
Java is only necessary when reviewing the documentation or the API code.

**Consequences**:
This decision means the team will need to be proficient in Kotlin. It also aligns the project with modern practices and
JetBrains’ recommended approach.

**Alternatives Considered**:

- **Java**: While Java is a well-known option, it lacks some of the modern features that Kotlin provides, like
  coroutines.

**Related Decisions**:
None

---

## DEC-2024-09-12-002: Determine Supported Product Versions for the Plugin

[Back to Top](#table-of-contents)

> **_NOTE:_**  Decision overruled
> by: [DEC-2024-09-18-001: Update Supported Product Versions for the Plugin](#dec-2024-09-18-001-update-supported-product-versions-for-the-plugin).

**Date**: 2024-09-12

**Decision Maker(s)**: Dzenan Granulo, Selma Copra

**Status**: Overruled

**Decision**:
The plugin will support IntelliJ IDEA versions from the last four major releases: 2024.X, 2023.X, 2022.X, 2021.3 and
2021.2.

**Context**:
To provide a balanced support coverage while avoiding the need to release updates for every version of the JetBrains
IDE, it is essential to focus on the versions that are most widely used by the user base. Supporting a broader range of
versions can increase the plugin's accessibility but also requires more maintenance.

**Rationale**:
Statistics from August 2023 show that the majority of users are on the latest major release and the two previous major
releases. Supporting these versions will cover approximately 80% of the user base, addressing the needs of the vast
majority of users while maintaining a manageable maintenance workload. The statistics indicate:

- The latest version is used by roughly 50% of users.
- Supporting the latest major release and the two preceding releases will ensure broad compatibility without excessive
  support burden.

**Consequences**:
The plugin needs to be tested and maintained for compatibility with IntelliJ IDEA 2021.3, 2021.2, 2022.X, 2023.X, and
2024.X.

**Alternatives Considered**:

- **Supporting All Versions**: This approach would be more comprehensive but would increase maintenance efforts
  significantly.
- **Supporting Only the Latest Version**: This would reduce maintenance but might exclude a significant portion of
  users.

**Related Decisions**:
None

**Additional Resources**:

- [JetBrains Product Versions in Use Statistics](https://plugins.jetbrains.com/docs/marketplace/product-versions-in-use-statistics.html) [date of access: September 2024]

## DEC-2024-09-12-003: Choose JDK 17 for Plugin Development

[Back to Top](#table-of-contents)

**Date**: 2024-09-12

**Decision Maker(s)**: Dzenan Granulo, Selma Copra

**Status**: Superseded by [DEC-2026-12-15-001](#dec-2026-12-15-001-target-jdk-21-and-kotlin-22)

**Decision**:
The project will use JDK 17 for developing the plugin. The plugin will support IntelliJ IDEA versions from
2021.X to 2024.X.

**Context**:
We needed to select a JDK version that aligns with the JetBrains IDE versions that the plugin will support, ensuring
compatibility and future-proofing.

**Rationale**:
JDK 17 was chosen because it supports the range of JetBrains IDE versions from IntelliJ IDEA 2021.X to 2024.X. This
covers all the major releases we plan to support:

- **IntelliJ IDEA 2024.X**: Up to Java 22
- **IntelliJ IDEA 2023.X**: Up to Java 20
- **IntelliJ IDEA 2022.X**: Up to Java 18
- **IntelliJ IDEA 2021.X**: Up to Java 17 (excluding *IntelliJ IDEA 2021.1*)

JDK 17 is the lowest supported version among all these IDE versions and ensures compatibility with key features like
sealed types and always-strict floating-point semantics.

**Consequences**:
This decision means the project will use JDK 17 for development, which aligns with the needs of a wide user base and
future-proofs the plugin against upcoming IDE versions.

**Alternatives Considered**:
None

**Related Decisions**:

- [DEC-2024-09-12-002: Determine Supported Product Versions for the Plugin](#dec-2024-09-12-002-determine-supported-product-versions-for-the-plugin)

**Additional Resources**:

- [Supported Java versions and features](https://www.jetbrains.com/help/idea/supported-java-versions.html) [date of access: September 2024]

## DEC-2024-09-18-001: Update Supported Product Versions for the Plugin

[Back to Top](#table-of-contents)

> **_NOTE:_**  Decision overruled
> by: [## DEC-2024-12-23-001: Update Supported Product Versions for the Plugin](#dec-2024-12-23-001-update-supported-product-versions-for-the-plugin).

**Date**: 2024-09-18

**Decision Maker(s)**: Dzenan Granulo, Selma Copra

**Status**: Accepted

**Decision**:
The plugin will support IntelliJ IDEA versions from the last two major releases: 2024.X and 2023.X.

**Context**:
Refer to Context
of [DEC-2024-09-12-002: Determine Supported Product Versions for the Plugin](#dec-2024-09-12-002-determine-supported-product-versions-for-the-plugin).
The goal is to support the latest IntelliJ Platform SDK functionality, with respect to CodeScene's plugin functionality
requirements, which is not available in versions earlier than 2023.X, including 2022.2, 2022.1, 2021.3, and 2021.2.

**Rationale**:
Refer to Rationale
of [DEC-2024-09-12-002: Determine Supported Product Versions for the Plugin](#dec-2024-09-12-002-determine-supported-product-versions-for-the-plugin).

**Consequences**:
The plugin needs to be tested and maintained for compatibility with IntelliJ IDEA 2023.X, and 2024.X.

**Alternatives Considered**:
None

**Related Decisions**:

- [DEC-2024-09-12-002: Determine Supported Product Versions for the Plugin](#dec-2024-09-12-002-determine-supported-product-versions-for-the-plugin)

## DEC-2024-10-04-001: Multiple CodeVision Providers for Distinct Code Smells

[Back to Top](#table-of-contents)

**Date**: 2024-10-04

**Decision Maker(s)**: Selma Copra

**Status**: Accepted

**Decision**:
To display multiple distinct code vision elements above problematic methods, a separate code vision provider was created
for each code smell category.

**Context**:
It was necessary to display distinct code vision entries above methods with detected code smells. However, it’s not
possible to display multiple entries from the same provider within the same text range. As a result, a distinct provider
had to be added for each code smell.

**Rationale**:
Using distinct providers allows each code smell to have its own independent code vision entry displayed above a method,
which resolves the issue where only the last entry would show up when multiple code smells were present.

**Consequences**:
Each code smell now requires its own provider, which increases the number of providers but ensures full functionality of
code vision entries.

**Alternatives Considered**:
None. Other solutions were incompatible with displaying multiple code vision entries within the same range from the same
provider.

**Additional Resources**:

- For more information, please refer to the support ticket on the JetBrains
  forum: [Why CodeVision entry display only the last entry for a given line/provider?](https://intellij-support.jetbrains.com/hc/en-us/community/posts/17654953887762-Why-CodeVision-entry-display-only-the-last-entry-for-a-given-line-provider) [date of access: October 2024]

## DEC-2024-12-23-001: Update Supported Product Versions for the Plugin

[Back to Top](#table-of-contents)

**Date**: 2024-12-23

**Decision Maker(s)**: Dzenan Granulo, Selma Copra

**Status**: Accepted

**Decision**:
The plugin will support IntelliJ IDEA versions from the last two major releases: 2024.X and 2023.3.

**Context**:
Refer to Context
of [DEC-2024-09-18-001: Update Supported Product Versions for the Plugin](#dec-2024-09-18-001-update-supported-product-versions-for-the-plugin).
The goal is to support the latest IntelliJ Platform SDK functionality, with respect to CodeScene's plugin functionality
requirements, which is not available in versions earlier than 2023.3, including 2023.2, 2023.1, 2022.2, 2022.1, 2021.3, and 2021.2.

**Rationale**:
Refer to Rationale
of [DEC-2024-09-18-001: Update Supported Product Versions for the Plugin](#dec-2024-09-18-001-update-supported-product-versions-for-the-plugin).

**Consequences**:
The plugin needs to be tested and maintained for compatibility with IntelliJ IDEA 2023.3, and 2024.X.

**Alternatives Considered**:
None

**Related Decisions**:

- [DEC-2024-09-18-001: Update Supported Product Versions for the Plugin](#dec-2024-09-18-001-update-supported-product-versions-for-the-plugin)

## DEC-2025-01-03-001: Code Smell Documentation Location Update

[Back to Top](#table-of-contents)

**Date**: 2025-01-03

**Decision Maker(s)**: Dzenan Granulo, Selma Copra

**Status**: Accepted

**Decision**:
The code smell documentation is to be moved to a common place (IDE Protocol repository), to streamline updates between both VS Code and JetBrains extensions. 

**Context**:
Previously, there was only the Visual Studio Code extension, so the documentation files were kept within its repository. Redundancy is now present since the extension is being implemented across several IDEs, requiring the duplication of documentation assets across repositories. To address this, it was decided to store these documentation files in a centralized location: IDE Protocol repository.

**Rationale**:
- Avoid redundancy by maintaining a single source of truth for documentation.
- Simplify updates by reducing the need for manual synchronization between two repositories.
- Enable potential future public access to documentation for broader community use.

**Consequences**:
To run the extension locally, users will need to ensure the documentation is populated by executing the `./gradlew fetchDocs` command. This process requires appropriate permissions to access the IDE Protocol repository.

**Alternatives Considered**:
None

---

## DEC-2026-10-13-001: Run analysis through cs-ide JSON-RPC child process

[Back to Top](#table-of-contents)

**Date**: 2026-10-13

**Decision Maker(s)**: Martin Säfsten

**Status**: Accepted

**Decision**:
The plugin runs all extension API calls (review, delta, ACE preflight, functions to refactor, refactor, telemetry and
device id) in one long-lived `cs-ide server` child process per IDE, started from the bundled `codescene.extension:api`
jar on the IDE's own JBR with `-Xmx2g`, and talks to it with JSON-RPC 2.0 over stdio. There is no in-process fallback.

**Context**:
Calling `ExtensionAPI` in-process required switching the thread context classloader around every call to avoid ANTLR
version clashes and Clojure failing on IntelliJ's jar URL handling. Analysis also shared the IDE's heap, so a heavy or
failing analysis could affect the IDE itself. The VS Code extension already talks to the same `cs-ide` server, and later
phases move file watching and the review queue to the server.

**Rationale**:
A supervised child process removes the classloader workaround, isolates analysis memory and crashes from the IDE, and
uses the same protocol as the other IDE integrations. The supervisor starts the server lazily, restarts it with backoff
after a crash, and kills the process tree on shutdown. Protocol and process code lives in `core`; the platform module
only provides the launch environment and an application service.

**Consequences**:
- Each IDE runs one extra JVM. Calls pay IPC and serialization overhead, so benchmarks start a new
  `JetBrains Plugin - cs-ide RPC` series.
- The child gets the user's shell environment over the IDE environment, Git4Idea's git directory first on `PATH`, the
  IDE's static HTTP proxy as `HTTP(S)_PROXY`, and a trust store with the IDE's and the JDK's certificates.
- When the server cannot start, calls fail with `CsIdeUnavailableException`; ACE shows its error state.

**Alternatives Considered**:

- **Keep in-process `ExtensionAPI`**: Rejected; the classloader workaround is fragile and analysis shares the IDE heap.
- **Download a separate runtime or CLI binary**: Rejected; the IDE's JBR and the bundled jar are enough.
- **Feature flag with in-process fallback**: Rejected; two code paths to maintain for little benefit.

**Related Decisions**:
None

---

## DEC-2026-10-14-001: Let cs-ide own git watching and baselines

[Back to Top](#table-of-contents)

**Date**: 2026-10-14

**Decision Maker(s)**: Martin Säfsten

**Status**: Accepted

**Decision**:
The plugin no longer observes git, lists changed files, resolves baselines or caches baseline reviews. The `cs-ide`
server watches each git root, keeps the changed-file inventory and scores files against its own merge-base. The plugin
submits only editor buffers and prunes the monitor from the server's inventory.

**Context**:
Phase 3 ran the watch beside the 9 s poller until `WatchInventoryParityLiveTest` proved both produced the same files
on Linux, Windows and macOS. Two implementations of change detection and baseline resolution had to agree.

**Rationale**:
One implementation shared with the other IDE integrations; no git subprocesses from the plugin every 9 s; ignore, rules,
config and HEAD changes handled where the inventory lives.

**Consequences**:
Every untracked supported file is listed. Merge-base candidates follow the server (`baseline_branch`, `origin/HEAD`,
`origin/main`, `origin/master`, `main`, `master`); a repository whose main line is only `develop`, `trunk`, `dev` or
`development` without `origin/HEAD` falls back to HEAD with every tracked file in the inventory unless `baseline_branch`
is set. No reflog fallback. After a `.gitignore` or `.codescene/*.json` change, unsaved buffers keep their score until
their next edit. Files without an editor are reviewed only by the watch.

**Alternatives Considered**:

- **Keep the poller as a fallback**: Rejected; two sources of truth and the poller's git load.
- **Keep the plugin's merge-base order and send `baseline-revision`**: Rejected; diverges from the other IDEs; the
  server's `baseline_branch` covers custom main lines.

**Related Decisions**:
`DEC-2026-10-13-001`.

---

## DEC-2026-10-14-002: Hash saved open files from disk for watch matching

[Back to Top](#table-of-contents)

**Date**: 2026-10-14

**Decision Maker(s)**: Martin Säfsten

**Status**: Accepted

**Decision**:
When matching id-less watch results, use loaded `Document` UTF-8 text only if `FileDocumentManager.isDocumentUnsaved`
is true; otherwise hash the raw bytes read from disk.

**Context**:
`cs-ide` watch results carry git blob SHAs over disk bytes. Final smoke U3 showed valid results dropped for open files.
`WorkspaceWatchCoordinator` preferred any cached `Document` text. A saved buffer can lag an external write, and IntelliJ
normalizes line endings to LF while Windows files on disk often stay CRLF, so the cached text SHA disagrees with the
server.

**Rationale**:
Unsaved editor content is what the user is editing and must stay authoritative for buffer submissions. Saved buffers are
not a trustworthy view of disk; only unsaved state makes the in-memory text current for matching.

**Consequences**:
Open but saved files match watch results against disk like closed files. Unsaved buffers still win over bytes. External
edits to a file that stays open without dirty state are visible to matching as soon as disk bytes are read.

**Alternatives Considered**:

- **Always prefer loaded document text**: Rejected; stale LF text rejects valid disk hashes.
- **Refresh the document from VFS before hashing**: Rejected; extra platform I/O and still not the server's disk view.

**Related Decisions**:
`DEC-2026-10-13-001`, `DEC-2026-10-14-001`.

## DEC-2026-12-15-001: Target JDK 21 and Kotlin 2.2

[Back to Top](#table-of-contents)

**Date**: 2026-12-15

**Decision Maker(s)**: Martin Säfsten

**Status**: Accepted

**Decision**:
Compile with `jvmToolchain(21)` and Kotlin 2.2, with the Kotlin API version capped at 2.0. Build with Gradle 9 and the
IntelliJ Platform Gradle Plugin 2.20.

**Context**:
`pluginSinceBuild` is 243. JetBrains requires Java 21 for 2024.2 through 2026.1 and asks plugins to build against the
lowest supported platform. Kotlin 2.x is required for plugins supporting 2025.1 or later. The version catalog still
declared Kotlin 1.9.25 while the serialization plugin silently pulled the build up to 2.2.0. The IntelliJ Platform Gradle
Plugin requires Gradle 9 since its later 2.x releases.

**Rationale**:
Java 21 is the highest level every supported IDE runs; Java 25 would require dropping everything before 2026.2.
Declaring a single Kotlin version in the catalog removes the hidden override. 2024.3 bundles Kotlin stdlib 2.0.21, so the
API version is capped at 2.0 to avoid calling newer stdlib functions.

**Consequences**:
CI and local builds compile with JDK 21. Gradle itself still runs on JDK 17 or newer, and the foojay toolchain resolver
provisions JDK 21 when it is missing.

**Alternatives Considered**:

- **Stay on JDK 17**: Rejected; below the platform requirement for the lowest supported build.
- **JDK 25**: Rejected; only supported from 2026.2.

**Related Decisions**:

- [DEC-2024-09-12-003: Choose JDK 17 for Plugin Development](#dec-2024-09-12-003-choose-jdk-17-for-plugin-development)
