# Carrier Fury - 16-Bit Wings of Fury Spiritual Successor Design & Implementation Plan

## 1. Wings of Fury Research Summary (1987 Apple II, 1989-1990 Amiga, MS-DOS PC & GBC Heritage)

### 1.1 1987 Apple II Original (Steve Waldo / Broderbund)
*Wings of Fury*, designed and programmed by Steve Waldo and published by Broderbund in 1987 for the Apple II, is a landmark side-scrolling Pacific War action-arcade flight game. Rather than treating the player aircraft as a weightless cursor in an infinite horizontal shooter, it fused arcade strafing and bombing with genuine carrier aviation physics and tactical resource management:
- **Home Base & Theater Loop:** Operating an F6F Hellcat from the aircraft carrier *USS Wasp*, the player launches into a horizontally scrolling Pacific theater dotted with fortified islands and Japanese naval task forces, then flies back to the carrier to refuel, rearm, and repair between sorties.
- **Weight, Momentum, Fuel & Oil Pressure:** Aircraft speed, climb drag, dive acceleration, and stall behavior respond directly to pitch and throttle. Enemy fire damages oil pressure, trailing smoke and threatening engine seizure unless the player limps back to the deck in time.
- **Mid-Air Turnaround Flip & Dual-Role Combat:** Players can invert/flip direction mid-flight to engage enemy Zero interceptors in back-and-forth dogfights, use cloud cover to break anti-aircraft tracking, and swoop low over islands or waves.
- **Specialized Ordnance Selection:** Each hangar turnaround lets the pilot pick one heavy payload alongside wing machine guns:
  - **100-lb Bombs:** Ballistic gravity drops ideal for flattening barracks, pillboxes, gun nests, and softening ship decks.
  - **5-inch Rockets:** High-velocity forward armor-piercers suited to reinforced bunkers and heavy AA batteries.
  - **Naval Torpedo:** Requires a risky low-altitude, level wave-skimming drop at safe distance to run straight into destroyer, cruiser, battleship, and enemy carrier hulls.
- **Carrier Takeoff, Arresting-Wire Landing & Carrier Defense:** Accelerating off the short flight deck and trapping back aboard without crashing into the island superstructure or undershooting into the sea became the series' signature thrill. Meanwhile, enemy torpedo bombers periodically launch raids toward the *USS Wasp*, flashing a warning cue that forces the player to race home and intercept either the bomber or its torpedo in the water.
- **Seven Naval Ranks & Island Neutralization:** Campaign missions climb across seven ranks (`Midshipman`, `Ensign`, `Lt. Junior Grade`, `Lieutenant`, `Lt. Commander`, `Commander`, `Captain`), requiring complete neutralization of island structures, flak batteries, roaming defenders, and offshore fleets.

### 1.2 1989-1990 Amiga, MS-DOS PC & Game Boy Color Editions
Unlimited Software's Commodore Amiga conversion (1989-1990, earning ~83-84% scores in *Amiga Format* and *CU Amiga*) elevated Waldo's Apple II blueprint into a 16-bit showcase, followed by MS-DOS PC (1990) and Game Boy Color (1999) ports:
- **16-Bit Pacific Presentation & Amiga Paula Audio:** The Amiga version introduced richly shaded tropical islands, turquoise ocean waves, dramatic multi-frame explosions, and digitized Paula-chip radial engine roars, machine-gun bursts, flak thuds, and klaxon alarms that turned every low-level strafing run into sensory theater.
- **Historical Friction Points to Modernize:** Contemporary reviews and retro players consistently flagged three rough edges across early ports:
  1. **Punishing Deck-Trap Pixel Margins:** Unforgiving carrier landing tolerances and sudden stall drops caused frequent instant losses even when aligned well.
  2. **DOS Timing & Keyboard Ergonomics:** Unthrottled CPU loops on PC and multi-key keyboard combos for landing gear, turnaround flips, and ordnance selection made dogfights awkward.
  3. **Limited Situational Awareness:** Without a clear tactical radar strip, distant torpedo-bomber raids or stray remaining island targets were easy to miss.

### 1.3 How Carrier Fury Honors All Classic Editions
**Carrier Fury** preserves the authentic soul, tactical loadout choices, fuel/oil stakes, and carrier landing tension of the 1987 Apple II and 1990 Amiga classics while translating them into crisp 16-bit art and effortless landscape touch controls:
1. **Two Selectable Flight Modes on the Title Screen:**
   - **`ARCADE ASSIST` (Recommended Default):** Includes automatic landing gear deployment near the carrier, green LSO glide-slope chevrons on final approach, a dotted ballistic bomb-sight pip, gentler stall recovery, and slightly wider arresting-wire tolerances.
   - **`CLASSIC AMIGA`:** Honors the hardcore 1990 Amiga ruleset with manual `GEAR` toggling, tighter deck-trap speed/sink/pitch envelope, sharper stall nose-drop, stricter fuel/oil burn, and its own separate persisted Classic High Score.
2. **Dual Audio Modes (`16-Bit Arcade` vs `Amiga Classic` vs `Off`):** Defaults to **16-Bit Arcade** (full title, hangar, and sortie music plus punchy SFX), with an **Amiga Classic** mode in Settings that plays Title and Hangar themes while switching active flight exclusively to radial engine, machine gun, flak, klaxon, and explosion SFX just like the 1990 Amiga Paula mix.
3. **Tactical Horizontal Radar Strip & Play-Safe (`E10+`) Presentation:** A compact radar bar inside the top HUD tracks the *USS Dauntless*, un-cleared islands, enemy ships, and incoming Kate torpedo raiders, while garrison infantry react to strafing/destruction with crisp 16-bit cartoon smoke-KO and white-flag surrender/rout animations suitable for Google Play (`E10+`).

---

## 2. Project Identity, Recommended Decisions & Toolchain

- **Title:** Carrier Fury
- **Repository Directory:** `/Users/guy/dev/android/games/carrier-fury/`
- **Package ID:** `com.happypuppy.carrierfury`
- **Engine & Language:** libGDX `1.14.2` (Kotlin, JVM `17` target)
- **Recommended Design & UX Decisions:**
  1. **Play-Safe Original IP Naming:** Uses `Carrier Fury`, home carrier **CV-9 *USS Dauntless***, player **F6F Hellhawk** fighter-bomber, **Crimson Zero**, **Val Dive-Bomber**, and **Kate Torpedo Bomber** without infringing Broderbund trademarks.
  2. **16-Bit Amiga / SNES Pacific Pixel Art:** Custom cohesive sprites generated on flat `#FF00FF` magenta and alpha-cut via `scripts/process_sprites.py`, paired with 4 widescreen ocean/sky horizon backdrops, layered parallax cloud decks, and animated ocean waves.
  3. **Landscape Dual-Thumb Flight Controls (`sensorLandscape`):** Left flight stick (`pitch` + `throttle`) paired with a dedicated `FLIP` turnaround button and right-side `MG`, `ORD` (icon + remaining count), and `GEAR` buttons, all pointer-isolated with `>= 48` unit touch targets plus full hardware keyboard bindings.
  4. **Audio Experience:** Peak-normalized `22050 Hz` 16-bit mono PCM `.wav` assets (`24` SFX at `-0.7 dB` peak, `4` music tracks at `-6.0 dB` peak) with `16-Bit Arcade`, `Amiga Classic`, and `Off` music modes plus throttle-linked propeller loop pitch shifting.
  5. **Flight & Difficulty Modes:** `ARCADE ASSIST` (default) and `CLASSIC AMIGA` selectable directly on the Title Launch card with separate persisted high scores and rank progress.
- **Build & Google Play Compliance:**
  - Gradle `9.9.2`, Android Gradle Plugin `9.5.2` (built-in Kotlin; do not apply `org.jetbrains.kotlin.android`), Gradle daemon pinned to JDK 21 via `gradle/gradle-daemon-jvm.properties`, and test tasks configured with Java 21 toolchain.
  - `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36` (enforced via `androidComponents` release variant policy gate).
  - `abiFilters += listOf("arm64-v8a", "x86_64")`.
  - Extract `natives-arm64-v8a` and `natives-x86_64` `.so` files into git-ignored `app/src/main/jniLibs/` via `:app:copyAndroidNatives`, with `packaging.jniLibs.useLegacyPackaging = false` for 16 KB ELF page alignment.
  - Release build: `isMinifyEnabled = true`, `isShrinkResources = true`, explicit `app/proguard-rules.pro` keeping `com.badlogic.gdx.**` and native methods, `ndk.debugSymbolLevel = "SYMBOL_TABLE"`.
  - Zero `INTERNET` permission in `AndroidManifest.xml` (100% offline-first, no ads, no analytics, no telemetry).
  - Dependencies: `androidx.core:core-splashscreen:1.2.0`, `com.badlogicgames.gdx:gdx:1.14.2`, `com.badlogicgames.gdx:gdx-backend-android:1.14.2`, `junit:junit:4.13.2`.
  - Workspace compliance: MIT `LICENSE` (`Copyright (c) 2026 guyguy2`), `AGENTS.md` + `CLAUDE.md -> AGENTS.md` symlink, and shared skills synced via:
    ```bash
    bash /Users/guy/dev/android/android-hub/scripts/sync-skills.sh --repo /Users/guy/dev/android/games/carrier-fury
    ```
- **Orientation, Viewport & Playfield Geometry (`960 x 540` Y-up):**
  - Orientation: `sensorLandscape`
  - Viewport: `ExtendViewport(960f, 540f)` (Y-up virtual world coordinates; cover-aspect horizon backdrops ensure wide 20:9 displays like `Pixel_10` have zero black pillarboxes).
  - Top HUD Bar: `y = 488..540` (`52` virtual units tall, inset clear of top display cutout/status bar), tabular numerals (`SCORE`, `RANK`, `FUEL`, `OIL`, `MG`, `ORD`), integrated **Tactical Horizontal Radar Strip**, Hellhawk reserve icons, and `>= 48` unit `PAUSE` button in top-right.
  - Cloud Concealment Band: `y = 430..480` (soft parallax clouds; flying inside halves enemy AA/flak tracking accuracy).
  - Active Air & Dive Zone: `y = 92..480`.
  - Home Carrier Flight Deck (*USS Dauntless*): `deckX = 140..540`, `CARRIER_DECK_Y = 92f` (with arrestor cable zone `x = 180..360` and island bridge hazard warning at `x = 455..510`).
  - Ocean Sea Level: `SEA_Y = 58f` (`y = 0..58` rendered as scrolling multi-layer Pacific swell + underwater torpedo wake channel).
  - Horizontal Theater Span: `4,800` to `9,600` virtual world units depending on mission rank.
- **Reference Templates:**
  - `/Users/guy/dev/android/games/simple-dig/` (16-bit sprite/SFX scripts, Option A modals, R8 rules, `proguard-rules.pro`)
  - `/Users/guy/dev/android/games/meadow-sweep/` (Gradle `9.9.2` / AGP `9.5.2` / JDK 21 `gradle-daemon-jvm.properties` / splash wiring)
  - `/Users/guy/dev/android/games/root-beer-rush/` (16-bit sprite pipeline, normalized `.wav` SFX/BGM)
  - `/Users/guy/dev/android/games/common_ui/STANDARDS.md`, `/Users/guy/dev/android/games/common_ui/ASSET_PIPELINE.md`, `/Users/guy/dev/android/games/common_ui/libgdx/LIBGDX_GUIDE.md`
- **Canonical Emulator:** `Pixel_10` on `emulator-5564` (always pass `-s emulator-5564`, use `-read-only` for parallel instances, never use bare `adb`, never install test builds on physical phones).

---

## 3. Gameplay Mechanics & Pure-Kotlin Simulation (`sim/`)

All simulation rules, flight aerodynamics, carrier arresting traps, ordnance ballistics, damage/oil/fuel loops, enemy AI, mission layouts, scoring, and save codecs live in 100% pure Kotlin under `app/src/main/java/com/happypuppy/carrierfury/sim/` with zero `android.*` or `com.badlogic.gdx.*` imports so `./gradlew :app:testDebugUnitTest` executes deterministically on the JVM in under a second.

### 3.1 Fixed-Timestep Engine & Determinism (`SortieEngine.kt`)
- **Fixed Step:** `STEP = 1f / 60f` (`60 Hz`), `dt` clamped at `<= 0.05f`, maximum `4` substeps per render frame.
- **Deterministic PRNG:** Pure-Kotlin `SplitMix64` seeded per mission/sortie so unit tests can reproduce exact flak dispersion, Zero interceptor spawns, Kate torpedo raids, and garrison behavior deterministically.
- **Lookahead Flight Camera:** Horizontal camera center smoothly tracks `playerX + facingDir * 165f` (clamped inside `[viewportHalfW .. worldWidth - viewportHalfW]`) so the pilot always sees incoming AA fire, islands, ships, and the *USS Dauntless* deck ahead of the nose.

### 3.2 Aero-Arcade Flight Physics, Mid-Air Flip & Stall (`FlightPhysics.kt`)
- **Flight Envelope:**
  - Throttle range: `0.0f..1.0f` (`V_MIN = 70 u/s`, `V_CRUISE = 185 u/s`, `V_MAX = 310 u/s`).
  - Pitch range: `-85 deg` (steep dive) to `+85 deg` (steep climb), relative to current `facingDir` (`+1` right, `-1` left).
  - Gravity Energy Coupling: Climbing pitches bleed airspeed (`-95 * sin(pitch) u/s^2`), while diving accelerates smoothly up to `V_MAX` (`+130 * sin(-pitch) u/s^2`), giving the F6F Hellhawk authentic *Wings of Fury* weight and momentum.
- **Stall Mechanic:**
  - Dropping below `V_STALL = 95 u/s` while airborne triggers a `STALL` warning cue and stall buzzer.
  - In **`ARCADE ASSIST`**, nose gently levels toward `-15 deg` to regain airflow automatically once throttle rises or stick releases.
  - In **`CLASSIC AMIGA`**, the Hellhawk pitches down sharply (`-45 deg/s`) and loses altitude rapidly until speed recovers above `110 u/s`.
- **Mid-Air Turnaround Flip (`FLIP`):**
  - Tapping `FLIP` (or double-tapping opposite horizontal direction if enabled, with dedicated `FLIP` button always primary) initiates a `0.38 s` half-roll/Immelmann turn reversing `facingDir` (`RIGHT <-> LEFT`).
  - Prevents accidental sea-clipping during low-altitude turns in `ARCADE ASSIST` by holding minimum `18 u` vertical cushion above `SEA_Y` during the `0.38 s` flip animation.
- **Cloud Concealment (`y = 430..480`):**
  - Flying through high Pacific cloud banks reduces enemy AA/flak targeting accuracy by `50%` and breaks Zero pursuit lock briefly, rewarding classic hit-and-run dive attacks from altitude.

### 3.3 Carrier Takeoff, Arresting-Wire Landing & Hangar Loadout (`CarrierDeckSystem.kt`)
- **Home Carrier (*USS Dauntless*):** Anchored in the western sea zone (`hullX = 100..570`, `deckX = 140..540`, `CARRIER_DECK_Y = 92f`, `arrestZoneX = 180..360`, `islandSuperstructureX = 455..510`, `islandTopY = 162f`).
- **Takeoff Sequence:**
  - Spawns parked at `x = 165f`, `y = CARRIER_DECK_Y`, `gearDown = true`, facing right.
  - Advancing throttle accelerates along the deck; once `speed >= V_TAKEOFF (145 u/s)` and player pitches up (`pitch >= +6 deg`), liftoff clears the bow cleanly. Failing to reach `145 u/s` before `x = 540` drops off the bow toward the sea unless player pitches nose-down briefly to gain speed or recovers in `ARCADE ASSIST`.
- **Approach & Arresting-Wire Landing Envelope:**

| Landing Parameter | `ARCADE ASSIST` (Default) | `CLASSIC AMIGA` |
|---|---|---|
| Landing Gear (`GEAR`) | Auto-extends within `520 u` of carrier below `180 u` alt (or manual) | Must be toggled down manually via `GEAR` |
| Max Touchdown Speed | `<= 165 u/s` | `<= 145 u/s` |
| Safe Pitch Window | `-18 deg` to `+15 deg` | `-12 deg` to `+10 deg` |
| Max Sink Rate (`vy`) | `>= -115 u/s` | `>= -90 u/s` |
| Approach Direction | Any direction inside `deckX` (with LSO green/amber/red glide chevrons) | Left-to-right or clean deck alignment inside `arrestZoneX` |

- **Deck Trap & Hangar Turnaround:**
  - Meeting the landing envelope inside `deckX` hooks the arresting wire with crisp tailhook sparks, decelerates to `0` on deck, and opens the **`HANGAR`** modal:
    - Automatically refills **Fuel (`100%`)**, **Oil Pressure (`100%`)**, **Hull Integrity (`100%`)**, and **Wing Machine Guns (`600` rds)**.
    - Displays remaining mission objectives (`Islands`, `Bunkers`, `Ships`) so the player chooses the ideal heavy ordnance for the next sortie: **`15x 100-lb Bombs`**, **`8x 5-inch Rockets`**, or **`1x Mark-13 Naval Torpedo`**.
  - Landing too fast, nose-steep, with gear retracted, or colliding with the island bridge triggers a dramatic deck crash (`-1` Hellhawk life) or bounce warning (`"PULL UP - TOO FAST!"` on wave-off in `ARCADE ASSIST` if slightly high).

### 3.4 Fuel, Oil Pressure, Hull Damage & Carrier Defense (`DamageAndResources.kt`)
- **Fuel Management (`100% -> 0%`):**
  - Burns continuously from `1.0%/s` (low cruise) to `1.6%/s` (full after-boost throttle; `+20%` burn in `CLASSIC AMIGA`).
  - Low-fuel audio chirp triggers below `20%` with amber HUD pulse. Reaching `0%` cuts engine thrust, forcing a tense dead-stick glide back to *USS Dauntless*.
- **Oil Pressure & Engine Seizure (`100% -> 0%`):**
  - Taking enemy flak or Zero cannon hits damages both Hull HP (`3` hits baseline resilience) and introduces an `oilLeakRate` (`+1.8%/s` light leak -> `+4.2%/s` heavy leak).
  - Smoke trail intensifies from light grey (`< 70%` oil) to thick black (`< 35%` oil).
  - If Oil Pressure hits `0%`, the engine seizes (`ENGINE SEIZED!`) and power drops to zero, giving the pilot one brief glide chance to land if already near the carrier.
- **Carrier Defense Against Kate Torpedo Bombers:**
  - At rank-scaled intervals, an enemy **Kate Torpedo Bomber** spawns from the eastern edge and flies toward *USS Dauntless* (`x = 540`).
  - Triggers immediate `"CARRIER UNDER ATTACK!"` banner, `carrier_klaxon.wav`, flashing directional edge arrow pointing toward the threat, and pulsing red radar blip.
  - At `~950 u` east of *USS Dauntless*, the Kate drops a live **Enemy Torpedo** (`175 u/s`) into the sea and peels away.
  - A torpedo impact deals `34%` Carrier Hull damage (`3` hits sink *USS Dauntless* -> immediate `GAME_OVER`).
  - Players can intercept and destroy the Kate bomber **before** release OR swoop down and strafe the enemy torpedo in the water with machine guns / bombs before it strikes the hull!

### 3.5 Weapons, Ballistics & Target Counterplay (`OrdnanceSystem.kt`)

| Weapon | Capacity / Sortie | Ballistics & Speed | Best Targets & Mechanics |
|---|---|---|---|
| **Wing Machine Guns** | `600` rounds | `680 u/s` along nose vector (`10` rds/s, overheat-free burst) | Crimson Zeros, Val & Kate bombers, enemy torpedoes in water, Garrison Infantry, Light AA, softening ship deck turrets |
| **100-lb Bombs** | `15` bombs | Inherits aircraft `vx/vy` + `GRAVITY = 380 u/s^2`, `54 u` splash radius (`90` dmg) | Barracks, Radar/Fuel Depots, Light AA, Heavy Flak, ship upper decks, `3` hits crack Concrete Bunkers; `ARCADE ASSIST` draws subtle dotted ballistic bomb-sight pip |
| **5-inch Rockets** | `8` rockets | `560 u/s` unguided straight rocket along pitch angle (`100` AP dmg) | Pierces **Reinforced Concrete Bunkers** in `2` hits, Heavy Flak in `1` hit, Ship AA batteries in `1` hit, large bomber wings |
| **Mark-13 Torpedo** | `1` torpedo | Must release below `ALT_TORPEDO_MAX = 155 u` with pitch `-25..+15 deg` (else shatters on water: `"TOO HIGH - TORPEDO BROKE!"`); skims `SEA_Y` at `220 u/s` up to `780 u` range (`220` waterline dmg) | Sinks **Patrol Gunboat / Escort Destroyer** in `1` hit, **Heavy Cruiser / Dreadnought Battleship** in `2` hits, **Enemy Fleet Carrier** in `3` hits (best dropped after softening ship flak with MG/bombs) |

### 3.6 Enemy Roster, Island Clearing & Naval Fleet AI (`EnemyAndFleetAi.kt`)

| Entity ID | Domain | HP & Armament | Counterplay & Behavior | Base Score |
|---|---|---|---|---|
| `GARRISON_INFANTRY` | Island | `1` HP, light rifle tracers | Patrols between island structures; once all island buildings fall, buzzing/strafing causes survivors to pop white surrender flags and rout cleanly (`E10+` safe) | `50` |
| `LIGHT_AA_TURRET` | Island | `30` HP, single rapid tracer stream | Suppressed easily by MG strafe or 1 Bomb | `150` |
| `HEAVY_FLAK_BATTERY` | Island | `80` HP, timed proximity airburst flak puffs | Fires altitude-leading flak bursts (`flak_burst.wav`); destroy via Rocket (`1` hit) or Bomb (`1` hit) | `300` |
| `CONCRETE_BUNKER` | Island | `180` HP, twin heavy AA & armored roof | Resists MG fire (`20%` damage); crack quickly with `2` Rockets or `3` Bombs | `450` |
| `BARRACKS` | Island | `90` HP, spawns garrison defenders | Priority bombing target; collapses in 1 Bomb (`+` spawns scattering troops) | `250` |
| `RADAR_FUEL_DEPOT` | Island | `70` HP, secondary chain explosion | Destroying triggers `80 u` chain blast damaging adjacent structures | `350` |
| `CRIMSON_ZERO` | Air | `20` HP, agile dogfighter | Loops, reverses direction (`FLIP`), and pursues player altitude; `200` pts | `200` |
| `VAL_DIVE_BOMBER` | Air | `45` HP, tail gunner & light escort | Patrols island airspace and drops harassing flak rounds | `350` |
| `KATE_TORPEDO_BOMBER` | Air | `55` HP, carries live anti-carrier torpedo | Spawns on carrier raid lanes; triggers alarm; intercept before torpedo drop or shoot torpedo | `500` |
| `PATROL_GUNBOAT` | Sea | `160` HP, 1 light deck AA | Sinks in `1` Torpedo or `2` Bombs | `400` |
| `ESCORT_DESTROYER` | Sea | `220` HP, twin flak turrets | Sinks in `1` Torpedo (or `3` Bombs/Rockets) | `750` |
| `HEAVY_CRUISER` | Sea | `420` HP, 3 armored flak batteries | Soften deck turrets with MG/Rockets, sink with `2` Torpedoes | `1,200` |
| `DREADNOUGHT_BATTLESHIP` | Sea | `440` HP, 4 heavy AA turrets + salvo flak | Intense flak umbrella; cloud-dive or Rocket turrets before `2` Torpedo runs | `2,000` |
| `ENEMY_CARRIER` | Sea | `640` HP, 4 flak batteries + launches Zero/Kate waves | Primary flagship objective in high ranks; sinks in `3` Torpedoes | `3,500` |

- **Island Neutralization Bonus:** Destroying every structure and active emplacement on an island triggers a white-flag garrison rout, marks the island `CLEARED` on the tactical radar, and awards `+1,500` Island Cleared Bonus.

### 3.7 Seven Authentic Naval Ranks, Mission Catalog & Tour 2+ (`MissionCatalog.kt`)
Campaign advances sequentially across all 7 classic naval ranks, then enters **Tour 2+ Veteran Campaign** (`+20%` enemy flak rate, faster Zero turns, `+50%` score multiplier):

| Mission | Rank Title | Sky / Biome | World Width | Objectives |
|---|---|---|---|---|
| 1 | **Midshipman** | Pacific Dawn (`bg_pacific_dawn`) | `4,800 u` | `1` lightly defended coral island (Barracks, Light AA, Fuel Depot) + `1` Patrol Gunboat |
| 2 | **Ensign** | Pacific Dawn (`bg_pacific_dawn`) | `5,600 u` | `2` islands (first Concrete Bunker + Heavy Flak) + `1` Escort Destroyer + occasional Zero patrol |
| 3 | **Lt. Junior Grade** | Golden Sunset (`bg_pacific_sunset`) | `6,400 u` | `2` fortified islands + `2` Escort Destroyers + first Kate Torpedo Bomber carrier raid |
| 4 | **Lieutenant** | Golden Sunset (`bg_pacific_sunset`) | `7,200 u` | `3` islands with interlocking flak + `1` Heavy Cruiser + `1` Gunboat + regular Zero/Kate sorties |
| 5 | **Lt. Commander** | Monsoon Storm (`bg_pacific_storm`) | `8,000 u` | `3` heavy bunker islands + `1` Dreadnought Battleship + `1` Destroyer + storm wind gusts |
| 6 | **Commander** | Monsoon Storm (`bg_pacific_storm`) | `8,800 u` | `3` fortified islands + `1` Heavy Cruiser + `1` Dreadnought Battleship + dual-Zero escorts |
| 7 | **Captain** | Night Raid (`bg_pacific_night`) | `9,600 u` | `4` citadel islands + `1` Dreadnought Battleship + **Enemy Fleet Carrier** flagship + coordinated Kate raids |

### 3.8 Canonical `GamePhase` State Machine, Lives, Promotions & Save Codec (`SortieSaveCodec.kt`)

```text
INTRO ---> READY (Flight Mode Select) ---> HANGAR (Ordnance Select) ---> PLAYING <---> PAUSED
                                                    ^                       |
                                                    | (landed on carrier)   +---> MISSION_COMPLETE ---> HANGAR (next rank)
                                                    +-----------------------+
                                                                            +---> GAME_OVER ---> (RETRY / MODE SELECT)
```

- **Lives & Extra Planes:** Starts each campaign with `3` F6F Hellhawks (`max 5`). Each rank promotion grants `+1` reserve Hellhawk (`<= 5`), and bonus aircraft are awarded at `25,000` points and every `+50,000` points thereafter.
- **Mission Clear Bonus:** `1,500 * missionRank + 500 * remainingHellhawks + (carrierHullPct * 20)` tallied on the Rank Promotion card.
- **Corruption-Safe Persistence (`SortieSaveCodec.kt`):** Atomic serialization of per-mode (`ARCADE ASSIST` / `CLASSIC AMIGA`) high scores, highest rank reached, and all Settings toggles with defensive fallback defaults on missing/corrupt data.

---

## 4. 16-Bit Art Direction, Asset Manifest & Audio Pipeline

Follow `/Users/guy/dev/android/games/common_ui/ASSET_PIPELINE.md` strictly so all art and sound are 100% original, cohesive, license-safe, and verified before integration.

### 4.1 Visual Asset Direction & Processing (`scripts/process_sprites.py`)
- **Unified Style Prefix (`image-generator` subagents):**
  > `1990s 16-bit Amiga/SNES arcade pixel art, crisp dark outlines, bold Pacific WWII aviation shading, high-contrast silhouettes, strictly NO text, NO letters, NO numbers, NO watermarks, NO UI chrome.`
- **Chroma-Key Rules:** All foreground sprites generated `1:1` on flat solid `#FF00FF` magenta with generous margins, zero floor shadow, explicit facing direction (`facing RIGHT` for player Hellhawk, carrier deck alignment, and rockets/torpedo; `facing LEFT` for enemy Zero/Val/Kate and opposing fleet), and **strictly no pink or magenta colors anywhere on subjects** (use navy slate-blue, olive-drab, khaki, crimson roundels/stripes, steel grey, amber fire, and seafoam white).
- **Post-Processing & QA:**
  - `scripts/process_sprites.py` runs via `uv run --no-project --with pillow --with numpy` to perform corner-seeded 4-neighbor BFS flood-fill alpha-cut, enclosed interior cutout pass, 2px magenta edge despill, tight-crop + resize, and dark checkerboard (`#1C1412` / `#2C201C`) contact-sheet rendering.
  - Visually inspect the contact sheet before Phase 3 to guarantee zero uncut magenta pockets (between landing struts, propeller rings, radio masts, ship rigging, or turret barrels) and zero clipped outlines.

### 4.2 Complete Visual Asset Manifest (`app/src/main/assets/`)

- **4 Widescreen Parallax Sky/Horizon Backdrops (`sprites/bg_*.png`, `1024 x 576`, `0.78x` attenuated brightness + edge vignette, scaled with cover aspect):**
  - `bg_pacific_dawn.png` (Warm golden-turquoise morning Pacific sky & distant horizon haze)
  - `bg_pacific_sunset.png` (Deep amber-crimson tropical sunset clouds over open sea)
  - `bg_pacific_storm.png` (Brooding slate-indigo monsoon cloudbank with distant rain shafts)
  - `bg_pacific_night.png` (Moonlit midnight Pacific sky with subtle searchlight glow)
- **Player Aircraft & Home Carrier (`sprites/`):**
  - `plane_hellhawk_1.png`, `plane_hellhawk_2.png` (F6F Hellhawk navy-blue fighter-bomber, 2 propeller-spin frames, `84` w)
  - `plane_hellhawk_gear.png` (Hellhawk with extended landing gear & tailhook, `84` w)
  - `carrier_dauntless.png` (CV-9 *USS Dauntless* side-profile flight deck & island tower, `480` w)
- **Enemy Aircraft (`sprites/`):**
  - `enemy_zero_1.png`, `enemy_zero_2.png` (Crimson Zero interceptor, 2 prop frames, `74` w)
  - `enemy_val.png` (Val dive-bomber, `78` w)
  - `enemy_kate.png` (Kate torpedo bomber carrying belly torpedo silhouette, `86` w)
- **Islands, Structures & Garrison (`sprites/`):**
  - `island_palm_ridge.png`, `island_cliff_atoll.png` (tropical island base silhouettes & palm clusters)
  - `struct_barracks.png`, `struct_barracks_ruin.png`
  - `struct_bunker.png`, `struct_bunker_ruin.png`
  - `struct_radar_depot.png`
  - `turret_light_aa.png`, `turret_heavy_flak.png`
  - `infantry_patrol.png`, `infantry_surrender.png` (cartoon pixel soldier running / waving crisp white flag)
- **Enemy Naval Fleet (`sprites/`):**
  - `ship_gunboat.png`, `ship_destroyer.png`, `ship_cruiser.png`, `ship_battleship.png`, `ship_enemy_carrier.png`
- **Ordnance, Clouds & VFX (`sprites/`):**
  - `ord_bomb.png`, `ord_rocket.png`, `ord_torpedo.png`
  - `cloud_bank_1.png`, `cloud_bank_2.png` (layered translucent cloud sprites for upper airspace)
  - `fx_flak_1.png`, `fx_flak_2.png` (dark grey/amber airburst flak clouds)
  - `fx_explosion_1.png`, `fx_explosion_2.png`, `fx_explosion_3.png`
  - `fx_water_splash_1.png`, `fx_water_splash_2.png`
- **Branding, Fonts & System Splash:**
  - `fonts/arcade_ui.fnt` + `fonts/arcade_ui.png` (tabular monospace numerals + UI glyph set copied/verified from `simple-dig` / `meadow-sweep`)
  - `images/happy_puppy_logo.png` (copied from `/Users/guy/dev/android/common/puppy_logo_w_word.png` for `INTRO` & `ABOUT`)
  - `res/drawable-xxxhdpi/splash_branding_happy_puppy.webp` (`800x320`) + `values/styles.xml` `#0B1020` Android 12+ system splash + adaptive vector launcher icon (`res/mipmap-anydpi-v26/`).

### 4.3 Audio Manifest (`scripts/generate_sfx.py`)
Synthesize all audio as `22050 Hz` 16-bit mono PCM `.wav` files (zero external licensing risk, instant `SoundPool` load, verified with `ffmpeg -af volumedetect`):
- **24 Peak-Normalized SFX (`-0.7 dB` peak):**
  - `engine_prop_loop.wav` (warm radial propeller thrum looped via pitch modulation tied to throttle/airspeed, stopped cleanly on `PAUSED`, `HANGAR`, `GAME_OVER`, and `onPause()`)
  - `mg_burst.wav` (punchy twin .50-cal wing machine gun chatter)
  - `bomb_release.wav` (mechanical shackle clunk + descending whistle)
  - `rocket_launch.wav` (sharp 5-inch solid-fuel whoosh)
  - `torpedo_drop.wav` (heavy splash + underwater propeller buzz)
  - `torpedo_shatter.wav` (dull high-altitude water breakup crunch)
  - `flip_whoosh.wav` (aerodynamic banking roll sweep)
  - `gear_toggle.wav` (hydraulic landing gear lock clunk)
  - `arrestor_trap.wav` (metallic tailhook wire catch + deck tire screech)
  - `stall_warning.wav` (urgent twin-beep cockpit stall horn)
  - `oil_low_alarm.wav` (intermittent engine sputter + alert tone)
  - `fuel_low_chirp.wav` (short fuel-gauge warning beep)
  - `flak_burst.wav` (distant/close AA puff crack)
  - `plane_hit.wav` (metallic fuselage impact thud)
  - `explosion_small.wav`, `explosion_large.wav`, `ship_sink.wav` (deep naval detonation + bubbling rumble)
  - `water_splash.wav` (crisp ocean plume)
  - `carrier_klaxon.wav` (two-tone naval battle stations alarm when Kate targets *USS Dauntless*)
  - `island_cleared.wav` (bright celebratory brass arpeggio)
  - `rank_promotion.wav` (heroic naval fanfare chord)
  - `extra_plane.wav` (classic arcade 1-UP chime)
  - `player_crash.wav` (descending prop whine + splash/explosion)
  - `ui_click.wav` (crisp tactile UI button tap)
- **4 Peak-Normalized Music Tracks (`-6.0 dB` peak):**
  1. `music/title_theme.wav` - 100% original heroic 16-bit naval-aviation synth-brass anthem
  2. `music/hangar_theme.wav` - tight, purposeful ready-room briefing groove
  3. `music/sortie_theme.wav` - driving Pacific dogfight action loop
  4. `music/victory_fanfare.wav` - crisp rank-promotion stinger
- **Music Mode Selector in Settings:**
  - `16-Bit Arcade` (Default): Plays `title_theme`, `hangar_theme`, `sortie_theme`, and `victory_fanfare`.
  - `Amiga Classic`: Plays `title_theme` and `hangar_theme` on menus, switching to **SFX-only** during active sortie flight (honoring the authentic 1990 Amiga Paula audio balance).
  - `Off`: Mutes all music while keeping SFX independently toggleable.

---

## 5. Landscape Controls, Tactical Radar HUD, Option A Dark-First UI & Accessibility

### 5.1 Multi-Touch Landscape Controls (`SortieInputController.kt`)
- **Pointer Isolation:** Every active finger is tracked strictly by `pointer` index (`stickPointerId`, `flipPointerId`, `mgPointerId`, `ordPointerId`, `gearPointerId`). Firing wing guns or dropping a bomb never hijacks or resets the left flight stick.
- **Left Flight Deck Cluster:**
  - **Flight Stick** (`center ~ (112, 112)`, `maxRadius = 60f`, `12%` deadzone): Vertical axis controls pitch angle smoothly (`-85..+85 deg`, optional `Invert Pitch` setting); Horizontal displacement nudges throttle (`0..100%`) cleanly with a live visual throttle bar arc right beside the stick.
  - **`FLIP` Button** (`>= 56` u diameter, positioned clear above/right of the stick at `(206, 86)`): One-tap mid-air turnaround bank (`RIGHT <-> LEFT`).
- **Right Combat Cluster (Inset `>= 20` units clear of right edge & gesture bars):**
  - **`MG` Button** (`radius = 42f`, `84` u diameter): Hold for continuous wing machine-gun stream.
  - **`ORD` Button** (`radius = 40f`, `80` u diameter): Displays live selected ordnance icon (`BOMB` / `RCKT` / `TORP`) and remaining count; single tap releases bomb/rocket/torpedo.
  - **`GEAR` Toggle Button** (`radius = 28f`, `56` u diameter >= `48` u floor): Displays crisp `UP` / `DN` landing gear status pill; highlighted cyan when approaching carrier deck.
- **Hardware Keyboard Support:** Arrow keys / `W/S` pitch, `A/D` throttle, `F` / `Shift` flip direction, `Space` / `Z` machine guns, `X` / `Enter` drop ordnance, `G` toggle landing gear, `P` / `Esc` / Android `BACK` pause/resume cleanly.

### 5.2 HappyPuppyApps Option A Dark-First UI, Tactical Radar & Modals (`SortieHudAndModals.kt`)
Follow `/Users/guy/dev/android/games/common_ui/STANDARDS.md`:
- **Shared Palette Tokens:**
  - `bg_canvas = #0B1020`, `surface_hud = #11182C` (95% alpha), `surface_card_elevated = #18223D`, `border_subtle = #2B3A5C`, `scrim_modal = #070B16` (72% alpha), `text_primary = #F8FAFC`, `text_secondary = #94A3B8`, `accent_primary = #22D3EE`, `accent_warn = #F59E0B`, `accent_danger = #FB7185`, `accent_success = #34D399`.
- **Automated WCAG Contrast Verification:** Add a JVM unit test (`ThemeContrastTest.kt`) asserting `>= 4.5:1` contrast for all text/background pairs and `>= 3.0:1` for UI accents.
- **Top HUD Bar (`52 u` tall, `y = 488..540`):**
  - Left: Tabular `SCORE` & current `RANK` badge + `FUEL` / `OIL` compact segmented bars (turning `#F59E0B` amber below 30%, `#FB7185` crimson below 15%) + `MG` & `ORD` ammo counters.
  - Center: **Tactical Horizontal Radar Strip** (`240 x 26 u`) showing *USS Dauntless* (cyan marker), islands (amber intact / emerald cleared), ships (red pips), player Hellhawk (white chevron), and flashing crimson Kate torpedo alerts.
  - Right: Remaining Hellhawk silhouette icons (`<= 5`) + `>= 48` u `PAUSE` button.
- **Title / Sortie Launch Card (`READY`):**
  - 2-column flight mode selector cards (**`ARCADE ASSIST`** default vs **`CLASSIC AMIGA`**) showing rule summaries and per-mode High Score + Best Rank.
  - Primary **`LAUNCH SORTIE`** CTA + **`SETTINGS`** and **`FLIGHT BRIEF`** (concise 1-card tip showing Flip, Bomb/Rocket/Torpedo roles, and Carrier Landing).
- **Hangar Ordnance Deck Modal (`HANGAR`):**
  - Shown at mission start and on every successful carrier landing trap.
  - Confirms `FUEL 100% / OIL 100% / MG 600` replenished, summarizes remaining mission targets (`Islands Left`, `Bunkers Left`, `Ships Left`), and offers 3 large tactile loadout cards (`15x 100-lb Bombs`, `8x 5-inch Rockets`, `1x Mark-13 Torpedo`) plus **`TAKE OFF`** CTA.
- **Pause, Mission Complete (Rank Promotion) & Game Over Modals:**
  - All modals (`maxWidth = 420`, `radius_lg = 16`, `24` inner padding) consume 100% of pointer events so touch controls underneath cannot receive stray taps.
  - Auto-pause on Android `onPause()` / `ApplicationAdapter.pause()` and `BACK` key, immediately silencing `engine_prop_loop.wav` and BGM.
- **Settings Screen (Option A Grouped Cards - Every Toggle Wired):**
  1. **Audio & Feedback:** Sound Effects (`On/Off`), Music Mode (`16-Bit Arcade` / `Amiga Classic` / `Off`), Haptics (`On/Off`).
  2. **Flight & Controls:** Default Flight Mode (`Arcade Assist` / `Classic Amiga`), Invert Pitch (`Off` / `On`).
  3. **Accessibility:** Reduced Motion / Screen Shake (`Off` / `On`, OR'd with system `ANIMATOR_DURATION_SCALE == 0`).
  4. **Data & About:** Reset High Scores (guarded by confirmation dialog with **`Cancel`** safe default) and **About Carrier Fury** (`versionName (versionCode)`, Happy Puppy badge, `"Offline-first - No data collected"`, Privacy Policy link placeholder / MIT License info).
- **Splash & Studio Intro (`StartupSplashController.kt`):**
  - Android 12+ system splash (`#0B1020`, vector icon, `splash_branding_happy_puppy.webp`), seamlessly transitioning into the `~1.1 s` tap-to-skip Happy Puppy Presents + game emblem intro.

---

## 6. Kotlin + libGDX Architecture & Exact File Layout

```text
/Users/guy/dev/android/games/carrier-fury/
├── AGENTS.md
├── CLAUDE.md -> AGENTS.md
├── LICENSE                                  # MIT License (Copyright (c) 2026 guyguy2)
├── README.md
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/
│   ├── libs.versions.toml
│   └── gradle-daemon-jvm.properties         # Toolchain pinned to JDK 21
├── screenshots/                             # Verified Pixel_10 emulator captures
├── scripts/
│   ├── process_sprites.py                   # Alpha-cut, interior cutout, 2px despill, contact sheet
│   └── generate_sfx.py                      # 24 SFX + 4 music WAV synthesis + volumedetect audit
└── app/
    ├── build.gradle.kts                     # libGDX 1.14.2, targetSdk = 36, copyAndroidNatives, R8
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml          # sensorLandscape, exported launcher, zero INTERNET perm
        │   ├── assets/
        │   │   ├── fonts/                   # arcade_ui.fnt + arcade_ui.png
        │   │   ├── images/                  # happy_puppy_logo.png
        │   │   ├── music/                   # title_theme, hangar_theme, sortie_theme, victory_fanfare
        │   │   ├── sfx/                     # 24 peak-normalized WAV SFX
        │   │   └── sprites/                 # 4 backdrops, Hellhawk, Dauntless, islands, fleet, ordnance, VFX
        │   ├── res/                         # Adaptive launcher icon + #0B1020 splash theme + strings.xml
        │   └── java/com/happypuppy/carrierfury/
        │       ├── AndroidLauncher.kt       # Splash hold, edge-to-edge dark bars, ANIMATOR_DURATION_SCALE
        │       ├── CarrierFuryGdxGame.kt      # Thin ApplicationAdapter, ExtendViewport(960, 540), lifecycle
        │       ├── sim/                     # 100% PURE KOTLIN (zero android.* / com.badlogic.gdx.* imports)
        │       │   ├── SortieModels.kt      # FlightMode, GamePhase, OrdnanceType, NavalRank, HudState, Event
        │       │   ├── MissionCatalog.kt    # 7 Naval Ranks, theater layouts, island/fleet definitions, Tour 2+
        │       │   ├── FlightPhysics.kt     # Throttle, climb/dive energy, stall, 0.38s Flip, cloud cover
        │       │   ├── CarrierDeckSystem.kt # USS Dauntless takeoff, LSO glide cue, arresting trap, Hangar
        │       │   ├── OrdnanceSystem.kt    # MG, 100-lb Bombs + sight pip, 5-in Rockets, Mark-13 Torpedo
        │       │   ├── DamageAndResources.kt# Fuel burn, Oil Pressure leak/seizure, Kate carrier raids
        │       │   ├── EnemyAndFleetAi.kt   # Island turrets/bunkers/rout, warships, Zero/Val/Kate AI
        │       │   ├── SortieSimulation.kt  # Core 60 Hz world collision, island clear, promotion flow
        │       │   ├── SortieEngine.kt      # Fixed-timestep accumulator + lookahead camera + event buffer
        │       │   └── SortieSaveCodec.kt   # Corruption-safe high score & settings persistence codec
        │       ├── render/
        │       │   ├── SortieSprites.kt     # Texture loader & centralized dispose()
        │       │   ├── OceanAndSkyRenderer.kt # Cover-aspect sky backdrop, parallax clouds, animated sea
        │       │   └── SortieRenderer.kt    # Painter's order, LSO chevrons, bomb-sight pip, pooled VFX, GL_BLEND
        │       ├── input/
        │       │   └── SortieInputController.kt # Pointer-isolated stick + FLIP + MG + ORD + GEAR + keys
        │       ├── audio/
        │       │   └── SortieAudioController.kt # Cooldown SFX, pitch-shifted prop loop, 3 music modes, haptics
        │       ├── ui/
        │       │   ├── GameUiPrimitives.kt  # Option A dark-first HUD bar, modal cards, buttons, hit-testing
        │       │   ├── StartupSplashController.kt # Tap-to-skip Happy Puppy intro controller
        │       │   └── SortieHudAndModals.kt # HUD + Tactical Radar, Title, Hangar, Pause, Rank Promo, Settings, About
        │       └── data/
        │           └── GameRepository.kt    # Local Preferences (per-mode scores, best rank, music mode, toggles)
        └── test/java/com/happypuppy/carrierfury/sim/
            ├── FlightAndFlipTest.kt         # Climb drag, dive speed, stall recovery, 0.38s Flip, cloud cover
            ├── CarrierDeckAndHangarTest.kt  # Takeoff speed, Arcade vs Classic trap envelope, Hangar refill
            ├── OrdnanceAndTorpedoTest.kt    # Bomb gravity/pip, Rocket AP vs bunker, Torpedo drop alt & shatter
            ├── DamageOilAndDefenseTest.kt   # Fuel zero glide, oil seizure, Kate raid + torpedo interception
            ├── MissionAndRankCatalogTest.kt # All 7 naval ranks, island clear white-flag rout, Tour 2+ loop
            ├── SortieSimulationTest.kt      # Fixed-timestep determinism, carrier sink game over, promotions
            └── ThemeContrastTest.kt         # WCAG >= 4.5:1 text & >= 3.0:1 UI accent contrast assertions
```

---

## 7. Phased Implementation & Verification Plan

### Phase 1: Repository Scaffold, Pure-Kotlin Simulation & JVM Tests
1. Create `/Users/guy/dev/android/games/carrier-fury/` with Gradle `9.9.2` / AGP `9.5.2` / libGDX `1.14.2` config (`targetSdk = 36`, `copyAndroidNatives`, `useLegacyPackaging = false`, `proguard-rules.pro`, `gradle-daemon-jvm.properties` JDK 21), `AGENTS.md`, `CLAUDE.md -> AGENTS.md`, MIT `LICENSE`, and sync shared skills.
2. Implement all `sim/` modules (`SortieModels.kt`, `MissionCatalog.kt`, `FlightPhysics.kt`, `CarrierDeckSystem.kt`, `OrdnanceSystem.kt`, `DamageAndResources.kt`, `EnemyAndFleetAi.kt`, `SortieSimulation.kt`, `SortieEngine.kt`, `SortieSaveCodec.kt`) with zero Android/libGDX imports.
3. Write `>= 35` deterministic JVM unit tests verifying aero-arcade climb/dive/stall/flip physics, cloud AA evasion, carrier takeoff & Arcade vs Classic arresting-wire landing envelopes, Hangar ordnance refills, Bomb/Rocket/Torpedo rules (including high-drop torpedo shatter), Fuel/Oil Pressure seizure, Kate Torpedo Bomber carrier raids, island neutralization + white-flag garrison rout, all 7 naval ranks + Tour 2+, and WCAG contrast ratios.

### Phase 2: Custom 16-Bit Art, Contact-Sheet QA & Normalized Audio
1. Launch parallel `image-generator` subagents using the unified 16-bit Amiga/SNES Pacific aviation prefix to generate all 4 sky horizon backdrops, F6F Hellhawk frames, *USS Dauntless*, Crimson Zero/Val/Kate aircraft, island bases/structures/infantry, 5 naval warship classes, ordnance, clouds, flak, explosion, and water splash sprites.
2. Run `scripts/process_sprites.py` for BFS alpha-cut, interior cutout, 2px magenta despill, tight-crop/resize, and dark checkerboard contact-sheet generation; visually inspect the contact sheet and regenerate any sprite with artifacts or clipped edges.
3. Copy `/Users/guy/dev/android/common/puppy_logo_w_word.png` to `assets/images/happy_puppy_logo.png` and wire `arcade_ui.fnt/.png` plus adaptive launcher and `#0B1020` splash resources.
4. Run `scripts/generate_sfx.py` to synthesize all `24` SFX (`-0.7 dB` peak) and `4` music tracks (`-6.0 dB` peak) and verify loudness on every file via `ffmpeg -af volumedetect`.

### Phase 3: Rendering, Multi-Touch Flight Controls, Audio & Option A UI
1. Implement `SortieSprites.kt`, `OceanAndSkyRenderer.kt` (cover-aspect horizon backdrops, parallax clouds, animated ocean waves), and `SortieRenderer.kt` (strict painter's order, lookahead camera, LSO glide-slope chevrons, Arcade bomb-sight pip, pooled particles/smoke/tracers, `GL_BLEND` hygiene, zero per-frame allocations).
2. Implement `SortieInputController.kt` (pointer-isolated flight stick + `FLIP` + `MG` + `ORD` + `GEAR` + hardware keyboard) and `SortieAudioController.kt` (cooldown-throttled SFX, pitch-modulated `engine_prop_loop` lifecycle, `16-Bit Arcade` / `Amiga Classic` / `Off` music modes, haptics, `reducedMotion` screen shake).
3. Implement `GameUiPrimitives.kt`, `StartupSplashController.kt`, `SortieHudAndModals.kt` (HUD + Tactical Radar Strip, Mode Select Title, Hangar Ordnance Deck, Pause, Rank Promotion, Game Over, Settings, About), `GameRepository.kt`, `CarrierFuryGdxGame.kt`, and `AndroidLauncher.kt`.

### Phase 4: Full Verification Gate, `Pixel_10` Smoke Test & Local Commit
1. Run full Gradle verification:
   ```bash
   JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
     ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
   ```
2. Verify `16 KB` ELF page alignment (`align 2**14` or `2**16`) on all `lib/arm64-v8a/*.so` and `x86_64` entries inside `app-release.apk` via `llvm-objdump -p`.
3. Install and smoke-test `app-release.apk` on `Pixel_10` (`-s emulator-5564`):
   - Measure cold start via `am start -W`.
   - Exercise Title (`ARCADE ASSIST` vs `CLASSIC AMIGA`), Hangar Ordnance selection, takeoff from *USS Dauntless*, live bombing/rocketing/dogfighting/mid-air `FLIP`, low-altitude torpedo run against an enemy ship, arresting-wire landing trap back to Hangar, Pause/Resume + `HOME` auto-pause, Settings (`Amiga Classic` music mode toggle, Invert Pitch, Reduced Motion), and About screen.
   - Confirm clean `logcat` (zero crashes/ANRs/OpenGL errors) and capture verified screenshots into `screenshots/`.
4. Write `README.md` with screenshot gallery, *Wings of Fury* heritage & mechanics overview, architecture tree, and `[MIT](LICENSE)` link, then initialize local git and commit verified changes cleanly on `main` (never push to remote or publish to Google Play without explicit approval).
