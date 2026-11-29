# ShadowStick Sword Combat and Round Intro

## Implemented

- Katana attacks now run through six variants: forward and backward horizontal cuts, upward and downward diagonal cuts, an overhead cut, and a two stage heavy cut.
- Neutral attacks advance the combo sequence. Up/down attack input selects diagonal variants. A 1.3 second combo window resets the sequence after a pause.
- The katana attack timer drives the animation and collision window. Collision uses the fighter pose hand as the blade anchor, each stage registers a hit at most once, and the heavy attack can intentionally contact in two separate stages.
- Confirmed katana hits apply damage, bleed, knockback, impact sparks, screen shake, and combo credit. Misses do not increase the katana combo count.
- Crouching with a katana presents a guard stance. The switch control now displays a katana mark, current weapon name, and a short pulse after switching.
- Versus and Arcade begin with a round announcement; Survival announces when each wave spawns. Training has no round announcement. The overlay pauses gameplay for 2.4 seconds and consumes gameplay control input while active.
- `SoundManager` can play optional authored `sounds/announcer/round_N.ogg` or `.mp3` files. No voice clips are present in this checkout, so the build does not synthesize or pretend to play announcer speech.

## Build and automated checks

Verified on 2026-11-10 with the project wrapper, its pinned Gradle 9.4.0 distribution, Android Studio's JDK 21, Android Gradle Plugin 8.9.3, and configured Android SDK (compile SDK 35):

- `:core:compileJava` — passed.
- `:android:assembleDebug` — passed; created `android/build/outputs/apk/debug/android-debug.apk`.
- `:core:test` — task passed. No test source files or test result XML files are present, so no unit test cases were executed.
- `:android:lint` — passed with 7 warnings and 0 errors. The report is `android/build/reports/lint-results-debug.html`; warnings include the redundant activity label and vector icon size/rasterization advisories.
- Gradle emitted the existing Java 8 source/target obsolescence warnings. No Gradle or Android Gradle Plugin versions were changed.

## Pixel emulator checks

Installed and launched the final debug APK on the existing `Pixel_10_Pro_XL` AVD (`emulator-5554`, Android API 37.1 / x86_64). The launcher activity came up. Captures from the actual emulator are in `screenshots/sword-round-system/`.

### Actually observed

- Main mode selection menu rendered.
- Versus displayed the `ROUND 1` / `FIGHT!` overlay.
- Training opened and displayed the katana weapon label and equipped sword.
- Switched to the katana, moved into range, and attacked the training dummy. The HUD reported `HITS: 1` and `TOTAL DMG: 15`; the dummy displayed a damage number.
- Survival mode opened, and Logcat recorded `Wave 1 started! Enemies: 1`.
- The app remained running during menu and training checks. App-filtered Logcat showed no `AndroidRuntime` fatal exception or `GameScreen` error during the observed launch and training interactions.
- Arcade mode opened, but its AI defeated the player before I captured its round overlay. The captured Arcade screen shows the resulting game-over state.

### Not verified in this session

- All six individual attack variants and the heavy move's two separate hit stages were not individually exercised on the emulator.
- Arcade's round overlay and Survival's wave overlay were not visually captured. Survival Wave 1 spawn was confirmed in Logcat, but the player was defeated before a useful overlay capture.
- A second Survival wave, full matches, long-term enemy behavior, rotation/resizing, pause/resume/restart, settings sliders, and exit behavior were not tested in this sword-combat pass.
- Audio playback was not validated. The project contains `hit.mp3`, `attack.wav`, `special.wav`, and `background.mp3`, but no round-announcer recording; expected announcer tracks can be added under `assets/sounds/announcer/`.

## Evidence captures

- [Main menu](screenshots/sword-round-system/menu.png)
- [Versus Round 1 intro](screenshots/sword-round-system/versus-round-intro.png)
- [Katana equipped in Training](screenshots/sword-round-system/training-katana-equipped.png)
- [Confirmed Training dummy hit](screenshots/sword-round-system/training-katana-hit.png)
- [Survival Wave 1 state](screenshots/sword-round-system/survival-wave-state.png)
- [Arcade run ended before intro capture](screenshots/sword-round-system/arcade-run-ended.png)

## Remaining issues

- Add authored announcer voice tracks if spoken round calls are required.
- The AI can end Versus, Arcade, or Survival runs quickly on the emulator, which limited visual checks of those modes beyond the Versus opening and Survival Wave 1 spawn.
- Expand the test suite with unit tests for combo reset, stage hit masks, and round announcement transitions; this project currently has no unit test sources.
