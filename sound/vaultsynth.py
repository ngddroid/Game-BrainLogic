#!/usr/bin/env python3
"""
vaultsynth.py: every sound in Brain Logic: Mind Vault, synthesised from scratch.

Standard library only (no numpy). Nothing is sampled or copied: glassy FM bells, detuned saw pads, sub bass,
noise-and-sine drums and metallic lock clacks are all built here from oscillators, envelopes and filters.

    python3 -I sound/vaultsynth.py

Writes 16-bit mono 44.1 kHz WAV sound effects and AAC (.m4a) music loops into app/src/main/res/raw/.
Music loops are rendered with an extra tail that is folded back onto the start, so they loop without clicks.
The three gameplay layers (mus_game_a/b/c) share one tempo, one length and one gain, so they can be mixed
at runtime at unity gain.
"""
import math
import operator
import os
import random
import subprocess
import sys
import wave
from array import array
from concurrent.futures import ProcessPoolExecutor

SR = 44100
TAU = 2.0 * math.pi
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
RAW = os.path.join(ROOT, "app", "src", "main", "res", "raw")
BUILD = os.path.join(HERE, "build")
PEAK = 10 ** (-1.0 / 20.0)  # -1 dBFS

# ----------------------------------------------------------------------------- basics


def zeros(n):
    return array("d", bytes(8 * max(0, int(n))))


def midi(m):
    return 440.0 * 2.0 ** ((m - 69) / 12.0)


def secs(n):
    return int(round(n * SR))


def noise(n):
    r = random.random
    return array("d", [r() * 2.0 - 1.0 for _ in range(int(n))])


def mul(a, b):
    return array("d", map(operator.mul, a, b))


def scale(a, g):
    return array("d", [v * g for v in a])


def add(a, b):
    """Sum of two arrays (result as long as the longer one)."""
    if len(a) < len(b):
        a, b = b, a
    out = array("d", a)
    add_into(out, 0, b)
    return out


def add_into(dst, start, src, gain=1.0):
    start = int(start)
    if start < 0:
        src = src[-start:]
        start = 0
    n = min(len(src), len(dst) - start)
    if n <= 0:
        return
    seg = dst[start:start + n]
    if gain == 1.0:
        dst[start:start + n] = array("d", map(operator.add, seg, src))
    else:
        g = gain
        dst[start:start + n] = array("d", map(lambda a, b: a + g * b, seg, src))


def peak(a):
    return max(max(a), -min(a)) if len(a) else 0.0


def soft_clip(a, drive=1.2):
    k = math.tanh(drive)
    th = math.tanh
    return array("d", [th(v * drive) / k for v in a])


def normalize(chans, target=PEAK):
    p = max(peak(c) for c in chans) or 1.0
    g = target / p
    return [scale(c, g) for c in chans]


def fade_edges(a, fin=0.003, fout=0.015):
    n = len(a)
    ni = max(1, secs(fin))
    no = max(1, secs(fout))
    out = array("d", a)
    for i in range(min(ni, n)):
        out[i] *= i / ni
    for i in range(min(no, n)):
        out[n - 1 - i] *= (i / no) ** 2
    return out


# ----------------------------------------------------------------------------- envelopes


def env_ar(n, attack=0.005, release=0.05, decay=0.0, hold=None):
    """Attack ramp, optional exponential decay, squared release at the end of n samples."""
    n = int(n)
    na = max(1, secs(attack))
    nr = max(1, secs(release))
    d = decay / SR
    ex = math.exp
    if hold is None:
        return array("d", [min(1.0, i / na) * min(1.0, (n - i) / nr) ** 2 * ex(-d * i) for i in range(n)])
    # hold: sustain level reached after the decay phase (ADSR-like)
    return array("d", [min(1.0, i / na) * (hold + (1.0 - hold) * ex(-d * i)) * min(1.0, (n - i) / nr) ** 2 for i in range(n)])


# ----------------------------------------------------------------------------- oscillators

TAB_N = 4096
TAB_MASK = TAB_N - 1
_SAW = {}


def _saw_table(harm):
    if harm in _SAW:
        return _SAW[harm]
    t = [0.0] * TAB_N
    for k in range(1, harm + 1):
        amp = (1.0 / k) * (1 if k % 2 else -1)
        w = TAU * k / TAB_N
        # Gentle roll-off of the top harmonics avoids a buzzy edge.
        amp *= 0.5 + 0.5 * math.cos(math.pi * (k - 1) / (harm + 1))
        for i in range(TAB_N):
            t[i] += amp * math.sin(w * i)
    m = max(abs(v) for v in t)
    t = [v / m for v in t]
    _SAW[harm] = t
    return t


def saw_table(freq):
    harm = max(4, min(48, int(15000.0 / max(freq, 20.0))))
    for h in (4, 8, 12, 16, 24, 32, 48):
        if harm <= h:
            return _saw_table(h)
    return _saw_table(48)


def osc_table(tab, freq, n, phase=0.0):
    inc = freq * TAB_N / SR
    p0 = phase * TAB_N
    m = TAB_MASK
    return array("d", [tab[int(p0 + inc * i) & m] for i in range(int(n))])


def sine(freq, n, phase=0.0):
    w = TAU * freq / SR
    s = math.sin
    return array("d", [s(w * i + phase) for i in range(int(n))])


def sweep_sine(f0, f1, n, curve=1.0):
    """Sine whose pitch glides exponentially from f0 to f1."""
    n = int(n)
    out = zeros(n)
    ph = 0.0
    r = f1 / f0
    s = math.sin
    for i in range(n):
        f = f0 * r ** ((i / n) ** curve)
        ph += TAU * f / SR
        out[i] = s(ph)
    return out


# ----------------------------------------------------------------------------- filters


def lpf1(x, fc):
    a = 1.0 - math.exp(-TAU * fc / SR)
    y = 0.0
    out = []
    ap = out.append
    for v in x:
        y += a * (v - y)
        ap(y)
    return array("d", out)


def lpf2(x, fc):
    return lpf1(lpf1(x, fc), fc)


def hpf1(x, fc):
    lo = lpf1(x, fc)
    return array("d", map(operator.sub, x, lo))


def _biquad_coef(kind, fc, q):
    fc = max(20.0, min(fc, SR * 0.45))
    w0 = TAU * fc / SR
    cw = math.cos(w0)
    al = math.sin(w0) / (2.0 * q)
    if kind == "lp":
        b0, b1, b2 = (1 - cw) / 2, 1 - cw, (1 - cw) / 2
    elif kind == "hp":
        b0, b1, b2 = (1 + cw) / 2, -(1 + cw), (1 + cw) / 2
    else:  # band-pass, 0 dB peak
        b0, b1, b2 = al, 0.0, -al
    a0, a1, a2 = 1 + al, -2 * cw, 1 - al
    return b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0


def biquad(x, kind, fc, q=0.707):
    b0, b1, b2, a1, a2 = _biquad_coef(kind, fc, q)
    x1 = x2 = y1 = y2 = 0.0
    out = []
    ap = out.append
    for v in x:
        y = b0 * v + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        x2, x1, y2, y1 = x1, v, y1, y
        ap(y)
    return array("d", out)


def biquad_sweep(x, kind, fc_of_t, q=0.9, block=64):
    """Biquad whose cutoff follows fc_of_t(t in 0..1), updated every `block` samples."""
    n = len(x)
    x1 = x2 = y1 = y2 = 0.0
    out = []
    ap = out.append
    for s in range(0, n, block):
        b0, b1, b2, a1, a2 = _biquad_coef(kind, fc_of_t(s / max(1, n)), q)
        for v in x[s:s + block]:
            y = b0 * v + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2, x1, y2, y1 = x1, v, y1, y
            ap(y)
    return array("d", out)


def lpf_sweep(x, f0, f1):
    n = len(x)
    y = 0.0
    out = []
    ap = out.append
    r = f1 / f0
    ex = math.exp
    for i, v in enumerate(x):
        a = 1.0 - ex(-TAU * f0 * r ** (i / n) / SR)
        y += a * (v - y)
        ap(y)
    return array("d", out)


# Block-processed feedback comb and all-pass (each block is one delay length, so they run as fast `map`s).


def comb(x, d, g):
    y = array("d", x)
    n = len(y)
    for s in range(d, n, d):
        e = min(s + d, n)
        y[s:e] = array("d", map(lambda a, b: a + g * b, y[s:e], y[s - d:e - d]))
    return y


def allpass(x, d, g):
    n = len(x)
    y = array("d", [-g * v for v in x])
    for s in range(d, n, d):
        e = min(s + d, n)
        y[s:e] = array("d", map(lambda a, b, c: a + b + g * c, y[s:e], x[s - d:e - d], y[s - d:e - d]))
    return y


def reverb(x, size=1.0, fb=0.84, damp=5200.0, predelay=0.018, seed_shift=0):
    """Schroeder reverb (4 combs + 2 all-pass), returns the wet signal only."""
    pre = secs(predelay)
    xin = zeros(len(x) + pre)
    add_into(xin, pre, x)
    acc = zeros(len(xin))
    for d in (1116, 1188, 1277, 1356):
        add_into(acc, 0, comb(xin, int((d + seed_shift) * size), fb), 0.25)
    acc = allpass(acc, int(556 * size) + seed_shift // 3, 0.5)
    acc = allpass(acc, int(441 * size) + seed_shift // 5, 0.5)
    return lpf1(acc, damp)[:len(x)]


def stereo_reverb(l, r, wet=0.25, size=1.0, fb=0.84, damp=5200.0):
    wl = reverb(l, size, fb, damp, 0.018, 0)
    wr = reverb(r, size, fb, damp, 0.021, 23)
    return wl, wr, wet


def feedback_delay(x, delay_s, fb, damp=3500.0):
    d = max(1, secs(delay_s))
    y = comb(x, d, fb)
    wet = array("d", map(operator.sub, y, x))
    return lpf1(wet, damp)


# ----------------------------------------------------------------------------- instruments

_CACHE = {}


def cached(key, fn):
    if key not in _CACHE:
        _CACHE[key] = fn()
    return _CACHE[key]


def bell(f, dur, bright=1.0, decay=3.0, ratio=3.5, attack=0.002):
    """Glassy FM bell: inharmonic modulator, fast-decaying index, plus a glass partial."""
    def make():
        n = secs(dur)
        w = TAU * f / SR
        wm = w * ratio
        di = 9.0 / SR
        da = decay / SR
        s, ex = math.sin, math.exp
        b2 = bright * 2.2
        main = [s(w * i + (b2 * ex(-di * i) + 0.25) * s(wm * i)) * ex(-da * i) for i in range(n)]
        w2 = w * 2.756
        d2 = da * 2.3
        part = [0.16 * s(w2 * i) * ex(-d2 * i) for i in range(n)]
        w3 = w * 5.404
        d3 = da * 5.0
        tink = [0.07 * bright * s(w3 * i) * ex(-d3 * i) for i in range(n)]
        out = array("d", map(lambda a, b, c: a + b + c, main, part, tink))
        return fade_edges(out, attack, 0.02)
    return cached(("bell", round(f, 3), dur, bright, decay, ratio, attack), make)


def pluck(f, dur, bright=1.0, decay=7.0):
    """Short harmonic FM pluck for arpeggios."""
    def make():
        n = secs(dur)
        w = TAU * f / SR
        di = 30.0 / SR
        da = decay / SR
        s, ex = math.sin, math.exp
        b = 1.6 * bright
        out = array("d", [s(w * i + b * ex(-di * i) * s(w * i)) * ex(-da * i) for i in range(n)])
        out = lpf1(out, min(9000.0, f * 7.0))
        return fade_edges(out, 0.002, 0.02)
    return cached(("pluck", round(f, 3), dur, bright, decay), make)


def pad(freqs, dur, release=1.0, attack=0.5, cutoff=1800.0, detune=9.0, bright_end=None):
    """Warm detuned saw pad, stereo. Returns (L, R) of length dur + release."""
    def make():
        n = secs(dur + release)
        l = zeros(n)
        r = zeros(n)
        for k, f in enumerate(freqs):
            tab = saw_table(f)
            for det, ch, ph in ((-detune, l, 0.13 * k), (detune, r, 0.57 + 0.21 * k)):
                f2 = f * 2.0 ** (det / 1200.0)
                add_into(ch, 0, osc_table(tab, f2, n, ph % 1.0))
            # a centred voice keeps the chord solid in mono
            mid = osc_table(tab, f, n, (0.31 * k) % 1.0)
            add_into(l, 0, mid, 0.6)
            add_into(r, 0, mid, 0.6)
        if bright_end:
            l = lpf_sweep(lpf1(l, cutoff * 1.4), cutoff, bright_end)
            r = lpf_sweep(lpf1(r, cutoff * 1.4), cutoff, bright_end)
        else:
            l = lpf2(l, cutoff)
            r = lpf2(r, cutoff)
        # hold the sustain until `dur`, then release over `release`
        nd = secs(dur)
        nr = max(1, n - nd)
        na = max(1, secs(attack))
        e = array("d", [min(1.0, i / na) * (1.0 if i < nd else max(0.0, 1.0 - (i - nd) / nr) ** 2) for i in range(n)])
        g = 0.32 / max(1, len(freqs))
        return mul(l, e), mul(r, e), g
    lo, ro, g = cached(("pad", tuple(round(f, 3) for f in freqs), dur, release, attack, cutoff, detune, bright_end), make)
    return scale(lo, g), scale(ro, g)


def sub_bass(f, dur, release=0.08, drive=1.4, grit=0.0):
    def make():
        n = secs(dur + release)
        w = TAU * f / SR
        s = math.sin
        raw = array("d", [s(w * i) + 0.18 * s(2 * w * i) for i in range(n)])
        if grit > 0:
            tab = saw_table(f)
            add_into(raw, 0, lpf2(osc_table(tab, f, n), 700.0), grit)
        nd = secs(dur)
        e = array("d", [min(1.0, i / 260.0) * (1.0 if i < nd else max(0.0, 1.0 - (i - nd) / max(1, n - nd)) ** 2) for i in range(n)])
        return soft_clip(mul(raw, e), drive)
    return cached(("sub", round(f, 3), dur, release, drive, grit), make)


def lead(f, dur, vib=0.18):
    """Glass lead: harmonic FM with delayed vibrato."""
    def make():
        n = secs(dur + 0.18)
        out = zeros(n)
        ph = 0.0
        s = math.sin
        vstart = secs(0.14)
        for i in range(n):
            v = 0.0
            if i > vstart:
                v = vib * min(1.0, (i - vstart) / 6000.0) * s(TAU * 5.4 * i / SR)
            ff = f * 2.0 ** (v / 12.0)
            ph += TAU * ff / SR
            out[i] = s(ph + 1.1 * s(ph * 2.0)) * 0.7 + 0.3 * s(ph)
        out = lpf1(out, 4200.0)
        nd = secs(dur)
        e = array("d", [min(1.0, i / 400.0) * (0.85 + 0.15 * math.exp(-i / 4000.0)) *
                        (1.0 if i < nd else max(0.0, 1.0 - (i - nd) / max(1, n - nd)) ** 2) for i in range(n)])
        return mul(out, e)
    return cached(("lead", round(f, 3), dur, vib), make)


def brass(freqs, dur, cutoff0=500.0, cutoff1=3200.0):
    """Saw stab with an opening filter (fanfares, boss hits)."""
    n = secs(dur)
    acc = zeros(n)
    for k, f in enumerate(freqs):
        tab = saw_table(f)
        add_into(acc, 0, osc_table(tab, f * 1.003, n, 0.1 * k))
        add_into(acc, 0, osc_table(tab, f * 0.997, n, 0.4 + 0.1 * k))
    acc = lpf_sweep(acc, cutoff0, cutoff1)
    e = env_ar(n, 0.02, min(0.4, dur * 0.5), decay=1.2, hold=0.6)
    return scale(mul(acc, e), 0.5 / max(1, len(freqs)))


# ----------------------------------------------------------------------------- drums


def kick(dur=0.42, punch=1.0):
    def make():
        n = secs(dur)
        out = zeros(n)
        ph = 0.0
        s, ex = math.sin, math.exp
        for i in range(n):
            t = i / SR
            f = 46.0 + 120.0 * ex(-t * 32.0)
            ph += TAU * f / SR
            out[i] = s(ph) * ex(-t * 7.5)
        click = hpf1(noise(secs(0.012)), 1500.0)
        add_into(out, 0, mul(click, env_ar(len(click), 0.0005, 0.01, decay=300.0)), 0.35 * punch)
        return fade_edges(soft_clip(out, 1.6), 0.0005, 0.03)
    return cached(("kick", dur, punch), make)


def clap(dur=0.32):
    def make():
        n = secs(dur)
        nz = noise(n)
        e = zeros(n)
        for k, off in enumerate((0.0, 0.011, 0.023)):
            st = secs(off)
            seg = env_ar(n - st, 0.0008, 0.01, decay=170.0 if k < 2 else 14.0)
            add_into(e, st, seg, 0.85 if k < 2 else 1.0)
        out = biquad(mul(nz, e), "bp", 1250.0, 0.8)
        body = mul(sine(190.0, n), env_ar(n, 0.001, 0.02, decay=30.0))
        add_into(out, 0, body, 0.25)
        return fade_edges(out, 0.0005, 0.02)
    return cached(("clap", dur), make)


def hat(open_=False):
    def make():
        dur = 0.28 if open_ else 0.07
        n = secs(dur)
        nz = hpf1(hpf1(noise(n), 6500.0), 6500.0)
        metal = zeros(n)
        for f in (5427.0, 7311.0, 8650.0, 10213.0):
            add_into(metal, 0, sine(f, n), 0.08)
        out = mul(add(nz, metal), env_ar(n, 0.0007, 0.02, decay=11.0 if open_ else 70.0))
        return fade_edges(out, 0.0005, 0.01)
    return cached(("hat", open_), make)


def shaker():
    def make():
        n = secs(0.09)
        out = biquad(noise(n), "bp", 5200.0, 1.2)
        e = array("d", [math.sin(math.pi * min(1.0, i / n)) ** 2 for i in range(n)])
        return mul(out, e)
    return cached(("shaker",), make)


def tom(f=110.0):
    def make():
        n = secs(0.35)
        out = mul(sweep_sine(f * 1.6, f, n, 0.3), env_ar(n, 0.001, 0.05, decay=10.0))
        nz = mul(lpf1(noise(n), 2500.0), env_ar(n, 0.0005, 0.01, decay=60.0))
        add_into(out, 0, nz, 0.2)
        return soft_clip(out, 1.3)
    return cached(("tom", f), make)


def crash(dur=1.6):
    def make():
        n = secs(dur)
        nz = hpf1(hpf1(noise(n), 3800.0), 3800.0)
        metal = zeros(n)
        for f in (3210.0, 4471.0, 5389.0, 6633.0, 7919.0):
            add_into(metal, 0, sine(f * (1 + random.random() * 0.01), n), 0.06)
        return mul(add(nz, metal), env_ar(n, 0.002, 0.3, decay=2.6))
    return cached(("crash", dur), make)


def riser(dur):
    n = secs(dur)
    nz = biquad_sweep(noise(n), "bp", lambda t: 300.0 * (25.0 ** t), 1.4)
    e = array("d", [(i / n) ** 2.2 for i in range(n)])
    return fade_edges(mul(nz, e), 0.01, 0.01)


def place(mix_l, mix_r, start, src, gain=1.0, pan=0.0):
    a = (pan + 1.0) * math.pi / 4.0
    add_into(mix_l, start, src, gain * math.cos(a) * 1.4142)
    add_into(mix_r, start, src, gain * math.sin(a) * 1.4142)


# ----------------------------------------------------------------------------- music helpers


class Song:
    """A stereo mix bus with a reverb send, rendered for loop_len samples plus a folded tail."""

    def __init__(self, bpm_spb, bars, tail_s=4.0):
        self.spb = bpm_spb
        self.bars = bars
        self.loop = bpm_spb * 4 * bars
        self.n = self.loop + secs(tail_s)
        self.l = zeros(self.n)
        self.r = zeros(self.n)
        self.sl = zeros(self.n)
        self.sr = zeros(self.n)
        self.dl = zeros(self.n)
        self.dr = zeros(self.n)

    def at(self, bar, beat=0.0):
        return int(round((bar * 4 + beat) * self.spb))

    def beats(self, b):
        return b * self.spb / SR

    def mono(self, start, src, gain=1.0, pan=0.0, send=0.0, delay=0.0):
        place(self.l, self.r, start, src, gain, pan)
        if send:
            place(self.sl, self.sr, start, src, gain * send, pan)
        if delay:
            place(self.dl, self.dr, start, src, gain * delay, pan)

    def stereo(self, start, lr, gain=1.0, send=0.0):
        add_into(self.l, start, lr[0], gain)
        add_into(self.r, start, lr[1], gain)
        if send:
            add_into(self.sl, start, lr[0], gain * send)
            add_into(self.sr, start, lr[1], gain * send)

    def render(self, wet=0.3, size=1.25, fb=0.85, delay_beats=0.75, delay_fb=0.38):
        # ping-pong style delay: different times left and right
        if peak(self.dl) > 0 or peak(self.dr) > 0:
            dt = self.beats(delay_beats)
            wl = feedback_delay(self.dr, dt, delay_fb)
            wr = feedback_delay(self.dl, dt * 2.0 / 3.0, delay_fb)
            add_into(self.l, 0, wl, 0.55)
            add_into(self.r, 0, wr, 0.55)
            add_into(self.sl, 0, wl, 0.3)
            add_into(self.sr, 0, wr, 0.3)
        if peak(self.sl) > 0 or peak(self.sr) > 0:
            vl, vr, w = stereo_reverb(self.sl, self.sr, wet, size, fb)
            add_into(self.l, 0, vl, w)
            add_into(self.r, 0, vr, w)
        return fold(self.l, self.loop), fold(self.r, self.loop)


def fold(buf, loop):
    out = array("d", buf[:loop])
    tail = buf[loop:]
    pos = 0
    while pos < len(tail):
        chunk = tail[pos:pos + loop]
        add_into(out, 0, chunk)
        pos += loop
    return out


# ----------------------------------------------------------------------------- tracks

GAME_SPB = int(round(SR * 60.0 / 118.0))  # 22424 samples per beat
MENU_SPB = int(round(SR * 60.0 / 96.0))   # 27563
BOSS_SPB = int(round(SR * 60.0 / 126.0))  # 21000

# A minor: Am9 | Fmaj7 | Cmaj7 | G6 | Am9 | Fmaj7 | Dm9 | E7sus4  (second half ends on E for the turnaround)
GAME_CHORDS = [
    (45, [57, 60, 64, 67, 71]),
    (41, [53, 57, 60, 64]),
    (36, [55, 59, 60, 64]),
    (43, [55, 59, 62, 64]),
    (45, [57, 60, 64, 67, 71]),
    (41, [53, 57, 60, 64]),
    (38, [53, 57, 60, 64]),
    (40, [57, 59, 62, 64]),
]
GAME_CHORDS_2 = GAME_CHORDS[:7] + [(40, [56, 59, 62, 64])]
GAME_PROG = GAME_CHORDS + GAME_CHORDS_2

# Original hook for bars 9-16: (beat, midi, length in beats)
GAME_HOOK = [
    [(0, 76, 1.5), (1.5, 79, 0.5), (2, 81, 1), (3, 83, 1)],
    [(0, 84, 1.5), (1.5, 83, 0.5), (2, 81, 1), (3, 76, 1)],
    [(0, 79, 2), (2, 76, 0.5), (2.5, 79, 0.5), (3, 83, 1)],
    [(0, 81, 3), (3.5, 79, 0.5)],
    [(0, 76, 1.5), (1.5, 79, 0.5), (2, 81, 1), (3, 84, 1)],
    [(0, 88, 1.5), (1.5, 86, 0.5), (2, 84, 1), (3, 81, 1)],
    [(0, 86, 1), (1, 84, 1), (2, 81, 1), (3, 77, 1)],
    [(0, 76, 2), (2, 80, 1), (3, 83, 1)],
]
# Call-and-answer phrases for the first half
GAME_CALLS = {3: [(2, 76, 0.5), (2.5, 79, 0.5), (3, 81, 1)], 7: [(2, 81, 0.5), (2.5, 83, 0.5), (3, 88, 1)]}


def track_game(layer):
    random.seed("game-" + layer)
    s = Song(GAME_SPB, 16, tail_s=4.0)
    beat_s = GAME_SPB / SR
    if layer == "a":
        for bar, (root, notes) in enumerate(GAME_PROG):
            st = s.at(bar)
            s.stereo(st, pad([midi(m) for m in notes], 4 * beat_s, release=0.9, attack=0.35, cutoff=1500.0), 1.0, send=0.55)
            # syncopated sub bass
            f = midi(root)
            for beat, ln, octv, g in ((0, 1.5, 0, 1.0), (1.5, 0.45, 12, 0.55), (2.5, 0.45, 0, 0.75), (3, 0.9, 0, 0.85)):
                s.mono(s.at(bar, beat), sub_bass(f * (2 if octv else 1), ln * beat_s, grit=0.25), 0.62 * g)
            # soft air swell into each phrase start
            if bar % 8 == 7:
                s.mono(s.at(bar, 2), riser(2 * beat_s), 0.06, send=0.5)
        l, r = s.render(wet=0.35, size=1.3, fb=0.86)
    elif layer == "b":
        pattern = [0, 2, 1, 3, 2, 4, 3, 1, 0, 2, 1, 3, 4, 3, 2, 1]
        for bar, (root, notes) in enumerate(GAME_PROG):
            tones = [m + 12 for m in notes[:4]] + [notes[0] + 24]
            for step in range(16):
                m = tones[pattern[step] % len(tones)]
                accent = 1.0 if step % 4 == 0 else (0.72 if step % 2 == 0 else 0.55)
                pan = -0.35 if step % 2 == 0 else 0.35
                s.mono(s.at(bar, step * 0.25), pluck(midi(m), 0.32, bright=0.9 * accent + 0.2), 0.45 * accent, pan=pan, send=0.25, delay=0.35)
            if bar % 2 == 0:
                s.mono(s.at(bar), bell(midi(notes[-1] + 24), 1.8, bright=0.8, decay=2.2), 0.2, pan=0.2, send=0.6)
        l, r = s.render(wet=0.3, size=1.2, fb=0.84, delay_beats=0.75, delay_fb=0.32)
    else:
        for bar in range(16):
            second = bar >= 8
            for beat in (0, 2):
                s.mono(s.at(bar, beat), kick(), 0.85)
            if bar % 2 == 1:
                s.mono(s.at(bar, 2.75), kick(), 0.5)
            for beat in (1, 3):
                s.mono(s.at(bar, beat), clap(), 0.42, send=0.25)
            for k in range(8):
                b = k * 0.5
                if k % 2 == 1:
                    s.mono(s.at(bar, b), hat(), 0.3, pan=0.25)
                elif second:
                    s.mono(s.at(bar, b), hat(), 0.12, pan=0.25)
            for k in range(16):
                s.mono(s.at(bar, k * 0.25), shaker(), 0.05 + (0.04 if k % 4 == 2 else 0.0), pan=-0.4)
            if bar % 4 == 3:
                s.mono(s.at(bar, 3.5), hat(True), 0.25, pan=0.25)
            if bar in (0, 8):
                s.mono(s.at(bar), crash(), 0.22, send=0.3)
            if bar in (7, 15):
                for k, f in enumerate((180.0, 150.0, 120.0)):
                    s.mono(s.at(bar, 3 + k * 0.25), tom(f), 0.35, pan=0.3 - 0.3 * k, send=0.2)
            phrase = GAME_HOOK[bar - 8] if second else GAME_CALLS.get(bar, [])
            for beat, m, ln in phrase:
                s.mono(s.at(bar, beat), lead(midi(m), ln * beat_s), 0.3, send=0.4, delay=0.25)
        l, r = s.render(wet=0.25, size=1.2, fb=0.84, delay_beats=0.75, delay_fb=0.3)
    return ("game_" + layer, l, r)


MENU_PROG = [
    (38, [57, 61, 64, 66]),
    (35, [57, 62, 64, 66]),
    (43, [54, 59, 61, 62]),
    (45, [52, 54, 59, 64]),
]
MENU_MELODY = {
    4: [(0, 78, 1.5), (1.5, 76, 0.5), (2, 81, 2)],
    5: [(0, 78, 1), (1, 74, 1), (2, 76, 2)],
    6: [(0, 74, 1), (1, 73, 0.5), (1.5, 74, 0.5), (2, 83, 2)],
    7: [(0, 81, 1.5), (1.5, 78, 0.5), (2, 76, 2)],
    8: [(0, 81, 1.5), (1.5, 78, 0.5), (2, 85, 2)],
    9: [(0, 83, 1), (1, 81, 1), (2, 78, 2)],
    10: [(0, 86, 1.5), (1.5, 85, 0.5), (2, 83, 1), (3, 81, 1)],
    11: [(0, 76, 3)],
}


def track_menu():
    random.seed("menu")
    s = Song(MENU_SPB, 12, tail_s=5.0)
    beat_s = MENU_SPB / SR
    arp = [0, 1, 2, 3, 2, 1, 3, 0]
    for bar in range(12):
        root, notes = MENU_PROG[bar % 4]
        s.stereo(s.at(bar), pad([midi(m) for m in notes], 4 * beat_s, release=1.6, attack=0.9, cutoff=1300.0, detune=11.0), 1.0, send=0.7)
        s.mono(s.at(bar), sub_bass(midi(root), 3.6 * beat_s, release=0.4, drive=1.1), 0.42)
        for k in range(8):
            if k in (3, 7) and bar % 2 == 0:
                continue
            m = notes[arp[k]] + 12 + (12 if k >= 4 and bar % 4 == 2 else 0)
            s.mono(s.at(bar, k * 0.5), bell(midi(m), 1.4, bright=0.55, decay=3.2), 0.11 + (0.03 if k == 0 else 0.0),
                   pan=(-0.5 + k / 7.0), send=0.6, delay=0.3)
        if bar >= 4:
            s.mono(s.at(bar, 0), kick(0.4, 0.4), 0.32)
            s.mono(s.at(bar, 2.5), kick(0.4, 0.4), 0.18)
            for k in range(8):
                s.mono(s.at(bar, k * 0.5), shaker(), 0.05 if k % 2 else 0.03, pan=0.3)
            s.mono(s.at(bar, 3), clap(), 0.08, send=0.6)
        for beat, m, ln in MENU_MELODY.get(bar, []):
            s.mono(s.at(bar, beat), bell(midi(m), ln * beat_s + 1.2, bright=0.9, decay=1.6), 0.24, pan=0.1, send=0.55, delay=0.35)
    l, r = s.render(wet=0.42, size=1.45, fb=0.87, delay_beats=1.0, delay_fb=0.35)
    return ("menu", l, r)


BOSS_PROG = [(38, [62, 65, 69]), (34, [62, 65, 70]), (43, [62, 67, 70]), (45, [61, 64, 69])]
BOSS_MOTIF = [(0, 74, 1), (1, 77, 1), (2, 76, 1), (3, 73, 1)], [(0, 74, 2), (2, 69, 2)]


def track_boss():
    random.seed("boss")
    s = Song(BOSS_SPB, 16, tail_s=3.5)
    beat_s = BOSS_SPB / SR
    ostinato = [0, 0, 12, 0, 0, 7, 0, 12, 0, 0, 12, 0, 3, 0, 7, 12]
    for bar in range(16):
        root, notes = BOSS_PROG[(bar // 2) % 4]
        for k in range(16):
            m = root + ostinato[k]
            acc = 1.0 if k % 4 == 0 else 0.7
            s.mono(s.at(bar, k * 0.25), sub_bass(midi(m), 0.2 * beat_s, release=0.03, drive=1.8, grit=0.8), 0.32 * acc)
        # pumping 8th-note stabs (duck after each kick)
        for k in range(8):
            g = 0.55 if k % 2 == 0 else 1.0
            stab = pad([midi(n) for n in notes], 0.42 * beat_s, release=0.12, attack=0.01, cutoff=2400.0, detune=14.0)
            s.stereo(s.at(bar, k * 0.5), stab, 0.55 * g, send=0.25)
        for beat in range(4):
            s.mono(s.at(bar, beat), kick(0.38, 1.2), 0.9)
        for beat in (1, 3):
            s.mono(s.at(bar, beat), clap(), 0.45, send=0.3)
        for k in range(16):
            s.mono(s.at(bar, k * 0.25), hat(), 0.22 if k % 2 else 0.12, pan=0.3)
        if bar in (0, 8):
            s.mono(s.at(bar), crash(1.8), 0.3, send=0.3)
            s.mono(s.at(bar), brass([midi(m) for m in (50, 57, 62, 65)], 1.4, 300.0, 2600.0), 0.6, send=0.5)
        if bar in (6, 14):
            s.mono(s.at(bar), riser(8 * beat_s), 0.16, send=0.4)
        if bar in (7, 15):
            for k, f in enumerate((200.0, 170.0, 140.0, 110.0)):
                s.mono(s.at(bar, 2 + k * 0.5), tom(f), 0.45, pan=0.4 - 0.25 * k, send=0.2)
        if bar >= 8:
            for beat, m, ln in BOSS_MOTIF[bar % 2]:
                s.mono(s.at(bar, beat), bell(midi(m), ln * beat_s + 0.8, bright=1.2, decay=2.0, ratio=1.41), 0.22, send=0.5, delay=0.3)
    l, r = s.render(wet=0.24, size=1.1, fb=0.82, delay_beats=0.75, delay_fb=0.3)
    return ("boss", l, r)


def stinger_win():
    random.seed("win")
    n = secs(2.6)
    l = zeros(n)
    r = zeros(n)
    sl = zeros(n)
    sr = zeros(n)
    hit = secs(0.3)
    sw = riser(0.3)
    place(l, r, 0, sw, 0.25)
    for k, m in enumerate((69, 73, 76, 81)):
        b = bell(midi(m + 12), 1.6, bright=1.0, decay=2.4)
        place(l, r, secs(0.07 * k), b, 0.28, pan=-0.4 + 0.27 * k)
        place(sl, sr, secs(0.07 * k), b, 0.2, pan=-0.4 + 0.27 * k)
    st = brass([midi(m) for m in (57, 61, 64, 69, 73)], 1.9, 400.0, 4200.0)
    place(l, r, hit, st, 0.9)
    place(sl, sr, hit, st, 0.5)
    place(l, r, hit, sub_bass(midi(33), 1.2, release=0.6), 0.55)
    place(l, r, hit, kick(0.5, 1.2), 0.7)
    place(l, r, hit, crash(2.2), 0.3)
    for k in range(10):
        m = random.choice((81, 85, 88, 93, 97))
        b = bell(midi(m), 0.9, bright=0.6, decay=4.0)
        p = random.uniform(-0.8, 0.8)
        at = hit + secs(0.12 + k * 0.11)
        place(l, r, at, b, 0.12, pan=p)
        place(sl, sr, at, b, 0.12, pan=p)
    vl, vr, w = stereo_reverb(sl, sr, 0.35, 1.3, 0.84)
    add_into(l, 0, vl, w)
    add_into(r, 0, vr, w)
    return ("stinger_win", fade_edges(l, 0.002, 0.5), fade_edges(r, 0.002, 0.5))


def stinger_lose():
    random.seed("lose")
    n = secs(2.1)
    l = zeros(n)
    r = zeros(n)
    sl = zeros(n)
    sr = zeros(n)
    pl, pr = pad([midi(m) for m in (50, 53, 57)], 1.4, release=0.6, attack=0.08, cutoff=1400.0, bright_end=300.0)
    add_into(l, 0, pl, 1.2)
    add_into(r, 0, pr, 1.2)
    add_into(sl, 0, pl, 0.6)
    add_into(sr, 0, pr, 0.6)
    for k, m in enumerate((74, 69, 65, 62)):
        b = bell(midi(m), 1.2, bright=0.7, decay=2.6)
        place(l, r, secs(0.35 * k), b, 0.3, pan=0.3 - 0.2 * k)
        place(sl, sr, secs(0.35 * k), b, 0.3, pan=0.3 - 0.2 * k)
    place(l, r, 0, sub_bass(midi(26), 0.9, release=0.5, drive=1.0), 0.45)
    vl, vr, w = stereo_reverb(sl, sr, 0.4, 1.3, 0.85)
    add_into(l, 0, vl, w)
    add_into(r, 0, vr, w)
    return ("stinger_lose", fade_edges(l, 0.002, 0.5), fade_edges(r, 0.002, 0.5))


# ----------------------------------------------------------------------------- sound effects

PENTA = [76, 79, 81, 84, 86, 88, 91, 93]  # E5 G5 A5 C6 D6 E6 G6 A6 (A minor pentatonic)


def metal_clank(dur=0.25, base=320.0, decay=18.0):
    n = secs(dur)
    out = zeros(n)
    for k, ratio in enumerate((1.0, 1.71, 2.53, 3.85, 5.12)):
        add_into(out, 0, mul(sine(base * ratio, n, k), env_ar(n, 0.0005, 0.02, decay=decay * (1 + 0.35 * k))), 0.5 / (1 + k * 0.5))
    nz = mul(biquad(noise(n), "bp", base * 6, 1.5), env_ar(n, 0.0003, 0.01, decay=90.0))
    add_into(out, 0, nz, 0.5)
    return out


def thump(f0=110.0, f1=48.0, dur=0.22, decay=16.0):
    n = secs(dur)
    return mul(sweep_sine(f0, f1, n, 0.4), env_ar(n, 0.001, 0.03, decay=decay))


def whoosh(dur, f0, f1, q=1.2, shape=1.0):
    n = secs(dur)
    nz = biquad_sweep(noise(n), "bp", lambda t: f0 * (f1 / f0) ** t, q)
    e = array("d", [math.sin(math.pi * (i / n) ** shape) ** 2 for i in range(n)])
    return mul(nz, e)


def mono_reverb(x, wet=0.25, size=0.8, fb=0.78):
    pad_n = secs(0.6)
    y = zeros(len(x) + pad_n)
    add_into(y, 0, x)
    w = reverb(y, size, fb, 6000.0)
    add_into(y, 0, w, wet)
    return y


def echo(x, delay_s=0.11, fb=0.3, mix=0.35, extra=0.4):
    y = zeros(len(x) + secs(extra))
    add_into(y, 0, x)
    add_into(y, 0, feedback_delay(y, delay_s, fb), mix)
    return y


def trim(x, dur):
    return x[:secs(dur)]


def sfx_hit(k):
    f = midi(PENTA[k])
    b = bell(f, 0.42, bright=1.0, decay=6.0)
    body = mul(sine(f / 2.0, secs(0.42)), env_ar(secs(0.42), 0.002, 0.05, decay=10.0))
    x = add(b, scale(body, 0.25))
    return fade_edges(trim(echo(x, 0.09, 0.25, 0.25, 0.1), 0.45), 0.002, 0.06)


def build_sfx(name):
    random.seed("sfx-" + name)
    target = PEAK
    if name == "tap":
        n = secs(0.08)
        x = mul(sine(1850.0, n), env_ar(n, 0.0005, 0.01, decay=80.0))
        add_into(x, 0, mul(hpf1(noise(n), 3000.0), env_ar(n, 0.0003, 0.005, decay=400.0)), 0.4)
        target = PEAK * 0.5
    elif name == "button":
        n = secs(0.12)
        x = mul(sweep_sine(620.0, 980.0, n, 0.5), env_ar(n, 0.001, 0.03, decay=30.0))
        add_into(x, 0, mul(hpf1(noise(secs(0.01)), 2500.0), env_ar(secs(0.01), 0.0003, 0.004)), 0.3)
        target = PEAK * 0.6
    elif name == "seal":
        x = zeros(secs(0.42))
        add_into(x, 0, thump(95.0, 45.0, 0.2, 18.0), 0.9)
        add_into(x, 0, metal_clank(0.26, 290.0, 16.0), 0.7)
        add_into(x, secs(0.12), metal_clank(0.12, 760.0, 40.0), 0.35)
        x = mono_reverb(x, 0.12, 0.6)[:secs(0.42)]
    elif name == "reveal":
        x = zeros(secs(0.45))
        add_into(x, 0, whoosh(0.3, 1500.0, 7000.0, 1.0), 0.25)
        for k, m in enumerate((88, 95, 100)):
            add_into(x, secs(0.03 * k), bell(midi(m), 0.38, 0.7, 7.0), 0.35)
    elif name == "cue":
        n = secs(0.14)
        x = mul(sweep_sine(1100.0, 1650.0, n, 0.3), env_ar(n, 0.002, 0.03, decay=18.0))
        add_into(x, 0, mul(sine(2200.0, n), env_ar(n, 0.001, 0.02, decay=40.0)), 0.2)
        x = trim(echo(x, 0.06, 0.3, 0.3, 0.12), 0.26)
    elif name.startswith("hit_"):
        x = sfx_hit(int(name[4:]))
    elif name == "miss":
        n = secs(0.3)
        sq = array("d", [1.0 if (int(i * 142.0 * 2 / SR) % 2) else -1.0 for i in range(n)])
        held = array("d", sq)
        hold = 0.0
        for i in range(n):          # sample-and-hold "glitch"
            if i % 7 == 0:
                hold = sq[i]
            held[i] = hold
        x = mul(lpf2(held, 1400.0), env_ar(n, 0.002, 0.06, decay=6.0))
        add_into(x, 0, mul(sweep_sine(420.0, 160.0, secs(0.12)), env_ar(secs(0.12), 0.001, 0.02)), 0.6)
        x = scale(x, 0.8)
    elif name == "slow":
        n = secs(0.38)
        x = mul(sweep_sine(880.0, 300.0, n, 0.8), env_ar(n, 0.003, 0.08))
        x = add(x, scale(mul(sweep_sine(1760.0, 600.0, n, 0.8), env_ar(n, 0.003, 0.08, decay=8.0)), 0.15))
    elif name == "swap":
        x = whoosh(0.45, 400.0, 2600.0, 1.1, 0.8)
        add_into(x, secs(0.18), whoosh(0.25, 2600.0, 900.0, 1.4), 0.6)
    elif name == "spin":
        x = zeros(secs(0.62))
        t = 0.0
        k = 0
        while t < 0.55:
            add_into(x, secs(t), metal_clank(0.04, 1200.0 + 300.0 * (k % 2), 90.0), 0.4)
            gap = 0.075 - 0.05 * math.sin(math.pi * t / 0.55)
            t += gap
            k += 1
        n = secs(0.6)
        whirr = lpf_sweep(osc_table(saw_table(110.0), 110.0, n), 300.0, 1800.0)
        e = array("d", [math.sin(math.pi * i / n) for i in range(n)])
        add_into(x, 0, mul(whirr, e), 0.35)
    elif name == "ring_crack":
        x = zeros(secs(1.05))
        add_into(x, 0, mul(hpf1(noise(secs(0.1)), 2000.0), env_ar(secs(0.1), 0.0005, 0.02, decay=40.0)), 0.6)
        for k in range(40):
            f = random.uniform(2200.0, 7500.0)
            d = random.uniform(0.02, 0.07)
            g = mul(sine(f, secs(d)), env_ar(secs(d), 0.0005, 0.01, decay=60.0))
            add_into(x, secs(random.uniform(0.0, 0.4) ** 1.6), g, random.uniform(0.1, 0.3))
        add_into(x, secs(0.05), bell(midi(93), 0.9, 1.0, 3.5), 0.45)
        add_into(x, secs(0.05), bell(midi(88), 0.9, 0.8, 3.5), 0.3)
        x = fade_edges(mono_reverb(x, 0.25, 0.9)[:secs(0.9)], 0.002, 0.2)
    elif name == "door_spin":
        n = secs(0.92)
        rumble = mul(lpf2(noise(n), 220.0), array("d", [min(1.0, i / 4000.0) for i in range(n)]))
        x = scale(rumble, 1.2)
        grind = lpf2(osc_table(saw_table(55.0), 55.0, n), 600.0)
        add_into(x, 0, grind, 0.35)
        t = 0.0
        k = 0
        while t < 0.85:
            add_into(x, secs(t), metal_clank(0.06, 420.0 + 30.0 * k, 50.0), 0.35)
            t += 0.07
            k += 1
        x = mul(x, env_ar(n, 0.02, 0.1))
    elif name == "door_bolts":
        x = zeros(secs(0.46))
        for k in range(3):
            st = secs(0.13 * k)
            add_into(x, st, thump(85.0 - 8 * k, 40.0, 0.18, 20.0), 0.9)
            add_into(x, st, metal_clank(0.12, 230.0 - 20 * k, 26.0), 0.45)
        x = mono_reverb(x, 0.1, 0.7)[:secs(0.46)]
    elif name == "door_open":
        x = zeros(secs(1.4))
        add_into(x, 0, whoosh(1.0, 250.0, 4000.0, 0.9, 0.7), 0.6)
        pl, pr = pad([midi(m) for m in (57, 61, 64, 69, 73)], 0.9, release=0.5, attack=0.6, cutoff=900.0, bright_end=6000.0)
        add_into(x, secs(0.0), array("d", map(operator.add, pl, pr)), 1.2)
        for k, m in enumerate((81, 85, 88, 93)):
            add_into(x, secs(0.6 + 0.06 * k), bell(midi(m), 0.7, 0.8, 4.0), 0.3)
        x = trim(mono_reverb(x, 0.25, 1.0), 1.4)
        x = fade_edges(x, 0.005, 0.25)
    elif name == "coin":
        x = zeros(secs(0.45))
        add_into(x, 0, bell(midi(95), 0.45, 1.2, 7.0, ratio=1.41), 0.5)
        add_into(x, secs(0.06), bell(midi(100), 0.42, 1.2, 7.0, ratio=1.41), 0.6)
    elif name.startswith("star_"):
        k = int(name[5:])
        base = {1: 76, 2: 81, 3: 85}[k]
        x = zeros(secs(0.55))
        add_into(x, 0, thump(130.0, 60.0, 0.15, 25.0), 0.7)
        for j, m in enumerate((base, base + 7, base + 12)):
            add_into(x, secs(0.015 * j), bell(midi(m), 0.53, 0.9, 5.0), 0.3)
        for j in range(4):
            add_into(x, secs(0.08 + 0.05 * j), bell(midi(base + 24 + 2 * j), 0.25, 0.5, 12.0), 0.08)
    elif name == "lose":
        n = secs(1.0)
        x = zeros(n)
        for k, (f0, f1) in enumerate(((440.0, 330.0), (330.0, 220.0))):
            m = secs(0.48)
            body = add(sweep_sine(f0, f1, m, 1.0), scale(sweep_sine(f0 * 2, f1 * 2, m, 1.0), 0.25))
            wob = array("d", [0.85 + 0.15 * math.sin(TAU * 7 * i / SR) for i in range(m)])
            tone = mul(mul(body, env_ar(m, 0.01, 0.1)), wob)
            add_into(x, secs(0.48 * k), tone, 0.6)
        x = trim(mono_reverb(x, 0.2, 0.8), 0.9)
        x = fade_edges(x, 0.003, 0.15)
    elif name == "shield":
        n = secs(0.62)
        x = zeros(n)
        for f, g in ((110.0, 0.5), (165.0, 0.35), (220.0, 0.2)):
            ph = 0.0
            tone = zeros(n)
            for i in range(n):
                ph += TAU * f * (1.0 + 1.0 * i / n) / SR
                tone[i] = math.sin(ph) + 0.3 * math.sin(2 * ph)
            add_into(x, 0, tone, g)
        x = lpf_sweep(x, 300.0, 4000.0)
        x = mul(x, env_ar(n, 0.08, 0.12))
        add_into(x, secs(0.42), bell(midi(91), 0.17, 0.7, 10.0), 0.3)
        x = x[:secs(0.58)]
    elif name == "freeze":
        n = secs(0.72)
        x = zeros(n)
        add_into(x, 0, mul(whoosh(0.7, 3000.0, 6000.0, 0.8), env_ar(secs(0.7), 0.01, 0.2)), 0.25)
        for k in range(45):
            at = secs(random.uniform(0.0, 0.55))
            c = mul(hpf1(noise(secs(0.006)), 4000.0), env_ar(secs(0.006), 0.0002, 0.003))
            add_into(x, at, c, random.uniform(0.3, 0.8))
        for k, m in enumerate((100, 96, 93, 88)):
            add_into(x, secs(0.05 + 0.07 * k), bell(midi(m), 0.4, 0.5, 6.0), 0.18)
    elif name == "peek":
        x = zeros(secs(0.45))
        for k in range(6):
            m = PENTA[min(7, k + 2)] + 12
            add_into(x, secs(0.045 * k), bell(midi(m), 0.3, 0.6, 10.0), 0.2)
        add_into(x, 0, whoosh(0.35, 3000.0, 8000.0), 0.08)
    elif name == "hold":
        x = zeros(secs(0.32))
        for k, m in enumerate((76, 81)):
            n = secs(0.22)
            add_into(x, secs(0.08 * k), mul(sine(midi(m), n), env_ar(n, 0.005, 0.06, decay=8.0)), 0.5)
        target = PEAK * 0.6
    elif name == "chest":
        x = zeros(secs(1.25))
        add_into(x, 0, thump(150.0, 70.0, 0.2, 18.0), 0.6)
        add_into(x, 0, metal_clank(0.15, 520.0, 30.0), 0.3)
        add_into(x, secs(0.05), whoosh(0.5, 600.0, 5000.0, 0.9), 0.2)
        for k, m in enumerate((69, 73, 76, 81, 85, 88)):
            add_into(x, secs(0.12 + 0.06 * k), bell(midi(m + 12), 0.8, 0.9, 3.5), 0.22)
        x = trim(mono_reverb(x, 0.25, 1.0), 1.1)
        x = fade_edges(x, 0.002, 0.25)
    elif name == "spin_tick":
        n = secs(0.04)
        x = mul(sine(2400.0, n), env_ar(n, 0.0003, 0.005, decay=150.0))
        add_into(x, 0, mul(hpf1(noise(n), 3000.0), env_ar(n, 0.0002, 0.003, decay=500.0)), 0.5)
        target = PEAK * 0.5
    elif name == "reward":
        x = zeros(secs(1.25))
        st = brass([midi(m) for m in (57, 64, 69, 73)], 0.22, 600.0, 3000.0)
        add_into(x, 0, st, 0.7)
        add_into(x, secs(0.24), brass([midi(m) for m in (59, 66, 71, 75)], 0.18, 600.0, 3000.0), 0.6)
        add_into(x, secs(0.44), brass([midi(m) for m in (61, 69, 73, 76)], 0.7, 500.0, 4500.0), 0.8)
        for k, m in enumerate((88, 93, 97)):
            add_into(x, secs(0.44 + 0.05 * k), bell(midi(m), 0.6, 0.8, 4.0), 0.18)
        x = trim(mono_reverb(x, 0.25, 1.1), 1.1)
        x = fade_edges(x, 0.002, 0.3)
    elif name == "unlock":
        x = zeros(secs(0.8))
        add_into(x, 0, metal_clank(0.1, 700.0, 40.0), 0.4)
        for k, m in enumerate((88, 93, 97)):
            add_into(x, secs(0.08 + 0.09 * k), bell(midi(m), 0.55, 0.9, 4.5), 0.35)
        x = trim(mono_reverb(x, 0.2, 0.9), 0.7)
        x = fade_edges(x, 0.002, 0.2)
    elif name == "purchase":
        x = zeros(secs(0.55))
        add_into(x, 0, metal_clank(0.08, 900.0, 45.0), 0.3)
        add_into(x, secs(0.05), bell(midi(100), 0.5, 1.3, 6.0, ratio=1.41), 0.45)
        add_into(x, secs(0.12), bell(midi(107), 0.45, 1.3, 6.0, ratio=1.41), 0.45)
        add_into(x, secs(0.12), mul(hpf1(noise(secs(0.25)), 5000.0), env_ar(secs(0.25), 0.002, 0.05, decay=14.0)), 0.25)
        for k in range(5):
            add_into(x, secs(0.2 + 0.04 * k), metal_clank(0.04, 2200.0 + 300 * k, 80.0), 0.12)
    elif name == "level_start":
        x = zeros(secs(0.82))
        add_into(x, 0, whoosh(0.7, 300.0, 6000.0, 1.0, 0.6), 0.5)
        rise = lpf_sweep(osc_table(saw_table(220.0), 220.0, secs(0.7)), 300.0, 5000.0)
        ph = mul(rise, array("d", [(i / secs(0.7)) ** 2 for i in range(secs(0.7))]))
        add_into(x, 0, ph, 0.25)
        add_into(x, secs(0.62), bell(midi(88), 0.2, 1.0, 6.0), 0.4)
        x = fade_edges(trim(x, 0.82), 0.002, 0.08)
    elif name == "countdown":
        n = secs(0.08)
        x = mul(sine(1000.0, n), env_ar(n, 0.001, 0.02, decay=30.0))
        target = PEAK * 0.55
    else:
        raise ValueError(name)
    x = hpf1(x, 25.0)  # DC blocker
    x = fade_edges(x)
    (x,) = normalize([x], target)
    return (name, x)


SFX = (["tap", "button", "seal", "reveal", "cue"] + ["hit_%d" % k for k in range(8)] +
       ["miss", "slow", "swap", "spin", "ring_crack", "door_spin", "door_bolts", "door_open", "coin",
        "star_1", "star_2", "star_3", "lose", "shield", "freeze", "peek", "hold", "chest", "spin_tick",
        "reward", "unlock", "purchase", "level_start", "countdown"])


# ----------------------------------------------------------------------------- output


def to_int16(chans):
    if len(chans) == 1:
        data = [int(round(max(-1.0, min(1.0, v)) * 32767.0)) for v in chans[0]]
    else:
        l, r = chans
        data = []
        ex = data.extend
        for a, b in zip(l, r):
            ex((int(round(max(-1.0, min(1.0, a)) * 32767.0)), int(round(max(-1.0, min(1.0, b)) * 32767.0))))
    out = array("h", data)
    if sys.byteorder != "little":
        out.byteswap()
    return out


def write_wav(path, chans):
    pcm = to_int16(chans)
    with wave.open(path, "wb") as w:
        w.setnchannels(len(chans))
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())


def encode_m4a(wav_path, out_path):
    if os.path.exists(out_path):
        os.remove(out_path)
    subprocess.run(["afconvert", "-f", "m4af", "-d", "aac", "-b", "96000", wav_path, out_path], check=True)


def job_sfx(name):
    name, x = build_sfx(name)
    write_wav(os.path.join(RAW, "sfx_" + name + ".wav"), [x])
    return name, len(x)


def job_music(kind):
    if kind.startswith("game_"):
        return track_game(kind[-1])
    if kind == "menu":
        return track_menu()
    if kind == "boss":
        return track_boss()
    if kind == "stinger_win":
        return stinger_win()
    return stinger_lose()


def finish_music(name, l, r, gain=None):
    if gain is None:
        l, r = soft_clip(l, 1.05), soft_clip(r, 1.05)
        l, r = normalize([l, r])
    else:
        l, r = scale(l, gain), scale(r, gain)
    out_name = name if name.startswith("stinger") else "mus_" + name
    wav_path = os.path.join(BUILD, out_name + ".wav")
    write_wav(wav_path, [l, r])
    encode_m4a(wav_path, os.path.join(RAW, out_name + ".m4a"))
    return out_name, len(l)


def main():
    os.makedirs(RAW, exist_ok=True)
    os.makedirs(BUILD, exist_ok=True)
    music_jobs = ["game_a", "game_b", "game_c", "menu", "boss", "stinger_win", "stinger_lose"]
    results = {}
    with ProcessPoolExecutor() as ex:
        mfut = {k: ex.submit(job_music, k) for k in music_jobs}
        sfut = [ex.submit(job_sfx, s) for s in SFX]
        for f in sfut:
            name, n = f.result()
            print("sfx_%-12s %6.3f s" % (name, n / SR))
        tracks = {k: f.result() for k, f in mfut.items()}
    # The gameplay layers share one gain: their sum peaks at -1 dBFS, so they mix at unity at runtime.
    la, ra = tracks["game_a"][1:]
    lb, rb = tracks["game_b"][1:]
    lc, rc = tracks["game_c"][1:]
    assert len(la) == len(lb) == len(lc), "game layers differ in length"
    sum_l = array("d", map(lambda a, b, c: a + b + c, la, lb, lc))
    sum_r = array("d", map(lambda a, b, c: a + b + c, ra, rb, rc))
    g = PEAK / max(peak(sum_l), peak(sum_r))
    for k in ("game_a", "game_b", "game_c"):
        name, l, r = tracks[k]
        out, n = finish_music(name, l, r, gain=g)
        results[out] = n
    for k in ("menu", "boss", "stinger_win", "stinger_lose"):
        name, l, r = tracks[k]
        out, n = finish_music(name, l, r)
        results[out] = n
    for k, n in results.items():
        print("%-14s %d samples (%.3f s)" % (k, n, n / SR))
    print("game layer gain %.3f, loop length %d samples" % (g, len(la)))


if __name__ == "__main__":
    main()
