# Forquilla

Forquilla is a minimal Android tuner-style app that listens to your phone microphone and shows:
- The closest standard pitch class (A4 reference = 440 Hz)
- How many cents sharp or flat the input is

The app intentionally does not show octave.

## Installation (Android Studio)
1. Open this folder in Android Studio.
2. Let Gradle sync.
3. Run the `app` target on an Android device.
4. Grant microphone permission when prompted.

## Unit tests
- Unit tests for pitch mapping are in `app/src/test/java/com/forquilla/PitchMathTest.kt`.
- Run with:
  - `jenv exec env GRADLE_USER_HOME=.gradle-user ./gradlew :app:testDebugUnitTest`

## Git hook
- Install the pre-commit hook with:
  - `bash install-hooks.sh`
- The hook runs tests via `jenv` before each commit.

## Java and SDK setup
- This repo uses `jenv` with Java 17 (see `.java-version`).
- Android SDK root expected by this project: `/opt/homebrew/share/android-commandlinetools`.
- `local.properties` should contain:
  - `sdk.dir=/opt/homebrew/share/android-commandlinetools`
- `local.properties` is local-machine config and is intentionally git-ignored.

## Notes
- Best results come from steady monophonic tones and a quiet room.
- This project is intentionally simple and optimized for quick launch and direct feedback.
- Emulator microphone input can be unstable (lockups, silence, or fixed tones). Use a physical Android device for reliable pitch testing.

## Known limitations
- Monophonic input only (single dominant note at a time).
- Autocorrelation approach is intentionally simple and may wobble on noisy or highly harmonic signals.
- No octave display by design.
