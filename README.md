# Brain Logic: Mind Vault

Package `com.ngstudio.brainlogic`. A brain-logic game: memorise the symbols on a grid of tiles, the vault seals, then a symbol pops up somewhere and you tap its **home** tile. 10,000 levels, 10 game modes, 7 twists, 20 realms, boss vaults, a store, themes, daily play. Fully offline.

The look follows the "Vault HUD" design system from [docs/POLISH_ROUND3.md](docs/POLISH_ROUND3.md): professional tactical style, dark with one accent per theme, chamfered shapes, Orbitron + Chakra Petch, Tactical tiles by default, and a map of sectors and chapter grids.

**New to the code? Start with [docs/DEVELOPER_GUIDE.md](docs/DEVELOPER_GUIDE.md)**: what every file does, how Kotlin and Godot talk, the event protocol, saves, economy, audio, debug tools and step-by-step recipes. The approved product plan is [docs/MASTER_SCRIPT.md](docs/MASTER_SCRIPT.md); its visual design (mascot, saga map, glossy blocks) was replaced in polish round 3, so follow the guide and POLISH_ROUND3 for the look. Sound details are in [sound/README.md](sound/README.md) and the Play text in [store/listing.md](store/listing.md).

| Folder | What it is |
|---|---|
| `vaultcore/` | Pure Kotlin game rules: modes, the 10,000-level forge (`LevelForge`), the difficulty curve, the simulated players (`PlayerModel`), the vault state machine (`VaultRun`), economy, achievements, glyphs. Unit-tested. |
| `app/` | Android app: Jetpack Compose menus and HUD (`ui/`), saves (`data/Save.kt`), audio (`audio/Sound.kt`), the ad gate (`ads/`), and the Godot bridge (`godot/Playfield.kt`). |
| `godot/` | Godot 4.7.2 playfield: shaders (`shaders/`), board, blocks, effects, realms, vault door (`scripts/`). Kotlin runs the game; Godot draws it and reports taps. |
| `art/` | `art/pack.py` turns the Godot renders in `art/out` into launcher icons, store icon, feature graphic and store skin previews. |
| `sound/` | `vaultsynth.py` synthesises every sound and music loop (standard library only, all original). |
| `qa/` | Emulator scripts: `build_install.sh`, `tour.sh` (autopilot plays a list of levels and screenshots them). |
| `store/` | Play Store icon, feature graphic, listing text and phone screenshots (the screenshots still show the pre-round-3 design; recapture them before publishing). |
| `docs/` | Developer guide, master script (original plan), polish round 3 script (current design and realme performance work). |

## Common commands
```bash
./gradlew :vaultcore:test                     # builds + validates + simulates all 10,000 levels (~10 s)
tools/godot/build_pck.sh                      # export the Godot playfield into app/godot-assets (run after any change in godot/)
./gradlew :app:assembleDebug                  # debug APK (simulated ads, debug tools)
./gradlew :app:assembleRelease :app:bundleRelease
qa/build_install.sh                           # pack + build + install on the Pixel 9a emulator (emulator-5554)
python3 sound/vaultsynth.py                   # regenerate all audio
tools/godot/bin/Godot.app/Contents/MacOS/Godot --path godot --resolution 1024x1024 --script res://tools/art.gd -- "$(pwd)/art/out" && python3 art/pack.py
```
`tools/godot/bin/Godot.app` is a link to the Godot 4.7.2 editor (not in git). Export templates are not needed.

## How it fits together
- `MainActivity` hosts one `GodotFragment` for the whole process under a `ComposeView`. Menus draw over Godot's calm HUD backdrop in the theme accent; in a vault, Compose is a transparent HUD over the realm scene.
- The Godot container keeps `FOCUS_BLOCK_DESCENDANTS`, otherwise Godot's view swallows the back button.
- `GameSession` owns a `VaultRun`. Godot calls `VaultBridge.frame(delta)` every frame and gets the run's events as JSON; `tap(slot)` sends touches back. A vault only starts after Godot answers `board_ready`, and every `game`/`end` command carries the vault's token, so switching vaults can't clear the wrong board.
- The release Godot engine skips GDScript bounds checks, so `board.gd` ignores events for a board that isn't built. Keep that guard.

## Debug launch extras (debug builds only)
```bash
adb -s emulator-5554 shell am start -n com.ngstudio.brainlogic/.MainActivity --ei playLevel 351 --ez autopilot true
adb -s emulator-5554 shell am start -n com.ngstudio.brainlogic/.MainActivity --ez skipIntro true --es tab store --ei addCoins 5000
adb -s emulator-5554 shell am start -n com.ngstudio.brainlogic/.MainActivity --es play daily        # or blitz
adb -s emulator-5554 shell am start -n com.ngstudio.brainlogic/.MainActivity --ei playLevel 37 --ez autopilot true --ez badpilot true
```
Other extras: `clearTo`, `resetSave`, `screen` (settings, terms, privacy, onboarding). They also work on a running app.

In debug and QA builds the **store is free**: every skin, theme and Tap FX costs nothing and boosts are unlimited (`Save.freeShop`, tied to `DEBUG_TOOLS`). Release builds always charge coins.

## Test devices
Pixel 9a emulator (`emulator-5554`) for QA loops; a realme RMX5313 (Mali-G57, 720×1600) as the low-end target, where vaults hold 56–60 fps. Pass `adb -s <serial>` when several devices are connected.

## Ads
`ads/AdGate.kt`. Debug and QA builds show a simulated 5-second rewarded ad (unlock a locked level, double coins, continue, extra spin). Release builds set `ADS_UNLOCK_ENABLED=false`, which hides every ad button. To add a real provider, implement it in `AdGate.request` and flip the flag; then update the privacy page and the Play data safety form.

## Release signing
Without `keystore.properties` the release build is signed with the debug key (testing only). Add `storeFile`, `storePassword`, `keyAlias`, `keyPassword` before uploading to Play.

## Sizes
Release AAB ≈ 58 MB for both ABIs; a phone downloads ≈ 28 MB (the Godot engine is ~23 MB compressed). Native libraries are 16 KB page-aligned.
