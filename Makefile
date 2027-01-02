# Chronicle Keeper for Android. The JDK and the Android SDK are Homebrew's (openjdk@21, android-commandlinetools).
export JAVA_HOME ?= /opt/homebrew/opt/openjdk@21
export ANDROID_HOME ?= /opt/homebrew/share/android-commandlinetools

ADB := $(ANDROID_HOME)/platform-tools/adb
PACKAGE := io.github.scooper4711.chroniclekeeper

.PHONY: test check code-lines limits hooks census app install run clean

test: ## The unit tests of the record, the account, the screens, the kit's skins, the device and the app, on this Mac (no emulator)
	./gradlew :record:test :record-files:test :record-import:test :account:test :import-writer:test :screens:test :bundle:test :demiplane:test :kit-skins:test :kit-files:test :kit-accounts:test :kit-http:test :device:testDebugUnitTest :app:testDebugUnitTest

check: code-lines ## What CI runs: tests, coverage, code limits, Lint and a debug and a release build
	@# The v1 compose test rules recompose on a worker thread (#64); only the v2 ones may be used.
	@! grep -rn 'androidx.compose.ui.test.junit4.create' --include='*.kt' */src/androidTest \
		|| (echo 'Use androidx.compose.ui.test.junit4.v2 rules (#64)'; exit 1)
	./gradlew :adventures:check :record:check :record-files:check :record-import:check :account:check :import-writer:check :screens:check :bundle:check :demiplane:check :kit-skins:test :kit-files:test :kit-accounts:test :kit-http:test \
		:device:testDebugUnitTest :app:testDebugUnitTest :device:codeLimits :controls:codeLimits :ledger-ui:codeLimits :sheets-ui:codeLimits :sign-in:codeLimits :app:codeLimits :device:lintDebug :controls:lintDebug :ledger-ui:lintDebug :sheets-ui:lintDebug :sign-in:lintDebug \
		:app:lintDebug :app:assembleDebug :app:assembleRelease

# A new Gradle module goes into this list too, or nothing measures it.
code-lines: ## Each module's lines of code; fails when one is over 5,000 or its ceiling in code-lines.tsv
	ruby kit/scripts/code-lines.rb --ext kt --module adventures=adventures/src/main --module record=record/src/main --module record-files=record-files/src/main --module record-import=record-import/src/main --module account=account/src/main --module import-writer=import-writer/src/main --module screens=screens/src/main \
		--module device=device/src/main --module bundle=bundle/src/main --module demiplane=demiplane/src/main --module controls=controls/src/main --module ledger-ui=ledger-ui/src/main --module sheets-ui=sheets-ui/src/main --module sign-in=sign-in/src/main --module app=app/src/main

limits: ## The code limits (the Swift repos' SwiftLint limits) of every module, as the pre-commit hook runs them
	./gradlew --quiet codeLimits

hooks: ## Use the repo's git hooks (.githooks): before a commit with Kotlin in it, `make limits`
	git config core.hooksPath .githooks

census: ## What the port has of each Swift file of the Apple app, at the commit in PORTED_FROM
	scripts/port-census.sh

app: ## Build the debug APK
	./gradlew :app:assembleDebug

install: app ## Install it on the running emulator or the connected device
	$(ADB) install -r app/build/outputs/apk/debug/app-debug.apk

run: install ## Install and start it
	$(ADB) shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER \
		-n $(PACKAGE)/.MainActivity

clean:
	./gradlew clean
