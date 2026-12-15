# Gradle and make recipes need JDK 17-25 on JAVA_HOME; the build compiles with its own JDK 21 toolchain.
TASKS := iter iter-all build test format format-check class-size-mine test-release-script \
         benchmarks run-ide run-rider kill-ide logs rm-nul install-cli coverage-summary

.PHONY: $(TASKS) test-release

export RIDER_HOME TIMEOUT_MINUTES

$(TASKS):
	@bb $@

test-release:
	@bb test-release $(BUMP)
