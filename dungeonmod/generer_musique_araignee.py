#!/usr/bin/env python3
"""Génère les trois paliers orchestraux de la valse de l'Araignée de l'Intendant.

La mélodie est la même que celle jouée par le piano en jeu (`AraigneePiano.java`,
16 mesures à 3/4 en ré mineur) :
  - `boss_araignee_1.ogg` : piano seul, violoncelle et lointaine boîte à musique
    (76 BPM) — mélancolie, deuil, souvenir ;
  - `boss_araignee_2.ogg` : cordes en ostinato, chœur et timbales discrètes
    s'ajoutent (84 BPM) — le combat s'installe ;
  - `boss_araignee_3.ogg` : orchestre complet, cors, chœur, cordes en doubles
    croches, timbales et cymbales (96 BPM) — la valse devient épique.

Synthèse additive procédurale (piano, cordes, chœur, cuivres, percussions),
réverbération par convolution, encodage OGG via libsndfile.

Usage : python3 generer_musique_araignee.py [--score]
"""
import ctypes
import math
import os
import sys

import numpy as np

SR = 44100
OUT_DIR = os.path.join("src", "main", "resources", "assets", "dungeonmod", "sounds", "music")

# ---------------------------------------------------------------------------
# Partition (identique à AraigneePiano.java)
# ---------------------------------------------------------------------------

NOTE = {
    "C2": 36, "D2": 38, "F2": 41, "G2": 43, "A2": 45, "Bb2": 46, "C3": 48,
    "D3": 50, "E3": 52, "F3": 53, "G3": 55, "A3": 57, "Bb3": 58, "C4": 60,
    "C#4": 61, "D4": 62, "E4": 64, "F4": 65, "G4": 67, "A4": 69, "Bb4": 70,
    "C5": 72, "C#5": 73, "D5": 74, "E5": 76, "F5": 77, "G5": 79, "A5": 81, "Bb5": 82,
}

# (temps en noires depuis le début, durée en noires, note)
MELODY = [
    # 1 Dm
    (0, 1, "F4"), (1, 1, "A4"), (2, 1, "D5"),
    # 2 Dm
    (3, 1.5, "C5"), (4.5, 0.5, "Bb4"), (5, 1, "A4"),
    # 3 Bb
    (6, 1, "Bb4"), (7, 1, "D5"), (8, 1, "F5"),
    # 4 Gm
    (9, 1, "E5"), (10, 1, "D5"), (11, 1, "Bb4"),
    # 5 Dm
    (12, 1.5, "A4"), (13.5, 0.5, "G4"), (14, 1, "F4"),
    # 6 A7
    (15, 1, "E4"), (16, 1, "G4"), (17, 1, "C#5"),
    # 7 Dm
    (18, 2, "D5"), (20, 1, "A4"),
    # 8 Dm
    (21, 1, "F4"), (22, 1, "E4"), (23, 1, "D4"),
    # 9 Bb
    (24, 1.5, "D5"), (25.5, 0.5, "C5"), (26, 1, "Bb4"),
    # 10 F
    (27, 1, "A4"), (28, 1, "C5"), (29, 1, "F5"),
    # 11 Gm
    (30, 1, "G4"), (31, 1, "Bb4"), (32, 1, "D5"),
    # 12 Dm
    (33, 1, "C5"), (34, 1, "A4"), (35, 1, "F4"),
    # 13 Bb
    (36, 1, "Bb4"), (37, 1, "D5"), (38, 1, "F5"),
    # 14 Gm
    (39, 1, "E5"), (40, 1, "D5"), (41, 1, "Bb4"),
    # 15 A7
    (42, 1, "A4"), (43, 1, "C#5"), (44, 1, "E5"),
    # 16 Dm
    (45, 2.5, "D5"),
]

BAR_CHORDS = [
    "Dm", "Dm", "Bb", "Gm", "Dm", "A7", "Dm", "Dm",
    "Bb", "F", "Gm", "Dm", "Bb", "Gm", "A7", "Dm",
]

# Gammes d'accords (du grave à l'aigu) : basse piano, voicing, arpèges, cordes.
POOLS = {
    "Dm": [50, 57, 62, 65, 69, 74, 77, 81],
    "Bb": [46, 58, 62, 65, 70, 74, 77, 82],
    "Gm": [43, 55, 58, 62, 67, 70, 74, 79],
    "A7": [45, 52, 57, 61, 64, 69, 73, 76],
    "F":  [41, 53, 57, 60, 65, 69, 72, 77],
}
BASS_PIANO = {"Dm": 50, "Bb": 46, "Gm": 43, "A7": 45, "F": 41}
BASS_STRINGS = {"Dm": 38, "Bb": 34, "Gm": 31, "A7": 33, "F": 29}

# ---------------------------------------------------------------------------
# Outils audio
# ---------------------------------------------------------------------------

def midi_hz(m):
    return 440.0 * 2.0 ** ((m - 69) / 12.0)


def pan_gains(pan):
    pan = max(-1.0, min(1.0, pan))
    # Loi de puissance constante, gain total ~1
    return math.cos((pan + 1.0) * math.pi / 4.0), math.sin((pan + 1.0) * math.pi / 4.0)


def add_mono(buf, start_s, wave, gain=1.0, pan=0.0):
    if wave is None or len(wave) == 0:
        return
    i0 = int(round(start_s * SR))
    if i0 >= len(buf):
        return
    if i0 < 0:
        wave = wave[-i0:]
        i0 = 0
    seg = wave[: len(buf) - i0]
    gl, gr = pan_gains(pan)
    buf[i0:i0 + len(seg), 0] += seg * gain * gl
    buf[i0:i0 + len(seg), 1] += seg * gain * gr


def add_stereo(buf, start_s, wave, gain=1.0):
    if wave is None or len(wave) == 0:
        return
    i0 = int(round(start_s * SR))
    if i0 >= len(buf):
        return
    seg = wave[: len(buf) - i0]
    buf[i0:i0 + len(seg)] += seg * gain


_CACHE = {}


def _cached(key, fn):
    v = _CACHE.get(key)
    if v is None:
        v = fn()
        _CACHE[key] = v
    return v


def fade_env(n, attack_s, release_s):
    env = np.ones(n, dtype=np.float64)
    a = min(n, int(attack_s * SR))
    r = min(n, int(release_s * SR))
    if a > 1:
        env[:a] *= 0.5 - 0.5 * np.cos(np.linspace(0, math.pi, a))
    if r > 1:
        env[-r:] *= 0.5 + 0.5 * np.cos(np.linspace(0, math.pi, r))
    return env


def fft_filter(x, lo=None, hi=None, order=3):
    n = len(x)
    spec = np.fft.rfft(x)
    freqs = np.fft.rfftfreq(n, 1.0 / SR)
    gain = np.ones_like(freqs)
    if lo is not None:
        gain *= 1.0 / np.sqrt(1.0 + (lo / np.maximum(freqs, 1e-6)) ** (2 * order))
    if hi is not None:
        gain *= 1.0 / np.sqrt(1.0 + (freqs / hi) ** (2 * order))
    return np.fft.irfft(spec * gain, n)


# ---------------------------------------------------------------------------
# Instruments
# ---------------------------------------------------------------------------

def piano_note(midi, dur_s, vel=0.8, soft=False, bright=1.0, pedal=0.55):
    key = ("piano", round(midi, 2), round(dur_s, 3), round(vel, 2), soft, round(bright, 2), pedal)
    def make():
        f0 = midi_hz(midi)
        ring = min(6.0, dur_s + 1.4 + pedal)
        n = int(SR * ring)
        t = np.arange(n) / SR
        out = np.zeros(n)
        rng = np.random.default_rng(int(midi * 977 + dur_s * 131 + vel * 1000))
        base_decay = 1.9 if soft else 1.45
        n_part = 14 if bright >= 1.0 else 10
        for k in range(1, n_part + 1):
            fk = f0 * k * (1.0 + 0.00033 * k * k)
            if fk > SR * 0.43:
                break
            amp = (bright ** (0.25 * (k - 1))) / (k ** 1.5)
            if k % 2 == 0 and soft:
                amp *= 0.62
            if k in (7, 9, 11):
                amp *= 0.7
            decay = base_decay * (1.0 + 0.36 * k)
            env = np.exp(-t * decay)
            # 3 cordes légèrement désaccordées : battements riches
            beat = 0.22 + 0.05 * k
            tone = (0.70 * np.sin(2 * np.pi * fk * t)
                    + 0.38 * np.sin(2 * np.pi * (fk + beat) * t + 0.7)
                    + 0.22 * np.sin(2 * np.pi * (fk - 0.7 * beat) * t + 1.3))
            out += amp * vel * env * tone
        # marteau : bruit filtré très court
        if not soft:
            hn = int(SR * 0.016)
            noise = rng.standard_normal(hn)
            noise = np.convolve(noise, np.ones(3) / 3.0, mode="same")
            out[:hn] += 0.5 * vel * noise * np.exp(-np.arange(hn) / (SR * 0.0032))
        # attaque douce (piano à queue) et étouffement après la durée tenue
        atk = min(n, int(SR * 0.005))
        out[:atk] *= np.linspace(0.0, 1.0, atk)
        hold = max(0.12, dur_s)
        rel_start = int(SR * hold)
        if rel_start < n:
            rel_len = n - rel_start
            out[rel_start:] *= np.exp(-np.linspace(0, 5.5, rel_len)) * (1.0 - np.linspace(0, 1, rel_len) ** 2.5)
        tail = min(n, int(SR * 0.12))
        out[-tail:] *= np.linspace(1.0, 0.0, tail)
        return out
    return _cached(key, make)


def string_note(midi, dur_s, vel=0.6, attack=0.12, release=0.35, bright=0.5, vib=0.004, spic=False,
                spread=0.0):
    """Note d'archet : ensemble de 3 voix désaccordées, harmoniques filtrées."""
    key = ("str", round(midi, 2), round(dur_s, 3), round(vel, 2), attack, release, bright, vib, spic, spread)
    def make():
        f0 = midi_hz(midi)
        rel = release if not spic else 0.12
        total = dur_s + rel
        n = int(SR * max(0.08, total))
        t = np.arange(n) / SR
        out = np.zeros(n)
        # enveloppe : attaque douce (ou coup d'archet), léger swell, relâchement
        env = np.ones(n)
        a = min(n, int(SR * (0.014 if spic else attack)))
        if a > 1:
            env[:a] *= np.linspace(0.0, 1.0, a) ** (0.6 if spic else 2.0)
        if not spic:
            env *= 0.82 + 0.18 * np.sin(np.linspace(0, math.pi, n)) ** 0.8
        r = min(n, int(SR * rel))
        if r > 1:
            env[-r:] *= np.linspace(1.0, 0.0, r) ** 1.6
        if spic:
            env *= np.exp(-t * 7.5)
        rng = np.random.default_rng(int(midi * 733 + vel * 100 + dur_s * 97))
        voices = [(-0.0016, 0.42, -0.35), (0.0, 0.5, 0.0), (0.0018, 0.42, 0.35)]
        for detune, vg, vpan in voices:
            fv = f0 * (1.0 + detune + spread * vpan * 0.004)
            ph = rng.random() * 2 * math.pi
            phase = 2 * math.pi * fv * t + ph
            if vib > 0:
                phase += (vib * fv / 5.1) * np.sin(2 * math.pi * 5.1 * t + rng.random() * 6.28)
            # synthèse additive d'une dent de scie adoucie
            k_max = min(18, int((SR * 0.42) / fv))
            roll = 0.42 + 0.55 * bright
            v = np.zeros(n)
            for k in range(1, k_max + 1):
                amp = (1.0 / k) * math.exp(-k / (2.0 + 9.0 * roll))
                if k % 2 == 0:
                    amp *= 0.82
                v += amp * np.sin(k * phase + rng.random() * 0.6)
            out += v * vg
        out *= env * vel
        # souffle d'archet
        breath = fft_filter(rng.standard_normal(n), lo=700, hi=3500, order=2) * 0.03 * vel
        out += breath * env
        # léger éclat de saturation chaude
        out = np.tanh(out * 1.4) / 1.4
        return out
    return _cached(key, make)


def choir_note(midi, dur_s, vel=0.5, vowel="ah", attack=0.35, release=0.5):
    """Voix « ah / oh » : harmoniques modelées par des formants."""
    key = ("choir", round(midi, 2), round(dur_s, 3), round(vel, 2), vowel, attack, release)
    def make():
        f0 = midi_hz(midi)
        n = int(SR * (dur_s + attack + release))
        t = np.arange(n) / SR
        rng = np.random.default_rng(int(midi * 419 + vel * 993))
        formants = {"ah": [(700, 110, 0.9), (1220, 130, 0.7), (2600, 190, 0.35)],
                    "oh": [(430, 90, 0.9), (820, 110, 0.6), (2500, 200, 0.22)]}[vowel]
        v = np.zeros(n)
        phase = 2 * np.pi * f0 * t + rng.random() * 6.28
        phase += (0.004 * f0 / 5.0) * np.sin(2 * np.pi * 5.0 * t + rng.random() * 6.28)
        for k in range(1, 30):
            fk = f0 * k
            if fk > SR * 0.42:
                break
            # poids du formant le plus proche
            w = 0.0
            for fc, bw, g in formants:
                w += g * math.exp(-0.5 * ((fk - fc) / bw) ** 2)
            amp = (w + 0.03) / (k ** 0.8)
            v += amp * np.sin(k * phase + rng.random() * 0.5)
        v += fft_filter(rng.standard_normal(n), lo=300, hi=2200, order=2) * 0.05
        env = fade_env(n, attack, release)
        env *= 0.85 + 0.15 * np.sin(np.linspace(0, math.pi, n)) ** 0.7
        v = np.tanh(v * 1.1) * env * vel
        return v
    return _cached(key, make)


def brass_note(midi, dur_s, vel=0.7, bright=0.75):
    key = ("brass", round(midi, 2), round(dur_s, 3), round(vel, 2), round(bright, 2))
    def make():
        f0 = midi_hz(midi)
        n = int(SR * (dur_s + 0.35))
        t = np.arange(n) / SR
        rng = np.random.default_rng(int(midi * 811 + dur_s * 100))
        # léger glissando d'attaque
        pitch = f0 * (1.0 - 0.012 * np.exp(-t * 28.0))
        phase = 2 * np.pi * np.cumsum(pitch) / SR
        phase += (0.0025 * f0 / 5.2) * np.sin(2 * np.pi * 5.2 * t)
        v = np.zeros(n)
        opening = 1.0 - np.exp(-t * 7.0)  # plus ça ouvre, plus le timbre brille
        for k in range(1, 14):
            fk = f0 * k
            if fk > SR * 0.42:
                break
            base_amp = 1.0 / (k ** 1.3)
            high_boost = (1.0 + 0.6 * bright * (k - 1) * opening)
            amp = base_amp * np.minimum(high_boost, 2.8)
            v += amp * np.sin(k * phase + 0.3 * k)
        env = fade_env(n, 0.07, 0.28)
        env *= 0.82 + 0.18 * opening
        return np.tanh(v * env * vel * 1.2) / 1.2
    return _cached(key, make)


def harp_note(midi, dur_s, vel=0.4):
    key = ("harp", round(midi, 2), round(dur_s, 3), round(vel, 2))
    def make():
        f0 = midi_hz(midi)
        n = int(SR * (dur_s + 1.2))
        t = np.arange(n) / SR
        out = np.zeros(n)
        for ratio, amp, dec in [(1.0, 1.0, 2.2), (2.0, 0.32, 3.2), (3.0, 0.14, 4.2), (4.2, 0.06, 6.0)]:
            fk = f0 * ratio
            if fk > SR * 0.42:
                break
            out += amp * np.exp(-t * dec) * np.sin(2 * np.pi * fk * t)
        out[: int(SR * 0.004)] *= np.linspace(0, 1, int(SR * 0.004))
        rel = int(SR * dur_s)
        if rel < n:
            out[rel:] *= np.exp(-np.linspace(0, 5, n - rel))
        return out * vel
    return _cached(key, make)


def musicbox_note(midi, vel=0.3):
    key = ("mbox", round(midi, 2), round(vel, 2))
    def make():
        f0 = midi_hz(midi)
        n = int(SR * 2.2)
        t = np.arange(n) / SR
        out = np.zeros(n)
        for ratio, amp, dec in [(1.0, 1.0, 3.0), (2.76, 0.35, 4.8), (5.4, 0.16, 7.5), (8.9, 0.06, 11.0)]:
            fk = f0 * ratio
            if fk > SR * 0.42:
                break
            out += amp * np.exp(-t * dec) * np.sin(2 * np.pi * fk * t + 0.2)
        out[: int(SR * 0.002)] *= np.linspace(0, 1, int(SR * 0.002))
        tail = int(SR * 0.4)
        out[-tail:] *= np.linspace(1, 0, tail)
        return out * vel
    return _cached(key, make)


def timpani_hit(midi=38, vel=0.6):
    key = ("timp", midi, round(vel, 2))
    def make():
        f0 = midi_hz(midi)
        n = int(SR * 1.8)
        t = np.arange(n) / SR
        f = f0 * (1.0 + 0.28 * np.exp(-t * 28.0))
        phase = 2 * np.pi * np.cumsum(f) / SR
        rng = np.random.default_rng(seed=midi * 31 + int(vel * 1000))
        body = np.sin(phase) * np.exp(-t * 2.6) + 0.35 * np.sin(1.5 * phase) * np.exp(-t * 4.5)
        thump = fft_filter(rng.standard_normal(n), lo=45, hi=240, order=2) * np.exp(-t * 22.0) * 0.8
        out = (body + thump) * vel
        out[: int(SR * 0.003)] *= np.linspace(0, 1, int(SR * 0.003))
        return out
    return _cached(key, make)


def cymbal_swell(dur_s, vel=0.4):
    key = ("cym", round(dur_s, 2), round(vel, 2))
    def make():
        n = int(SR * dur_s)
        rng = np.random.default_rng(seed=int(dur_s * 1000) + int(vel * 100))
        noise = fft_filter(rng.standard_normal(n), lo=1800, hi=9000, order=2)
        env = np.linspace(0.0, 1.0, n) ** 2.6
        tail = int(n * 0.18)
        env[-tail:] *= np.linspace(1.0, 0.0, tail) ** 1.5
        return noise * env * vel
    return _cached(key, make)


def crash(vel=0.5):
    key = ("crash", round(vel, 2))
    def make():
        n = int(SR * 2.2)
        rng = np.random.default_rng(seed=991 + int(vel * 100))
        noise = fft_filter(rng.standard_normal(n), lo=2500, hi=11000, order=2)
        env = np.exp(-np.linspace(0, 7.0, n))
        env[: int(SR * 0.004)] *= np.linspace(0, 1, int(SR * 0.004))
        return noise * env * vel
    return _cached(key, make)


def reverb(stereo, wet=0.22, decay_s=1.6):
    n_out = len(stereo)
    out = stereo.copy()
    rng = np.random.default_rng(seed=4242)
    ir_n = int(SR * decay_s)
    t = np.arange(ir_n) / SR
    env = np.exp(-t * (4.5 / decay_s))
    for ch in range(2):
        ir = rng.standard_normal(ir_n) * env
        ir = fft_filter(ir, lo=160, hi=5200, order=2)
        ir[: int(SR * 0.012)] *= np.linspace(0, 1, int(SR * 0.012))
        ir /= np.sqrt(np.sum(ir ** 2)) + 1e-9
        sig = stereo[:, ch]
        size = 1 << (n_out + ir_n - 1).bit_length()
        conv = np.fft.irfft(np.fft.rfft(sig, size) * np.fft.rfft(ir, size), size)[:n_out]
        out[:, ch] += wet * conv
    return out


# ---------------------------------------------------------------------------
# Rendus par palier
# ---------------------------------------------------------------------------

STAGES = {
    1: {"file": "boss_araignee_1.ogg", "stem": "Souvenir (piano, violoncelle, boîte à musique)"},
    2: {"file": "boss_araignee_2.ogg", "stem": "Traque (cordes, chœur, harpe, timbales douces)"},
    3: {"file": "boss_araignee_3.ogg", "stem": "Colère (violons aigus, cuivres, chœur, percussions)"},
}
BPM = 80.0
BEAT = 60.0 / BPM
LOOP_BEATS = 48.0
TAIL_S = 3.6


def _loop_fold(buf, loop_n):
    """Replie la queue (réverbérations, notes tenues) sur le début : la boucle
    est mathématiquement sans couture et sans temps mort."""
    out = buf[:loop_n].copy()
    tail = buf[loop_n:]
    pos = 0
    while pos < len(tail):
        m = min(loop_n, len(tail) - pos)
        out[:m] += tail[pos:pos + m]
        pos += m
    return out


def _normalize(buf, peak_target):
    peak = float(np.max(np.abs(buf)))
    if peak > 1e-9:
        buf = buf * (peak_target / peak)
    return buf


def render_stage(stage):
    """Rend une couche additive de la valse. Les 3 couches partagent exactement
    la même grille rythmique et la même durée de boucle (36 s à 80 BPM) : elles
    se superposent en temps réel dans le client et s'ajoutent sans décalage."""
    beat = BEAT
    eighth = beat / 2.0
    sixteenth = beat / 4.0
    loop_n = int(round(LOOP_BEATS * beat * SR))
    n = loop_n + int(TAIL_S * SR)
    buf = np.zeros((n, 2), dtype=np.float64)

    if stage == 1:
        # ---------------- Couche 1 : le deuil, piano seul et cordes basses ----------------
        for b, d, name in MELODY:
            m = NOTE[name]
            dur_s = d * beat
            pan = -0.10 + 0.20 * ((m - 65) / 14.0)
            add_mono(buf, b * beat, piano_note(m, dur_s, vel=0.86, soft=True, bright=1.0, pedal=0.6),
                     gain=0.64, pan=pan)
            # écho lointain de boîte à musique, une octave au-dessus, sur les temps forts
            if abs(b % 3) < 1e-6 or (b % 6 == 4.5):
                add_mono(buf, (b + 0.02) * beat, musicbox_note(m + 12, vel=0.18),
                         gain=0.10, pan=0.36)
        for bar, chord in enumerate(BAR_CHORDS):
            pool = POOLS[chord]
            t0 = bar * 3.0 * beat
            # main gauche : fondamentale tenue + arpège brisé très doux
            add_mono(buf, t0, piano_note(BASS_PIANO[chord], 2.7 * beat, vel=0.55, soft=True,
                                         bright=0.9, pedal=0.45), gain=0.46, pan=-0.27)
            pattern = [2, 3, 4, 5, 4, 3]
            for i, idx in enumerate(pattern):
                add_mono(buf, t0 + i * eighth + 0.004,
                         piano_note(pool[idx], 0.88 * eighth, vel=0.29, soft=True,
                                    bright=0.82, pedal=0.22),
                         gain=0.40, pan=-0.18 + 0.05 * i)
            # violoncelle solitaire qui tient la fondamentale
            add_mono(buf, t0 - 0.04, string_note(BASS_STRINGS[chord], 3.0 * beat, vel=0.46,
                                                 attack=0.42, release=0.55, bright=0.3, vib=0.004),
                     gain=0.26, pan=-0.06)
            # nappe de cordes très discrète (quinte + tierce)
            for j, m in enumerate((pool[1], pool[2], pool[3])):
                add_mono(buf, t0 - 0.05, string_note(m, 3.0 * beat, vel=0.34, attack=0.55,
                                                     release=0.55, bright=0.30, vib=0.004, spread=0.5),
                         gain=0.095 * (0.9 if j == 0 else 0.75), pan=-0.32 + 0.25 * j)
            # violon solo qui répond en fin de phrase
            if bar in (3, 7, 11, 15):
                add_mono(buf, t0 + beat, string_note(pool[4], 1.8 * beat, vel=0.36, attack=0.2,
                                                     release=0.45, bright=0.55, vib=0.0075),
                         gain=0.22, pan=0.28)
            # contretemps de violoncelle expressif
            if bar in (1, 5, 9, 13):
                add_mono(buf, t0 + 1.0 * beat, string_note(pool[2], 1.6 * beat, vel=0.34,
                                                           attack=0.28, release=0.45, bright=0.4,
                                                           vib=0.005), gain=0.16, pan=-0.2)
        buf = reverb(buf, wet=0.27, decay_s=2.0)

    elif stage == 2:
        # ---------------- Couche 2 : la traque (s'ajoute à la couche 1) ----------------
        # violoncelle qui double la mélodie une octave en dessous
        for b, d, name in MELODY:
            m = NOTE[name]
            add_mono(buf, (b + 0.008) * beat,
                     string_note(m - 12, max(0.2, d * beat * 0.95), vel=0.42, attack=0.13,
                                 release=0.32, bright=0.42, vib=0.005),
                     gain=0.28, pan=-0.18)
        for bar, chord in enumerate(BAR_CHORDS):
            pool = POOLS[chord]
            t0 = bar * 3.0 * beat
            # ostinato de cordes graves en croches, accents vivants
            for i in range(6):
                idx = [0, 2, 3, 2, 4, 2][i]
                m = pool[idx] - 12 if idx < 4 else pool[idx - 3]
                accent = 1.35 if i in (0, 3) else 1.0
                add_mono(buf, t0 + i * eighth,
                         string_note(m, 0.42 * eighth, vel=0.42 * accent, attack=0.014,
                                     release=0.09, bright=0.62, vib=0.0018, spic=True),
                         gain=0.32, pan=-0.32 if i % 2 == 0 else -0.06)
            # chœur « oh » tenu : une voix par note de l'accord
            for j, m in enumerate((pool[2], pool[3], pool[4])):
                add_mono(buf, t0, choir_note(m, 3.0 * beat, vel=0.48, vowel="oh",
                                             attack=0.35, release=0.45),
                         gain=0.16 * (0.9 if j == 0 else 0.75), pan=-0.28 + 0.26 * j)
            # alto / violoncelle : ligne intérieure qui respire
            add_mono(buf, t0, string_note(pool[2], 3.0 * beat, vel=0.40, attack=0.22, release=0.4,
                                          bright=0.45, vib=0.0045), gain=0.12, pan=-0.22)
            add_mono(buf, t0 + 1.4 * beat, string_note(pool[3], 1.4 * beat, vel=0.36, attack=0.18,
                                                       release=0.35, bright=0.5, vib=0.005),
                     gain=0.11, pan=0.18)
            # harpe : arpèges cristallins en doubles croches (moitié des temps)
            for i in range(0, 12, 2):
                m = pool[[2, 3, 4, 5, 4, 3][(i // 2) % 6]] + 12
                add_mono(buf, t0 + i * sixteenth,
                         harp_note(m, 0.7 * sixteenth, vel=0.22), gain=0.20,
                         pan=0.25 if (i // 2) % 2 == 0 else 0.05)
            # timbale douce toutes les deux mesures + cymbale qui monte
            if bar % 2 == 0:
                add_mono(buf, t0, timpani_hit(BASS_STRINGS[chord], vel=0.34), gain=0.34, pan=0.0)
            if bar % 2 == 1:
                add_mono(buf, t0 + 2 * beat, timpani_hit(BASS_STRINGS[chord], vel=0.24),
                         gain=0.26, pan=0.05)
            if bar in (7, 15):
                add_mono(buf, t0 + 1.3 * beat, cymbal_swell(1.7 * beat, vel=0.28), gain=0.22, pan=0.25)
        buf = reverb(buf, wet=0.21, decay_s=1.8)

    else:
        # ---------------- Couche 3 : la colère (s'ajoute aux couches 1 et 2) ----------------
        # violons aigus : la mélodie une octave au-dessus, vibrato large
        for b, d, name in MELODY:
            m = NOTE[name]
            dur_s = max(0.18, d * beat * 0.94)
            add_mono(buf, (b + 0.012) * beat,
                     string_note(m + 12, dur_s, vel=0.42, attack=0.075, release=0.3,
                                 bright=0.72, vib=0.0065, spread=0.4),
                     gain=0.36, pan=0.24)
            if d >= 1.4:
                add_mono(buf, (b + 0.03) * beat,
                         string_note(m + 19, dur_s * 0.9, vel=0.24, attack=0.12, release=0.35,
                                     bright=0.65, vib=0.0075), gain=0.16, pan=0.38)
        for bar, chord in enumerate(BAR_CHORDS):
            pool = POOLS[chord]
            t0 = bar * 3.0 * beat
            dur = 3.0 * beat
            # moteur de cordes en doubles croches : spiccato rapide et régulier
            ost = [0, 2, 3, 4, 2, 3, 4, 5, 3, 4, 5, 4]
            for i, idx in enumerate(ost):
                m = pool[idx] - 12 if idx < 5 else pool[idx - 5]
                accent = 1.35 if i in (0, 3, 6, 9) else 1.0
                add_mono(buf, t0 + i * sixteenth,
                         string_note(m, 0.5 * sixteenth, vel=0.42 * accent, attack=0.012,
                                     release=0.065, bright=0.72, vib=0.0015, spic=True),
                         gain=0.36, pan=-0.36 + 0.72 * (i / 11.0))
            # contrebasses sur chaque temps
            for b in range(3):
                add_mono(buf, t0 + b * beat,
                         string_note(BASS_STRINGS[chord], 0.5 * beat, vel=0.46, attack=0.02,
                                     release=0.12, bright=0.35, vib=0.002, spic=True),
                         gain=0.32, pan=-0.04)
            # cors : accords tenus sur les temps forts
            for b in (0, 2):
                for j, m in enumerate((pool[2], pool[3], pool[0] + 12)):
                    add_mono(buf, t0 + b * beat, brass_note(m, beat * 1.12, vel=0.40, bright=0.7),
                             gain=0.24, pan=-0.24 + 0.24 * j)
            # trompette / cor grave : longue note de pédale à mi-mesure
            if bar % 2 == 1:
                add_mono(buf, t0 + 1.5 * beat, brass_note(pool[0], beat * 1.4, vel=0.34, bright=0.55),
                         gain=0.22, pan=0.30)
            # chœur « ah » triomphant
            for j, m in enumerate((pool[2], pool[3], pool[4], pool[4] + 12)):
                add_mono(buf, t0, choir_note(m, dur, vel=0.54, vowel="ah",
                                             attack=0.25, release=0.4),
                         gain=0.17 * (0.9 if j < 3 else 0.65), pan=-0.3 + 0.22 * j)
            # violons aigus : tenue harmonique au-dessus de l'orchestre
            add_mono(buf, t0 - 0.03, string_note(pool[5] + 12, dur, vel=0.34, attack=0.18,
                                                 release=0.35, bright=0.72, vib=0.0065, spread=0.6),
                     gain=0.15, pan=0.32)
            # timbales marquées + roulements en fin de phrase
            add_mono(buf, t0, timpani_hit(BASS_STRINGS[chord], vel=0.68), gain=0.48, pan=-0.04)
            if bar % 2 == 1:
                add_mono(buf, t0 + 2 * beat, timpani_hit(BASS_STRINGS[chord], vel=0.45),
                         gain=0.38, pan=0.05)
            if bar in (7, 15):
                for s in range(8):
                    add_mono(buf, t0 + (2.2 + s * 0.1) * beat,
                             timpani_hit(BASS_STRINGS[chord], vel=0.26 + 0.05 * s),
                             gain=0.32, pan=0.0)
            if bar in (8, 14):
                add_mono(buf, t0 - 0.9 * beat, cymbal_swell(1.8 * beat, vel=0.38), gain=0.30, pan=0.26)
            if bar in (0, 8, 12):
                add_mono(buf, t0, crash(vel=0.36), gain=0.27, pan=-0.22)
                add_mono(buf, t0, crash(vel=0.32), gain=0.24, pan=0.24)
            # roulement de caisse claire / tambour militaire discret pour l'élan
            if bar in (7, 15):
                for i in range(12):
                    add_mono(buf, t0 + i * sixteenth,
                             timpani_hit(60, vel=0.12 + 0.015 * i), gain=0.10, pan=0.12)
        buf = reverb(buf, wet=0.18, decay_s=1.7)

    # ----- Boucle sans couture : repli de la queue sur le début, pas de silence -----
    buf = _loop_fold(buf, loop_n)
    peak_target = {1: 0.70, 2: 0.62, 3: 0.66}[stage]
    buf = _normalize(buf, peak_target)
    return buf


# ---------------------------------------------------------------------------
# Encodage OGG
# ---------------------------------------------------------------------------

class SF_INFO(ctypes.Structure):
    _fields_ = [("frames", ctypes.c_int64), ("samplerate", ctypes.c_int),
                ("channels", ctypes.c_int), ("format", ctypes.c_int),
                ("sections", ctypes.c_int), ("seekable", ctypes.c_int)]


_libsnd = ctypes.CDLL("libsndfile.so.1")
_libsnd.sf_open.restype = ctypes.c_void_p
_libsnd.sf_open.argtypes = [ctypes.c_char_p, ctypes.c_int, ctypes.POINTER(SF_INFO)]
_libsnd.sf_writef_float.restype = ctypes.c_int64
_libsnd.sf_writef_float.argtypes = [ctypes.c_void_p, ctypes.POINTER(ctypes.c_float), ctypes.c_int64]
_libsnd.sf_close.argtypes = [ctypes.c_void_p]
SFM_WRITE = 0x20
SF_FORMAT_OGG = 0x200000
SF_FORMAT_VORBIS = 0x0060


def write_ogg(path, stereo):
    stereo = np.asarray(stereo, dtype=np.float32)
    peak = float(np.max(np.abs(stereo)))
    if peak > 0.94:
        stereo = stereo * (0.94 / peak)
    interleaved = np.empty(stereo.shape[0] * 2, dtype=np.float32)
    interleaved[0::2] = stereo[:, 0]
    interleaved[1::2] = stereo[:, 1]
    os.makedirs(os.path.dirname(path), exist_ok=True)
    info = SF_INFO(0, SR, 2, SF_FORMAT_OGG | SF_FORMAT_VORBIS, 0, 0)
    handle = _libsnd.sf_open(path.encode(), SFM_WRITE, ctypes.byref(info))
    if not handle:
        raise RuntimeError("libsndfile: impossible d'ouvrir " + path)
    buf = (ctypes.c_float * len(interleaved))(*interleaved)
    _libsnd.sf_writef_float(handle, buf, stereo.shape[0])
    _libsnd.sf_close(handle)


def main():
    if "--score" in sys.argv:
        events = [(round(b * 2), NOTE[n]) for b, d, n in MELODY]
        print("EVENTS =", events)
        print("BASS =", [BASS_PIANO[c] for c in BAR_CHORDS])
        print("ARP =", [[POOLS[c][i] for i in (2, 3, 4, 5, 4, 3)] for c in BAR_CHORDS])
        return
    stages = [int(x) for x in sys.argv[1:] if x in ("1", "2", "3")] or [1, 2, 3]
    for stage in stages:
        buf = render_stage(stage)
        path = os.path.join(OUT_DIR, STAGES[stage]["file"])
        write_ogg(path, buf.astype(np.float32))
        print(f"  couche {stage} — {STAGES[stage]['stem']} : {len(buf)} éch. = "
              f"{len(buf) / SR:.3f}s, {os.path.getsize(path) / 1024:.0f} Ko")
        print(f"    RMS={float(np.sqrt(np.mean(buf ** 2))):.3f} peak={float(np.max(np.abs(buf))):.3f} "
              f"fin={np.max(np.abs(buf[-2000:])):.4f} début={np.max(np.abs(buf[:2000])):.4f}")


if __name__ == "__main__":
    main()
