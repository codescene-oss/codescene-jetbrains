TASKS := iter iter-all build test format format-check class-size-mine delta test-release-script \
         benchmarks run-ide kill-ide logs rm-nul install-cli coverage-summary

.PHONY: $(TASKS) test-release

export TIMEOUT_MINUTES

$(TASKS):
	@bb $@

test-release:
	@bb test-release $(BUMP)
