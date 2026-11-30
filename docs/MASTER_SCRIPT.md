# Brain Logic: Mind Vault — Master Build Script (one phase)

> **Goal:** a brain-logic game with arcade-quality graphics. It has **10,000 levels**, **10 game modes**, a store, themes, daily play, and Godot-rendered HD visuals, animation and sound. It is built in one continuous run and then tested and fixed on the **realme RMX5313**.
> When you approve this file, I build everything in §11 in order, without stopping between steps. Progress is tracked in §14.

> **Note (polish round 3):** this file is the original approved plan and is kept as written. The game rules, levels, economy and features below are still current. The **visual design was replaced** in [POLISH_ROUND3.md](POLISH_ROUND3.md): the "Vault HUD" style (Orbitron + Chakra Petch, one accent per theme, chamfered shapes), Tactical tiles as the default skin (11 skins now), a sector and chapter-grid map instead of the saga path, and no cartoon mascot or glossy candy look. For how the code works today, read [DEVELOPER_GUIDE.md](DEVELOPER_GUIDE.md).

---

## 0. What I found

### 0.1 Reference app (Tappy v1.0.0, decompiled)

`com.tappy.game` is a Jetpack Compose app (R8-obfuscated, 1.1 MB). It's called **"TAPPY: Focus Trainer"**. I read its whole string table and game state model:

| Part | What Tappy does |
|---|---|
| Core rule | 4 zones in a 2×2 grid: top-left **1**, top-right **2**, bottom-left **3**, bottom-right **4** ("1 2 on top · 3 4 below"). You memorise them, then the zones go blank. A number then appears in **any** zone, and you must *"tap the zone with THAT number, not the zone it appears in."* |
| Trap | Sometimes the number appears in its own zone ("Careful: this zone shows its own number"). This checks that you don't over-correct. |
| Onboarding | Four cards: "These are your 4 zones", "Every zone has a number", "The numbers will be hidden", "Tap where the number points". Then a practice warm-up. |
| Run | One endless run with a per-tap timer ("SPEED 1.8s · LEVEL UP IN 4"). It has levels inside the run, combo ×N, perfect taps, TOO SLOW / miss, and one "Second chance" continue per run. |
| Meta | Best score, runs, taps, average reaction, fastest tap, daily streak with a **shield** that saves it, focus grades (Solid / Sharp / Laser focus), and share score. |
| Settings | Sound, vibration, screen effects, timer on/off. |
| What it lacks | Only one mode and one grid size. No level map, store, themes or currency. Plain flat UI. |

The APK held no screenshots or Play link other than its own store URL, so I mapped the screens from the code. Tappy's look is minimal and flat, and **I will not reuse any of its code, art, sounds, fonts or text.** Only the core "point-to" idea carries over, and we extend it a lot. That keeps us clean for Play's originality and impersonation rules.

### 0.2 Market analysis (Google Play and App Store)

| Segment | Examples | What they do well | Where they're weak (our opening) |
|---|---|---|---|
| Science-style brain trainers | Lumosity, Elevate, Peak, NeuroNation, CogniFit, NeuroNook, CogniTrain, MindIQ | Many small games (Stroop, N-back, Go/No-Go), daily workout, skill charts | Clinical, flat UI. Paywalls and subscriptions. No sense of "a game world". Lumosity was fined by the US FTC in 2016 for its health claims, so the whole category is a policy risk if you claim brain benefits. |
| Trick-puzzle brain games | Brain Test, Brain Out, Brain Find | Huge installs, hint-by-ad monetisation, mascot humour | Hand-made levels run out in a few hundred. No skill mechanic. |
| Memory-tile games | Pattern Memory, MindTap, Memory Tiles Challenge, Seqix, Memory Map | Watch-then-repeat, a growing grid (3×3 up to 8×8), theme packs | Very plain visuals, little progression or meta. Seqix markets "no mid-game ads" as a feature, so players hate forced ads. |
| Reaction and Stroop apps | Human Benchmark style, Stroop testers | Fast loop, clear stats | Utility look. No levels, rewards or reason to return. |

**What nobody combines:** interference ("the number lies about where it lives") + memory + tracking, in a **10,000-level saga** with **console-grade visuals**, a real **store and themes**, and **rewarded-only** ads. That is the product.

---

## 1. Concept: "Mind Vault"

You are a vault-cracker. Each level is a **vault**. Its lock is a set of glowing gem-blocks that each hide a symbol. You memorise the blocks, they seal, and the vault tries to confuse you. You crack it with memory and focus. There are 20 realms, a boss vault every 10 levels, and a mascot.

- **Name:** **Brain Logic: Mind Vault**. "Brain Logic" alone is crowded on Play, so the subtitle makes it searchable and unique. Package stays `com.ngstudio.brainlogic`.
- **Mascot:** **Nuro**, a small floating crystal spark-orb with expressive eyes and an antenna. It cheers on combos, winces on a miss, shows you new modes, and reacts on the win and lose screens. It's an original design rendered in Godot.
- **Orientation:** portrait, edge-to-edge, immersive gameplay.
- **Audience:** 13+, content rating Everyone. Not in the Families program (see §9).

---

## 2. Game modes: 10 vault types + 7 modifiers

All modes use the same board of **sealed gem-blocks**. Grid sizes: 4 (2×2) → 6 (2×3) → 8 (2×4) → 9 (3×3) → 12 (3×4) → 16 (4×4). Flash Grid and Count Up go up to 20 (4×5).

### Family A: "Point-To" (your half, grown from Tappy's rule)
| # | Mode | Rule | Intro |
|---|---|---|---|
| A1 | **Number Lock** | Blocks show 1..N, then seal. A number appears in some block. Tap the block that **owns** it. Includes the same-block trap. | L1 |
| A2 | **Letter Lock** | Same rule with letters A..P instead of numbers. | L31 |
| A3 | **Glyph Lock** | 16 original icons (star, moon, bolt, flame, drop, leaf, crown, gem, key, bell, anchor, shell, planet, eye, note, comet). They have no order to lean on, so this is harder. | L101 |
| A4 | **Color Clash** | Blocks are colours, each with a pattern so colour-blind players can play. A colour **word** appears in a different ink. Tap the block of the **word**. Later a cue flips the rule to the **ink**. (Stroop) | L201 |
| A5 | **Sum Lock** | Blocks hold numbers. The cue is a small sum like `2+1`, `7−3` or `2×3`. Tap the block holding the answer. | L251 |

### Family B: my half (same "show, seal, confuse" spirit)
| # | Mode | Rule | Intro |
|---|---|---|---|
| B1 | **Shuffle** | After sealing, blocks swap places in arcs, 1 to 7 swaps that speed up. Then cues ask for labels: tap where each one **went**. (Tracking) | L61 |
| B2 | **Spin** | After sealing, the whole board turns 90°/180°/270° in 3D or mirrors. Tap where the label is **now**. (Rotation) | L151 |
| B3 | **Echo** | Blocks pulse a sequence of 3 to 10 with musical tones. Repeat it. Later, "REVERSE" asks for it backwards. (Sequence memory) | L41 |
| B4 | **Flash Grid** | k blocks light up at once. Tap all of them. (Visual memory) | L81 |
| B5 | **Count Up** | Numbers 1..k are scattered on a large grid. After your first tap the rest seal. Tap them in order. (Working memory) | L121 |

### Modifiers (layered on top from L301; a level uses 0 to 3)
**Mirror rule** (tap the mirror of the owner) · **No-Go** (a red ✕ cue means don't tap) · **Mixed labels** (numbers and letters together) · **Blink** (sealed blocks flash fake labels) · **Drift** (blocks slowly orbit) · **Dual cue** (two cues, tap both in order) · **Re-seal** (labels change mid-vault).

### Boss vaults (every 10th level)
The vault has **2 to 4 lock rings**. Each ring is a phase with a different mode, and you must clear them all on one set of lives. There's a cinematic intro with Nuro and armoured visuals. Every 100th level is a **Grand Vault** with 4 rings and a bigger reward.

---

## 3. Levels 1–10: hand-designed, every player wins

These levels **cannot be lost**. A mistake costs stars, never the level. Each one teaches exactly one idea.

| L | Mode / board | Memorise | Timer | Cues | What it teaches |
|---|---|---|---|---|---|
| 1 | Number Lock 2×2, **labels stay visible** | — | off | 4 | "Find the owner." A hint arrow appears after 3 s idle. |
| 2 | 2×2 | 4.0 s | off | 4 | Labels hide. A free glow hint after 4 s idle. |
| 3 | 2×2 | 3.5 s | off | 5 | The cue is always in a **different** block: "not where it appears". |
| 4 | 2×2 | 3.5 s | off | 6 | First same-block trap, with a Nuro tip card. |
| 5 | 2×2 | 3.2 s | off | 6 | Combo meter and the musical combo. |
| 6 | 2×2 | 3.2 s | soft (bonus only) | 6 | Speed bonus coins. A soft timer that never fails you. |
| 7 | 2×2, new layout | 3.0 s | soft | 7 | Layouts change between vaults. |
| 8 | 2×2, two rounds | 3.0 s ×2 | soft | 8 | Mid-vault **re-seal**: memorise again. |
| 9 | 2×2 | 2.8 s | soft | 8 | Pace check before the boss. |
| 10 | **Mini-boss**, 2 rings | 3.0 s each | soft | 5+5 | First vault-door cinematic. Rewards 150 coins and a free block skin. |

Hearts (3 lives) and the real per-cue timer start at **L11**.

---

## 4. Difficulty: 10,000 levels, harder every level

All 10,000 levels are **generated from a script** in `vaultcore/LevelForge.kt`, deterministic from the level number. Every one is **validated and simulated** by tests before a build can pass.

### 4.1 The curve
- Difficulty score **D(L)** runs from 0 to 100. For L ≥ 11: **D(L) = 4 + 96 · √((L − 10) / 9990)**.
  Samples: L11 ≈ 5 · L50 ≈ 10 · L100 ≈ 13 · L250 ≈ 19 · L500 ≈ 25 · L1000 ≈ 34 · L2500 ≈ 52 · L5000 ≈ 72 · L10000 = 100.
- **Strictly increasing:** every level is harder than the one before it. The curve climbs fastest early, then grows slower and steadier, so it never hits a wall.
- **Boss spike:** every 10th level gets D + 8. The next level returns to the base curve, which is still above the level before the boss.
- **New-mode cushion:** when a new mode or modifier arrives, its novelty uses part of the difficulty budget, so the other knobs ease off. The total difficulty still rises.

### 4.2 How D is spent (the generator interpolates between these points)
| Knob | L11 | L100 | L500 | L1000 | L2500 | L5000 | L10000 | Human limit (never crossed) |
|---|---|---|---|---|---|---|---|---|
| Blocks | 4 | 6 | 8 | 9 | 12 | 12–16 | 16 | ≤ 16 (20 for Flash/Count) |
| Memorise time | 4.0 s | 3.2 | 2.6 | 2.3 | 2.0 | 1.8 | 1.6 | ≥ 1.2 s + 0.1 s per block |
| Time per cue | 6.0 s | 4.0 | 3.0 | 2.6 | 2.2 | 1.9 | 1.6 | ≥ 0.9 s + 0.05 s per block |
| Cues per vault | 8 | 10 | 12 | 14 | 16 | 18 | 20 | — |
| Same-block traps | 10 % | 15 % | 20 % | 25 % | 25 % | 30 % | 30 % | — |
| Re-seals | 0 | 0 | 1 | 1 | 2 | 2 | 3 | — |
| Shuffle swaps | — | 2 | 3 | 4 | 5 | 6 | 7 | ≥ 220 ms per swap |
| Echo length | — | 4 | 5 | 6 | 7 | 8 | 9 | ≤ 10 |
| Modifiers | 0 | 0 | 0–1 | 1 | 1–2 | 2 | 2–3 | ≤ 3 |

### 4.3 Mode schedule
Each 10-level chapter has a main mode plus a "remix" level. Unlocks happen at: L11 hearts and timer · L21 6 blocks · L31 Letter · L41 Echo · L51 8 blocks · L61 Shuffle · L81 Flash Grid · L101 Glyph · L121 Count Up · L151 Spin · L201 Color Clash · L251 Sum · L301 Mirror rule · L401 9 blocks · L501 No-Go · L701 Mixed labels · L801 12 blocks · L1001 Drift · L1301 Dual cue · L1501 16 blocks · L2001 Blink · L3001+ two-modifier remixes · L5001+ three-modifier remixes.

### 4.4 Proof that every level is fair (this is the R&D)
`./gradlew :vaultcore:test` builds all 10,000 levels and checks:
1. **Validator:** every knob is within the human limits above. Cues are solvable (owners exist, swaps are trackable, there are no 4-in-a-row repeats). No two neighbouring levels are identical. D(L+1) > D(L) except straight after a boss.
2. **Monte Carlo players:** three simulated players (novice, average, skilled) with realistic reaction-time spread, memory span and error rates play every level 200 times. Sampled levels get 2,000 runs. Targets for the *average* player:
   L1–10 100 % (no fail) · L11–100 97 → 92 % · L101–1000 92 → 80 % · L1001–5000 80 → 65 % · L5001–10000 65 → 55 % · bosses −8 pts.
   The *skilled* player must win **≥ 60 % on every level**, which guarantees every level is beatable. Any level outside these bands fails the build, and the forge retunes it.
3. **Economy simulation:** the average player can afford the first skin by about L25 and the first theme by about L60. No hard currency walls.
4. **Audit file:** `vaultcore/build/levels_audit.csv` lists the mode, knobs, D, and simulated win rates for all 10,000 levels, for review.

### 4.5 Scoring
Each correct tap gives 100 × combo (×1 up to ×5) + a speed bonus. Stars: 3★ = no misses, 2★ = 1 miss, 1★ = cleared. Coins: 20 + 5 per star on first clear, ×3 for bosses, 25 % on replays (capped so it can't be farmed).

---

## 5. Screens and flow

```
Splash ─► Onboarding (first launch only, no Skip) ─► Home
Home = top bar (avatar + level · coins pill · settings gear) + bottom bar:
   [ Map ]  [ Arcade ]  ( PLAY ◉ raised centre )  [ Store ]  [ Profile ]
```

| Screen | Content |
|---|---|
| **App icon** | Adaptive icon rendered in Godot: a glossy 2×2 gem-vault with a glowing spark core. Includes a monochrome layer for Android 13 themed icons. |
| **Splash** | Android 12+ SplashScreen API with the animated icon. Then a 1.5 s branded intro: blocks fly in, lock together and a light sweep crosses the logo. It hides the Godot engine start, so there is no black flash. |
| **Onboarding (no Skip)** | 4 interactive pages with a **Next** button only. (1) "These are your blocks": blocks drop in with glow. (2) "Each block hides a number". (3) "Then the vault seals": shutter animation. (4) "A number appears. Tap its home!": a live try that you must get right to continue (a wrong tap shows a hint). Ends with "Crack your first vault" → Level 1. You can replay it from Settings → How to play. |
| **Map (Home tab)** | A vertical saga path through realm scenery with 10,000 vault nodes (stars, lock, boss crowns). Nuro sits on your current level. It has realm banners, a "jump to current" button, and smooth virtualised scrolling. |
| **Arcade** | **Daily Vault** (date-seeded, streak calendar, streak shield) · **Blitz** (Tappy-style endless run, one second chance) · **Practice** (any unlocked mode, any grid, no timer). |
| **PLAY** | Opens the next level's start card: mode icon, goals, star targets, power-up picks. |
| **Store** | Tabs: **Block Skins** (10: Neon Glass, Frost Crystal, Molten Core, Royal Gold, Hologram, Circuit, Candy Gel, Obsidian, Aurora, Galaxy) · **Themes** (5 app-wide themes: Cyber Night, Royal Gold, Ocean Pulse, Sakura Bloom, Ember Forge; each recolours the UI, playfield and menu backdrop) · **Tap FX** (6 particle styles) · **Power-ups** (Peek, Freeze, Shield, +1 Heart). Every item has a live Godot-rendered preview. |
| **Profile** | Level, stars, coins earned, accuracy per mode, average and fastest reaction, Blitz best, streak, a **skill radar** (Memory · Focus · Speed · Tracking · Logic), and **60 achievements** with coin rewards. |
| **Gameplay** | The Godot playfield (§6) with HUD: hearts, timer ring, combo meter, score, pause. |
| **Pause / Win / Lose** | Win: the vault door opens, stars stamp in, coins fly to the counter, Nuro celebrates, "Double coins" (ad hook later). Lose: Continue (coins, or an ad hook later), Retry, Map. |
| **Locked level** | **Debug:** tapping any locked level opens "Unlock with ad". **Watch Ad** plays a simulated 5 s ad labelled "Simulated ad (debug build)" and then unlocks and opens the level. **Release:** "Vault sealed. Clear level N−1 first." Only Level 1 starts unlocked in both builds. |
| **Settings** | Music · Sound FX · Vibration · Screen effects (reduce motion) · Graphics (High / Battery saver) · How to play · **Terms of Use** · **Privacy Policy** · Reset progress (with confirm) · version. Terms and Privacy open a **new screen** with a themed HTML page from `assets/legal/` (game-styled: neon cards, realm art, glow). Debug builds add a section with unlock all, +coins and jump to level. |
| **Daily extras** | 7-day login rewards, daily Lucky Spin, Star Chest every 30 stars, and a share card (a result image through the system share sheet, no permissions needed). |

---

## 6. Graphics: the Godot playfield (where most of the time goes)

Godot **4.7.2** with the **Compatibility (OpenGL ES 3)** renderer, the right choice for the realme's Mali-G57 MP1. Everything is drawn by my own 2D shaders, at 60 fps.

| Element | How it looks and moves |
|---|---|
| **Gem-blocks** | A rounded-rect SDF shader with bevel, inner glow, fresnel rim, a moving specular sweep, and fake glass refraction of the realm behind. Labels are embossed with a glow. Idle "breathing" float. On press the block tilts in 3D toward your finger with squash and stretch. |
| **Seal** | Blocks flip in 3D (perspective shader) to an armoured back face, metal shutters iris shut, a lock "clack" plays, and dust sparks fly. |
| **Cue** | The symbol materialises as a hologram with scanlines, chromatic flicker and a pulse ring. |
| **Correct** | A light burst and shockwave ring, spark particles in the current Tap FX style, coins arcing to the HUD, a combo text pop, a micro screen-kick, a bloom flash, and a rising musical note. |
| **Wrong** | A red glitch, a crack decal on the block, the heart shatters, and a short camera shake. The correct owner pulses so you learn. |
| **Shuffle / Spin** | Arc swaps with motion trails. The board turns in true 3D-looking perspective. |
| **Vault door (win)** | Layered rings counter-rotate, bolts retract, the door swings open with a light blast, and coins and gems spill out. |
| **Boss** | Armoured multi-ring vault, ring-break transitions between phases, and a Nuro intro. |
| **Realms (20)** | 10 looks × 2 ("Overdrive" night remixes), 500 levels each: Neon Circuit · Crystal Caverns · Abyss Reef · Solar Forge · Frost Core · Jade Ruins · Nebula Drift · Candy Lab · Mirage Dunes · Shadow Temple. Each has an animated shader backdrop (parallax layers, light rays, bokeh, its own floating particles) and its own block tint. |
| **Living menus** | The same Godot view renders a slow realm backdrop behind the Home and Map screens at 30 fps, moving with scroll parallax. "Battery saver" swaps it for a still image. |
| **Glow** | Additive pre-blurred halo sprites instead of full-screen bloom. They look the same and cost a fraction of the time on a single-core GPU. |

**Compose UI ("pro gaming" look):** chunky beveled buttons with press depth and shine sweeps, gradient-stroked glass panels, animated number tickers, a glowing bottom bar with a raised centre PLAY button, haptic ticks, and spring transitions. Fonts: **Lilita One** (titles, numbers) and **Baloo 2** (body), both under the SIL Open Font License and already on this Mac.

**Offline art pipeline (`art/`):** a Godot "photo session" renders the app icon, the feature graphic, Nuro's poses, realm cards for the map, and store previews to WebP. This is the same pipeline your BubbleReef and AquaLab projects use.

**Performance budget (realme RMX5313, 720×1600):** 60 fps in play and 30 fps in menus · ≤ 120 draw calls · ≤ 600 live particles · one full-screen pass · cold start ≤ 2 s · release APK ≈ 35–45 MB (Godot engine included).

---

## 7. Sound (100 % original, synthesised)

`sound/vaultsynth.py` uses only the Python standard library, the same approach as `reefsynth.py`. Godot imports the output as compressed audio.
- **Music:** menu theme, adaptive gameplay music in 3 intensity layers that build with your combo, a boss theme, and a win stinger. All original compositions.
- **SFX (~30):** block tap, seal clack, cue shimmer, correct (each correct tap is the next note of a scale, so a combo plays a melody), wrong buzz-glitch, swap whoosh, spin, vault bolts and door, coin, star stamp, chest, spin-wheel ticks, and UI clicks.
- Separate Music and SFX switches, ducking on win and lose, and a pause when the app goes to the background.

---

## 8. Architecture (proven in your Lantern Leap project)

```
MainActivity (FragmentActivity + GodotHost)
 └─ FrameLayout
     ├─ GodotFragment   ← created once for the whole process (Godot can't re-start in-process)
     └─ ComposeView     ← menus, HUD overlays and dialogs
```
- **`vaultcore/`** (pure Kotlin, unit-tested): modes, LevelForge, difficulty curve, validator, Monte Carlo players, scoring, economy model.
- **`app/`**: Compose screens, save data (local JSON), store, themes, achievements, daily systems, AdGate (`DebugAdGate` simulated ad / `NoAdGate` release; AdMob plugs in later with no UI changes), menu audio, and the `VaultBridge` Godot plugin.
- **`godot/`**: playfield scenes, shaders, FX, realms, mascot, and a timeline player that runs the level spec from Kotlin and reports taps and results back.
- **Bridge:** Kotlin → Godot: `start_level(spec)`, `pause`, `resume`, `set_theme`, `menu_backdrop(realm)`. Godot → Kotlin: `cue_result`, `level_result(stats)`, `ready`.
- **Build:** `tools/godot/build_pck.sh` exports the Godot project with the headless editor. No export templates are needed; this was verified in Lantern Leap. The library `org.godotengine:godot:4.7.2.stable` is already in your Gradle cache.

---

## 9. Play policy: no violations

| Risk | What I do |
|---|---|
| Copying or impersonation | Original name, mascot, art, music, SFX and text. Nothing taken from Tappy, Lumosity or anyone else. Fonts are OFL. |
| Misleading health claims | **No** "improves IQ / memory", "clinically proven" or "prevents dementia" claims anywhere, in the app or the listing. We say "challenge your memory and focus", framed as play. |
| Families and kids | Target audience 13+, so we stay out of the Families program and its ad rules. |
| Ads (later) | Rewarded only, always started by the player and clearly labelled. No ads in the first session. The debug simulated ad never ships in release. |
| Data safety | Fully offline, no account, saves stay on the device, so the declaration is "No data collected". The ad SDK will change this later, and the privacy page explains that. |
| Permissions | `VIBRATE` only. Any INTERNET permission merged in by the Godot library is removed until ads arrive. |
| Technical | targetSdk 37, edge-to-edge, predictive back, 16 KB page-size aligned native libraries (checked with `zipalign -c -P 16`). |
| Legal pages | In-app Terms and Privacy HTML. Play Console also needs the privacy policy hosted at a **public URL**. That one is yours to host, and I'll tell you which file to upload. |

---

## 10. Testing on the Pixel 9a emulator (only this device)

**Device (changed by you after approval):** the `Pixel_9a` emulator · Android 15 (API 35) · 16 KB page-size image · arm64 · 1080×2424 @ 420 dpi. Every adb command uses the emulator's serial, so the realme and Samsung phones on Wi-Fi adb are never touched. The performance budget in §6 still targets low-end phones, so it stays as written.

1. **Unit tests:** all 10,000 levels generated, validated and simulated, plus economy, save and achievement tests.
2. **`qa/qa.py` on device** (debug launch extras: `--ei playLevel N`, `--ez autopilot true`, `--ei clearTo N`):
   - Cold start time, and splash → onboarding with no Skip button.
   - All tabs and dialogs, with a screenshot of every screen that I review visually.
   - The autopilot bot **wins levels 1–10**, plays the first level of every mode and modifier, bosses L10/L50/L100/L500, and samples L1000/L5000/L10000. A "bad player" bot tests lose, continue and retry.
   - Locked level: debug ad → unlock; a release build shows the sealed message.
   - Store purchase, applying a theme, settings toggles, Terms/Privacy pages, back navigation, background and resume, process-death restore.
   - FPS and frame time logs, a memory check, and a 20-minute play soak for leaks.
3. **Loop:** fix → rebuild → re-run → re-check screenshots, until every check is clean. Then repeat on a release (R8) build.

---

## 11. Build order (one continuous phase)

| Step | Work |
|---|---|
| S1 | Project setup: modules, Godot library, pack script, Godot + Compose running on the realme |
| S2 | `vaultcore`: 10 modes, LevelForge, curve, validator, Monte Carlo, tests over all 10,000 levels |
| S3 | Godot playfield: gem-block shader, seal/cue/FX, all 10 modes and 7 modifiers, vault door, bosses, 20 realm backdrops, Nuro, HUD |
| S4 | Compose shell: splash, onboarding, home and bottom bar, map, arcade, store, themes, profile, achievements, settings, legal HTML screens, all dialogs |
| S5 | Art (icon, Nuro renders, previews, feature graphic) and sound (music and SFX) |
| S6 | Economy, store and themes applied everywhere, daily vault, spin, chests, saves, debug ad unlock |
| S7 | Integration and a full polish pass (timing, easing, haptics, sound mix) |
| S8 | Pixel 9a emulator QA loop until clean (debug, then release) |
| **Round 2** | Feature bug fixing, UI fixing and polish across every screen, re-tested on the Pixel 9a emulator |
| S9 | Release checks (R8, 16 KB, size, permissions), README, store listing text, screenshots |

---

## 12. Defaults I'll use unless you say otherwise
- Name **Brain Logic: Mind Vault**, package `com.ngstudio.brainlogic`, portrait, English at launch.
- Kotlin/Compose shell with an embedded Godot 4.7.2 playfield (§8), not a pure-Godot app. Compose gives the smoothest menus, and Godot draws all gameplay graphics.
- No ad SDK yet, only the AdGate hooks. Release builds are signed with the debug key until you add your upload key.

## 13. Honest notes
- Levels 1–10 are hand-tuned. Levels 11–10,000 are generated and **proven by validator and simulation**, not hand-played one by one. On the device I play the samples listed in §10.
- The Terms and Privacy pages are a solid template, not legal advice.
- Godot adds about 25–30 MB to the APK. That is the price of real-time shaders and particles.

## 14. Status
| Step | State |
|---|---|
| Plan | Approved 2026-11-29. Testing moved to the Pixel 9a emulator; Round 2 added. |
| S1 | Done. Gradle modules `:app` + `:vaultcore`, Godot 4.7.2 library, `tools/godot/build_pck.sh`. |
| S2 | Done. 10 modes, 7 modifiers, LevelForge, crowd-tuned difficulty, validator, Monte Carlo. 16 unit tests pass; all 10,000 levels build in ~2 s, none below the fairness band, worst skilled-player win rate 82 %. |
| S3 | Done. Gem-block shader with 10 skins, 10 animated realm backdrops (+10 Overdrive), cue hologram and timer ring, effects in 6 Tap FX styles, swaps, spins, boss rings, vault-door cinematic, board backplate. |
| S4 | Done. Intro, onboarding (NEXT only, live try), Home with bottom bar and raised PLAY, 10,000-node map, Arcade, Store, Profile (stats, skill map, 60 achievements), Settings, Terms/Privacy HTML screens, all dialogs. |
| S5 | Done. 44 original synthesised sounds and music loops (adaptive 3-layer game music). Icon, store icon, feature graphic and skin previews rendered with the game's own shaders. |
| S6 | Done. Coins, store, 5 themes, skins, Tap FX, boosts, daily gift, Daily Vault with streak shields, Lucky Spin, star chests, debug simulated-ad unlock. |
| S7/S8 | Done on the Pixel 9a emulator: every mode, modifier, boss/grand vault, Daily, Blitz, Practice, lose → continue, purchases, themes, legal pages, locked-vault ad flow (debug) and locked message (release). Fixed: a native Godot crash and blank boards when switching vaults (token handshake + guarded board events). |
| Round 2 | Done: cue no longer overlaps visible numbers, idle hint visible, intro title fit, decor off on map/onboarding, ring-crack plate fade, Blitz "STAGE" label, star pop, "How to play" replay ends on the map, cutout-safe top bars, opaque simulated ad, graphics-unavailable fallback card, lazy boss music. |
| S9 | Done. Release APK/AAB build with R8; only `VIBRATE` permission; native libs 16 KB aligned; AAB 58 MB (≈28 MB per-device download). README and `store/` listing, icon, feature graphic and screenshots. |
| Round 3 | Done ([POLISH_ROUND3.md](POLISH_ROUND3.md)): professional "Vault HUD" redesign of every screen, new map (sectors and chapter grids), Tactical default skin, HUD sealed tiles for all skins, realme performance 27–36 → 56–60 fps, back-button and HUD-overlap fixes, debug builds with a free store. Store screenshots still need recapturing in the new design. |

**Differences from the plan:** coins come a little faster than §4.4 said (first skin around level 10, first theme around level 30, instead of 25 and 60). The release download is about 28 MB per phone rather than the 35–45 MB APK estimate, because Play splits by ABI. The Compose fallback board from §1 was replaced by a clear "graphics unavailable" card; Godot started on every test run.
