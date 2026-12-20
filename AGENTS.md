# Carrier Fury - AGENTS.md

Repo-specific contract for **Carrier Fury**. Workspace rules in [../AGENTS.md](../AGENTS.md) also apply.

## Identity
- **Package ID:** `com.happypuppy.carrierfury`
- **Stack:** libGDX (Kotlin, JVM 17); `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`; `sensorLandscape` (`ExtendViewport(960f, 540f)`, Y-up); zero `INTERNET` permission

## Architecture & Invariants
- `sim/`, `ui/CarrierTheme.kt`, and `ui/StartupSplashController.kt` MUST have zero `android.*` or `com.badlogic.gdx.*` imports so JVM unit tests execute deterministically.
- `render/`, `input/`, `audio/`, `ui/`, and `data/` (`GameRepository`) preserve zero-GC `render()` loops, cover-aspect backdrops, and full resource disposal in `dispose()`.
- Preserve core gameplay invariants: `ARCADE ASSIST` vs `CLASSIC AMIGA` flight modes, 3 ordnance types (Bombs, Rockets, Mark-13 Torpedo with altitude release rule), and 3 audio modes (`16-Bit Arcade`, `Amiga Classic`, `Off`, including `engine_prop_loop.wav`).

## Build & Verify
See [README.md](README.md) (`emulator-5564` for `Pixel_10`).

## Workflow & Agent Execution
Follow [../AGENTS.md](../AGENTS.md) for feature/bug workflows, icons-over-text controls, agent execution, and prompting; local CI/CD: `/Users/guy/dev/android/cicd/scripts/local-ci.sh`.
