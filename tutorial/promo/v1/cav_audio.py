"""Pista de la promo Clase al Volante: musica 120 BPM (Re menor -> Fa mayor, tono adulto/sobrio-energico) + SFX en tiempos del video.
Reutiliza instrumentos de C:\\Dinotask\\tutorial\\montaje\\ritmo.py (sintesis numpy, sin licencias).
Uso: python cav_audio.py   -> cav-promo-15s.mp4 (video mudo + audio, -14 LUFS, TP <= -1,5 dBTP)
"""
import sys, os, json
sys.path.insert(0, r'C:\Dinotask\tutorial\montaje')
import numpy as np
import ritmo as R
from ritmo import SR, put, midi, bass, pluck, marimba, glock, kick, noise_hit, write_wav, read_wav, medir, run, dur, norm

HERE = os.path.dirname(os.path.abspath(__file__))
LIB = r'C:\Dinotask\tutorial\ambiente\sfx'
OUT = os.path.join(HERE, 'audio'); os.makedirs(OUT, exist_ok=True)

def pad(freqs, d, v=1.0):
    n = int(d * SR); t = np.arange(n) / SR; s = np.zeros(n)
    for f in freqs:
        s += np.sin(2 * np.pi * f * t) + .5 * np.sin(2 * np.pi * f * 2.003 * t) * .4
    env = np.minimum(t / .25, 1) * np.minimum((d - t) / .25, 1)
    return (s / len(freqs) * env * v * .35).astype(np.float32)

def snare(v=1.0):
    n = int(.16 * SR); t = np.arange(n) / SR
    s = R.RNG.standard_normal(n) * np.exp(-t / .045) + .6 * np.sin(2 * np.pi * 190 * t) * np.exp(-t / .05)
    return (s * np.minimum(t / .001, 1) * v * .5).astype(np.float32)

def music(total=15.0):
    buf = np.zeros((int(total * SR) + SR, 2), np.float32)
    D = 50; beat = .5; st = .25
    prog = [(0, 'min'), (-4, 'maj'), (3, 'maj'), (-2, 'maj')]
    for b in range(6):                       # 0-12 s
        t0 = b * 2.0; off, q = prog[b % 4]; croot = D + off
        tones = [croot + 12 + x for x in R.CHORD[q]]
        tense = t0 >= 8.0
        put(buf, t0, pad([midi(n - 12) for n in tones], 2.0, 1.0), .5, .5)
        for s in range(8):                   # bajo en corcheas
            acc = 1.0 if s in (0, 3, 4, 6) else .55
            put(buf, t0 + s * st, bass(midi(croot - 24 if s % 4 != 3 else croot - 17), .22), .8 * acc, .8 * acc)
        for s in range(16):                  # arpegio de pluck en semicorcheas, suave
            if b == 0 and s % 2: continue
            tn = tones[[0, 1, 2, 1][s % 4]]
            put(buf, t0 + s * st / 2, pluck(midi(tn + (12 if s % 8 >= 4 else 0)), .16), .20, .15)
        if not tense:
            for bt in range(4):
                if b == 0 and bt % 2: continue
                put(buf, t0 + bt * beat, kick(.7), .8)
            for s in (1, 3, 5, 7):
                put(buf, t0 + s * st, noise_hit(.04, .012, True, .24), .5, .7)
            if b >= 1:
                for bt in (1, 3): put(buf, t0 + bt * beat, snare(.7), .6, .6)
            if b >= 2:
                for k, d in enumerate([5, None, 6, 7, None, 6, 5, None]):
                    if d is None: continue
                    put(buf, t0 + k * st, marimba(midi(R.pent_note(D + 12, R.PENT_MIN, d)), .35), .32, .26)
        else:                                # 8-12 s: tension, pulso que se acelera, sin bombo
            for s in range(8):
                put(buf, t0 + s * st, noise_hit(.04, .012, True, .12 + .03 * (t0 - 8) + .02 * s), .5, .7)
            if t0 >= 10.0:
                for k in range(8): put(buf, t0 + k * st, snare(.18 + .07 * k), .6, .6)
    for k in range(4):                       # redoble final 11.0-12.0 en semicorcheas
        for j in range(4):
            put(buf, 11.0 + k * .25 + j * .0625, snare(.25 + .05 * (k * 4 + j)), .6, .6)
    put(buf, 11.5, kick(.6), .8); put(buf, 11.75, kick(.7), .8)
    # 12.25 anacrusa; 12.5-15 resolucion en Fa mayor
    put(buf, 12.25, glock(midi(D + 27), .4), .4, .4)
    prog2 = [(3, 'maj'), (-2, 'maj'), (3, 'maj')]
    for i, (off, q) in enumerate(prog2):
        t0 = 12.5 + i * 0.5 * 1; croot = D + off
        tones = [croot + 12 + x for x in R.CHORD[q]]
        put(buf, t0, bass(midi(croot - 24), .45), .9)
        if i < 3: put(buf, t0, kick(.8), .85)
        for tn in tones: put(buf, t0 + .25, pluck(midi(tn), .2), .28, .24)
    put(buf, 14.0, kick(.9), .9)
    for i, n in enumerate([53, 57, 60, 65, 69]):   # acorde final de Fa
        put(buf, 14.0 + i * .01, glock(midi(n), 1.0), .26, .26)
        put(buf, 14.0 + i * .01, pad([midi(n - 12)], 1.0, 1.0), .35, .35)
    out = buf[:int(total * SR)]
    n = int(.4 * SR); out[-n:] *= np.linspace(1, 0, n)[:, None] ** 1.5
    return out

def logo_hit(i):
    d = 1.0 if i < 3 else 1.4
    n = int(d * SR); t = np.arange(n) / SR
    low = np.sin(2 * np.pi * (55 + 70 * np.exp(-t * 18)) * t) * np.exp(-t / .22)
    f = {1: 698.5, 2: 880.0, 3: 1046.5}[i]
    hi = (np.sin(2 * np.pi * f * t) * np.exp(-t / .4) + .35 * np.sin(2 * np.pi * f * 2.76 * t) * np.exp(-t / .15))
    s = low * .9 + hi * .45 * (1 + .3 * i)
    s *= np.minimum(t / .001, 1) * np.minimum((d - t) / .05, 1)
    return (s / np.abs(s).max() * .5).astype(np.float32)

EV = [  # (t, sfx, db, nota)
    (0.00, 'boom', -2, 'gancho: dialogo'), (0.40, 'pop_alto', -3, 'pop-out del dialogo'),
    (1.75, 'whoosh_corto', -4, 'mascara circular'), (1.95, 'whoosh', -3, 'celular del alumno entra'),
    (2.40, 'pop', -2, 'chip del link aterriza'), (3.50, 'boom', -4, 'flash'), (3.55, 'pop_alto', -3, 'marcador'),
    (4.76, 'whoosh', -3, 'whip al calendario'),
    (5.25, 'click', -2, 'toca el dia'), (5.50, 'click', -6, 'horas'), (6.00, 'click', -6, 'apartar'), (6.25, 'click', -2, 'toca Apartar'),
    (6.30, 'whoosh_corto', -5, 'mascara circular'), (6.50, 'pop', -2, 'Listo'),
    (7.00, 'pop', -6, 'otra vez'), (7.25, 'click', -2, 'toca el dia'), (7.50, 'click', -6, 'horas'), (8.00, 'click', -6, 'apartar'),
    (8.25, 'click', -2, 'toca Apartar'), (8.30, 'whoosh_corto', -5, 'mascara circular'), (8.50, 'pop', -2, 'Listo'),
    (8.70, 'whoosh', -3, 'whip al instructor'), (9.00, 'boom', -5, 'Tu solo apruebas'),
    (8.10, 'riser', -4, 'tension hasta 12.0'),
    (11.75, 'click', 1, 'toca Aprobar'),
    (12.267, 'boom', 1, 'flash: impacto'),
    (12.50, 'LOGO1', 0, 'logo'), (13.00, 'LOGO2', 0, 'Clase al Volante'), (14.00, 'LOGO3', 1, 'CTA'),
]

def main():
    total = 15.0
    mus = music(total)
    cache = {}
    sfx = np.zeros((int(total * SR) + SR, 2), np.float32)
    for t, nm, db, _ in EV:
        if nm.startswith('LOGO'):
            if nm not in cache: cache[nm] = logo_hit(int(nm[-1]))
        elif nm not in cache: cache[nm] = read_wav(os.path.join(LIB, nm + '.wav'), mono=True)
        put(sfx, t, cache[nm] * 10 ** (db / 20), 1.0)
    sfx = sfx[:int(total * SR)]
    s0, s1 = 12.0, 12.25; r = int(.003 * SR); i0, i1 = int(s0 * SR), int(s1 * SR)
    for arr in (mus, sfx):
        arr[i0 - r:i0] *= np.linspace(1, 0, r)[:, None]; arr[i0:i1] = 0
    pm = os.path.join(OUT, 'musica.wav'); ps = os.path.join(OUT, 'sfx.wav')
    write_wav(pm, mus); write_wav(ps, sfx)
    Im = medir(pm)[0]; gm = -17 - Im; gs = 3
    fc = f'[0:a]volume={gm:.3f}dB[m];[1:a]volume={gm + gs:.3f}dB[s];[m][s]amix=inputs=2:normalize=0:duration=first[o]'
    mix = os.path.join(OUT, 'mezcla.wav')
    run(['ffmpeg', '-v', 'error', '-y', '-i', pm, '-i', ps, '-filter_complex', fc, '-map', '[o]', '-c:a', 'pcm_f32le', mix])
    I0 = medir(mix)[0]; gain = -14 - I0; techo = -1.5 - .9
    fin = os.path.join(OUT, 'final.m4a')
    for it in range(8):
        lim = 10 ** (techo / 20)
        run(['ffmpeg', '-v', 'error', '-y', '-i', mix, '-af', f'volume={gain:.3f}dB,alimiter=limit={lim:.4f}:attack=3:release=40:level=0,aresample={SR}',
             '-ac', '2', '-ar', str(SR), '-c:a', 'aac', '-b:a', '192k', fin])
        I1, tp1, _, _ = medir(fin); print(f'intento {it}: {I1:.2f} LUFS {tp1:.2f} dBTP')
        if tp1 <= -1.5 and abs(I1 + 14) <= .3: break
        if tp1 > -1.5: techo -= (tp1 + 1.5) + .1
        if abs(I1 + 14) > .3: gain += -14 - I1
    vid = os.path.join(HERE, 'cav-promo-15s-mudo.mp4'); o = os.path.join(HERE, 'cav-promo-15s.mp4')
    run(['ffmpeg', '-v', 'error', '-y', '-i', vid, '-i', fin, '-map', '0:v:0', '-map', '1:a:0', '-c:v', 'copy', '-c:a', 'copy', '-shortest', '-movflags', '+faststart', o])
    I, tp, S, M = medir(o)
    print(f'{o}: {I:.2f} LUFS, {tp:.2f} dBTP, {dur(o):.3f} s')
    x = read_wav(o, mono=True); seg = x[int(12.01 * SR):int(12.24 * SR)]
    print('silencio 12.0-12.25 pico dBFS', 20 * np.log10(np.abs(seg).max() + 1e-9))

if __name__ == '__main__':
    main()
