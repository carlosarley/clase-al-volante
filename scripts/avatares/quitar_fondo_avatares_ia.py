"""Quita el fondo blanco a los avatares generados con IA (Gemini) y los deja en
PNG con/sin fondo y WebP en res/drawable-nodpi. Uso: python ... [tolerancia]
Zonas blancas del personaje que tocan el borde se protegen en PROTEGIDAS.
"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageChops

base = Path(__file__).resolve().parents[2]  # raíz del proyecto
origen = base / "errores testers" / "avatares-ia"
salida = origen / "listos"
res = base / "app/src/main/res/drawable-nodpi"
scratch = base / "build" / "previews"  # vistas previas, fuera de git
scratch.mkdir(parents=True, exist_ok=True)
TOLERANCIA = int(sys.argv[1]) if len(sys.argv) > 1 else 22
LADO = 512
LADO_APP = 384

nombres_app = {
    **{f"persona-{i:02d}": n for i, n in enumerate(
        ["instructor_1", "instructora_1", "instructor_2", "instructora_2", "instructor_3",
         "instructora_3", "instructor_4", "instructora_4", "instructor_5", "instructora_5"], 1)},
    "animal-01": "perro", "animal-02": "gato", "animal-03": "panda", "animal-04": "zorro", "animal-05": "leon",
    "yo": "yo",
}


def mascara_fondo(img: Image.Image) -> Image.Image:
    """255 donde es fondo (blanco conectado al borde), 0 donde es el personaje."""
    trabajo = img.convert("RGB").copy()
    marca = (255, 0, 255)
    w, h = trabajo.size
    px = trabajo.load()
    semillas = [(x, 0) for x in range(0, w, 24)] + [(x, h - 1) for x in range(0, w, 24)] + \
               [(0, y) for y in range(0, h, 24)] + [(w - 1, y) for y in range(0, h, 24)]
    for s in semillas:
        r, g, b = px[s]
        if (r, g, b) != marca and min(r, g, b) >= 255 - TOLERANCIA:
            ImageDraw.floodfill(trabajo, s, marca, thresh=TOLERANCIA)
    r, g, b = trabajo.split()
    es_marca = ImageChops.multiply(
        ImageChops.multiply(r.point(lambda v: 255 if v == 255 else 0), g.point(lambda v: 255 if v == 0 else 0)),
        b.point(lambda v: 255 if v == 255 else 0))
    return es_marca


# Zonas que son del personaje aunque sean blanco puro como el fondo (en coordenadas
# de la imagen original de 2048 px). persona-01: camisa blanca sin contorno.
PROTEGIDAS = {
    "persona-01": [(70, 2048), (200, 1680), (350, 1560), (660, 1420), (760, 1280), (1280, 1290),
                   (1380, 1420), (1700, 1550), (1800, 1680), (1980, 2048)],
}


def procesar(ruta: Path):
    img = Image.open(ruta).convert("RGB").resize((1024, 1024), Image.LANCZOS)
    fondo = mascara_fondo(img)
    if ruta.stem in PROTEGIDAS:
        ImageDraw.Draw(fondo).polygon([(x / 2, y / 2) for x, y in PROTEGIDAS[ruta.stem]], fill=0)
    # Personaje = lo que no es fondo; se encoge 2 px y se suaviza para quitar la aureola.
    alfa = ImageChops.invert(fondo).filter(ImageFilter.MinFilter(5)).filter(ImageFilter.GaussianBlur(1.2))
    rgba = img.convert("RGBA")
    rgba.putalpha(alfa)
    sin_fondo = rgba.resize((LADO, LADO), Image.LANCZOS)

    nombre = ruta.stem
    for sub in ["png-sin-fondo", "png-con-fondo"]:
        (salida / sub).mkdir(parents=True, exist_ok=True)
    sin_fondo.save(salida / "png-sin-fondo" / f"{nombre}.png")
    con = Image.new("RGBA", (LADO, LADO), (0, 0, 0, 0))
    ImageDraw.Draw(con).ellipse((4, 4, LADO - 4, LADO - 4), fill=(216, 228, 255, 255))
    circulo = Image.new("L", (LADO, LADO), 0)
    ImageDraw.Draw(circulo).ellipse((4, 4, LADO - 4, LADO - 4), fill=255)
    capa = Image.new("RGBA", (LADO, LADO), (0, 0, 0, 0))
    capa.paste(sin_fondo, (0, 0), ImageChops.multiply(sin_fondo.getchannel("A"), circulo))
    con.alpha_composite(capa)
    con.save(salida / "png-con-fondo" / f"{nombre}.png")
    sin_fondo.resize((LADO_APP, LADO_APP), Image.LANCZOS).save(
        res / f"avatar_{nombres_app[nombre]}.webp", "WEBP", quality=88, method=6)
    return sin_fondo


archivos = sorted(origen.glob("persona-*.jpg")) + sorted(origen.glob("animal-*.jpg")) + [origen / "yo.jpg"]
col, t = 6, 260
hoja = Image.new("RGB", (col * t, ((len(archivos) + col - 1) // col) * t), "white")
for i, f in enumerate(archivos):
    sin = procesar(f)
    disco = Image.new("RGBA", (LADO, LADO), (255, 255, 255, 255))
    ImageDraw.Draw(disco).ellipse((4, 4, LADO - 4, LADO - 4), fill=(23, 103, 224, 255))
    m = Image.new("L", (LADO, LADO), 0)
    ImageDraw.Draw(m).ellipse((4, 4, LADO - 4, LADO - 4), fill=255)
    capa = Image.new("RGBA", (LADO, LADO), (0, 0, 0, 0))
    capa.paste(sin, (0, 0), ImageChops.multiply(sin.getchannel("A"), m))
    disco.alpha_composite(capa)
    hoja.paste(disco.convert("RGB").resize((t - 10, t - 10), Image.LANCZOS), ((i % col) * t + 5, (i // col) * t + 5))
hoja.save(scratch / "ia_listos.png")
print("ok", len(archivos))
