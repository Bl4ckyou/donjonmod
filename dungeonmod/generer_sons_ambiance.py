#!/usr/bin/env python3
"""Génère les bruitages d'ambiance procéduraux (OGG Vorbis, 44.1 kHz, stéréo).

Les sons sont synthétisés de façon déterministe à partir de bruits filtrés,
d'impulsions et d'enveloppes douces, puis encodés en OGG via libsndfile.
Usage : python3 generer_sons_ambiance.py
"""
import ctypes
import os

import numpy as np

SR = 44100
OUT_DIR = os.path.join("src", "main", "resources", "assets", "dungeonmod", "sounds", "ambient")

# --- Encodage OGG Vorbis via libsndfile ---
class SF_INFO(ctypes.Structure):
    _fields_ = [
        ("frames", ctypes.c_int64),
        ("samplerate", ctypes.c_int),
        ("channels", ctypes.c_int),
        ("format", ctypes.c_int),
        ("sections", ctypes.c_int),
        ("seekable", ctypes.c_int),
    ]

_libsnd = ctypes.CDLL("libsndfile.so.1")
_libsnd.sf_open.restype = ctypes.c_void_p
_libsnd.sf_open.argtypes = [ctypes.c_char_p, ctypes.c_int, ctypes.POINTER(SF_INFO)]
_libsnd.sf_writef_float.restype = ctypes.c_int64
_libsnd.sf_writef_float.argtypes = [ctypes.c_void_p, ctypes.POINTER(ctypes.c_float), ctypes.c_int64]
_libsnd.sf_close.argtypes = [ctypes.c_void_p]
SFM_WRITE = 0x20
SF_FORMAT_OGG = 0x200000
SF_FORMAT_VORBIS = 0x0060


def write_ogg(name, stereo):
    stereo = np.asarray(stereo, dtype=np.float32)
    if stereo.ndim == 1:
        stereo = np.stack([stereo, stereo], axis=1)
    peak = float(np.max(np.abs(stereo)))
    if peak > 0.92:
        stereo = stereo * (0.92 / peak)
    interleaved = np.empty(stereo.shape[0] * 2, dtype=np.float32)
    interleaved[0::2] = stereo[:, 0]
    interleaved[1::2] = stereo[:, 1]
    path = os.path.join(OUT_DIR, name)
    info = SF_INFO(0, SR, 2, SF_FORMAT_OGG | SF_FORMAT_VORBIS, 0, 0)
    handle = _libsnd.sf_open(path.encode(), SFM_WRITE, ctypes.byref(info))
    if not handle:
        raise RuntimeError("libsndfile: impossible d'ouvrir " + path)
    buf = (ctypes.c_float * len(interleaved))(*interleaved)
    _libsnd.sf_writef_float(handle, buf, stereo.shape[0])
    _libsnd.sf_close(handle)
    print(f"  {name:24s} {stereo.shape[0] / SR:5.2f}s")


def smooth_noise(n, rng):
    return rng.standard_normal(n)


def fft_filter(x, lo=None, hi=None, order=4):
    n = len(x)
    spec = np.fft.rfft(x)
    freqs = np.fft.rfftfreq(n, 1.0 / SR)
    gain = np.ones_like(freqs)
    if lo is not None:
        gain *= 1.0 / np.sqrt(1.0 + (lo / np.maximum(freqs, 1e-6)) ** (2 * order))
    if hi is not None:
        gain *= 1.0 / np.sqrt(1.0 + (freqs / hi) ** (2 * order))
    return np.fft.irfft(spec * gain, n)


def fade_edges(x, ms=8):
    n = int(SR * ms / 1000.0)
    if n <= 0 or len(x) < 2 * n:
        return x
    out = x.copy()
    ramp = np.linspace(0.0, 1.0, n)
    if out.ndim == 2:
        ramp = ramp[:, None]
    out[:n] *= ramp
    out[-n:] *= ramp[::-1]
    return out


def stereoize(mono, rng, spread=0.12):
    n = len(mono)
    shift = int(SR * 0.007)
    delayed = np.zeros(n)
    if shift < n:
        delayed[shift:] = mono[:-shift]
    left = mono + spread * delayed
    right = mono - spread * delayed
    return np.stack([left, right], axis=1)


def norm_rms(x, target_rms, max_peak=0.9):
    rms = float(np.sqrt(np.mean(x ** 2)))
    if rms < 1e-9:
        return x
    x = x * (target_rms / rms)
    peak = float(np.max(np.abs(x)))
    if peak > max_peak:
        x = x * (max_peak / peak)
    return x


# --- Sons : pas sur pierre ---
def make_step(idx, rng):
    dur = [0.30, 0.34, 0.27, 0.38][idx]
    n = int(SR * dur)
    t = np.arange(n) / SR
    # impact grave court
    f0 = [68, 62, 75, 58][idx]
    f = f0 + (f0 * 0.8) * np.exp(-t * 28.0)
    phase = 2.0 * np.pi * np.cumsum(f) / SR
    thud = np.sin(phase) * np.exp(-t * 17.0)
    # grain de pierre / gravier
    grit = fft_filter(smooth_noise(n, rng), lo=180 + idx * 25, hi=1100 + idx * 130, order=2)
    grit *= np.exp(-t * 32.0)
    # petit clic sec
    click = fft_filter(smooth_noise(n, rng), lo=1300, hi=3800, order=2) * np.exp(-t * 75.0)
    mono = 0.62 * thud + 0.55 * grit + 0.20 * click
    mono = fade_edges(mono, 4)
    # petite réflexion de grotte
    echo = np.zeros(n)
    d1 = int(SR * (0.055 + 0.008 * idx))
    d2 = int(SR * (0.12 + 0.012 * idx))
    if d1 < n:
        echo[d1:] += 0.22 * fft_filter(mono, hi=900, order=2)[: n - d1]
    if d2 < n:
        echo[d2:] += 0.10 * fft_filter(mono, hi=600, order=2)[: n - d2]
    mono = mono + echo
    st = stereoize(mono, rng, 0.10)
    st = norm_rms(st, 0.055, 0.78)
    return fade_edges(st, 6)


# --- Souffles ---
def make_breath(name, dur, cutoff, air, rng):
    n = int(SR * dur)
    t = np.arange(n) / SR
    base = fft_filter(smooth_noise(n, rng), lo=25, hi=cutoff, order=2)
    whisper = fft_filter(smooth_noise(n, rng), lo=cutoff * 2.0, hi=air, order=2)
    # enveloppe de souffle lent (inspire/expire)
    x = t / dur
    env = np.sin(np.pi * np.clip(x, 0.0, 1.0)) ** 1.8
    env *= 0.72 + 0.28 * np.sin(2.0 * np.pi * x * 1.6 + 0.5)
    # léger battement grave
    pulse = 0.25 * np.sin(2.0 * np.pi * (38.0 + 4.0 * np.sin(x * 3.0)) * t)
    mono = env * (base + 0.35 * whisper) + 0.18 * env * pulse
    st = np.stack([
        mono + 0.22 * env * fft_filter(smooth_noise(n, rng), lo=40, hi=cutoff * 1.2, order=2),
        mono + 0.22 * env * fft_filter(smooth_noise(n, rng), lo=40, hi=cutoff * 1.2, order=2),
    ], axis=1)
    st = norm_rms(st, 0.034, 0.52)
    return fade_edges(st, 30)


# --- Grognements / grondements de grotte ---
def make_cave_groan(idx, rng):
    dur = [2.1, 2.7][idx]
    n = int(SR * dur)
    t = np.arange(n) / SR
    x = t / dur
    env = np.sin(np.pi * x) ** 1.6
    # drone grave légèrement instable
    drift = 1.0 + 0.035 * np.sin(2.0 * np.pi * 0.35 * t + idx)
    drone = np.zeros(n)
    for f, a in [(34.0, 1.0), (41.0, 0.65), (53.0, 0.35), (67.0, 0.18)]:
        f_t = (f + idx * 2.0) * drift
        drone += a * np.sin(2.0 * np.pi * np.cumsum(f_t) / SR)
    rumble = fft_filter(smooth_noise(n, rng), lo=18, hi=145 + idx * 35, order=2)
    scrape = fft_filter(smooth_noise(n, rng), lo=220, hi=520, order=2)
    scrape_env = np.clip(np.sin(2.0 * np.pi * (0.45 + 0.1 * idx) * t) + 0.2, 0.0, 1.0)
    mono = env * (0.50 * drone / 2.2 + 0.85 * rumble + 0.13 * scrape * scrape_env)
    # craquèlements de roche discrets sur la variante 2
    if idx == 1:
        for _ in range(5):
            at = int(SR * rng.uniform(0.25, dur - 0.35))
            ln = int(SR * rng.uniform(0.018, 0.04))
            burst = fft_filter(smooth_noise(ln, rng), lo=500, hi=2200, order=2)
            burst *= np.exp(-np.arange(ln) / SR * 80.0) * rng.uniform(0.08, 0.18)
            mono[at:at + ln] += burst
    st = stereoize(mono, rng, 0.16)
    st = norm_rms(st, 0.042, 0.55)
    return fade_edges(st, 35)


# --- Goutte d'eau avec écho ---
def make_drip_echo(rng):
    dur = 1.35
    n = int(SR * dur)
    out = np.zeros(n)
    # goutte principale + échos espacés
    for k, (offset, gain, cutoff) in enumerate([(0.02, 1.0, 5200.0), (0.19, 0.38, 3200.0),
                                                 (0.40, 0.20, 2100.0), (0.70, 0.10, 1500.0)]):
        start = int(SR * offset)
        ln = int(SR * 0.11)
        tt = np.arange(ln) / SR
        f = 780.0 + 480.0 * np.exp(-tt * 55.0) + (k * 25.0)
        chirp = np.sin(2.0 * np.pi * np.cumsum(f) / SR) * np.exp(-tt * 42.0)
        click = fft_filter(smooth_noise(ln, rng), lo=900, hi=cutoff, order=2) * np.exp(-tt * 90.0) * 0.25
        grain = fft_filter(chirp + click, hi=cutoff, order=2) * gain
        end = min(n, start + ln)
        out[start:end] += grain[:end - start]
    mono = fade_edges(out, 6)
    st = stereoize(mono, rng, 0.20)
    st = norm_rms(st, 0.045, 0.72)
    return fade_edges(st, 12)


# --- Cailloux qui roulent ---
def make_pebble_trickle(rng):
    dur = 1.55
    n = int(SR * dur)
    left = np.zeros(n)
    right = np.zeros(n)
    count = 24
    for i in range(count):
        # densité plus forte au début puis ralentit
        at = int(SR * (0.02 + 1.05 * (rng.random() ** 1.8)))
        ln = int(SR * rng.uniform(0.012, 0.035))
        if at + ln >= n:
            continue
        tt = np.arange(ln) / SR
        lo = rng.uniform(650, 1200)
        hi = rng.uniform(2200, 4600)
        grain = fft_filter(smooth_noise(ln, rng), lo=lo, hi=hi, order=2)
        grain *= np.exp(-tt * rng.uniform(55, 95)) * rng.uniform(0.25, 0.8) * (1.0 - at / (SR * 1.25 * 1.0)) ** 0.4
        pan = rng.uniform(0.25, 0.75)
        left[at:at + ln] += grain * np.sqrt(1.0 - pan)
        right[at:at + ln] += grain * np.sqrt(pan)
    # petit roulement grave très discret
    t = np.arange(n) / SR
    rumble = fft_filter(smooth_noise(n, rng), hi=110, order=2) * np.exp(-t * 2.2) * 0.25
    left += rumble
    right += rumble
    st = np.stack([fade_edges(left, 8), fade_edges(right, 8)], axis=1)
    st = norm_rms(st, 0.040, 0.68)
    return fade_edges(st, 12)


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    rng = np.random.default_rng(20261222)
    print("Génération des sons d'ambiance :")
    for i in range(4):
        write_ogg(f"step_stone_{i + 1}.ogg", make_step(i, rng))
    write_ogg("breath_low.ogg", make_breath("breath_low", 2.3, 170.0, 520.0, rng))
    write_ogg("breath_soft.ogg", make_breath("breath_soft", 1.6, 260.0, 900.0, rng))
    write_ogg("cave_groan_1.ogg", make_cave_groan(0, rng))
    write_ogg("cave_groan_2.ogg", make_cave_groan(1, rng))
    write_ogg("drip_echo.ogg", make_drip_echo(rng))
    write_ogg("pebble_trickle.ogg", make_pebble_trickle(rng))


if __name__ == "__main__":
    main()
