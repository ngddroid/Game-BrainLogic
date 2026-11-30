# Polish Round 3 — "Pro" redesign, bug fixes and realme testing

> Goal: keep everything the game does, but make it look and feel like a **professional** game in the style of the reference app (Tappy), instead of a casual "candy" game. Redesign the map completely. Fix bugs found on the realme. Test on the **realme RMX5313** (Android 16, Mali-G57, 720×1600).
> Started 2026-11-29 on your instruction to proceed without waiting. Status is at the end (§8).

---

## 1. Market check (Google Play, brain and memory games)

| Finding | What it means for us |
|---|---|
| The big brain apps (Lumosity, Elevate, Peak, NeuroNation, BrainHQ) sell on clean, serious, data-led screens: daily goals, progress charts, calm colours. Reviews and press repeatedly warn that brain-training **health claims are weak**. | Look serious and premium; keep showing stats; keep **no health claims**. |
| Premium 2026 app design is **dark-first**, minimal, one strong accent colour, crisp type, depth from light and lines rather than glossy candy. Accessibility (scalable text, colour-blind support) is expected. | Move from glossy candy UI to a dark HUD design system with one accent per theme. |
| The #1 complaint in brain-game reviews is **ads after every level**; others are broken "remove ads" purchases and progression bugs (impossible or stuck levels). | Keep rewarded-only ads (never forced). Our levels are machine-validated, so "impossible level" bugs can't happen; keep the validator. |
| Progressive difficulty is praised; "too random" level design is criticised. | Our chapter/sector structure should be visible on the map so progress feels planned, not random. |

Sources: [positioniseverything 2026 brain apps](https://www.positioniseverything.net/10-best-brain-training-apps-for-android-and-ios-2026/), [Muzli 2026 UI patterns](https://muz.li/blog/whats-changing-in-mobile-app-design-ui-patterns-that-matter-in-2026/), [Muzli dark-mode systems](https://muz.li/blog/dark-mode-design-systems-a-complete-guide-to-patterns-tokens-and-hierarchy/), [Pixune game UI 2026](https://pixune.com/blog/best-examples-mobile-game-ui-design/), [Brain Test reviews](https://grand-screen.com/games/brain-test-tricky-puzzles/reviews/), [NeuroNation reviews](https://grand-screen.com/apps/neuronation-brain-training/reviews/).

## 2. What the reference app does (captured on the realme, then uninstalled)

- **Background:** near-black navy with faint HUD rings and a few drifting "scratch" lines. Calm.
- **Shapes:** chamfered (cut-corner) panels and tiles, thin cyan strokes, **corner brackets** on tiles, an octagon/round "hub" in the middle of the board.
- **Type:** **Orbitron** for big titles and numbers; **Chakra Petch** for labels and body. Labels are small caps with very wide letter spacing ("H O W  T O  P L A Y").
- **Buttons:** flat cyan, cut corners on two sides, three faint diagonal stripes on the right, dark letter-spaced text. Secondary buttons are outlined. Disabled is slate grey.
- **Progress:** segmented bars. **Stats:** "BEST · FASTEST · RUNS" in a row with thin dividers.
- **No** glossy gradients, ribbons, cartoon mascot or multicolour UI.

Both fonts are SIL Open Font License, so we ship the same files (unmodified) with their licences.

## 3. What our app looks like today (problems)

| Area | Problem |
|---|---|
| Overall | Glossy 3D candy buttons, ribbons, rounded glass cards, multicolour icons and a cartoon mascot read as a casual kids' game. |
| Map | Winding saga path with candy nodes and a mascot. You said you don't like it at all. It also gives no sense of chapters, sectors or progress. |
| Fonts | Russo One (chunky) + Exo 2. Fine, but not the sharp techno look you want. |
| Menu backdrop | The full realm scenes behind menus are busy; text competes with them. |
| Board | Glossy gem blocks look toy-like next to the reference's tactical tiles. |

## 4. New design system: "Vault HUD"

| Token | Value (Cyber theme) |
|---|---|
| Background | `#04070F` → `#08101F`, faint HUD rings |
| Surface | `#0A1424` at 88 %, chamfered 12 dp, 1 dp stroke `#1C3550` |
| Accent | `#00E5FF` (one accent per theme: Royal gold, Ocean teal, Sakura pink, Ember orange) |
| Text | `#EAF6FF`; dim `#7F93AD`; reward gold `#FFC83D`; danger `#FF4D6D`; success `#3DF58F` |
| Display font | Orbitron 700–900, tracking +6 % (titles, numbers) |
| Label font | Chakra Petch Bold, uppercase, tracking +25 % (section labels, buttons) |
| Body font | Chakra Petch SemiBold |
| Shapes | Cut corners; corner brackets on key panels and tiles; octagon icon buttons |
| Buttons | Primary: flat accent, cut corners, diagonal stripes. Secondary: outline. Reward: gold. Danger: red outline |
| Motion | Short, precise easing; no bouncy candy springs; subtle glow on focus |

Implementation: restyle the shared kit (`GameButton`, `GlassPanel`, `RoundButton`, `DialogCard`, `SegTabs`, `VToggle`, `CoinPill`, `Bar`, `Title`, `Body`) so every screen changes at once, then adjust screens.

## 5. Screen changes

1. **Map — full redesign ("VAULTS")**
   - **Hero panel** at the top: sector label ("SECTOR 01 · NEON CIRCUIT"), big glowing "VAULT 037", mode and difficulty chips, segmented sector progress, stats row (STARS · PERFECT · BEST COMBO) and a big PLAY button.
   - **Chapter grid** below: every 10 levels is a chapter card ("CHAPTER 04 · 31–40", stars earned/30) with a 5 × 2 grid of chamfered level tiles. Tile states: cleared (stroke + 3 star pips), current (filled accent, pulsing), locked (dim with lock), boss (10th tile, gold bracket, "BOSS"), grand vault (100th, gold fill label).
   - **Sector headers** every 500 levels with the realm name and range.
   - Opens at the current chapter; a "CURRENT" button returns to it.
2. **Home bars:** flat dark bottom bar with a hairline, letter-spaced labels, and an octagon PLAY in the centre. Top bar: streak/sector label on the left, coin chip and octagon settings on the right.
3. **Intro:** Orbitron "BRAIN LOGIC" with glow, "MIND VAULT" with side lines, HUD rings.
4. **Onboarding:** reference layout: "HOW TO PLAY 01 / 04" header, segmented progress, title + subtitle, demo board with HUD tiles and a centre hub, BACK + NEXT buttons. Still **no skip**. Mascot removed.
5. **Game HUD:** thinner, cleaner; letter-spaced labels; segmented hearts; octagon power-ups; READY button in the new style; tips as a small HUD line (no mascot).
6. **Dialogs and results:** HUD panels with a header label, a corner-bracket frame and an octagon close button instead of ribbons. Stars stay gold.
7. **Arcade, Store, Profile, Settings, Legal pages:** new kit and fonts; Legal HTML restyled with Orbitron/Chakra Petch and chamfered cards.
8. **Godot:**
   - New default block skin **"Tactical"**: chamfered dark tile, thin accent stroke, corner brackets and glowing symbols. The other 10 skins stay in the store, and Neon Glass stays owned.
   - New calm **HUD backdrop** for menus (rings, ticks, a slow scanning arc). Realm backdrops stay in gameplay, slightly dimmer.
   - Orbitron for numbers, letters and banners.

## 6. Bugs and feature fixes

| # | Issue | Fix |
|---|---|---|
| B1 | The Daily Gift pops up on every app launch until claimed | Show it automatically at most once per day |
| B2 | Map current-node glow weak, realm banner hidden behind the bottom bar | Replaced by the new map |
| B3 | Practice board chips allow sizes a mode can't use (Color max 8, Echo max 9, Flash/Count min 9) without saying so | Disable invalid sizes per mode |
| B4 | Realme Wi-Fi adb drops; QA scripts must reconnect | Done in the helper scripts |
| B5 | Performance on the Mali-G57 must hold 60 fps in vaults | Measure in §7, fix if below |

## 7. Realme test results

**Before the fixes:** activity start 1.6 s, Godot ready about 2 s later. Menus about 50 fps. Vaults only **27–36 fps** (worst frames 38–50 ms) with just 20–45 draw calls, so the GPU is limited by pixels drawn. The full-screen realm backdrop shader and the block shaders (each block draws a 1.5× rectangle with noise, glow and shadow) cost too much on a single-core Mali-G57.

**Performance fixes (P1–P5):**
- P1: the backdrop renders at one third resolution and, in vaults, refreshes every second frame.
- P2: cheaper backdrop noise (3 octaves, no nested noise).
- P3: block shaders skip skin work while sealed, and the glow margin shrinks from 17 % to 12 % of the tile.
- P4: the new Tactical tile (default) is flat and cheap.
- P5: auto quality. If a vault runs under 50 fps for 2 seconds, the backdrop refreshes less often and the shine effects switch off.

**After the fixes (realme):** vaults run at **56–60 fps** (worst frames 17–35 ms). The auto-quality switch triggered once, on a vault that dipped to 45 fps. Menus are smooth. There are no crashes and no script or shader errors.

**Bugs found and fixed during this round:**

| # | Bug | Fix |
|---|---|---|
| B6 | The Android **back** button didn't close dialogs or pause a vault: Godot's render view took keyboard focus and swallowed it | The Godot container now blocks descendant focus (`MainActivity`) |
| B7 | On 720×1600 screens the board banner overlapped the HUD progress bar (HUD height measured without insets and padding) | Measure the full HUD (`positionInRoot` + height) |
| B8 | The cue drew on top of a sealed tile's "?" mark | Hide the mark under the active cue |
| B9 | Shader early `return` is invalid in Godot fragment shaders (new tile rendered white) | Restructured as if/else |

## 8. Status

| Step | State |
|---|---|
| Market check + reference study | Done |
| Fonts (Orbitron, Chakra Petch + OFL files); old Russo One / Exo 2 removed | Done |
| Realme performance | Done: 27–36 → 56–60 fps in vaults |
| Design kit ("Vault HUD"), all screens restyled, ribbons and mascot face removed | Done |
| Map: complete redesign (hero panel, sectors, chapter grids) | Done |
| Godot: Tactical default skin, HUD menu backdrop, HUD overlay in vaults, Orbitron labels, plate brackets | Done |
| Intro, onboarding (reference layout, still no skip), splash, app icon, feature graphic, legal pages | Done |
| Bug fixes B1–B9 | Done |
| Tests | All 16 core tests pass; release build OK (only `VIBRATE`) |
| Store skins' sealed tiles restyled to the HUD look; debug builds: every store item free, boosts unlimited | Done |
| Realme | Latest debug build installed. Screen checks were finished on the Pixel 9a emulator after another app came to the front on the realme mid-test. |
| Docs (README, developer guide, store listing, master-script notes) updated to match the code | Done |
| Play screenshots in `store/screenshots/` | **To do:** they still show the old design; recapture before publishing |
