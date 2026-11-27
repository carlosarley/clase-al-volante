# Copia los videos finales a Documents\03 Marketing\Clase al Volante\Videos\Tutorial\ con los nombres acordados + capitulos + LEEME.
# No borra nada de la carpeta "Clase al Volante" (ya tiene reels). Uso: python entregar.py [carpeta_destino]
import os, shutil, subprocess, sys
T = "C:/Users/Carlos Tamayo/Documents/01 Proyectos IA/the-architect-app/the-architect/apps/clase-al-volante/tutorial"
OUT = T + "/salida"
BASE = "C:/Users/Carlos Tamayo/Documents/03 Marketing/Clase al Volante/Videos"
DEST = sys.argv[1] if len(sys.argv) > 1 else BASE + "/Tutorial"
os.makedirs(DEST, exist_ok=True)
MAPA = [("clase-tutorial-16x9-ritmo.mp4", "Clase al Volante - Tutorial - YouTube horizontal.mp4"),
        ("clase-tutorial-9x16-ritmo.mp4", "Clase al Volante - Tutorial - Vertical alta calidad.mp4"),
        ("clase-tutorial-9x16-celular-ritmo.mp4", "Clase al Volante - Tutorial - Vertical celular.mp4"),
        ("capitulos.txt", "Capitulos para YouTube.txt")]
for a, b in MAPA:
    shutil.copy2(f"{OUT}/{a}", f"{DEST}/{b}"); print("copiado", b)
d = float(subprocess.check_output(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", f"{OUT}/clase-tutorial-16x9-ritmo.mp4"]))
dur = f"{int(d // 60)}:{int(d % 60):02}"
leeme = f"""Videos de Clase al Volante (finales, listos para publicar). Orden: Videos/<tipo>/<App - Tipo - Formato>.mp4
- Tutorial/: tutorial completo con la voz de Carlos ({dur}), música y efectos. Horizontal (YouTube), vertical alta calidad y vertical liviano para celular. Capítulos en el .txt.
Archivos de trabajo (guion, scripts, grabaciones, voces): {T.replace('/', chr(92))}  (versiones viejas en versiones-anteriores\\).
Al publicar: poner en la descripción "Demo con datos de ejemplo" (alumnos, placas y teléfonos son ficticios).
"""
open(f"{BASE}/LEEME.txt", "w", encoding="utf-8").write(leeme); print("LEEME.txt escrito en", BASE)
