"""Genera logo, ícono 512, gráfico de funciones 1024x500 y las capturas de teléfono
para Play (marco de celular) a partir de las capturas de Roborazzi.
Antes: ./gradlew recordRoborazziDebug. Salida: errores testers/ficha-play/.
"""
import shutil
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageOps, ImageFilter

base = Path(__file__).resolve().parents[2]  # raíz del proyecto
raiz = base / "errores testers" / "ficha-play"
dirs = {k: raiz / k for k in ["1-textos", "2-icono", "3-grafico-funciones", "4-capturas-telefono", "0-logo-azul-vivo"]}
# Solo se rehacen las imágenes; los textos (1-textos) no se tocan.
shutil.rmtree(dirs["4-capturas-telefono"], ignore_errors=True)
for d in dirs.values():
    d.mkdir(parents=True, exist_ok=True)
fonts = base / "app/src/main/res/font"
rob = base / "app/build/outputs/roborazzi"
F = lambda peso, t: ImageFont.truetype(str(fonts / f"jakarta_{peso}.ttf"), t)

CLARO, OSCURO = (33, 118, 243), (10, 64, 160)  # azul vivo


def degradado(W, H):
    g = Image.new("RGB", (W, H))
    px = g.load()
    for y in range(H):
        for x in range(W):
            t = (x / W * 0.4 + y / H * 0.6)
            px[x, y] = tuple(int(CLARO[i] + (OSCURO[i] - CLARO[i]) * t) for i in range(3))
    return g


logo = Image.open(base / "errores testers/logo.jpeg").convert("RGB")
w, h = logo.size
cuadro = logo.crop(((w - h) // 2, 0, (w + h) // 2, h))


def volante(lado):
    gris = ImageOps.grayscale(cuadro.resize((lado, lado), Image.LANCZOS))
    return gris.point(lambda v: 0 if v < 120 else min(255, (v - 120) * 3))


def sombra(img, pos, alfa, radio=18, off=10):
    s = Image.new("L", img.size, 0)
    s.paste(alfa, (pos[0], pos[1] + off))
    s = s.filter(ImageFilter.GaussianBlur(radio)).point(lambda v: v * 0.35)
    img.paste(Image.new("RGB", img.size, (5, 30, 90)), (0, 0), s)


def logo_en(lado, wheel):
    img = degradado(lado, lado)
    a = volante(wheel)
    pos = ((lado - wheel) // 2, (lado - wheel) // 2)
    full = Image.new("L", (lado, lado), 0)
    full.paste(a, pos)
    sombra(img, (0, 0), full)
    img.paste(Image.new("RGB", (wheel, wheel), "white"), pos, a)
    return img


# Logo e icono
logo_en(1024, 700).save(dirs["0-logo-azul-vivo"] / "logo-1024.png")
logo_en(512, 350).save(dirs["2-icono"] / "icono-512x512.png")

# Grafico de funciones
g = degradado(1024, 500)
a = volante(400)
full = Image.new("L", g.size, 0)
full.paste(a, (30, 50))
sombra(g, (0, 0), full)
g.paste(Image.new("RGB", (400, 400), "white"), (30, 50), a)
d = ImageDraw.Draw(g)
d.text((460, 150), "Clase al Volante", font=F(800, 62), fill="white")
for i, l in enumerate(["Agenda, alumnos, pagos", "y Pico y Placa en un solo lugar", "para instructores de conducción"]):
    d.text((462, 250 + i * 42), l, font=F(600, 30), fill=(225, 236, 255))
g.save(dirs["3-grafico-funciones"] / "grafico-funciones-1024x500.png")

# Capturas 1080x1920 (9:16). Las tel_* son pantallas completas de la app
# (hero, barra y pestañas) y van enteras dentro de un marco de celular; las de
# la bienvenida van recortadas al dibujo.
capturas = [
    ("tel_inicio.png", None, "Tu día, en orden", "Clase en curso, pendientes y Pico y Placa"),
    ("tel_calendario.png", None, "Tu semana de un vistazo", "Clases de carro y moto por hora"),
    ("tel_alumno.png", None, "Cada alumno, a la mano", "Avance del paquete y cuánto debe"),
    ("bienvenida_3_claro.png", None, "Pico y Placa al día", "Qué vehículo puede salir hoy"),
    ("bienvenida_7_claro.png", None, "Reservas con un link", "Tus alumnos apartan, tú apruebas"),
    ("tel_vehiculos.png", None, "Tus carros y motos", "Placas y Pico y Placa en un lugar"),
    ("tel_cuenta.png", None, "Hazla tuya", "Tu avatar o selfie, sobre tu color"),
]
W, H = 1080, 1920
MARCO = (22, 26, 38)
for n, (arch, recorte, titulo, sub) in enumerate(capturas, 1):
    img = degradado(W, H)
    d = ImageDraw.Draw(img)
    for texto, fnt, y, col in [(titulo, F(800, 72), 96, "white"), (sub, F(600, 38), 196, (225, 236, 255))]:
        tw = d.textlength(texto, font=fnt)
        d.text(((W - tw) / 2, y), texto, font=fnt, fill=col)
    app = Image.open(rob / arch).convert("RGB")
    if recorte is None:
        # Celular completo: pantalla entera con marco oscuro y esquinas redondas.
        top, abajo, borde = 300, 60, 14
        alto = H - top - abajo
        ancho = int(alto * app.width / app.height)
        pantalla = app.resize((ancho - 2 * borde, alto - 2 * borde), Image.LANCZOS)
        x = (W - ancho) // 2
        cuerpo = Image.new("L", (ancho, alto), 0)
        ImageDraw.Draw(cuerpo).rounded_rectangle((0, 0, ancho - 1, alto - 1), 64, fill=255)
        full = Image.new("L", (W, H), 0)
        full.paste(cuerpo, (x, top))
        sombra(img, (0, 0), full, 34, 18)
        img.paste(Image.new("RGB", (ancho, alto), MARCO), (x, top), cuerpo)
        m = Image.new("L", pantalla.size, 0)
        ImageDraw.Draw(m).rounded_rectangle((0, 0, pantalla.width - 1, pantalla.height - 1), 52, fill=255)
        img.paste(pantalla, (x + borde, top + borde), m)
    else:
        M, TOP = 90, 330
        cw, ch = W - 2 * M, H - TOP
        app = app.crop((0, recorte[0], app.width, recorte[1]))
        app = app.resize((cw, int(app.height * cw / app.width)), Image.LANCZOS)
        tarjeta = Image.new("RGB", (cw, ch + 60), app.getpixel((3, 3)))
        tarjeta.paste(app, (0, max(0, (ch - app.height) // 2 - 60)))
        m = Image.new("L", tarjeta.size, 0)
        ImageDraw.Draw(m).rounded_rectangle((0, 0, cw - 1, ch + 59), 56, fill=255)
        full = Image.new("L", (W, H), 0)
        full.paste(m, (M, TOP))
        sombra(img, (0, 0), full, 30, 16)
        img.paste(tarjeta, (M, TOP), m)
    img.save(dirs["4-capturas-telefono"] / f"captura-{n}.png")
print("ok")


