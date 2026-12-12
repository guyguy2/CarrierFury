# Carrier Fury

16-bit libGDX (Kotlin) spiritual successor to *Wings of Fury* (1987 Apple II, 1989-1990 Amiga, MS-DOS PC, and GBC), featuring carrier-based F6F Hellhawk sorties from **CV-9 *USS Dauntless***, selectable **`ARCADE ASSIST`** and **`CLASSIC AMIGA`** flight modes, custom 16-bit Pacific pixel art, and synthesized Amiga/arcade audio.

## Screenshots (`Pixel_10` / Android 16 KB)

| Title & Mode Select | Hangar Ordnance Deck | Carrier Deck Takeoff |
|---|---|---|
| ![Title Mode Select](screenshots/01_title_mode_select.png) | ![Hangar Ordnance Deck](screenshots/02_hangar_loadout.png) | ![Carrier Deck Takeoff](screenshots/03_carrier_takeoff.png) |

| Island Combat & Bomb-Sight | Pause Modal | Settings & Audio Modes | About |
|---|---|---|---|
| ![Combat Action](screenshots/04_combat_action.png) | ![Pause Modal](screenshots/05_pause_modal.png) | ![Settings Screen](screenshots/06_settings_screen.png) | ![About Screen](screenshots/07_about_screen.png) |

## Features & Classic Heritage

- **Two Flight Modes (`ARCADE ASSIST` vs `CLASSIC AMIGA`):**
  - `ARCADE ASSIST` (Recommended Default): Green/amber LSO glide-slope chevrons, dotted ballistic bomb-sight pip, gentler stall recovery, and forgiving full-deck arresting-wire tolerances.
  - `CLASSIC AMIGA`: Stricter arresting-wire landing zone and speed/pitch tolerances, no bomb-sight pip, sharp nose-drop stalls, `+20%` fuel burn, and an independent persisted Classic high score.
  - Landing gear is automatic in both flight modes: gear retracts after carrier climbout/departure and extends automatically on carrier approach.
- **Aero-Arcade Flight & Mid-Air `FLIP`:** Climb/dive energy physics (`V_MIN = 70 u/s` to `V_MAX = 310 u/s`), `0.38 s` mid-air `FLIP` turnaround for back-and-forth dogfights, and cloud concealment (`y = 430..480`) that halves enemy AA/flak accuracy.
- **Hangar Loadout & Specialized Ordnance:** Land back on *USS Dauntless* to refill Fuel (`100%`), Oil (`100%`), Hull (`100%`), and Machine Guns (`600 rds`), then select **`15x 100-lb Bombs`**, **`8x 5-inch Rockets`** (armor-piercing against Concrete Bunkers & Heavy Flak), or **`1x Mark-13 Torpedo`** (requires low-altitude level release at `<= 155` alt or shatters on water).
- **Fuel, Oil Pressure & Carrier Defense:** Enemy hits cause oil leaks and smoke trails leading to engine seizure if left unrepaired. Intercept incoming **Kate Torpedo Bombers** (or strafe their live torpedoes in the water) before 3 hits sink *USS Dauntless*.
- **7 Naval Ranks + Tour 2+ Veteran Loop:** Advance from **Midshipman** through **Captain** across Dawn, Sunset, Monsoon Storm, and Night Raid theaters, unlocking white-flag garrison routs upon clearing each island (`+1,500` bonus) and Tour 2+ veteran scaling.
- **Dual Audio Modes (`16-Bit Arcade` / `Amiga Classic` / `Off`):** 24 peak-normalized (`-0.7 dB`) `.wav` SFX (including throttle-modulated `engine_prop_loop.wav` and `carrier_klaxon.wav`) and 4 peak-normalized (`-6.0 dB`) `.wav` music tracks. `Amiga Classic` plays Title and Hangar music while keeping active sortie flight SFX-only.

## Controls

- **Touch (Landscape, Pointer-Isolated):**
  - Left Flight Stick: Vertical axis controls pitch (`Invert Pitch` option in Settings); horizontal axis adjusts throttle.
  - `FLIP`: `0.38 s` mid-air direction reversal.
  - `MG`: Hold for continuous .50-cal machine-gun fire.
  - `ORD`: Tap to drop/fire selected Bomb, Rocket, or Torpedo.
- **Hardware Keyboard:** `W/S` or `Up/Down` pitch, `A/D` or `Left/Right` throttle, `F` / `Shift` flip, `Space` / `Z` machine guns, `X` / `Enter` ordnance, `P` / `Esc` / `Back` pause/resume.

## Project Structure

```text
carrier-fury/
├── scripts/
│   ├── generate_art.py        # 16-bit Amiga pixel-art backdrop & sprite generator
│   ├── process_sprites.py     # BFS alpha-cut, despill, resize & contact-sheet QA
│   └── generate_sfx.py        # 24 SFX (-0.7 dB) + 4 music tracks (-6.0 dB)
└── app/src/
    ├── main/java/com/happypuppy/carrierfury/
    │   ├── AndroidLauncher.kt
    │   ├── CarrierFuryGdxGame.kt
    │   ├── sim/               # 100% pure Kotlin (zero android/gdx imports)
    │   ├── render/            # SortieSprites, OceanAndSkyRenderer, SortieRenderer
    │   ├── input/             # Pointer-isolated SortieInputController
    │   ├── audio/             # Cooldown SFX, prop loop & 3-mode music controller
    │   ├── ui/                # Option A HUD + Tactical Radar & all modals
    │   └── data/              # Corruption-safe GameRepository
    └── test/java/com/happypuppy/carrierfury/sim/ # Deterministic JVM tests
```

## Build & Verification

```bash
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

- **16 KB ELF Page Alignment:** Verified (`align 2**14`) on both `lib/arm64-v8a/libgdx.so` and `lib/x86_64/libgdx.so` inside `app/build/outputs/apk/release/app-release.apk`.
- **Privacy & Permissions:** 100% offline-first with zero `INTERNET` permission, zero ads, and zero analytics.

## License

Licensed under the [MIT](LICENSE) License.
