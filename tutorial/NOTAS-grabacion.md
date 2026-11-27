# Notas de grabacion (Clase al Volante)
Entorno: emulador Pixel_9 1080x2424, zona horaria cambiada a Pacific/Guadalcanal (07:55 local, para que salga "Buenos dias"); SystemUI demo 10:00; show_touches ON; notificaciones de la app revocadas (heads-up de reservas tapaban E01). Helper: C:\cav-demo\tutorial\tmp\cav.py
Nota tecnica: screenrecord de pantalla estatica da 1 frame; cav.py lo convierte a video de duracion real.

| Escena | Dur | Que se ve | Estado |
|---|---|---|---|
| E01 | 30.6 s | Lamina 1 "Tu trabajo, en orden" estatica | ok |
| E02 | 40 s | 8 laminas con Siguiente, Empezar; al final sale recorrido "Ahora, donde esta cada cosa" (dialogo de la app) | ok |
| E01 | 30.6 s | (regrabada) lamina 1 estatica sin notificaciones | ok |
| E03 | 29.7 s | Inicio "Buenos dias, Carlos" (zona horaria del emulador = 07:55) y scroll a "Tu dia" con 3 clases | ok |
| E04 | 48 s | Cuenta > Clases y horarios (duracion 45) > Configurar mis horarios > Mis horarios (Como funciona, Que clases ofreces, Duracion). Primeros ~10 s en Cuenta (muestra "Invita y gana" arriba, pasa rapido): recortar los primeros 6 s si se quiere | ok |
| E05 | 52 s | Sabado: franja 7-12 y 14-18, "Copiar horario" > Horario copiado, scroll a Lunes (dia libre) | ok |
| E06 | 41 s | Minimo 2 clases, Maximo "Sin tope", Margen "Sin margen" | ok |
| E07 | 64 s | Mis vehiculos: Agregar carro ABC123 + Guardar, pestana Moto, Agregar moto XYZ12D + Guardar, ambos en la lista | ok (empieza en Cuenta ya desplazada, sin la tarjeta de licencia) |
| E08 | 53 s | Clases y horarios > Configurar Pico y Placa: activar, Ciudad Bogota, pares/impares, dias, Restringir motos (se prende y se apaga), texto "Los dias restringidos no se ofrecen en la agenda." | ok |
| E09 | 66 s | Alumnos: + Nuevo alumno (se ve "Compartir link de inscripcion" y el texto "Solo el nombre es obligatorio"), se escribe Valentina Diaz y Guardar, ficha de Laura Gomez con Clases asignadas (20 carro/10 moto) y Valor del paquete 1400000 | ok. Valentina Diaz sin tilde (el teclado adb no escribe acentos) |
| E10 | 35 s | Reservas > icono compartir: dialogo "A quien le mandas el link?" con la lista de alumnos y "Cada alumno recibe un link distinto"; Cerrar | PROBLEMA MENOR: no se elige a Laura porque al elegir alumno la app abre WhatsApp web (wa.me) en Chrome; se grabo solo el dialogo |
| E11 | 47 s | Calendario > Semana (clases por dia), Inicio > Avisos > "Avisos de hoy" con mensajes por alumno | ok. La semana no cambia al deslizar (no hay swipe de semana); se ve la semana 23-29 nov. |
Aviso: aparecio un celular real en adb (9TNJTSEMMRKB69TW unauthorized); se fijo ANDROID_SERIAL=emulator-5554.
| E12 | 50 s | Web Laura (Chrome del emulador): saludo, proximas clases, calendario con leyenda, dia azul 1 dic y horas | ok. RECORTAR barra de direcciones (visible arriba, con token) |
| E13 | 134 s | Web: opciones de clases (2 min), chips Todas/Carro/Moto con horas cambiando, dia azul | ok, larga: acelerar en montaje. Recortar barra |
| E14 | 75 s | Web: "Confirma tus datos" con nombre, telefono 3000000000, nota (sin tildes: teclado adb) | ok, larga. Recortar barra |
| E15 | 51 s | Web: tarjeta "Antes de confirmar" (3 puntos) y casilla de terminos marcada | ok. Recortar barra |
| E16 | 41 s | Web: Apartar esta clase -> "Listo! Pediste 2 clases... Queda pendiente hasta que tu instructor la apruebe" (el texto real difiere del guion) | ok. Recortar barra |
| E17 | 113 s | Web: Tus proximas clases (martes 1 dic pendiente), Cambiar (dia viernes 4 dic, 10:00, motivo "Me salio un compromiso") -> "Pediste pasarla al viernes..."; boton Cancelar visible sin tocar | ok, larga. En la web los botones son Cambiar/Cancelar. Recortar barra |
Nota: las escenas web se grabaron con Chrome del emulador (barra de direcciones visible, hay que recortarla); controladas con adb input + CDP (chrome devtools) solo para ubicar elementos.
| E18 | 49 s | Reservas (5): Piden cancelar (Andres y la de Laura creada en E17), cambio de hora de Laura "Quiere cambiar la hora de su clase" con motivo, botones Dejarla igual / Aprobar, Piden clase | ok. Titulo real "Reservas (N)"; boton de aprobar = "Aprobar" |
| E19 | 80 s | Cancelar clase de Andres -> "Clase cancelada. El cupo quedo libre."; Rechazar clase de Valentina -> "Reserva rechazada."; tras ellos Reservas (0) vacio | PARCIAL: el orden grabado es cancelacion, rechazo (la secuencia con Aprobar del cambio de Laura se perdio al abrir la app WhatsApp web). Contiene 2 salidas a Chrome/wa.me (~5-8 s y ~11-13 s) que hay que recortar. Los mensajes "Clase cambiada a la hora nueva" y "Peticion descartada" se capturaron en capturas (no en el video final) |
| E19c | 32 s | Calendario > Diciembre > dia 1: clase de Andres "Estado: CANCELADA" y hueco | ok, va al final de E19 |
| E20 | 30 s | Inicio "Buenos dias, Carlos" quieto | ok |
Final: show_touches y modo demo SystemUI desactivados, zona horaria y alarma restauradas.

## E19 REGRABADA (v2, sobrescribe E19.mp4; la anterior es E19-v1.mp4)
Orden: (1) Aprobar cambio de Laura -> "Clase cambiada a la hora nueva." (2) Cancelar clase de Andres -> "Clase cancelada. El cupo quedo libre." (3) Rechazar a Valentina -> "Reserva rechazada." y termina en Reservas (0). Duracion 81 s. E19c (calendario con Andres cancelado, 32 s) se puede anadir al final.
RECORTES en E19.mp4 (la app salta a Chrome/WhatsApp al aprobar o cancelar; pantalla en blanco con barra de Chrome):
- Recortar de 0:11.8 a 0:28.3 (tras el mensaje "Clase cambiada...", que se ve en 0:11-0:12; quedarse con ~0:13 de vuelta de la app: recortar 0:12.6 - 0:28.3)
- Recortar de 0:46.6 a 0:55.5 (mensaje "Clase cancelada..." visible ~0:45-0:47)
- "Rechazar" no sale a WhatsApp. Mensaje "Reserva rechazada." visible desde ~1:07.
Tiempos aproximados (+-1 s) contados desde el inicio del video.
