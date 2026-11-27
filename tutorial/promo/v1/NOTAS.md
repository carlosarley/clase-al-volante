# NOTAS promo 15 s Clase al Volante (concepto B, sin voz)  2026-11-26
Salida: cav-promo-15s.mp4 (con pista) y cav-promo-15s-mudo.mp4. 1080x1920, 30 fps, 15,000 s.
Herramientas: render.py (numpy + OpenCV + PIL -> ffmpeg, basado en el motor de DinoTask v2) y cav_audio.py (musica + SFX sintetizados con ritmo.py de DinoTask).
Comandos: `bash extraer.sh` (cuadros a C:\cav-promo\src), `python render.py still 1.0 2.5`, `python render.py sheet` (contacto cada 0,25 s), `python render.py full`, `python cav_audio.py`.
Mensaje: el link se manda UNA vez -> el alumno lo guarda -> aparta cuando quiera, una y otra vez -> el instructor solo aprueba.
Paleta: azul app #1767E0, azul marino #001A45, menta #9EF2E3 + blanco. Fuente Plus Jakarta Sans 800. Logo: ic_launcher (volante blanco sobre azul) armado desde drawable-xxxhdpi/ic_launcher_foreground.png + degradado del fondo.
Privacidad: barra de direcciones de Chrome (token) tapada con el azul de la pagina en todas las tomas web (a12h, a12o, a16, a16l); telefono 3000000000 de E10 desenfocado; E19 no se usa.
Fuentes usadas: E10 4.5-8 (dialogo), E12 6-9 (hero alumno), 16-21.5 (calendario), 31-36 (horas), E16 0-5 (Apartar) y 15-19 (Listo), E18 0-4.2 (Aprobar).
Dudas: CTA "Gratis en Google Play" (constante CTA_TEXT en render.py): confirmar que la app esta publicada y gratis. Datos demo (Andres Rojas, Laura Gomez...) son ficticios.
