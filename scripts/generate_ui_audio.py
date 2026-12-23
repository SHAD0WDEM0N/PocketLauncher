#!/usr/bin/env python3
"""Synthesise the launcher's menu sounds and background loop. Original audio, no samples."""
import subprocess, tempfile, wave
from pathlib import Path
import numpy as np

RATE = 44100
OUT = Path(__file__).resolve().parents[1] / "app/src/main/res/raw"

def note(freq, seconds, attack=0.004, decay=0.05, partials=((1, 1.0),)):
    t = np.arange(int(seconds * RATE)) / RATE
    wave_ = sum(a * np.sin(2 * np.pi * freq * h * t) for h, a in partials)
    env = np.minimum(1, t / attack) * np.exp(-t / decay)
    env *= np.minimum(1, (seconds - t) / 0.008)
    return wave_ * env

def place(buf, sound, at):
    """Add with wrap-around so note tails carry over the loop point."""
    start = int(at * RATE) % len(buf)
    idx = (start + np.arange(len(sound))) % len(buf)
    np.add.at(buf, idx, sound)

def save(name, data, peak):
    data = data / np.max(np.abs(data)) * peak
    OUT.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        wav = Path(tmp) / "a.wav"
        with wave.open(str(wav), "wb") as w:
            w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE)
            w.writeframes((data * 32767).astype("<i2").tobytes())
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", str(wav), "-c:a", "libvorbis",
                        "-q:a", "3", "-map_metadata", "-1", "-fflags", "+bitexact", str(OUT / f"{name}.ogg")], check=True)

# Soft wooden tick for moving along a row.
tick = note(880, 0.06, 0.002, 0.012, ((1, 1.0), (2.7, 0.25)))
save("ui_move", tick, 0.35)

# Two quick rising notes for opening a system or a game's details.
select = np.zeros(int(0.22 * RATE))
for at, f in ((0.0, 659.25), (0.055, 987.77)):
    s = note(f, 0.15, 0.003, 0.05, ((1, 1.0), (2, 0.18)))
    select[int(at * RATE):int(at * RATE) + len(s)] += s
save("ui_select", select, 0.45)

# A small chord sweep when a game starts.
launch = np.zeros(int(0.8 * RATE))
for at, f in ((0.0, 523.25), (0.07, 659.25), (0.14, 783.99), (0.21, 1046.5)):
    s = note(f, 0.55, 0.004, 0.17, ((1, 1.0), (2, 0.2), (3, 0.06)))
    launch[int(at * RATE):int(at * RATE) + len(s)] += s
save("ui_launch", launch, 0.5)

# Background loop: four slow chords with sparse soft plucks, 48 seconds.
def hz(midi):
    return 440 * 2 ** ((midi - 69) / 12)

music = np.zeros(48 * RATE)
chords = [(48, 55, 59, 64), (45, 52, 55, 60), (41, 48, 52, 57), (43, 50, 55, 57)]
for i, chord in enumerate(chords):
    t = np.arange(15 * RATE) / RATE
    env = np.sin(np.clip(t / 15, 0, 1) * np.pi) ** 2
    for n, midi in enumerate(chord):
        f = hz(midi)
        pad = sum(np.sin(2 * np.pi * f * d * t + n) for d in (0.998, 1.002)) + 0.12 * np.sin(4 * np.pi * f * t)
        place(music, pad * env * 0.11, i * 12 - 1.5)
    tones = [m + 12 for m in chord]
    for k, (beat, pick) in enumerate(((1.5, 2), (3.0, 3), (4.5, 1), (7.5, 2), (9.0, 0), (10.5, 3))):
        pluck = note(hz(tones[(pick + i) % 4]), 2.4, 0.012, 0.6, ((1, 1.0), (2, 0.12)))
        place(music, pluck * 0.13, i * 12 + beat)
        place(music, pluck * 0.045, i * 12 + beat + 0.375)
save("ui_music", music, 0.5)
