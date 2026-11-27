#!/usr/bin/env python3
"""Musica + efectos de sonido "con ritmo" para videos de tutorial/promo (sintetizados con numpy, sin licencias).
Clase al Volante: temas F/G/H = groove pop-funk suave (piano electrico, bajo, bateria ligera, vibrafono), sobrio y adulto.

Reutilizable en otras apps: se cambia el JSON de configuracion (temas, bloques, eventos), no el codigo.

  python ritmo.py sfx    --sal ../ambiente/sfx                     # renderiza la biblioteca de SFX (wav)
  python ritmo.py musica --cfg sfx-dinotask.json --sal ../ambiente/musica   # renderiza los temas de la musica
  python ritmo.py tutorial --cfg sfx-dinotask.json                 # mezcla final con la voz y los 3 videos
  python ritmo.py promo  --cfg promo-dinotask.json                 # promo sin voz (musica + SFX)

Cadena del tutorial: voz (manda) + musica con sidechaincompress bajo la voz + SFX en tiempos del JSON
-> ganancia + limitador hasta -16 LUFS integrado y true peak <= -1,5 dBTP medido en el MP4 final.
Nota: no hay oido humano aqui; los tiempos de SFX por srt se calculan proporcionales a los caracteres.
"""
import argparse, json, math, os, re, subprocess, sys, tempfile
from functools import lru_cache
import numpy as np

SR = 48000
RNG = np.random.default_rng(7)


# ------------------------------------------------------------------ utilidades
def run(cmd):
    r = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")
    if r.returncode:
        sys.exit("ERROR:\n" + " ".join(cmd)[:600] + "\n" + r.stderr[-1500:])
    return r.stderr


def dur(path):
    return float(subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", path],
                                capture_output=True, text=True).stdout.strip())


def write_wav(path, x):
    """x: (n,2) float32 -> wav f32 estereo."""
    import wave, struct
    x = np.asarray(x, dtype=np.float32)
    if x.ndim == 1: x = np.stack([x, x], 1)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    tmp = path + ".raw"
    x.tofile(tmp)
    run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(SR), "-ac", "2", "-i", tmp, "-c:a", "pcm_f32le", path])
    os.remove(tmp)


def read_wav(path, mono=False):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", path, "-f", "f32le", "-ac", "1" if mono else "2", "-ar", str(SR), "-"],
                         capture_output=True).stdout
    x = np.frombuffer(raw, dtype=np.float32)
    return x if mono else x.reshape(-1, 2)


def medir(path, extra="", ss=None, t=None):
    """(I LUFS, true peak dBTP, S max, M max) de un archivo o tramo."""
    pre = []
    if ss is not None: pre += ["-ss", f"{ss:.3f}"]
    if t is not None: pre += ["-t", f"{t:.3f}"]
    err = run(["ffmpeg", "-nostats", "-v", "info"] + pre + ["-i", path, "-af", "ebur128=peak=true" + extra, "-f", "null", "-"])
    summ = err[err.rfind("Summary"):]
    m = re.search(r"I:\s+(-?[\d.]+|-inf) LUFS", summ)
    I = float(m.group(1)) if m else float("-inf")
    tp = re.search(r"Peak:\s+(-?[\d.]+|-inf) dBFS", summ)
    tp = float(tp.group(1)) if tp else float("nan")
    s = [float(v) for v in re.findall(r"S:\s+(-?\d+\.\d)", err)]
    mm = [float(v) for v in re.findall(r"M:\s*(-?\d+\.\d)", err)]
    return I, tp, max(s or [float("-inf")]), max(mm or [float("-inf")])


def norm(x, pk=0.89):
    return x / (np.abs(x).max() + 1e-9) * pk


def midi(n): return 440.0 * 2 ** ((n - 69) / 12)


def t_(d): return np.arange(int(d * SR)) / SR


def env_ad(n, a=0.003, tau=0.2):
    t = np.arange(n) / SR
    return np.minimum(t / a, 1.0) * np.exp(-t / tau)


def put(buf, start, sig, gl=1.0, gr=None):
    """Suma sig (mono) en buf (n,2) desde 'start' segundos."""
    if gr is None: gr = gl
    i = int(round(start * SR))
    if i >= len(buf) or i + len(sig) <= 0: return
    a = max(0, -i); n = min(len(sig) - a, len(buf) - max(i, 0))
    if n <= 0: return
    j = max(i, 0)
    buf[j:j + n, 0] += sig[a:a + n] * gl
    buf[j:j + n, 1] += sig[a:a + n] * gr


# ------------------------------------------------------------------ instrumentos
def marimba(f, d=0.5, v=1.0):
    n = int(d * SR); t = np.arange(n) / SR
    s = (np.sin(2 * np.pi * f * t) * np.exp(-t / 0.22)
         + 0.35 * np.sin(2 * np.pi * 4 * f * t) * np.exp(-t / 0.04)
         + 0.08 * np.sin(2 * np.pi * 9.2 * f * t) * np.exp(-t / 0.02))
    s *= np.minimum(t / 0.002, 1) * np.minimum((d - t) / 0.02, 1)
    return (s * v).astype(np.float32)


def pluck(f, d=0.35, v=1.0):
    """Uke/pizzicato: armonicos con caida rapida + clic corto."""
    n = int(d * SR); t = np.arange(n) / SR
    s = np.zeros(n)
    for k in range(1, 8):
        s += (1.0 / k ** 1.1) * np.sin(2 * np.pi * f * k * t * (1 + 0.0004 * k)) * np.exp(-t / (0.16 / (1 + 0.5 * (k - 1))))
    s += 0.15 * RNG.standard_normal(n) * np.exp(-t / 0.004)
    s *= np.minimum(t / 0.001, 1) * np.minimum((d - t) / 0.02, 1)
    return (s * v * 0.6).astype(np.float32)


def bass(f, d=0.4, v=1.0):
    n = int(d * SR); t = np.arange(n) / SR
    s = (np.sin(2 * np.pi * f * t) + 0.3 * np.sin(4 * np.pi * f * t)) * np.exp(-t / 0.22)
    s *= np.minimum(t / 0.004, 1) * np.minimum((d - t) / 0.03, 1)
    return (s * v * 0.9).astype(np.float32)


def glock(f, d=0.9, v=1.0):
    n = int(d * SR); t = np.arange(n) / SR
    s = (np.sin(2 * np.pi * f * t) * np.exp(-t / 0.5) + 0.4 * np.sin(2 * np.pi * 2.76 * f * t) * np.exp(-t / 0.2)
         + 0.2 * np.sin(2 * np.pi * 5.4 * f * t) * np.exp(-t / 0.08))
    s *= np.minimum(t / 0.001, 1) * np.minimum((d - t) / 0.05, 1)
    return (s * v * 0.6).astype(np.float32)


def kick(v=1.0):
    n = int(0.18 * SR); t = np.arange(n) / SR
    ph = 2 * np.pi * (45 * t + 70 * (1 - np.exp(-t * 35)) / 35)
    return (np.sin(ph) * np.exp(-t / 0.07) * np.minimum(t / 0.002, 1) * v).astype(np.float32)


def noise_hit(d, tau, hp=True, v=1.0, bp=None):
    n = int(d * SR); t = np.arange(n) / SR
    x = RNG.standard_normal(n)
    if hp: x = np.diff(x, prepend=0)  # pasa-altos simple
    if bp: x = bandpass(x, *bp)
    return (x * np.exp(-t / tau) * np.minimum(t / 0.0007, 1) * v * (0.5 if hp else 1)).astype(np.float32)


def bandpass(x, lo, hi):
    X = np.fft.rfft(x); fr = np.fft.rfftfreq(len(x), 1 / SR)
    X[(fr < lo) | (fr > hi)] = 0
    return np.fft.irfft(X, len(x))


# ------------------------------------------------------------------ temas
PENT_MAJ = [0, 2, 4, 7, 9]
PENT_MIN = [0, 3, 5, 7, 10]
CHORD = {"maj": [0, 4, 7], "min": [0, 3, 7]}

THEMES = {
    # clave C mayor, 112 BPM: I V vi IV (pop alegre)
    "A": dict(bpm=112, root=60, scale=PENT_MAJ, chords=[(0, "maj"), (7, "maj"), (9, "min"), (5, "maj")],
              motif=[5, 6, 7, 6, 5, 4, 5, None, 7, 8, 9, 8, 7, 5, 6, None], swing=0.0),
    # sol mayor, 120 BPM: I vi IV V
    "B": dict(bpm=120, root=55, scale=PENT_MAJ, chords=[(0, "maj"), (9, "min"), (5, "maj"), (7, "maj")],
              motif=[5, None, 6, 7, 8, 7, 6, 5, 7, None, 8, 9, 8, 6, 5, None], swing=0.0),
    # fa mayor, 104 BPM: I IV V IV (saltarin)
    "C": dict(bpm=104, root=53, scale=PENT_MAJ, chords=[(0, "maj"), (5, "maj"), (7, "maj"), (5, "maj")],
              motif=[6, 7, 6, 5, 4, None, 5, 6, 8, 7, 6, 7, 5, None, 4, None], swing=0.0),
}



# ------------------------------------------------------------------ groove pop-funk (Clase al Volante)
@lru_cache(maxsize=None)
def epiano(f, d=0.5, tau=0.5, v=1.0):
    """Piano electrico tipo Rhodes: FM suave + 'tine' brillante al ataque."""
    n = int(d * SR); t = np.arange(n) / SR
    idx = 1.6 * np.exp(-t / 0.25) + 0.25
    s = np.sin(2 * np.pi * f * t + idx * np.sin(2 * np.pi * f * t))
    s += 0.18 * np.sin(2 * np.pi * f * 14 * t) * np.exp(-t / 0.02)
    s *= np.exp(-t / tau) * np.minimum(t / 0.003, 1) * np.minimum((d - t) / 0.025, 1)
    return (s * v * 0.5).astype(np.float32)


@lru_cache(maxsize=None)
def bassfm(f, d=0.3, v=1.0):
    n = int(d * SR); t = np.arange(n) / SR
    ph = 2 * np.pi * f * t
    s = np.sin(ph + 0.9 * np.sin(ph) * np.exp(-t / 0.08)) + 0.25 * np.sin(2 * ph) * np.exp(-t / 0.2)
    s *= np.exp(-t / (d * 1.1)) * np.minimum(t / 0.004, 1) * np.minimum((d - t) / 0.03, 1)
    return (s * v * 0.85).astype(np.float32)


@lru_cache(maxsize=None)
def snare(v=1.0):
    n = int(0.22 * SR); t = np.arange(n) / SR
    x = bandpass(RNG.standard_normal(n), 1400, 9000) * np.exp(-t / 0.07) * 0.8
    x += np.sin(2 * np.pi * 190 * t) * np.exp(-t / 0.045) * 0.6
    return (x * np.minimum(t / 0.001, 1) * v).astype(np.float32)


@lru_cache(maxsize=None)
def rim(v=1.0):
    n = int(0.05 * SR); t = np.arange(n) / SR
    x = np.sin(2 * np.pi * 1700 * t) * np.exp(-t / 0.008) + 0.4 * bandpass(RNG.standard_normal(n), 2500, 7000) * np.exp(-t / 0.006)
    return (x * v * 0.6).astype(np.float32)


@lru_cache(maxsize=None)
def vibes(f, d=0.8, v=1.0):
    n = int(d * SR); t = np.arange(n) / SR
    s = np.sin(2 * np.pi * f * t) * np.exp(-t / 0.5) + 0.3 * np.sin(2 * np.pi * 4 * f * t) * np.exp(-t / 0.09)
    s *= (1 + 0.15 * np.sin(2 * np.pi * 5.2 * t)) * np.minimum(t / 0.002, 1) * np.minimum((d - t) / 0.04, 1)
    return (s * v * 0.6).astype(np.float32)


QUAL = {"maj7": [0, 4, 7, 11], "m7": [0, 3, 7, 10], "dom7": [0, 4, 7, 10], "m9": [0, 3, 7, 10, 14], "sus": [0, 5, 7, 10]}

GROOVE = {
    # D mayor, 100 BPM: Dmaj7 - Bm7 - Em7 - A7 (I vi ii V). Confiable y luminoso.
    "F": dict(bpm=100, root=50, scale=PENT_MAJ, swing=0.10,
              chords=[(0, "maj7"), (-3, "m7"), (2, "m7"), (7, "dom7")],
              motif=[5, None, None, 6, 7, None, 6, None, 5, None, None, None, 4, None, 5, None,
                     6, None, None, 7, 8, None, 7, None, 6, None, 5, None, None, None, None, None]),
    # G mayor, 104 BPM: Gmaj7 - Cmaj7 - Am7 - D7 (I IV ii V). Un poco mas arriba, para la parte del alumno.
    "G": dict(bpm=104, root=55, scale=PENT_MAJ, swing=0.10,
              chords=[(0, "maj7"), (5, "maj7"), (2, "m7"), (7, "dom7")],
              motif=[7, None, 6, None, 5, None, None, 4, 5, None, None, None, 6, None, None, None,
                     7, None, 8, None, 9, None, 8, None, 7, None, None, 6, 5, None, None, None]),
    # La dorico, 98 BPM: Am7 - D7 - Gmaj7 - Cmaj7. Mas serio, para aprobar y resolver.
    "H": dict(bpm=98, root=57, scale=PENT_MIN, swing=0.12,
              chords=[(0, "m7"), (5, "dom7"), (-2, "maj7"), (3, "maj7")],
              motif=[5, None, None, 7, 8, None, None, None, 7, None, 5, None, None, None, None, None,
                     5, None, 7, None, 8, None, 9, None, 8, None, None, 7, None, None, None, None]),
}


def render_groove(name, seconds, pre=1.0):
    th = GROOVE[name]
    beat = 60.0 / th["bpm"]; step = beat / 4; bar = beat * 4
    total = seconds + pre
    buf = np.zeros((int(total * SR) + SR, 2), dtype=np.float32)
    nbars = int(total / bar) + 2
    sw = th["swing"] * step
    def at(b, st): return b * bar + st * step + (sw if st % 2 else 0.0)
    for b in range(nbars):
        sec = (b // 8) % 4
        off, q = th["chords"][b % 4]
        croot = th["root"] + off
        iv = QUAL[q]
        # bajo: raiz, fantasma, octava, raiz, quinta, aproximacion
        for st, nt, dd in ((0, croot - 24, 0.30), (3, croot - 24, 0.12), (6, croot - 12, 0.18), (8, croot - 24, 0.30), (11, croot - 17, 0.18), (14, croot - 22, 0.12)):
            put(buf, at(b, st), bassfm(midi(nt), dd), 0.85)
        # piano electrico: acorde sostenido suave + stabs sincopados
        for k, x in enumerate(iv[1:]):
            put(buf, at(b, 0) + k * 0.004, epiano(midi(croot + 12 + x), bar * 0.9, 1.1, 0.5), 0.30, 0.26)
        stabs = (2, 5, 9, 13) if sec % 2 == 0 else (2, 6, 9, 11, 14)
        for st in stabs:
            for k, x in enumerate(iv[1:]):
                put(buf, at(b, st) + k * 0.006, epiano(midi(croot + 12 + x), step * 1.6, 0.07, 0.9), 0.30, 0.24)
        # hi-hat 16avos + abierto
        for st in range(16):
            acc = 1.0 if st % 4 == 2 else (0.6 if st % 2 == 0 else 0.35)
            put(buf, at(b, st), noise_hit(0.04, 0.011, True, 0.20 * acc), 0.5, 0.6)
        put(buf, at(b, 14), noise_hit(0.12, 0.05, True, 0.16), 0.55, 0.5)
        if sec == 0 and b > 0:
            put(buf, at(b, 4), rim(0.5), 0.5, 0.6); put(buf, at(b, 12), rim(0.5), 0.6, 0.5)
        if sec >= 1:  # bombo + caja
            for st in (0, 7, 10):
                put(buf, at(b, st), kick(0.75), 0.8)
            for st in (4, 12):
                put(buf, at(b, st), snare(0.55), 0.7, 0.6)
        if sec >= 2:  # vibrafono con el motivo (2 compases)
            m = th["motif"]
            for st in range(16):
                d = m[((b % 2) * 16 + st) % 32]
                if d is None: continue
                put(buf, at(b, st), vibes(midi(pent_note(th["root"] + 12, th["scale"], d)), step * 3.5), 0.42, 0.34)
        if sec >= 3:  # destello al cierre de frase y octava
            if b % 2 == 1:
                put(buf, at(b, 14), glock(midi(croot + 31), 0.8), 0.2, 0.26)
            for st in (0, 8):
                put(buf, at(b, st), epiano(midi(croot + 24 + iv[2]), step * 6, 0.35, 0.5), 0.16, 0.2)
    return buf[:int(total * SR)]


def pent_note(root, scale, d):
    return root + scale[d % 5] + 12 * (d // 5)


def render_theme(name, seconds, pre=1.0):
    """Tema 'name' desde el compas 1 con capas que van entrando cada 8 compases. Devuelve (n,2) con 'seconds' + pre."""
    if name in GROOVE: return render_groove(name, seconds, pre)
    th = THEMES[name]
    beat = 60.0 / th["bpm"]; step = beat / 2; bar = beat * 4
    total = seconds + pre
    buf = np.zeros((int(total * SR) + SR, 2), dtype=np.float32)
    nbars = int(total / bar) + 2
    for b in range(nbars):
        sec = (b // 8) % 4
        t0 = b * bar
        off, q = th["chords"][b % 4]
        croot = th["root"] + off
        tones = [croot + 12 + x for x in CHORD[q]]
        # bajo: raiz en 1 y 3, quinta en la corchea 7 (impulso)
        for st, nt in ((0, croot - 24), (4, croot - 24), (6, croot - 17)):
            put(buf, t0 + st * step, bass(midi(nt), step * 3 if st != 6 else step * 1.8), 0.9)
        # ukelele: contratiempos (las "y")
        for st in (1, 3, 5, 7):
            for i, tn in enumerate(tones):
                put(buf, t0 + st * step + i * 0.006, pluck(midi(tn), step * 1.4), 0.38, 0.30)
        # shaker / hat
        for st in range(8):
            acc = 1.0 if st % 2 == 1 else 0.6
            put(buf, t0 + st * step, noise_hit(0.05, 0.015, True, 0.22 * acc), 0.5, 0.7)
        if sec >= 1 or b < 2:  # melodia en marimba
            m = th["motif"]
            for st in range(8):
                d = m[((b % 2) * 8 + st) % 16]
                if d is None: continue
                put(buf, t0 + st * step, marimba(midi(pent_note(th["root"], th["scale"], d)), step * 2.2), 0.55, 0.45)
        if sec >= 2:  # bombo suave + palmada
            for bt in (0, 2):
                put(buf, t0 + bt * beat, kick(0.6), 0.8)
            for bt in (1, 3):
                put(buf, t0 + bt * beat, noise_hit(0.09, 0.03, False, 0.28, (1200, 3500)), 0.7, 0.6)
            if b % 2 == 1:  # destello de glockenspiel al cierre de cada frase
                put(buf, t0 + 6 * step, glock(midi(th["root"] + 31), 0.8), 0.28, 0.36)
        if sec >= 3:  # melodia duplicada una octava arriba
            m = th["motif"]
            for st in range(8):
                d = m[((b % 2) * 8 + st) % 16]
                if d is None or st % 2: continue
                put(buf, t0 + st * step + 0.01, glock(midi(pent_note(th["root"], th["scale"], d) + 12), 0.4), 0.16, 0.22)
    return buf[:int(total * SR)]


def render_promo_music(total=15.0):
    """Promo 15 s a 120 BPM: gancho desde el cuadro 0, tension 8-12 s, silencio 12,0-12,25, cierre brillante."""
    beat = 0.5; step = 0.25
    buf = np.zeros((int(total * SR) + SR, 2), dtype=np.float32)
    A = 57
    chords = [(0, "min"), (-4, "maj"), (3, "maj"), (-2, "maj")]  # Am F C G (relativas a A3)
    motif = [5, None, 5, 6, 8, None, 6, None, 5, None, 5, 6, 9, 8, 6, None]
    for b in range(4):  # compases 0-3: 0-8 s
        t0 = b * 2.0
        off, q = chords[b]
        croot = A + off
        tones = [croot + 12 + x for x in CHORD[q]]
        for st, nt in ((0, croot - 12), (2, croot - 12), (3, croot - 5), (4, croot - 12), (6, croot - 12)):
            put(buf, t0 + st * beat / 2 * 1.0 if False else t0 + st * step * 1, bass(midi(nt), 0.3), 0.9)
        for st in (1, 3, 5, 7):
            for i, tn in enumerate(tones):
                put(buf, t0 + st * step + i * 0.005, pluck(midi(tn), 0.3), 0.36, 0.30)
        for st in range(8):
            put(buf, t0 + st * step, noise_hit(0.05, 0.015, True, 0.24 * (1 if st % 2 else 0.6)), 0.5, 0.7)
        for bt in (0, 2):
            put(buf, t0 + bt * beat * 1.0, kick(0.7), 0.8)
        for bt in (1, 3):
            put(buf, t0 + bt * beat, noise_hit(0.09, 0.03, False, 0.3, (1200, 3500)), 0.7, 0.6)
        for st in range(8):
            d = motif[((b % 2) * 8 + st) % 16]
            if d is None: continue
            put(buf, t0 + st * step, marimba(midi(pent_note(A, PENT_MIN, d)), 0.45), 0.6, 0.5)
        if b >= 2:
            put(buf, t0 + 1.5, glock(midi(A + 36), 0.5), 0.25, 0.32)
    # 8-12 s: tension. Pedal en La, pulso que se acelera (corcheas -> semicorcheas), sin kick fuerte.
    for k in range(8):
        put(buf, 8.0 + k * 0.5, bass(midi(A - 12), 0.45), 0.8)
    for k in range(int(4.0 / 0.25)):
        t = 8.0 + k * 0.25
        if t < 10.0 and k % 2: continue
        g = 0.12 + 0.3 * ((t - 8.0) / 4.0)
        put(buf, t, noise_hit(0.04, 0.012, True, g), 0.5, 0.7)
    for k in range(4):  # arpegio de marimba lento y misterioso (Am), sube de registro
        for j, d in enumerate([5, 7, 8, 10]):
            put(buf, 8.0 + k * 1.0 + j * 0.25, marimba(midi(pent_note(A, PENT_MIN, d + k)), 0.4), 0.38 - 0.02 * k, 0.32)
    put(buf, 11.5, kick(0.5), 0.7); put(buf, 11.75, kick(0.5), 0.7)
    # 12,0-12,25 silencio (se corta en el mezclador). 12,25 anacrusa y 12,5 vuelve el groove en Do mayor
    put(buf, 12.25, marimba(midi(A + 19), 0.3), 0.6, 0.5)
    for k in range(5):  # 12,5-15
        t0 = 12.5 + k * 0.5
        put(buf, t0, bass(midi(48 - 12 + (0 if k < 4 else 0)), 0.45), 0.9)
        put(buf, t0 + 0.25, pluck(midi(60), 0.2), 0.3, 0.25); put(buf, t0 + 0.25, pluck(midi(64), 0.2), 0.3, 0.25); put(buf, t0 + 0.25, pluck(midi(67), 0.2), 0.3, 0.25)
        if t0 < 14.5:
            put(buf, t0, kick(0.7), 0.8)
            put(buf, t0 + 0.25, noise_hit(0.04, 0.012, True, 0.24), 0.5, 0.7)
    for i, n in enumerate([60, 64, 67, 72]):  # acorde final que suena y se apaga
        put(buf, 14.0 + i * 0.01, glock(midi(n), 1.0), 0.3, 0.3)
        put(buf, 14.0 + i * 0.01, marimba(midi(n - 12), 1.0), 0.3, 0.3)
    out = buf[:int(total * SR)]
    # final limpio: fade en los ultimos 0,4 s
    n = int(0.4 * SR)
    out[-n:] *= np.linspace(1, 0, n)[:, None] ** 1.5
    return out


# ------------------------------------------------------------------ efectos
def fx_whoosh(d=0.5, rev=False):
    n = int(d * SR); t = np.arange(n) / SR
    x = RNG.standard_normal(n)
    # barrido de filtro por bloques con FFT solapada: ruido filtrado que sube y baja
    out = np.zeros(n)
    blk = 2048; hop = blk // 2; w = np.hanning(blk)
    for i in range(0, n - blk, hop):
        c = i / n
        centro = 500 + 4500 * np.sin(np.pi * c) ** 1.2
        X = np.fft.rfft(x[i:i + blk] * w); fr = np.fft.rfftfreq(blk, 1 / SR)
        X *= np.exp(-0.5 * ((np.log2(np.maximum(fr, 1) / centro)) / 0.9) ** 2)
        out[i:i + blk] += np.fft.irfft(X, blk) * w
    amp = np.sin(np.pi * np.clip(t / d, 0, 1)) ** 2
    out *= amp
    return (out / np.max(np.abs(out)) * 0.9).astype(np.float32)


def fx_pop(f0=520, d=0.14):
    n = int(d * SR); t = np.arange(n) / SR
    ph = 2 * np.pi * (f0 * 0.5 * t + f0 * 0.5 * (1 - np.exp(-t * 40)) / 40 * 0 + (f0 * 0.9 * (1 - np.exp(-t * 45)) / 45))
    s = np.sin(ph) * np.exp(-t / 0.05) * np.minimum(t / 0.002, 1)
    s += 0.25 * np.sin(2 * ph) * np.exp(-t / 0.025)
    return (s * 0.9).astype(np.float32)


def fx_ding(f=1318.5, d=0.7):
    n = int(d * SR); t = np.arange(n) / SR
    s = (np.sin(2 * np.pi * f * t) * np.exp(-t / 0.3) + 0.35 * np.sin(2 * np.pi * f * 2.76 * t) * np.exp(-t / 0.12)
         + 0.15 * np.sin(2 * np.pi * f * 5.4 * t) * np.exp(-t / 0.05))
    s *= np.minimum(t / 0.001, 1) * np.minimum((d - t) / 0.05, 1)
    return (s * 0.8).astype(np.float32)


def seq(notes, d_each, fn):
    out = np.zeros(int((notes[-1][0] + d_each) * SR) + 1, dtype=np.float32)
    for tt, f in notes:
        s = fn(f); i = int(tt * SR); n = min(len(s), len(out) - i); out[i:i + n] += s[:n]
    return out


def fx_coin():
    # dos notas rapidas B5 -> E6, timbre de campana
    return seq([(0.0, 987.8), (0.085, 1318.5)], 0.7, lambda f: fx_ding(f, 0.6))


def fx_tada():
    # arpegio ascendente de Do mayor + acorde brillante
    out = seq([(0.0, 523.25), (0.09, 659.25), (0.18, 783.99)], 1.2, lambda f: fx_ding(f / 2, 0.5))
    ch = np.zeros(int(1.3 * SR), dtype=np.float32)
    for f in (523.25, 659.25, 783.99, 1046.5, 1568.0):
        s = fx_ding(f, 1.0); i = int(0.27 * SR); n = min(len(s), len(ch) - i); ch[i:i + n] += s[:n] * 0.6
    m = max(len(out), len(ch)); r = np.zeros(m, dtype=np.float32); r[:len(out)] += out; r += np.pad(ch, (0, m - len(ch)))
    return r / np.max(np.abs(r)) * 0.9


def fx_tada_grande():
    base = fx_tada()
    brillo = seq([(0.5, 1318.5), (0.58, 1568.0), (0.66, 2093.0)], 0.6, lambda f: fx_ding(f, 0.5))
    r = np.zeros(max(len(base), len(brillo)) + 4000, dtype=np.float32); r[:len(base)] += base; r[:len(brillo)] += brillo * 0.7
    return r / np.max(np.abs(r)) * 0.9


def fx_click():
    n = int(0.03 * SR); t = np.arange(n) / SR
    x = np.sin(2 * np.pi * 1800 * t) * np.exp(-t / 0.004) + 0.3 * RNG.standard_normal(n) * np.exp(-t / 0.002)
    return (x * 0.7).astype(np.float32)


def fx_crack():
    """Cascaron que se resquebraja: dos chasquidos secos + pop, sin resolver."""
    out = np.zeros(int(0.35 * SR), dtype=np.float32)
    for tt, f, g in ((0.0, 900, 1.0), (0.07, 1400, 0.7), (0.13, 700, 0.5)):
        n = int(0.05 * SR); t = np.arange(n) / SR
        x = bandpass(RNG.standard_normal(n), 1500, 7000) * np.exp(-t / 0.008) * 0.9
        x += np.sin(2 * np.pi * f * t) * np.exp(-t / 0.015) * 0.5
        i = int(tt * SR); out[i:i + n] += (x * g).astype(np.float32)
    return out / np.max(np.abs(out)) * 0.9


def fx_ternura():
    """Brillo tierno: tres campanitas agudas ascendentes con cola."""
    return seq([(0.0, 1046.5), (0.11, 1318.5), (0.22, 1568.0), (0.33, 2093.0)], 0.9, lambda f: fx_ding(f, 0.9)) * 0.8


def fx_boom(d=0.9):
    n = int(d * SR); t = np.arange(n) / SR
    ph = 2 * np.pi * (48 * t + 50 * (1 - np.exp(-t * 14)) / 14)
    s = np.sin(ph) * np.exp(-t / 0.28) * np.minimum(t / 0.004, 1)
    s += 0.35 * np.sin(2 * np.pi * 96 * t) * np.exp(-t / 0.1)
    s += 0.2 * bandpass(RNG.standard_normal(n), 100, 900) * np.exp(-t / 0.05)
    return (s / np.max(np.abs(s)) * 0.95).astype(np.float32)


def fx_riser(d=3.9):
    n = int(d * SR); t = np.arange(n) / SR; c = t / d
    f = 180 * (10 ** (c * 1.0))      # 180 Hz -> 1800 Hz
    ph = 2 * np.pi * np.cumsum(f) / SR
    tono = np.sin(ph) * 0.5 + np.sin(ph * 1.5) * 0.25
    ruido = bandpass(RNG.standard_normal(n), 800, 9000) * c ** 2.2
    s = (tono * c ** 1.5 + ruido * 0.8)
    pulso = 0.75 + 0.25 * np.sin(2 * np.pi * (3 + 9 * c) * t)  # tremolo que se acelera
    s *= pulso * np.minimum(t / 0.1, 1)
    return (s / np.max(np.abs(s)) * 0.9).astype(np.float32)


def fx_logo(i):
    """Golpe/pop ascendente para logo (0), nombre (1), tienda (2). Notas Do Mi Sol."""
    f = (523.25, 659.25, 783.99)[i]
    pop = fx_pop(f * 0.9, 0.16)
    bell = fx_ding(f * 2, 0.7)
    r = np.zeros(max(len(pop), len(bell)), dtype=np.float32); r[:len(pop)] += pop; r += np.pad(bell, (0, len(r) - len(bell))) * 0.7
    return r / np.max(np.abs(r)) * 0.9


def fx_check():
    """Confirmacion sobria: dos notas ascendentes G5 -> C6."""
    return seq([(0.0, 784.0), (0.09, 1046.5)], 0.7, lambda f: fx_ding(f, 0.6)) * 0.9


def fx_descarta():
    """Descartar/rechazar: dos notas suaves descendentes, sin dramatismo."""
    return seq([(0.0, 659.25), (0.11, 493.9)], 0.5, lambda f: fx_ding(f, 0.4)) * 0.8


SFX = {
    "check": fx_check, "descarta": fx_descarta,
    "whoosh": lambda: fx_whoosh(0.5), "whoosh_corto": lambda: fx_whoosh(0.32),
    "pop": lambda: fx_pop(520), "pop_alto": lambda: fx_pop(760),
    "ding": lambda: fx_ding(1318.5, 0.7), "coin": fx_coin,
    "tada": fx_tada, "tada_grande": fx_tada_grande,
    "click": fx_click, "crack": fx_crack, "ternura": fx_ternura, "boom": fx_boom,
    "riser": lambda: fx_riser(3.9),
    "logo1": lambda: fx_logo(0), "logo2": lambda: fx_logo(1), "logo3": lambda: fx_logo(2),
}


def render_sfx_lib(sal):
    os.makedirs(sal, exist_ok=True)
    for k, fn in SFX.items():
        x = fn().astype(np.float32)
        x = x / (np.max(np.abs(x)) + 1e-9) * 0.5  # pico -6 dBFS; el nivel real lo da el mezclador
        # fades de 2 ms para no hacer clic
        n = int(0.002 * SR); x[:n] *= np.linspace(0, 1, n) ** 0 if k in ("pop", "pop_alto", "click", "crack", "boom") else np.linspace(0, 1, n)
        x[-n:] *= np.linspace(1, 0, n)
        write_wav(os.path.join(sal, k + ".wav"), x)
    print("sfx:", ", ".join(SFX))


# ------------------------------------------------------------------ eventos
def parse_srt(path):
    txt = open(path, encoding="utf-8").read().replace("\r", "")
    cues = []
    for blk in re.split(r"\n\s*\n", txt.strip()):
        m = re.search(r"(\d+):(\d+):(\d+)[,.](\d+) --> (\d+):(\d+):(\d+)[,.](\d+)\n(.+)", blk, re.S)
        if not m: continue
        g = [int(x) for x in m.groups()[:8]]
        a = g[0] * 3600 + g[1] * 60 + g[2] + g[3] / 1000
        b = g[4] * 3600 + g[5] * 60 + g[6] + g[7] / 1000
        cues.append((a, b, m.group(9).replace("\n", " ")))
    return cues


def resolver_eventos(cfg, base):
    """Lista de (t, sfx, db) con tiempos absolutos."""
    ev = []
    esc = {e["id"]: e for e in cfg["escenas"]}
    lead = cfg.get("lead", 0.15)
    auto = cfg.get("auto", {})
    for i, e in enumerate(cfg["escenas"]):
        if auto.get("whoosh_cortes") and i > 0:
            ev.append((e["inicio"] - auto.get("whoosh_antes", 0.13), "whoosh", auto.get("whoosh_db", -4.0), f"corte {e['id']}"))
        if auto.get("pop_titulo"):
            ev.append((e["inicio"] + auto.get("pop_despues", 0.30), "pop", auto.get("pop_db", -3.0), f"titulo {e['id']}"))
    for x in cfg.get("eventos", []):
        if "t" in x:
            t = x["t"]
        else:
            if x["escena"] not in esc: continue
            e = esc[x["escena"]]
            cues = parse_srt(os.path.join(base, x["srt"]))
            hit = None
            for a, b, txt in cues:
                k = txt.lower().find(x["buscar"].lower())
                if k >= 0:
                    hit = a + (b - a) * (k / max(len(txt), 1)); break
            if hit is None: sys.exit(f"no encontre '{x['buscar']}' en {x['srt']}")
            t = e["inicio"] + lead + hit + x.get("desfase", 0.0)
        ev.append((t, x["sfx"], x.get("db", 0.0), x.get("nota", x.get("buscar", ""))))
    ev.sort()
    return ev


def sfx_stem(ev, total, libdir):
    buf = np.zeros((int(total * SR) + SR, 2), dtype=np.float32)
    cache = {}
    for t, nombre, db, _ in ev:
        if nombre not in cache: cache[nombre] = read_wav(os.path.join(libdir, nombre + ".wav"), mono=True)
        put(buf, t, cache[nombre] * 10 ** (db / 20), 1.0)
    return buf[:int(total * SR)]


# ------------------------------------------------------------------ mezcla
def ganar_a(path_in, path_out, lufs):
    I = medir(path_in)[0]
    run(["ffmpeg", "-v", "error", "-y", "-i", path_in, "-af", f"volume={lufs - I:.3f}dB", "-c:a", "pcm_f32le", path_out])
    return lufs - I


def musica_tutorial(cfg, total, work, base):
    """Une los bloques de tema con crossfade de 2 s centrado en cada cambio de capitulo."""
    esc = {e["id"]: e for e in cfg["escenas"]}
    out = np.zeros((int(total * SR) + SR, 2), dtype=np.float32)
    bl = cfg["bloques"]
    for k, b in enumerate(bl):
        a = esc[b["desde"]]["inicio"]; z = esc[b["hasta"]]["inicio"] + esc[b["hasta"]]["dur"]
        xf = cfg.get("xfade", 2.0) / 2
        ini = a - (xf if k > 0 else 0); fin = z + (xf if k < len(bl) - 1 else 0)
        x = render_theme(b["tema"], fin - ini, pre=0.0)
        n = len(x)
        fi = int(xf * 2 * SR) if k > 0 else int(cfg.get("fade_in", 2.0) * SR)
        fo = int(xf * 2 * SR) if k < len(bl) - 1 else int(cfg.get("fade_out", 4.0) * SR)
        x[:fi] *= np.sin(np.linspace(0, np.pi / 2, fi))[:, None]
        x[-fo:] *= np.cos(np.linspace(0, np.pi / 2, fo))[:, None]
        i = int(ini * SR); m = min(n, len(out) - i)
        out[i:i + m] += x[:m]
    return out[:int(total * SR)]


def cmd_tutorial(a):
    cfg = json.load(open(a.cfg, encoding="utf-8"))
    base = os.path.dirname(os.path.abspath(a.cfg))
    root = os.path.abspath(a.root) if a.root else os.path.abspath(os.path.join(base, ".."))
    if "escenas" not in cfg:   # tiempos reales desde el PLAN (montar.py extras)
        cfg["escenas"] = json.load(open(os.path.join(root, cfg["salida"], "escenas.json"), encoding="utf-8"))
    ids = [e["id"] for e in cfg["escenas"]]; orden = [f"E{i:02d}" for i in range(1, 100)]; bl = []
    for b in cfg["bloques"]:
        r = [i for i in ids if orden.index(b["desde"]) <= orden.index(i) <= orden.index(b["hasta"])]
        if r: bl.append(dict(tema=b["tema"], desde=r[0], hasta=r[-1]))
    cfg["bloques"] = bl
    cfg["videos"] = [v for v in cfg["videos"] if os.path.exists(os.path.join(root, v))]
    work = a.trabajo or tempfile.mkdtemp(prefix="ritmo_")
    os.makedirs(work, exist_ok=True)
    voz = os.path.join(root, cfg["voz"]); total = dur(voz)
    print(f"voz {total:.2f} s; trabajo {work}")
    # 1) musica
    mus = musica_tutorial(cfg, total, work, base)
    pm = os.path.join(work, "musica_raw.wav"); write_wav(pm, mus)
    pm2 = os.path.join(work, "musica.wav"); g = ganar_a(pm, pm2, cfg["niveles"]["musica_lufs"])
    mu_dir = os.path.join(root, "ambiente", "musica")
    (write_wav(os.path.join(mu_dir, "tutorial-linea-de-tiempo.wav"), norm(read_wav(pm2))) if a.guardar else None)
    # 2) sfx
    ev = resolver_eventos(cfg, root)
    json.dump([{"t": round(t, 3), "sfx": n, "db": d, "nota": nt} for t, n, d, nt in ev],
              open(os.path.join(work, "eventos_resueltos.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    sfx = sfx_stem(ev, total, os.path.join(root, "ambiente", "sfx"))
    ps = os.path.join(work, "sfx_raw.wav"); write_wav(ps, sfx)
    # el SFX mas fuerte debe quedar con momentary <= sfx_max_m (LUFS) -> se escala todo el bloque
    Is, tps, Ss, Ms = medir(ps)
    gs = cfg["niveles"]["sfx_m_max"] - Ms
    ps2 = os.path.join(work, "sfx.wav")
    run(["ffmpeg", "-v", "error", "-y", "-i", ps, "-af", f"volume={gs:.3f}dB", "-c:a", "pcm_f32le", ps2])
    print(f"musica ganancia {g:+.1f} dB; SFX {len(ev)} eventos, escala {gs:+.1f} dB")
    # 3) mezcla: voz + musica con ducking + sfx
    n = cfg["niveles"]
    sc = (f"sidechaincompress=threshold={n['umbral']}:ratio={n['ratio']}:attack={n['ataque']}:release={n['release']}"
          f":knee=4:makeup=1:link=average:detection=rms")
    fc = (f"[0:a]pan=stereo|c0=c0|c1=c0,asplit=2[vk][vm];[1:a][vk]{sc}[md];"
          f"[vm][md][2:a]amix=inputs=3:normalize=0:duration=first:dropout_transition=0[o]")
    mix = os.path.join(work, "mezcla.wav")
    run(["ffmpeg", "-v", "error", "-y", "-i", voz, "-i", pm2, "-i", ps2, "-filter_complex", fc, "-map", "[o]", "-ar", str(SR),
         "-c:a", "pcm_f32le", mix])
    I0 = medir(mix)[0]
    gain = n["lufs"] - I0
    techo = n["tp"] - 0.9
    for it in range(6):
        lim = 10 ** (techo / 20)
        fin = os.path.join(work, "final.m4a")
        run(["ffmpeg", "-v", "error", "-y", "-i", mix, "-af", f"volume={gain:.3f}dB,alimiter=limit={lim:.4f}:attack=5:release=60:level=0,aresample={SR}",
             "-ac", "2", "-c:a", "aac", "-b:a", "192k", fin])
        I1, tp1, _, _ = medir(fin)
        print(f"intento {it}: {I1:.2f} LUFS {tp1:.2f} dBTP")
        if tp1 <= n["tp"] and abs(I1 - n["lufs"]) <= 0.3: break
        if tp1 > n["tp"]: techo -= (tp1 - n["tp"]) + 0.1
        if abs(I1 - n["lufs"]) > 0.3: gain += n["lufs"] - I1
    salida = os.path.join(root, cfg["salida"]); os.makedirs(salida, exist_ok=True)
    for v in cfg["videos"]:
        b, e = os.path.splitext(os.path.basename(v)); o = os.path.join(salida, b + cfg["sufijo"] + e)
        run(["ffmpeg", "-v", "error", "-y", "-i", os.path.join(root, v), "-i", fin, "-map", "0:v:0", "-map", "1:a:0", "-c:v", "copy",
             "-c:a", "copy", "-shortest", "-movflags", "+faststart", o])
        I, tp, S, M = medir(o); print(f"{o}: {I:.2f} LUFS, {tp:.2f} dBTP, {dur(o):.2f} s")
    # 4) mediciones por tramos con stems a la misma ganancia
    if a.medir:
        informe(cfg, root, work, voz, pm2, ps2, mix, gain, ev, sc, total)


def pausas(voz_path, min_len=0.7, thr_db=-45):
    x = read_wav(voz_path, mono=True)
    w = int(0.05 * SR); nb = len(x) // w
    rms = 20 * np.log10(np.sqrt((x[:nb * w].reshape(nb, w) ** 2).mean(1)) + 1e-9)
    sil = rms < thr_db; out = []; i = 0
    while i < nb:
        if sil[i]:
            j = i
            while j < nb and sil[j]: j += 1
            if (j - i) * 0.05 >= min_len: out.append((i * 0.05, (j - i) * 0.05))
            i = j
        else: i += 1
    return out


def informe(cfg, root, work, voz, pm2, ps2, mix, gain, ev, sc, total):
    n = cfg["niveles"]
    vs = os.path.join(work, "stem_voz.wav"); ms = os.path.join(work, "stem_musica.wav"); ss = os.path.join(work, "stem_sfx.wav")
    run(["ffmpeg", "-v", "error", "-y", "-i", voz, "-af", f"pan=stereo|c0=c0|c1=c0,volume={gain:.3f}dB", "-c:a", "pcm_f32le", vs])
    run(["ffmpeg", "-v", "error", "-y", "-i", voz, "-i", pm2, "-filter_complex",
         f"[0:a]pan=stereo|c0=c0|c1=c0[vk];[1:a][vk]{sc}[bd];[bd]volume={gain:.3f}dB[o]", "-map", "[o]", "-c:a", "pcm_f32le", ms])
    run(["ffmpeg", "-v", "error", "-y", "-i", ps2, "-af", f"volume={gain:.3f}dB", "-c:a", "pcm_f32le", ss])
    Iv, _, Sv, Mv = medir(vs); Im, _, Sm, _ = medir(ms); Is, _, Ss, Ms = medir(ss)
    print(f"\nvoz sola: I {Iv:.1f} LUFS, S max {Sv:.1f}, M max {Mv:.1f}")
    print(f"musica ducked: I {Im:.1f} LUFS, S max {Sm:.1f}")
    print(f"SFX: S max {Ss:.1f}, M max {Ms:.1f} -> vs voz (I): S {Iv - Ss:.1f} LU, M {Iv - Ms:.1f} LU")
    print("tramo | voz LUFS | musica LUFS | dif")
    for nom, s0, d0 in (("habla 60-120", 60, 60), ("habla 200-260", 200, 60), ("habla 400-460", 400, 60), ("final", total - 25, 25)):
        if s0 < 0 or s0 + d0 > total: continue
        iv = medir(vs, ss=s0, t=d0)[0]; im = medir(ms, ss=s0, t=d0)[0]
        print(f"{nom} | {iv:.1f} | {im:.1f} | {iv - im:.1f} LU")
    ps = pausas(voz)
    print(f"{len(ps)} pausas >= 0,7 s")
    vals = []
    for s0, d0 in ps[:40]:
        im = medir(ms, ss=s0, t=d0)
        vals.append((s0, d0, im[0], im[2]))
    if vals:
        print("musica en pausas (I del tramo, S max global del tramo):")
        for s0, d0, i0, s_ in vals[:8]: print(f"  {s0:.1f} +{d0:.1f} s: I {i0:.1f} LUFS")
        print(f"  maximo I en pausas: {max(v[2] for v in vals):.1f} LUFS")
    # S max de la musica considerando solo muestras de pausa (stem completo)
    print(f"musica S max en todo el video: {Sm:.1f} LUFS (limite brief -24)")
    # SFX: por evento, pico momentary vs voz momentary en el mismo punto
    peores = []
    for t, nom, db, nt in ev:
        a0 = max(0, t - 0.1)
        sm = medir(ss, ss=a0, t=1.2)[3]; vm = medir(vs, ss=a0, t=1.2)[3]
        peores.append((vm - sm, t, nom))
    peores.sort()
    print("SFX peor margen (voz M - SFX M, LU) y mediana:", [f"{d:.1f} @{t:.0f}s {n_}" for d, t, n_ in peores[:3]],
          f"mediana {np.median([p[0] for p in peores]):.1f}")


def cmd_promo(a):
    cfg = json.load(open(a.cfg, encoding="utf-8"))
    base = os.path.dirname(os.path.abspath(a.cfg)); root = os.path.abspath(os.path.join(base, ".."))
    work = a.trabajo or tempfile.mkdtemp(prefix="promo_"); os.makedirs(work, exist_ok=True)
    total = cfg["duracion"]
    mus = render_promo_music(total)
    write_wav(os.path.join(root, "ambiente", "musica", "promo-15s-120bpm.wav"), norm(mus))
    ev = [(x["t"], x["sfx"], x.get("db", 0.0), x.get("nota", "")) for x in cfg["eventos"]]
    libdir = os.path.join(root, "ambiente", "sfx")
    sfx = sfx_stem(ev, total, libdir)
    # riser: la duracion del archivo es 3,9 s; se recorta/ajusta a cfg
    pm = os.path.join(work, "musica.wav"); ps = os.path.join(work, "sfx.wav")
    # silencio total entre silencio_desde y silencio_hasta (musica y sfx)
    s0, s1 = cfg["silencio"]; r = int(0.003 * SR)
    i0, i1 = int(s0 * SR), int(s1 * SR)
    for arr in (mus, sfx):
        arr[i0 - r:i0] *= np.linspace(1, 0, r)[:, None]; arr[i0:i1] = 0; arr[i1:i1 + r] *= np.linspace(0, 1, r)[:, None] * 0 + 1
    write_wav(pm, mus); write_wav(ps, sfx)
    Im = medir(pm)[0]; Is, _, Ss, Ms = medir(ps)
    gm = cfg["niveles"]["musica_lufs"] - Im
    gs = cfg["niveles"]["sfx_vs_musica_db"]
    fc = f"[0:a]volume={gm:.3f}dB[m];[1:a]volume={gm + gs:.3f}dB[s];[m][s]amix=inputs=2:normalize=0:duration=first[o]"
    mix = os.path.join(work, "mezcla.wav")
    run(["ffmpeg", "-v", "error", "-y", "-i", pm, "-i", ps, "-filter_complex", fc, "-map", "[o]", "-c:a", "pcm_f32le", mix])
    n = cfg["niveles"]; I0 = medir(mix)[0]; gain = n["lufs"] - I0; techo = n["tp"] - 0.9
    for it in range(8):
        lim = 10 ** (techo / 20); fin = os.path.join(work, "final.m4a")
        run(["ffmpeg", "-v", "error", "-y", "-i", mix, "-af", f"volume={gain:.3f}dB,alimiter=limit={lim:.4f}:attack=3:release=40:level=0,aresample={SR}",
             "-ac", "2", "-ar", str(SR), "-c:a", "aac", "-b:a", "192k", fin])
        I1, tp1, _, _ = medir(fin); print(f"intento {it}: {I1:.2f} LUFS {tp1:.2f} dBTP")
        if tp1 <= n["tp"] and abs(I1 - n["lufs"]) <= 0.3: break
        if tp1 > n["tp"]: techo -= (tp1 - n["tp"]) + 0.1
        if abs(I1 - n["lufs"]) > 0.3: gain += n["lufs"] - I1
    o = os.path.join(root, cfg["salida"])
    run(["ffmpeg", "-v", "error", "-y", "-i", os.path.join(root, cfg["video"]), "-i", fin, "-map", "0:v:0", "-map", "1:a:0", "-c:v", "copy",
         "-c:a", "copy", "-shortest", "-movflags", "+faststart", o])
    I, tp, S, M = medir(o)
    print(f"{o}: {I:.2f} LUFS, {tp:.2f} dBTP, S max {S:.1f}, {dur(o):.3f} s")
    # SFX vs musica por evento (momentary) en el stem final
    ms_ = os.path.join(work, "st_m.wav"); ss_ = os.path.join(work, "st_s.wav")
    run(["ffmpeg", "-v", "error", "-y", "-i", pm, "-af", f"volume={gm + gain:.3f}dB", "-c:a", "pcm_f32le", ms_])
    run(["ffmpeg", "-v", "error", "-y", "-i", ps, "-af", f"volume={gm + gs + gain:.3f}dB", "-c:a", "pcm_f32le", ss_])
    print("musica sola:", [round(v, 1) for v in medir(ms_)[:1] + medir(ms_)[2:]], "SFX solo:", [round(v, 1) for v in medir(ss_)[:1] + medir(ss_)[2:]])
    # silencio: verificar muestras
    x = read_wav(o, mono=True)
    seg = x[int((s0 + 0.01) * SR):int((s1 - 0.01) * SR)]
    print(f"silencio {s0}-{s1} s: pico {20 * np.log10(np.abs(seg).max() + 1e-9):.1f} dBFS (AAC)")


def main():
    if os.environ.get("CAV_BAJA"):
        try:
            import ctypes; ctypes.windll.kernel32.SetPriorityClass(ctypes.windll.kernel32.GetCurrentProcess(), 0x4000)
        except Exception: pass
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("cmd", choices=["sfx", "musica", "tutorial", "promo"])
    p.add_argument("--cfg"); p.add_argument("--sal"); p.add_argument("--trabajo"); p.add_argument("--root")
    p.add_argument("--medir", action="store_true"); p.add_argument("--guardar", action="store_true")
    a = p.parse_args()
    if a.cmd == "sfx": render_sfx_lib(a.sal)
    elif a.cmd == "musica":
        cfg = json.load(open(a.cfg, encoding="utf-8")) if a.cfg else {}
        for k in GROOVE:
            write_wav(os.path.join(a.sal, f"tema-{k}-{GROOVE[k]['bpm']}bpm-60s.wav"), norm(render_theme(k, 60.0, 0.0)))
        print("temas guardados en", a.sal)
    elif a.cmd == "tutorial": cmd_tutorial(a)
    else: cmd_promo(a)


if __name__ == "__main__":
    main()
