# Hojas de contacto del montaje: un cuadro por escena (a 1/3 de su duracion) con id y hora, para revisar que la imagen coincide con la voz.
# Uso: python contacto.py [video] [salida.png]    (por defecto, salida/clase-tutorial-16x9-ritmo.mp4 y salida/contacto-h.png + contacto-v.png)
import json, os, subprocess, sys
from PIL import Image, ImageDraw, ImageFont
T = "C:/Users/Carlos Tamayo/Documents/01 Proyectos IA/the-architect-app/the-architect/apps/clase-al-volante/tutorial"
R = os.environ.get("CAV_ROOT", T).replace("\\", "/")
OUT = R + "/salida"; TMP = (T + "/montaje/tmp") if R == T else R + "/tmp"
FONT = T + "/montaje/fonts/jakarta_700.ttf"

def hoja(video, dest, cols, w):
    esc = json.load(open(OUT + "/escenas.json", encoding="utf-8")); ims = []
    for e in esc:
        t = e["inicio"] + e["dur"] / 3; f = f"{TMP}/cn_{e['id']}.png"
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-ss", f"{t:.2f}", "-i", video, "-frames:v", "1", "-vf", f"scale={w}:-1", f], check=True)
        im = Image.open(f).convert("RGB"); d = ImageDraw.Draw(im); fn = ImageFont.truetype(FONT, 22)
        m, s = divmod(int(t), 60); txt = f"{e['id']}  {m}:{s:02}"
        d.rectangle([0, 0, fn.getlength(txt) + 16, 34], fill=(0, 26, 69)); d.text((8, 4), txt, font=fn, fill=(255, 255, 255)); ims.append(im)
        os.remove(f)
    rows = (len(ims) + cols - 1) // cols; W, H = ims[0].size
    sheet = Image.new("RGB", (cols * W, rows * H), (255, 255, 255))
    for i, im in enumerate(ims): sheet.paste(im, ((i % cols) * W, (i // cols) * H))
    sheet.save(dest); print(dest, sheet.size)

if __name__ == "__main__":
    hoja(OUT + "/clase-tutorial-16x9-ritmo.mp4", OUT + "/contacto-h.png", 4, 480)
    hoja(OUT + "/clase-tutorial-9x16-ritmo.mp4", OUT + "/contacto-v.png", 7, 270)
