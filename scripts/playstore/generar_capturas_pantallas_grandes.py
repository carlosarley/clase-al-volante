"""Capturas 16:9 de tablet 7", tablet 10", computador y Android XR para Play,
a partir de grande_* de PantallaGrandeCapturasTest.
"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageFilter

base = Path(__file__).resolve().parents[2]  # raíz del proyecto
raiz = base / "errores testers" / "ficha-play"
rob = base / "app/build/outputs/roborazzi"
fonts = base / "app/src/main/res/font"
F = lambda peso, t: ImageFont.truetype(str(fonts / f"jakarta_{peso}.ttf"), t)
CLARO, OSCURO = (33, 118, 243), (10, 64, 160)


def degradado(W, H):
    chico = Image.new("RGB", (64, 36))
    px = chico.load()
    for y in range(36):
        for x in range(64):
            t = x / 64 * 0.4 + y / 36 * 0.6
            px[x, y] = tuple(int(CLARO[i] + (OSCURO[i] - CLARO[i]) * t) for i in range(3))
    return chico.resize((W, H), Image.BILINEAR)


textos = {
    "1_inicio": ("Tu día, en orden", "Clase en curso, pendientes y Pico y Placa"),
    "2_calendario": ("Tu semana de un vistazo", "Clases de carro y moto por hora"),
    "3_alumno": ("Cada alumno, a la mano", "Avance del paquete y cuánto debe"),
    "4_pico_y_placa": ("Sal sin sorpresas", "Qué vehículo puede salir hoy"),
    "5_reservas": ("Ellos apartan, tú apruebas", "Tus alumnos reservan con un link"),
    "6_vehiculos": ("Tus carros y motos", "Placas y Pico y Placa en un lugar"),
}
destinos = {
    "tablet7": ["5-capturas-tablet-7"],
    "tablet10": ["6-capturas-tablet-10"],
    "computador": ["7-capturas-computador", "8-capturas-android-xr"],
}
for equipo, carpetas in destinos.items():
    for n, (clave, (titulo, sub)) in enumerate(textos.items(), 1):
        app = Image.open(rob / f"grande_{equipo}_{clave}.png").convert("RGB")
        W, H = app.size  # ya en 16:9
        img = degradado(W, H)
        d = ImageDraw.Draw(img)
        k = W / 1920
        tf, sf = F(800, int(64 * k)), F(600, int(34 * k))
        for texto, fnt, y, col in [(titulo, tf, 48 * k, "white"), (sub, sf, 136 * k, (225, 236, 255))]:
            d.text(((W - d.textlength(texto, font=fnt)) / 2, y), texto, font=fnt, fill=col)
        top = int(215 * k)
        esc = 0.84
        cw, ch = int(W * esc), int(H * esc)
        c = app.resize((cw, ch), Image.LANCZOS).crop((0, 0, cw, H - top))
        x = (W - cw) // 2
        m = Image.new("L", c.size, 0)
        ImageDraw.Draw(m).rounded_rectangle((0, 0, c.width - 1, c.height + 60), int(36 * k), fill=255)
        s = Image.new("L", (W, H), 0)
        s.paste(m, (x, top + int(14 * k)))
        s = s.filter(ImageFilter.GaussianBlur(28 * k)).point(lambda v: v * 0.35)
        img.paste(Image.new("RGB", (W, H), (5, 30, 90)), (0, 0), s)
        img.paste(c, (x, top), m)
        for carpeta in carpetas:
            (raiz / carpeta).mkdir(exist_ok=True)
            img.save(raiz / carpeta / f"captura-{n}.png")
print("ok")
