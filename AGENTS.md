# AGENTS.md

## Scope
These instructions apply to the whole repository.

## Project context
- This is a minimal Android pitch detector app written in Kotlin.
- Keep startup fast and UI simple.
- Pitch reference is A4 = 440 Hz.

## Coding guidelines
- Prefer straightforward, readable Kotlin over heavy abstraction.
- Keep dependencies minimal.
- Preserve the core UI contract:
  - Closest standard pitch name
  - Cents sharp/flat
- Octave display is intentionally omitted.

## Validation
- Ensure microphone permission flow remains intact.
- Ensure app continues to run on-device with real microphone input.
