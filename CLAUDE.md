This project is a Jetbrains extension using intelliJPlatform, written in Kotlin.

Business and core logic should be implemented in the `core` sub-project, while any IntelliJ Platform dependent code belongs in `com.codescene.jetbrains.platform`. Keep code in the platform project to a minimum.

Don't add comments to any code you add, however keep any existing comments you find.

All commands for building, testing, linting etc are maintained at the Makefile, a thin wrapper around the Babashka tasks in `bb.edn`. Use them instead of calling `./gradlew` directly. They print one line per step start and finish, a "still running" line every minute, and only the relevant errors on failure; that's normal. The full output of each step is written to `.logs/<step>.log` as it runs. Read it only when the printed summary isn't enough, and then only its tail or a grep, never the whole file.

Run `make` targets directly and never pipe them through `tail`, `head`, `grep` or similar. The output is already short. The Gradle daemon inherits stdout and keeps the pipe open after `make` exits, so the pipe never closes and the command hangs with no output until the timeout.

Use a 10 minute Bash timeout. Tasks stop themselves, with all their processes, after 9 minutes and print where they were. If a "still running" line shows the log size not growing for several minutes, check `tail -n 20` of the log rather than waiting. If a task needs longer, set `TIMEOUT_MINUTES` and run it in the background.

Gradle needs JDK 17-25 on `JAVA_HOME` (JDK 21 recommended); the build compiles with a JDK 21 toolchain that Gradle provisions if missing. If a task fails because of the JDK, export the `JAVA_HOME` it suggests and re-run.

When you deem it necessary, run `make iter` which runs the formatter, linters and tests that the current set of Git changes touches. `make iter-all` runs all of them.

If a linting issue is found, you must prioritize fixing it before resuming your previous intent.

This project uses the git4idea library. You can study its source at ~/intellij-community/plugins/git4idea . If that directory doesn't exist, git clone https://github.com/JetBrains/intellij-community and switch to tag idea/233.15619.7

The `codescene.devtools` dependency source is in ../codescene/devtools

The `codescene.extension:api` dependency source is in ../codescene-ide-protocol
