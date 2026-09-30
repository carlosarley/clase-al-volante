"""Limpia la bruma del recorte de fotos PNG transparentes (carro, moto) y las deja
como WebP para los heroes (hero_carro, hero_moto).
"""
import sys
from pathlib import Path
from PIL import Image, ImageFilter

base = Path(__file__).resolve().parents[2]  # raíz del proyecto
scratch = base / "build" / "previews"  # vistas previas, fuera de git
scratch.mkdir(parents=True, exist_ok=True)
res = base / "app/src/main/res/drawable-nodpi"
UMBRAL = int(sys.argv[1]) if len(sys.argv) > 1 else 60

for n, origen in [("carro", "carro 2"), ("moto", "moto-2")]:
    im = Image.open(base / "errores testers/vehiculos" / f"{origen}.png").convert("RGBA")
    a = im.getchannel("A")
    # Quita la bruma semitransparente del recorte y deja el vehículo con bordes suaves.
    solido = a.point(lambda v: 255 if v >= UMBRAL else 0)
    # Solo la mancha principal: se agranda un poco para no comerse bordes.
    mascara = solido.filter(ImageFilter.MaxFilter(9)).filter(ImageFilter.MinFilter(5))
    limpio = Image.composite(a, Image.new("L", a.size, 0), mascara)
    limpio = limpio.point(lambda v: 0 if v < 24 else v)
    im.putalpha(limpio)
    caja = limpio.point(lambda v: 255 if v > 120 else 0).getbbox()
    pad = 24
    caja = (max(0, caja[0] - pad), max(0, caja[1] - pad), min(im.width, caja[2] + pad), min(im.height, caja[3] + pad))
    im = im.crop(caja)
    ancho = 1000
    im = im.resize((ancho, int(im.height * ancho / im.width)), Image.LANCZOS)
    im.save(res / f"hero_{n}.webp", "WEBP", quality=88, method=6)
    fondo = Image.new("RGBA", im.size, (23, 103, 224, 255))
    fondo.alpha_composite(im)
    fondo.convert("RGB").save(scratch / f"prev_{n}.png")
    print(n, im.size, (res / f"hero_{n}.webp").stat().st_size // 1024, "KB")

