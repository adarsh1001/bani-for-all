"""Synthesizes the simran maala's bead tick (app/src/main/res/raw/bead_tick.wav).

Our own sound (MIT, like the app), made from scratch so no license needs
clearing: two quick hits of a small hard bead against another, each a few
damped tones plus a tiny burst of noise. Deterministic (fixed noise seed).
Run: python3 tools/sound/bead_tick.py
"""
import math
import random
import struct
import wave
from pathlib import Path

RATE = 44100
LENGTH = 0.045  # seconds
OUT = Path(__file__).resolve().parents[2] / "app/src/main/res/raw/bead_tick.wav"

# (frequency Hz, amplitude, decay time s): the bead's ring, bright and short.
TONES = [(2300, 1.0, 0.0050), (3700, 0.55, 0.0035), (5600, 0.30, 0.0022), (1250, 0.35, 0.0070)]
# (start s, loudness): the main click and a softer rebound.
HITS = [(0.0, 1.0), (0.0075, 0.42)]


def hit(t: float) -> float:
    if t < 0:
        return 0.0
    tone = sum(a * math.exp(-t / tau) * math.sin(2 * math.pi * f * t) for f, a, tau in TONES)
    noise = rng.uniform(-1, 1) * 0.6 * math.exp(-t / 0.0007)
    return tone + noise


rng = random.Random(108)
samples = []
for n in range(int(RATE * LENGTH)):
    t = n / RATE
    samples.append(sum(level * hit(t - start) for start, level in HITS))
peak = max(abs(s) for s in samples)
# Fade the last 5 ms so the sound never ends in a click of its own.
fade = int(RATE * 0.005)
for i in range(fade):
    samples[-1 - i] *= i / fade
with wave.open(str(OUT), "wb") as w:
    w.setnchannels(1)
    w.setsampwidth(2)
    w.setframerate(RATE)
    w.writeframes(b"".join(struct.pack("<h", int(s / peak * 0.8 * 32767)) for s in samples))
print(OUT, len(samples), "samples")
