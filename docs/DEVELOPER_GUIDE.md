# Brain Logic: Mind Vault — Developer Guide

This guide explains what is inside the app, how the parts talk to each other, and how to change things safely. Read [README.md](../README.md) for the short version, [MASTER_SCRIPT.md](MASTER_SCRIPT.md) for the original product plan and its status, and [POLISH_ROUND3.md](POLISH_ROUND3.md) for the current "Vault HUD" design and the realme performance work. Where the master script and this guide disagree about the look (mascot, saga map, glossy blocks), this guide and the polish round are current.

---

## 1. The app in one minute

A brain-logic puzzle game for Android. Every level is a **vault**: a grid of HUD-style tiles. The player memorises the symbol on each block, the vault seals, then a symbol pops up in some block and the player must tap the block that symbol **belongs to** (its "home"), not the block it appears in. The game has 10,000 generated levels, 10 modes, 7 twists ("modifiers"), boss vaults, 20 visual realms, a store, themes, daily play and achievements. It is fully offline.

| | |
|---|---|
| Package | `com.ngstudio.brainlogic` |
| Languages | Kotlin 2.2 (app + rules), GDScript and Godot shaders (playfield), Python (sound and art tools) |
| UI | Jetpack Compose (Material3 BOM 2026.02) for every menu, dialog and HUD, in the "Vault HUD" design system (dark, one accent per theme, chamfered shapes, Orbitron + Chakra Petch) |
| Playfield renderer | **Godot 4.7.2** embedded as an Android library (`org.godotengine:godot:4.7.2.stable`), Compatibility renderer (OpenGL ES 3) |
| SDK | minSdk 26, targetSdk / compileSdk 37, AGP 9.4, Gradle 9.6, JVM 17 |
| Orientation | Portrait, immersive full screen |
| Permissions | `VIBRATE` only (INTERNET and others are removed in the manifest) |
| Network / data | None. Progress is one JSON file on the device |
| Size | Release AAB ≈ 58 MB (both ABIs); per-phone download ≈ 28 MB |

---

## 2. Getting started

**You need:** Android Studio (or JDK 17+ and the Android SDK with platform 37), and the **Godot 4.7.2 editor** if you change anything in `godot/`. The repo expects the editor at `tools/godot/bin/Godot.app` (a link, not committed) or a path in `GODOT_BIN`. No Godot export templates are needed.

```bash
./gradlew :vaultcore:test            # game-rule tests, including all 10,000 levels (~10 s)
tools/godot/build_pck.sh             # export the Godot playfield into app/godot-assets/
./gradlew :app:assembleDebug         # debug APK
./gradlew :app:assembleRelease :app:bundleRelease
qa/build_install.sh                  # pack + build + install on the emulator (emulator-5554)
```

**Important:** the APK only contains what is in `app/godot-assets/`. After **any** change under `godot/`, run `tools/godot/build_pck.sh` (or `qa/build_install.sh`) or the app keeps the old playfield.

Testing has been done on the **Pixel 9a emulator** (`Pixel_9a` AVD, Android 15, 16 KB page size, 1080×2424) and on a **realme RMX5313** (Android 16, Mali-G57, 720×1600), which is the low-end performance target. The QA scripts target `emulator-5554`; always pass `adb -s <serial>` when more than one device is connected.

---

## 3. Repository map

| Path | What it is |
|---|---|
| `vaultcore/` | Pure Kotlin module (no Android). All game rules: models, level generator, difficulty, simulated players, the vault state machine, economy, achievements, glyph shapes. Unit-tested. |
| `app/` | The Android app. Compose UI, saves, audio, ads gate, the Godot host and bridge. Depends on `:vaultcore`. |
| `app/godot-assets/` | **Generated.** The exported Godot project, added as an extra APK assets root. Never edit by hand. |
| `godot/` | The Godot 4.7.2 project that draws the playfield (scripts, shaders, dev tools). |
| `art/` | `pack.py` turns Godot renders in `art/out/` into launcher icons, the store icon, feature graphic and store skin previews. |
| `sound/` | `vaultsynth.py` synthesises every sound effect and music loop (standard library only). Output goes to `app/src/main/res/raw/`. |
| `qa/` | Emulator helpers: `build_install.sh`, `tour.sh`. |
| `store/` | Play listing text, icon, feature graphic, screenshots. |
| `docs/` | This guide, the master script (original plan) and the polish round 3 script (current design). |
| `tools/godot/build_pck.sh` | Exports `godot/` with the headless editor into `app/godot-assets/`. |

### 3.1 `vaultcore` — game rules (`vaultcore/src/main/kotlin/com/ngstudio/brainlogic/core/`)

| File | Responsibility |
|---|---|
| [Model.kt](../vaultcore/src/main/kotlin/com/ngstudio/brainlogic/core/Model.kt) | Core types: `Mode`, `Modifier`, `Skill`, `Label`, `Cue`, `Interlude` (`Swaps`, `Spin`, `Reseal`), `Round`, `PhaseSpec`, `LevelSpec`, `LevelKind`, and `Grid` geometry (board shapes, mirror and spin maps). |
| [LevelForge.kt](../vaultcore/src/main/kotlin/com/ngstudio/brainlogic/core/LevelForge.kt) | Builds any level from its number: hand-written tutorials 1–10, the mode schedule, board sizes, modifiers, cue generation (`PointBuilder`), the pressure tuner, Daily, Blitz and Practice specs. |
| [Difficulty.kt](../vaultcore/src/main/kotlin/com/ngstudio/brainlogic/core/Difficulty.kt) | The difficulty score D(L), the target win-rate curve, fairness thresholds and difficulty tier names. |
| [PlayerModel.kt](../vaultcore/src/main/kotlin/com/ngstudio/brainlogic/core/PlayerModel.kt) | Simulated players (novice, average, skilled, and a "crowd" of average variants), per-cue success probabilities, exact win probability, Monte Carlo. |
| [VaultRun.kt](../vaultcore/src/main/kotlin/com/ngstudio/brainlogic/core/VaultRun.kt) | **The game itself**: a time-driven state machine that plays a `LevelSpec`, takes taps and emits JSON events. |
| [Economy.kt](../vaultcore/src/main/kotlin/com/ngstudio/brainlogic/core/Economy.kt) | Store catalog (`Catalog`) and coin rewards (`Rewards`). |
| [Achievements.kt](../vaultcore/src/main/kotlin/com/ngstudio/brainlogic/core/Achievements.kt) | The 60 achievements and the metrics they track. |
| [Glyphs.kt](../vaultcore/src/main/kotlin/com/ngstudio/brainlogic/core/Glyphs.kt) | The 16 original glyph icons as SVG path data (single source for Compose and Godot). |
| [Palette.kt](../vaultcore/src/main/kotlin/com/ngstudio/brainlogic/core/Palette.kt) | Color Clash colours and patterns; the 20 realms. |
| [Rng.kt](../vaultcore/src/main/kotlin/com/ngstudio/brainlogic/core/Rng.kt) | Deterministic SplitMix64 random generator (same level number → same vault on every device). |

Tests (`vaultcore/src/test/...`): `LevelForgeTest` (all 10,000 levels valid and fair, writes `vaultcore/build/levels_audit.csv`), `SimulationTest` (Monte Carlo bands, economy pacing, achievement ids, **glyph export**), `VaultRunTest` (bots play real levels), `BotTimingTest` (the in-app autopilot gets 3 stars).

### 3.2 `app` — Android (`app/src/main/java/com/ngstudio/brainlogic/`)

| File | Responsibility |
|---|---|
| [BrainLogicApp.kt](../app/src/main/java/com/ngstudio/brainlogic/BrainLogicApp.kt) | Application: loads `Save`, starts `Sound`. |
| [MainActivity.kt](../app/src/main/java/com/ngstudio/brainlogic/MainActivity.kt) | Single activity. Hosts the `GodotFragment` under a `ComposeView`, splash, immersive mode, audio focus, debug launch extras. |
| [godot/Playfield.kt](../app/src/main/java/com/ngstudio/brainlogic/godot/Playfield.kt) | `Playfield` (engine state + commands to Godot) and `VaultBridge` (the Godot plugin Godot calls into). |
| [game/GameSession.kt](../app/src/main/java/com/ngstudio/brainlogic/game/GameSession.kt) | One vault being played: wraps `VaultRun`, steps it from Godot frames, plays sounds/haptics per event, publishes the HUD state, autopilot, rewards at the end. Also `GameRequest`, `Hud`, `Outcome`. |
| [data/Save.kt](../app/src/main/java/com/ngstudio/brainlogic/data/Save.kt) | All persistent state (progress, coins, items, settings, stats, daily systems, achievements) in `files/save.json`. Also `freeShop` (debug builds: the store is free). |
| [audio/Sound.kt](../app/src/main/java/com/ngstudio/brainlogic/audio/Sound.kt) | `Sound` (SoundPool SFX + haptics) and `Music` (decoded PCM loops mixed live on an AudioTrack). |
| [ads/AdGate.kt](../app/src/main/java/com/ngstudio/brainlogic/ads/AdGate.kt) | Rewarded-ad gate. Simulated in debug/QA, disabled in release. |
| [ui/AppRoot.kt](../app/src/main/java/com/ngstudio/brainlogic/ui/AppRoot.kt) | Root composable: theme, screen switching, Godot mode and music per screen, global overlays (simulated ad, toast). |
| [ui/Nav.kt](../app/src/main/java/com/ngstudio/brainlogic/ui/Nav.kt) | Tiny back stack (`Screen` types) plus Home tab and pending dialogs. |
| [ui/theme/VaultTheme.kt](../app/src/main/java/com/ngstudio/brainlogic/ui/theme/VaultTheme.kt) | The 5 app themes (dark, one accent each), fonts (Orbitron display, Chakra Petch body), text helpers `T.display()`, `T.body()`, `T.label()` (wide-tracked caps). |
| [ui/components/Kit.kt](../app/src/main/java/com/ngstudio/brainlogic/ui/components/Kit.kt) | The HUD component kit: `GameButton` (cut corners + diagonal stripes; outlined variants), `RoundButton` (octagon), `GlassPanel` (chamfered, corner brackets), `CoinPill`, `StarRow`, `Bar`, `SegmentBar`, `VToggle`, `SegTabs`, `HudLabel`, `StatsRow`, `HudRings`, `MiniBlock` (HUD tile), `Nuro` (kept under its old name: now an animated HUD core with moods, used on the "opening the vault" card, the lose card, the simulated ad and the profile), `cornerBrackets()`, `hudCut()`. |
| [ui/components/Icons.kt](../app/src/main/java/com/ngstudio/brainlogic/ui/components/Icons.kt) | Hand-drawn vector icons (`Ico` enum, `VIcon`). |
| [ui/dialogs/Dialogs.kt](../app/src/main/java/com/ngstudio/brainlogic/ui/dialogs/Dialogs.kt) | `Modal`, `DialogCard`, level start card, locked vault, simulated ad, daily gift, lucky spin, star chest, confirm. |
| `ui/screens/` | `IntroScreen`, `OnboardingScreen`, `HomeScreen` (top bar, bottom bar), `MapTab`, `ArcadeTab`, `StoreTab`, `ProfileTab`, `GameScreen` (HUD, pause, results), `SettingsScreen`, `LegalScreen`. |

Assets: `app/src/main/assets/fonts/` (Compose and HTML fonts), `assets/legal/` (Terms, Privacy, shared CSS), `assets/licenses/` (OFL texts). Resources: `res/raw/` (all audio), `res/drawable-nodpi/skin_*.webp` (store previews), launcher icons in `res/mipmap-*`.

### 3.3 `godot` — playfield (`godot/`)

| File | Responsibility |
|---|---|
| [scripts/main.gd](../godot/scripts/main.gd) | Entry node. Builds the scene, connects to `VaultBridge`, handles commands from Kotlin, pulls events every frame, warms up shaders, switches menu/game/idle modes. |
| [scripts/board.gd](../godot/scripts/board.gd) | The vault board: layout, block creation, every event's animation, hit-testing touches, cue display, banners, timer bar, hint, shield, ring-crack, win/lose. |
| [scripts/block.gd](../godot/scripts/block.gd) | One tile: shader face, symbol (label or glyph), the dim "?" mark shown while sealed (`qmark`), flip/seal, flash, lit, bump, press, shake. |
| [scripts/fx.gd](../godot/scripts/fx.gd) | Particles in the 6 Tap FX styles, shockwave rings, floating text, screen flash and shake, flying coins, trails. |
| [scripts/backdrop.gd](../godot/scripts/backdrop.gd) | Animated background in a SubViewport at 0.34 of screen resolution (0.25 in battery saver), plus ambient motes. `set_hud(accent)` (calm HUD look for menus), `set_realm()`, `set_overlay()` (HUD dimming in vaults), `set_throttle(n)` (redraw every n-th frame). |
| [scripts/vault_door.gd](../godot/scripts/vault_door.gd) | The "vault cracked" door cinematic. |
| [scripts/decor.gd](../godot/scripts/decor.gd) | Floating blocks behind some menus. |
| [scripts/assets.gd](../godot/scripts/assets.gd) | MSDF fonts (`font` = Orbitron weight 900, `font_wide` = Orbitron 800 with wide tracking for banners, `font_ui` = Chakra Petch Bold), `label_settings()`, particle sprites and glyph textures built at boot from SVG strings. Font files are in `godot/fonts/`. |
| [scripts/realms.gd](../godot/scripts/realms.gd), [skins.gd](../godot/scripts/skins.gd) | Realm palettes and block skin colours. Keep in the same order/ids as the Kotlin side. `Skins.accent` (the app theme's accent, sent by Kotlin) colours the default **Tactical** skin. |
| `scripts/glyph_data.gd` | **Generated** by `SimulationTest.exportGlyphs` from `Glyphs.kt`. Do not edit. |
| `shaders/` | `backdrop` (10 realm looks + style 10 "HUD" for menus + `hud_overlay` for vaults), `block` (skin 10 "Tactical" chamfered HUD tile + 10 other skins, one shared HUD sealed face, glow, shadow), `ring` (timer and shockwave), `door`, `glow`, `holo` (cue scanlines), `glyph` (glyph outer glow). |
| `tools/preview.gd` | Desktop preview: plays scripted events and saves screenshots (scenarios: point, glyph, color, echo, shuffle, door, menu, realms, skins (all 11, sealed and open), race, hint). |
| `tools/art.gd` | Renders the icon layers, store icon, feature graphic and skin previews. |
| `tools/glyph_sheet.gd` | Renders the 16 glyphs on one sheet for checking. |

`tools/*` and `art/*` are excluded from the export.

---

## 4. Architecture

```
MainActivity (FragmentActivity + GodotHost)
 └─ FrameLayout
     ├─ GodotFragment   ← created once per process (Godot can't restart in-process)
     │    └─ godot/main.gd: Backdrop · Decor · World(Board + Fx) · VaultDoor
     └─ ComposeView     ← AppRoot: menus (over the living backdrop) / in-game transparent HUD

Rules:     vaultcore.VaultRun  (pure Kotlin, owns the truth)
Glue:      app GameSession ── VaultBridge (GodotPlugin) ── godot main.gd/board.gd
Storage:   app Save → files/save.json
```

**Kotlin owns the game. Godot only draws it and reports touches.** This keeps the rules unit-testable, lets the autopilot and tests play real levels, and means a renderer bug can't change a result.

### 4.1 Life of one vault

1. The player presses PLAY on a level card. `Nav.push(Screen.Game(GameRequest.Level(n)))`.
2. `GameScreen` creates a `GameSession` (which calls `LevelForge.level(n)` and creates a `VaultRun`), sets `Playfield.session`, starts game music, measures its HUD and sends `game` (with the session **token**, realm, skin, FX and the free board area in pixels).
3. Godot clears and sets up the board for that token and answers with the `board_ready` event. Until then `GameSession.frame()` returns nothing, so no event can arrive before the board exists.
4. Every rendered frame Godot calls `VaultBridge.frame(deltaMs)`. `GameSession` steps `VaultRun`, drains its events, plays the matching sounds and haptics, updates the Compose HUD, and returns the events as a JSON array. `board.gd` animates each event.
5. A touch on a block: `board.gd` hit-tests it, plays a press animation and calls `VaultBridge.tap(slot)`. `VaultRun.tap()` decides hit or miss and emits the result.
6. On `won`, Godot plays the vault door and sends `door_done`; on `lost` it sends `lost_done` (a timer fallback also exists). `GameSession.finish()` records stats and rewards in `Save` and sets `outcome`, which shows the result card.
7. Leaving the screen sends `end` with the same token. Godot ignores an `end` whose token is not the current vault (so Retry/Next can never wipe the new board).

---

## 5. Game rules (`vaultcore`)

### 5.1 Modes and twists

| Mode | Family | First level | Rule |
|---|---|---|---|
| Number Lock | POINT | 1 | Tap the home block of the number shown |
| Letter Lock | POINT | 31 | Same with letters |
| Echo | SEQUENCE | 41 | Repeat a pulsed sequence (some rounds in reverse) |
| Shuffle | POINT | 61 | Sealed blocks swap places before the cues |
| Flash Grid | SEQUENCE | 81 | Tap every block that lit up |
| Glyph Lock | POINT | 101 | 16 original glyphs instead of numbers |
| Count Up | SEQUENCE | 121 | Tap scattered numbers in order; they hide after the first tap |
| Spin | POINT | 151 | The board turns or flips after sealing |
| Color Clash | POINT | 201 | Stroop: tap the block of the **word** (or of the **ink** on "INK" cues) |
| Sum Lock | POINT | 251 | Solve the sum, tap the block holding the answer |

| Modifier | First level | Effect |
|---|---|---|
| Mirror | 301 | Some cues ask for the mirror of the home block |
| Re-seal | 401 | Mid-vault the labels change and must be memorised again |
| No-Go | 501 | Red crossed cue: don't tap until it fades |
| Mixed | 701 | Numbers and letters on one board |
| Drift | 1001 | Sealed blocks float around (visual; hit-testing follows them) |
| Dual | 1301 | Two symbols at once; tap both homes in order |
| Blink | 2001 | Sealed blocks flash fake symbols |

A mode's first 9 levels after its intro are dedicated to it; a new modifier is forced on during its first 9 levels.

### 5.2 How a level is built (`LevelForge.level(n)`)

- **Levels 1–10** are hand-written tutorials (`tutorial()`): `guided = true`, so mistakes cost stars but never the level, the cue stays until answered, and the timer is "soft" (speed bonus only). Level 1 keeps numbers visible; level 10 is a 2-ring mini boss.
- **Level 11+** (`forge()`):
  1. `kind`: GRAND every 100, BOSS every 10, else NORMAL. Bosses get 2–4 phases ("rings") with different modes.
  2. `D(L) = 4 + 96 · √((L − 10) / 9990)` (+8 for bosses) chooses the **structure**: mode, board size, cue count, trap rate, swaps, spins, re-seals, sequence length, modifiers.
  3. The **tuner** (`tune()`) sets every timing (memorise, cue, swap, spin, echo step) from one "pressure" value `s` between generous and human-limit timings, using a bisection so that the crowd of average simulated players wins at the target rate for that level. Early levels are capped (`maxPressure(n)`) so the first timed vaults stay relaxed.
  4. If a structure is too hard even at the gentlest timing, the tuner removes trials, shortens sequences, then shrinks the board.
- Everything is deterministic: `Rng` seeded from the level number. A small LRU cache keeps recent levels.

Target win rate for the average player (`Difficulty.baseTargetWin`), interpolated in log(level): 97 % at L11, 92 % at L100, 80 % at L1000, 65 % at L5000, 55 % at L10000; bosses −8 points, grand vaults −10. Strictly falling, so every level is harder than the one before.

**Human limits never crossed:** cue time ≥ 900 ms + 50 ms per block (point modes), memorise ≥ 1200 ms + 100 ms per block, swaps ≥ 220 ms. `LevelForgeTest` fails the build if any level breaks them, falls below its win-rate band, or is under 60 % for the skilled player.

Audit: after `./gradlew :vaultcore:test`, open `vaultcore/build/levels_audit.csv` (one row per level: modes, boards, timings, modifiers, pressure, difficulty, target and predicted win rates for all three player models).

### 5.3 `VaultRun` — the state machine

States: `INTRO → REVEAL → MEMORIZE → SEAL → ACTION (swaps/spins/re-seal) → CUE ↔ FEEDBACK … → PHASE_CLEAR → (next phase) … → WON | LOST`. Sequence modes use `SHOW → (PREVIEW) → INPUT` instead of `CUE`.

Host API: `start()`, `step(dtMs)`, `tap(slot)`, `drain(): List<String>` (JSON events), `goEarly()` (READY button), `peek()`, `freeze()`, `armShield()`, `revive(extraLives)`, plus `botAnswer()` / `botWrong()` for autopilots. Read-only: `state`, `lives`, `combo`, `multiplier`, `stats`, `stars`, `timerFraction`, `trialsDone`.

Slots vs ids: a **slot** is a board position (`row * cols + col`); a block **id** is its identity. Swaps and spins move ids between slots. Events and taps always use slots; `reveal` and `spin` carry `slots` (the slot of each id) so the renderer stays in sync.

Scoring: each hit scores `100 × multiplier + speed bonus (0–50)`, multiplier = `1 + min(combo, 20) / 5` (×1 to ×5). Stars: 0 misses → 3, 1 miss → 2, otherwise 1.

### 5.4 Events (`VaultRun` → renderer)

Every event is a JSON object with an `"e"` field. Booleans are sent as 0/1.

| Event | Fields | Meaning |
|---|---|---|
| `phase` | `i`, `of`, `mode`, `cols`, `rows`, `labels` (token per id), `mods`, `visible`, `kind`, `realm`, `guided` | Build a new board (a new ring) |
| `reveal` | `labels`, `slots`, `ms`, optional `keep`, `reseal` | Show the symbols; memorise for `ms` |
| `seal` | — | Flip all blocks to their sealed side |
| `swap` | `a`, `b` (slots), `ms` | Two blocks swap places |
| `spin` | `op` (`cw90`, `cw180`, `cw270`, `fliph`, `flipv`), `ms`, `slots` | Board turns or flips |
| `cue` | `i`, `n`, `t` (token), `s` (slot it shows in), `ms` (0 = no limit), `m` (mirror), `g` (no-go), `soft` | A prompt |
| `hit` | `s`, `c` (combo), `p` (points), `x` (multiplier), `part` (partial: dual/sequence step), `id`, `t`, optional `j` | Correct tap |
| `miss` | `s` (tapped, −1 = timeout), `ok` (correct slot), `l` (lives), `r` (`wrong`/`slow`/`nogo`), `g` (guided), optional `show` (remaining sequence) | Wrong tap or too slow |
| `held` | `p`, `c` | A No-Go cue was correctly left alone |
| `round` | `i`, `n`, `k`, optional `rev` | A sequence round starts |
| `echo` | `s`, `j`, `n`, `ms` | One Echo step pulses |
| `flash` / `count` | `slots`, `ms` | Flash Grid lights / Count Up numbers appear |
| `hide` | — | Flash/Count symbols hide |
| `input` | `mode`, `rev`, `k`, `ms` | Player's turn in a sequence round |
| `blink` | `s`, `t` | A fake symbol flashes on a sealed block |
| `peek` | `on`, `labels`, `slots` | Peek power-up on/off |
| `freeze` | `on` | Freeze power-up on/off |
| `shield` | `st` (`on`/`used`) | Shield armed / absorbed a miss |
| `hint` | `s` | Guided levels: glow the answer after idling |
| `clear` | `i`, `last` | A ring is cracked |
| `won` | `stars`, `score` | Vault cracked |
| `lost` | `score` | Out of hearts |
| `revive` | `l` | Second chance |

**Tokens** (what a block hides or a cue shows): `n:3` number 3 · `l:2` letter C · `g:5` glyph 5 · `c:4` colour 4 · `w:2:5` colour word 2 drawn in ink 5 (tap the word) · `i:2:5` same, tap the ink · `s:2+1` a sum (`x` = ×, `-` = −) · `x:n:3` no-go · dual cues join two tokens with `|`.

---

## 6. Kotlin ↔ Godot bridge

### 6.1 Godot calls Kotlin (`VaultBridge`, `@UsedByGodot`, render thread)

| Method | Purpose |
|---|---|
| `hello(protocol)` | Godot finished booting and warming shaders → `Playfield.onReady()` (queued commands are flushed) |
| `viewport(w, h)` | Viewport size in pixels |
| `frame(deltaMs): String` | Advance the current vault; returns a JSON array of events or `""` |
| `state(): FloatArray` | `[timerFraction, frozen, combo, multiplier, lives]` for the timer ring and bar |
| `tap(slot)` | A block was touched |
| `event(name)` | `board_ready`, `door_done`, `lost_done` |
| `log(msg)` | Logcat tag `Playfield` |

### 6.2 Kotlin commands Godot (`Playfield.*`, signal `command(json)`)

| `cmd` | Fields | Effect |
|---|---|---|
| `menu` | `realm`, `skin`, `decor` (default false), `accent` (theme colour `#rrggbb`) | Menu mode at 30 fps: calm HUD backdrop in the accent, redrawn every frame; floating decor only if `decor` is true |
| `idle` | — | Stop rendering (opaque screens such as the legal pages) |
| `game` | `token`, `realm`, `skin`, `fx`, `accent`, `top`, `bottom`, `coin` | Game mode, 60 fps: realm backdrop under a HUD overlay (0.55), redrawn every 2nd frame (3rd in low mode). `accent` colours the Tactical skin. New token → reset board and reply `board_ready`; same token → only re-layout |
| `end` | optional `token` | Clear the board (ignored if the token isn't current) |
| `pause` / `resume` | — | Pause flag |
| `scroll` | `v`, `realm` | Backdrop parallax and realm |
| `settings` | `effects`, `quality`, `perf` | Screen effects on/off, high quality vs battery saver; `perf` (= `DEBUG_TOOLS`) turns on the fps log |
| `skin` / `fx` | `id` | Change block skin / Tap FX style |
| `preview_fx` | `id` | Play one burst |

Commands sent before Godot is ready are queued (only the latest of each kind is kept).

### 6.3 Rules you must keep

- **One Godot engine per process.** Never remove or replace the `GodotFragment`.
- **Keep `descendantFocusability = FOCUS_BLOCK_DESCENDANTS` on the Godot container** (`MainActivity`). Otherwise Godot's view takes focus and swallows the back button, so dialogs can't close and vaults can't pause.
- **The release Godot engine skips GDScript bounds checks.** An out-of-range array access that is only a script error on desktop can crash natively on a phone. `board.gd` ignores every event except `phase` when the board isn't built (`_ready_board()`), and uses `_block_at(slot)` (bounds-checked) everywhere. Keep both.
- **Always use the token + `board_ready` handshake** when starting a vault, and pass the token to `end`.
- After changing `godot/`, re-export with `tools/godot/build_pck.sh`. New `class_name` scripts need an `--import` first (the script does it).
- Godot audio is off (`--audio-driver Dummy`); all sound is played by Kotlin.

---

## 7. The playfield (Godot)

- **Layout** (`board.gd: _layout`): the board fits the area between the Compose HUD (`top`) and the bottom bar (`bottom`), leaving a band for the banner and timer bar. Blocks are children of `pivot` (the grid centre) so spins and flips rotate the whole board.
- **Blocks** (`block.gd` + `block.gdshader`): a `ColorRect` with a `margin` of 0.12 of its size on every side (about 1.32× the tile, room for glow and shadow). Skin 10 (**Tactical**, the default) is a flat chamfered tile (`sdChamfer`) with a thin accent stroke and corner brackets (`bracket_arm`). The other skins use a rounded-box SDF with bevel lighting, rim, gloss, specular sweep and their pattern (`skin_face`). **Sealed** tiles of every skin use one HUD face (`sealed_face`: dark glass tinted with the skin's colours, faint scanlines, corner brackets) and skip the skin work, plus the `qmark` "?" label, which hides under the active cue and fades during spins. States: `lit`, `flash`, `press`, `frost`, `danger`. Symbols are MSDF `Label`s (numbers, letters) or glyph sprites rasterised from SVG at the needed size. The shader picks Tactical with an if/else in `fragment()`, never an early `return`.
- **Realms** (`backdrop.gdshader`): 10 procedural looks (Neon Circuit, Crystal Caverns, Abyss Reef, Solar Forge, Frost Core, Jade Ruins, Nebula Drift, Candy Lab, Mirage Dunes, Shadow Temple) and their 10 "Overdrive" variants for realms 11–20, plus style 10, the calm HUD grid used behind menus. Rendered at 0.34 resolution (0.25 in battery saver), 3-octave noise. Realm = `(level − 1) / 500`.
- **Board plate and banners** (`board.gd`): a chamfered plate with corner brackets behind the grid; the banner uses wide-tracked Orbitron (`Assets.label_settings(..., wide = true)`) and the sub-banner Chakra Petch (`ui = true`); the idle hint glows above the blocks (z 5) with a lit pulse.
- **Skins** (11, ids in `skins.gd` and `Catalog.skins`): tactical (default and free, takes the theme accent), neon (free), frost, molten, gold, holo, circuit, candy, obsidian, aurora, galaxy. Revealed faces keep each skin's look; **sealed faces share one HUD style** (dark glass tinted with the skin's colours, corner brackets, a dim "?" label) so every skin fits the professional design. Light skins define an `ink` colour so symbols stay readable.
- **Effects** (`fx.gd`): CPU particles per Tap FX style (sparks, stardust, lightning, bubbles, pixel, petals), shockwave rings, popups ("+150", "COMBO ×5", "MISS"), coins flying to the HUD, swap trails, screen flash and shake (shake/flash respect the Screen effects setting).
- **Performance** (tested on a realme with a single-core Mali-G57): no full-screen bloom (glows are additive sprites), the backdrop renders at 1/3 resolution and refreshes every 2nd frame in vaults (every 3rd in low mode), sealed blocks skip skin work, the Tactical tile is flat. **Auto quality** (`main.gd`): a vault under 50 fps for 2 s switches to low mode. Debug builds log `perf game: fps …` every 3 s (tag `Playfield`). Menus run at 30 fps, vaults at 60 fps, opaque screens stop rendering.
- **Menus vs vaults:** menus use the calm HUD backdrop (style 10) in the theme accent; vaults use the realm scene dimmed under a HUD overlay.

**Desktop preview** (fast visual checks without a phone):
```bash
cd godot && ../tools/godot/bin/Godot.app/Contents/MacOS/Godot --path . --resolution 540x1200 \
  --script res://tools/preview.gd -- /tmp/shots glyph      # writes /tmp/shots/glyph_*.png
```

---

## 8. The Android app

### 8.1 Screens and navigation

`Nav.stack` holds `Screen` objects: `Intro → Onboarding (first launch) → Home`, `Game(request, nonce)`, `Settings`, `Legal(page)`. `Screen.Game` carries a `nonce`, so "Retry" with the same request is still a fresh screen. Home keeps its tab in `Nav.tab` (0 Map, 1 Arcade, 2 Store, 3 Profile); `Nav.levelCard` / `Nav.lockedCard` open dialogs on the map.

| Screen | Notes |
|---|---|
| Intro | Branded animation after the system splash; hides Godot's boot. |
| Onboarding | Reference layout: "HOW TO PLAY 01/04", segmented progress, HUD tiles around a hub, BACK + NEXT, **no skip**. Page 4 is a real try that must be solved. Replaying from Settings ends on the map. |
| Vaults (map) | A hero panel for the next vault (sector, number, modes, difficulty, sector progress, stats, PLAY), then 20 sticky **sector** headers (500 vaults each) with 50 **chapter** cards of 10 vaults as a 5 × 2 tile grid (cleared tiles show star pips, the current tile pulses, the 10th is the gold BOSS tile, every 100th a GRAND vault). One `LazyColumn` of ~1,000 cards; `chapterIndex(level)` maps a level to its card. |
| Arcade | Daily Vault (streak + shields), Blitz, Practice (any unlocked mode, any board, no timer), Lucky Spin, Daily Gift. |
| Store | Skins, Themes, Tap FX, Boosts. Purchases confirm first. Debug/QA builds: everything is free (see §8.4). |
| Profile | Rank, stats, skill map (playful stats, **no health claims**), per-mode accuracy, 60 achievements with claim buttons. |
| Game | Transparent HUD over Godot: pause, title/ring, score, hearts, combo, progress, power-ups (Peek, Freeze, Shield), READY during memorise, a small **TIP** card (INFO icon + label) when a level brings a new rule (first play only, tap to dismiss), pause and result cards. The HUD height is measured with `positionInRoot` + height and sent as `top`, so the board never sits under it on small screens. |
| Settings | Music, SFX, vibration, screen effects, graphics quality, How to play, Terms, Privacy, Reset progress, debug tools (debug builds). |
| Legal | WebView of `assets/legal/terms.html` / `privacy.html` (JavaScript off, links blocked). |

### 8.2 Unlocks and the ad gate

- Only level 1 is unlocked at first (debug and release). Clearing level N unlocks N+1 (`Save.maxUnlocked`).
- Tapping a locked level opens `LockedDialog`. If `AdGate.enabled` (debug/QA: `BuildConfig.ADS_UNLOCK_ENABLED = true`) it offers **WATCH AD** → `AdSimOverlay` (5-second simulated ad) → `Save.unlockByAd(level)`. In release the button is hidden and the dialog says which vault to clear.
- Other ad placements (debug only for now): double coins, continue after losing, extra spin.
- **To add a real ad SDK:** implement it inside `AdGate.request()`, set `ADS_UNLOCK_ENABLED` to true for release in `app/build.gradle.kts`, and update the privacy page and the Play data safety form.

### 8.3 Saved data (`files/save.json`)

`Save` is an object of Compose states, written atomically (`save.json.tmp` → rename) and included in Android backup. Keys: `v`, `onboarded`, `coins`, `coinsEarned`, `stars` (Base64, one byte per level), `maxUnlocked`, `adUnlocked`, `owned`, `skin`, `theme`, `fx`, `powers`, `music`, `sfx`, `vibration`, `effects`, `quality`, `hits`, `misses`, `bestCombo`, `perfects`, `bosses`, `reactionSum`, `reactionCount`, `fastestMs`, `blitzBest`, `runs`, `modeHits`, `modeTrials`, `modeCleared`, `dailyStreak`, `dailyLastDay`, `dailyTotal`, `shields`, `loginIndex`, `loginLastDay`, `spinLastDay`, `chestsOpened`, `claimed`, `giftShownDay` (the daily gift pops up at most once a day). Days are `LocalDate.toEpochDay()`.

The current save version is **2**. Migration in `load()`: a v1 save whose skin is `neon` (the old default) moves to `tactical`; a player who bought or chose another skin keeps it.

If you add a field: give it a default in `load()` (old saves won't have it) and add it to `persist()` and `resetProgress()`. If old saves need converting, raise `v` and migrate in `load()`.

### 8.4 Economy

| | |
|---|---|
| Level clear | `(20 + min(level/50, 40) + 5·stars) × (1, boss 3, grand 5)`; replays pay ¼ + 10 per new star |
| Daily Vault | `120 + 10·streak` (max 300); a streak shield every 7 days |
| Daily gift | 50, 75, 100, 150, 200, 250, 400 (+ Shield on day 7) |
| Star chest | every 30 stars: 150 coins + a boost |
| Blitz | score / 100 (max 150) |
| Continue | 150 coins |
| Skins | 0 – 6000 (Tactical and Neon Glass free) · Themes 0 – 5000 · Tap FX 0 – 3000 · Boosts 60 – 120 |

Every item with price 0 is owned from the start (`Catalog.freeIds`). The "Collector" achievement (`sk10`) targets `Catalog.skins.size`, so it follows the catalog when you add a skin.

In debug and QA builds (`DEBUG_TOOLS`), `Save.freeShop` makes every store item free and boosts unlimited; the store shows "DEBUG BUILD · EVERYTHING IS FREE" and FREE buttons. Release builds always charge coins.

Edit prices in `Catalog` and rewards in `Rewards` (`vaultcore/.../Economy.kt`); `SimulationTest.economyPacing` checks the first paid skin and theme stay reachable early.

### 8.5 Audio

- All files are generated by `sound/vaultsynth.py` into `res/raw/` and loaded **by name** (`Sound.resId`), so `res/raw/keep.xml` protects them from resource shrinking.
- SFX: tap, button, seal, reveal, cue, `sfx_hit_0..7` (a rising pentatonic scale: a combo plays a melody; also the Echo tones), miss, slow, swap, spin, ring crack, door spin/bolts/open, coin, stars 1–3, lose, shield, freeze, peek, hold, chest, spin tick, reward, unlock, purchase, level start, countdown, win/lose stingers.
- Music: `mus_menu`, `mus_boss`, and the gameplay track in three sample-locked layers `mus_game_a/b/c`. `Music` decodes the AAC once to PCM (trimming the 2,112 encoder-priming frames, see `LOOP_FRAMES`) and mixes the layers live with `Music.intensity = combo / 12`: layer a always plays, layer b fades in over combos 1–6, layer c over combos 6–12. Boss music is decoded only when first needed.
- Audio focus is handled in `MainActivity`; music pauses when the app is in the background.

### 8.6 Themes

Five themes in `Themes` (`VaultTheme.kt`): cyber, royal, ocean, sakura, ember. All are dark with one accent; `onAccent` is the text colour on accent fills. Every screen reads colours through `T.c`, so a new theme only needs a `VaultColors` entry and a `Catalog.themes` item with the same id. The accent is also sent to Godot (`accent` in `menu`/`game`), which colours the menu backdrop and the Tactical tiles.

---

## 9. Build types and flags

| Build | `ADS_UNLOCK_ENABLED` | `DEBUG_TOOLS` | R8 | ABIs | Use |
|---|---|---|---|---|---|
| `debug` | true (simulated) | true | no | arm64-v8a | Development and emulator testing. **Store is free and boosts unlimited** (`Save.freeShop`) |
| `qa` | true | true | yes | arm64 + armv7 | Release speed with debug tools |
| `release` | false | false | yes | arm64 + armv7 | Play Store |

Release signing reads `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`); without it, release is signed with the debug key for testing only. Keep rules are in `app/src/main/keepRules/rules.keep` (the Godot bridge methods are called by name and must be kept).

---

## 10. Debug and QA tools

Debug launch extras (debug/QA builds; they also work on an already-running app):

| Extra | Effect |
|---|---|
| `--ei playLevel N` | Open vault N directly (skips locks) |
| `--ez autopilot true` | The bot plays perfectly (`--ez badpilot true` makes it answer wrong) |
| `--es play daily` / `blitz` | Start Daily Vault / Blitz |
| `--ez skipIntro true` | Go straight to Home |
| `--es tab map|arcade|store|profile` | Open a Home tab |
| `--es screen settings|terms|privacy|onboarding` | Open a screen |
| `--ei addCoins N`, `--ei clearTo N`, `--ez resetSave true` | Edit the save |

```bash
adb -s emulator-5554 shell am start -n com.ngstudio.brainlogic/.MainActivity --ei playLevel 151 --ez autopilot true
qa/tour.sh /tmp/tour 41 61 81 101      # autopilot plays each level and screenshots it
```

Settings → Debug tools (debug builds): autopilot toggle, +5000 coins, clear the next 100 levels.

Testing strategy: rules are proven by `:vaultcore:test` (structure, fairness, determinism, bots); the app is checked on the emulator with the autopilot tours and screenshots of every screen, plus `logcat | grep "SCRIPT ERROR"` (should be 0) and `logcat -b crash`.

---

## 11. How to…

**Add a game mode**
1. Add it to `Mode` (`Model.kt`) with family, skill, intro level and how-to text.
2. Teach `LevelForge` to build it: labels in `pointLabels()` (POINT) or rounds in `build()` (SEQUENCE), block-size limits in `pickBlocks()` / `modeBlockCap()`, compatible modifiers in `compatible()`.
3. Teach `PlayerModel` its difficulty (`phaseTrials` / `roundSuccess`), or the tuner can't balance it.
4. Handle it in `VaultRun` if it needs new states or events, and in `board.gd` (`_mode_title`, event handlers).
5. Add an icon in `Dialogs.kt: modeIcon()`. Achievements pick the mode up automatically (`md_<key>`), which changes the total: update the count in `SimulationTest.achievementsAreUnique` (currently 60).
6. Run `./gradlew :vaultcore:test` and check the audit CSV.

**Add a modifier:** add to `Modifier`, decide compatibility in `LevelForge.compatible()`, generate its cues in `PointBuilder.cues()`, model it in `PlayerModel`, draw it in `board.gd`.

**Add a block skin:** add colours to `godot/scripts/skins.gd` (and a pattern branch in `block.gdshader` if it's a new look), an `Item` in `Catalog.skins` with the same id, colours in `StoreTab.skinColors`, then re-render previews with `tools/art.gd` + `python3 art/pack.py`.

**Add a realm look:** add a branch in `backdrop.gdshader`, palette entries in `realms.gd` and `Realms` (`Palette.kt`) in the same order.

**Add a Tap FX style:** add a `match` branch in `fx.gd: burst()`, an `Item` in `Catalog.fx`, and a Compose preview branch in `StoreTab.FxPreview`.

**Add or change a sound:** edit `sound/vaultsynth.py`, run `python3 sound/vaultsynth.py`, and add the name to `Sound.sfxNames` if it's new.

**Tune difficulty:** change the target curve knots in `Difficulty.kt`, the structure in `LevelForge.draft()`, or the human limits in `build()`. Run the tests; `LevelForgeTest` will tell you if any level becomes unfair.

**Change the glyphs:** edit `Glyphs.paths`, run `./gradlew :vaultcore:test --tests '*exportGlyphs'` (regenerates `godot/scripts/glyph_data.gd` and `godot/art/glyphs/*.svg`), then `tools/godot/build_pck.sh`.

**Change the legal pages:** edit `app/src/main/assets/legal/*.html` (shared `style.css`). They are offline; host `privacy.html` publicly for Play Console too.

**Regenerate the icon and store art:**
```bash
tools/godot/bin/Godot.app/Contents/MacOS/Godot --path godot --resolution 1024x1024 --script res://tools/art.gd -- "$(pwd)/art/out"
python3 art/pack.py
```

---

## 12. Gotchas

- `app/godot-assets/` is generated; edits there are lost. Re-run `build_pck.sh` after every Godot change.
- Godot's Android library is ~71 MB uncompressed per ABI. That's normal (it is already stripped); Play splits by ABI so a phone downloads ~28 MB.
- Godot takes several seconds to start on the emulator (GL translation). The intro hides it; `GameScreen` shows "OPENING THE VAULT…" if a vault is opened before the engine is ready.
- Compose snapshot state (`GameSession.hud`, `Save`) is written from Godot's render thread too; that's allowed, but keep writes small.
- The debug autopilot records its (very fast) reaction times into stats; don't judge stats from autopilot runs.
- No health or IQ claims anywhere (app text, store listing, profile "skill map"). It's a game.
- Everything (code, art, music, sound, glyphs) is original. Fonts are Orbitron and Chakra Petch, SIL OFL (licences in `assets/licenses/`), shipped unmodified; the engine is Godot (MIT). Don't add third-party art or audio without checking the licence.
- Godot fragment shaders can't `return` early: use if/else. A failed shader draws the node plain white.
- The design rules (one accent, chamfers, wide-tracked labels, no glossy candy) are in [POLISH_ROUND3.md](POLISH_ROUND3.md) §4; new screens should use the kit rather than custom shapes.
