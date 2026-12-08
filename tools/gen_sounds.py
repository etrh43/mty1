#!/usr/bin/env python3
"""Synthesises every Golf GTI sound (mono, 44.1 kHz, Ogg Vorbis).

Run from the repo root: python tools/gen_sounds.py [name ...]  (needs numpy and ffmpeg/libvorbis; with names,
only those sounds are rendered).

Loops (engine_*, horn, skid, wind, gravel) are built cyclically (whole numbers of cycles,
FFT-shaped noise) so they repeat without a click. CarSounds.java plays engine_low at
pitch rpm/1500 and engine_high at pitch rpm/4000, so the loops are rendered at 1500 and
4000 rpm: a four-stroke four-cylinder fires at rpm/30 Hz (50 Hz and 133.3 Hz).
"""
import os
import subprocess
import sys
import tempfile
import wave

import numpy as np

SR = 44100
rng = np.random.default_rng(1987)
OUT = os.path.join("src", "main", "resources", "assets", "golfgti", "sounds")
TAU = 2 * np.pi


def tt(dur):
    return np.arange(int(round(dur * SR))) / SR


def fnoise(n, lo, hi, slope=0.0, seed_rng=None):
    """Cyclic noise band-limited to lo..hi Hz with spectrum ~ f^-slope (unit RMS)."""
    r = seed_rng or rng
    f = np.fft.rfftfreq(n, 1 / SR)
    spec = (r.normal(size=f.size) + 1j * r.normal(size=f.size))
    shape = np.where((f >= lo) & (f <= hi), (np.maximum(f, 20) / 1000.0) ** -slope, 0.0)
    # soft band edges
    shape *= 1 / (1 + (lo / np.maximum(f, 1)) ** 4) / (1 + (f / hi) ** 4)
    spec[0] = 0
    x = np.fft.irfft(spec * shape, n)
    return x / (np.sqrt((x ** 2).mean()) + 1e-12)


def lowpass(x, fc, order=2):
    f = np.fft.rfftfreq(len(x), 1 / SR)
    return np.fft.irfft(np.fft.rfft(x) / (1 + (f / fc) ** (2 * order)), len(x))


def highpass(x, fc, order=2):
    f = np.fft.rfftfreq(len(x), 1 / SR)
    g = 1 / (1 + (fc / np.maximum(f, 1e-3)) ** (2 * order))
    return np.fft.irfft(np.fft.rfft(x) * g, len(x))


def bandpass(x, lo, hi):
    return highpass(lowpass(x, hi), lo)


def env_fade(x, a=0.004, r=0.01):
    n = len(x)
    e = np.ones(n)
    na, nr = int(a * SR), int(r * SR)
    if na:
        e[:na] = np.sin(np.linspace(0, np.pi / 2, na)) ** 2
    if nr:
        e[-nr:] *= np.cos(np.linspace(0, np.pi / 2, nr)) ** 2
    return x * e


def ring(t, freqs, decays, amps):
    y = np.zeros_like(t)
    for f, d, a in zip(freqs, decays, amps):
        y += a * np.sin(TAU * f * t + rng.uniform(0, TAU)) * np.exp(-t * d)
    return y


def place(buf, sig, at):
    i = int(at * SR)
    m = min(len(sig), len(buf) - i)
    if m > 0:
        buf[i:i + m] += sig[:m]


def write(name, x, peak_db, loop=False):
    x = x - (x.mean() if loop else 0)
    x = x / (np.abs(x).max() + 1e-12) * 10 ** (peak_db / 20)
    path = os.path.join(OUT, name + ".ogg")
    with tempfile.TemporaryDirectory() as d:
        w = os.path.join(d, "a.wav")
        with wave.open(w, "wb") as f:
            f.setnchannels(1)
            f.setsampwidth(2)
            f.setframerate(SR)
            f.writeframes((np.clip(x, -1, 1) * 32767).astype("<i2").tobytes())
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", w, "-ac", "1", "-ar", str(SR),
                        "-c:a", "libvorbis", "-q:a", "5", path], check=True)


# ---------------------------------------------------------------- engine

# Harmonic amplitudes by half-order k (k=2 is the firing frequency of a four-stroke four).
def engine_loop(rpm, cycles, bright, noise_level, peak):
    n = int(round(cycles / (rpm / 60.0) * SR))
    # exact: `cycles` engine cycles (2 revolutions each) fit in n samples
    base = cycles                       # half-order = `cycles` cycles per loop
    t = np.arange(n) / n
    ph = np.random.default_rng(7).uniform(0, TAU, 64)   # same phases in both loops
    x = np.zeros(n)
    for k in range(1, 41):
        if k % 2 == 0:
            a = 1.0 if k == 2 else 0.75 if k == 4 else 0.42 if k == 6 else 0.3
            a *= (2.0 / k) ** (0.9 - bright)
        else:
            a = 0.30 if k == 1 else 0.17 / (k ** 0.5)      # imperfect cylinder balance
        x += a * np.sin(TAU * k * base * t + ph[k])
    x *= 1 + 0.5 * np.cos(TAU * 2 * base * t + 0.4) * 0.15  # firing pulsation
    # cycle-to-cycle variation: slow cyclic amplitude wander, same on a per-cycle scale
    wander = lowpass(fnoise(n, 1, 400, 0), 1.5 * base / (n / SR) + 40)
    x *= 1 + 0.07 * wander / wander.std()
    # intake/exhaust noise pulsing at the firing rate
    nz = bandpass(fnoise(n, 100, 4500, 0.6), 150, 800 + 3000 * bright)
    nz *= 1 + 0.8 * np.cos(TAU * 2 * base * t + 1.1)
    rumble = lowpass(fnoise(n, 20, 120, 0), 90)
    x = x / x.std() + noise_level * nz + 0.25 * rumble
    return x, peak


# ---------------------------------------------------------------- one shots

def starter():
    t = tt(1.0)
    n = len(t)
    f = 55 + 85 * (1 - np.exp(-t * 6))                      # motor spins up
    ph = np.cumsum(f) / SR
    whir = sum(a * np.sin(TAU * h * ph) for h, a in ((1, 1), (2, .5), (5, .35), (9, .25)))
    whir *= 1 + 0.25 * np.sin(TAU * 12 * t)                 # compression strokes
    gear = np.sin(TAU * np.cumsum(5.5 * f) / SR) * 0.15
    mot = (whir + gear) * np.clip(1 - (t - 0.6) / 0.3, 0, 1) * np.clip(t / 0.05, 0, 1)
    mot += 0.2 * bandpass(fnoise(n, 200, 4000), 300, 3000) * np.clip(1 - (t - 0.6) / 0.3, 0, 1)
    # engine catches around 0.55 s and settles to idle (~850 rpm: 28 Hz firing)
    idle_f = 14 + 0 * t
    pe = np.cumsum(idle_f) / SR
    eng = sum(a * np.sin(TAU * k * pe) for k, a in ((1, .3), (2, 1), (4, .7), (6, .35), (8, .2)))
    eng *= 1 + 0.15 * lowpass(fnoise(n, 1, 200), 60)
    ec = np.clip((t - 0.55) / 0.2, 0, 1) ** 1.5
    eng = eng * ec
    return env_fade(mot * 0.7 + eng * 1.1, 0.01, 0.08)


def horn():
    # Seamless 1 s loop: 400 and 500 whole cycles.
    n = SR
    t = np.arange(n) / n
    x = np.zeros(n)
    for f0, a in ((400.0, 1.0), (500.0, 0.9)):
        w = np.sin(TAU * f0 * t)
        for h in range(2, 9):
            w += (1.0 / h ** 1.2) * np.sin(TAU * f0 * h * t + h)
        x += a * np.tanh(1.6 * w)
    return x


def siren_sweep(dur, cycles, lo, hi, rise):
    """
    An electronic siren through a horn loudspeaker, as a seamless loop: so many sweeps from lo to hi and back, rise
    being the share of each sweep spent going up. The pitch is trimmed so that the loop ends on a whole cycle.
    """
    n = int(SR * dur)
    u = (np.arange(n) / n * cycles) % 1.0
    up = 0.5 - 0.5 * np.cos(np.pi * np.clip(u / rise, 0, 1))
    down = 0.5 + 0.5 * np.cos(np.pi * np.clip((u - rise) / (1 - rise), 0, 1))
    f = lo * (hi / lo) ** np.where(u < rise, up, down)
    turns = np.cumsum(f) / SR
    phase = TAU * turns * (round(turns[-1]) / turns[-1])
    x = np.tanh(2.5 * np.sin(phase)) + 0.25 * np.sin(2 * phase + 0.6)
    # The horn passes little below 500 Hz and rings a little above 2 kHz
    return highpass(lowpass(x, 3800, order=2), 480, order=2) + 0.25 * bandpass(x, 1800, 3200)


def siren():
    return siren_sweep(4.0, 1, 640.0, 1480.0, 0.45)


def siren_yelp():
    return siren_sweep(1.2, 4, 700.0, 1600.0, 0.6)


def click(dur, freqs, decays, body=0.0, bodyf=300, noise=0.4, nbw=(1500, 6000), nd=500):
    t = tt(dur)
    y = ring(t, freqs, decays, [1.0 / (i + 1) ** .3 for i in range(len(freqs))])
    y += noise * bandpass(fnoise(len(t), *nbw), *nbw) * np.exp(-t * nd)
    if body:
        y += body * np.sin(TAU * bodyf * t) * np.exp(-t * 120)
    return env_fade(y, 0.0004, 0.006)


def blinker_on():
    return click(0.047, [1800, 2700, 4100], [180, 220, 300], 0.4, 600, 0.5, (1500, 5000), 450)


def blinker_off():
    return click(0.047, [1200, 2000, 3100], [150, 200, 260], 0.7, 450, 0.5, (1000, 4000), 400)


def switch():
    return click(0.067, [2200, 3600], [220, 300], 0.0, 0, 0.5, (1800, 6000), 380)


def shift():
    t = tt(0.2)
    y = np.zeros_like(t)
    place(y, click(0.09, [900, 1500, 2600], [90, 110, 160], 1.5, 160, 0.6, (500, 3500), 200), 0.0)
    place(y, 0.7 * click(0.08, [700, 1900, 2800], [100, 140, 190], 1.0, 130, 0.5, (500, 3000), 250), 0.11)
    return env_fade(y, 0.0004, 0.01)


def door():
    t = tt(0.3)
    y = 1.4 * np.sin(TAU * 78 * t * (1 - 0.2 * t)) * np.exp(-t * 28)
    y += 0.5 * np.sin(TAU * 140 * t) * np.exp(-t * 40)
    y += 0.25 * lowpass(fnoise(len(t), 50, 2500), 1800) * np.exp(-t * 60)
    place(y, 0.45 * click(0.1, [1100, 2400], [70, 120], 0, 0, 0.5, (800, 4000), 200), 0.09)
    return env_fade(y, 0.0006, 0.04)


def air_brake():
    """A bus's air let off as it stops: a thump of the valve, then a long hiss that thins out, and a pneumatic door cylinder's cough."""
    n = int(1.5 * SR)
    t = np.arange(n) / SR
    hiss = bandpass(fnoise(n, 1500, 11000, 0.2), 1800, 10000) * (np.exp(-t * 3.2) * (1 - np.exp(-t * 90)))
    body = lowpass(fnoise(n, 100, 1200, 0.5), 700) * np.exp(-t * 6) * 0.5
    y = hiss + body
    y[:int(0.03 * SR)] += 0.8 * np.sin(TAU * 85 * t[:int(0.03 * SR)]) * np.exp(-t[:int(0.03 * SR)] * 90)
    cough = bandpass(fnoise(int(0.25 * SR), 500, 5000), 600, 4500) * np.exp(-tt(0.25) * 14)
    place(y, 0.7 * cough, 0.55)
    return env_fade(y, 0.001, 0.05)


def crash():
    t = tt(0.9)
    n = len(t)
    crunch = bandpass(fnoise(n, 100, 9000, 0.3), 150, 8000)
    crunch *= np.exp(-t * 7) * (1 + 0.8 * lowpass(fnoise(n, 20, 300), 200))
    crunch *= np.clip(t / 0.002, 0, 1)
    thud = np.sin(TAU * 55 * t) * np.exp(-t * 14) * 1.3
    metal = ring(t, [410, 690, 1130, 1790, 2610, 3470], [9, 11, 14, 18, 22, 26], [.5, .4, .35, .3, .2, .15])
    y = 1.4 * crunch + thud + 0.5 * metal
    for _ in range(40):                                    # glass tinkle
        at = 0.04 + rng.exponential(0.2)
        if at < 0.8:
            tg = tt(0.12)
            place(y, ring(tg, [rng.uniform(3500, 9000)], [rng.uniform(40, 90)], [rng.uniform(.04, .12)]), at)
    y = np.tanh(2.6 * y / np.abs(y).max())
    return env_fade(y, 0.0005, 0.12)


def skid():
    n = SR
    t = np.arange(n) / SR
    bed = bandpass(fnoise(n, 700, 3500, 0.2), 900, 3200)
    sq = np.zeros(n)
    for f0, a in ((1250, 1.0), (1870, .6), (2490, .3)):    # whole cycles in 1 s
        sq += a * np.sin(TAU * f0 * t + TAU * 3 * np.sin(TAU * 3 * t + f0) / f0 * 20)
    wob = 1 + 0.25 * np.sin(TAU * 7 * t) + 0.15 * np.sin(TAU * 13 * t + 1)
    return (0.6 * bed + 0.55 * sq) * wob


def stall():
    t = tt(0.8)
    n = len(t)
    y = np.zeros(n)
    at, gap, amp = 0.0, 0.034, 1.0
    while at < 0.72:
        tp = tt(0.12)
        f = 60 + 60 * amp
        p = sum(a * np.sin(TAU * f * h * tp + h) for h, a in ((1, 1), (2, .6), (3, .35), (4, .2)))
        p *= np.exp(-tp * (40 - 10 * amp)) * amp * (0.8 + 0.4 * rng.random())
        place(y, p, at)
        at += gap * (0.9 + 0.2 * rng.random())
        gap *= 1.28
        amp *= 0.93
    y += 0.1 * lowpass(fnoise(n, 20, 300), 200) * np.exp(-t * 3)
    place(y, 0.6 * click(0.1, [220, 540, 1400], [60, 90, 150], 1.2, 90, 0.3, (300, 2500), 150), 0.7 - 0.0)
    return env_fade(y, 0.01, 0.05)


def grind():
    t = tt(0.5)
    n = len(t)
    nz = bandpass(fnoise(n, 600, 5000, 0.2), 800, 4500)
    rat = np.clip(np.sin(TAU * 62 * t + 0.8 * np.sin(TAU * 5 * t)), 0, 1) ** 1.5   # teeth ratcheting
    env = np.clip(t / 0.01, 0, 1) * (1 - 0.3 * (t > 0.3)) * np.exp(-np.maximum(t - 0.2, 0) * 4)
    y = nz * (0.3 + rat) * env
    y += 0.35 * ring(t, [830, 1480, 2210, 3050], [6, 8, 10, 12], [1, .8, .6, .4]) * rat * env
    y += 0.5 * np.sin(TAU * 95 * t) * env * (0.5 + rat)
    place(y, 0.7 * click(0.1, [900, 1700], [60, 90], 1.0, 140, 0.5, (500, 3500), 150), 0.38)
    return env_fade(y, 0.005, 0.06)


def belt():
    t = tt(0.2)
    y = np.zeros_like(t)
    place(y, click(0.1, [2800, 4300, 5600], [110, 160, 220], 0.0, 0, 0.9, (1500, 7000), 350), 0.0)
    place(y, 0.8 * click(0.1, [1300, 2100], [70, 100], 0.9, 300, 0.4, (600, 3500), 250), 0.055)
    return env_fade(y, 0.0004, 0.03)


def scrape():
    t = tt(1.0)
    n = len(t)
    bed = bandpass(fnoise(n, 800, 7000, 0.5), 1000, 6500)
    grain = bandpass(fnoise(n, 20, 400), 20, 300)
    am = np.clip(0.55 + 0.55 * grain / grain.std() * 0.8, 0.05, 1.6)   # stick-slip
    tone = ring(t * 0 + t, [], [], []) if False else 0
    tone = (np.sin(TAU * 930 * t + 4 * np.sin(TAU * 4 * t)) + 0.6 * np.sin(TAU * 2140 * t + 3 * np.sin(TAU * 6 * t))) * 0.25
    y = (bed * am + tone * am + 0.3 * lowpass(fnoise(n, 60, 500), 400))
    return y * np.sin(np.pi * np.clip(t / 1.0, 0, 1)) ** 2


def burst():
    t = tt(0.7)
    n = len(t)
    bang = bandpass(fnoise(n, 100, 9000, 0.2), 120, 8000) * np.exp(-t * 55)
    boom = np.sin(TAU * 70 * t * (1 - 0.3 * t)) * np.exp(-t * 18) * 1.3
    hiss = highpass(fnoise(n, 2500, 14000, -0.3), 3000) * np.exp(-t * 5.5) * (0.35 + 0.15 * np.sin(TAU * 31 * t))
    flap = lowpass(fnoise(n, 20, 600), 400) * np.exp(-t * 9) * 0.3
    y = 1.5 * bang * np.clip(t / 0.0008, 0, 1) + boom + hiss + flap
    y = np.tanh(2.0 * y / np.abs(y).max())
    return env_fade(y, 0.0004, 0.08)


def wind():
    n = 2 * SR
    t = np.arange(n) / n
    air = bandpass(fnoise(n, 150, 9000, 0.9), 200, 8000)
    gust = 1 + 0.25 * np.sin(TAU * 2 * t) + 0.12 * np.sin(TAU * 5 * t + 1)
    road = lowpass(fnoise(n, 30, 500, 0.4), 350)
    return (air * gust + 0.55 * road)


def cabin():
    """Inside the car at speed: tyre roar through the floor and the boom of the body shell, nothing above 400 Hz."""
    n = 3 * SR
    own = np.random.default_rng(1987_2)                 # its own generator, so that it can be rendered alone
    t = np.arange(n) / n
    roar = lowpass(fnoise(n, 25, 420, 1.1, own), 240, order=3)
    boom = 0.9 * bandpass(fnoise(n, 30, 70, 0.0, own), 38, 55) + 0.6 * bandpass(fnoise(n, 70, 130, 0.0, own), 82, 104)
    swell = 1 + 0.15 * np.sin(TAU * 2 * t) + 0.1 * np.sin(TAU * 3 * t + 2)
    return roar * swell + boom


def gravel():
    n = 2 * SR
    bed = bandpass(fnoise(n, 400, 8000, 0.3), 500, 7000)
    grains = np.zeros(n)
    k = 900
    pos = rng.integers(0, n, k)
    amp = rng.exponential(1.0, k) ** 1.2
    grains[pos] = amp * rng.choice([-1, 1], k)
    grains = bandpass(grains, 1500, 9000)
    mod = 1 + 0.5 * lowpass(fnoise(n, 1, 60), 40)
    rumble = lowpass(fnoise(n, 40, 300), 250)
    y = 0.5 * bed * np.abs(mod) + grains / grains.std() * np.abs(mod) + 0.4 * rumble
    return np.tanh(0.7 * y / y.std())


def body_hit():
    """A bumper meets a body: a dull thump with flesh in it, and nothing that rings."""
    own = np.random.default_rng(1987_3)
    t = tt(0.45)
    n = len(t)
    thump = np.sin(TAU * 62 * t * (1 - 0.5 * t)) * np.exp(-t * 16) * 1.4
    slap = bandpass(fnoise(n, 120, 2600, 0.8, own), 150, 2200) * np.exp(-t * 34) * np.clip(t / 0.001, 0, 1)
    wet = bandpass(fnoise(n, 600, 5000, 0.4, own), 700, 4500) * np.exp(-t * 22) * 0.35 * (0.6 + 0.4 * np.sin(TAU * 23 * t))
    y = thump + 1.1 * slap + wet
    return env_fade(np.tanh(1.8 * y / np.abs(y).max()), 0.0005, 0.08)


def body_crush():
    """A wheel goes over a body: something gives with a crack or two, and what is squeezed out is wet."""
    own = np.random.default_rng(1987_4)
    t = tt(0.75)
    n = len(t)
    squelch = bandpass(fnoise(n, 250, 6000, 0.5, own), 300, 5200)
    squelch *= (np.exp(-((t - 0.16) / 0.11) ** 2) + 0.5 * np.exp(-((t - 0.4) / 0.14) ** 2)) * (0.55 + 0.45 * np.sin(TAU * 17 * t + 1))
    weight = np.sin(TAU * 48 * t) * np.exp(-t * 9) * 0.9 + lowpass(fnoise(n, 20, 220, 0.0, own), 160) * np.exp(-t * 6) * 0.5
    y = squelch + weight
    for at in (0.05, 0.11, 0.19, 0.3):                      # what breaks
        tc = tt(0.05)
        crack = bandpass(fnoise(len(tc), 900, 7000, 0.0, own), 1000, 6000) * np.exp(-tc * 150)
        place(y, crack * own.uniform(0.7, 1.3), at + own.uniform(-0.01, 0.01))
    return env_fade(np.tanh(2.0 * y / np.abs(y).max()), 0.002, 0.12)


def gore_splat():
    """What was thrown comes down: a short wet slap."""
    own = np.random.default_rng(1987_5)
    t = tt(0.32)
    n = len(t)
    slap = bandpass(fnoise(n, 300, 7000, 0.3, own), 400, 6000) * np.exp(-t * 30) * np.clip(t / 0.0015, 0, 1)
    drip = bandpass(fnoise(n, 900, 5000, 0.0, own), 1200, 4200) * np.exp(-((t - 0.09) / 0.05) ** 2) * 0.4
    body = np.sin(TAU * 95 * t) * np.exp(-t * 28) * 0.7
    y = slap + drip + body
    return env_fade(np.tanh(1.6 * y / np.abs(y).max()), 0.0005, 0.06)


def shotgun_fire():
    """A 12-bore going off in the open: the crack of the muzzle, the boom under it, and the report rolling away."""
    own = np.random.default_rng(1987_12)
    t = tt(1.9)
    n = len(t)
    crack = fnoise(n, 300, 14000, 0.15, own) * np.exp(-t * 55) * np.clip(t / 0.0004, 0, 1)
    blast = bandpass(fnoise(n, 80, 3000, 0.9, own), 90, 2400) * np.exp(-t * 17) * 1.3
    boom = np.sin(TAU * (150 * np.exp(-t * 30) + 46) * t) * np.exp(-t * 11) * 1.6
    # What comes back off the ground and whatever stands around, later and duller each time
    tail = lowpass(fnoise(n, 60, 2600, 1.1, own), 1500) * np.exp(-t * 3.4) * np.clip(t / 0.03, 0, 1) * 0.5
    y = crack * 1.5 + blast + boom + tail
    for delay, gain, dull in ((0.11, 0.30, 1800), (0.19, 0.22, 1300), (0.33, 0.15, 900), (0.52, 0.09, 700)):
        echo = np.zeros(n)
        place(echo, lowpass(blast + 0.6 * crack, dull)[:n - int(delay * SR)], delay)
        y += gain * echo
    # Driven hard into the limiter, as a shot overloads whatever hears it
    return env_fade(np.tanh(3.2 * y / np.abs(y).max()), 0.0002, 0.35)


def revolver_fire():
    """A magnum revolver: more crack than boom, shorter than the 12-bore, with the same country to roll away over."""
    own = np.random.default_rng(1955_357)
    t = tt(1.5)
    n = len(t)
    crack = fnoise(n, 500, 15000, 0.1, own) * np.exp(-t * 80) * np.clip(t / 0.0003, 0, 1)
    blast = bandpass(fnoise(n, 150, 5000, 0.7, own), 200, 4200) * np.exp(-t * 26) * 1.1
    boom = np.sin(TAU * (240 * np.exp(-t * 40) + 70) * t) * np.exp(-t * 19) * 0.9
    tail = lowpass(fnoise(n, 80, 3200, 1.0, own), 2000) * np.exp(-t * 4.4) * np.clip(t / 0.03, 0, 1) * 0.4
    y = crack * 1.9 + blast + boom + tail
    for delay, gain, dull in ((0.10, 0.28, 2400), (0.18, 0.19, 1700), (0.31, 0.12, 1100)):
        echo = np.zeros(n)
        place(echo, lowpass(blast + 0.7 * crack, dull)[:n - int(delay * SR)], delay)
        y += gain * echo
    return env_fade(np.tanh(3.0 * y / np.abs(y).max()), 0.0002, 0.3)


def gun_report(seed, dur, crack, blast, boom, tail, hard=3.0):
    """A gun other than the two above, by what there is of each part of it: the crack of the bullet, the blast at the muzzle
    (its gain and how fast it dies), the boom under it (where it starts, in Hz, and its gain) and the country it rolls away over."""
    own = np.random.default_rng(seed)
    t = tt(dur)
    n = len(t)
    crk = fnoise(n, 600, 16000, 0.1, own) * np.exp(-t * 95) * np.clip(t / 0.0003, 0, 1)
    bl = bandpass(fnoise(n, 150, 6000, 0.7, own), 220, 5200) * np.exp(-t * blast[1]) * blast[0]
    bm = np.sin(TAU * (boom[0] * np.exp(-t * 40) + 60) * t) * np.exp(-t * 22) * boom[1]
    tl = lowpass(fnoise(n, 80, 3200, 1.0, own), 2200) * np.exp(-t * 5.0) * np.clip(t / 0.03, 0, 1) * tail
    y = crk * crack + bl + bm + tl
    for delay, gain, dull in ((0.09, 0.26, 2600), (0.17, 0.17, 1800), (0.29, 0.1, 1200)):
        if delay < dur - 0.05:
            echo = np.zeros(n)
            place(echo, lowpass(bl + 0.7 * crk * crack / 1.9, dull)[:n - int(delay * SR)], delay)
            y += gain * echo * min(1.0, tail / 0.4)
    return env_fade(np.tanh(hard * y / np.abs(y).max()), 0.0002, min(0.3, dur / 4))


def pistol_fire():
    """A 9 mm pistol: a flat, dry pop."""
    return gun_report(1902_09, 0.9, 1.5, (0.9, 38), (300, 0.5), 0.25)


def smg_fire():
    """The same cartridge from a longer barrel, one of many: shorter still, so that a burst does not run together."""
    return gun_report(1966_09, 0.55, 1.4, (0.85, 46), (280, 0.45), 0.16)


def rifle_fire():
    """A 5.56: a hard high crack and little under it."""
    return gun_report(1964_556, 0.9, 2.4, (0.9, 34), (360, 0.4), 0.32, 3.4)


def rifle_heavy_fire():
    """A 7.62 short: lower and fuller than the 5.56, a thump in it."""
    return gun_report(1947_762, 1.0, 2.0, (1.1, 28), (230, 0.9), 0.36, 3.2)


def sniper_fire():
    """A .308 from a long barrel: the crack, a deep boom, and a long roll after it."""
    return gun_report(1952_308, 2.0, 2.3, (1.2, 22), (200, 1.2), 0.6, 3.4)


def gun_mag():
    """A magazine changed: the catch, the empty one drawn out, the full one driven home, the bolt let go."""
    own = np.random.default_rng(1911_45)
    t = tt(1.25)
    n = len(t)
    y = np.zeros(n)

    def click(at, f, gain, ring_for=60):
        m = int(0.09 * SR)
        tm = np.arange(m) / SR
        place(y, (bandpass(own.standard_normal(m), f * 0.5, f * 2.2) * np.exp(-tm * ring_for) + 0.5 * np.sin(TAU * f * tm) * np.exp(-tm * ring_for * 1.4)) * gain, at)
    click(0.04, 2600, 0.5)
    m = int(0.22 * SR)
    place(y, bandpass(own.standard_normal(m), 900, 4200) * np.hanning(m) * 0.22, 0.12)
    click(0.62, 1500, 0.9, 42)
    click(0.66, 3400, 0.5)
    click(1.02, 2100, 1.0, 50)
    click(1.06, 4200, 0.6)
    return env_fade(y / np.abs(y).max(), 0.002, 0.08)


def rifle_bolt():
    """A bolt lifted, drawn, driven forward and turned down: four knocks of steel, the case ringing as it goes."""
    own = np.random.default_rng(1898_08)
    t = tt(0.75)
    n = len(t)
    y = np.zeros(n)
    for at, f, gain in ((0.02, 2400, 0.7), (0.18, 1500, 1.0), (0.42, 1700, 0.9), (0.56, 2800, 0.8)):
        m = int(0.08 * SR)
        tm = np.arange(m) / SR
        place(y, (bandpass(own.standard_normal(m), f * 0.5, f * 2.4) * np.exp(-tm * 55) + 0.4 * np.sin(TAU * f * tm) * np.exp(-tm * 70)) * gain, at)
    m = int(0.14 * SR)
    place(y, bandpass(own.standard_normal(m), 1200, 5000) * np.hanning(m) * 0.2, 0.05)
    place(y, bandpass(own.standard_normal(m), 1200, 5000) * np.hanning(m) * 0.2, 0.3)
    tm = np.arange(int(0.2 * SR)) / SR
    place(y, np.sin(TAU * 5200 * tm) * np.exp(-tm * 30) * 0.12, 0.22)
    return env_fade(y / np.abs(y).max(), 0.002, 0.06)


def dynamite_fuse():
    """A safety fuse burning: a steady spitting hiss, with the grains of powder going off in it."""
    own = np.random.default_rng(1867_05)
    t = tt(0.5)
    n = len(t)
    hiss = bandpass(fnoise(n, 2500, 14000, 0.2, own), 3000, 12000)
    flutter = 0.7 + 0.3 * np.abs(lowpass(own.standard_normal(n), 40))
    flutter = flutter / flutter.max()
    spit = np.zeros(n)
    for _ in range(14):
        at = own.uniform(0.02, 0.46)
        k = int(at * SR)
        m = min(n - k, int(0.012 * SR))
        spit[k:k + m] += own.standard_normal(m) * np.exp(-np.arange(m) / (0.0025 * SR)) * own.uniform(0.5, 1.4)
    y = hiss / np.abs(hiss).max() * flutter + 0.6 * bandpass(spit, 1500, 9000)
    return env_fade(y / np.abs(y).max(), 0.03, 0.06)


def _clack(own, dur, freqs, thud, bright):
    """Steel parts of the action stopping against each other."""
    t = tt(dur)
    n = len(t)
    y = sum(a * np.sin(TAU * f * t + own.uniform(0, TAU)) * np.exp(-t * d) for f, d, a in freqs)
    y = y + bandpass(fnoise(n, 900, 9000, 0.3, own), 1200, 8000) * np.exp(-t * 90) * bright
    y = y + np.sin(TAU * thud * t) * np.exp(-t * 60) * 0.8
    return y * np.clip(t / 0.0004, 0, 1)


def shotgun_rack():
    """The slide hauled back and run forward again: two clacks, with the bars sliding between them."""
    own = np.random.default_rng(1987_13)
    buf = np.zeros(int(0.62 * SR))
    slide = bandpass(fnoise(int(0.13 * SR), 1500, 7000, 0.2, own), 1800, 6500)
    place(buf, env_fade(slide, 0.01, 0.03) * 0.22, 0.0)
    place(buf, _clack(own, 0.16, ((1450, 45, 0.7), (2380, 60, 0.5), (3900, 80, 0.35), (610, 38, 0.5)), 190, 1.0), 0.12)
    place(buf, env_fade(slide[::-1].copy(), 0.01, 0.02) * 0.2, 0.25)
    place(buf, _clack(own, 0.2, ((1180, 40, 0.8), (2050, 55, 0.55), (3300, 75, 0.4), (520, 30, 0.6)), 150, 1.2) * 1.15, 0.36)
    return env_fade(np.tanh(1.6 * buf / np.abs(buf).max()), 0.0005, 0.05)


def shotgun_load():
    """A shell thumbed past the stop into the tube: the push against the spring, then the click behind the rim."""
    own = np.random.default_rng(1987_14)
    buf = np.zeros(int(0.3 * SR))
    push = bandpass(fnoise(int(0.11 * SR), 500, 4000, 0.6, own), 600, 3500)
    place(buf, env_fade(push, 0.02, 0.03) * 0.3, 0.0)
    place(buf, _clack(own, 0.12, ((2100, 70, 0.6), (3400, 95, 0.4), (880, 55, 0.5)), 240, 0.7), 0.12)
    return env_fade(buf, 0.0005, 0.04)


def shotgun_dry():
    """The hammer falling on an empty chamber."""
    own = np.random.default_rng(1987_15)
    return env_fade(_clack(own, 0.14, ((2600, 85, 0.6), (4100, 110, 0.4), (1300, 70, 0.45)), 320, 0.6), 0.0003, 0.04)


def shell_drop():
    """An empty hull on the ground: plastic and a brass head, bouncing twice."""
    own = np.random.default_rng(1987_16)
    buf = np.zeros(int(0.55 * SR))
    for at, gain, pitch in ((0.0, 1.0, 1.0), (0.17, 0.55, 1.12), (0.27, 0.3, 0.94)):
        t = tt(0.12)
        hull = np.sin(TAU * 1700 * pitch * t) * np.exp(-t * 60) * 0.5 + np.sin(TAU * 620 * pitch * t) * np.exp(-t * 45) * 0.7
        brass = np.sin(TAU * 5200 * pitch * t + 1.0) * np.exp(-t * 38) * 0.35
        tick = bandpass(fnoise(len(t), 1500, 9000, 0.2, own), 1800, 8000) * np.exp(-t * 140) * 0.5
        place(buf, (hull + brass + tick) * gain * np.clip(t / 0.0003, 0, 1), at)
    return env_fade(buf, 0.0003, 0.05)


def shot_impact():
    """Shot going into something hard: a slap and grit coming off it."""
    own = np.random.default_rng(1987_17)
    t = tt(0.3)
    n = len(t)
    slap = bandpass(fnoise(n, 300, 7000, 0.4, own), 400, 6000) * np.exp(-t * 48) * np.clip(t / 0.0005, 0, 1)
    thud = np.sin(TAU * 110 * t * (1 - 0.6 * t)) * np.exp(-t * 30) * 0.9
    grit = bandpass(fnoise(n, 2500, 11000, 0.0, own), 3000, 10000) * np.exp(-t * 16) * 0.18 * (own.random(n) > 0.6)
    return env_fade(slap + thud + grit, 0.0003, 0.06)


# ---------------------------------------------------------------- hand weapons, dressings, the club's switches

def _whoosh(seed, dur, centre, width, peak_at, pitch_drop):
    """Air torn by a moving weapon: band noise whose centre falls as the blade passes and the Doppler drops away."""
    own = np.random.default_rng(seed)
    n = int(dur * SR)
    t = np.arange(n) / SR
    raw = own.standard_normal(n)
    lo, hi = centre * (1 - width), centre * (1 + width)
    near = bandpass(raw, lo, hi)
    far = bandpass(raw, lo * pitch_drop, hi * pitch_drop)
    k = np.clip((t - peak_at) / (dur - peak_at), 0, 1)
    sig = near * (1 - k) + far * k
    env = np.sin(np.pi * np.clip(t / (peak_at * 2), 0, 1)) ** 2
    env = np.where(t < peak_at, env, np.exp(-(t - peak_at) * (6.0 / dur)))
    return sig / (np.abs(sig).max() + 1e-12) * env


def _swing_light(i):
    centre, drop = ((3600, 0.55), (3000, 0.5), (4200, 0.6))[i]
    y = _whoosh(1987_30 + i, 0.3, centre, 0.6, 0.09 + 0.01 * i, drop)
    return env_fade(y, 0.01, 0.06)


def _swing_heavy(i):
    centre, drop = ((900, 0.5), (1150, 0.45))[i]
    y = _whoosh(1987_40 + i, 0.46, centre, 0.8, 0.17, drop)
    t = tt(0.46)
    y = y + 0.35 * np.sin(TAU * (70 - 25 * t) * t) * np.sin(np.pi * np.clip(t / 0.34, 0, 1)) ** 2
    return env_fade(y / np.abs(y).max(), 0.02, 0.1)


def _flesh_layer(own, t, n, wet_gain):
    """The slap and wet give of a body, shared by cuts and stabs."""
    slap = bandpass(fnoise(n, 200, 3000, 0.7, own), 250, 2600) * np.exp(-t * 55) * np.clip(t / 0.0006, 0, 1)
    wet = bandpass(fnoise(n, 700, 5500, 0.3, own), 800, 5000) * np.exp(-t * 20) * wet_gain
    wet *= 0.6 + 0.4 * np.sin(TAU * 31 * t + own.uniform(0, TAU))
    return slap, wet


def _melee_cut(i):
    """A blade through meat: the edge's hiss ahead of a wet slap, a little tick as it clears the bone."""
    own = np.random.default_rng(1987_50 + i)
    t = tt(0.32)
    n = len(t)
    slap, wet = _flesh_layer(own, t, n, 0.5)
    edge = bandpass(fnoise(n, 2500, 9000, 0.0, own), 3000, 8500) * np.exp(-t * 28) * 0.55 * np.clip(t / 0.003, 0, 1)
    thump = np.sin(TAU * (90 + 15 * i) * t) * np.exp(-t * 28) * 0.7
    tick = ring(t, [1900 + 250 * i, 3100], [150, 190], [0.2, 0.12]) * np.exp(-t * 20)
    y = 1.0 * slap + wet + edge + thump + tick
    return env_fade(np.tanh(1.5 * y / np.abs(y).max()), 0.0004, 0.08)


def _melee_stab(i):
    """A point driven in: a short squelching push and a dull body thump with no edge in it."""
    own = np.random.default_rng(1987_55 + i)
    t = tt(0.3)
    n = len(t)
    slap, wet = _flesh_layer(own, t, n, 0.8)
    push = bandpass(fnoise(n, 150, 900, 0.8, own), 160, 800) * np.exp(-t * 14) * (1 - np.exp(-t * 90)) * 0.9
    thump = np.sin(TAU * (70 - 10 * i) * t * (1 - 0.4 * t)) * np.exp(-t * 20) * 1.1
    y = 0.8 * slap + wet + push + thump
    return env_fade(np.tanh(1.5 * y / np.abs(y).max()), 0.0006, 0.08)


def _melee_blunt(i):
    """Iron against a body: a heavy thud, the crack of something giving, and the weight settling."""
    own = np.random.default_rng(1987_60 + i)
    t = tt(0.5)
    n = len(t)
    thud = np.sin(TAU * (52 + 6 * i) * t * (1 - 0.45 * t)) * np.exp(-t * 11) * 1.5
    slap = bandpass(fnoise(n, 120, 2400, 0.8, own), 140, 2000) * np.exp(-t * 38) * np.clip(t / 0.0007, 0, 1) * 1.2
    crack = bandpass(fnoise(n, 1500, 6500, 0.2, own), 1700, 6000) * np.exp(-t * 120) * 0.9
    crack += ring(t, [2300 + 300 * i, 3700], [90, 140], [0.3, 0.2])
    rattle = bandpass(fnoise(n, 400, 1800, 0.4, own), 450, 1600) * np.exp(-t * 20) * 0.25
    y = thud + slap + crack * np.clip(t / 0.0004, 0, 1) + rattle
    return env_fade(np.tanh(1.7 * y / np.abs(y).max()), 0.0004, 0.1)


def melee_clang():
    """A blade ringing off steel or armour: a bright strike, inharmonic partials that sing on."""
    own = np.random.default_rng(1987_65)
    t = tt(0.7)
    n = len(t)
    tone = ring(t, [1210, 2290, 3480, 5130, 7300], [7, 10, 15, 24, 40], [1.0, 0.8, 0.55, 0.35, 0.2])
    hit = bandpass(fnoise(n, 1500, 10000, 0.2, own), 2000, 9500) * np.exp(-t * 110) * 0.9
    body = np.sin(TAU * 240 * t) * np.exp(-t * 40) * 0.5
    return env_fade((tone + hit + body) * np.clip(t / 0.0003, 0, 1), 0.0003, 0.2)


def melee_armor_thud():
    """A hammer on a plate or helmet: a dull gong rather than a ring, with the thud of the blow under it."""
    own = np.random.default_rng(1987_66)
    t = tt(0.6)
    n = len(t)
    gong = ring(t, [310, 560, 870, 1420], [12, 16, 22, 35], [1.0, 0.7, 0.45, 0.25])
    hit = bandpass(fnoise(n, 400, 5000, 0.4, own), 500, 4500) * np.exp(-t * 70) * 0.9
    thud = np.sin(TAU * 70 * t) * np.exp(-t * 25) * 0.9
    return env_fade((gong + hit + thud) * np.clip(t / 0.0004, 0, 1), 0.0003, 0.15)


def melee_parry():
    """A weapon held up against a blow: a sharp clang, a scrape along the edge, and the hands taking the shock."""
    own = np.random.default_rng(1987_67)
    t = tt(0.55)
    n = len(t)
    tone = ring(t, [880, 1650, 2540, 3900, 5900], [14, 20, 28, 45, 70], [1.0, 0.75, 0.5, 0.3, 0.2])
    hit = bandpass(fnoise(n, 1200, 9000, 0.1, own), 1500, 8500) * np.exp(-t * 95) * 0.9
    thump = np.sin(TAU * 130 * t) * np.exp(-t * 45) * 0.8
    scr = bandpass(fnoise(n, 2500, 7500, 0.0, own), 2800, 7000)
    scr = scr * np.clip((t - 0.02) / 0.01, 0, 1) * np.exp(-(t - 0.02).clip(0) * 18) * 0.28
    return env_fade((tone + hit + thump) * np.clip(t / 0.0003, 0, 1) + scr, 0.0003, 0.15)


def bone_snap():
    """A bone going: a dry sharp crack, a second smaller one as the splinters shift, and the soft thump of the limb."""
    own = np.random.default_rng(1987_68)
    buf = np.zeros(int(0.5 * SR))
    for at, g, f in ((0.0, 1.0, 1.0), (0.055, 0.5, 1.25), (0.1, 0.22, 1.5)):
        t = tt(0.18)
        n = len(t)
        crack = bandpass(fnoise(n, 1200, 9000, 0.0, own), 1400, 8500) * np.exp(-t * 110 * f) * 1.0
        wood = ring(t, [780 * f, 1340 * f, 2100 * f], [90, 120, 160], [0.5, 0.4, 0.3])
        place(buf, (crack + wood) * g * np.clip(t / 0.0002, 0, 1), at)
    t = tt(0.5)
    place(buf, np.sin(TAU * 75 * t * (1 - 0.4 * t)) * np.exp(-t * 18) * 0.6 * np.clip(t / 0.001, 0, 1), 0.0)
    place(buf, bandpass(fnoise(len(t), 150, 1500, 0.7, own), 160, 1400) * np.exp(-t * 14) * 0.18, 0.03)
    return env_fade(np.tanh(1.4 * buf / np.abs(buf).max()), 0.0002, 0.1)


def bandage_wrap():
    """Gauze unrolled and wound round a limb: papery rustle in three passes and the pat of the end tucked in."""
    own = np.random.default_rng(1987_70)
    buf = np.zeros(int(0.95 * SR))
    for at, dur, g in ((0.0, 0.26, 0.8), (0.3, 0.22, 1.0), (0.55, 0.18, 0.7)):
        n = int(dur * SR)
        t = np.arange(n) / SR
        r = bandpass(fnoise(n, 1500, 9000, 0.1, own), 1800, 8500)
        grain = np.abs(lowpass(own.standard_normal(n), 60))
        grain = grain / grain.max()
        sweep = np.sin(np.pi * t / dur) ** 1.5
        place(buf, r * (0.35 + 0.65 * grain) * sweep * g, at)
    n = int(0.12 * SR)
    t = np.arange(n) / SR
    pat = bandpass(fnoise(n, 200, 2000, 0.5, own), 250, 1800) * np.exp(-t * 45) * np.clip(t / 0.001, 0, 1) * 1.1
    place(buf, pat + np.sin(TAU * 95 * t) * np.exp(-t * 40) * 0.5, 0.78)
    return env_fade(buf / np.abs(buf).max(), 0.01, 0.1)


def tourniquet_tighten():
    """A strap hauled tight: the pull across a buckle, three ratchet clicks climbing, and a slap of the strap on the arm."""
    own = np.random.default_rng(1987_71)
    buf = np.zeros(int(0.8 * SR))
    n = int(0.28 * SR)
    t = np.arange(n) / SR
    grain = np.clip(np.abs(lowpass(own.standard_normal(n), 120)) / 0.3, 0.3, 1.2)
    pull = bandpass(fnoise(n, 600, 5000, 0.4, own), 700, 4500) * grain
    place(buf, pull * np.sin(np.pi * t / 0.28) * 0.35, 0.0)
    for i, at in enumerate((0.16, 0.29, 0.4)):
        place(buf, _clack(own, 0.08, ((2400 + 380 * i, 120, 0.6), (4100 + 500 * i, 160, 0.4), (900, 90, 0.5)), 260, 0.8), at)
    ts = tt(0.18)
    slap = bandpass(fnoise(len(ts), 300, 3500, 0.5, own), 350, 3000) * np.exp(-ts * 40)
    place(buf, (slap + np.sin(TAU * 110 * ts) * np.exp(-ts * 30) * 0.6) * np.clip(ts / 0.0008, 0, 1), 0.52)
    return env_fade(buf / np.abs(buf).max(), 0.005, 0.08)


def match_strike():
    """A match struck: the rasp across the box, the head catching with a pop, and the flare of the flame."""
    own = np.random.default_rng(1987_72)
    buf = np.zeros(int(0.7 * SR))
    n = int(0.16 * SR)
    t = np.arange(n) / SR
    rasp = bandpass(fnoise(n, 1800, 10000, 0.0, own), 2000, 9500) * (0.5 + 0.5 * (own.random(n) > 0.45)) \
        * np.clip(t / 0.01, 0, 1) * (0.6 + 0.8 * t / 0.16)
    place(buf, rasp * 0.55, 0.0)
    n = int(0.5 * SR)
    t = np.arange(n) / SR
    pop = bandpass(fnoise(n, 800, 7000, 0.2, own), 900, 6500) * np.exp(-t * 90) * 0.9
    flare = bandpass(fnoise(n, 300, 5000, 0.5, own), 350, 4500) * (1 - np.exp(-t * 40)) * np.exp(-t * 6) * 0.45
    crackle = bandpass(fnoise(n, 3000, 12000, 0.0, own), 3500, 11000) * np.exp(-t * 12) * 0.2 * (own.random(n) > 0.7)
    place(buf, pop + flare + crackle, 0.16)
    return env_fade(buf / np.abs(buf).max(), 0.005, 0.12)


def dynamite_throw():
    """A stick of dynamite lobbed: a soft low whoosh, the sleeve of the arm and the fuse sputtering as it flies."""
    own = np.random.default_rng(1987_73)
    y = _whoosh(1987_74, 0.42, 700, 0.9, 0.12, 0.55)
    t = tt(0.42)
    n = len(t)
    spit = bandpass(fnoise(n, 3000, 11000, 0.0, own), 3500, 10000) * (own.random(n) > 0.82) * np.exp(-t * 7) * 0.35
    cloth = bandpass(fnoise(n, 300, 1800, 0.5, own), 350, 1600) * np.exp(-((t - 0.03) / 0.03) ** 2) * 0.6
    return env_fade(y + spit + cloth, 0.01, 0.12)


def champagne_pop():
    """A cork leaving a bottle: the sharp pop of released pressure, the airy ring of the neck, then a fizz that fades."""
    own = np.random.default_rng(1987_75)
    t = tt(1.1)
    n = len(t)
    pop = bandpass(fnoise(n, 150, 5000, 0.2, own), 180, 4500) * np.exp(-t * 55) * np.clip(t / 0.0004, 0, 1) * 1.1
    bottle = ring(t, [620, 1240, 1860], [28, 40, 60], [1.0, 0.35, 0.15]) * np.clip(t / 0.0006, 0, 1)
    thump = np.sin(TAU * 120 * t * (1 - 0.5 * t)) * np.exp(-t * 35) * 0.6
    fizz = bandpass(fnoise(n, 3500, 14000, 0.0, own), 4000, 13000)
    fizz *= (0.4 + 0.6 * (own.random(n) > 0.5)) * np.exp(-np.maximum(t - 0.02, 0) * 3.2) * (1 - np.exp(-t * 60)) * 0.28
    return env_fade(np.tanh(1.3 * (pop + bottle + thump)) + fizz, 0.0003, 0.2)


def stage_switch():
    """A heavy stage-rated breaker thrown: the lever's clunk, the contacts closing and a short mains buzz."""
    own = np.random.default_rng(1987_76)
    buf = np.zeros(int(0.4 * SR))
    place(buf, _clack(own, 0.14, ((520, 55, 0.9), (1180, 70, 0.6), (2300, 100, 0.35), (170, 40, 0.7)), 90, 0.5) * 1.1, 0.0)
    place(buf, _clack(own, 0.1, ((3100, 130, 0.5), (5200, 170, 0.3), (1400, 90, 0.4)), 400, 0.9) * 0.6, 0.045)
    t = tt(0.2)
    place(buf, np.sin(TAU * 100 * t) * np.exp(-t * 22) * np.sin(np.pi * np.clip(t / 0.2, 0, 1)) * 0.2, 0.05)
    return env_fade(np.tanh(1.5 * buf / np.abs(buf).max()), 0.0003, 0.06)


def _speaker(on):
    """A cabinet switched: a relay click, then a woofer thump and mains hum that settle (powering down is the reverse)."""
    own = np.random.default_rng(1987_77 + on)
    t = tt(0.7 if on else 0.55)
    n = len(t)
    click = _clack(own, 0.06, ((1900, 140, 0.6), (3400, 180, 0.4), (700, 100, 0.5)), 300, 0.6)
    hum = np.sin(TAU * 50 * t) + 0.5 * np.sin(TAU * 100 * t) + 0.2 * np.sin(TAU * 150 * t)
    if on:
        thump = np.sin(TAU * 48 * t * (1 + 0.5 * np.exp(-t * 18))) * np.exp(-t * 11) * 1.2
        hiss = bandpass(fnoise(n, 3000, 12000, 0.0, own), 3500, 11000) * np.exp(-t * 7) * 0.05
        hum = hum * np.exp(-np.maximum(t - 0.05, 0) * 5) * (1 - np.exp(-t * 80)) * 0.3
        y = thump + hum + hiss
        place(y, click * 0.8, 0.0)
        return env_fade(np.tanh(1.3 * y), 0.0003, 0.15)
    thump = np.sin(TAU * 55 * t * (1 - 0.6 * t)) * np.exp(-t * 16) * 0.9
    y = thump + hum * np.exp(-t * 14) * 0.4
    place(y, click * 0.7, 0.0)
    return env_fade(np.tanh(1.2 * y), 0.0003, 0.1)


def speaker_on():
    return _speaker(1)


def speaker_off():
    return _speaker(0)


# ---------------------------------------------------------------- the Vanilla Unicorn

CLUB_BPM = 96          # Club.BEAT: 12.5 ticks to the beat
CLUB_BARS = 16         # to a set
CLUB_SETS = 4          # Club.SETS: the track is this many sets end to end


def _wrap(buf, sig, at):
    """Adds sig into buf at `at` seconds, running round from the end to the start: the track is a loop."""
    i = int(round(at * SR)) % len(buf)
    idx = (i + np.arange(len(sig))) % len(buf)
    np.add.at(buf, idx, sig)


def _hz(semitones_from_a2):
    return 110.0 * 2 ** (semitones_from_a2 / 12.0)


_club = {}


def _club_bar(s, local):
    """The root of bar `local` of set `s` and the chord above it, in semitones from A2."""
    return CLUB_CHORDS[s][local % 4]


# Four bars a set, each played four times over. Am Am F E; Dm Dm Bb C; F G Am Am; Am C G F.
CLUB_CHORDS = (
    ((0, (12, 15, 19, 22, 26)), (0, (12, 15, 19, 22, 26)), (-4, (8, 12, 15, 19, 24)), (-5, (7, 11, 14, 17, 23))),
    ((5, (5, 8, 12, 15, 19)), (5, (5, 8, 12, 15, 19)), (1, (13, 17, 20, 24, 27)), (3, (3, 7, 10, 14, 19))),
    ((-4, (8, 12, 15, 19, 24)), (-2, (10, 14, 17, 20, 24)), (0, (12, 15, 19, 22, 26)), (0, (12, 15, 19, 22, 26))),
    ((0, (12, 15, 19, 22, 26)), (3, (15, 19, 22, 26, 29)), (-2, (10, 14, 17, 20, 24)), (-4, (8, 12, 15, 19, 24))),
)
# The leads, as (beat, note, beats held) over sixteen beats.
CLUB_LEADS = (
    [(0.0, 24, 1.0), (1.5, 27, 0.5), (2.0, 29, 1.5), (4.0, 31, 1.0), (5.5, 29, 0.5), (6.0, 27, 1.0), (7.0, 24, 1.0),
     (8.0, 20, 1.5), (10.0, 24, 1.0), (11.5, 27, 0.5), (12.0, 23, 2.5), (14.5, 19, 0.5), (15.0, 23, 1.0)],
    [(0.0, 29, 0.5), (0.75, 27, 0.5), (1.5, 24, 1.0), (3.0, 22, 0.5), (3.5, 24, 0.5), (4.0, 20, 1.5), (6.0, 22, 0.5), (6.5, 24, 1.0),
     (8.0, 25, 1.0), (9.5, 24, 0.5), (10.0, 20, 1.5), (12.0, 27, 1.0), (13.5, 24, 0.5), (14.0, 22, 1.0), (15.0, 19, 1.0)],
    [(0.0, 24, 3.0), (3.0, 27, 1.0), (4.0, 26, 3.0), (7.0, 29, 1.0), (8.0, 31, 2.0), (10.0, 29, 1.0), (11.0, 27, 1.0), (12.0, 24, 3.5)],
    [(0.0, 31, 0.5), (0.75, 31, 0.5), (1.5, 29, 0.5), (2.5, 27, 1.0), (4.0, 27, 0.5), (4.75, 31, 0.5), (5.5, 34, 1.5),
     (8.0, 29, 0.5), (8.75, 29, 0.5), (9.5, 26, 0.5), (10.5, 22, 1.0), (12.0, 24, 0.5), (12.75, 27, 0.5), (13.5, 24, 0.5), (14.5, 20, 1.0)],
)


def club_music():
    """The night's four sets, sixteen bars each and all at the one tempo, so the dancers never lose the beat:
    a house set (four on the floor, electric piano, a lead in its second half), a broken-beat set in D minor
    (a syncopated kick, an arpeggio, a bell line), a slow burn (no kick, then half time, then a build) and the
    peak (an octave bass off the beat, stabs, a riff throughout). Every tail runs round into the start."""
    if "music" in _club:
        return _club["music"]
    own = np.random.default_rng(1996)
    beat = 60.0 / CLUB_BPM
    bars = CLUB_BARS * CLUB_SETS
    n = int(round(bars * 4 * beat * SR))
    drums, bass, pad, keys, lead = (np.zeros(n) for _ in range(5))

    t = tt(0.32)
    kick = np.sin(TAU * (46 * t + (118 / 26.0) * (1 - np.exp(-t * 26)))) * np.exp(-t * 6.5) + 0.25 * np.exp(-t * 900) * own.normal(size=t.size)
    kick = env_fade(kick, 0.001, 0.03)
    t = tt(0.3)
    burst = sum(np.where(t >= d, np.exp(-(t - d) * 55), 0.0) for d in (0.0, 0.011, 0.023)) + 0.6 * np.where(t >= 0.03, np.exp(-(t - 0.03) * 14), 0.0)
    clap = bandpass(fnoise(t.size, 700, 5000, 0.2, own), 900, 3800) * burst
    t = tt(0.06)
    hat = highpass(own.normal(size=t.size), 7000) * np.exp(-t * 85)
    t = tt(0.3)
    open_hat = highpass(own.normal(size=t.size), 6500) * np.exp(-t * 13)
    t = tt(0.08)
    rim = env_fade(ring(t, [1720.0, 2540.0], [55, 80], [1.0, 0.5]) + 0.3 * highpass(own.normal(size=t.size), 3000) * np.exp(-t * 400), 0.0005, 0.01)

    def bass_note(root, note, length, at):
        d = length * beat
        tn = tt(d + 0.08)
        f = _hz(root - 12 + note)
        tone = np.tanh(1.6 * (np.sin(TAU * f * tn) + 0.35 * np.sin(TAU * 2 * f * tn) * np.exp(-tn * 6)))
        _wrap(bass, env_fade(tone * np.exp(-tn * (2.2 if length < 1.0 else 0.6)), 0.006, 0.07), at)

    def stab(notes, at, gain=1.0, decay=4.5):
        tn = tt(0.9)
        out = np.zeros(tn.size)
        for note in notes:
            f = _hz(note + 12)
            out += np.sin(TAU * f * tn + 1.8 * np.exp(-tn * 9) * np.sin(TAU * 2 * f * tn)) * np.exp(-tn * decay)
        _wrap(keys, env_fade(out * gain, 0.003, 0.1), at)

    def lead_note(note, length, at, bell=False):
        d = length * beat
        tn = tt(d + (0.6 if bell else 0.25))
        f = _hz(note + 12)
        if bell:
            tone = (np.sin(TAU * f * tn + 1.2 * np.exp(-tn * 5) * np.sin(TAU * 3.5 * f * tn)) + 0.25 * np.sin(TAU * 2 * f * tn)) * np.exp(-tn * 3.2)
            _wrap(lead, env_fade(tone, 0.002, 0.15), at)
            return
        vib = 0.004 * np.sin(TAU * 5.2 * tn) * np.minimum(1.0, tn / 0.25)
        phase = TAU * f * np.cumsum(1 + vib) / SR
        tone = np.sin(phase) + 0.3 * np.sin(2 * phase) + 0.12 * np.sin(3 * phase)
        _wrap(lead, env_fade(tone * np.minimum(1.0, np.exp(-(tn - d) * 14)), 0.02, 0.2), at)

    swing = 0.035
    depth = np.ones(n)                                                           # how far the pump ducks, by bar
    for bar in range(bars):
        s, local = divmod(bar, CLUB_BARS)
        root, chord = _club_bar(s, local)
        at = bar * 4 * beat
        last = local % 4 == 3
        roll = False
        if s == 0:
            for b in range(4):
                _wrap(drums, kick * 1.1, at + b * beat)
                if b % 2 == 1:
                    _wrap(drums, clap * 0.9, at + b * beat)
                _wrap(drums, hat * 0.5, at + (b + 0.5) * beat)
                for sixteenth in (0.25, 0.75):
                    _wrap(drums, hat * (0.24 if sixteenth < 0.5 else 0.17), at + (b + sixteenth) * beat + swing * beat)
            _wrap(drums, open_hat * 0.34, at + 3.5 * beat)
            roll = last
            # bass: off the kick, the root with a lift to the octave and the fifth
            for step, note, length in ((0.5, 0, 0.45), (1.5, 0, 0.4), (2.25, 12, 0.2), (2.75, 0, 0.6), (3.5, 7 if not last else 10, 0.4)):
                bass_note(root, note, length, at + step * beat)
            # electric piano: the chord struck off the beat
            for step in ((0.75, 2.5) if bar % 2 == 0 else (0.75, 1.75, 3.25)):
                stab(chord[1:], at + step * beat + (swing * beat if step % 0.5 else 0))
        elif s == 1:
            for step in (0.0, 1.5, 2.5) + ((3.75,) if local % 2 else ()):
                _wrap(drums, kick * 1.1, at + step * beat)
            for step in (1.0, 3.0):
                _wrap(drums, clap * 0.85, at + step * beat)
            for k in range(16):
                _wrap(drums, hat * (0.36, 0.13, 0.26, 0.13)[k % 4], at + k * 0.25 * beat + (swing * beat if k % 2 else 0))
            for step in (0.75, 2.25):
                _wrap(drums, rim * 0.5, at + step * beat)
            roll = last
            for step, note, length in ((0.0, 0, 0.6), (0.75, 0, 0.2), (1.5, 12, 0.3), (2.5, 0, 0.5), (3.25, 7, 0.2), (3.5, 10, 0.4)):
                bass_note(root, note, length, at + step * beat)
            # an arpeggio through the chord in eighths
            for e, k in enumerate((0, 1, 2, 3, 2, 1, 2, 3)):
                stab(chord[1:][k:k + 1], at + e * 0.5 * beat, 1.6 if e % 2 == 0 else 1.1, 7.0)
        elif s == 2:
            if local < 4:
                # only the hats and a soft clap: the floor waits
                depth[int(at * SR):int((at + 4 * beat) * SR)] = 0.3
                for b in range(4):
                    _wrap(drums, hat * 0.4, at + (b + 0.5) * beat)
                    if b % 2 == 1:
                        _wrap(drums, clap * 0.35, at + b * beat)
                bass_note(root, 0, 3.8, at)
            elif local < 12:
                # half time
                for step in (0.0, 2.5):
                    _wrap(drums, kick * 1.1, at + step * beat)
                _wrap(drums, clap * 0.9, at + 2 * beat)
                for e in range(8):
                    _wrap(drums, hat * (0.42 if e % 2 else 0.2), at + e * 0.5 * beat)
                _wrap(drums, open_hat * 0.3, at + 3.5 * beat)
                bass_note(root, 0, 3.2, at)
                bass_note(root, 7, 0.4, at + 3.5 * beat)
                stab(chord[1:], at, 0.9, 3.0)
                stab(chord[2:], at + 2.5 * beat, 0.6, 3.0)
            else:
                # the build: the claps double every bar until they run together
                for b in range(4):
                    _wrap(drums, kick * 1.1, at + b * beat)
                    _wrap(drums, hat * 0.45, at + (b + 0.5) * beat)
                    bass_note(root, 12 if b % 2 else 0, 0.4, at + (b + 0.5) * beat)
                count = (2, 4, 8, 16)[local - 12]
                for k in range(count):
                    _wrap(drums, clap * (0.35 + 0.5 * (local - 12 + k / count) / 4.0), at + (k * 4.0 / count + (1.0 if count == 2 else 0.0)) * beat)
                stab(chord[1:], at, 0.9, 3.0)
        else:
            for b in range(4):
                _wrap(drums, kick * 1.15, at + b * beat)
                if b % 2 == 1:
                    _wrap(drums, clap * 0.95, at + b * beat)
                _wrap(drums, open_hat * 0.3, at + (b + 0.5) * beat)
                for k in range(4):
                    _wrap(drums, hat * (0.3, 0.16, 0.0, 0.2)[k], at + (b + k * 0.25) * beat + (swing * beat if k % 2 else 0))
                # the bass bounces between the root and its octave, off the kick
                bass_note(root, 12 if b % 2 else 0, 0.4, at + (b + 0.5) * beat)
                stab(chord[1:], at + (b + 0.5) * beat, 0.8, 6.0)
            if last:
                _wrap(drums, kick * 0.9, at + 3.75 * beat)
                bass_note(root, 7, 0.2, at + 3.75 * beat)
            roll = last
        if roll:
            for k in range(4):                                                   # a roll into the next four bars
                _wrap(drums, clap * (0.3 + 0.12 * k), at + (3 + k * 0.25) * beat)
        # pad: the chord held for the bar, three detuned voices a note
        tn = tt(4 * beat + 0.5)
        voice = np.zeros(tn.size)
        for note in chord:
            for cents in (-7, 0, 8):
                f = _hz(note) * 2 ** (cents / 1200.0)
                ph = own.uniform(0, TAU)
                voice += sum(np.sin(TAU * f * h * tn + ph * h) / h for h in range(1, 9))
        bright = (1400 + 500 * (local >= 8), 1100, 1700 + 90 * local, 2000)[s]
        _wrap(pad, env_fade(lowpass(voice, bright), 0.25, 0.5) * (1.3 if s == 2 else 1.0), at)

    # the leads: the house set's in its second half, the same again with a turn at the end; the bell line likewise;
    # the slow burn's long notes all through, an octave up at the build; the peak's riff all through
    for s, line in enumerate(CLUB_LEADS):
        start = s * CLUB_BARS * 4
        for rep in range(4):
            if s < 2 and rep < 2:
                continue
            for step, note, length in line:
                if s == 0 and rep == 3 and step >= 12.0:
                    note += 3 if step == 12.0 else 5
                if s == 1 and rep == 3 and step >= 14.0:
                    note += 5
                if s == 2 and rep == 3:
                    note += 12
                lead_note(note, length, (start + rep * 16 + step) * beat, bell=s == 1)

    # the pump: everything but the drums ducks under each kick and swells back before the next
    tb = (np.arange(n) / SR) % beat / beat
    pump = 1.0 - depth * (1.0 - (0.25 + 0.75 * np.minimum(1.0, tb / 0.55) ** 1.5))
    echo = lambda x, g: x + g * np.roll(x, int(round(0.75 * beat * SR))) + g * g * np.roll(x, int(round(1.5 * beat * SR)))
    tail = np.zeros(n)
    k = int(1.1 * SR)
    tail[:k] = own.normal(size=k) * np.exp(-np.arange(k) / SR * 5.5)
    room = lambda x: np.fft.irfft(np.fft.rfft(x) * np.fft.rfft(tail), n) / np.sqrt((tail ** 2).sum())
    norm = lambda x: x / (np.abs(x).max() + 1e-12)
    drums = norm(drums)
    keys = norm(echo(keys, 0.3))
    lead = norm(echo(lead, 0.38))
    mix = (0.8 * drums + 0.12 * highpass(room(drums), 500)
           + 0.24 * norm(lowpass(bass, 900)) * (0.3 + 0.7 * pump)
           + 0.4 * norm(pad) * pump
           + 0.4 * (keys + 0.5 * room(keys)) * (0.6 + 0.4 * pump)
           + 0.34 * (lead + 0.6 * room(lead)))
    _club["music"] = np.tanh(1.4 * mix / np.abs(mix).max())
    return _club["music"]
    own = np.random.default_rng(1996)
    beat = 60.0 / CLUB_BPM
    n = int(round(CLUB_BARS * 4 * beat * SR))
    drums, bass, pad, keys, lead = (np.zeros(n) for _ in range(5))

    t = tt(0.32)
    kick = np.sin(TAU * (46 * t + (118 / 26.0) * (1 - np.exp(-t * 26)))) * np.exp(-t * 6.5) + 0.25 * np.exp(-t * 900) * own.normal(size=t.size)
    kick = env_fade(kick, 0.001, 0.03)
    t = tt(0.3)
    burst = sum(np.where(t >= d, np.exp(-(t - d) * 55), 0.0) for d in (0.0, 0.011, 0.023)) + 0.6 * np.where(t >= 0.03, np.exp(-(t - 0.03) * 14), 0.0)
    clap = bandpass(fnoise(t.size, 700, 5000, 0.2, own), 900, 3800) * burst
    t = tt(0.06)
    hat = highpass(own.normal(size=t.size), 7000) * np.exp(-t * 85)
    t = tt(0.3)
    open_hat = highpass(own.normal(size=t.size), 6500) * np.exp(-t * 13)

    # Two bars of A minor, one of F, one of E: the root, and the chord above it, in semitones from A2
    bars = [(0, (12, 15, 19, 22, 26)), (0, (12, 15, 19, 22, 26)), (-4, (8, 12, 15, 19, 24)), (-5, (7, 11, 14, 17, 23))]
    swing = 0.035
    for bar in range(CLUB_BARS):
        root, chord = bars[bar % 4]
        at = bar * 4 * beat
        last = bar % 4 == 3
        for b in range(4):
            _wrap(drums, kick * 1.1, at + b * beat)
            if b % 2 == 1:
                _wrap(drums, clap * 0.9, at + b * beat)
            _wrap(drums, hat * 0.5, at + (b + 0.5) * beat)
            for sixteenth in (0.25, 0.75):
                _wrap(drums, hat * (0.24 if sixteenth < 0.5 else 0.17), at + (b + sixteenth) * beat + swing * beat)
        _wrap(drums, open_hat * 0.34, at + 3.5 * beat)
        if last:
            for k in range(4):                                                   # a roll into the next four bars
                _wrap(drums, clap * (0.3 + 0.12 * k), at + (3 + k * 0.25) * beat)
        # bass: off the kick, the root with a lift to the octave and the fifth
        for step, note, length in ((0.5, 0, 0.45), (1.5, 0, 0.4), (2.25, 12, 0.2), (2.75, 0, 0.6), (3.5, 7 if not last else 10, 0.4)):
            d = length * beat
            tn = tt(d + 0.08)
            f = _hz(root - 12 + note)
            tone = np.tanh(1.6 * (np.sin(TAU * f * tn) + 0.35 * np.sin(TAU * 2 * f * tn) * np.exp(-tn * 6)))
            _wrap(bass, env_fade(tone * np.exp(-tn * 2.2), 0.006, 0.07), at + step * beat)
        # pad: the chord held for the bar, three detuned voices a note
        tn = tt(4 * beat + 0.5)
        voice = np.zeros(tn.size)
        for note in chord:
            for cents in (-7, 0, 8):
                f = _hz(note) * 2 ** (cents / 1200.0)
                ph = own.uniform(0, TAU)
                voice += sum(np.sin(TAU * f * h * tn + ph * h) / h for h in range(1, 9))
        _wrap(pad, env_fade(lowpass(voice, 1400 + 500 * (bar >= 8)), 0.25, 0.5), at)
        # electric piano: the chord struck off the beat
        for step in ((0.75, 2.5) if bar % 2 == 0 else (0.75, 1.75, 3.25)):
            tn = tt(0.9)
            stab = np.zeros(tn.size)
            for note in chord[1:]:
                f = _hz(note + 12)
                stab += np.sin(TAU * f * tn + 1.8 * np.exp(-tn * 9) * np.sin(TAU * 2 * f * tn)) * np.exp(-tn * 4.5)
            _wrap(keys, env_fade(stab, 0.003, 0.1), at + step * beat + (swing * beat if step % 0.5 else 0))
    # the lead, second half: a line in A minor pentatonic, the same again with a turn at the end
    line = [(0.0, 24, 1.0), (1.5, 27, 0.5), (2.0, 29, 1.5), (4.0, 31, 1.0), (5.5, 29, 0.5), (6.0, 27, 1.0), (7.0, 24, 1.0),
            (8.0, 20, 1.5), (10.0, 24, 1.0), (11.5, 27, 0.5), (12.0, 23, 2.5), (14.5, 19, 0.5), (15.0, 23, 1.0)]
    for half in range(2):
        for step, note, length in line:
            if half == 1 and step >= 12.0:
                note += 3 if step == 12.0 else 5
            d = length * beat
            tn = tt(d + 0.25)
            f = _hz(note + 12)
            vib = 0.004 * np.sin(TAU * 5.2 * tn) * np.minimum(1.0, tn / 0.25)
            phase = TAU * f * np.cumsum(1 + vib) / SR
            tone = np.sin(phase) + 0.3 * np.sin(2 * phase) + 0.12 * np.sin(3 * phase)
            _wrap(lead, env_fade(tone * np.minimum(1.0, np.exp(-(tn - d) * 14)), 0.02, 0.2), (8 * 4 + half * 16 + step) * beat)

    # the pump: everything but the drums ducks under each kick and swells back before the next
    tb = (np.arange(n) / SR) % beat / beat
    pump = 0.25 + 0.75 * np.minimum(1.0, tb / 0.55) ** 1.5
    echo = lambda x, g: x + g * np.roll(x, int(round(0.75 * beat * SR))) + g * g * np.roll(x, int(round(1.5 * beat * SR)))
    tail = np.zeros(n)
    k = int(1.1 * SR)
    tail[:k] = own.normal(size=k) * np.exp(-np.arange(k) / SR * 5.5)
    room = lambda x: np.fft.irfft(np.fft.rfft(x) * np.fft.rfft(tail), n) / np.sqrt((tail ** 2).sum())
    norm = lambda x: x / (np.abs(x).max() + 1e-12)
    drums = norm(drums)
    keys = norm(echo(keys, 0.3))
    lead = norm(echo(lead, 0.38))
    mix = (0.8 * drums + 0.12 * highpass(room(drums), 500)
           + 0.24 * norm(lowpass(bass, 900)) * (0.3 + 0.7 * pump)
           + 0.4 * norm(pad) * pump
           + 0.4 * (keys + 0.5 * room(keys)) * (0.6 + 0.4 * pump)
           + 0.34 * (lead + 0.6 * room(lead)))
    _club["music"] = np.tanh(1.4 * mix / np.abs(mix).max())
    return _club["music"]


def club_music_muffled():
    """The same through a wall: the kick and the bass, and a trace of the rest."""
    x = club_music()
    return lowpass(x, 150, order=3) + 0.05 * lowpass(x, 900)


def club_crowd():
    """A house of people talking under the music: voices that come and go, and now and then a glass."""
    own = np.random.default_rng(1997)
    dur = 16.0
    n = int(dur * SR)
    t = np.arange(n) / SR
    out = np.zeros(n)
    for v in range(18):
        low = own.uniform(180, 420)
        voice = bandpass(fnoise(n, 80, 4500, 0.9, own), low, low * 2.2) + 0.5 * bandpass(fnoise(n, 600, 4500, 0.4, own), low * 3.5, low * 6)
        # syllables, in runs of speech with pauses between
        syllables = np.maximum(0.0, lowpass(own.normal(size=n), 6.0, order=1))
        runs = np.maximum(0.0, lowpass(own.normal(size=n), 0.45, order=1))
        gate = syllables / (syllables.max() + 1e-9) * (runs / (runs.max() + 1e-9)) ** 1.5
        out += voice * gate * own.uniform(0.4, 1.0)
    out = lowpass(out / np.abs(out).max(), 3200)
    for _ in range(5):
        tg = tt(0.4)
        glass = ring(tg, [own.uniform(2400, 3600), own.uniform(4200, 5600)], [14, 22], [1.0, 0.5]) * 0.05
        _wrap(out, env_fade(glass, 0.001, 0.05), own.uniform(0, dur))
    return out


def club_tip():
    """A tip taken: coins into a glass, two bright notes going up."""
    own = np.random.default_rng(1998)
    out = np.zeros(int(0.7 * SR))
    for at, f in ((0.0, 2093.0), (0.09, 2794.0)):
        tn = tt(0.55)
        note = ring(tn, [f, f * 2.01, f * 2.99], [9, 13, 20], [1.0, 0.4, 0.2])
        place(out, env_fade(note, 0.001, 0.05), at)
    for at in (0.0, 0.035, 0.085):
        tn = tt(0.03)
        place(out, bandpass(own.normal(size=tn.size), 3000, 9000) * np.exp(-tn * 160) * 0.5, at)
    return out


def _formant(x, fc, q):
    """A resonance at fc of sharpness q, as a mouth or a wooden frame has them."""
    f = np.fft.rfftfreq(len(x), 1 / SR)
    r = f / fc
    return np.fft.irfft(np.fft.rfft(x) / np.sqrt((1 - r ** 2) ** 2 + (r / q) ** 2), len(x))


def _voice(dur, f0a, f0b, formants, breath, seed, hold=0.5):
    """An open-mouthed "ah" let out: a glottal buzz gliding f0a..f0b through the vowel's resonances, breath over it."""
    own = np.random.default_rng(seed)
    t = tt(dur)
    n = len(t)
    f0 = f0a + (f0b - f0a) * (t / dur) ** 0.7
    f0 = f0 * (1 + 0.014 * np.sin(TAU * 5.3 * t) * np.clip(t / 0.25, 0, 1)) * (1 + 0.006 * lowpass(own.normal(size=n), 12))
    ph = np.cumsum(f0) / SR
    src = np.zeros(n)
    for k in range(1, 36):
        src += np.sin(TAU * k * ph) / k ** 1.7
    src /= np.abs(src).max()
    x = src + breath * fnoise(n, 300, 9000, 0.5, own)
    y = np.zeros(n)
    for (fc, q), g in zip(formants, (1.0, 0.6, 0.22)):
        y += g * _formant(x, fc, q)
    env = np.clip(t / 0.09, 0, 1) ** 1.5 * np.exp(-np.maximum(t - hold * dur, 0) * 7 / dur)
    return env_fade(np.tanh(0.25 * y) * env, 0.01, 0.08)


AH_F = ((850, 7), (1220, 8), (2810, 9))
AH_M = ((730, 7), (1090, 8), (2440, 9))


def love_moan_f(i):
    dur, a, b, breath, hold = ((0.75, 335, 262, 0.35, 0.45), (0.42, 290, 372, 0.5, 0.35), (1.05, 300, 228, 0.3, 0.55),
                               (0.9, 305, 398, 0.4, 0.6), (0.3, 365, 328, 0.55, 0.3), (1.35, 348, 236, 0.28, 0.5))[i]
    return _voice(dur, a, b, AH_F, breath, 1987_90 + i, hold)


def love_moan_m(i):
    dur, a, b, breath, hold = ((0.7, 138, 108, 0.3, 0.45), (0.5, 122, 96, 0.45, 0.4),
                               (0.95, 128, 97, 0.35, 0.55), (0.32, 150, 131, 0.5, 0.3))[i]
    return _voice(dur, a, b, AH_M, breath, 1987_95 + i, hold)


def love_breath(i):
    """A breath through an open mouth: out alone, sharply in and then out, a long one let go, a short one caught."""
    own = np.random.default_rng(1987_80 + i)
    dur, at, mouth, span = ((0.9, 0.0, 1300, 0.55), (0.9, 0.32, 1300, 0.55), (1.3, 0.0, 1050, 0.9), (0.6, 0.2, 1600, 0.3))[i]
    t = tt(dur)
    n = len(t)
    out = _formant(fnoise(n, 300, 7000, 0.8, own), mouth, 1.6)
    y = out * np.sin(np.pi * np.clip((t - at) / span, 0, 1)) ** 2 * np.exp(-np.maximum(t - at - 0.1, 0) * 3)
    if at:
        y += 0.5 * _formant(fnoise(n, 800, 9000, 0.4, own), 2600, 1.4) * np.sin(np.pi * np.clip(t / (at - 0.04), 0, 1)) ** 2
    return env_fade(y, 0.01, 0.1)


def love_kiss():
    """Lips parting: a short wet smack, its pitch running up as the gap opens."""
    own = np.random.default_rng(1987_85)
    t = tt(0.22)
    n = len(t)
    smack = bandpass(fnoise(n, 1500, 9000, 0.3, own), 1800, 8000) * np.exp(-np.maximum(t - 0.05, 0) * 110) * np.clip(t / 0.05, 0, 1) ** 3
    chirp = np.sin(TAU * np.cumsum(700 + 2600 * np.clip(t / 0.07, 0, 1) ** 2) / SR) * np.exp(-np.maximum(t - 0.05, 0) * 90) * np.clip(t / 0.05, 0, 1) ** 2
    return env_fade(smack + 0.5 * chirp, 0.002, 0.05)


def toy_buzz():
    """A small motor with a weight off its shaft: a steady hum with its harmonics and a little rattle of the case, two seconds that join end to end."""
    own = np.random.default_rng(1987_93)
    t = tt(2.0)
    n = len(t)
    f = 118.0
    hum = sum(a * np.sin(TAU * f * k * t) for k, a in ((1, 1.0), (2, 0.55), (3, 0.3), (4, 0.18), (6, 0.08)))
    rattle = bandpass(own.normal(size=n), 1800, 5200) * (0.5 + 0.5 * np.sin(TAU * f * t)) ** 4
    return hum * (1 + 0.06 * np.sin(TAU * 3 * t)) + 0.12 * rattle


def bed_creak(i):
    """A wooden bed frame taking weight: a joint that sticks and slips, and the dull give of the mattress."""
    own = np.random.default_rng(1987_87 + i)
    t = tt(0.32)
    n = len(t)
    f = (430 + 90 * t / 0.32 if i == 0 else 540 - 120 * t / 0.32) * (1 + 0.03 * lowpass(own.normal(size=n), 60) * 8)
    saw = 2 * ((np.cumsum(f) / SR) % 1.0) - 1
    y = _formant(saw, 760, 14) + 0.6 * _formant(saw, 1540, 16) + 0.3 * _formant(saw, 2350, 12)
    y = y / np.abs(y).max() * np.sin(np.pi * np.clip(t / 0.2, 0, 1)) ** 2
    thump = np.sin(TAU * 85 * t) * np.exp(-t * 28) * 0.8 + lowpass(fnoise(n, 60, 900, 1.0, own), 400) * np.exp(-t * 30) * 0.3
    return env_fade(0.7 * y + thump, 0.004, 0.06)


def _mix_at(out, sig, at):
    """Adds sig into out at `at` seconds, cut off at the end."""
    i = max(0, int(round(at * SR)))
    k = min(len(sig), len(out) - i)
    if k > 0:
        out[i:i + k] += sig[:k]


WOO = ((420, 6), (850, 7), (2500, 9))


def _handclap(own, bright):
    t = tt(0.09)
    return bandpass(own.normal(size=t.size), 900 * bright, 4200 * bright) * np.exp(-t * 70)


def club_cheer(i):
    """The house lets go at once: a dozen or so voices, "woo" from some and "yeah" from others, over hands."""
    own = np.random.default_rng(1999_0 + i)
    dur = (1.9, 2.5, 1.5)[i]
    out = np.zeros(int(dur * SR))
    for v in range((11, 15, 8)[i]):
        woman = own.random() < 0.45
        length = own.uniform(0.55, 1.1) * min(1.0, dur / 1.9)
        if own.random() < 0.6:
            f0 = own.uniform(330, 440) if woman else own.uniform(170, 230)
            cry = _voice(length, f0, f0 * own.uniform(1.35, 1.7), WOO, 0.25, 1999_100 + 37 * i + v, 0.6)
        else:
            f0 = own.uniform(250, 320) if woman else own.uniform(125, 165)
            cry = _voice(length, f0 * 1.15, f0 * 0.85, AH_F if woman else AH_M, 0.4, 1999_100 + 37 * i + v, 0.5)
        _mix_at(out, cry * own.uniform(0.5, 1.0), own.uniform(0.0, 0.45 * dur))
    out /= np.abs(out).max() + 1e-12
    hands = np.zeros(len(out))
    for p in range(9):
        every = own.uniform(0.2, 0.28)
        clap = _handclap(own, own.uniform(0.8, 1.3)) * own.uniform(0.4, 1.0)
        at = own.uniform(0.1, 0.4)
        while at < dur - 0.3:
            _mix_at(hands, clap, at + own.normal(0, 0.012))
            at += every
    t = np.arange(len(out)) / SR
    swell = np.clip(t / 0.25, 0, 1) * np.clip((dur - t) / (0.5 * dur), 0, 1)
    return env_fade((out + 0.35 * hands / (np.abs(hands).max() + 1e-12)) * swell, 0.01, 0.2)


def club_whistle(i):
    """Two fingers in the mouth: up and held, or up, down and up again."""
    own = np.random.default_rng(1999_50 + i)
    dur = (0.75, 1.05)[i]
    t = tt(dur)
    if i == 0:
        f = _contour(t, dur, ((0.0, 1500), (0.25, 3000), (0.8, 3150), (1.0, 2700)))
        env = np.clip(t / 0.03, 0, 1) * np.clip((dur - t) / 0.08, 0, 1)
    else:
        f = _contour(t, dur, ((0.0, 1400), (0.3, 3000), (0.42, 2900), (0.5, 1500), (0.75, 3100), (1.0, 1300)))
        env = np.clip(t / 0.03, 0, 1) * np.clip((dur - t) / 0.1, 0, 1) * (1 - 0.9 * np.exp(-((t / dur - 0.47) / 0.035) ** 2))
    f = f * (1 + 0.004 * lowpass(own.normal(size=t.size), 30))
    ph = TAU * np.cumsum(f) / SR
    tone = np.sin(ph) + 0.12 * np.sin(2 * ph) + 0.06 * bandpass(own.normal(size=t.size), 2000, 6000)
    return env_fade(tone * env, 0.005, 0.03)


def club_applause():
    """Hands from all over the room: thin at first, full, and then thinning out."""
    own = np.random.default_rng(1999_70)
    dur = 3.4
    out = np.zeros(int(dur * SR))
    for p in range(22):
        every = own.uniform(0.17, 0.3)
        clap = _handclap(own, own.uniform(0.7, 1.4)) * own.uniform(0.3, 1.0)
        at = own.uniform(0.0, 0.7)
        stop = dur - own.uniform(0.2, 1.4)
        while at < stop:
            _mix_at(out, clap * own.uniform(0.7, 1.0), at + own.normal(0, 0.01))
            at += every
    t = np.arange(len(out)) / SR
    return env_fade(out * np.clip(t / 0.5, 0.2, 1) * np.clip((dur - t) / 1.2, 0, 1), 0.01, 0.2)


# ---------------------------------------------------------------- violence: voices and flesh

VOWELS = {"a": (800, 1250, 2700), "o": (500, 900, 2500), "u": (380, 800, 2400), "e": (600, 1800, 2600)}


def _contour(t, dur, pts):
    return np.interp(t, [p[0] * dur for p in pts], [p[1] for p in pts])


def _unit(z, fc):
    y = lowpass(z, fc)
    return y / (y.std() + 1e-9)


def _cry(dur, f0pts, female, seed, vowel="a", breath=0.1, rough=0.0, slope=1.5, wobble=0.0, wobble_hz=6.0,
         amp=((0, 0), (0.04, 1), (0.8, 0.8), (1, 0)), bright=0.0, sob=0.0):
    """A voice under duress: a glottal buzz along a pitch contour (jitter, shimmer, vibrato) through vowel
    resonances that open up with effort, with breath noise and a growl of amplitude roughness."""
    own = np.random.default_rng(seed)
    t = tt(dur)
    n = len(t)
    f0 = lowpass(_contour(t, dur, f0pts), 40, 1)
    f0 = f0 * (1 + (0.008 + 0.03 * rough) * _unit(own.normal(size=n), 180)) \
        * (1 + (0.012 + wobble) * np.sin(TAU * wobble_hz * t + own.uniform(0, TAU)))
    ph = np.cumsum(f0) / SR
    src = np.zeros(n)
    for k in range(1, 48):
        keep = (k * f0 < 17000)
        src += np.sin(TAU * k * ph + own.uniform(0, 1)) / k ** slope * keep
        if rough > 0.4 and k < 20:
            src += rough * 0.35 * np.sin(TAU * (k - 0.5) * ph) / k ** slope * keep
    src /= np.abs(src).max() + 1e-9
    env = _contour(t, dur, amp)
    if rough > 0:
        src *= 1 - rough * 0.6 * (0.5 + 0.5 * np.sin(TAU * own.uniform(55, 95) * t))
    if sob:
        env = env * (1 - sob * (0.5 + 0.5 * np.sin(TAU * own.uniform(4.5, 6.5) * t)))
    src *= 1 + 0.03 * _unit(own.normal(size=n), 90)
    x = src + breath * fnoise(n, 300, 9000, 0.5, own) * (0.4 + 0.6 * env)
    sc = 1.12 if female else 1.0
    f1, f2, f3 = (c * sc for c in VOWELS[vowel])
    y = (_formant(x, f1 * (1 + 0.25 * bright), 7) + 0.6 * _formant(x, f2, 8) + (0.22 + 0.2 * bright) * _formant(x, f3, 9))
    y = np.tanh(1.5 * (0.5 + bright) * y / (np.abs(y).max() + 1e-9)) * env
    return env_fade(y, 0.006, 0.05)


def _base(female, i, spread=0.08):
    r = np.random.default_rng(900 + i * 7 + (50 if female else 0))
    return (205 if female else 112) * (1 + spread * r.uniform(-1, 1))


def voice_pain(female, i):
    b = _base(female, i)
    return _cry((0.45, 0.6, 0.5)[i], ((0, 0.9 * b), (0.1, 1.9 * b), (0.35, 1.5 * b), (1, 0.9 * b)), female, 10 + i, "a", 0.12, 0.25, 1.3,
                bright=0.3, amp=((0, 0), (0.05, 1), (0.4, 0.85), (1, 0)))


def voice_scream(female, i):
    b = _base(female, i)
    peak = (2.8, 3.3, 3.0)[i] * b
    return _cry((1.2, 1.5, 1.35)[i], ((0, b), (0.07, 0.8 * peak), (0.25, peak), (0.7, 0.93 * peak), (0.92, 0.7 * peak), (1, 0.55 * peak)),
                female, 20 + i, "a", 0.14, 0.3, 1.0, wobble=0.015, wobble_hz=7.5, bright=0.8, amp=((0, 0), (0.04, 1), (0.75, 0.95), (1, 0)))


def voice_agony(female, i):
    b = _base(female, i)
    peak = (2.6, 2.3)[i] * b
    return _cry((2.3, 2.0)[i], ((0, b), (0.12, 0.9 * peak), (0.35, peak), (0.6, 0.8 * peak), (0.85, 0.65 * peak), (1, 0.45 * b)),
                female, 30 + i, "a", 0.22, 0.6, 1.1, wobble=0.04, wobble_hz=5.5, bright=0.7, sob=0.25,
                amp=((0, 0), (0.05, 1), (0.6, 0.9), (0.9, 0.5), (1, 0)))


def voice_burn(female, i):
    b = _base(female, i)
    d = (2.0, 1.8)[i]
    peak = (3.0, 2.7)[i] * b
    x = _cry(d, ((0, b), (0.06, 0.85 * peak), (0.3, peak), (0.8, 0.9 * peak), (1, 0.6 * peak)), female, 40 + i, "a", 0.25, 0.5, 1.0,
             wobble=0.07, wobble_hz=9.0, bright=0.9, amp=((0, 0), (0.03, 1), (0.8, 0.9), (1, 0)))
    r = np.random.default_rng(45 + i)
    crackle = bandpass(r.normal(size=len(x)) * (r.random(len(x)) > 0.995), 800, 6000)
    return x + crackle * np.abs(x).max() * 0.5 * np.clip(tt(d) / 0.4, 0, 1)


def voice_grunt(female, i):
    b = _base(female, i)
    d = (0.28, 0.36, 0.32)[i]
    x = _cry(d, ((0, 1.1 * b), (0.3, 0.95 * b), (1, 0.75 * b)), female, 50 + i, "o", 0.35, 0.35, 1.7, bright=0.1,
             amp=((0, 0), (0.06, 1), (0.35, 0.7), (1, 0)))
    t = tt(d)
    puff = lowpass(fnoise(len(t), 100, 3000, 0.5, np.random.default_rng(55 + i)), 2500) * np.exp(-t * 14) * 0.5
    thump = np.sin(TAU * 70 * t) * np.exp(-t * 40) * 0.5
    return x / (np.abs(x).max() + 1e-9) + puff + thump


def voice_whimper(female, i):
    b = _base(female, i, 0.12)
    return _cry((0.8, 1.1, 0.95)[i], ((0, 0.95 * b), (0.3, 1.3 * b), (0.6, 1.15 * b), (1, 0.85 * b)), female, 60 + i, ("u", "o", "e")[i],
                0.4, 0.2, 1.8, wobble=0.03, wobble_hz=5.0, sob=0.6, amp=((0, 0), (0.12, 0.8), (0.5, 1), (1, 0)))


def voice_gasp(female, i):
    d = (0.4, 0.5)[i]
    r = np.random.default_rng(70 + i + (10 if female else 0))
    t = tt(d)
    air = fnoise(len(t), 400, 7000, 0.3, r)
    sh = _formant(air, 800 * (1.1 if female else 1.0), 5) + 0.5 * _formant(air, 1250, 6)
    env = np.clip(t / (0.12 * d / 0.4), 0, 1) ** 1.2 * np.exp(-np.maximum(t - 0.55 * d, 0) * 9 / d)
    f0 = (230 if female else 125) * (1 + 0.8 * t / d)
    voiced = np.sin(TAU * np.cumsum(f0) / SR) * 0.1 * env
    return env_fade(sh / (np.abs(sh).max() + 1e-9) * env + voiced, 0.01, 0.04)


def voice_fright(female, i):
    b = _base(female, i + 1, 0.1)
    peak = (3.2, 3.6)[i] * b
    return _cry((0.85, 1.05)[i], ((0, 1.2 * b), (0.08, 0.9 * peak), (0.3, peak), (0.8, 0.85 * peak), (1, 0.6 * peak)), female, 80 + i,
                ("a", "e")[i], 0.12, 0.15, 0.95, wobble=0.012, wobble_hz=8.0, bright=1.0, amp=((0, 0), (0.05, 1), (0.8, 0.9), (1, 0)))


def voice_rattle(female, i):
    b = _base(female, i) * 0.8
    d = (1.7, 1.4)[i]
    x = _cry(d, ((0, 1.1 * b), (0.4, 0.9 * b), (1, 0.55 * b)), female, 90 + i, "o", 0.55, 0.9, 1.9, wobble=0.03, wobble_hz=4.0,
             amp=((0, 0), (0.08, 0.8), (0.3, 1), (0.6, 0.55), (1, 0)))
    r = np.random.default_rng(95 + i)
    t = tt(d)
    gur = lowpass(fnoise(len(t), 150, 2500, 0.8, r), 1800) * 0.25 * np.exp(-t / d * 2.5)
    wet = 1 - 0.7 * (0.5 + 0.5 * np.sin(TAU * (22 + 6 * i) * t + 0.4 * _unit(r.normal(size=len(t)), 30)))
    return (x + gur) * (wet if i else 1.0)


def voice_pant(i):
    out = np.zeros(int((1.5, 1.8)[i] * SR))
    r = np.random.default_rng(110 + i)
    for k, at in enumerate((0.0, 0.7 + 0.1 * i)):
        m = int(0.6 * SR)
        air = fnoise(m, 250, 6000, 0.6, r)
        sh = _formant(air, 700, 4) + 0.6 * _formant(air, 1150, 4) + 0.2 * _formant(air, 2500, 4)
        tm = np.arange(m) / SR
        e = (np.clip(tm / 0.12, 0, 1) * np.exp(-np.maximum(tm - 0.15, 0) * 6)) if k == 0 else (np.clip(tm / 0.05, 0, 1) * np.exp(-tm * 5))
        place(out, sh / (np.abs(sh).max() + 1e-9) * e * (1 - 0.4 * (0.5 + 0.5 * np.sin(TAU * 70 * tm))), at)
    return env_fade(out, 0.01, 0.1)


def flesh_shot(i):
    t = tt(0.35)
    r = np.random.default_rng(120 + i)
    thud = np.sin(TAU * (95 - 25 * i) * t) * np.exp(-t * 28)
    body = lowpass(fnoise(len(t), 60, 1800, 0.5, r), 900) * np.exp(-t * 35) * 0.9
    squelch = bandpass(fnoise(len(t), 600, 3500, 0.2, r), 700, 2800) * np.exp(-t * 55) * 0.5 * (1 + 0.5 * np.sin(TAU * 38 * t))
    return env_fade(thud + body + squelch, 0.001, 0.05)


def body_fall(i):
    t = tt(0.55)
    r = np.random.default_rng(130 + i)
    thud = np.sin(TAU * (62 - 8 * i) * t) * np.exp(-t * 14)
    flop = lowpass(fnoise(len(t), 40, 900, 0.6, r), 600) * np.exp(-t * 18) * 0.9
    cloth = np.zeros(len(t))
    place(cloth, lowpass(fnoise(int(0.25 * SR), 800, 5000, 0.4, r), 4500) * np.exp(-tt(0.25) * 12) * 0.25, 0.04)
    return env_fade(thud + flop + cloth, 0.002, 0.08)


def blood_drip(i):
    t = tt(0.22)
    f = 520 + 220 * i - 380 * (1 - np.exp(-t * 30))
    plop = np.sin(TAU * np.cumsum(f) / SR) * np.exp(-t * 32)
    tick = bandpass(fnoise(len(t), 1500, 8000, 0, np.random.default_rng(140 + i)), 1500, 7000) * np.exp(-t * 300) * 0.4
    return env_fade(plop + tick, 0.0005, 0.04)


# kind: (variations, peak dB, builder)
VOICE_KINDS = {
    "pain": (3, -5, voice_pain), "scream": (3, -3, voice_scream), "agony": (2, -3, voice_agony), "burn": (2, -3, voice_burn),
    "grunt": (3, -6, voice_grunt), "whimper": (3, -10, voice_whimper), "gasp": (2, -9, voice_gasp), "fright": (2, -4, voice_fright),
    "rattle": (2, -9, voice_rattle),
}


def violence_sounds():
    out = {}
    for kind, (count, peak, fn) in VOICE_KINDS.items():
        for sex, female in (("f", True), ("m", False)):
            for i in range(count):
                out["voice_%s_%s_%d" % (kind, sex, i + 1)] = ((lambda fn=fn, female=female, i=i: fn(female, i)), peak, 0)
    for i in range(2):
        out["voice_pant_%d" % (i + 1)] = ((lambda i=i: voice_pant(i)), -11, 0)
    for i in range(3):
        out["flesh_shot_%d" % (i + 1)] = ((lambda i=i: flesh_shot(i)), -4, 0)
        out["blood_drip_%d" % (i + 1)] = ((lambda i=i: blood_drip(i)), -14, 0)
    for i in range(2):
        out["body_fall_%d" % (i + 1)] = ((lambda i=i: body_fall(i)), -5, 0)
    return out


def main(only=()):
    os.makedirs(OUT, exist_ok=True)
    for name, rpm, cyc, br, nl, pk in (("engine_low", 1500, 40, 0.0, 0.35, -2.0),
                                       ("engine_high", 4000, 80, 0.25, 0.55, -2.0)):
        x, pk = engine_loop(rpm, cyc, br, nl, pk)
        if not only or name in only:
            write(name, x, pk, loop=True)
        # The same engine heard through the bulkhead: the firing boom, with only a trace of the mechanical noise
        if not only or name + "_in" in only:
            write(name + "_in", lowpass(x, 520, order=2) + 0.07 * x, pk - 1.0, loop=True)
    # (generator, peak dBFS, loop)
    sounds = {
        "starter": (starter, -3, 0), "horn": (horn, -3, 1), "blinker_on": (blinker_on, -14, 0),
        "blinker_off": (blinker_off, -14, 0), "switch": (switch, -16, 0), "shift": (shift, -8, 0),
        "skid": (skid, -5, 1), "crash": (crash, -2.5, 0), "door": (door, -5, 0),
        "stall": (stall, -4, 0), "grind": (grind, -5, 0), "belt": (belt, -10, 0),
        "scrape": (scrape, -6, 0), "burst": (burst, -3, 0), "wind": (wind, -8, 1),
        "gravel": (gravel, -7, 1), "cabin": (cabin, -5, 1),
        "air_brake": (air_brake, -4, 0),
        "siren": (siren, -3, 1), "siren_yelp": (siren_yelp, -3, 1),
        "body_hit": (body_hit, -4, 0), "body_crush": (body_crush, -4, 0), "gore_splat": (gore_splat, -8, 0),
        "shotgun_fire": (shotgun_fire, -0.5, 0), "shotgun_rack": (shotgun_rack, -6, 0),
        "shotgun_load": (shotgun_load, -10, 0), "shotgun_dry": (shotgun_dry, -12, 0),
        "shell_drop": (shell_drop, -14, 0), "shot_impact": (shot_impact, -6, 0),
        "revolver_fire": (revolver_fire, -0.5, 0), "dynamite_fuse": (dynamite_fuse, -12, 0),
        "club_music": (club_music, -2, 1), "club_music_muffled": (club_music_muffled, -5, 1),
        "club_crowd": (club_crowd, -9, 1), "club_tip": (club_tip, -8, 0),
        "melee_swing_light_1": (lambda: _swing_light(0), -9, 0), "melee_swing_light_2": (lambda: _swing_light(1), -9, 0),
        "melee_swing_light_3": (lambda: _swing_light(2), -9, 0),
        "melee_swing_heavy_1": (lambda: _swing_heavy(0), -7, 0), "melee_swing_heavy_2": (lambda: _swing_heavy(1), -7, 0),
        "melee_cut_1": (lambda: _melee_cut(0), -5, 0), "melee_cut_2": (lambda: _melee_cut(1), -5, 0),
        "melee_cut_3": (lambda: _melee_cut(2), -5, 0),
        "melee_stab_1": (lambda: _melee_stab(0), -5, 0), "melee_stab_2": (lambda: _melee_stab(1), -5, 0),
        "melee_blunt_1": (lambda: _melee_blunt(0), -3, 0), "melee_blunt_2": (lambda: _melee_blunt(1), -3, 0),
        "melee_blunt_3": (lambda: _melee_blunt(2), -3, 0),
        "melee_clang": (melee_clang, -6, 0), "melee_armor_thud": (melee_armor_thud, -6, 0), "melee_parry": (melee_parry, -4, 0),
        "bone_snap": (bone_snap, -3, 0), "bandage_wrap": (bandage_wrap, -10, 0), "tourniquet_tighten": (tourniquet_tighten, -8, 0),
        "match_strike": (match_strike, -10, 0), "dynamite_throw": (dynamite_throw, -9, 0), "champagne_pop": (champagne_pop, -5, 0),
        "stage_switch": (stage_switch, -8, 0), "speaker_on": (speaker_on, -7, 0), "speaker_off": (speaker_off, -9, 0),
        "love_kiss": (love_kiss, -14, 0), "bed_creak_1": (lambda: bed_creak(0), -12, 0), "bed_creak_2": (lambda: bed_creak(1), -12, 0),
        "club_applause": (club_applause, -9, 0),
        "pistol_fire": (pistol_fire, -1.5, 0), "smg_fire": (smg_fire, -2, 0), "rifle_fire": (rifle_fire, -0.5, 0),
        "rifle_heavy_fire": (rifle_heavy_fire, -0.5, 0), "sniper_fire": (sniper_fire, -0.5, 0),
        "gun_mag": (gun_mag, -9, 0), "rifle_bolt": (rifle_bolt, -8, 0),
        "toy_buzz": (toy_buzz, -18, 1),
    }
    for i in range(4):
        sounds["love_breath_%d" % (i + 1)] = ((lambda i=i: love_breath(i)), -16, 0)
        sounds["love_moan_m_%d" % (i + 1)] = ((lambda i=i: love_moan_m(i)), -10, 0)
    for i in range(6):
        sounds["love_moan_f_%d" % (i + 1)] = ((lambda i=i: love_moan_f(i)), -9, 0)
    for i in range(3):
        sounds["club_cheer_%d" % (i + 1)] = ((lambda i=i: club_cheer(i)), -8, 0)
    for i in range(2):
        sounds["club_whistle_%d" % (i + 1)] = ((lambda i=i: club_whistle(i)), -11, 0)
    sounds.update(violence_sounds())
    for name, (fn, pk, lp) in sounds.items():
        if not only or name in only:
            write(name, fn(), pk, loop=bool(lp))


if __name__ == "__main__":
    main(set(sys.argv[1:]))
