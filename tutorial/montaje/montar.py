# Montaje del video tutorial de Clase al Volante (ffmpeg + ASS). Adaptado de DinoTask. Uso:
#   python montar.py act                  -> prepara E19x (E19 sin salidas a WhatsApp + E19c) y mide actividad (act.json)
#   python montar.py plan                 -> imprime el plan de cortes por escena
#   python montar.py seg [E03 ...]        -> clips de telefono recortados/acelerados (intermedios)
#   python montar.py render h|v [E03 ...] -> escenas con maquetacion final
#   python montar.py unir h|v             -> une escenas + audio de la voz normalizado (SIEMPRE regenera la voz)
#   python montar.py extras               -> capitulos.txt + escenas.json (tiempos reales para ritmo.py) + contacto
# Variables de entorno (para pruebas): CAV_ROOT (carpeta con voz/ y salida/), CAV_IDS="E04,E12", CAV_BAJA=1 (prioridad baja).
import json, math, os, re, subprocess, sys
from PIL import Image, ImageDraw, ImageFont

T = "C:/Users/Carlos Tamayo/Documents/01 Proyectos IA/the-architect-app/the-architect/apps/clase-al-volante/tutorial"
M = T + "/montaje"
R = os.environ.get("CAV_ROOT", T).replace("\\", "/")
SHARED = M + "/tmp"                       # act.json, E19x.mp4 (no dependen de la voz)
TMP = SHARED if R == T else R + "/tmp"    # intermedios que si dependen de la voz
VOZD = R + "/voz"
OUT = R + "/salida"
GRAB = T + "/grabacion"
FPS = 30
LEAD, TAIL = 0.15, 0.40
for d in (SHARED, TMP, OUT): os.makedirs(d, exist_ok=True)

if os.environ.get("CAV_BAJA"):
    try:
        import ctypes; ctypes.windll.kernel32.SetPriorityClass(ctypes.windll.kernel32.GetCurrentProcess(), 0x4000)  # BELOW_NORMAL, lo heredan los ffmpeg
    except Exception: pass
THREADS = ["-threads", "3"] if os.environ.get("CAV_BAJA") else []

ALL = [f"E{i:02d}" for i in range(1, 21)]
IDS = [i for i in os.environ.get("CAV_IDS", ",".join(ALL)).split(",") if i]
WEB = {f"E{i}" for i in range(12, 18)}    # escenas de la web del alumno (Chrome): se recorta la barra de direcciones
BAR_KEEP, BAR_CUT_TO = 118, 292           # se conserva la barra de estado (0-118) y se quita 118-292 (URL con token)
SRCH = {"n": 2424, "w": 2250}             # alto del clip de origen tras el recorte
PH = {"n": 1616, "w": 1500}               # alto del seg (720 de ancho)

def mp3len(id):
    return float(subprocess.check_output(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", f"{VOZD}/{id}.mp3"]))
def vlen(path):
    return float(subprocess.check_output(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", path]))

# ---- escenas: seccion y titulo desde guion.md
GUION = {}
cur = None
for line in open(T + "/guion.md", encoding="utf-8"):
    m = re.match(r"### (E\d\d) - (.+)", line.strip())
    if m: cur = m.group(1); GUION[cur] = {"sec": m.group(2).strip(), "titulo": ""}
    m = re.match(r"- TITULO EN PANTALLA: (.+)", line.strip())
    if m and cur: GUION[cur]["titulo"] = m.group(1).strip()

# ---- recortes por escena (segundos del clip de origen) segun NOTAS-grabacion.md, afinados mirando fotogramas
WIN = {
    "E04": [(6.7, None)],     # los primeros 6,6 s son la pantalla Cuenta con "Invita y gana"
}
# E19: sin las salidas a Chrome/WhatsApp (se conserva el aviso antes y al volver) + E19c (calendario) al final
E19_KEEP = [(0, 11.1), (28.6, 45.6), (55.7, None)]
SRC = lambda id: (SHARED + "/E19x.mp4") if id == "E19" else f"{GRAB}/{id}.mp4"
BLUR = {}   # (x, y, w, h, [(t1, t2)]) en pixeles del clip original; no hace falta: datos ficticios

def run(args, cwd=None):
    r = subprocess.run(args, capture_output=True, text=True, cwd=cwd or TMP)
    if r.returncode: print(" ".join(map(str, args))[:500]); print(r.stderr[-1500:]); sys.exit(1)

def prep_e19():
    f = SHARED + "/E19x.mp4"
    if os.path.exists(f): return
    d = vlen(f"{GRAB}/E19.mp4")
    keep = [(a, d if b is None else b) for a, b in E19_KEEP]
    sel = "+".join(f"between(t,{a},{b})" for a, b in keep)
    fc = (f"[0:v]fps=30,select='{sel}',setpts=N/(30*TB),setsar=1[a];[1:v]fps=30,setsar=1[b];[a][b]concat=n=2:v=1:a=0[o]")
    open(SHARED + "/E19x.fc", "w").write(fc)
    run(["ffmpeg", "-v", "error", "-y"] + THREADS + ["-i", f"{GRAB}/E19.mp4", "-i", f"{GRAB}/E19c.mp4", "-/filter_complex", SHARED + "/E19x.fc", "-map", "[o]",
         "-an", "-c:v", "libx264", "-preset", "veryfast", "-crf", "16", "-pix_fmt", "yuv420p", f], cwd=SHARED)

def medir_actividad():
    import numpy as np
    prep_e19(); out = {}
    for id in ALL:
        w, h = 90, 202
        p = subprocess.run(["ffmpeg", "-v", "error"] + THREADS + ["-i", SRC(id), "-vf", f"fps=10,scale={w}:{h},format=gray", "-f", "rawvideo", "-"], capture_output=True)
        a = np.frombuffer(p.stdout, np.uint8).reshape(-1, h, w).astype(np.int16)
        out[id] = [round(float(x), 2) for x in np.abs(np.diff(a, axis=0)).mean(axis=(1, 2))]
        print("act", id, len(a) / 10, flush=True)
    json.dump(out, open(SHARED + "/act.json", "w"))

def frames(sec): return math.ceil(sec * FPS - 1e-6)
def merge(iv):
    iv = sorted(iv); out = []
    for a, b in iv:
        if out and a <= out[-1][1] + 1e-6: out[-1][1] = max(out[-1][1], b)
        else: out.append([a, b])
    return out
PADS = [(4, 12), (3, 8), (2, 6), (1.5, 4.5), (1.2, 3.5), (1.0, 2.5), (0.8, 1.8), (0.6, 1.2), (0.5, 0.9), (0.4, 0.6),
        (0.3, 0.5), (0.25, 0.4), (0.2, 0.3)]
MAX_S = 1.8   # velocidad media maxima "bonita"; antes de pasar de aqui se cortan pausas, y como ultimo recurso la escena dura un poco mas que la voz

def plan(id, ACT, VOZ):
    T_ = LEAD + VOZ[id] + TAIL
    dsrc = vlen(SRC(id))
    wins = [(a, dsrc if b is None else b) for a, b in WIN.get(id, [(0, None)])]
    tot = sum(b - a for a, b in wins)
    act = ACT[id]
    ev = [(i + 1) / 10 for i, v in enumerate(act) if v > 0.5 and any(a - 0.1 <= (i + 1) / 10 <= b + 0.1 for a, b in wins)]
    if not ev:   # escena estatica (E01, E20): se recorta a la voz
        a = wins[0][0]; keep = [[a, a + min(tot, T_)]]
        return {"keep": keep, "speed": 1.0, "len": frames(T_) / FPS, "L": keep[0][1] - keep[0][0], "nota": "estatica"}
    if tot <= 1.15 * T_:
        s = min(max(tot / T_, 0.85), 1.15)
        return {"keep": [list(w) for w in wins], "speed": s, "len": frames(max(T_, tot / s)) / FPS, "L": tot, "nota": ""}
    best = None; last = None
    for pre, post in PADS:
        iv = []
        for te in ev:
            for a, b in wins:
                if a - post <= te <= b + pre: iv.append((max(a, te - pre), min(b, te + post)))
        k = merge(iv) or [list(w) for w in wins]
        Lk = sum(b - a for a, b in k); last = (Lk, k)
        if Lk <= MAX_S * T_ and (best is None or Lk > best[0]): best = (Lk, k)
    nota = ""
    if best is None:
        best = last; nota = "LARGA: ni con pausas cortadas cabe a 1,8x; sube a 2x y la escena dura mas que la voz"
    L, keep = best
    if L < 0.95 * T_:   # sobra voz: se alarga la ultima toma hacia el origen (pantalla quieta) en vez de ir lento
        extra = T_ - L; a, b = keep[-1]; nb = min(b + extra, dsrc); extra -= nb - b; keep[-1] = [a, nb]
        if extra > 0.05: a0, b0 = keep[0]; keep[0] = [max(a0 - extra, wins[0][0]), b0]
        keep = merge([tuple(k) for k in keep]); L = sum(b - a for a, b in keep)
    s = min(max(L / T_, 0.85), MAX_S if not nota else 2.0)
    ln = max(T_, L / s)
    return {"keep": keep, "speed": s, "len": frames(ln) / FPS, "L": L, "nota": nota}

def load_plan():
    ACT = json.load(open(SHARED + "/act.json"))
    VOZ = {i: mp3len(i) for i in IDS}
    return {i: plan(i, ACT, VOZ) for i in IDS}, VOZ

PLAN = VOZ = None
def ensure():
    global PLAN, VOZ
    if PLAN is None: PLAN, VOZ = load_plan()

def seg(id):
    ensure(); p = PLAN[id]; web = id in WEB
    ch = ["[0:v]fps=30[v0]"]; cur = "v0"
    if web:
        ch.append(f"[v0]split[wa][wb];[wa]crop=1080:{BAR_KEEP}:0:0[ta];[wb]crop=1080:{2424 - BAR_CUT_TO}:0:{BAR_CUT_TO}[tb];[ta][tb]vstack[w0]"); cur = "w0"
    for k, (x, y, w, h, rngs) in enumerate(BLUR.get(id, [])):
        en = "+".join(f"between(t,{a},{b})" for a, b in rngs)
        ch.append(f"[{cur}]split[s{k}a][s{k}b]"); ch.append(f"[s{k}b]crop={w}:{h}:{x}:{y},boxblur=40:4:20:4[bl{k}]")
        ch.append(f"[s{k}a][bl{k}]overlay={x}:{y}:enable='{en}'[b{k}]"); cur = f"b{k}"
    sel = "+".join(f"between(t,{a:.3f},{b:.3f})" for a, b in p["keep"])
    ph = PH["w" if web else "n"]
    ch.append(f"[{cur}]select='{sel}',setpts=N/({FPS}*TB),setpts=PTS/{p['speed']:.4f},fps={FPS},"
              f"scale=720:{ph}:flags=lanczos,tpad=stop_mode=clone:stop_duration=60,trim=duration={p['len']:.4f},setsar=1[o]")
    open(f"{TMP}/{id}_seg.fc", "w").write(";".join(ch))
    run(["ffmpeg", "-v", "error", "-y"] + THREADS + ["-i", SRC(id), "-/filter_complex", f"{TMP}/{id}_seg.fc", "-map", "[o]",
         "-an", "-c:v", "libx264", "-preset", "veryfast", "-crf", "14", "-pix_fmt", "yuv420p", f"{TMP}/{id}_seg.mp4"])

# ---------------- subtitulos / textos (ASS)
def ts_srt(s):
    h, m, r = s.split(":"); sec, ms = r.split(",")
    return int(h) * 3600 + int(m) * 60 + int(sec) + int(ms) / 1000
def ass_t(t):
    cs = int(round(t * 100)); h, cs = divmod(cs, 360000); m, cs = divmod(cs, 6000); s, cs = divmod(cs, 100)
    return f"{h}:{m:02}:{s:02}.{cs:02}"
def read_srt(id):
    txt = open(f"{VOZD}/{id}.srt", encoding="utf-8").read().strip()
    cues = []
    for blk in re.split(r"\n\s*\n", txt):
        ls = blk.strip().splitlines()
        a, b = ls[1].split(" --> ")
        cues.append((ts_srt(a), ts_srt(b), " ".join(ls[2:]).strip()))
    return cues
def two_lines(s, mx):
    if len(s) <= mx: return s
    w = s.split(" "); best = None
    for i in range(1, len(w)):
        a, b = " ".join(w[:i]), " ".join(w[i:])
        sc = abs(len(a) - len(b))
        if best is None or sc < best[0]: best = (sc, a, b)
    return best[1] + "\\N" + best[2]
def chunks(text, mx):
    words = text.split(); out = []; cur = ""
    for w in words:
        if len(cur) + len(w) + 1 > 2 * mx and cur: out.append(cur); cur = w
        else: cur = (cur + " " + w).strip()
    if cur: out.append(cur)
    return out
def sub_events(id, mx):
    ev = []; last = 0
    for a, b, t in read_srt(id):
        a = max(a, last - 0.0); b = max(b, a + 0.3)
        cs = chunks(t, mx); tot = sum(len(c) for c in cs); t0 = a
        for c in cs:
            t1 = t0 + (b - a) * len(c) / tot
            ev.append((t0 + LEAD, t1 + LEAD, two_lines(c, mx))); t0 = t1
        last = b
    return ev
def wrap_px(text, size, maxw, fontfile=M + "/fonts/jakarta_800.ttf"):
    f = ImageFont.truetype(fontfile, size); lines = []; cur = ""
    for x in text.split(" "):
        t = (cur + " " + x).strip()
        if f.getlength(t) > maxw and cur: lines.append(cur); cur = x
        else: cur = t
    lines.append(cur); return lines

# paleta de la app (ui/theme/Color.kt): primary 1767E0, onPrimaryContainer 001A45, background F8F9FF, menta DFF2EE/9EF2E3
def ass_c(hexrgb):
    r, g, b = hexrgb[0:2], hexrgb[2:4], hexrgb[4:6]
    return f"&H{b}{g}{r}&"
NAVY, BLUE, MINT, WHITE, MUTED = ass_c("001A45"), ass_c("1767E0"), ass_c("9EF2E3"), ass_c("FFFFFF"), ass_c("43474E")
FJ8, FJ6 = "Plus Jakarta Sans ExtraBold", "Plus Jakarta Sans SemiBold"

def labels(id):
    n = int(id[1:])
    if n == 1: return "CLASE AL VOLANTE · TUTORIAL COMPLETO"
    if n == 20: return "CIERRE"
    if 12 <= n <= 17: return "EN EL CELULAR DEL ALUMNO"
    return "EN TU APP DE INSTRUCTOR"

def make_ass(id, fmt):
    H = fmt == "h"; ensure()
    W, Hh = (1920, 1080) if H else (1080, 1920)
    mx = 46 if H else 25
    fs = 44 if H else 50
    head = f"""[Script Info]
ScriptType: v4.00+
PlayResX: {W}
PlayResY: {Hh}
WrapStyle: 2
ScaledBorderAndShadow: yes

[V4+ Styles]
Format: Name,Fontname,Fontsize,PrimaryColour,SecondaryColour,OutlineColour,BackColour,Bold,Italic,Underline,StrikeOut,ScaleX,ScaleY,Spacing,Angle,BorderStyle,Outline,Shadow,Alignment,MarginL,MarginR,MarginV,Encoding
Style: Sub,{FJ6},{fs},&H00FFFFFF,&H00FFFFFF,&H00602A0B,&H00000000,0,0,0,0,100,100,0,0,3,14,0,2,40,40,{24 if H else 40},1
Style: Txt,{FJ8},60,&H00000000,&H00000000,&H00000000,&H00000000,0,0,0,0,100,100,0,0,1,0,0,7,0,0,0,1

[Events]
Format: Layer,Start,End,Style,Name,MarginL,MarginR,MarginV,Effect,Text
"""
    ev = []; L = PLAN[id]["len"]
    for a, b, t in sub_events(id, mx):
        ev.append(f"Dialogue: 1,{ass_t(a)},{ass_t(min(b, L))},Sub,,0,0,0,,{t}")
    lab = labels(id); sec = GUION[id]["sec"]; titulo = GUION[id]["titulo"]
    def txt(x, y, size, color, text, an=7, font=FJ8):
        ev.append(f"Dialogue: 0,{ass_t(0)},{ass_t(L)},Txt,,0,0,0,,{{\\an{an}\\pos({x},{y})\\fn{font}\\fs{size}\\c{color}}}{text}")
    if H:
        X = 866; size = 104 if id == "E01" else 96
        lines = wrap_px(titulo, size, 1920 - X - 60)
        txt(X, 290, 40, BLUE, lab)
        txt(X, 360, size, NAVY, "\\N".join(lines))
        y = 360 + len(lines) * int(size * 1.25) + 24
        if id == "E20": txt(X, y, 40, MUTED, "Clase al Volante · Desarrollado por RyukCat · ryukcat.click", font=FJ6)
    else:
        size = 72
        lines = wrap_px(titulo, size, 980)
        if len(lines) > 2: size = 60; lines = wrap_px(titulo, size, 980)
        txt(540, 36, 36, MINT, lab, an=8)
        txt(540, 92, size, WHITE, "\\N".join(lines), an=8)
        if id == "E20": txt(540, 1790 - 150, 34, MINT, "Desarrollado por RyukCat · ryukcat.click", an=8, font=FJ6)
    open(f"{TMP}/{id}_{fmt}.ass", "w", encoding="utf-8").write(head + "\n".join(ev) + "\n")

# ---------------- fondos y marco
def lerp(c1, c2, t): return tuple(int(c1[i] + (c2[i] - c1[i]) * t) for i in range(3))
def make_art():
    import shutil; shutil.copytree(M + '/fonts', TMP + '/fonts', dirs_exist_ok=True)
    for name, size, c1, c2 in (("bg_h", (1920, 1080), (248, 249, 255), (223, 242, 238)), ("bg_v", (1080, 1920), (18, 85, 192), (9, 40, 100))):
        im = Image.new("RGB", size); px = ImageDraw.Draw(im)
        for y in range(size[1]): px.line([(0, y), (size[0], y)], fill=lerp(c1, c2, y / size[1]))
        im.save(f"{TMP}/{name}.png")
    def bezel(name, pw, ph, b, r):
        S = 2; W, Hh = (pw + 2 * b) * S, (ph + 2 * b) * S
        im = Image.new("RGBA", (W, Hh), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
        d.rounded_rectangle([0, 0, W - 1, Hh - 1], radius=(r + b) * S, fill=(11, 18, 32, 255))
        hole = Image.new("L", (W, Hh), 0); ImageDraw.Draw(hole).rounded_rectangle([b * S + 2, b * S + 2, W - b * S - 3, Hh - b * S - 3], radius=r * S, fill=255)
        a = im.getchannel("A"); a = Image.composite(Image.new("L", (W, Hh), 0), a, hole); im.putalpha(a)
        im.resize((pw + 2 * b, ph + 2 * b), Image.LANCZOS).save(f"{TMP}/{name}.png")
    for k, g in GEO.items(): bezel(f"bezel_{k}", g["pw"], g["ph"], g["b"], 34 if k[0] == "h" else 42)

GEO = {"h": dict(pw=406, ph=900, px=330, py=25, b=14), "hw": dict(pw=406, ph=846, px=330, py=52, b=14),
       "v": dict(pw=668, ph=1500, px=206, py=240, b=14), "vw": dict(pw=668, ph=1392, px=206, py=294, b=14)}
FADE = {"h": "0xEEF7F7", "v": "0x0E3F8F"}

def render(id, fmt):
    ensure(); make_ass(id, fmt)
    k = fmt + ("w" if id in WEB else ""); g = GEO[k]; L = PLAN[id]["len"]
    fd = f"fade=t=in:st=0:d=0.2:color={FADE[fmt]},fade=t=out:st={L - 0.2:.3f}:d=0.2:color={FADE[fmt]}"
    fc = (f"[2:v]scale={g['pw']}:{g['ph']}:flags=lanczos[ph];[0:v][ph]overlay={g['px']}:{g['py']}[a];"
          f"[a][1:v]overlay={g['px'] - g['b']}:{g['py'] - g['b']}[b];[b]ass={id}_{fmt}.ass:fontsdir=fonts,{fd},format=yuv420p[o]")
    ins = ["-loop", "1", "-framerate", "30", "-i", f"{TMP}/bg_{fmt}.png", "-loop", "1", "-framerate", "30", "-i", f"{TMP}/bezel_{k}.png", "-i", f"{TMP}/{id}_seg.mp4"]
    open(f"{TMP}/{id}_{fmt}.fc", "w").write(fc)
    run(["ffmpeg", "-v", "error", "-y"] + THREADS + ins + ["-/filter_complex", f"{TMP}/{id}_{fmt}.fc", "-map", "[o]", "-t", f"{L:.4f}", "-r", "30",
         "-an", "-c:v", "libx264", "-preset", "veryfast", "-crf", "20", "-pix_fmt", "yuv420p", f"{TMP}/{id}_{fmt}.mp4"])

def unir(fmt):
    ensure()
    lst = TMP + f"/lista_{fmt}.txt"
    open(lst, "w").write("".join(f"file '{TMP}/{i}_{fmt}.mp4'\n" for i in IDS))
    vid = TMP + f"/video_{fmt}.mp4"
    run(["ffmpeg", "-v", "error", "-y", "-f", "concat", "-safe", "0", "-i", lst, "-c", "copy", vid])
    aud = OUT + "/voz-normalizada.flac"
    wavs = []   # siempre regenerar: antes se reutilizaba una voz vieja en cache
    for i in IDS:
        w = f"{TMP}/{i}.wav"
        run(["ffmpeg", "-v", "error", "-y", "-i", f"{VOZD}/{i}.mp3", "-af", f"adelay={int(LEAD*1000)}:all=1,apad=whole_len={int(PLAN[i]['len']*48000)}",
             "-ar", "48000", "-ac", "1", "-t", f"{PLAN[i]['len']:.4f}", w]); wavs.append(w)
    open(TMP + "/lista_a.txt", "w").write("".join(f"file '{w}'\n" for w in wavs))
    run(["ffmpeg", "-v", "error", "-y", "-f", "concat", "-safe", "0", "-i", TMP + "/lista_a.txt", "-af", "loudnorm=I=-16:TP=-1.5:LRA=11", "-ar", "48000", aud])
    final = OUT + ("/clase-tutorial-16x9.mp4" if fmt == "h" else "/clase-tutorial-9x16.mp4")
    run(["ffmpeg", "-v", "error", "-y", "-i", vid, "-i", aud, "-map", "0:v", "-map", "1:a", "-c:v", "copy", "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", final])

CAPS = [("E01", "Qué es Clase al Volante"), ("E02", "Las láminas de bienvenida"), ("E03", "Tu pantalla de inicio"), ("E04", "Configura tu agenda"),
        ("E05", "Franjas y horarios"), ("E06", "Reglas: mínimo, tope y margen"), ("E07", "Tus vehículos"), ("E08", "Pico y placa"),
        ("E09", "Tus alumnos"), ("E10", "El link de agenda"), ("E11", "Calendario y avisos de hoy"), ("E12", "Lo que ve tu alumno: apartar una clase"),
        ("E17", "El alumno pide un cambio"), ("E18", "Tú apruebas las peticiones"), ("E20", "Resumen y cierre")]

def extras():
    ensure(); start = 0; starts = {}; esc = []
    for i in IDS:
        starts[i] = start; esc.append({"id": i, "inicio": round(start, 4), "dur": round(PLAN[i]["len"], 4)}); start += PLAN[i]["len"]
    json.dump(esc, open(OUT + "/escenas.json", "w"), indent=1)
    def f(t): t = int(t); return f"{t//60}:{t%60:02}"
    caps = [(n, starts[i]) for i, n in CAPS if i in starts]
    if caps and caps[0][1] != 0: caps[0] = (caps[0][0], 0)
    open(OUT + "/capitulos.txt", "w", encoding="utf-8").write("\n".join(f"{f(t)} {n}" for n, t in caps) + "\n")
    print("total", round(start, 1)); print(open(OUT + "/capitulos.txt", encoding="utf-8").read())

if __name__ == "__main__":
    cmd = sys.argv[1]; rest = sys.argv[2:]
    if cmd == "act": medir_actividad()
    elif cmd == "plan":
        ensure()
        for i in IDS:
            p = PLAN[i]; print(i, f"voz {VOZ[i]:.1f} len {p['len']:.1f} speed {p['speed']:.2f} L {p['L']:.1f} {p['nota']}", [[round(a, 1), round(b, 1)] for a, b in p["keep"]][:6])
    elif cmd == "seg":
        prep_e19()
        for i in (rest or IDS): seg(i); print("seg", i, flush=True)
    elif cmd == "render":
        make_art()
        for i in (rest[1:] or IDS): render(i, rest[0]); print("render", i, rest[0], flush=True)
    elif cmd == "unir": unir(rest[0])
    elif cmd == "extras": extras()
