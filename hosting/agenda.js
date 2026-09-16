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
// Los topes por alumno (máximo N clases al día, máximo M días con reserva) se
// muestran aquí como advertencia, pero quien los hace cumplir es la app al
// aprobar: solo ella sabe qué tiene apartado cada alumno.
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
  collection,
  addDoc,
  doc,
  getDoc,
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
const elFiltro     = document.getElementById("filtro-tipo");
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
/** Días publicados por el instructor, tal cual vienen de Firestore. */
let dias = [];
/** Filtro activo: "TODOS" | "CARRO" | "MOTO". */
let tipoFiltro = "TODOS";
/** Datos del alumno dueño del link: su nombre y qué puede apartar. */
let acceso = null;

/** Parámetros que fija el instructor; estos son los valores de respaldo. */
let config = {
  minutosListoAntes: 30,
  minutosPorClase: 45,
  minClasesPorReserva: 2,
  maxClasesPorDia: 5,
  maxDiasConReserva: 2,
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
  acceso = {
    nombre: (snap.get("nombre") || "").trim(),
    tipos: Array.isArray(tipos) && tipos.length > 0 ? tipos : ["CARRO", "MOTO"],
    proximasClases: Array.isArray(clases) ? clases : []
  };
  pintarMisClases();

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
  pintarReglaTopes();

  // Descartamos los días que ya pasaron: el instructor pudo no abrir la app en
  // varios días y el documento quedarse viejo.
  const hoy = claveDeHoy();
  dias = (snap.get("dias") || [])
    .filter((d) => typeof d?.fecha === "string" && d.fecha >= hoy)
    // Solo las categorías que el instructor le asignó a ESTE alumno: uno
    // matriculado únicamente en carro no ve horarios de moto.
    .map((d) => ({
      fecha: d.fecha,
      slots: (Array.isArray(d.slots) ? d.slots : [])
        .filter((s) => acceso.tipos.includes(s.tipo))
    }))
    .filter((d) => d.slots.length > 0);

  if (dias.length === 0) {
    elSinCupos.hidden = false;
    return;
  }

  // El filtro de tipo solo vale la pena si hay clases de carro Y de moto.
  if (hayVariosTipos()) {
    elFiltro.hidden = false;
    for (const chip of elFiltro.querySelectorAll(".chip")) {
      chip.addEventListener("click", () => {
        tipoFiltro = chip.dataset.tipo;
        for (const otro of elFiltro.querySelectorAll(".chip")) {
          otro.classList.toggle("activo", otro === chip);
        }
        pintarDias();
      });
    }
  }

  elPaso.hidden = false;
  pintarDias();
}

/** Copia los valores publicados por el instructor sobre los de respaldo. */
function leerConfig(snap) {
  for (const clave of Object.keys(config)) {
    const valor = snap.get(clave);
    if (Number.isInteger(valor) && valor >= 0) config[clave] = valor;
  }
}

function pintarReglaTopes() {
  if (!elReglaTopes) return;
  elReglaTopes.textContent =
    `Cada reserva es de mínimo ${config.minClasesPorReserva} clases ` +
    `(${textoDuracion(config.minClasesPorReserva)}) y máximo ` +
    `${config.maxClasesPorDia} en un mismo día. Puedes tener clases ` +
    `apartadas en máximo ${config.maxDiasConReserva} días a la vez.`;
}

/** 2 clases de 45 min → "1 h 30". */
function textoDuracion(numeroClases) {
  const minutos = numeroClases * config.minutosPorClase;
  const horas = Math.floor(minutos / 60);
  const resto = minutos % 60;
  if (horas === 0) return `${resto} min`;
  if (resto === 0) return `${horas} h`;
  return `${horas} h ${resto}`;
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
  if (vigentes.length === 0) {
    seccion.hidden = true;
    return;
  }

  lista.innerHTML = "";
  for (const clase of vigentes) {
    lista.appendChild(filaClase(clase));
  }
  seccion.hidden = false;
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
  const duracion = document.createElement("span");
  duracion.className = "duracion";
  duracion.textContent =
    (clase.tipo === "MOTO" ? "🏍 Moto" : "🚗 Carro") +
    ` · ${n} clases (${textoDuracion(n)})`;
  detalle.appendChild(duracion);

  fila.appendChild(detalle);

  const boton = document.createElement("button");
  boton.type = "button";
  boton.className = "cancelar";
  boton.textContent = "Cancelar";
  boton.addEventListener("click", () => pedirCancelacion(clase, boton));
  fila.appendChild(boton);

  return fila;
}

/**
 * Manda la petición de cancelación. NO cancela la clase: el instructor la
 * revisa y decide, porque sus términos descuentan la clase si el aviso llega
 * con menos de las horas pactadas.
 */
async function pedirCancelacion(clase, boton) {
  const cuando = textoDia(clase.fecha) + " a las " + textoHora(clase.inicio);
  const aviso =
    `¿Pedir la cancelación de tu clase del ${cuando}?\n\n` +
    `Recuerda avisar con mínimo ${config.anticipacionHoras} horas de ` +
    `anticipación. Tu instructor te confirma por WhatsApp.`;
  if (!window.confirm(aviso)) return;

  boton.disabled = true;
  boton.textContent = "Enviando…";
  try {
    await signInAnonymously(auth);
    await addDoc(collection(db, "cancelaciones_clase"), {
      ownerId,
      token,
      sesionRef: String(clase.id || ""),
      motivo: "",
      createdAt: serverTimestamp()
    });
    boton.textContent = "Pedida ✓";
  } catch (e) {
    console.error(e);
    boton.disabled = false;
    boton.textContent = "Cancelar";
    mostrarError(
      "No pudimos enviar tu solicitud de cancelación. " +
      "Escríbele directamente a tu instructor."
    );
  }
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
// Paso 1: escoger hora
// -----------------------------------------------------------------

function pintarDias() {
  elLista.innerHTML = "";
  let pintados = 0;

  for (const dia of dias) {
    const slots = dia.slots.filter(
      (s) => tipoFiltro === "TODOS" || s.tipo === tipoFiltro
    );
    if (slots.length === 0) continue;
    pintados++;

    const seccion = document.createElement("div");
    seccion.className = "dia";

    const titulo = document.createElement("h2");
    titulo.textContent = textoDia(dia.fecha);
    seccion.appendChild(titulo);

    const grid = document.createElement("div");
    grid.className = "bloques";
    for (const slot of slots) {
      grid.appendChild(botonSlot(dia.fecha, slot));
    }
    seccion.appendChild(grid);
    elLista.appendChild(seccion);
  }

  if (pintados === 0) {
    const vacio = document.createElement("p");
    vacio.className = "nota";
    vacio.textContent = "No hay horarios de ese tipo disponibles.";
    elLista.appendChild(vacio);
  }
}

function botonSlot(fecha, slot) {
  const boton = document.createElement("button");
  boton.type = "button";
  boton.className = "bloque";

  const hora = document.createElement("span");
  hora.className = "hora";
  hora.textContent = textoHora(slot.inicio);
  boton.appendChild(hora);

  const tope = topeDeSlot(slot);
  const tipo = document.createElement("span");
  tipo.className = "tipo";
  tipo.textContent =
    (slot.tipo === "MOTO" ? "🏍 Moto" : "🚗 Carro") +
    " · " + config.minClasesPorReserva + " a " + tope + " clases";
  boton.appendChild(tipo);

  boton.addEventListener("click", () => escoger(fecha, slot));
  return boton;
}

/**
 * Cuántas clases seguidas se pueden pedir en ese slot, ya con el tope diario.
 * Nunca baja del mínimo: el instructor no publica slots donde no quepa.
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

function escoger(fecha, slot) {
  seleccion = { fecha, ...slot };
  llenarSelectorDeClases(topeDeSlot(slot));
  actualizarResumen();

  elPaso.hidden = true;
  elFiltro.hidden = true;
  elError.hidden = true;
  elFormulario.hidden = false;
  window.scrollTo({ top: 0, behavior: "smooth" });
}

function llenarSelectorDeClases(tope) {
  elNumClases.innerHTML = "";
  const minimo = config.minClasesPorReserva;
  for (let n = minimo; n <= tope; n++) {
    const opcion = document.createElement("option");
    opcion.value = String(n);
    opcion.textContent = `${n} clases (${textoDuracion(n)})`;
    elNumClases.appendChild(opcion);
  }
  elNumClases.value = String(minimo);
}

elNumClases?.addEventListener("change", actualizarResumen);

function actualizarResumen() {
  if (!seleccion) return;
  const n = Number(elNumClases.value) || config.minClasesPorReserva;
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
  if (hayVariosTipos()) elFiltro.hidden = false;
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

    const numeroClases = Math.max(
      config.minClasesPorReserva,
      Math.min(
        Number(elNumClases.value) || config.minClasesPorReserva,
        topeDeSlot(seleccion)
      )
    );

    // Login anónimo: las reglas exigen estar autenticado para crear.
    await signInAnonymously(auth);

    await addDoc(collection(db, "solicitudes_clase"), {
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

    elFormulario.hidden = true;
    elExito.textContent =
      "✅ ¡Listo! Pediste " + numeroClases + " clases (" +
      textoDuracion(numeroClases) + ") el " + textoDia(seleccion.fecha) +
      " a las " + textoHora(seleccion.inicio) +
      ". Tu instructor te confirma por WhatsApp.";
    elExito.hidden = false;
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

/** "2026-09-17" → "jueves 17 de septiembre" (en hora local, sin corrimiento UTC). */
function textoDia(iso) {
  const [a, m, d] = iso.split("-").map(Number);
  return FMT_DIA.format(new Date(a, m - 1, d));
}

/** "06:30" → "6:30 a. m." */
function textoHora(hhmm) {
  const [h, m] = (hhmm || "").split(":").map(Number);
  if (!Number.isInteger(h) || !Number.isInteger(m)) return hhmm || "";
  const sufijo = h < 12 ? "a. m." : "p. m.";
  const h12 = h % 12 === 0 ? 12 : h % 12;
  return `${h12}:${String(m).padStart(2, "0")} ${sufijo}`;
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
  const ahora = new Date();
  return `${ahora.getFullYear()}-` +
         `${String(ahora.getMonth() + 1).padStart(2, "0")}-` +
         `${String(ahora.getDate()).padStart(2, "0")}`;
}
