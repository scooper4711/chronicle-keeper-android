# Chronicle Keeper for Android. The JDK and the Android SDK are Homebrew's (openjdk@21, android-commandlinetools).
export JAVA_HOME ?= /opt/homebrew/opt/openjdk@21
export ANDROID_HOME ?= /opt/homebrew/share/android-commandlinetools

ADB := $(ANDROID_HOME)/platform-tools/adb
PACKAGE := io.github.scooper4711.chroniclekeeper

.PHONY: test check app install run clean

test: ## The unit tests of the record, the screens and the kit's skins, on this Mac (no emulator)
	./gradlew :record:test :screens:test :kit-skins:test

check: ## What CI runs: tests, coverage, Lint and a debug and a release build
	./gradlew :record:check :screens:check :kit-skins:test :device:lintDebug :app:lintDebug :app:assembleDebug \
		:app:assembleRelease

app: ## Build the debug APK
	./gradlew :app:assembleDebug

install: app ## Install it on the running emulator or the connected device
	$(ADB) install -r app/build/outputs/apk/debug/app-debug.apk

run: install ## Install and start it
	$(ADB) shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER \
		-n $(PACKAGE)/.MainActivity

clean:
	./gradlew clean
