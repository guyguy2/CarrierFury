#!/usr/bin/env python3
"""
Deterministic 22050 Hz 16-bit mono PCM WAV synthesizer for Carrier Fury.
1990s Amiga Paula / 16-bit Pacific arcade SFX & music:
- 24 SFX in app/src/main/assets/sfx/ peak-normalized to -0.7 dB.
- 4 BGM / stinger tracks in app/src/main/assets/music/ peak-normalized to -6.0 dB.
"""

from __future__ import annotations

import os
import wave
import numpy as np
from scipy import signal

SR = 22050
SFX_PEAK = 10.0 ** (-0.7 / 20.0)   # ~0.9226 (-0.7 dB)
BGM_PEAK = 10.0 ** (-6.0 / 20.0)   # ~0.5012 (-6.0 dB)

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SFX_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sfx")
MUSIC_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "music")


def t_axis(dur_sec: float) -> np.ndarray:
    n = int(round(dur_sec * SR))
    return np.arange(n, dtype=np.float64) / SR


def lowpass(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    c = max(20.0, min(cutoff_hz, nyq - 50.0)) / nyq
    sos = signal.butter(order, c, btype="lowpass", output="sos")
    return signal.sosfilt(sos, x)


def highpass(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    c = max(20.0, min(cutoff_hz, nyq - 50.0)) / nyq
    sos = signal.butter(order, c, btype="highpass", output="sos")
    return signal.sosfilt(sos, x)


def bandpass(x: np.ndarray, lo_hz: float, hi_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    lo = max(20.0, min(lo_hz, nyq - 150.0)) / nyq
    hi = max(lo + 0.005, min(hi_hz, nyq - 50.0) / nyq)
    sos = signal.butter(order, [lo, hi], btype="bandpass", output="sos")
    return signal.sosfilt(sos, x)


def sine_sweep(f_start: float, f_end: float, dur_sec: float, exp_curve: bool = True) -> np.ndarray:
    t = t_axis(dur_sec)
    u = t / max(dur_sec, 1e-6)
    freq = f_start * ((f_end / f_start) ** u) if exp_curve else (f_start + (f_end - f_start) * u)
    phase = 2.0 * np.pi * np.cumsum(freq) / SR
    return np.sin(phase)


def pulse_wave(freq: float, dur_sec: float, duty: float = 0.25) -> np.ndarray:
    t = t_axis(dur_sec)
    phase = (t * freq) % 1.0
    return np.where(phase < duty, 1.0, -1.0)


def pulse_sweep(
    f_start: float,
    f_end: float,
    dur_sec: float,
    duty: float = 0.25,
    exp_curve: bool = True,
) -> np.ndarray:
    t = t_axis(dur_sec)
    u = t / max(dur_sec, 1e-6)
    freq = f_start * ((f_end / f_start) ** u) if exp_curve else (f_start + (f_end - f_start) * u)
    phase = np.cumsum(freq / SR) % 1.0
    return np.where(phase < duty, 1.0, -1.0)


def saw_wave(freq: float, dur_sec: float) -> np.ndarray:
    t = t_axis(dur_sec)
    return 2.0 * ((t * freq) % 1.0) - 1.0


def triangle_wave(freq: float, dur_sec: float) -> np.ndarray:
    t = t_axis(dur_sec)
    return 2.0 * np.abs(2.0 * ((t * freq) % 1.0) - 1.0) - 1.0


def chip_noise(dur_sec: float, step_div: int = 6, seed: int = 1943) -> np.ndarray:
    n = int(round(dur_sec * SR))
    if n <= 0:
        return np.zeros(0, dtype=np.float64)
    rng = np.random.default_rng(seed)
    div = max(1, int(step_div))
    m = (n + div - 1) // div
    raw = np.where(rng.random(m) >= 0.5, 1.0, -1.0)
    return np.repeat(raw, div)[:n]


def env_ad(n: int, attack_sec: float, decay_power: float = 1.6) -> np.ndarray:
    if n <= 0:
        return np.zeros(0, dtype=np.float64)
    a = max(1, int(round(attack_sec * SR)))
    a = min(a, n)
    out = np.ones(n, dtype=np.float64)
    out[:a] = np.linspace(0.0, 1.0, a, endpoint=False)
    if n > a:
        rem = np.linspace(1.0, 0.0, n - a)
        out[a:] = rem ** decay_power
    return out


def write_wav(path: str, samples: np.ndarray, target_peak: float) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    x = np.nan_to_num(samples, nan=0.0, posinf=0.0, neginf=0.0).astype(np.float64)
    # Remove DC offset
    x = x - np.mean(x)
    peak = float(np.max(np.abs(x)))
    if peak > 1e-9:
        x = x * (target_peak / peak)
    # Smooth 4ms edge fades if not a seamless loop
    fade_n = min(64, len(x) // 10)
    if fade_n > 1 and not path.endswith("engine_prop_loop.wav"):
        x[:fade_n] *= np.linspace(0.0, 1.0, fade_n)
        x[-fade_n:] *= np.linspace(1.0, 0.0, fade_n)
    pcm = np.clip(np.round(x * 32767.0), -32767, 32767).astype(np.int16)
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm.tobytes())


def note_freq(midi: int) -> float:
    return 440.0 * (2.0 ** ((midi - 69) / 12.0))


def synth_note(midi: int, dur_sec: float, kind: str = "pulse", duty: float = 0.25) -> np.ndarray:
    f = note_freq(midi)
    if kind == "pulse":
        w = pulse_wave(f, dur_sec, duty)
    elif kind == "saw":
        w = lowpass(saw_wave(f, dur_sec), 2600.0)
    elif kind == "tri":
        w = triangle_wave(f, dur_sec)
    else:
        w = np.sin(2.0 * np.pi * f * t_axis(dur_sec))
    return w * env_ad(len(w), 0.008, 1.4)


def concat_seq(notes: list[tuple[int | None, float]], kind: str = "pulse", duty: float = 0.25) -> np.ndarray:
    chunks = []
    for midi, dur in notes:
        n = int(round(dur * SR))
        if midi is None:
            chunks.append(np.zeros(n, dtype=np.float64))
        else:
            chunks.append(synth_note(midi, dur, kind=kind, duty=duty)[:n])
    return np.concatenate(chunks)


# --- 24 SFX Generators ---

def make_engine_prop_loop() -> np.ndarray:
    # Seamless integer-cycle radial prop thrum at 55 Hz fundamental + blade chop harmonics
    dur = 1.0
    t = t_axis(dur)
    base = np.sin(2.0 * np.pi * 56.0 * t) * 0.55
    harm2 = np.sin(2.0 * np.pi * 112.0 * t) * 0.35
    harm3 = np.sin(2.0 * np.pi * 168.0 * t) * 0.20
    chop = 0.65 + 0.35 * np.sin(2.0 * np.pi * 28.0 * t)
    rumble = lowpass(chip_noise(dur, step_div=10, seed=101), 420.0) * 0.30
    sig = (base + harm2 + harm3) * chop + rumble
    # Crossfade ends for zero-click loop
    fade = int(0.05 * SR)
    w = np.linspace(0.0, 1.0, fade)
    sig[:fade] = sig[:fade] * w + sig[-fade:] * (1.0 - w)
    return sig


def make_mg_burst() -> np.ndarray:
    dur = 0.095
    noise = bandpass(chip_noise(dur, step_div=3, seed=202), 650.0, 4800.0)
    thump = sine_sweep(260.0, 95.0, dur) * 0.6
    return (noise * 0.8 + thump) * env_ad(len(noise), 0.003, 2.2)


def make_bomb_release() -> np.ndarray:
    dur = 0.38
    clunk = bandpass(chip_noise(0.05, step_div=5, seed=303), 300.0, 1600.0)
    whistle = sine_sweep(980.0, 340.0, dur) * env_ad(int(round(dur * SR)), 0.03, 1.2)
    out = whistle * 0.75
    out[:len(clunk)] += clunk * env_ad(len(clunk), 0.002, 2.5) * 0.9
    return out


def make_rocket_launch() -> np.ndarray:
    dur = 0.34
    whoosh = bandpass(chip_noise(dur, step_div=3, seed=404), 500.0, 4200.0)
    sweep = pulse_sweep(420.0, 140.0, dur, duty=0.35) * 0.35
    return (whoosh * 0.85 + sweep) * env_ad(len(whoosh), 0.015, 1.6)


def make_torpedo_drop() -> np.ndarray:
    dur = 0.48
    splash = lowpass(chip_noise(0.28, step_div=4, seed=505), 1400.0) * env_ad(int(round(0.28 * SR)), 0.01, 1.5)
    sub = sine_sweep(210.0, 68.0, dur) * env_ad(int(round(dur * SR)), 0.02, 1.4)
    out = sub * 0.75
    out[:len(splash)] += splash * 0.85
    return out


def make_torpedo_shatter() -> np.ndarray:
    dur = 0.36
    crunch = bandpass(chip_noise(dur, step_div=4, seed=606), 450.0, 3600.0)
    drop = pulse_sweep(340.0, 75.0, dur, duty=0.4) * 0.65
    return (crunch * 0.8 + drop) * env_ad(len(crunch), 0.004, 2.0)


def make_flip_whoosh() -> np.ndarray:
    dur = 0.28
    t = t_axis(dur)
    air = bandpass(chip_noise(dur, step_div=3, seed=707), 350.0, 2600.0)
    bell = np.sin(np.pi * t / dur)
    tone = sine_sweep(220.0, 440.0, dur) * 0.35
    return (air * 0.85 + tone) * bell


def make_gear_toggle() -> np.ndarray:
    dur = 0.19
    a = sine_sweep(190.0, 110.0, 0.08) * env_ad(int(round(0.08 * SR)), 0.003, 2.0)
    b = pulse_wave(145.0, 0.09, 0.4) * env_ad(int(round(0.09 * SR)), 0.004, 2.2)
    out = np.zeros(int(round(dur * SR)), dtype=np.float64)
    out[:len(a)] += a
    out[int(0.09 * SR):int(0.09 * SR) + len(b)] += b * 0.85
    return out


def make_arrestor_trap() -> np.ndarray:
    dur = 0.36
    screech = bandpass(chip_noise(dur, step_div=2, seed=808), 1100.0, 4600.0) * env_ad(int(round(dur * SR)), 0.01, 1.5)
    twang = sine_sweep(540.0, 140.0, dur) * env_ad(int(round(dur * SR)), 0.004, 1.7)
    return screech * 0.65 + twang * 0.8


def make_stall_warning() -> np.ndarray:
    dur = 0.34
    b1 = pulse_wave(780.0, 0.11, 0.35) * env_ad(int(round(0.11 * SR)), 0.005, 1.2)
    out = np.zeros(int(round(dur * SR)), dtype=np.float64)
    out[:len(b1)] += b1
    s2 = int(0.17 * SR)
    out[s2:s2 + len(b1)] += b1
    return out


def make_oil_low_alarm() -> np.ndarray:
    dur = 0.42
    t = t_axis(dur)
    siren = pulse_wave(440.0, dur, 0.3) * (0.5 + 0.5 * np.sign(np.sin(2.0 * np.pi * 8.0 * t)))
    sputter = lowpass(chip_noise(dur, step_div=12, seed=909), 500.0) * 0.4
    return (siren * 0.7 + sputter) * env_ad(len(t), 0.01, 1.3)


def make_fuel_low_chirp() -> np.ndarray:
    dur = 0.16
    return sine_sweep(980.0, 1320.0, dur) * env_ad(int(round(dur * SR)), 0.008, 1.8)


def make_flak_burst() -> np.ndarray:
    dur = 0.26
    boom = lowpass(chip_noise(dur, step_div=7, seed=1010), 1100.0)
    pop = sine_sweep(185.0, 52.0, dur) * 0.7
    return (boom * 0.75 + pop) * env_ad(len(boom), 0.003, 2.2)


def make_plane_hit() -> np.ndarray:
    dur = 0.22
    clang = pulse_sweep(380.0, 120.0, dur, duty=0.45)
    crunch = bandpass(chip_noise(dur, step_div=4, seed=1111), 500.0, 3200.0)
    return (clang * 0.55 + crunch * 0.75) * env_ad(len(clang), 0.002, 2.3)


def make_explosion_small() -> np.ndarray:
    dur = 0.38
    rumble = lowpass(chip_noise(dur, step_div=6, seed=1212), 1450.0)
    thud = sine_sweep(180.0, 45.0, dur) * 0.7
    return (rumble * 0.8 + thud) * env_ad(len(rumble), 0.004, 1.9)


def make_explosion_large() -> np.ndarray:
    dur = 0.75
    rumble = lowpass(chip_noise(dur, step_div=8, seed=1313), 1150.0)
    sub = sine_sweep(135.0, 32.0, dur) * 0.85
    return (rumble * 0.85 + sub) * env_ad(len(rumble), 0.006, 1.6)


def make_ship_sink() -> np.ndarray:
    dur = 1.05
    boom = lowpass(chip_noise(dur, step_div=10, seed=1414), 900.0) * env_ad(int(round(dur * SR)), 0.01, 1.3)
    sub = sine_sweep(110.0, 28.0, dur) * env_ad(int(round(dur * SR)), 0.01, 1.4)
    bubble = bandpass(sine_sweep(260.0, 620.0, 0.5), 200.0, 900.0) * 0.35
    out = boom * 0.75 + sub * 0.75
    out[int(0.45 * SR):int(0.45 * SR) + len(bubble)] += bubble * env_ad(len(bubble), 0.02, 1.5)
    return out


def make_water_splash() -> np.ndarray:
    dur = 0.34
    plume = bandpass(chip_noise(dur, step_div=3, seed=1515), 750.0, 4500.0)
    drop = sine_sweep(290.0, 120.0, dur) * 0.35
    return (plume * 0.85 + drop) * env_ad(len(plume), 0.01, 1.9)


def make_carrier_klaxon() -> np.ndarray:
    dur = 0.64
    t = t_axis(dur)
    # Two-tone naval battle stations alarm
    tone = np.where((t * 4.0) % 1.0 < 0.5, 587.3, 440.0)
    phase = np.cumsum(tone / SR) % 1.0
    sq = np.where(phase < 0.35, 1.0, -1.0)
    return lowpass(sq, 2400.0) * env_ad(len(t), 0.015, 1.1)


def make_island_cleared() -> np.ndarray:
    return concat_seq([(60, 0.08), (64, 0.08), (67, 0.08), (72, 0.24)], kind="pulse", duty=0.25)


def make_rank_promotion() -> np.ndarray:
    return concat_seq([(60, 0.11), (64, 0.11), (67, 0.11), (72, 0.14), (76, 0.36)], kind="pulse", duty=0.28)


def make_extra_plane() -> np.ndarray:
    return concat_seq([(64, 0.065), (67, 0.065), (76, 0.065), (72, 0.065), (74, 0.065), (79, 0.18)], kind="pulse", duty=0.25)


def make_player_crash() -> np.ndarray:
    dur = 0.68
    whine = sine_sweep(560.0, 85.0, dur) * 0.5
    crunch = lowpass(chip_noise(dur, step_div=7, seed=1616), 1300.0) * 0.85
    return (whine + crunch) * env_ad(len(whine), 0.005, 1.5)


def make_ui_click() -> np.ndarray:
    dur = 0.055
    return sine_sweep(920.0, 480.0, dur) * env_ad(int(round(dur * SR)), 0.002, 2.5)


# --- 4 Music Tracks (-6.0 dB peak) ---

def make_title_theme() -> np.ndarray:
    # Heroic 16-bit Pacific naval anthem (seamless 12-bar loop at ~120 BPM, 0.25s step)
    melody = [
        (62, 0.25), (62, 0.125), (66, 0.125), (69, 0.375), (67, 0.125),
        (66, 0.25), (64, 0.25), (62, 0.50),
        (67, 0.25), (69, 0.25), (71, 0.375), (69, 0.125),
        (67, 0.25), (66, 0.25), (64, 0.50),
        (62, 0.25), (66, 0.25), (69, 0.25), (74, 0.25),
        (73, 0.25), (71, 0.25), (69, 0.50),
        (67, 0.25), (66, 0.25), (64, 0.25), (61, 0.25),
        (62, 0.75), (None, 0.25),
    ]
    bass = [
        (38, 0.25), (45, 0.25), (38, 0.25), (45, 0.25),
        (40, 0.25), (47, 0.25), (38, 0.25), (45, 0.25),
        (43, 0.25), (50, 0.25), (43, 0.25), (50, 0.25),
        (45, 0.25), (52, 0.25), (45, 0.50),
        (38, 0.25), (45, 0.25), (42, 0.25), (49, 0.25),
        (43, 0.25), (50, 0.25), (45, 0.50),
        (43, 0.25), (42, 0.25), (40, 0.25), (45, 0.25),
        (38, 0.50), (45, 0.50),
    ]
    lead = concat_seq(melody, kind="pulse", duty=0.25)
    b = concat_seq(bass, kind="tri")
    n = min(len(lead), len(b))
    return lead[:n] * 0.58 + b[:n] * 0.52


def make_hangar_theme() -> np.ndarray:
    # Purposeful ready-room briefing groove
    melody = [
        (57, 0.25), (60, 0.25), (64, 0.25), (60, 0.25),
        (62, 0.25), (64, 0.25), (67, 0.50),
        (65, 0.25), (64, 0.25), (62, 0.25), (60, 0.25),
        (59, 0.375), (62, 0.125), (60, 0.50),
        (57, 0.25), (60, 0.25), (64, 0.25), (69, 0.25),
        (67, 0.25), (64, 0.25), (62, 0.50),
        (60, 0.25), (59, 0.25), (57, 0.25), (55, 0.25),
        (57, 0.75), (None, 0.25),
    ]
    bass = [
        (45, 0.5), (45, 0.5), (43, 0.5), (43, 0.5),
        (41, 0.5), (43, 0.5), (40, 0.5), (45, 0.5),
        (45, 0.5), (48, 0.5), (43, 0.5), (43, 0.5),
        (41, 0.5), (40, 0.5), (45, 0.5), (45, 0.5),
    ]
    lead = concat_seq(melody, kind="pulse", duty=0.30)
    b = concat_seq(bass, kind="tri")
    n = min(len(lead), len(b))
    return lead[:n] * 0.52 + b[:n] * 0.55


def make_sortie_theme() -> np.ndarray:
    # Driving Pacific dogfight action loop (fast 150 BPM eighth-notes)
    step = 0.20
    melody_notes = [
        64, 67, 71, 69, 67, 64, 67, 72,
        71, 69, 67, 66, 64, 62, 64, 67,
        64, 67, 71, 74, 72, 71, 69, 67,
        66, 69, 67, 66, 64, 59, 64, None,
    ]
    bass_notes = [
        40, 40, 47, 40, 43, 43, 48, 43,
        45, 45, 43, 42, 40, 38, 40, 43,
        40, 40, 47, 50, 48, 47, 45, 43,
        42, 45, 43, 42, 40, 47, 40, 47,
    ]
    lead = concat_seq([(m, step) for m in melody_notes], kind="pulse", duty=0.22)
    b = concat_seq([(m, step) for m in bass_notes], kind="saw")
    n = min(len(lead), len(b))
    # Subtle snare pulse on off-beats
    drums = np.zeros(n, dtype=np.float64)
    snare = highpass(chip_noise(0.06, step_div=4, seed=777), 1200.0) * env_ad(int(round(0.06 * SR)), 0.002, 2.5)
    for i in range(1, len(melody_notes), 2):
        idx = int(round(i * step * SR))
        if idx + len(snare) < n:
            drums[idx:idx + len(snare)] += snare * 0.35
    return lead[:n] * 0.52 + b[:n] * 0.38 + drums


def make_victory_fanfare() -> np.ndarray:
    melody = [
        (62, 0.14), (66, 0.14), (69, 0.14), (74, 0.28),
        (71, 0.14), (74, 0.14), (78, 0.45),
    ]
    bass = [
        (38, 0.42), (43, 0.28), (45, 0.14), (38, 0.59),
    ]
    lead = concat_seq(melody, kind="pulse", duty=0.28)
    b = concat_seq(bass, kind="tri")
    n = min(len(lead), len(b))
    return lead[:n] * 0.6 + b[:n] * 0.5


def main() -> None:
    sfx_map = {
        "engine_prop_loop": make_engine_prop_loop,
        "mg_burst": make_mg_burst,
        "bomb_release": make_bomb_release,
        "rocket_launch": make_rocket_launch,
        "torpedo_drop": make_torpedo_drop,
        "torpedo_shatter": make_torpedo_shatter,
        "flip_whoosh": make_flip_whoosh,
        "gear_toggle": make_gear_toggle,
        "arrestor_trap": make_arrestor_trap,
        "stall_warning": make_stall_warning,
        "oil_low_alarm": make_oil_low_alarm,
        "fuel_low_chirp": make_fuel_low_chirp,
        "flak_burst": make_flak_burst,
        "plane_hit": make_plane_hit,
        "explosion_small": make_explosion_small,
        "explosion_large": make_explosion_large,
        "ship_sink": make_ship_sink,
        "water_splash": make_water_splash,
        "carrier_klaxon": make_carrier_klaxon,
        "island_cleared": make_island_cleared,
        "rank_promotion": make_rank_promotion,
        "extra_plane": make_extra_plane,
        "player_crash": make_player_crash,
        "ui_click": make_ui_click,
    }
    for name, fn in sfx_map.items():
        write_wav(os.path.join(SFX_DIR, f"{name}.wav"), fn(), SFX_PEAK)
        print(f"wrote sfx/{name}.wav")

    music_map = {
        "title_theme": make_title_theme,
        "hangar_theme": make_hangar_theme,
        "sortie_theme": make_sortie_theme,
        "victory_fanfare": make_victory_fanfare,
    }
    for name, fn in music_map.items():
        write_wav(os.path.join(MUSIC_DIR, f"{name}.wav"), fn(), BGM_PEAK)
        print(f"wrote music/{name}.wav")


if __name__ == "__main__":
    main()
