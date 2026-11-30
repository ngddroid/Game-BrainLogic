# Sound: Brain Logic: Mind Vault

All music and sound effects are synthesised from scratch by `vaultsynth.py` (Python 3 standard library only).
Nothing is sampled or copied: FM glass bells, detuned saw pads, sub bass, noise-and-sine drums and metallic
lock clacks are built from oscillators, envelopes, filters and a Schroeder reverb. Melodies and chord
arrangements are original. Random parts are seeded, so every run gives the same files.

## Regenerate

```bash
python3 -I sound/vaultsynth.py
```

Takes about 15 seconds (renders in parallel). Writes into `app/src/main/res/raw/`; temporary WAVs go to
`sound/build/` (ignored).

## Files

**Effects** (16-bit mono 44.1 kHz WAV, peaks at -1 dBFS; `tap`, `button`, `hold`, `spin_tick` and
`countdown` are deliberately quieter, -5 to -7 dBFS):
`sfx_tap`, `sfx_button`, `sfx_seal`, `sfx_reveal`, `sfx_cue`, `sfx_hit_0` … `sfx_hit_7` (A-minor pentatonic,
rising, so a combo plays a melody; also used for Echo steps), `sfx_miss`, `sfx_slow`, `sfx_swap`, `sfx_spin`,
`sfx_ring_crack`, `sfx_door_spin`, `sfx_door_bolts`, `sfx_door_open`, `sfx_coin`, `sfx_star_1/2/3`, `sfx_lose`,
`sfx_shield`, `sfx_freeze`, `sfx_peek`, `sfx_hold`, `sfx_chest`, `sfx_spin_tick`, `sfx_reward`, `sfx_unlock`,
`sfx_purchase`, `sfx_level_start`, `sfx_countdown`.

**Music** (AAC 96 kbps stereo 44.1 kHz `.m4a`, seamless loops: the reverb/release tail is folded back onto the
start before encoding):

| File | Tempo | Loop length (samples) |
|---|---|---|
| `mus_menu` | 96 BPM, D lydian, 12 bars | 1,322,976 (30.00 s) |
| `mus_game_a` (pads + bass) | 118 BPM, A minor, 16 bars | 1,435,136 (32.54 s) |
| `mus_game_b` (arpeggio + bells) | same | 1,435,136 |
| `mus_game_c` (drums + lead hook) | same | 1,435,136 |
| `mus_boss` | 126 BPM, D minor, 16 bars | 1,344,000 (30.48 s) |
| `stinger_win` / `stinger_lose` | one-shot | 114,660 / 92,610 |

The three gameplay layers share one gain: played together at unity they peak at -1 dBFS, so mix them
without extra gain (a alone, a+b, a+b+c all work).

**Looping AAC:** each `.m4a` has 2112 encoder-priming frames at the start and some padding at the end
(see `afinfo`). If you decode with MediaCodec yourself, drop the first 2112 frames and keep exactly the loop
length above, then loop that PCM. MediaPlayer/ExoPlayer apply the trim automatically from the file's metadata.
