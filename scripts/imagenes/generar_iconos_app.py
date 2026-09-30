"""Genera el ícono adaptativo (primer plano por densidad), los mipmap de Android 7
y el logo_volante que se tiñe desde Compose, a partir del logo.
"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageOps, ImageFilter

base = Path(__file__).resolve().parents[2]  # raíz del proyecto
res = base / "app/src/main/res"
logo = Image.open(base / "errores testers/logo.jpeg").convert("RGB")
w, h = logo.size
cuadro = logo.crop(((w - h) // 2, 0, (w + h) // 2, h))
CLARO, OSCURO = (33, 118, 243), (10, 64, 160)


def alfa(lado):
    """Volante blanco como máscara; el volante ocupa ~68 % del cuadro."""
    g = ImageOps.grayscale(cuadro.resize((lado, lado), Image.LANCZOS))
    return g.point(lambda v: 0 if v < 120 else min(255, (v - 120) * 3))


def volante_transparente(lado, fraccion):
    """PNG transparente con el volante blanco ocupando `fraccion` del lado."""
    img = Image.new("RGBA", (lado, lado), (255, 255, 255, 0))
    c = int(lado * fraccion / 0.68)
    a = alfa(c)
    capa = Image.new("RGBA", (c, c), (255, 255, 255, 255))
    capa.putalpha(a)
    img.alpha_composite(capa, ((lado - c) // 2, (lado - c) // 2))
    return img


def degradado(lado):
    g = Image.new("RGB", (lado, lado))
    px = g.load()
    for y in range(lado):
        for x in range(lado):
            t = (x / lado * 0.4 + y / lado * 0.6)
            px[x, y] = tuple(int(CLARO[i] + (OSCURO[i] - CLARO[i]) * t) for i in range(3))
    return g


dens = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
for d, f in dens.items():
    # Primer plano del ícono adaptativo: 108 dp, volante dentro de la zona segura (66 dp).
    carpeta = res / f"drawable-{d}"
    carpeta.mkdir(exist_ok=True)
    volante_transparente(int(108 * f), 0.54).save(carpeta / "ic_launcher_foreground.png")
    # Íconos para Android 7 (sin ícono adaptativo): 48 dp.
    lado = int(48 * f)
    grande = lado * 4
    fondo = degradado(grande).convert("RGBA")
    fondo.alpha_composite(volante_transparente(grande, 0.62))
    cuad = Image.new("L", (grande, grande), 0)
    ImageDraw.Draw(cuad).rounded_rectangle((0, 0, grande - 1, grande - 1), grande // 6, fill=255)
    red = Image.new("L", (grande, grande), 0)
    ImageDraw.Draw(red).ellipse((0, 0, grande - 1, grande - 1), fill=255)
    for nombre, m in [("ic_launcher.png", cuad), ("ic_launcher_round.png", red)]:
        i = fondo.copy()
        i.putalpha(m)
        i.resize((lado, lado), Image.LANCZOS).save(res / f"mipmap-{d}" / nombre)

# Logo para pantallas (se tiñe desde Compose)
(res / "drawable-nodpi").mkdir(exist_ok=True)
volante_transparente(512, 0.96).save(res / "drawable-nodpi/logo_volante.png")
print("ok")
