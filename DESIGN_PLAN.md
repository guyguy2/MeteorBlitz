# Astro Blaster - 16-Bit Asteroids, Blasteroids & Super Stardust Spiritual Successor Design & Implementation Plan

## 1. Asteroids Research Summary (1979 Arcade, Amiga & PC Heritage)

### 1.1 1979 Arcade Original (*Asteroids*, Atari) & 1981 *Asteroids Deluxe*
Released by Atari in November 1979 and designed by Lyle Rains and Ed Logg, *Asteroids* defined the multidirectional zero-gravity space shooter on monochrome vector CRT hardware:
- **5-Button Control & Frictionless Inertia:** Rather than a joystick, the cabinet used `Rotate Left`, `Rotate Right`, `Thrust`, `Fire`, and `Hyperspace`. Releasing thrust preserved linear momentum in vacuum, forcing players to flip and counter-thrust to brake or carve tight orbits around drifting boulders.
- **Toroidal Screen Wrapping & 3-Tier Fragmentation:** Every ship, shot, saucer, and rock wrapped seamlessly across screen edges. Shooting a `Large` asteroid (`20` points) split it into two `Medium` rocks (`50` points each), which split into two `Small` rocks (`100` points each). Fragments inherited parent momentum plus angled scatter impulses. A strict `4`-bullet simultaneous cap prevented spray-and-pray, and an extra ship was awarded every `10,000` points.
- **Flying Saucers & Anti-Lurk Pressure:** Two saucer tiers disrupted safe corner-camping: a `Large Saucer` (`200` points) firing wild random trajectories, and a `Small Saucer` (`1,000` points) whose frequency and targeting accuracy scaled sharply with the player's score. Saucers could also be smashed by drifting asteroid fragments.
- **Hyperspace vs. *Asteroids Deluxe* (1981):** *Asteroids* gave players a panic **Hyperspace** random teleport carrying a small chance of self-destructing on re-entry. When expert players exploited "lurking" (keeping one slow rock alive indefinitely to farm saucers), Atari's 1981 sequel *Asteroids Deluxe* swapped Hyperspace for a rechargeable **Energy Shield**, added a color backdrop overlay, and introduced splitting **Killer Satellites** that actively hunted lingering players.
- **Howard Delman's Discrete-Circuit Audio Engineering:** Without a sound CPU or PSG chip, Delman built 13 discrete analog/logic sound circuits directly on the PCB:
  - **555-Timer Adaptive Heartbeat:** A rhythmic dual-tone `dum-dum` pulse whose tempo accelerated continuously as fewer rocks remained on screen, ratcheting psychological tension.
  - **NE566 VCO Saucer Warble:** A low oscillating siren for the Large Saucer and a higher frantic whine for the Small Saucer.
  - **Filtered White-Noise Thrust & Graded Explosions:** Rushing rocket exhaust noise on thrust and deep decaying noise crunches scaled to rock/ship size, paired with snappy capacitor-discharge laser zips.

### 1.2 16-Bit Amiga Era (*Blasteroids* 1989, *Stardust* 1993, *Super Stardust* 1994)
16-bit Amiga developers transformed Atari's wireframe template into vibrant raster spectacles with deeper progression:
- ***Blasteroids* (Atari Games / Image Works, 1989):** Brought colorful 16-bit sprites, combined thruster/shield energy management, branching galaxy sector warps, and on-the-fly ship-class transformations (`Speeder`, `Fighter`, `Warrior`).
- ***Stardust* (1993) & *Super Stardust* (1994, Bloodhouse / Team17):** Widely celebrated as the pinnacle 16-bit *Asteroids* spiritual successors. Key innovations included rich Amiga AGA cosmic nebulae, shaded multi-frame rotating space rocks, **elemental asteroid materials** (Rock, Ice, Gold/Steel metallic) rewarding tactical weapon choice, floating weapon upgrades and smart bombs, structured planetary sectors ending in multi-phase **Boss Battles**, high-speed **Warp Tunnel** intermission corridors, and a high-energy Amiga Paula synth soundtrack.

### 1.3 PC Successors & Modern Arena Evolution (*Comet Busters!* 1996, *Astro Menace*, *Geometry Wars*, *Asteroids: Recharged*, *Nova Drift*)
- ***Comet Busters!* (1996, Hackersoft):** A beloved PC shareware upgrade blending a rechargeable shield bar and hyperspace jump with varied alien raiders, collectible crystals, and boss stages.
- ***Geometry Wars* & *Nova Drift*:** Proved that modern combo multipliers, tight forgiving hitboxes, crisp hitstop/trauma screen shake, and intuitive directional-thrust controls make classic zero-G momentum shine on modern displays without sacrificing arcade purity.

### 1.4 How Astro Blaster Honors All Three Eras
**Astro Blaster** unifies 1979 Atari arcade tension, 16-bit Amiga *Super Stardust* spectacle, and modern PC arena responsiveness in one cohesive libGDX package:
1. **Two Selectable Modes on the Title Screen:**
   - **`SUPER BLASTER` (Recommended Default):** Full 16-bit spiritual successor with 3 elemental asteroid materials (`Basalt`, `Cryo`, `Ferrite`), 4 upgradable weapon tiers, rechargeable Energy Shield, Nova Smart Bomb, up to `8x` Combo Multiplier, `Hunter Clusters`, `Mine Layers`, 4 multi-phase Sector Bosses, and 2D Warp Tunnel bonus stages.
   - **`CLASSIC 1979`:** Purist Atari ruleset rendered in crisp 16-bit art - single pulse cannon with strict `4`-shot cap, frictionless counter-thrust vacuum drag, Hyperspace panic jump (with `8%` re-entry overload risk), Large/Small Saucers, extra life every `10,000` points, and its own separate Classic High Score.
2. **Three Audio Modes in Settings:**
   - **`16-Bit Amiga` (Default):** Full synth/tracker music across Title, Sector, Boss, and Warp states plus late-wave adaptive Heartbeat accent and punchy SFX.
   - **`Arcade Heartbeat`:** Plays menu music only, switching in-wave to pure accelerating Howard Delman 2-tone Heartbeat + crisp combat SFX (automatically active feel for `CLASSIC 1979`).
   - **`Music Off`:** Mutes all music while keeping SFX independently toggleable.

---

## 2. Project Identity, Recommended Decisions & Toolchain

- **Title:** Astro Blaster
- **Repository Directory:** `/Users/guy/dev/android/games/astro-blaster/`
- **Package ID:** `com.happypuppy.astroblaster`
- **Engine & Language:** libGDX `1.14.2` (Kotlin, JVM `17` target)
- **Recommended Design & UX Decisions:**
  1. **Play-Safe Original IP Naming:** Uses `Astro Blaster`, `Valkyrie-X` Interceptor, `Basalt` / `Cryo` / `Ferrite` Asteroids, `Scout Saucer`, `Ace Saucer`, `Hunter Cluster`, `Mine Layer`, and 4 original Sector Bosses (`Ironclad Harvester`, `Cryo Prism Core`, `Dreadnought Saucer`, `Apex Gravity Well`) with zero third-party trademarks.
  2. **Landscape Toroidal Arena (`sensorLandscape`, `960 x 540` Y-up):** `ExtendViewport(960f, 540f)` maps a canonical deterministic toroidal playfield **`960 x 484`** (`x in [0..960]`, `y in [0..484]`) beneath a `56`-unit Top HUD Bar (`y = 484..540`). Full-bleed cover-aspect space backdrops fill ultra-wide `20:9` screens (`Pixel_10`) with zero black pillarboxes; extra side wings outside `[0..960]` give thumb controls breathing room, while subtle corner/edge wrap ticks and **ghost-wrap rendering** cleanly display entities straddling wrap seams.
  3. **Dual Control Schemes:** Defaults to **`TWIN-THRUST STICK`** (left virtual joystick rotates ship toward stick angle and applies proportional Newtonian thrust with authentic drift; right `FIRE`, `SHIELD` / `HYPER`, and `NOVA` buttons, plus optional `Auto-Fire` toggle in Settings) with a one-tap **`CLASSIC BUTTONS`** layout (`ROT L` / `ROT R` + `THRUST` + `FIRE` + `SHIELD`/`HYPER` + `NOVA`) and full hardware keyboard bindings.
  4. **16-Bit Amiga/SNES Pixel Art & Normalized Audio:** Custom sprites generated on `#FF00FF` magenta and alpha-cut via `scripts/process_sprites.py`, paired with 24 peak-normalized SFX (`-0.7 dB`) and 4 music tracks (`-6.0 dB`) synthesized via `scripts/generate_sfx.py`.
  5. **Modes & Persistence:** `SUPER BLASTER` (default) and `CLASSIC 1979` selectable on the Title card with separate persisted high scores.
- **Build & Google Play Compliance:**
  - Gradle `9.9.2`, Android Gradle Plugin `9.5.2` (built-in Kotlin; do not apply `org.jetbrains.kotlin.android`), `gradle/gradle-daemon-jvm.properties` pinned to JDK `21`, test tasks configured with Java 21 toolchain.
  - `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36` (enforced via `androidComponents` release variant policy gate).
  - `abiFilters += listOf("arm64-v8a", "x86_64")`.
  - Extract `natives-arm64-v8a` and `natives-x86_64` `.so` files into git-ignored `app/src/main/jniLibs/` via `:app:copyAndroidNatives`, with `packaging.jniLibs.useLegacyPackaging = false` for 16 KB ELF page alignment.
  - Release build: `isMinifyEnabled = true`, `isShrinkResources = true`, explicit `app/proguard-rules.pro` keeping `com.badlogic.gdx.**` and native methods, `ndk.debugSymbolLevel = "SYMBOL_TABLE"`.
  - Zero `INTERNET` permission in `AndroidManifest.xml` (100% offline-first, no ads, no analytics, no telemetry).
  - Dependencies: `androidx.core:core-splashscreen:1.2.0`, `com.badlogicgames.gdx:gdx:1.14.2`, `com.badlogicgames.gdx:gdx-backend-android:1.14.2`, `junit:junit:4.13.2`.
  - Workspace compliance: MIT `LICENSE` (`Copyright (c) 2026 guyguy2`), `AGENTS.md` + `CLAUDE.md -> AGENTS.md` symlink, and shared skills synced via:
    ```bash
    bash /Users/guy/dev/android/android-hub/scripts/sync-skills.sh --repo /Users/guy/dev/android/games/astro-blaster
    ```
- **Reference Templates:**
  - `/Users/guy/dev/android/games/meadow-minesweeper/` (Gradle `9.9.2` / AGP `9.5.2` / JDK 21 `gradle-daemon-jvm.properties`, splash wiring, Option A UI)
  - `/Users/guy/dev/android/games/simple-dig/` (16-bit sprite/SFX scripts, R8 rules, `proguard-rules.pro`)
  - `/Users/guy/dev/android/games/root-beer-rush/` (16-bit sprite pipeline, cover-aspect backdrop math, normalized `.wav` SFX/BGM)
  - `/Users/guy/dev/android/games/common_ui/STANDARDS.md`, `/Users/guy/dev/android/games/common_ui/ASSET_PIPELINE.md`, `/Users/guy/dev/android/games/common_ui/libgdx/LIBGDX_GUIDE.md`
- **Canonical Emulator:** `Pixel_10` on `emulator-5564` (always pass `-s emulator-5564`, use `-read-only` for parallel instances, never use bare `adb`, never install test builds on physical phones).

---

## 3. Gameplay Mechanics & Pure-Kotlin Simulation (`sim/`)

All simulation rules, toroidal geometry, ship physics, fragmentation, enemy AI, boss phases, warp tunnels, and save codecs live in 100% pure Kotlin under `app/src/main/java/com/happypuppy/astroblaster/sim/` with zero `android.*` or `com.badlogic.gdx.*` imports so `./gradlew :app:testDebugUnitTest` executes deterministically on the JVM in under a second.

### 3.1 Fixed-Timestep Engine & Toroidal Math (`AstroEngine.kt`, `ToroidalMath.kt`)
- **Fixed Step:** `STEP = 1f / 60f` (`60 Hz`), raw `dt` clamped to `<= 0.05f`, maximum `4` substeps per render frame.
- **Deterministic PRNG:** Pure-Kotlin `SplitMix64` seeded per run/wave for reproducible asteroid placements, split angles, saucer spawn timings, hyperspace coordinates, and drops in unit tests.
- **Toroidal Space (`960 x 484`):** `ToroidalMath` provides `wrapX(x)`, `wrapY(y)`, `toroidalDeltaX(fromX, toX)`, `toroidalDeltaY(fromY, toY)`, and `toroidalDistSq(x1, y1, x2, y2)` so bullet collisions, shield bounces, Boss gravity pulls, and Small Saucer aiming operate seamlessly across wrap boundaries.
- **Events & Dirty HUD:** Simulation emits typed `SimEvent` entries (`FireWeapon`, `AsteroidSplit`, `FerriteClang`, `CryoShatter`, `HeartbeatTick(highPitch)`, `HyperspaceJump`, `ShieldBounce`, `NovaDetonate`, `PickupCollected`, `ExtraLife`, `BossExplode`, `PlayerDied`) drained once per frame by audio/VFX, plus dirty-checked HUD snapshots.

### 3.2 Ship Newtonian Physics, Safe Respawn & Adaptive Heartbeat (`ShipPhysics.kt`)
- **Orientation & Kinematics:** Facing angle `0 deg = +X` (right). Turn rate `245 deg/s`, thrust acceleration `340 u/s^2`, speed cap `310 u/s`.
- **Frame-Rate-Independent Inertial Drag:**
  - `SUPER BLASTER`: `vel *= pow(0.86f, dt)` - responsive zero-G drift that retains satisfying momentum curves without uncontrollable ice-skating.
  - `CLASSIC 1979`: `vel *= pow(0.992f, dt)` - near-frictionless Atari vacuum where counter-thrusting is essential to arrest velocity.
- **Forgiving Hitbox:** Core collision radius `11 u` inside a `~34 u` visual hull so close grazes feel heroic rather than unfair.
- **Safe Center Respawn (`480, 242`):** After a `1.1 s` destruction pause, the respawn controller scans a `96 u` radius around center for asteroids, saucers, mines, or bullets. It holds until clear (up to a `3.5 s` safety cap that gently nudges encroaching rocks outward), then spawns the ship with `2.2 s` invulnerability blink.
- **Adaptive Heartbeat (`dum-dum`) State Machine:** Computes `remainingRockUnits = sum(Large=4, Medium=2, Small=1)` and linearly/smoothly maps beat interval from `0.95 s` at full wave density down to `0.22 s` on the final small rocks, alternating `HeartbeatTick(highPitch = false)` and `HeartbeatTick(highPitch = true)`.

### 3.3 Asteroid Tiers, Elemental Materials & Fragmentation (`AsteroidSystem.kt`)

| Size / Material | Collision Radius | Base Points (`BASALT` / `CRYO`) | `FERRITE` HP & Points (`1.5x`) | Speed & Split Behavior |
|---|---|---|---|---|
| `LARGE` | `34 u` | `20` pts | `2 HP`, `30` pts | Speed `48 u/s` (`CRYO` `1.25x`, `FERRITE` `0.85x`). Splits into `2 MEDIUM`. |
| `MEDIUM` | `21 u` | `50` pts | `2 HP`, `75` pts | Speed `78 u/s`. Splits into `2 SMALL`. |
| `SMALL` | `12 u` | `100` pts | `1 HP`, `150` pts | Speed `118 u/s`. Vaporizes cleanly on hit. |

- **Material Mechanics (`SUPER BLASTER` vs `CLASSIC 1979`):**
  - `CLASSIC 1979` spawns `BASALT` rocks exclusively (`1 HP` per tier).
  - `SUPER BLASTER` mixes all 3 materials across sectors:
    - `BASALT`: Classic balanced rock; standard pickup roll.
    - `CRYO`: `1.25x` linear drift and spin speed; shatters with icy particle burst (`CryoShatter`) and elevated `SHIELD_CELL` / `SCORE_GEM` drop weight.
    - `FERRITE`: Armored `2 HP` on Large/Medium (`1 HP` on Small), slower (`0.85x` speed), flashes bronze-white and emits `FerriteClang` on Hit 1; highest `WEAPON_UP` / `OVERDRIVE` drop weight.
- **Split Velocity Rule:** Child fragments spawn offset `+-10 u` perpendicular to the killing projectile vector, inheriting `0.65x` of the parent's velocity plus `+-32..58 deg` outward impulse (`55..95 u/s`) so fragments separate cleanly instead of overlapping.
- **Wave Perimeter Spawning:** Starting wave asteroids spawn along arena perimeter bands (`>= 170 u` toroidal distance from the player ship).

### 3.4 Weapons, Energy Shield, Hyperspace, Nova & Combo Multiplier (`WeaponAndUtilitySystem.kt`)
- **`CLASSIC 1979` Arsenal & Hyperspace:**
  - Single pulse bolt (`560 u/s`, `0.85 s` lifetime, strict `4`-shot active cap on screen, `0.14 s` cooldown).
  - **Hyperspace:** Pressing `HYPER` vanishes the ship for `0.35 s` (`1.5 s` cooldown) and teleports to a random safe-margin coordinate (`x in [80..880]`, `y in [60..424]`). Carries an authentic `8%` overload self-destruct probability on re-entry, plus risk of materializing inside an obstacle.
- **`SUPER BLASTER` 4 Weapon Tiers & Overdrive:**
  - **LVL 1 - Pulse Cannon:** Crisp single laser (`1 dmg`, `6` active shot cap, `0.15 s` cooldown).
  - **LVL 2 - Twin Lance:** Parallel dual bolts (`1 dmg x 2`, `8` active cap).
  - **LVL 3 - Tri-Spread:** Three-way spread (`1 dmg x 3` at `-12 / 0 / +12 deg`, `10` active cap).
  - **LVL 4 - Plasma Overdrive:** Heavy piercing `2 dmg` center plasma core flanked by twin bolts (`12` active cap).
  - **Damage Downgrade:** Taking hull damage drops Weapon Tier by `1` (minimum `LVL 1`) and resets Combo to `1x`.
  - **Overdrive Buff (`8.0 s`):** Cuts weapon cooldown by `40%` and raises projectile speed from `560 u/s` to `640 u/s`.
- **Rechargeable Energy Shield (`SUPER BLASTER`):**
  - `100` max energy; drains `38/s` while held; recharges `16/s` after a `0.8 s` release cooldown; requires `>= 15` energy to re-engage once depleted.
  - Absorbs enemy bullets/mines and bounces colliding asteroids/Hunter Drones outward (`220 u/s` radial impulse) at a `18`-energy burst cost per rock deflection.
- **Nova Smart Bomb (`SUPER BLASTER`):**
  - Starts with `1` charge (`max 3`). Unleashes a `380 u` expanding EMP ring over `0.45 s` that vaporizes all enemy projectiles and mines, deals `2 dmg` to asteroids (splitting armored Large/Medium Ferrite cleanly), obliterates Saucers and Hunter Drones, and deals `12 dmg` to active Bosses.
- **Combo Multiplier (`SUPER BLASTER`):**
  - Starts at `1x`, climbs `+1x` per kill up to `8x` (`2.8 s` decay window refreshed on every rock/raider kill; drops to `1x` on timer expiry or hull hit).

### 3.5 Raiders, Hunter Clusters, Mine Layers & Anti-Lurk AI (`RaiderAiSystem.kt`)
- **`LARGE_SAUCER` (Scout Saucer, `200` pts):** `18 u` radius, `115 u/s` horizontal transit with periodic vertical zig-zags, enters after `16 s` in wave, fires unguided random-angle plasma shots every `1.35 s`. Drops a bonus pickup in `SUPER BLASTER`.
- **`SMALL_SAUCER` (Ace Saucer, `1,000` pts):** `11 u` radius, `165 u/s`. Spawn weight rises with score; also triggered immediately by the **anti-lurk rule** whenever `<= 2` rocks remain for `> 14 s`. Fires player-aimed shots via shortest toroidal vector, with angular spread tightening from `+-14 deg` at `0` pts down to `+-2.5 deg` at `>= 35,000` pts.
- **`HUNTER_CLUSTER` (`SUPER BLASTER` Wave 3+, `300` pts):** Inspired by *Asteroids Deluxe* Killer Satellites. `18 u` hex satellite drifting at `75 u/s`; when destroyed, splits into `3` aggressive **`HUNTER_DRONE`** units (`150` pts each, `145 u/s`) that steer toward the player with a capped turn rate (`150 deg/s`) so sharp thrust turns let players kite and pick them off.
- **`MINE_LAYER` (`SUPER BLASTER` Sector 2+, `350` pts):** Traverses the mid-arena laying up to `3` proximity **`SPACE_MINE`** hazards (`100` pts, `1.2 s` arming delay, triggers a `42 u` blast if approached or shot).
- **Asteroid-vs-Raider Collisions:** Drifting rocks collide with and destroy Saucers (`SaucerDestroyed`), creating authentic chaotic multi-hazard moments.

### 3.6 Cosmic Sectors, 4 Bosses, Warp Tunnel Bonus & Loop 2+ (`SectorCatalog.kt`, `BossAndWarpSystem.kt`)
`SUPER BLASTER` spans **4 Sectors x 4 Waves** (`16` handcrafted stages) followed by endless **Veteran Loop 2+** (`+15%` rock speed, `+20%` boss HP, denser Cryo/Ferrite mixes):

| Sector | Name & Palette | Asteroid & Raider Mix | Wave 4 Sector Boss (`BossAndWarpSystem.kt`) |
|---|---|---|---|
| **1** | **Kepler Belt** | `BASALT` + intro `FERRITE`; Scout/Ace Saucers; Wave 3 Hunter Cluster | **Ironclad Harvester** (`42 HP` core + two `14 HP` side turrets; periodically ejects Medium Basalt boulders) |
| **2** | **Glacier Rift** | `BASALT` + `CRYO` + `FERRITE`; Mine Layers + Saucers | **Cryo Prism Core** (`56 HP`; 3 rotating frost-beam emitters, Cryo shard volleys, cycling crystal shield) |
| **3** | **Forge Nebula** | Heavy `FERRITE` + `CRYO`; Hunter Clusters + Ace Saucers | **Dreadnought Saucer** (`72 HP`; twin-ring command UFO firing radial plasma sweeps + launching Hunter micro-drones) |
| **4** | **Singularity Rim** | Full dense mix of all 3 materials and all raider classes | **Apex Gravity Well** (`92 HP`; 3 orbiting shield pylons to shatter first, subtle radial pull pulse in Phase 2, spiral barrage in Phase 3) |

- **Warp Tunnel Bonus Stage (`18.0 s` between Sectors):** Inspired directly by *Stardust* / *Super Stardust*. Renders concentric zooming 2D pseudo-3D corridor rings while the ship glides across `(x, y)` dodging ore barrier gates and blasting oncoming `warp_crystal_pod` targets (`+250` pts each) and collecting Bonus Cores (`+500` pts; collecting `>= 8` cores awards `+1 Nova Bomb`). Zero life loss - grazing a barrier gate only bounces the ship and trims the bonus streak.

### 3.7 Scoring, Extra Lives, Drops & Save Codec (`AstroSaveCodec.kt`)
- **Extra Lives:** Awarded every `10,000` points in `CLASSIC 1979`, or at `10,000` then every `15,000` points in `SUPER BLASTER`, capped at `5` reserve ships.
- **5 Collectible Drops (`SUPER BLASTER`, `10.0 s` TTL, blink last `2.5 s`, gentle `35 u/s` drift):** `WEAPON_UP`, `SHIELD_CELL` (`+60%` shield energy), `NOVA_BOMB`, `OVERDRIVE` (`8.0 s` rapid-fire), and `SCORE_GEM` (`+500 * comboMultiplier`).
- **Corruption-Safe Persistence (`AstroSaveCodec.kt`):** Pure-Kotlin key/value codec with clamping and safe defaults for `superBlasterHighScore`, `classicHighScore`, `highestSector`, `soundEnabled`, `audioMode`, `hapticsEnabled`, `controlScheme`, `autoFireEnabled`, and `reducedMotion`.

---

## 4. 16-Bit Art Direction, Asset Manifest & Audio Pipeline

Follow `/Users/guy/dev/android/games/common_ui/ASSET_PIPELINE.md` strictly so every visual and audio asset is cohesive, 100% original, and QA-verified prior to integration.

### 4.1 Visual Asset Direction & Processing (`scripts/process_sprites.py`)
- **Unified Style Prefix (`image-generator` subagents):**
  > `1990s 16-bit Amiga/SNES arcade space shooter pixel art, crisp dark outlines, luminous metallic and crystalline sci-fi shading, high-contrast silhouettes, strictly NO text, NO letters, NO numbers, NO watermarks, NO UI chrome.`
- **Chroma-Key Rules:** All foreground sprites generated `1:1` on flat solid `#FF00FF` magenta with generous margins, zero floor shadows, player ship oriented **facing RIGHT (`0 deg`)**, and **strictly no pink or magenta anywhere on hulls, crystals, explosions, or lasers** (use cyan, ice-blue, bronze-gold, basalt slate, amber, crimson, and silver).
- **Post-Processing & Contact-Sheet QA:**
  - `scripts/process_sprites.py` runs via `uv run --no-project --with pillow --with numpy` to perform corner-seeded 4-neighbor BFS flood-fill alpha-cut, enclosed interior magenta cutout pass, 2px edge despill, tight-crop + resize, and composite all sprites + backdrop thumbnails onto a **dark checkerboard (`#1C1412` / `#2C201C`)** contact sheet.
  - Visually inspect the contact sheet before Phase 3 to guarantee zero uncut magenta pockets, halos, or clipped edges.

### 4.2 Complete Visual Asset Manifest (`app/src/main/assets/`)
- **4 Widescreen `16:9` Space Backdrops (`sprites/bg_*.png`, `1024 x 576`, `0.68x` attenuated brightness + edge vignette, cover-aspect scaled + 3-layer procedural twinkling starfield):**
  - `bg_kepler_belt.png` (deep indigo-slate asteroid belt nebula)
  - `bg_glacier_rift.png` (glacial cyan-cobalt crystalline rift)
  - `bg_forge_nebula.png` (molten amber-crimson industrial dust nebula)
  - `bg_singularity_rim.png` (abyssal violet-teal accretion horizon)
- **Player Ship & Shield (`sprites/`):**
  - `ship_idle.png`, `ship_thrust_1.png`, `ship_thrust_2.png` (`64` h, facing RIGHT), `shield_hex.png` (`84` h cyan hexagonal energy shield)
- **Elemental Asteroids (`sprites/`, 3 sizes x 3 materials):**
  - `rock_basalt_l.png` (`76`), `rock_basalt_m.png` (`48`), `rock_basalt_s.png` (`30`)
  - `rock_cryo_l.png` (`76`), `rock_cryo_m.png` (`48`), `rock_cryo_s.png` (`30`)
  - `rock_ferrite_l.png` (`76`), `rock_ferrite_m.png` (`48`), `rock_ferrite_s.png` (`30`)
- **Raiders & Hazards (`sprites/`):**
  - `saucer_large.png` (`52`), `saucer_small.png` (`34`), `hunter_cluster.png` (`48`), `hunter_drone.png` (`28`), `mine_layer.png` (`48`), `space_mine.png` (`26`)
- **4 Sector Bosses (`sprites/`):**
  - `boss_harvester.png`, `boss_cryo_prism.png`, `boss_dreadnought.png`, `boss_singularity.png` (`160-180` px)
- **Drops, Warp Pods, Projectiles & VFX (`sprites/`):**
  - `drop_weapon.png`, `drop_shield.png`, `drop_nova.png`, `drop_overdrive.png`, `drop_gem.png` (`34` h)
  - `warp_crystal_pod.png` (`44` h)
  - `shot_pulse.png`, `shot_plasma.png`, `shot_enemy.png` (`20-28` px)
  - `fx_explosion_1.png`, `fx_explosion_2.png`, `fx_explosion_3.png` (`64` h)
- **Branding, Fonts & System Splash:**
  - `fonts/arcade_ui.fnt` + `fonts/arcade_ui.png` (tabular monospace numerals + UI glyphs)
  - `images/happy_puppy_logo.png` (copied from `/Users/guy/dev/android/common/puppy_logo_w_word.png` for `INTRO` & `ABOUT`)
  - `res/drawable-xxxhdpi/splash_branding_happy_puppy.webp` (`800x320`) + `values/styles.xml` `#0B1020` Android 12+ system splash + adaptive vector launcher icon (`res/mipmap-anydpi-v26/`).

### 4.3 Audio Manifest (`scripts/generate_sfx.py`)
Synthesize all audio as `22050 Hz` 16-bit mono PCM `.wav` files and verify every asset with `ffmpeg -af volumedetect`:
- **24 Peak-Normalized SFX (`-0.7 dB` peak):**
  1. `heartbeat_lo.wav` (deep Atari 555-timer thump low pulse)
  2. `heartbeat_hi.wav` (Atari 555-timer thump upper pulse)
  3. `thruster_loop.wav` (filtered white-noise rocket rumble loop; stopped cleanly on release/pause/death)
  4. `saucer_large_loop.wav` (low NE566 VCO warble loop)
  5. `saucer_small_loop.wav` (high frantic VCO saucer whine loop)
  6. `laser_pulse.wav` (snappy classic descending capacitor-discharge zip)
  7. `twin_lance.wav` (punchy dual harmonic bolt)
  8. `spread_shot.wav` (wide crisp 3-bolt burst)
  9. `plasma_overdrive.wav` (heavy bassy piercing plasma blast)
  10. `saucer_shot.wav` (distinct alien pew cue)
  11. `rock_explode_large.wav` (deep booming asteroid fracture)
  12. `rock_explode_medium.wav` (mid crunchy rock split)
  13. `rock_explode_small.wav` (crisp tight debris pop)
  14. `cryo_shatter.wav` (bright crystalline ice shatter chime)
  15. `ferrite_clang.wav` (metallic anvil ricochet on Ferrite hit 1)
  16. `shield_bounce.wav` (elastic electromagnetic deflection ping)
  17. `hyperspace_warp.wav` (sci-fi phase-shift vanish and re-entry sweep)
  18. `nova_bomb.wav` (screen-wide sub-bass EMP shockwave)
  19. `mine_beep.wav` (short high proximity arming chirp)
  20. `powerup_pickup.wav` (bright ascending 16-bit pickup chord)
  21. `extra_life.wav` (classic 1-UP arcade arpeggio)
  22. `boss_explode.wav` (multi-stage seismic boss detonation)
  23. `player_die.wav` (dramatic retro ship explosion)
  24. `ui_click.wav` (crisp UI button tap)
- **4 Peak-Normalized Music Tracks (`-6.0 dB` peak):**
  1. `music/title_theme.wav` (heroic 16-bit Amiga synthwave space anthem)
  2. `music/sector_theme.wav` (driving *Super Stardust*-inspired techno/arpeggio loop)
  3. `music/boss_theme.wav` (urgent syncopated multi-phase boss track)
  4. `music/warp_theme.wav` (fast euphoric warp-tunnel bonus track)

---

## 5. Landscape Controls, Option A Dark-First UI & Accessibility

### 5.1 Pointer-Isolated Multi-Touch & Keyboard Controls (`AstroInputController.kt`)
- **Default Scheme (`TWIN_THRUST`):**
  - Left thumb zone (`x < worldWidth * 0.45f`): Floating/anchored virtual stick (`outerRadius = 64 u`, `12%` deadzone). Pulling the stick smoothly rotates the interceptor toward the stick angle (`245 deg/s`) and applies proportional Newtonian thrust whenever `magnitude > 0.25`.
  - Right thumb zone (pointer-isolated by `pointerId`): `FIRE` button (`r = 40 u`, hold for rapid fire), `SHIELD` (hold, `r = 32 u`, in `SUPER BLASTER`) or `HYPER` (tap, `r = 32 u`, in `CLASSIC 1979`), and `NOVA` (`r = 28 u`, visible when `novaBombs > 0` in `SUPER BLASTER`). All touch targets exceed `>= 48 u` with `>= 12 u` edge separation.
  - Optional **`Auto-Fire`** toggle in Settings lets players focus purely on Newtonian drift, Shield timing, and dodging.
- **Alternative Scheme (`CLASSIC_BUTTONS`):**
  - Left-hand `ROT L` and `ROT R` tactile pads (`68 x 62 u`); right-hand `THRUST`, `FIRE`, `SHIELD` / `HYPER`, and `NOVA` buttons.
- **Hardware Keyboard Bindings:** `A`/`D` or Left/Right rotate, `W`/Up thrust, `Space`/`Z` fire, `Shift`/`S`/Down shield or hyperspace, `X`/`E` Nova bomb, `P`/`Esc`/Android `BACK` pause/resume cleanly.

### 5.2 HappyPuppyApps Option A Dark-First UI & Modals (`AstroHudAndModals.kt`)
Follow `/Users/guy/dev/android/games/common_ui/STANDARDS.md`:
- **Shared Palette Tokens:**
  - `bg_canvas = #0B1020`, `surface_hud = #11182C` (95% alpha), `surface_card_elevated = #18223D`, `border_subtle = #2B3A5C`, `scrim_modal = #070B16` (72% alpha), `text_primary = #F8FAFC`, `text_secondary = #94A3B8`, `accent_primary = #22D3EE`, `accent_warn = #F59E0B`, `accent_danger = #FB7185`, `accent_success = #34D399`.
- **Automated WCAG Contrast Verification:** `SaveCodecAndContrastTest.kt` asserts `>= 4.5:1` contrast for all text/background pairs and `>= 3.0:1` for UI accent tokens.
- **Compact Top HUD Bar (`56` u height, inset clear of cutouts):** Tabular numerals for `SCORE`, `HI`, `SECTOR-WAVE` (or `WAVE` in Classic), Shield bar + Combo badge (`2x..8x`) + Nova pips (Super Blaster), Lives mini-ships (`<= 5`), and `>= 48` u `PAUSE` button in top-right.
- **Title Launch Card (`READY`):** Mode toggle (`SUPER BLASTER` vs `CLASSIC 1979`) showing per-mode High Scores, **`LAUNCH MISSION`** primary CTA, **`SETTINGS`**, and **`HOW TO PLAY`** (1 concise card covering inertia, elemental rocks, Shield/Hyperspace, and Warp Tunnels).
- **Modal Overlays (`PAUSED`, `SECTOR_CLEAR`, `WARP_SUMMARY`, `GAME_OVER`):** Centered `radius_lg = 16`, `maxWidth = 420`, `24` inner padding over `72%` dark scrim, consuming 100% of pointer events with zero touch passthrough.
- **Auto-Pause Lifecycle:** `ApplicationAdapter.pause()` and Android `BACK` transition `PLAYING -> PAUSED` immediately and silence all 3 looping SFX (`thruster_loop`, `saucer_large_loop`, `saucer_small_loop`) plus active BGM.
- **Settings Screen (Option A Grouped Cards - Every Toggle Wired):**
  1. **Audio & Feedback:** Sound Effects (`On/Off`), Audio Mode (`16-Bit Amiga` / `Arcade Heartbeat` / `Music Off`), Haptics (`On/Off`).
  2. **Controls & Gameplay:** Control Scheme (`Twin-Thrust Stick` / `Classic Buttons`), Auto-Fire (`On` / `Off`).
  3. **Accessibility:** Reduced Motion / Screen Shake (`Off` / `On`, OR'd with system `ANIMATOR_DURATION_SCALE == 0`).
  4. **Data & About:** Reset High Scores (guarded by confirmation dialog with **`Cancel`** safe default) and **About Astro Blaster** (`versionName (versionCode)`, Happy Puppy badge, `"Offline-first - No data collected"`, MIT License info).
- **System Splash & Studio Intro (`StartupSplashController.kt`):** Android 12+ system splash (`#0B1020`, vector icon, `splash_branding_happy_puppy.webp`), transitioning cleanly into the `~1.1 s` tap-to-skip Happy Puppy Presents + Astro Blaster intro.

---

## 6. Kotlin + libGDX Architecture & Exact File Layout

```text
/Users/guy/dev/android/games/astro-blaster/
├── AGENTS.md
├── CLAUDE.md -> AGENTS.md
├── LICENSE                                  # MIT License (Copyright (c) 2026 guyguy2)
├── README.md
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/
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
        │   │   ├── music/                   # title_theme, sector_theme, boss_theme, warp_theme
        │   │   ├── sfx/                     # 24 peak-normalized WAV SFX
        │   │   └── sprites/                 # Backdrops, ships, rocks, raiders, bosses, drops, VFX
        │   ├── res/                         # Adaptive launcher icon + #0B1020 splash theme + strings.xml
        │   └── java/com/happypuppy/astroblaster/
        │       ├── AndroidLauncher.kt       # Splash hold, edge-to-edge dark bars, ANIMATOR_DURATION_SCALE
        │       ├── AstroBlasterGdxGame.kt   # Thin ApplicationAdapter, ExtendViewport(960, 540), lifecycle
        │       ├── sim/                     # 100% PURE KOTLIN (zero android.* / com.badlogic.gdx.* imports)
        │       │   ├── AstroModels.kt       # GameMode, GamePhase, RockMaterial, RockSize, DropType, SimEvent, HudState
        │       │   ├── ToroidalMath.kt      # wrapX/Y, shortest toroidal delta & squared distance helpers
        │       │   ├── ShipPhysics.kt       # Newtonian thrust/drag, safe center respawn, adaptive Heartbeat
        │       │   ├── AsteroidSystem.kt    # Basalt/Cryo/Ferrite HP, perimeter spawns, momentum-preserving splits
        │       │   ├── WeaponAndUtilitySystem.kt # 4 Weapon tiers, 4-shot Classic cap, Shield, Hyperspace, Nova, Combo
        │       │   ├── RaiderAiSystem.kt    # Large/Small Saucers, score-scaled aim, anti-lurk, Hunter Clusters, Mine Layers
        │       │   ├── SectorCatalog.kt     # 4 Cosmic Sectors x 4 Waves, Loop 2+ scaling, boss configs
        │       │   ├── BossAndWarpSystem.kt # 4 multi-phase Sector Bosses + 18s 2D Warp Tunnel bonus stage
        │       │   ├── AstroSimulation.kt   # Core 60 Hz collision loop, drops, extra lives, asteroid-saucer hits
        │       │   ├── AstroEngine.kt       # Fixed-timestep accumulator + event buffer + dirty HUD snapshot
        │       │   └── AstroSaveCodec.kt    # Corruption-safe high score & settings codec
        │       ├── render/
        │       │   ├── AstroSprites.kt      # Texture loader & centralized dispose()
        │       │   ├── StarfieldRenderer.kt # Cover-aspect sector backdrop + 3-layer parallax starfield + Warp rings
        │       │   └── AstroRenderer.kt     # Painter's order, ghost-wrap seam rendering, pooled particles, GL_BLEND
        │       ├── input/
        │       │   └── AstroInputController.kt # Pointer-isolated Twin-Thrust stick, Classic pads, Nova/Shield, keys
        │       ├── audio/
        │       │   └── AstroAudioController.kt # Cooldown SFX pool, 3 looping channels, 3 music modes, haptics
        │       ├── ui/
        │       │   ├── GameUiPrimitives.kt  # Option A dark-first HUD bar, modal cards, buttons, hit-testing
        │       │   ├── StartupSplashController.kt # Tap-to-skip Happy Puppy intro controller
        │       │   └── AstroHudAndModals.kt # HUD, Mode Select Title, How To Play, Pause, Warp, Settings, About
        │       └── data/
        │           └── GameRepository.kt    # Local Preferences (Super Blaster / Classic scores, audio mode, toggles)
        └── test/java/com/happypuppy/astroblaster/sim/
            ├── ToroidalAndShipPhysicsTest.kt    # Wrapping deltas, inertia drag, safe respawn, Heartbeat tempo ramp
            ├── AsteroidMaterialAndSplitTest.kt  # Basalt/Cryo/Ferrite HP, momentum splits, perimeter spawn safety
            ├── WeaponsShieldHyperspaceTest.kt   # 4-shot Classic cap, 4 Deluxe tiers, Shield drain/bounce, Hyperspace, Nova
            ├── RaiderAiAndHeartbeatTest.kt      # Large/Small Saucer aim scaling, anti-lurk, Hunter split, Mine arming
            ├── SectorBossAndWarpTest.kt         # All 4 Sector Bosses, Warp Tunnel Nova reward, Loop 2+ scaling
            └── SaveCodecAndContrastTest.kt      # Corruption-safe codec + WCAG >= 4.5:1 / >= 3.0:1 contrast checks
```

---

## 7. Phased Implementation & Verification Plan

### Phase 1: Repository Scaffold, Pure-Kotlin Simulation & JVM Tests
1. Create `/Users/guy/dev/android/games/astro-blaster/` with Gradle `9.9.2` / AGP `9.5.2` / libGDX `1.14.2` config (`targetSdk = 36`, `copyAndroidNatives`, `useLegacyPackaging = false`, `proguard-rules.pro`, `gradle-daemon-jvm.properties` JDK 21), `AGENTS.md`, `CLAUDE.md -> AGENTS.md`, MIT `LICENSE`, and sync shared skills.
2. Implement all `sim/` modules (`AstroModels.kt`, `ToroidalMath.kt`, `ShipPhysics.kt`, `AsteroidSystem.kt`, `WeaponAndUtilitySystem.kt`, `RaiderAiSystem.kt`, `SectorCatalog.kt`, `BossAndWarpSystem.kt`, `AstroSimulation.kt`, `AstroEngine.kt`, `AstroSaveCodec.kt`) with zero Android or libGDX imports.
3. Write `>= 40` deterministic JVM unit tests across the 6 test suites verifying toroidal collisions, Classic vs Super Blaster drag, adaptive Heartbeat tempo acceleration, Basalt/Cryo/Ferrite durability and splits, 4-shot Classic cap vs 4 Deluxe tiers, Energy Shield bounce/recharge, Hyperspace overload/cooldown, Nova EMP clear, Small Saucer score-scaled aiming + anti-lurk, Hunter Cluster splits, Mine Layer arming, all 4 Sector Bosses + Warp Tunnel + Loop 2+, save codec resilience, and WCAG contrast.

### Phase 2: Custom 16-Bit Art, Contact-Sheet QA & Normalized Audio
1. Launch parallel `image-generator` subagents using the unified 16-bit Amiga/SNES space shooter prefix to generate the 4 widescreen sector backdrops, ship/thruster/shield sprites, all 9 elemental asteroid sprites, raiders/mines, 4 sector bosses, 5 drops, warp crystal pod, projectiles, and explosion frames.
2. Run `scripts/process_sprites.py` for corner BFS alpha-cut, interior cutout, 2px magenta despill, tight-crop/resize, and dark checkerboard contact-sheet rendering; visually inspect the contact sheet and regenerate any sprite showing magenta pockets, halos, or clipped silhouettes.
3. Copy `/Users/guy/dev/android/common/puppy_logo_w_word.png` to `assets/images/happy_puppy_logo.png` and wire `arcade_ui.fnt/.png` plus adaptive launcher and `#0B1020` splash resources.
4. Run `scripts/generate_sfx.py` to synthesize all `24` SFX (`-0.7 dB` peak) and `4` music tracks (`-6.0 dB` peak) and verify loudness on every `.wav` file with `ffmpeg -af volumedetect`.

### Phase 3: Rendering, Multi-Touch Controls, Audio & Option A UI
1. Implement `AstroSprites.kt`, `StarfieldRenderer.kt` (cover-aspect backdrops + 3-depth parallax starfield + Warp Tunnel rings), and `AstroRenderer.kt` (strict painter's order, ghost-wrap rendering across toroidal edges, pooled thruster/spark/EMP VFX, `GL_BLEND` hygiene, zero per-frame allocations).
2. Implement `AstroInputController.kt` (pointer-isolated Twin-Thrust stick, Classic Buttons toggle, Shield/Hyperspace/Nova triggers, hardware keyboard), `AstroAudioController.kt` (cooldown SFX pool, `thruster_loop`/`saucer_large_loop`/`saucer_small_loop` lifecycle, adaptive Heartbeat, 3 music modes, haptics, `reducedMotion` trauma gate), `GameUiPrimitives.kt`, `StartupSplashController.kt`, `AstroHudAndModals.kt`, `GameRepository.kt`, `AstroBlasterGdxGame.kt`, and `AndroidLauncher.kt`.

### Phase 4: Full Verification Gate, `Pixel_10` Smoke Test & Local Commit
1. Run full Gradle verification:
   ```bash
   JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
     ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
   ```
2. Verify `16 KB` ELF page alignment (`align 2**14` or `2**16`) on all `lib/arm64-v8a/*.so` and `x86_64` entries inside `app-release.apk` via `llvm-objdump -p`.
3. Install and smoke-test `app-release.apk` on `Pixel_10` (`-s emulator-5564`):
   - Measure cold start via `am start -W`.
   - Exercise Title (`SUPER BLASTER` vs `CLASSIC 1979`), active Newtonian drift & wrap combat, Shield bounce & Nova bomb, Hyperspace jump, Boss encounter & Warp Tunnel bonus stage, Pause/Resume + `HOME` auto-pause (confirming thruster/saucer loops silence cleanly), Settings (`Arcade Heartbeat` audio mode, `Classic Buttons` layout, `Reduced Motion`), and About screen.
   - Confirm clean `logcat` (zero crashes/ANRs/OpenGL errors) and capture verified screenshots into `screenshots/`.
4. Write `README.md` with screenshot gallery, Asteroids/Blasteroids/Super Stardust heritage summary, architecture tree, and `[MIT](LICENSE)` link, then initialize local git and commit verified changes cleanly on `main` (never push to remote or publish to Google Play without explicit approval).
