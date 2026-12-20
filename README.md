# Meteor Blasters

> Play display name: **Meteor Blasters** (repo: `meteor-blitz`, package: `com.happypuppy.meteorblitz`).

A 16-bit libGDX (Kotlin) spiritual successor to Atari's 1979 *Asteroids* and 1981 *Asteroids Deluxe*, Amiga *Blasteroids* / *Stardust* / *Super Stardust*, and PC *Comet Busters!*, featuring both **SUPER BLITZ** and **CLASSIC 1979** arcade modes.

## Gameplay & Arcade Heritage

- **Two Distinct Modes (`SUPER BLITZ` & `CLASSIC 1979`):**
  - **SUPER BLITZ (Default):** 4 cosmic sectors (`Kepler Belt`, `Glacier Rift`, `Forge Nebula`, `Singularity Rim`) x 4 waves with endless Veteran Loop 2+ scaling, 3 elemental asteroid materials (`BASALT`, `CRYO`, `FERRITE`), 4 upgradable weapon tiers + Overdrive, rechargeable Energy Shield with radial rock deflection, Nova Smart Bomb EMP waves, `1x..8x` Combo Multiplier, `Hunter Clusters`, `Mine Layers`, 4 multi-phase Sector Bosses, and 18-second 2D Warp Tunnel bonus corridors.
  - **CLASSIC 1979:** Near-frictionless vacuum drift (`0.992^dt`), strict `4`-shot active bullet cap, `BASALT`-only asteroids, panic **Hyperspace** random jump (`8%` overload risk), Large/Small Saucers with score-scaled aiming and anti-lurk pressure, extra ship every `10,000` points, and its own separate persisted high score.
- **Adaptive Howard Delman-Inspired Heartbeat & 16-Bit Amiga Audio:**
  - Accelerating 2-tone `555`-timer Heartbeat (`0.95 s` down to `0.22 s`) plus 24 peak-normalized (`-0.7 dB`) PCM `.wav` SFX and 4 Amiga synth tracks (`-6.0 dB` peak).
  - Three Audio Modes in Settings: `16-Bit Amiga`, `Arcade Heartbeat`, and `Music Off`.
- **Responsive Landscape Controls & Option A Dark-First UI:**
  - `ExtendViewport(960, 540)` Y-up with cover-aspect sector backdrops (zero pillarboxes on `20:9` displays), 3-layer parallax starfield, ghost-wrap toroidal seam rendering (`960 x 484` playfield), and `ScissorStack` HUD isolation.
  - Pointer-isolated **Twin-Thrust Stick** and **Classic Buttons** (`ROT L` / `ROT R` / `THR` / `FIRE` / `SHD` or `HYP` / `NOVA`), optional `Auto-Fire`, hardware keyboard bindings, and `Reduced Motion` support.
  - Auto-pauses cleanly on Android `HOME` / `onPause()` and silences all looping thruster and saucer channels.

## Screenshots

| Title & Mode Select | Super Blitz Combat |
|---|---|
| ![Title Screen](screenshots/01_title_super_blaster.png) | ![Super Blitz Gameplay](screenshots/02_gameplay_super_blaster.png) |

| Classic 1979 & Classic Pads | Pause Overlay (Auto-Pause) |
|---|---|
| ![Classic 1979 Mode](screenshots/06_classic_1979.png) | ![Pause Modal](screenshots/03_pause_overlay.png) |

| Settings | About |
|---|---|
| ![Settings Modal](screenshots/04_settings.png) | ![About Modal](screenshots/05_about.png) |

## Architecture

- `app/src/main/java/com/happypuppy/meteorblitz/sim/`: 100% pure-Kotlin deterministic simulation (`AstroModels`, `ToroidalMath`, `ShipPhysics`, `AsteroidSystem`, `WeaponAndUtilitySystem`, `RaiderAiSystem`, `SectorCatalog`, `BossAndWarpSystem`, `AstroSimulation`, `AstroEngine`, `AstroSaveCodec`) with zero `android.*` or `com.badlogic.gdx.*` imports.
- `app/src/main/java/com/happypuppy/meteorblitz/render/`: `AstroSprites`, `StarfieldRenderer`, and `AstroRenderer` (zero per-frame heap allocations, pooled particles/explosions/popups).
- `app/src/main/java/com/happypuppy/meteorblitz/input/`: `AstroInputController` (pointer-isolated multi-touch + hardware keyboard).
- `app/src/main/java/com/happypuppy/meteorblitz/audio/`: `AstroAudioController` (cooldown-throttled SFX pool, 3 loopable channels, 3 music modes, haptics).
- `app/src/main/java/com/happypuppy/meteorblitz/ui/`: `GameUiPrimitives`, `StartupSplashController` (pure-Kotlin), and `AstroHudAndModals`.
- `app/src/main/java/com/happypuppy/meteorblitz/data/`: `GameRepository` (offline-first local preferences).
- `scripts/`: `process_sprites.py` (BFS `#FF00FF` alpha-cut, interior cutout, 2px despill, contact sheet QA) and `generate_sfx.py` (24 SFX + 4 music tracks).

## Build, Test & Verify

Run Gradle with Android Studio's JBR (`JDK 21`):

```bash
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

Verify `16 KB` ELF page alignment on native `.so` binaries inside `app-release.apk`:

```bash
python3 -c 'import zipfile, subprocess, tempfile
OBJDUMP = "/Users/guy/Library/Android/sdk/ndk/27.0.12077973/toolchains/llvm/prebuilt/darwin-x86_64/bin/llvm-objdump"
with zipfile.ZipFile("app/build/outputs/apk/release/app-release.apk") as z, tempfile.TemporaryDirectory() as d:
    for n in sorted(z.namelist()):
        if n.endswith(".so"):
            p = z.extract(n, d)
            print(n, [l.strip() for l in subprocess.check_output([OBJDUMP, "-p", p], text=True).splitlines() if "LOAD" in l])'
```

Install and launch on the `Pixel_10` emulator (`-s emulator-5564`):

```bash
adb -s emulator-5564 install -r app/build/outputs/apk/release/app-release.apk
adb -s emulator-5564 shell am start -W -n com.happypuppy.meteorblitz/.AndroidLauncher
```

## License

Licensed under the [MIT](LICENSE) License.
