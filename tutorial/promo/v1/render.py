"""Clase al Volante - promo 15 s (concepto B: el link se manda UNA vez). numpy + cv2 + PIL -> ffmpeg.
Motor basado en el de DinoTask promo v2. Todo depende solo del tiempo (determinista). 120 BPM, beat = 0.5 s, 30 fps.
Uso:  python render.py still 0.5 1.8 ...   (PNG en ..\\tmp\\still)
      python render.py full [a0 a1]        (video mudo)
      python render.py sheet               (hoja de contacto cada 0,25 s)
Fuentes: C:\\cav-promo\\src\\<clip>\\NNNNN.jpg (30 fps, ver extraer.sh).
"""
import cv2, numpy as np, math, os, sys, subprocess, functools
from PIL import Image, ImageDraw, ImageFont

W, H, FPS = 1080, 1920, 30
HERE = os.path.dirname(os.path.abspath(__file__))
SRC = r'C:\cav-promo\src'
FONT = os.path.join(HERE, '..', '..', 'montaje', 'fonts', 'jakarta_800.ttf')
ICON_FG = os.path.join(HERE, '..', '..', '..', 'app', 'src', 'main', 'res', 'drawable-xxxhdpi', 'ic_launcher_foreground.png')
CTA_TEXT = 'Gratis en Google Play'   # OJO: confirmar que la app esta publicada y sigue gratis

BLUE = (23, 103, 224); BLUE_L = (46, 130, 242)
NAVY = (0, 26, 69); NAVY_L = (9, 48, 108)
MINT = (158, 242, 227); WHITE = (255, 255, 255)
STYLES = {'blue': (BLUE, BLUE_L), 'navy': (NAVY, NAVY_L)}
STROKE_C = NAVY + (255,); SHADOW_C = (0, 10, 32, 255)
EPS = 1e-6

def clamp01(u): return max(0.0, min(1.0, u))
def lin(u): return clamp01(u)
def out_cubic(u): u = clamp01(u); return 1 - (1 - u) ** 3
def out_quint(u): u = clamp01(u); return 1 - (1 - u) ** 5
def out_expo(u): u = clamp01(u); return 1.0 if u >= 1 else 1 - 2 ** (-10 * u)
def in_cubic(u): u = clamp01(u); return u ** 3
def in_out(u): u = clamp01(u); return 3 * u * u - 2 * u ** 3
def out_back(u, s=1.70158):
    u = clamp01(u) - 1; return 1 + (s + 1) * u ** 3 + s * u ** 2
EASE = dict(lin=lin, out_expo=out_expo, in_cubic=in_cubic, in_out=in_out, out_cubic=out_cubic)

# ---------------------------------------------------------------- fuentes de video (con saneado)
_ranges = {}
for c in os.listdir(SRC):
    ids = sorted(int(f[:5]) for f in os.listdir(SRC + '\\' + c) if f.endswith('.jpg'))
    _ranges[c] = (ids[0], ids[-1])
BAR_CLIPS = {'a12h', 'a12o', 'a16', 'a16l'}   # Chrome con barra de direcciones (lleva el token): se tapa con el azul de la pagina

@functools.lru_cache(maxsize=24)
def _load(c, i):
    img = cv2.cvtColor(cv2.imread(f'{SRC}\\{c}\\{i:05d}.jpg'), cv2.COLOR_BGR2RGB)
    if c in BAR_CLIPS:
        img[142:300] = img[100, 540]
    if c == 'a10':   # telefono demo de la lista de reservas: se desenfoca
        img[2285:2424] = cv2.GaussianBlur(img[2285:2424], (0, 0), 28)
    return img

def src(c, t):
    lo, hi = _ranges[c]
    return _load(c, max(lo, min(hi, int(round(t * 30)))))

# ---------------------------------------------------------------- poses del celular
BASE0 = dict(sc=.60, fx=540, fy=1212, px=540, py=1130, rx=7., ry=-14., rz=-3.)
SW = [(5., 13., 2.), (-6., -11., -2.5), (9., 9., 0.), (5., -7., 0.), (7., -14., -3.), (-4., 12., 2.5)]
AP = (773., 1666.)     # boton Aprobar (E18) en coordenadas del video de origen
KEYS = [
    (0.0, dict(sc=.47, py=1190, rx=14., ry=-42., rz=-14.), 0, 'lin'),
    (0.0, dict(sc=.60, py=1130, rx=7., ry=-14., rz=-3.), 0.40, 'out_expo'),
]
for k in range(1, 20):                       # un giro suave en cada beat
    t = 0.5 * k
    if t >= 10.0: break
    if t in (2.0, 5.0, 9.0): continue
    r = SW[k % len(SW)]; KEYS.append((t, dict(rx=r[0], ry=r[1], rz=r[2]), 0.30, 'out_expo'))
KEYS += [
    (2.0, dict(px=1500, rx=8., ry=-36., rz=6.), 0, 'lin'),             # celular del alumno entra por la derecha
    (2.0, dict(px=540, rx=6., ry=12., rz=2.), 0.38, 'out_expo'),
    (3.5, dict(sc=.64), 0.2, 'out_expo'),
    (5.0, dict(sc=.60, py=1130, rx=6., ry=-10., rz=-2.), 0.0, 'lin'),
    (9.0, dict(sc=.47, py=1190, rx=12., ry=30., rz=8.), 0, 'lin'),      # celular del instructor (entra con la whip)
    (9.0, dict(sc=.60, py=1130, rx=6., ry=-11., rz=-2.), 0.38, 'out_expo'),
    (10.0, dict(sc=.72, fx=AP[0], fy=AP[1], px=560, py=1060, rx=3., ry=-6., rz=-1.), 0.40, 'out_expo'),
    (10.75, dict(sc=1.0, px=560, py=1020, rx=0., ry=0., rz=0.), 0.35, 'out_expo'),
    (11.25, dict(sc=1.75, px=560, py=1010), 0.50, 'out_expo'),
]
KEYS.sort(key=lambda k: k[0])

def _track(t):
    cur = dict(BASE0); cur.update(dict(sc=.47, py=1190))
    for T, tg, dur, e in KEYS:
        if t < T - EPS: break
        if dur == 0 or t >= T + dur - EPS:
            cur.update(tg)
        else:
            u = EASE[e]((t - T) / dur); new = dict(cur)
            for k, v in tg.items(): new[k] = cur[k] + (v - cur[k]) * u
            cur = new; break
    return cur

def pose(t):
    p = _track(t)
    if p['sc'] < 0.8:
        p = dict(p); p['py'] += 10 * math.sin(2 * math.pi * t / 2.2)
        p['rz'] += .7 * math.sin(2 * math.pi * t / 2.2 + 1); p['ry'] += 2 * math.sin(2 * math.pi * t / 3.0)
    return p

# ---------------------------------------------------------------- fondo plano
CIRC = [(150, 300, 330, 40, 30, .9, 0.), (950, 760, 250, 50, 40, .7, 1.7), (200, 1380, 300, 45, 35, .8, 3.1),
        (900, 1720, 380, 40, 40, .6, 4.4)]
def background(t, style):
    base, light = STYLES[style]
    img = np.empty((H, W, 3), np.uint8); img[:] = base
    for x0, y0, r, ax, ay, w, ph in CIRC:
        cv2.circle(img, (int(x0 + ax * math.cos(w * t + ph)), int(y0 + ay * math.sin(w * t * .8 + ph))), r, light, -1, cv2.LINE_AA)
    cv2.circle(img, (int(540 + 60 * math.sin(t * .5)), 1000), 560 + int(14 * math.sin(t * 1.0)), light, 12, cv2.LINE_AA)
    return img

# ---------------------------------------------------------------- celular
def _sdf_alpha(pw, ph, w, h, rad):
    yy, xx = np.mgrid[0:ph, 0:pw].astype(np.float32)
    qx = np.abs(xx + .5 - pw / 2) - (w / 2 - rad); qy = np.abs(yy + .5 - ph / 2) - (h / 2 - rad)
    d = np.hypot(np.maximum(qx, 0), np.maximum(qy, 0)) + np.minimum(np.maximum(qx, qy), 0) - rad
    return np.clip(.5 - d, 0, 1)

@functools.lru_cache(maxsize=48)
def _masks(sw):
    sh = int(round(sw * 2424 / 1080)); b = max(6, int(round(sw * .036))); pw, ph = sw + 2 * b, sh + 2 * b
    R = pw * .125; r = R - b
    outer = _sdf_alpha(pw, ph, pw, ph, R)
    inner = _sdf_alpha(pw, ph, pw - 5, ph - 5, R - 2.5)
    scr = _sdf_alpha(pw, ph, sw, sh, r)
    return sh, b, pw, ph, outer, outer - inner, scr

def _project(pw, ph, cx, cy, rx, ry, rz, f=2200.):
    ar, br, gr = map(math.radians, (rx, ry, rz)); out = []
    for x, y in [(-pw / 2, -ph / 2), (pw / 2, -ph / 2), (pw / 2, ph / 2), (-pw / 2, ph / 2)]:
        x1 = x * math.cos(gr) - y * math.sin(gr); y1 = x * math.sin(gr) + y * math.cos(gr)
        x2 = x1 * math.cos(br); z2 = -x1 * math.sin(br)
        y3 = y1 * math.cos(ar) - z2 * math.sin(ar); z3 = y1 * math.sin(ar) + z2 * math.cos(ar)
        s = f / (f + z3); out.append((cx + x2 * s, cy + y3 * s))
    return np.float32(out)

def draw_screen(canvas, img, p):
    sc = p['sc']; cx = p['px'] - (p['fx'] - 540) * sc; cy = p['py'] - (p['fy'] - 1212) * sc
    if sc >= 1.03 and abs(p['rx']) + abs(p['ry']) + abs(p['rz']) < .01:
        M = np.float32([[sc, 0, cx - 540 * sc], [0, sc, cy - 1212 * sc]])
        out = cv2.warpAffine(img, M, (W, H), flags=cv2.INTER_CUBIC if sc > 1.0 else cv2.INTER_LINEAR, borderMode=cv2.BORDER_REPLICATE)
        canvas[:] = out
        return lambda x, y: (cx + (x - 540) * sc, cy + (y - 1212) * sc)
    sw = int(round(540 * sc)) * 2
    sh, b, pw, ph, outer, rim, scr = _masks(sw)
    content = cv2.resize(img, (sw, sh), interpolation=cv2.INTER_AREA)
    lay = np.empty((ph, pw, 3), np.float32); lay[:] = (14, 16, 24)
    lay += rim[..., None] * (np.float32((84, 96, 120)) - lay)
    pad = np.zeros((ph, pw, 3), np.float32); pad[b:b + sh, b:b + sw] = content
    lay = lay * (1 - scr[..., None]) + pad * scr[..., None]
    lay = np.clip(lay, 0, 255).astype(np.uint8)
    rgba = np.dstack([lay, np.clip(outer * 255, 0, 255).astype(np.uint8)])
    dst = _project(pw, ph, cx, cy, p['rx'], p['ry'], p['rz'])
    src_q = np.float32([[0, 0], [pw, 0], [pw, ph], [0, ph]])
    x0 = int(max(0, math.floor(dst[:, 0].min()) - 60)); x1 = int(min(W, math.ceil(dst[:, 0].max()) + 60))
    y0 = int(max(0, math.floor(dst[:, 1].min()) - 60)); y1 = int(min(H, math.ceil(dst[:, 1].max()) + 60))
    if x1 <= x0 or y1 <= y0: return lambda x, y: (0, 0)
    M = cv2.getPerspectiveTransform(src_q, dst - np.float32([x0, y0]))
    wr = cv2.warpPerspective(rgba, M, (x1 - x0, y1 - y0), flags=cv2.INTER_LINEAR)
    a = wr[..., 3:4].astype(np.float32) / 255
    reg = canvas[y0:y1, x0:x1].astype(np.float32)
    sh_a = np.zeros_like(a); dx, dy = 26, 34
    sh_a[dy:, dx:] = a[:a.shape[0] - dy, :a.shape[1] - dx]
    reg = reg * (1 - .36 * sh_a)
    reg = reg * (1 - a) + wr[..., :3].astype(np.float32) * a
    canvas[y0:y1, x0:x1] = np.clip(reg, 0, 255).astype(np.uint8)
    Mf = cv2.getPerspectiveTransform(src_q, dst)
    def to_canvas(x, y):
        v = Mf @ np.float64([b + x * sw / 1080, b + y * sw / 1080, 1]); return v[0] / v[2], v[1] / v[2]
    return to_canvas

# ---------------------------------------------------------------- compositing util
def over(canvas, rgba, x, y, alpha=1.0):
    h, w = rgba.shape[:2]; x, y = int(round(x)), int(round(y))
    x0, y0 = max(0, x), max(0, y); x1, y1 = min(W, x + w), min(H, y + h)
    if x1 <= x0 or y1 <= y0: return
    s = rgba[y0 - y:y1 - y, x0 - x:x1 - x]
    a = s[..., 3:4].astype(np.float32) / 255 * alpha
    reg = canvas[y0:y1, x0:x1].astype(np.float32)
    canvas[y0:y1, x0:x1] = np.clip(reg * (1 - a) + s[..., :3].astype(np.float32) * a, 0, 255).astype(np.uint8)

def scale_sprite(spr, s, ang=0.0):
    h, w = spr.shape[:2]; nw, nh = max(2, int(w * s + .5)), max(2, int(h * s + .5))
    if ang == 0:
        return cv2.resize(spr, (nw, nh), interpolation=cv2.INTER_AREA if s < 1 else cv2.INTER_CUBIC)
    L = int(math.hypot(nw, nh)) + 4
    M = cv2.getRotationMatrix2D((w / 2, h / 2), ang, s); M[0, 2] += L / 2 - w / 2; M[1, 2] += L / 2 - h / 2
    return cv2.warpAffine(spr, M, (L, L), flags=cv2.INTER_CUBIC)

def over_center(canvas, spr, cx, cy, s=1.0, ang=0.0, alpha=1.0):
    o = scale_sprite(spr, s, ang); over(canvas, o, cx - o.shape[1] / 2, cy - o.shape[0] / 2, alpha)

# ---------------------------------------------------------------- stickers (recortes de la pantalla y graficos)
def rounded_crop(c, i, box, rad):
    im = _load(c, i); x0, y0, x1, y1 = box
    crop = im[y0:y1, x0:x1]; h, w = crop.shape[:2]
    a = (_sdf_alpha(w, h, w, h, rad) * 255).astype(np.uint8)
    return np.dstack([crop, a])

def make_link_chip():
    f = ImageFont.truetype(FONT, 84); text = 'tu link'
    asc, desc = f.getmetrics(); tw = int(f.getlength(text)); ic = 150
    w = ic + tw + 120; h = 170; SH = 12
    im = Image.new('RGBA', (w + SH, h + SH), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.rounded_rectangle([SH, SH, w + SH, h + SH], radius=h // 2, fill=SHADOW_C)
    d.rounded_rectangle([0, 0, w, h], radius=h // 2, fill=MINT + (255,), outline=WHITE + (255,), width=6)
    cx, cy = 40 + ic // 2, h // 2    # cadena: dos eslabones
    d.rounded_rectangle([cx - 62, cy - 22, cx + 8, cy + 22], radius=22, outline=NAVY + (255,), width=12)
    d.rounded_rectangle([cx - 8, cy - 22, cx + 62, cy + 22], radius=22, outline=NAVY + (255,), width=12)
    d.text((40 + ic + 20, h / 2 + 2), text, font=f, fill=NAVY + (255,), anchor='lm')
    return np.asarray(im)

def make_bookmark():
    w, h, m = 300, 420, 10
    im = Image.new('RGBA', (w + 30, h + 30), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    pts = [(m, 30), (w - m, 30), (w - m, h - 10), (w / 2, h - 110), (m, h - 10)]
    sh = [(x + 14, y + 16) for x, y in pts]
    d.polygon(sh, fill=SHADOW_C)
    d.polygon(pts, fill=MINT + (255,), outline=WHITE + (255,))
    d.line(pts + [pts[0]], fill=WHITE + (255,), width=12, joint='curve')
    cx, cy = w // 2, 150    # cadena navy dentro
    d.rounded_rectangle([cx - 78, cy - 28, cx + 10, cy + 28], radius=28, outline=NAVY + (255,), width=15)
    d.rounded_rectangle([cx - 10, cy - 28, cx + 78, cy + 28], radius=28, outline=NAVY + (255,), width=15)
    # check
    d.line([(cx - 52, cy + 100), (cx - 14, cy + 138), (cx + 56, cy + 62)], fill=NAVY + (255,), width=20, joint='curve')
    return np.asarray(im)

CHIP = make_link_chip(); BOOK = make_bookmark()
DIALOG = rounded_crop('a10', 55, (112, 495, 968, 1790), 70)
LISTO = rounded_crop('a16l', 30, (40, 1105, 1040, 1630), 44)
STICKERS = {'dialog': DIALOG, 'listo': LISTO}

@functools.lru_cache(maxsize=300)
def _sticker(name, scq, ow):
    s = scq / 100.0; arr = STICKERS[name]
    d = scale_sprite(arr, s); k = max(3, int(ow * s)); m = k + 6
    pad = np.zeros((d.shape[0] + 2 * m, d.shape[1] + 2 * m, 4), np.uint8); pad[m:-m, m:-m] = d
    al = pad[..., 3]
    ker = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (2 * k + 1,) * 2)
    ol = cv2.dilate(al, ker); ol = cv2.GaussianBlur(ol, (0, 0), .8)
    out = np.zeros_like(pad); out[..., :3] = 255; out[..., 3] = ol
    a = pad[..., 3:4].astype(np.float32) / 255
    out[..., :3] = (pad[..., :3] * a + out[..., :3] * (1 - a)).astype(np.uint8)
    out[..., 3] = np.maximum(ol, pad[..., 3])
    return out

class Pop:
    """Recorte que sale del celular hacia la camara (pop-out), rebota y se queda; luego vuelve a entrar."""
    def __init__(s, name, src_xy, t0, t_hold, t_end, target, s1, shots, ow=12):
        s.name, s.src_xy, s.t0, s.t_hold, s.t_end, s.target, s.s1, s.shots, s.ow = name, src_xy, t0, t_hold, t_end, target, s1, shots, ow
    def p(s, t):
        if t < s.t0 - EPS or t >= s.t_end: return 0.0
        if t < s.t_hold: return out_back((t - s.t0) / .36, 2.0)
        return 1 - in_cubic((t - s.t_hold) / max(EPS, s.t_end - s.t_hold))
    def draw(s, canvas, t, to_c, sc):
        p = s.p(t)
        if p <= 0.001 or to_c is None: return
        ax, ay = to_c(*s.src_xy)
        s0 = sc * 0.85; s_ = s0 + (s.s1 - s0) * p
        bob = 8 * math.sin(2 * math.pi * (t - s.t0) / 1.0) * min(1, p)
        cx = ax + (s.target[0] - ax) * p; cy = ay + (s.target[1] - ay) * p + bob
        spr = _sticker(s.name, int(round(s_ * 100 / 2)) * 2, s.ow)
        sh = np.zeros_like(spr); sh[..., :3] = (0, 10, 32); sh[..., 3] = (spr[..., 3].astype(np.float32) * .5).astype(np.uint8)
        off = 22 * p
        over_center(canvas, sh, cx + off * .7, cy + off, 1.0)
        over_center(canvas, spr, cx, cy, 1.0)

POPS = [
    Pop('dialog', (540, 1142), 0.40, 1.65, 1.82, (500, 1075), .72, (1,)),
    Pop('listo', (540, 1368), 6.5, 6.85, 7.0, (500, 1000), .84, (43,)),
    Pop('listo', (540, 1368), 8.5, 8.85, 8.99, (500, 1000), .84, (47,)),
]

def draw_sprite_anim(canvas, spr, t, t0, t_end, a, b, ang0, ang1, s1=1.0, hold=None):
    """Sprite suelto que viaja de a a b con rebote y giro (chip del link, marcador)."""
    if t < t0 - EPS or t >= t_end: return
    u = (t - t0)
    k = clamp01(u / .45); e = out_cubic(k)
    x = a[0] + (b[0] - a[0]) * e; y = a[1] + (b[1] - a[1]) * e - 140 * math.sin(math.pi * k) * (1 - k)
    ang = ang0 + (ang1 - ang0) * e
    sc = s1 * (.35 + .65 * out_back(clamp01(u / .32), 1.8))
    if hold is not None and t >= hold: sc *= max(0.0, 1 - in_cubic((t - hold) / (t_end - hold)))
    sh = np.zeros_like(spr); sh[..., :3] = (0, 10, 32); sh[..., 3] = (spr[..., 3].astype(np.float32) * .35).astype(np.uint8)
    over_center(canvas, sh, x + 16, y + 20, sc, ang)
    over_center(canvas, spr, x, y, sc, ang)

# ---------------------------------------------------------------- tomas
START = {1: 0.0, 2: 2.0, 3: 3.5, 40: 5.0, 41: 5.5, 42: 6.0, 43: 6.5, 44: 7.0, 45: 7.5, 46: 8.0, 47: 8.5, 5: 9.0}
def ramp(u):  # rapido-lento-rapido sobre 0..1
    u = clamp01(u); return u + .10 * math.sin(2 * math.pi * u)

def shot_info(sh, t):
    d = t - START[sh]
    if sh == 1: return 'a10', 1.3 + d, 'navy'
    if sh == 2: return 'a12h', d, 'blue'
    if sh == 3: return 'a12h', 1.5 + d, 'navy'
    if sh == 40: return 'a12c', 0.2 + 1.4 * ramp(d / .5), 'blue'
    if sh == 41: return 'a12o', 0.2 + 1.2 * ramp(d / .5), 'blue'
    if sh == 42: return 'a16', 0.3 + d, 'blue'
    if sh == 43: return 'a16l', 0.3 + d, 'blue'
    if sh == 44: return 'a12c', 2.6 + 1.4 * ramp(d / .5), 'navy'
    if sh == 45: return 'a12o', 2.0 + 1.2 * ramp(d / .5), 'navy'
    if sh == 46: return 'a16', 1.6 + d, 'navy'
    if sh == 47: return 'a16l', 1.5 + d, 'navy'
    return 'a18', 0.1 + d * 0.9, 'navy'

def shot_at(t):
    s = 1
    for k, T in sorted(START.items(), key=lambda kv: kv[1]):
        if t >= T - EPS: s = k
    return s

TAPS = [(5.25, 40, (672, 1709)), (6.25, 42, (542, 1320)), (7.25, 44, (672, 1709)), (8.25, 46, (542, 1320)), (11.75, 5, AP)]
def draw_taps(canvas, t, sh, to_c):
    for T, s, pos in TAPS:
        if s != sh or t < T - EPS or t > T + .4 or to_c is None: continue
        u = (t - T) / .25; x, y = to_c(*pos)
        r = 30 + 90 * out_cubic(u); w = max(3, int(14 * (1 - clamp01(u) * .6)))
        cv2.circle(canvas, (int(x), int(y)), int(r), MINT, w, cv2.LINE_AA)

_yy, _xx = np.mgrid[0:H, 0:W].astype(np.float32)

def speed_lines(img, t, strength):
    rng = np.random.RandomState(11); n = 36
    ang = rng.rand(n) * 2 * math.pi; ph = rng.rand(n); r0 = rng.rand(n) * 220 + 420
    m = np.zeros((H, W), np.uint8)
    for i in range(n):
        q = (t * 5 + ph[i]) % 1.0
        a = r0[i] + q * 500; b = a + 140 + 300 * strength * (rng.rand() * .6 + .4)
        d = (math.cos(ang[i]), math.sin(ang[i]))
        cv2.line(m, (int(540 + d[0] * a), int(1000 + d[1] * a)), (int(540 + d[0] * b), int(1000 + d[1] * b)), 255, 4, cv2.LINE_AA)
    al = (m.astype(np.float32) / 255 * (.08 + .12 * strength))[..., None]
    return np.clip(img * (1 - al) + 255 * al, 0, 255).astype(np.uint8)

def world(t, sh):
    clip, st, bgs = shot_info(sh, t)
    p = pose(t)
    canvas = background(t, bgs)
    to_c = draw_screen(canvas, src(clip, st), p)
    for pp in POPS:
        if sh in pp.shots: pp.draw(canvas, t, to_c, p['sc'])
    if sh == 5 and 10.2 <= t < 12.25:
        canvas = speed_lines(canvas, t, clamp01((t - 10.2) / 1.8))
    draw_taps(canvas, t, sh, to_c)
    if sh == 2:   # el link viaja del instructor al alumno
        draw_sprite_anim(canvas, CHIP, t, 2.05, 3.5, (-120, 640), (560, 1180), -24, 6, 1.0, hold=3.3)
    if sh == 3:
        draw_sprite_anim(canvas, BOOK, t, 3.55, 5.0, (900, 1500), (770, 1030), 16, -6, 1.0, hold=4.8)
    return canvas, to_c

# ---------------------------------------------------------------- transiciones
def trans_circle(A, B, center, u):
    r = math.hypot(max(center[0], W - center[0]), max(center[1], H - center[1])) * 1.02 * out_cubic(u)
    m = np.zeros((H, W), np.uint8); cv2.circle(m, (int(center[0]), int(center[1])), int(r), 255, -1, cv2.LINE_AA)
    a = (m.astype(np.float32) / 255)[..., None]
    out = np.clip(A * (1 - a) + B * a, 0, 255).astype(np.uint8)
    if r > 4 and u < .98:
        cv2.circle(out, (int(center[0]), int(center[1])), int(r), MINT, 16, cv2.LINE_AA)
    return out

def trans_whip(A, B, u):
    strip = np.concatenate([A, B], axis=1)
    e = in_out(u); shift = int(round(W * e))
    speed = 6 * e * (1 - e)
    k = int(max(1, 260 * speed)) | 1
    if k > 1: strip = cv2.blur(strip, (k, 1))
    return np.ascontiguousarray(strip[:, shift:shift + W])

# ---------------------------------------------------------------- camara: punch al beat
PUNCH = {0.5: .03, 1.0: .04, 2.0: .05, 3.5: .06, 4.0: .03, 4.5: .03, 5.0: .05, 5.5: .05, 6.0: .05, 6.5: .05, 7.0: .06,
         7.5: .05, 8.0: .05, 8.5: .05, 9.0: .05, 9.5: .04, 10.0: .04}
def camera(img, t):
    s = 1.0
    for b, a in PUNCH.items():
        if t >= b - EPS and t - b < .6: s += a * math.exp(-(t - b) * 12)
    if s == 1.0: return img
    M = np.float32([[s, 0, (1 - s) * 540], [0, s, (1 - s) * 960]])
    return cv2.warpAffine(img, M, (W, H), flags=cv2.INTER_LINEAR, borderMode=cv2.BORDER_REPLICATE)

# ---------------------------------------------------------------- tipografia cinetica
@functools.lru_cache(maxsize=400)
def word_sprite(word, size, fill, font=FONT):
    f = ImageFont.truetype(font, size); st = max(4, int(size * .12)); SH = int(size * .08)
    asc, desc = f.getmetrics(); w = int(f.getlength(word)) + 2 * st + SH + 2; h = asc + desc + 2 * st + SH + 2
    im = Image.new('RGBA', (w, h), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.text((st + SH, st + SH), word, font=f, fill=SHADOW_C, stroke_width=st, stroke_fill=SHADOW_C)
    d.text((st, st), word, font=f, fill=fill + (255,), stroke_width=st, stroke_fill=STROKE_C)
    return np.asarray(im)

class Block:
    def __init__(s, lines, t_in, t_out, cy=390, maxsz=104):
        s.t_in, s.t_out, s.cy = t_in, t_out, cy
        size = maxsz
        while True:
            s.size = size; s.lh = int(size * 1.1); s.items = []; ok = True
            for li, line in enumerate(lines):
                sprs = [word_sprite(w, size, col) for w, _, col in line]
                gap = int(size * .16); wid = sum(sp.shape[1] for sp in sprs) + gap * (len(sprs) - 1)
                if wid > 860: ok = False
                x = 495 - wid / 2
                for (w, ti, col), sp in zip(line, sprs):
                    s.items.append((ti, sp, x + sp.shape[1] / 2, cy + (li - (len(lines) - 1) / 2) * s.lh)); x += sp.shape[1] + gap
            if ok or size < 60: break
            size -= 4
    def draw(s, canvas, t):
        if t < s.t_in - EPS or t >= s.t_out - EPS: return
        for ti, sp, cx, cy in s.items:
            if t < ti - EPS: continue
            age = (t - ti) * FPS; sc = 1 + .30 * (1 - out_quint(age / 4))
            over_center(canvas, sp, cx, cy, sc)

M_ = MINT
BLOCKS = [
    Block([[('¿A', 0, WHITE), ('quién', .25, WHITE), ('le', .5, WHITE)], [('mandas', .75, WHITE), ('el', 1.0, WHITE), ('link?', 1.25, M_)]], 0, 2.0),
    Block([[('Lo', 2.0, WHITE), ('mandas', 2.25, WHITE)], [('una', 2.5, M_), ('vez', 2.75, M_)]], 2.0, 3.5),
    Block([[('Él', 3.5, WHITE), ('lo', 3.75, WHITE)], [('guarda', 4.0, M_)]], 3.5, 5.0),
    Block([[('Y', 5.0, WHITE), ('aparta', 5.25, WHITE)], [('cuando', 5.5, WHITE), ('quiera', 5.75, M_)]], 5.0, 7.0),
    Block([[('Otra', 7.0, WHITE), ('vez.', 7.25, WHITE)], [('Y', 7.5, WHITE), ('otra.', 7.75, M_)]], 7.0, 9.0),
    Block([[('Tú', 9.0, WHITE), ('solo', 9.25, WHITE)], [('apruebas', 9.5, M_)]], 9.0, 12.25),
]

# ---------------------------------------------------------------- tarjeta final
def make_logo(size=440):
    fg = Image.open(ICON_FG).convert('RGBA'); n = fg.width
    yy, xx = np.mgrid[0:n, 0:n].astype(np.float32)
    k = np.clip((xx * 43 + yy * 108) / (43 * 43 + 108 * 108) / (n / 108.0) * (108 / 108.0), 0, 1)  # degradado 2176F3 -> 0A40A0
    c0 = np.float32((0x21, 0x76, 0xF3)); c1 = np.float32((0x0A, 0x40, 0xA0))
    bg = (c0 + (c1 - c0) * k[..., None]).astype(np.uint8)
    base = Image.fromarray(bg).convert('RGBA'); base.alpha_composite(fg)
    crop = base.crop((n // 2 - int(n * .31), n // 2 - int(n * .31), n // 2 + int(n * .31), n // 2 + int(n * .31)))  # zona visible del icono (72/108)
    crop = crop.resize((size, size), Image.LANCZOS)
    msk = Image.fromarray((_sdf_alpha(size, size, size, size, size * .24) * 255).astype(np.uint8))
    crop.putalpha(msk); return np.asarray(crop)
LOGO = make_logo(440)

def pill_sprite(text, size, bg, fg, pad=(52, 30)):
    f = ImageFont.truetype(FONT, size); asc, desc = f.getmetrics()
    w = int(f.getlength(text)) + 2 * pad[0]; h = asc + desc + 2 * pad[1] - int(size * .2); SH = 10
    im = Image.new('RGBA', (w + SH, h + SH), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.rounded_rectangle([SH, SH, w + SH, h + SH], radius=h // 2, fill=SHADOW_C)
    d.rounded_rectangle([0, 0, w, h], radius=h // 2, fill=bg + (255,))
    d.text((w / 2, h / 2 + 1), text, font=f, fill=fg + (255,), anchor='mm')
    return np.asarray(im)
PILL = pill_sprite(CTA_TEXT, 58, MINT, NAVY)

def card(t):
    u = t - 12.5
    img = np.empty((H, W, 3), np.uint8); img[:] = NAVY
    for x0, y0, r, ax, ay, w, ph in [(120, 380, 300, 30, 25, .8, 0.), (980, 1280, 340, 30, 40, .6, 2.), (200, 1740, 260, 40, 20, .9, 4.)]:
        cv2.circle(img, (int(x0 + ax * math.cos(w * t + ph)), int(y0 + ay * math.sin(w * t + ph))), r, NAVY_L, -1, cv2.LINE_AA)
    cv2.circle(img, (940, 330), 170, BLUE, -1, cv2.LINE_AA)
    if u >= 0:
        k = u / .42; sc = .30 + .70 * out_back(k, 1.2); ang = -38 * (1 - out_cubic(k))
        cv2.circle(img, (540, 640), int(300 * sc), BLUE, 14, cv2.LINE_AA)
        over_center(img, LOGO, 540, 640, sc, ang)
    for li, (words, y) in enumerate([([('Clase', 13.0), ('al', 13.17)], 1010), ([('Volante', 13.34)], 1150)]):
        sz = 150; sp = [(word_sprite(w, sz, MINT if w == 'Volante' else WHITE), ti) for w, ti in words]
        gap = 28; wid = sum(s.shape[1] for s, _ in sp) + gap * (len(sp) - 1); x = 495 - wid / 2
        for s, ti in sp:
            if t >= ti - EPS:
                age = (t - ti) * FPS; ss = 1 + .30 * (1 - out_quint(age / 4))
                over_center(img, s, x + s.shape[1] / 2, y, ss)
            x += s.shape[1] + gap
    if t >= 14.0 - EPS:
        e = out_expo((t - 14.0) / .30); off = (1 - e) * 1000
        over_center(img, PILL, 495 + off, 1320)
    return img

# ---------------------------------------------------------------- cuadro
FREEZE_T = 12.0 - 1 / FPS
def frame(t):
    if t >= 12.25 - EPS: return finish(card(t), t)
    te = min(t, FREEZE_T)
    if 1.8 - EPS <= te < 2.0 - EPS:
        A, tcA = world(te, 1); B, _ = world(te, 2)
        img = trans_circle(A, B, (540, 1130), (te - 1.8333) / .1667) if te >= 1.8333 - EPS else A
    elif 4.83 - EPS <= te < 5.0 - EPS:
        A, _ = world(te, 3); B, _ = world(te, 40)
        img = trans_whip(A, B, (te - 4.8333) / .1667)
    elif 6.33 - EPS <= te < 6.5 - EPS:
        A, tcA = world(te, 42); B, _ = world(te, 43)
        img = trans_circle(A, B, tcA(542, 1320), (te - 6.3333) / .1667)
    elif 8.33 - EPS <= te < 8.5 - EPS:
        A, tcA = world(te, 46); B, _ = world(te, 47)
        img = trans_circle(A, B, tcA(542, 1320), (te - 8.3333) / .1667)
    elif 8.76 - EPS <= te < 9.0 - EPS:
        A, _ = world(te, 47); B, _ = world(te, 5)
        img = trans_whip(A, B, (te - 8.7667) / .2333)
    else:
        img, _ = world(te, shot_at(te))
    img = camera(img, te)
    if te >= 10.9:   # banda azul marino solida tras el texto cuando la pantalla se hace grande
        a = .94 * min(1.0, (te - 10.9) * FPS / 4 + .25)
        img = img.copy(); reg = img[0:560].astype(np.float32); img[0:560] = np.clip(reg * (1 - a) + np.float32(NAVY) * a, 0, 255).astype(np.uint8)
    for b in BLOCKS: b.draw(img, te)
    return finish(img, t)

def finish(img, t):
    k = int(round(t * FPS))
    if k in (105, 106, 368, 369):   # flash blanco 2 cuadros: 3.5 s y 12.25 s
        a = 1.0 if k in (105, 368) else .65
        img = np.clip(img * (1 - a) + 255 * a, 0, 255).astype(np.uint8)
    return img

if __name__ == '__main__':
    od = os.path.join(HERE, '..', 'tmp', 'still'); os.makedirs(od, exist_ok=True)
    if sys.argv[1] == 'still':
        for a in sys.argv[2:]:
            t = float(a); Image.fromarray(frame(round(t * FPS) / FPS)).save(os.path.join(od, f'f{t:06.3f}.png'))
    elif sys.argv[1] == 'sheet':
        ts = [i * .25 for i in range(60)]; tw, th = 180, 320; cols = 10
        sh = Image.new('RGB', (cols * tw, 6 * th))
        for i, t in enumerate(ts):
            im = Image.fromarray(frame(round(t * FPS) / FPS)).resize((tw, th), Image.LANCZOS)
            ImageDraw.Draw(im).text((4, 4), f'{t:.2f}', fill=(255, 255, 0))
            sh.paste(im, ((i % cols) * tw, (i // cols) * th))
        sh.save(os.path.join(HERE, 'contacto.png'))
    else:
        out = os.path.join(HERE, 'cav-promo-15s-mudo.mp4')
        a0, a1 = (0, 450) if len(sys.argv) < 3 else (int(sys.argv[2]), int(sys.argv[3]))
        cmd = ['ffmpeg', '-y', '-v', 'error', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{W}x{H}', '-r', '30', '-i', '-',
               '-an', '-c:v', 'libx264', '-crf', '15', '-preset', 'medium', '-pix_fmt', 'yuv420p', '-r', '30', out]
        pr = subprocess.Popen(cmd, stdin=subprocess.PIPE)
        for n in range(a0, a1):
            pr.stdin.write(frame(n / FPS).tobytes())
            if n % 30 == 0: print(n, flush=True)
        pr.stdin.close(); pr.wait()
