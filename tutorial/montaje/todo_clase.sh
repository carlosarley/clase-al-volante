#!/bin/bash
# Monta TODO el tutorial de Clase al Volante cuando la voz (voz/E01..E20.mp3 + .srt + duraciones.json) ya esta lista.
# Orden: verificar voz -> actividad -> plan -> seg -> render h y v -> unir -> capitulos -> celular -> musica+SFX (ritmo) -> hojas de contacto -> entregables.
# Uso:  bash todo_clase.sh          (~25-40 min con la CPU libre)
# NO genera la voz: eso lo hace voz_carlos.py (VoiceStudio). Si algo falla, se puede volver a correr: los pasos se rehacen solos.
set -e
CAV="C:/Users/Carlos Tamayo/Documents/01 Proyectos IA/the-architect-app/the-architect/apps/clase-al-volante/tutorial"
cd "$CAV/montaje"
unset CAV_ROOT CAV_IDS CAV_BAJA

echo "== 0. Verificando la voz"
faltan=0
for i in $(seq -w 1 20); do
  for ext in mp3 srt; do [ -s "$CAV/voz/E$i.$ext" ] || { echo "falta voz/E$i.$ext"; faltan=1; }; done
done
[ -s "$CAV/voz/duraciones.json" ] || { echo "falta voz/duraciones.json (voz_carlos.py aun no termino: debe imprimir VOZ LISTA)"; faltan=1; }
[ $faltan = 0 ] || { echo "La voz no esta completa. Espera a que termine voz_carlos.py y vuelve a correr."; exit 1; }

echo "== 1. Actividad de las grabaciones (solo si no existe)"
[ -s tmp/act.json ] || python montar.py act > tmp/log_act.txt 2>&1

echo "== 2. Plan de cortes"
python montar.py plan | tee tmp/plan.txt

echo "== 3. Segmentos de telefono (recortes, barra de Chrome fuera, aceleracion)"
python montar.py seg > tmp/log_seg.txt 2>&1 || { tail -20 tmp/log_seg.txt; exit 1; }

echo "== 4. Render 16:9 y 9:16 en paralelo"
(python montar.py render h > tmp/log_h.txt 2>&1 || echo FALLO_H >> tmp/log_h.txt) &
(python montar.py render v > tmp/log_v.txt 2>&1 || echo FALLO_V >> tmp/log_v.txt) &
wait
grep -q FALLO tmp/log_h.txt tmp/log_v.txt && { echo "fallo el render, ver tmp/log_h.txt y tmp/log_v.txt"; exit 1; }

echo "== 5. Unir + voz normalizada (-16 LUFS) + capitulos"
python montar.py unir h
python montar.py unir v
python montar.py extras

echo "== 6. Version celular 720x1280"
cd "$CAV/salida"
ffmpeg -v error -y -i clase-tutorial-9x16.mp4 -vf scale=720:1280:flags=lanczos -c:v libx264 -preset medium -crf 26 -c:a copy -movflags +faststart clase-tutorial-9x16-celular.mp4
cd "$CAV/montaje"

echo "== 7. Musica + efectos (ritmo.py), mezcla final -16 LUFS / TP <= -1,5 dBTP"
python ritmo.py sfx --sal ../ambiente/sfx
python ritmo.py tutorial --cfg sfx-clase.json --medir | tee ../salida/ritmo-informe.txt

echo "== 8. Hojas de contacto (revisar que cada imagen coincide con su voz)"
python contacto.py

echo "== 9. Entregables"
python entregar.py

echo "TODO LISTO. Revisar salida/contacto-h.png y contacto-v.png; los finales estan en Documents\\03 Marketing\\Clase al Volante\\Videos\\Tutorial\\"
