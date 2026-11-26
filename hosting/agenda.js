// Página pública de reservas.
//
// Lee ?ref=<uid> del URL, muestra las horas libres que el instructor publicó
// desde la app (`disponibilidad_publica/<uid>`) y, cuando el alumno escoge una,
// crea un documento en `solicitudes_clase`. El instructor lo aprueba luego
// desde la app y ahí sí se vuelve una clase agendada.
//
// El cruce con Pico y Placa, el horario de trabajo y la agenda ocupada YA
// vienen resueltos en el documento de disponibilidad: aquí no se calcula nada,
// solo se pinta. Así la web nunca necesita leer las sesiones ni las placas del
// instructor.
//
// No hay topes de clases por día ni de días con reserva: el alumno aparta lo
// que quepa en el horario y en su paquete.
//
// Reservas y peticiones de cancelación usan un id fijo (token + clase): la
// misma no se puede mandar dos veces, y mientras el instructor no responde
// se le muestra al alumno como pendiente.
//
// La API key de Firebase NO es secreta (identifica al proyecto, no autoriza
// nada por sí sola): la seguridad la dan las reglas de Firestore.

import { initializeApp } from "https://www.gstatic.com/firebasejs/10.13.0/firebase-app.js";
import {
  getAuth,
  signInAnonymously
} from "https://www.gstatic.com/firebasejs/10.13.0/firebase-auth.js";
import {
  getFirestore,
  doc,
  getDoc,
  setDoc,
  serverTimestamp
} from "https://www.gstatic.com/firebasejs/10.13.0/firebase-firestore.js";

const firebaseConfig = {
  apiKey: "AIzaSyDHNWqocwL3nhwv8OE5QzaOI8ng9JMSRIs",
  authDomain: "clase-al-volante.firebaseapp.com",
  projectId: "clase-al-volante"
};

const app = initializeApp(firebaseConfig);
const auth = getAuth(app);
const db = getFirestore(app);

const params = new URLSearchParams(window.location.search);
const ownerId = (params.get("ref") || "").trim();
/** Token del link personal. Sin él no se muestra ni se aparta nada. */
const token = (params.get("t") || "").trim();

const elSinRef     = document.getElementById("sin-ref");
const elCargando   = document.getElementById("cargando");
const elSinCupos   = document.getElementById("sin-cupos");
const elPaso       = document.getElementById("paso-horarios");
const elPasos      = document.getElementById("pasos");
const elFiltro     = document.getElementById("filtro-tipo");
const elFiltroClases = document.getElementById("filtro-clases");
const elFiltroClasesCampo = document.getElementById("filtro-clases-campo");
const elCalendario = document.getElementById("calendario");
const elLista      = document.getElementById("lista-dias");
const elFormulario = document.getElementById("formulario");
const elResumen    = document.getElementById("resumen");
const elNumClases  = document.getElementById("numeroClases");
const elReglaTopes = document.getElementById("reglaTopes");
const elExito      = document.getElementById("exito");
const elError      = document.getElementById("error");
const btnEnviar    = document.getElementById("enviar");
const btnVolver    = document.getElementById("volver");

/** Slot que el alumno escogió. Null mientras esté en el paso 1. */
let seleccion = null;
/** Días publicados por el instructor, ya filtrados para apartar clase nueva. */
let dias = [];
/**
 * Los mismos días sin filtrar por saldo: para cambiar la hora de una clase
 * que ya tiene no importa cuántas le queden del paquete.
 */
let diasPublicados = [];
/** Filtro activo: "TODOS" | "CARRO" | "MOTO". */
let tipoFiltro = "TODOS";
/**
 * Cuántas clases quiere tomar: con eso se escogen las horas que se le
 * muestran. Null hasta que carga la disponibilidad.
 */
let clasesFiltro = null;
/** Día escogido en el calendario ("YYYY-MM-DD"), o null si no hay ninguno. */
let diaElegido = null;
/** Mes que muestra el calendario (Date en el día 1). */
let mesVisible = null;
/** Cuántas clases seguidas escogió en el paso 2. */
let clasesElegidas = 2;
/** Datos del alumno dueño del link: su nombre y qué puede apartar. */
let acceso = null;

/** Parámetros que fija el instructor; estos son los valores de respaldo. */
let config = {
  minutosListoAntes: 30,
  minutosPorClase: 45,
  minClasesPorReserva: 2,
  // Tope técnico de clases seguidas (no es un límite para el alumno).
  maxClasesPorDia: 20,
  anticipacionHoras: 3
};

const FMT_DIA = new Intl.DateTimeFormat("es-CO", {
  weekday: "long",
  day: "numeric",
  month: "long"
});

if (!ownerId || !token) {
  elSinRef.hidden = false;
} else {
  elCargando.hidden = false;
  arrancar().catch((e) => {
    console.error(e);
    elCargando.hidden = true;
    mostrarError("No pudimos cargar los horarios. Revisa tu conexión.");
  });
}

async function arrancar() {
  // Primero el acceso: si el link no es válido no tiene sentido pedir nada más.
  const valido = await cargarAcceso();
  if (!valido) return;

  // Los términos son opcionales: si fallan, se quedan los del HTML.
  await Promise.all([
    cargarDisponibilidad(),
    cargarTerminos().catch((e) => console.warn("Terminos:", e))
  ]);
}

/**
 * Lee `accesos_agenda/<token>`. Es lo que convierte el link en personal: dice
 * de qué instructor es y qué categorías tiene habilitadas ese alumno.
 */
async function cargarAcceso() {
  const snap = await getDoc(doc(db, "accesos_agenda", token));
  if (!snap.exists() || snap.get("ownerId") !== ownerId) {
    elCargando.hidden = true;
    elSinRef.hidden = false;
    return false;
  }

  const tipos = snap.get("tipos");
  const clases = snap.get("proximasClases");
  // Clases que le quedan del paquete, por tipo. Un tipo que no aparece no
  // tiene paquete definido y no se filtra.
  const restantes = {};
  for (const r of snap.get("restantes") || []) {
    if (typeof r?.tipo === "string" && Number.isInteger(r.clases)) {
      restantes[r.tipo] = r.clases;
    }
  }
  // Lo que el alumno pidió desde este navegador y la app todavía no había
  // descontado cuando publicó el saldo (la app lo recalcula cada 15 min).
  const publicadoEn = snap.get("restantesAt")?.toMillis?.() || 0;
  const pedidas = leerPedidas().filter((p) => p.en > publicadoEn);
  guardarPedidas(pedidas);
  for (const p of pedidas) {
    if (Number.isInteger(restantes[p.tipo])) {
      restantes[p.tipo] = Math.max(0, restantes[p.tipo] - p.clases);
    }
  }
  const pendientes = snap.get("reservasPendientes");
  const historial = snap.get("historial");
  acceso = {
    nombre: (snap.get("nombre") || "").trim(),
    tipos: Array.isArray(tipos) && tipos.length > 0 ? tipos : ["CARRO", "MOTO"],
    proximasClases: Array.isArray(clases) ? clases : [],
    // Las que pidió y el instructor no ha aprobado: las publicadas por la app
    // más las que pidió desde este navegador después de esa publicación.
    reservasPendientes: unirPendientes(
      Array.isArray(pendientes) ? pendientes : [],
      pedidas.filter((p) => p.fecha && p.inicio)
    ),
    historial: Array.isArray(historial) ? historial : [],
    // Cuándo publicó la app por última vez: lo pedido antes ya lo reflejó.
    publicadoEn,
    restantes
  };
  pintarMisClases();
  pintarHistorial();

  if (acceso.nombre) {
    const subtitulo = document.getElementById("subtitulo");
    if (subtitulo) {
      subtitulo.textContent =
        `Hola ${acceso.nombre}, escoge el día y la hora que te sirva.`;
    }
    // Ya sabemos quién es: le ahorramos escribirlo, pero lo dejamos editable
    // por si se registró con un nombre y prefiere otro.
    const campoNombre = document.getElementById("nombre");
    if (campoNombre && !campoNombre.value) campoNombre.value = acceso.nombre;
  }
  return true;
}

// -----------------------------------------------------------------
// Carga de datos
// -----------------------------------------------------------------

async function cargarDisponibilidad() {
  const snap = await getDoc(doc(db, "disponibilidad_publica", ownerId));
  elCargando.hidden = true;

  if (!snap.exists()) {
    elSinCupos.hidden = false;
    return;
  }

  leerConfig(snap);
  pintarSaldo();
  pintarReglaTopes();

  // Descartamos los días que ya pasaron: el instructor pudo no abrir la app en
  // varios días y el documento quedarse viejo.
  const hoy = claveDeHoy();
  diasPublicados = (snap.get("dias") || [])
    .filter((d) => typeof d?.fecha === "string" && d.fecha >= hoy)
    .map((d) => ({
      fecha: d.fecha,
      slots: (Array.isArray(d.slots) ? d.slots : [])
        .filter((s) => typeof s?.inicio === "string" && acceso.tipos.includes(s.tipo))
    }));
  // Las pendientes muestran su duración, que depende de la configuración, y
  // el botón "Cambiar hora" necesita los horarios libres.
  pintarMisClases();

  dias = (snap.get("dias") || [])
    .filter((d) => typeof d?.fecha === "string" && d.fecha >= hoy)
    // Solo las categorías que el instructor le asignó a ESTE alumno: uno
    // matriculado únicamente en carro no ve horarios de moto.
    .map((d) => ({
      fecha: d.fecha,
      // Y solo los horarios donde cabe una cantidad que no le deje clases
      // sueltas en el paquete.
      slots: (Array.isArray(d.slots) ? d.slots : [])
        .filter((s) => acceso.tipos.includes(s.tipo))
        .filter((s) => opcionesDeSlot(s, d.fecha).length > 0)
    }))
    .filter((d) => d.slots.length > 0);

  if (dias.length === 0) {
    elSinCupos.hidden = false;
    return;
  }

  pintarFiltroClases();

  // El filtro de tipo solo vale la pena si hay clases de carro Y de moto.
  if (hayVariosTipos()) {
    elFiltro.hidden = false;
    for (const chip of elFiltro.querySelectorAll(".chip")) {
      chip.addEventListener("click", () => {
        tipoFiltro = chip.dataset.tipo;
        for (const otro of elFiltro.querySelectorAll(".chip")) {
          otro.classList.toggle("activo", otro === chip);
        }
        pintarFiltroClases();
        pintarPaso1();
      });
    }
  }

  elPaso.hidden = false;
  if (elPasos) elPasos.hidden = false;
  marcarPaso(1);
  pintarPaso1();
}

/**
 * Mueve el indicador de pasos ("Escoge la hora" → "Confirma tus datos"). Es
 * solo cosmético: el estado real es qué sección está visible.
 */
function marcarPaso(actual) {
  const paso1 = document.getElementById("paso1");
  const paso2 = document.getElementById("paso2");
  if (!paso1 || !paso2) return;
  paso1.classList.toggle("actual", actual === 1);
  paso1.classList.toggle("hecho", actual === 2);
  paso2.classList.toggle("actual", actual === 2);
}

/** Copia los valores publicados por el instructor sobre los de respaldo. */
function leerConfig(snap) {
  for (const clave of Object.keys(config)) {
    const valor = snap.get(clave);
    if (Number.isInteger(valor) && valor >= 0) config[clave] = valor;
  }
}

function pintarReglaTopes() {
  const min = config.minClasesPorReserva;
  // Con el tope técnico (20) no hay tope de verdad: no se menciona.
  const tope = config.maxClasesPorDia < TOPE_TECNICO ? config.maxClasesPorDia : null;
  const reglaDia = tope ? ` Puedes apartar máximo ${textoClases(tope)} en un mismo día.` : "";
  if (elReglaTopes) {
    elReglaTopes.textContent = (min === 1
      ? `Cada reserva es de mínimo 1 clase (${textoDuracion(1)}).`
      : `Cada reserva es de mínimo ${min} clases (${textoDuracion(min)}) seguidas.`) +
      reglaDia;
  }
  const elReglaDia = document.getElementById("regla-dia");
  if (elReglaDia) {
    elReglaDia.textContent = tope
      ? `Puedes apartar máximo ${textoClases(tope)} en un mismo día, ` +
        "contando las que ya tienes ese día."
      : "";
    elReglaDia.hidden = !tope;
  }
}

/** Lo que publica la app cuando el instructor no puso tope por día. */
const TOPE_TECNICO = 20;

/** 1 → "1 clase", 3 → "3 clases". */
function textoClases(n) {
  return n === 1 ? "1 clase" : `${n} clases`;
}

/**
 * Cantidades que se pueden pedir en algún horario publicado. Son los botones
 * de "¿Cuántas clases?": escoger una deja solo las horas donde cabe.
 */
function cantidadesOfrecidas() {
  const todas = new Set();
  for (const dia of dias) {
    for (const s of dia.slots) {
      if (tipoFiltro !== "TODOS" && s.tipo !== tipoFiltro) continue;
      for (const n of opcionesDeSlot(s, dia.fecha)) todas.add(n);
    }
  }
  return [...todas].sort((a, b) => a - b);
}

/** Los botones de cuántas clases, arriba del calendario. */
function pintarFiltroClases() {
  if (!elFiltroClases) return;
  const cantidades = cantidadesOfrecidas();
  if (!cantidades.includes(clasesFiltro)) clasesFiltro = cantidades[0] ?? null;
  elFiltroClases.innerHTML = "";
  for (const n of cantidades) {
    const chip = document.createElement("button");
    chip.type = "button";
    chip.className = "chip" + (n === clasesFiltro ? " activo" : "");
    chip.setAttribute("role", "radio");
    chip.setAttribute("aria-checked", String(n === clasesFiltro));
    chip.textContent = `${textoClases(n)} · ${textoDuracion(n)}`;
    chip.addEventListener("click", () => {
      clasesFiltro = n;
      pintarFiltroClases();
      pintarPaso1();
    });
    elFiltroClases.appendChild(chip);
  }
  if (elFiltroClasesCampo) elFiltroClasesCampo.hidden = cantidades.length === 0;
}

/**
 * 2 clases de 45 min → "1 h 30". Una clase ya agendada trae su propia duración
 * por clase: el instructor pudo cambiar la configuración después.
 */
function textoDuracion(numeroClases, minutosPorClase = config.minutosPorClase) {
  const minutos = numeroClases * minutosPorClase;
  const horas = Math.floor(minutos / 60);
  const resto = minutos % 60;
  if (horas === 0) return `${resto} min`;
  if (resto === 0) return `${horas} h`;
  return `${horas} h ${resto}`;
}

// -----------------------------------------------------------------
// Saldo del paquete
// -----------------------------------------------------------------

/**
 * "Te quedan 5 clases de carro". Si le queda menos del mínimo por reserva ya
 * no puede apartarlas solo desde aquí, así que se le dice que hable con su
 * instructor en vez de dejarlo buscando un horario que no va a aparecer.
 */
function pintarSaldo() {
  const el = document.getElementById("saldo");
  if (!el || !acceso) return;
  el.innerHTML = "";
  for (const tipo of acceso.tipos) {
    const n = acceso.restantes?.[tipo];
    if (!Number.isInteger(n)) continue;
    const nombre = tipo === "MOTO" ? "moto" : "carro";
    const fila = document.createElement("div");
    fila.className = "saldo-fila" + (n < config.minClasesPorReserva ? " saldo-bajo" : "");

    const icono = document.createElement("span");
    icono.className = "saldo-icono";
    icono.setAttribute("aria-hidden", "true");
    icono.textContent = tipo === "MOTO" ? "🏍" : "🚗";
    fila.appendChild(icono);

    const texto = document.createElement("span");
    if (n === 0) {
      texto.textContent = `Ya apartaste todas tus clases de ${nombre}.`;
    } else if (n < config.minClasesPorReserva) {
      texto.textContent =
        `Te queda ${n} clase de ${nombre}. Escríbele a tu instructor para agendarla.`;
    } else {
      texto.append("Te quedan ");
      const fuerte = document.createElement("strong");
      fuerte.textContent = `${n} clases`;
      texto.append(fuerte, ` de ${nombre}.`);
    }
    fila.appendChild(texto);
    el.appendChild(fila);
  }
  el.hidden = el.childElementCount === 0;
}

// -----------------------------------------------------------------
// Agregar al calendario del alumno
// -----------------------------------------------------------------

/** "2026-09-23" + "07:00" → Date en hora de Colombia (UTC-5, sin horario de verano). */
function fechaColombia(fecha, hhmm) {
  return new Date(`${fecha}T${hhmm}:00-05:00`);
}

/** Date → "20260923T120000Z". */
function formatoUtcIcs(d) {
  return d.toISOString().replace(/[-:]/g, "").replace(/\.\d{3}/, "");
}

/**
 * Botones para guardar la clase en Google Calendar o en cualquier calendario
 * (archivo .ics). Si la reserva aún no está confirmada, el título lo dice.
 */
function enlacesCalendario({
  fecha, inicio, numeroClases, tipo, porConfirmar, compacto,
  minutosPorClase = config.minutosPorClase
}) {
  const desde = fechaColombia(fecha, inicio);
  const hasta = new Date(desde.getTime() + numeroClases * minutosPorClase * 60000);
  const titulo = (tipo === "MOTO" ? "Clase de moto" : "Clase de manejo") +
    (porConfirmar ? " (por confirmar)" : "");
  const detalle = `${numeroClases} clases (${textoDuracion(numeroClases, minutosPorClase)}). ` +
    `Estar listo desde las ${textoHora(sumarMinutos(inicio, -config.minutosListoAntes))}.`;

  const google = new URL("https://calendar.google.com/calendar/render");
  google.searchParams.set("action", "TEMPLATE");
  google.searchParams.set("text", titulo);
  google.searchParams.set("dates", `${formatoUtcIcs(desde)}/${formatoUtcIcs(hasta)}`);
  google.searchParams.set("details", detalle);

  const ics = [
    "BEGIN:VCALENDAR",
    "VERSION:2.0",
    "PRODID:-//Clase al Volante//ES",
    "BEGIN:VEVENT",
    `UID:${fecha}-${inicio.replace(":", "")}-${token}@clase-al-volante`,
    `DTSTAMP:${formatoUtcIcs(new Date())}`,
    `DTSTART:${formatoUtcIcs(desde)}`,
    `DTEND:${formatoUtcIcs(hasta)}`,
    `SUMMARY:${titulo}`,
    `DESCRIPTION:${detalle}`,
    "BEGIN:VALARM",
    "TRIGGER:-PT60M",
    "ACTION:DISPLAY",
    `DESCRIPTION:${titulo}`,
    "END:VALARM",
    "END:VEVENT",
    "END:VCALENDAR"
  ].join("\r\n");

  const cont = document.createElement("div");
  cont.className = "calendario-links" + (compacto ? " compacto" : "");

  const aGoogle = document.createElement("a");
  aGoogle.href = google.toString();
  aGoogle.target = "_blank";
  aGoogle.rel = "noopener";
  aGoogle.textContent = compacto ? "📅 Google Calendar" : "📅 Agregar a Google Calendar";
  cont.appendChild(aGoogle);

  const aIcs = document.createElement("a");
  aIcs.href = URL.createObjectURL(new Blob([ics], { type: "text/calendar" }));
  aIcs.download = `clase-${fecha}.ics`;
  aIcs.textContent = compacto ? "Otro calendario" : "Descargar para otro calendario";
  cont.appendChild(aIcs);

  return cont;
}

// -----------------------------------------------------------------
// Clases ya agendadas (y petición de cancelación)
// -----------------------------------------------------------------

/**
 * Pinta las clases que el instructor ya le confirmó al alumno, con un botón
 * para pedir cancelarlas. Se descartan las que ya pasaron: la lista la publica
 * la app y puede tener minutos de retraso.
 */
function pintarMisClases() {
  const seccion = document.getElementById("mis-clases");
  const lista = document.getElementById("lista-clases");
  if (!seccion || !lista) return;

  const hoy = claveDeHoy();
  const vigentes = acceso.proximasClases.filter(
    (c) => typeof c?.fecha === "string" && c.fecha >= hoy
  );
  const porAprobar = acceso.reservasPendientes.filter((r) => r.fecha >= hoy);
  if (vigentes.length === 0 && porAprobar.length === 0) {
    seccion.hidden = true;
    return;
  }

  lista.innerHTML = "";
  const filas = [
    ...vigentes.map((c) => ({ clase: c, pendiente: false })),
    ...porAprobar.map((c) => ({ clase: c, pendiente: true }))
  ].sort((a, b) =>
    (a.clase.fecha + a.clase.inicio).localeCompare(b.clase.fecha + b.clase.inicio)
  );
  for (const { clase, pendiente } of filas) {
    lista.appendChild(pendiente ? filaReservaPendiente(clase) : filaClase(clase));
  }
  seccion.hidden = false;
}

/** Junta las reservas pendientes de la app con las de este navegador, sin repetir. */
function unirPendientes(publicadas, locales) {
  const vistas = new Set();
  const resultado = [];
  for (const r of [...publicadas, ...locales]) {
    if (typeof r?.fecha !== "string" || typeof r?.inicio !== "string") continue;
    const clave = r.fecha + "_" + r.inicio;
    if (vistas.has(clave)) continue;
    vistas.add(clave);
    resultado.push({
      fecha: r.fecha,
      inicio: r.inicio,
      numeroClases: Number(r.numeroClases ?? r.clases) || config.minClasesPorReserva,
      tipo: r.tipo === "MOTO" ? "MOTO" : "CARRO"
    });
  }
  return resultado;
}

/** True si ya pidió esa hora de ese día y sigue sin aprobarse. */
function yaPedida(fecha, inicio) {
  return (acceso?.reservasPendientes || []).some(
    (r) => r.fecha === fecha && r.inicio === inicio
  );
}

/** Reserva que mandó y el instructor todavía no aprueba: sin botón, solo estado. */
function filaReservaPendiente(reserva) {
  const fila = document.createElement("div");
  fila.className = "clase-agendada pendiente";

  const detalle = document.createElement("div");
  detalle.className = "detalle";

  const cuando = document.createElement("span");
  cuando.className = "cuando";
  cuando.textContent = textoDia(reserva.fecha) + " a las " + textoHora(reserva.inicio);
  detalle.appendChild(cuando);

  const n = reserva.numeroClases;
  const duracion = document.createElement("span");
  duracion.className = "duracion";
  duracion.textContent =
    (reserva.tipo === "MOTO" ? "🏍 Moto" : "🚗 Carro") +
    ` · ${n} clases (${textoDuracion(n)})`;
  detalle.appendChild(duracion);

  detalle.appendChild(pildora("⏳ Pendiente: esperando a que tu instructor la apruebe"));
  fila.appendChild(detalle);
  return fila;
}

/** Etiqueta de estado debajo de una clase. */
function pildora(texto) {
  const el = document.createElement("span");
  el.className = "pildora";
  el.textContent = texto;
  return el;
}

function filaClase(clase) {
  const fila = document.createElement("div");
  fila.className = "clase-agendada";

  const detalle = document.createElement("div");
  detalle.className = "detalle";

  const cuando = document.createElement("span");
  cuando.className = "cuando";
  cuando.textContent = textoDia(clase.fecha) + " a las " + textoHora(clase.inicio);
  detalle.appendChild(cuando);

  const n = Number(clase.numeroClases) || 1;
  // Las clases publicadas antes de que la duración fuera configurable no
  // traen el campo: todas eran de 45 minutos.
  const minutos = Number(clase.minutosPorClase) || 45;
  const duracion = document.createElement("span");
  duracion.className = "duracion";
  duracion.textContent =
    (clase.tipo === "MOTO" ? "🏍 Moto" : "🚗 Carro") +
    ` · ${textoClases(n)} (${textoDuracion(n, minutos)})`;
  detalle.appendChild(duracion);

  detalle.appendChild(enlacesCalendario({
    fecha: clase.fecha,
    inicio: clase.inicio,
    numeroClases: n,
    minutosPorClase: minutos,
    tipo: clase.tipo,
    porConfirmar: false,
    compacto: true
  }));

  fila.appendChild(detalle);

  // Si ya pidió cambiarla o cancelarla, no se le deja pedir otra cosa: se le
  // dice que está esperando la respuesta del instructor.
  const cambio = cambioPedido(clase);
  if (cambio) {
    fila.classList.add("pendiente");
    const nuevas = Number(cambio.clases);
    const mismaHora = cambio.fecha === clase.fecha && cambio.inicio === clase.inicio;
    const texto = mismaHora && nuevas
      ? `⏳ Pediste que sea de ${textoClases(nuevas)}`
      : "⏳ Pediste pasarla al " + textoDia(cambio.fecha) + " a las " +
        textoHora(cambio.inicio) + (nuevas ? ` (${textoClases(nuevas)})` : "");
    detalle.appendChild(pildora(texto + ". Esperando a que tu instructor la apruebe"));
    return fila;
  }
  if (cancelacionYaPedida(clase)) {
    fila.classList.add("pendiente");
    detalle.appendChild(
      pildora("⏳ Esperando a que tu instructor apruebe la cancelación")
    );
    return fila;
  }

  const botones = document.createElement("div");
  botones.className = "botones-clase";

  const cambiar = document.createElement("button");
  cambiar.type = "button";
  cambiar.className = "cambiar";
  cambiar.textContent = "Cambiar";
  cambiar.addEventListener("click", () => abrirCambio(clase, fila, detalle, botones));
  botones.appendChild(cambiar);

  const boton = document.createElement("button");
  boton.type = "button";
  boton.className = "cancelar";
  boton.textContent = "Cancelar";
  boton.addEventListener("click", () => abrirCancelacion(clase, fila, detalle, botones));
  botones.appendChild(boton);
  fila.appendChild(botones);

  return fila;
}

function cancelacionYaPedida(clase) {
  const id = String(clase.id || "");
  return clase.cancelacionPedida === true || leerCancelaciones().includes(id);
}

/**
 * La hora nueva que pidió para esa clase ({ fecha, inicio }), o null. La
 * publica la app; mientras no lo haga, se recuerda la pedida desde aquí.
 */
function cambioPedido(clase) {
  const publicado = clase.cambioPedido;
  if (typeof publicado?.fecha === "string" && typeof publicado?.inicio === "string") {
    return publicado;
  }
  const id = String(clase.id || "");
  const local = leerCancelacionesGuardadas()
    .find((c) => c.id === id && c.en > (acceso?.publicadoEn || 0));
  return local?.cambio || null;
}

/**
 * Cantidades a las que puede cambiar la clase en un horario: las que no le
 * dejan al instructor un hueco perdido y no le dejan clases sueltas en el
 * paquete. La clase que ya tiene devuelve sus clases al saldo.
 */
function cantidadesDeCambio(clase, posibles) {
  const n = Number(clase.numeroClases) || 1;
  const restantes = acceso?.restantes?.[clase.tipo];
  const saldo = Number.isInteger(restantes) ? restantes + n : null;
  return posibles
    .filter((c) => Number.isInteger(c) && c >= config.minClasesPorReserva)
    .filter((c) => saldo == null || c <= saldo)
    .filter((c) => dejaSaldo(c, saldo));
}

/**
 * Para mover una clase solo frena un choque, no un hueco muerto: todas las
 * cantidades que caben desde el slot (`cabenClases`; con la app de antes,
 * las que no dejan hueco).
 */
function cantidadesQueCaben(slot) {
  const min = config.minClasesPorReserva;
  if (!Number.isInteger(slot.cabenClases)) {
    return Array.isArray(slot.clases) ? slot.clases : opcionesDeSlot(slot);
  }
  const tope = Math.min(slot.cabenClases, config.maxClasesPorDia);
  return Array.from({ length: Math.max(0, tope - min + 1) }, (_, i) => min + i);
}

/**
 * Horarios a los que se puede cambiar la clase, por día:
 * `[{ fecha, horas: [{ inicio, clases: [2, 3, 4] }] }]`.
 *
 * Su mismo día sale de lo que la app publicó por clase (`horasEnSuDia`, o
 * `clasesPosibles` con la app de antes): en su misma hora sin contar la
 * cantidad que ya tiene. Las
 * demás salen de lo que el instructor publicó, así que ya vienen cruzadas
 * con su horario, su agenda, los huecos y el Pico y Placa.
 */
function opcionesDeCambio(clase) {
  const n = Number(clase.numeroClases) || 1;
  const minutos = Number(clase.minutosPorClase) || 45;
  const mismaDuracion = minutos === config.minutosPorClase;
  const porDia = new Map();
  const agregar = (fecha, inicio, clases) => {
    if (clases.length === 0) return;
    const horas = porDia.get(fecha) || new Map();
    const antes = horas.get(inicio) || [];
    horas.set(inicio, [...new Set([...antes, ...clases])].sort((a, b) => a - b));
    porDia.set(fecha, horas);
  };

  // Las horas de su mismo día, contando como libre el rato de su propia
  // clase: con 4 clases a las 2:30 puede pedir 2 a las 3:30.
  if (Array.isArray(clase.horasEnSuDia)) {
    for (const h of clase.horasEnSuDia) {
      if (!h || typeof h.inicio !== "string" || !Array.isArray(h.clases)) continue;
      const mismaHora = h.inicio === clase.inicio;
      agregar(
        clase.fecha,
        h.inicio,
        cantidadesDeCambio(clase, h.clases).filter((c) => !mismaHora || c !== n)
      );
    }
  } else if (Array.isArray(clase.clasesPosibles)) {
    agregar(
      clase.fecha,
      clase.inicio,
      cantidadesDeCambio(clase, clase.clasesPosibles).filter((c) => c !== n)
    );
  }
  for (const dia of diasPublicados) {
    for (const s of dia.slots) {
      if (s.tipo !== clase.tipo) continue;
      if (dia.fecha === clase.fecha && s.inicio === clase.inicio) continue;
      // Con la misma duración por clase sirven las cantidades publicadas.
      // Si el instructor cambió la duración después, solo se mueve tal cual
      // y donde quepa completa.
      const clases = mismaDuracion
        ? cantidadesDeCambio(clase, cantidadesQueCaben(s))
        : ((Number(s.maxClases) || config.minClasesPorReserva) *
            config.minutosPorClase >= n * minutos ? [n] : []);
      agregar(dia.fecha, s.inicio, clases);
    }
  }
  return [...porDia.keys()].sort().map((fecha) => ({
    fecha,
    horas: [...porDia.get(fecha).entries()]
      .sort(([a], [b]) => a.localeCompare(b))
      .map(([inicio, clases]) => ({ inicio, clases }))
  }));
}

/**
 * Despliega debajo de la clase un selector de día y hora para pedir moverla.
 * Igual que la cancelación, es una PETICIÓN: el instructor la aprueba.
 */
function abrirCambio(clase, fila, detalle, botones) {
  if (fila.querySelector(".panel-cancelar")) return;
  const opciones = opcionesDeCambio(clase);

  const panel = document.createElement("div");
  panel.className = "panel-cancelar";

  const volver = document.createElement("button");
  volver.type = "button";
  volver.className = "secundario";
  volver.textContent = "Volver";
  volver.addEventListener("click", () => {
    panel.remove();
    botones.hidden = false;
  });

  if (opciones.length === 0) {
    const aviso = document.createElement("p");
    aviso.textContent =
      "Ahora mismo no hay otro horario libre ni se puede cambiar cuántas " +
      "clases son. " +
      "Escríbele a tu instructor para coordinar.";
    const acciones = document.createElement("div");
    acciones.className = "acciones";
    acciones.appendChild(volver);
    panel.append(aviso, acciones);
    botones.hidden = true;
    detalle.appendChild(panel);
    return;
  }
  botones.hidden = true;

  const aviso = document.createElement("p");
  aviso.textContent =
    "Escoge el día, la hora y cuántas clases. Recuerda avisar con mínimo " +
    `${config.anticipacionHoras} horas de anticipación. Tu instructor revisa ` +
    "la petición y te confirma por WhatsApp.";
  panel.appendChild(aviso);

  const etiquetaDia = document.createElement("label");
  etiquetaDia.textContent = "Día";
  const selDia = document.createElement("select");
  for (const o of opciones) {
    const opt = document.createElement("option");
    opt.value = o.fecha;
    const dia = textoDia(o.fecha);
    opt.textContent = dia.charAt(0).toUpperCase() + dia.slice(1);
    selDia.appendChild(opt);
  }
  etiquetaDia.appendChild(selDia);

  const etiquetaHora = document.createElement("label");
  etiquetaHora.textContent = "Hora";
  const selHora = document.createElement("select");
  etiquetaHora.appendChild(selHora);

  const etiquetaClases = document.createElement("label");
  etiquetaClases.textContent = "Clases";
  const selClases = document.createElement("select");
  etiquetaClases.appendChild(selClases);

  const n = Number(clase.numeroClases) || 1;
  const minutos = Number(clase.minutosPorClase) || 45;
  const horaElegida = () => {
    const dia = opciones.find((o) => o.fecha === selDia.value) || opciones[0];
    return dia.horas.find((h) => h.inicio === selHora.value) || dia.horas[0];
  };
  const llenarClases = () => {
    selClases.innerHTML = "";
    const hora = horaElegida();
    for (const c of hora.clases) {
      const opt = document.createElement("option");
      opt.value = String(c);
      opt.textContent = `${textoClases(c)} · ${rangoHora(hora.inicio, c * minutos)}` +
        (c === n ? " (las mismas)" : "");
      selClases.appendChild(opt);
    }
    // Se queda con las clases que ya tiene si se puede.
    if (hora.clases.includes(n)) selClases.value = String(n);
  };
  const llenarHoras = () => {
    selHora.innerHTML = "";
    const elegido = opciones.find((o) => o.fecha === selDia.value) || opciones[0];
    for (const h of elegido.horas) {
      const opt = document.createElement("option");
      opt.value = h.inicio;
      opt.textContent = textoHora(h.inicio) +
        (elegido.fecha === clase.fecha && h.inicio === clase.inicio ? " (tu hora actual)" : "");
      selHora.appendChild(opt);
    }
    llenarClases();
  };
  selDia.addEventListener("change", llenarHoras);
  selHora.addEventListener("change", llenarClases);
  llenarHoras();
  panel.append(etiquetaDia, etiquetaHora, etiquetaClases);

  const campo = document.createElement("input");
  campo.type = "text";
  campo.maxLength = 200;
  campo.placeholder = "Motivo (opcional)";
  campo.setAttribute("aria-label", "Motivo del cambio (opcional)");
  panel.appendChild(campo);

  const acciones = document.createElement("div");
  acciones.className = "acciones";
  const confirmar = document.createElement("button");
  confirmar.type = "button";
  confirmar.className = "cambiar";
  confirmar.textContent = "Pedir cambio";
  confirmar.addEventListener("click", () =>
    pedirCambio(
      clase,
      { fecha: selDia.value, inicio: selHora.value, clases: Number(selClases.value) },
      campo.value.trim().slice(0, 200),
      confirmar
    )
  );
  acciones.append(volver, confirmar);
  panel.appendChild(acciones);

  detalle.appendChild(panel);
  selDia.focus();
}

/**
 * Manda la petición de cambio de hora. Usa el mismo documento que la
 * cancelación (una sola petición por clase), con la hora nueva.
 */
async function pedirCambio(clase, nueva, motivo, boton) {
  const sesionRef = String(clase.id || "");
  if (!nueva.fecha || !nueva.inicio) return;
  boton.disabled = true;
  boton.textContent = "Enviando…";
  const ref = doc(db, "cancelaciones_clase", `${token}_${sesionRef}`);
  const actuales = Number(clase.numeroClases) || 1;
  const datos = {
    ownerId,
    token,
    sesionRef,
    motivo,
    nuevaFecha: nueva.fecha,
    nuevoInicio: nueva.inicio,
    createdAt: serverTimestamp()
  };
  // Solo viaja si cambia: así la app vieja sigue entendiendo la petición.
  if (Number.isInteger(nueva.clases) && nueva.clases !== actuales) {
    datos.nuevasClases = nueva.clases;
  }
  try {
    await signInAnonymously(auth);
    await setDoc(ref, datos);
    guardarCancelacion(sesionRef, {
      fecha: nueva.fecha,
      inicio: nueva.inicio,
      ...(datos.nuevasClases ? { clases: datos.nuevasClases } : {})
    });
    pintarMisClases();
  } catch (e) {
    console.error(e);
    if (await existe(ref)) {
      mostrarError(
        "Ya habías pedido un cambio o una cancelación para esa clase. " +
        "Espera a que tu instructor responda."
      );
      return;
    }
    boton.disabled = false;
    boton.textContent = "Pedir cambio";
    mostrarError(
      "No pudimos enviar tu solicitud de cambio. Escríbele directamente a tu instructor."
    );
  }
}

/**
 * Despliega debajo de la clase el aviso de las horas de anticipación y un
 * campo para el motivo (opcional), con los botones para confirmar o volver.
 */
function abrirCancelacion(clase, fila, detalle, boton) {
  if (fila.querySelector(".panel-cancelar")) return;
  boton.hidden = true;

  const panel = document.createElement("div");
  panel.className = "panel-cancelar";

  const aviso = document.createElement("p");
  aviso.textContent =
    `Recuerda avisar con mínimo ${config.anticipacionHoras} horas de ` +
    "anticipación. Tu instructor revisa la petición y te confirma por WhatsApp.";
  panel.appendChild(aviso);

  const campo = document.createElement("input");
  campo.type = "text";
  campo.maxLength = 200;
  campo.placeholder = "Motivo (opcional)";
  campo.setAttribute("aria-label", "Motivo de la cancelación (opcional)");
  panel.appendChild(campo);

  const acciones = document.createElement("div");
  acciones.className = "acciones";
  const volver = document.createElement("button");
  volver.type = "button";
  volver.className = "secundario";
  volver.textContent = "Volver";
  volver.addEventListener("click", () => {
    panel.remove();
    boton.hidden = false;
  });
  const confirmar = document.createElement("button");
  confirmar.type = "button";
  confirmar.className = "cancelar";
  confirmar.textContent = "Pedir cancelación";
  confirmar.addEventListener("click", () =>
    pedirCancelacion(clase, campo.value.trim().slice(0, 200), confirmar)
  );
  acciones.append(volver, confirmar);
  panel.appendChild(acciones);

  detalle.appendChild(panel);
  campo.focus();
}

/**
 * Manda la petición de cancelación. NO cancela la clase: el instructor la
 * revisa y decide, porque sus términos descuentan la clase si el aviso llega
 * con menos de las horas pactadas.
 *
 * El id del documento es fijo por clase: si ya la había pedido (desde aquí u
 * otro navegador), Firestore no deja crearla de nuevo.
 */
async function pedirCancelacion(clase, motivo, boton) {
  const sesionRef = String(clase.id || "");
  boton.disabled = true;
  boton.textContent = "Enviando…";
  const ref = doc(db, "cancelaciones_clase", `${token}_${sesionRef}`);
  try {
    await signInAnonymously(auth);
    await setDoc(ref, {
      ownerId,
      token,
      sesionRef,
      motivo,
      createdAt: serverTimestamp()
    });
    guardarCancelacion(sesionRef);
    pintarMisClases();
  } catch (e) {
    console.error(e);
    if (await existe(ref)) {
      guardarCancelacion(sesionRef);
      pintarMisClases();
      mostrarError("Ya pediste cancelar esa clase. Estás esperando a que tu instructor la apruebe.");
      return;
    }
    boton.disabled = false;
    boton.textContent = "Pedir cancelación";
    mostrarError(
      "No pudimos enviar tu solicitud de cancelación. " +
      "Escríbele directamente a tu instructor."
    );
  }
}

/** True si el documento ya existe (una petición repetida). False si no se sabe. */
async function existe(ref) {
  try {
    return (await getDoc(ref)).exists();
  } catch {
    return false;
  }
}

/**
 * Clases de las que se pidió cancelación desde este navegador y que la app
 * todavía no ha alcanzado a publicar (`cancelacionPedida`). Las pedidas antes
 * de la última publicación ya no cuentan: si el instructor la rechazó, el
 * alumno vuelve a ver el botón.
 */
function leerCancelaciones() {
  return leerCancelacionesGuardadas()
    .filter((c) => c.en > (acceso?.publicadoEn || 0))
    .map((c) => c.id);
}

function leerCancelacionesGuardadas() {
  try {
    const lista = JSON.parse(localStorage.getItem("cancelaciones:" + token) || "[]");
    return Array.isArray(lista) ? lista.filter((c) => typeof c?.id === "string") : [];
  } catch {
    return [];
  }
}

/** [cambio] = { fecha, inicio } si fue un cambio de hora; null si fue cancelación. */
function guardarCancelacion(sesionRef, cambio = null) {
  try {
    const lista = [
      ...leerCancelacionesGuardadas().filter((c) => c.id !== sesionRef),
      cambio ? { id: sesionRef, en: Date.now(), cambio } : { id: sesionRef, en: Date.now() }
    ].slice(-20);
    localStorage.setItem("cancelaciones:" + token, JSON.stringify(lista));
  } catch {
    // Modo privado o almacenamiento bloqueado.
  }
}

// -----------------------------------------------------------------
// Historial: clases tomadas y canceladas
// -----------------------------------------------------------------

/**
 * Lo que ya pasó: cuántas tomó, cuántas canceló y, de cada cancelada, el
 * motivo si lo dejó. Lo publica la app con las últimas clases.
 */
function pintarHistorial() {
  const seccion = document.getElementById("historial");
  const lista = document.getElementById("lista-historial");
  const resumen = document.getElementById("resumen-historial");
  if (!seccion || !lista || !resumen) return;

  const clases = acceso.historial.filter(
    (c) => typeof c?.fecha === "string" && (c.estado === "TOMADA" || c.estado === "CANCELADA")
  );
  if (clases.length === 0) {
    seccion.hidden = true;
    return;
  }

  const sumar = (estado) => clases
    .filter((c) => c.estado === estado)
    .reduce((total, c) => total + (Number(c.numeroClases) || 1), 0);
  const tomadas = sumar("TOMADA");
  const canceladas = sumar("CANCELADA");
  resumen.innerHTML = "";
  resumen.append(
    contador(tomadas, tomadas === 1 ? "clase tomada" : "clases tomadas", "ok"),
    contador(canceladas, canceladas === 1 ? "clase cancelada" : "clases canceladas", "err")
  );

  lista.innerHTML = "";
  for (const clase of clases) lista.appendChild(filaHistorial(clase));
  seccion.hidden = false;
}

function contador(numero, texto, tono) {
  const el = document.createElement("div");
  el.className = "contador " + tono;
  const n = document.createElement("strong");
  n.textContent = String(numero);
  const t = document.createElement("span");
  t.textContent = texto;
  el.append(n, t);
  return el;
}

function filaHistorial(clase) {
  const cancelada = clase.estado === "CANCELADA";
  const fila = document.createElement("div");
  fila.className = "fila-historial" + (cancelada ? " cancelada" : "");

  const cuando = document.createElement("span");
  cuando.className = "cuando";
  const dia = textoDia(clase.fecha);
  cuando.textContent =
    dia.charAt(0).toUpperCase() + dia.slice(1) + " · " + textoHora(clase.inicio);
  fila.appendChild(cuando);

  const n = Number(clase.numeroClases) || 1;
  const detalle = document.createElement("span");
  detalle.className = "duracion";
  detalle.textContent =
    (clase.tipo === "MOTO" ? "🏍 Moto" : "🚗 Carro") +
    ` · ${n} ${n === 1 ? "clase" : "clases"} · ` +
    (cancelada ? "Cancelada" : "Tomada ✓");
  fila.appendChild(detalle);

  if (cancelada && typeof clase.motivo === "string" && clase.motivo.trim()) {
    const motivo = document.createElement("span");
    motivo.className = "motivo";
    motivo.textContent = "Motivo: " + clase.motivo.trim();
    fila.appendChild(motivo);
  }
  return fila;
}

async function cargarTerminos() {
  const snap = await getDoc(doc(db, "configuraciones_publicas", ownerId));
  if (!snap.exists()) return;
  const texto = (snap.get("terminosTexto") || "").trim();
  if (!texto) return;

  const lineas = texto.split(/\r?\n/).map((l) => l.trim()).filter(Boolean);
  if (lineas.length === 0) return;

  const lista = document.getElementById("terminosLista");
  if (!lista) return;
  lista.innerHTML = "";
  for (const linea of lineas) {
    const li = document.createElement("li");
    li.textContent = linea;
    lista.appendChild(li);
  }
}

// -----------------------------------------------------------------
// Paso 1: escoger el día en el calendario y luego la hora
// -----------------------------------------------------------------

/** Lunes primero, como los calendarios de acá. */
const NOMBRES_DOW = ["Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"];
const FMT_MES = new Intl.DateTimeFormat("es-CO", { month: "long", year: "numeric" });

/**
 * Días con cupo según los filtros activos: "YYYY-MM-DD" → sus slots. Solo
 * entran las horas donde cabe la cantidad de clases escogida sin dejar un
 * hueco perdido (eso ya lo calculó la app del instructor). El filtro de
 * carro/moto o de clases puede dejar un día sin nada, y ese día no se ofrece.
 */
function diasSegunFiltro() {
  const mapa = new Map();
  for (const dia of dias) {
    const slots = dia.slots.filter(
      (s) => (tipoFiltro === "TODOS" || s.tipo === tipoFiltro) &&
        (clasesFiltro == null || opcionesDeSlot(s, dia.fecha).includes(clasesFiltro))
    );
    if (slots.length > 0) mapa.set(dia.fecha, slots);
  }
  return mapa;
}

/**
 * Pinta el paso 1 completo. Antes esto era una lista con TODOS los días y
 * todas sus horas, y el alumno tenía que bajar medio metro de pantalla para
 * ver el jueves; ahora escoge el día en el calendario y solo ve las horas de
 * ese día.
 */
function pintarPaso1() {
  const mapa = diasSegunFiltro();
  const disponibles = [...mapa.keys()].sort();

  // Si el día que tenía escogido se quedó sin cupo (cambió el filtro, o el
  // instructor republicó), se mueve al primero que sí tenga.
  if (!diaElegido || !mapa.has(diaElegido)) diaElegido = disponibles[0] || null;
  mesVisible = primeroDelMes(diaElegido || claveDeHoy());

  pintarCalendario(mapa);
  pintarHorasDelDia(mapa);
}

function pintarCalendario(mapa) {
  if (!elCalendario) return;
  // La leyenda muestra el número de hoy subrayado, igual que en la cuadrícula.
  const muestraHoy = document.getElementById("muestra-hoy");
  if (muestraHoy) muestraHoy.textContent = String(new Date().getDate());
  elCalendario.innerHTML = "";
  elCalendario.appendChild(cabeceraDelMes());

  const encabezado = document.createElement("div");
  encabezado.className = "semana";
  for (const nombre of NOMBRES_DOW) {
    const celda = document.createElement("span");
    celda.className = "dow";
    celda.textContent = nombre;
    encabezado.appendChild(celda);
  }
  elCalendario.appendChild(encabezado);

  // La cuadrícula arranca en el lunes de la semana del día 1. Los huecos
  // del principio y del final se llenan con los días del mes anterior y del
  // siguiente: se ven más tenues y, si tienen cupo, tocarlos lleva a ese mes.
  const primero = new Date(mesVisible);
  const offset = (primero.getDay() + 6) % 7;
  const diasEnMes = new Date(
    primero.getFullYear(), primero.getMonth() + 1, 0
  ).getDate();
  const celdas = Math.ceil((offset + diasEnMes) / 7) * 7;

  let fila = null;
  for (let i = 0; i < celdas; i++) {
    if (i % 7 === 0) {
      fila = document.createElement("div");
      fila.className = "semana";
      elCalendario.appendChild(fila);
    }
    // new Date() acomoda el día 0 o el 32 en el mes que corresponde.
    const fecha = new Date(primero.getFullYear(), primero.getMonth(), i - offset + 1);
    fila.appendChild(celdaDelDia(fecha, mapa, fecha.getMonth() !== primero.getMonth()));
  }
}

function cabeceraDelMes() {
  const cabecera = document.createElement("div");
  cabecera.className = "calendario-cabecera";

  const titulo = document.createElement("span");
  titulo.className = "mes";
  titulo.textContent = FMT_MES.format(mesVisible);
  cabecera.appendChild(titulo);

  const nav = document.createElement("div");
  nav.className = "calendario-nav";
  nav.appendChild(botonDeMes(-1));
  nav.appendChild(botonDeMes(1));
  cabecera.appendChild(nav);
  return cabecera;
}

/**
 * Flecha de mes. Se apaga cuando al otro lado no hay nada publicado: el
 * instructor solo publica dos semanas, no tiene sentido pasear por el año.
 */
function botonDeMes(paso) {
  const boton = document.createElement("button");
  boton.type = "button";
  boton.textContent = paso < 0 ? "‹" : "›";
  boton.setAttribute("aria-label", paso < 0 ? "Mes anterior" : "Mes siguiente");

  const destino = new Date(mesVisible.getFullYear(), mesVisible.getMonth() + paso, 1);
  const finDestino = new Date(destino.getFullYear(), destino.getMonth() + 1, 0);
  const claves = dias.map((d) => d.fecha).sort();
  const primera = claves[0] || claveDeHoy();
  const ultima = claves[claves.length - 1] || claveDeHoy();
  boton.disabled = claveDeFecha(finDestino) < primera ||
    claveDeFecha(destino) > ultima;

  boton.addEventListener("click", () => {
    mesVisible = destino;
    pintarCalendario(diasSegunFiltro());
  });
  return boton;
}

function celdaDelDia(fecha, mapa, deOtroMes = false) {
  const clave = claveDeFecha(fecha);
  const slots = mapa.get(clave);
  const boton = document.createElement("button");
  boton.type = "button";
  boton.className = "celda" +
    (slots ? " libre" : " vacio") +
    (deOtroMes ? " otro-mes" : "") +
    (clave === diaElegido ? " escogido" : "") +
    (clave === claveDeHoy() ? " hoy" : "");

  const numero = document.createElement("span");
  numero.textContent = String(fecha.getDate());
  boton.appendChild(numero);

  if (slots) {
    const punto = document.createElement("span");
    punto.className = "punto";
    boton.appendChild(punto);
    boton.setAttribute(
      "aria-label",
      textoDia(clave) + ": " + slots.length +
        (slots.length === 1 ? " horario libre" : " horarios libres")
    );
    boton.addEventListener("click", () => {
      diaElegido = clave;
      pintarPaso1();
    });
  } else {
    boton.disabled = true;
  }
  if (clave === diaElegido) boton.setAttribute("aria-current", "date");
  return boton;
}

/** Las horas del día escogido, debajo del calendario. */
function pintarHorasDelDia(mapa) {
  elLista.innerHTML = "";

  if (!diaElegido) {
    const vacio = document.createElement("p");
    vacio.className = "nota";
    vacio.textContent = "No hay horarios disponibles para esa cantidad de clases.";
    elLista.appendChild(vacio);
    return;
  }

  const slots = mapa.get(diaElegido) || [];
  const titulo = document.createElement("h3");
  titulo.className = "dia-elegido";

  const etiqueta = etiquetaRelativa(diaElegido);
  const cuando = document.createElement("span");
  cuando.textContent = etiqueta
    ? `${etiqueta} · ${textoDia(diaElegido)}`
    : textoDia(diaElegido);
  titulo.appendChild(cuando);

  const cuantos = document.createElement("span");
  cuantos.className = "cuantos";
  cuantos.textContent = slots.length === 1
    ? "1 horario libre"
    : `${slots.length} horarios libres`;
  titulo.appendChild(cuantos);
  elLista.appendChild(titulo);

  const grid = document.createElement("div");
  grid.className = "bloques";
  for (const slot of slots) grid.appendChild(botonSlot(diaElegido, slot));
  elLista.appendChild(grid);
}

/** "2026-09-17" → Date del 1.º de septiembre de 2026 (hora local). */
function primeroDelMes(iso) {
  const [a, m] = iso.split("-").map(Number);
  return new Date(a, m - 1, 1);
}

function botonSlot(fecha, slot) {
  const boton = document.createElement("button");
  boton.type = "button";
  boton.className = "bloque";

  // De qué hora a qué hora con las clases que escogió arriba: es lo primero
  // que el alumno quiere saber y antes le tocaba sacarlo de cabeza.
  const opciones = opcionesDeSlot(slot, fecha);
  const n = opciones.includes(clasesFiltro) ? clasesFiltro : opciones[0];
  const hora = document.createElement("span");
  hora.className = "hora";
  hora.textContent = rangoHora(slot.inicio, n * config.minutosPorClase);
  boton.appendChild(hora);

  const tipo = document.createElement("span");
  tipo.className = "tipo";
  tipo.textContent =
    (slot.tipo === "MOTO" ? "🏍 Moto" : "🚗 Carro") + " · " + textoClases(n);
  boton.appendChild(tipo);

  // Si ya pidió esa misma hora, no se le deja pedirla de nuevo.
  if (yaPedida(fecha, slot.inicio)) {
    boton.classList.add("pedido");
    tipo.textContent = "⏳ Ya la pediste · esperando aprobación";
    boton.addEventListener("click", () => mostrarError(
      "Ya pediste esa clase. Está esperando a que tu instructor la apruebe."
    ));
    return boton;
  }

  boton.addEventListener("click", () => escoger(fecha, slot));
  return boton;
}

/**
 * Cuántas clases seguidas se pueden pedir en ese slot, ya con el tope diario.
 * Nunca baja del mínimo: el instructor no publica slots donde no quepa. Solo
 * se usa con disponibilidad publicada por una app vieja, sin `clases`.
 */
function topeDeSlot(slot) {
  const cabe = Number.isInteger(slot.maxClases)
    ? slot.maxClases
    : config.minClasesPorReserva;
  return Math.max(
    config.minClasesPorReserva,
    Math.min(cabe, config.maxClasesPorDia)
  );
}

/**
 * Cantidades que se pueden pedir en ese slot. Además del mínimo y el tope,
 * cuida el paquete: con 5 clases restantes se ofrecen 2, 3 o 5, pero no 4,
 * porque quedaría 1 suelta que ya no se puede programar sola.
 */
/**
 * Reservas hechas desde este navegador, para descontarlas del saldo mientras
 * la app no las ha visto. Si el navegador no deja guardar, no pasa nada: la
 * app las descuenta en su próxima revisión.
 */
function leerPedidas() {
  try {
    const lista = JSON.parse(localStorage.getItem("pedidas:" + token) || "[]");
    return Array.isArray(lista) ? lista : [];
  } catch {
    return [];
  }
}

function guardarPedidas(lista) {
  try {
    localStorage.setItem("pedidas:" + token, JSON.stringify(lista.slice(-10)));
  } catch {
    // Modo privado o almacenamiento bloqueado.
  }
}

function opcionesDeSlot(slot, fecha = slot.fecha) {
  const min = config.minClasesPorReserva;
  const restantes = acceso?.restantes?.[slot.tipo];
  // La app publica en `clases` solo las cantidades que no le dejan al
  // instructor un hueco perdido antes de la clase siguiente.
  const posibles = Array.isArray(slot.clases)
    ? slot.clases.filter((n) => Number.isInteger(n) && n >= min && n <= config.maxClasesPorDia)
    : Array.from({ length: Math.max(0, topeDeSlot(slot) - min + 1) }, (_, i) => min + i);
  // Tope por día: lo que ya tiene ese día más lo nuevo no puede pasarse.
  const libresEseDia = config.maxClasesPorDia - clasesDelDia(fecha);
  return posibles
    .filter((n) => dejaSaldo(n, restantes))
    .filter((n) => !fecha || n <= libresEseDia);
}

/**
 * Clases que el alumno ya tiene ese día: las agendadas más las que pidió y
 * siguen esperando aprobación. Cuentan para el tope diario del instructor.
 */
function clasesDelDia(fecha) {
  if (!fecha || !acceso) return 0;
  let total = 0;
  for (const c of acceso.proximasClases) {
    if (c?.fecha === fecha) total += Number(c.numeroClases) || 1;
  }
  for (const r of acceso.reservasPendientes) {
    if (r?.fecha === fecha) total += Number(r.numeroClases) || 1;
  }
  return total;
}

/**
 * True si apartar [n] deja el paquete en un saldo que se puede seguir
 * agendando: nada, o al menos el mínimo. Sin paquete (no entero), siempre.
 */
function dejaSaldo(n, restantes) {
  if (!Number.isInteger(restantes)) return true;
  const quedan = restantes - n;
  return quedan === 0 || (quedan > 0 && quedan >= config.minClasesPorReserva);
}

function escoger(fecha, slot) {
  seleccion = { fecha, ...slot };
  llenarSelectorDeClases(opcionesDeSlot(slot, fecha), clasesFiltro);
  actualizarResumen();

  elPaso.hidden = true;
  elFiltro.hidden = true;
  if (elFiltroClasesCampo) elFiltroClasesCampo.hidden = true;
  elError.hidden = true;
  elFormulario.hidden = false;
  marcarPaso(2);
  window.scrollTo({ top: 0, behavior: "smooth" });
}

function llenarSelectorDeClases(opciones, preferida = null) {
  if (!elNumClases) return;
  elNumClases.innerHTML = "";
  clasesElegidas = opciones.includes(preferida) ? preferida : opciones[0];
  for (const n of opciones) elNumClases.appendChild(opcionDeClases(n));
}

/** Botón de "N clases", con cuánto dura y a qué hora termina. */
function opcionDeClases(n) {
  const boton = document.createElement("button");
  boton.type = "button";
  boton.className = "opcion" + (n === clasesElegidas ? " elegida" : "");
  boton.dataset.clases = String(n);
  boton.setAttribute("role", "radio");
  boton.setAttribute("aria-checked", String(n === clasesElegidas));

  const cuantas = document.createElement("span");
  cuantas.className = "cuantas";
  cuantas.textContent = textoClases(n);
  boton.appendChild(cuantas);

  const detalle = document.createElement("span");
  detalle.className = "detalle";
  detalle.textContent = textoDuracion(n) + " · termina " +
    textoHora(sumarMinutos(seleccion.inicio, n * config.minutosPorClase));
  boton.appendChild(detalle);

  boton.addEventListener("click", () => {
    clasesElegidas = n;
    for (const otra of elNumClases.querySelectorAll(".opcion")) {
      const activa = Number(otra.dataset.clases) === n;
      otra.classList.toggle("elegida", activa);
      otra.setAttribute("aria-checked", String(activa));
    }
    actualizarResumen();
  });
  return boton;
}

function actualizarResumen() {
  if (!seleccion) return;
  const n = clasesElegidas;
  const fin = sumarMinutos(seleccion.inicio, n * config.minutosPorClase);

  elResumen.textContent =
    (seleccion.tipo === "MOTO" ? "Clase de moto" : "Clase de carro") +
    " el " + textoDia(seleccion.fecha) +
    ", de " + textoHora(seleccion.inicio) + " a " + textoHora(fin) + ". " +
    "Debes estar listo desde las " +
    textoHora(sumarMinutos(seleccion.inicio, -config.minutosListoAntes)) + ".";
}

btnVolver?.addEventListener("click", () => {
  seleccion = null;
  elFormulario.hidden = true;
  elError.hidden = true;
  elPaso.hidden = false;
  marcarPaso(1);
  if (hayVariosTipos()) elFiltro.hidden = false;
  pintarFiltroClases();
});

function hayVariosTipos() {
  const tipos = new Set();
  for (const dia of dias) for (const s of dia.slots) tipos.add(s.tipo);
  return tipos.size > 1;
}

// -----------------------------------------------------------------
// Paso 2: enviar la reserva
// -----------------------------------------------------------------

elFormulario?.addEventListener("submit", async (ev) => {
  ev.preventDefault();
  elError.hidden = true;
  btnEnviar.disabled = true;
  btnEnviar.textContent = "Enviando…";

  try {
    if (!seleccion) throw new Error("Escoge primero un horario.");
    if (document.getElementById("aceptaTerminos")?.checked !== true) {
      throw new Error("Debes aceptar los términos y condiciones para continuar.");
    }

    const nombre = limpiar("nombre");
    const telefono = limpiar("telefono");
    if (!nombre || !telefono) {
      throw new Error("Nombre y teléfono son obligatorios.");
    }

    const opciones = opcionesDeSlot(seleccion);
    const numeroClases = opciones.includes(clasesElegidas)
      ? clasesElegidas
      : opciones[0];
    if (!numeroClases) throw new Error("Ese horario ya no está disponible.");

    if (yaPedida(seleccion.fecha, seleccion.inicio)) {
      throw new Error(
        "Ya pediste esa clase. Está esperando a que tu instructor la apruebe."
      );
    }

    // Login anónimo: las reglas exigen estar autenticado para crear.
    await signInAnonymously(auth);

    // Id fijo por alumno, día y hora: la misma reserva no entra dos veces.
    const ref = doc(
      db, "solicitudes_clase", `${token}_${seleccion.fecha}_${seleccion.inicio}`
    );
    try {
      await setDoc(ref, {
        ownerId,
        token,
        nombre,
        telefono,
        notas: limpiar("notas"),
        fecha: seleccion.fecha,
        inicio: seleccion.inicio,
        numeroClases,
        tipoClase: seleccion.tipo,
        aceptaTerminos: true,
        createdAt: serverTimestamp()
      });
    } catch (e) {
      if (await existe(ref)) {
        throw new Error(
          "Ya pediste esa clase. Está esperando a que tu instructor la apruebe."
        );
      }
      throw e;
    }

    const pedida = {
      tipo: seleccion.tipo,
      clases: numeroClases,
      fecha: seleccion.fecha,
      inicio: seleccion.inicio,
      en: Date.now()
    };
    guardarPedidas([...leerPedidas(), pedida]);
    acceso.reservasPendientes = unirPendientes(acceso.reservasPendientes, [pedida]);
    pintarMisClases();
    if (Number.isInteger(acceso.restantes[seleccion.tipo])) {
      acceso.restantes[seleccion.tipo] -= numeroClases;
    }

    elFormulario.hidden = true;
    if (elPasos) elPasos.hidden = true;
    elExito.textContent =
      "✅ ¡Listo! Pediste " + textoClases(numeroClases) + " (" +
      textoDuracion(numeroClases) + ") el " + textoDia(seleccion.fecha) +
      " a las " + textoHora(seleccion.inicio) +
      " Queda pendiente hasta que tu instructor la apruebe; te confirma por WhatsApp.";
    elExito.appendChild(enlacesCalendario({
      fecha: seleccion.fecha,
      inicio: seleccion.inicio,
      numeroClases,
      tipo: seleccion.tipo,
      porConfirmar: true
    }));
    elExito.hidden = false;
    pintarSaldo();
  } catch (e) {
    console.error(e);
    // Los errores de Firebase traen un `code`: a esos NO les mostramos el texto
    // crudo (filtraría detalles de las reglas). Los de validación propia sí son
    // mensajes pensados para el alumno.
    if (typeof e?.code === "string") {
      mostrarError(
        e.code === "permission-denied"
          ? "El enlace no es válido o expiró. Pídeselo de nuevo a tu instructor."
          : "No pudimos apartar tu clase. Verifica tu conexión e intenta de nuevo."
      );
    } else {
      mostrarError(e?.message || "No pudimos apartar tu clase. Intenta de nuevo.");
    }
    btnEnviar.disabled = false;
    btnEnviar.textContent = "Apartar esta clase";
  }
});

// -----------------------------------------------------------------
// Utilidades
// -----------------------------------------------------------------

function limpiar(id) {
  return (document.getElementById(id)?.value || "").trim();
}

function mostrarError(msg) {
  elError.textContent = "❌ " + msg;
  elError.hidden = false;
}

/**
 * "Hoy" o "Mañana" cuando la fecha cae ahí, "" en cualquier otro caso. Ayuda al
 * alumno a ubicarse sin leer la fecha completa.
 */
function etiquetaRelativa(iso) {
  const hoy = new Date();
  const manana = new Date(hoy.getFullYear(), hoy.getMonth(), hoy.getDate() + 1);
  if (iso === claveDeHoy()) return "Hoy";
  if (iso === claveDeFecha(manana)) return "Mañana";
  return "";
}

/** "2026-09-17" → "jueves 17 de septiembre" (en hora local, sin corrimiento UTC). */
function textoDia(iso) {
  const [a, m, d] = iso.split("-").map(Number);
  return FMT_DIA.format(new Date(a, m - 1, d));
}

/** "06:30" → { hora: "6:30", sufijo: "a. m." }. Sufijo vacío si viene corrupto. */
function partesHora(hhmm) {
  const [h, m] = (hhmm || "").split(":").map(Number);
  if (!Number.isInteger(h) || !Number.isInteger(m)) {
    return { hora: hhmm || "", sufijo: "" };
  }
  const h12 = h % 12 === 0 ? 12 : h % 12;
  return {
    hora: `${h12}:${String(m).padStart(2, "0")}`,
    sufijo: h < 12 ? "a. m." : "p. m."
  };
}

/** "06:30" → "6:30 a. m." */
function textoHora(hhmm) {
  const p = partesHora(hhmm);
  return p.sufijo ? `${p.hora} ${p.sufijo}` : p.hora;
}

/**
 * "06:30" + 90 min → "6:30 – 8:00 a. m.". El sufijo se escribe una sola vez
 * salvo que el bloque cruce el mediodía ("11:00 a. m. – 12:30 p. m.").
 */
function rangoHora(inicio, minutos) {
  const a = partesHora(inicio);
  const b = partesHora(sumarMinutos(inicio, minutos));
  if (!a.sufijo || !b.sufijo) return textoHora(inicio);
  return a.sufijo === b.sufijo
    ? `${a.hora} – ${b.hora} ${b.sufijo}`
    : `${a.hora} ${a.sufijo} – ${b.hora} ${b.sufijo}`;
}

/** Suma (o resta, con negativos) minutos a "08:30". Se queda dentro del día. */
function sumarMinutos(hhmm, minutos) {
  const [h, m] = hhmm.split(":").map(Number);
  const total = Math.min(24 * 60, Math.max(0, h * 60 + m + minutos));
  return `${String(Math.floor(total / 60)).padStart(2, "0")}:` +
         `${String(total % 60).padStart(2, "0")}`;
}

/** Fecha de hoy como "YYYY-MM-DD" local, para comparar con las del documento. */
function claveDeHoy() {
  return claveDeFecha(new Date());
}

function claveDeFecha(fecha) {
  return `${fecha.getFullYear()}-` +
         `${String(fecha.getMonth() + 1).padStart(2, "0")}-` +
         `${String(fecha.getDate()).padStart(2, "0")}`;
}
