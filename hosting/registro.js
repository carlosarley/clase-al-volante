// Formulario público de inscripción.
// Lee ?ref=<uid> del URL, se autentica anónimamente en Firebase, y crea un
// documento en la colección `alumnos_pendientes` con ownerId = ref. El
// instructor lo aprueba luego desde la app y se vuelve un alumno real.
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
import { normalizarDireccion, pistaDireccion } from "./direccion.js";

const firebaseConfig = {
  apiKey: "AIzaSyDHNWqocwL3nhwv8OE5QzaOI8ng9JMSRIs",
  authDomain: "clase-al-volante.firebaseapp.com",
  projectId: "clase-al-volante"
};

const app = initializeApp(firebaseConfig);
const auth = getAuth(app);
const db = getFirestore(app);

// --- Validar que venga ?ref=<uid> ---
const params = new URLSearchParams(window.location.search);
const ownerId = (params.get("ref") || "").trim();

const formulario = document.getElementById("formulario");
const sinRef     = document.getElementById("sin-ref");
const exito      = document.getElementById("exito");
const errorBox   = document.getElementById("error");
const btnEnviar  = document.getElementById("enviar");

if (!ownerId) {
  sinRef.hidden = false;
} else {
  formulario.hidden = false;
  vigilarDireccion();
  cargarConfiguracionPublica().catch((e) => console.warn("Configuracion:", e));
}

/**
 * La dirección se guarda en el formato estándar (ver `direccion.js`) porque el
 * instructor navega hasta allá con Waze. Mientras el alumno escribe se le
 * muestra cómo va a quedar —o qué le falta— y al salir del campo se corrige
 * sola: así nadie tiene que aprenderse el formato.
 */
function vigilarDireccion() {
  const campo = document.getElementById("direccion");
  const pista = document.getElementById("pistaDireccion");
  if (!campo || !pista) return;

  const original = pista.textContent;
  const refrescar = () => {
    const valor = campo.value.trim();
    const falta = pistaDireccion(valor);
    const estandar = normalizarDireccion(valor);
    pista.classList.remove("ok", "ojo");
    if (!valor) {
      pista.textContent = original;
    } else if (falta) {
      pista.textContent = falta;
      pista.classList.add("ojo");
    } else {
      pista.textContent = `Quedará así: ${estandar}`;
      pista.classList.add("ok");
    }
  };

  campo.addEventListener("input", refrescar);
  campo.addEventListener("blur", () => {
    const estandar = normalizarDireccion(campo.value);
    if (estandar) campo.value = estandar;
    refrescar();
  });
}

async function cargarConfiguracionPublica() {
  // Los términos y los paquetes viven en la colección PÚBLICA (solo lo que el
  // alumno debe ver). La configuración privada del instructor no es legible
  // desde aquí. No requiere login para leer un doc concreto por ?ref=<uid>.
  const ref = doc(db, "configuraciones_publicas", ownerId);
  const snap = await getDoc(ref);
  if (!snap.exists()) return;
  cargarPaquetes(snap.get("paquetesClases"));
  const texto = (snap.get("terminosTexto") || "").trim();
  if (!texto) return;
  const lista = document.getElementById("terminosLista");
  if (!lista) return;
  const lineas = texto
    .split(/\r?\n/)
    .map((l) => l.trim())
    .filter((l) => l.length > 0);
  if (lineas.length === 0) return;
  lista.innerHTML = "";
  for (const linea of lineas) {
    const li = document.createElement("li");
    li.textContent = linea;
    lista.appendChild(li);
  }
}

/** Cambia las opciones de paquete por las del instructor (máximo 5). */
function cargarPaquetes(paquetes) {
  const select = document.getElementById("paqueteClases");
  if (!select || !Array.isArray(paquetes)) return;
  const validos = [...new Set(paquetes)]
    .filter((n) => Number.isInteger(n) && n >= 1 && n <= 100)
    .sort((a, b) => a - b)
    .slice(0, 5);
  if (validos.length === 0) return;
  select.innerHTML = "";
  select.appendChild(new Option("Todavía no sé", ""));
  for (const n of validos) select.appendChild(new Option(`${n} clases`, String(n)));
}

function mostrarError(msg) {
  errorBox.textContent = "❌ " + msg;
  errorBox.hidden = false;
}

function limpiar(input) {
  return (input?.value || "").trim();
}

formulario?.addEventListener("submit", async (ev) => {
  ev.preventDefault();
  errorBox.hidden = true;
  btnEnviar.disabled = true;
  btnEnviar.textContent = "Enviando…";

  try {
    // 1. Login anónimo (necesario para que las reglas dejen escribir).
    await signInAnonymously(auth);

    // 2. Recoger datos del formulario.
    const aceptaTerminos = document.getElementById("aceptaTerminos")?.checked === true;
    if (!aceptaTerminos) {
      throw new Error("Debes aceptar los términos y condiciones para continuar.");
    }

    const datos = {
      ownerId,
      nombre:         limpiar(document.getElementById("nombre")),
      telefono:       limpiar(document.getElementById("telefono")),
      // Las reglas de Firestore topan la dirección en 120 caracteres y
      // estandarizarla puede alargarla ("Cra" → "Carrera").
      direccion:      normalizarDireccion(
                        limpiar(document.getElementById("direccion"))
                      ).slice(0, 120),
      profesion:      limpiar(document.getElementById("profesion")),
      cedula:         limpiar(document.getElementById("cedula")),
      fechaExpedicion: limpiar(document.getElementById("fechaExpedicion")),
      categoriaCarro: limpiar(document.getElementById("categoriaCarro")),
      categoriaMoto:  limpiar(document.getElementById("categoriaMoto")),
      modalidad:      limpiar(document.getElementById("modalidad")) || "NORMAL",
      aceptaTerminos: true,
      aceptaTerminosAt: serverTimestamp(),
      createdAt:      serverTimestamp()
    };

    // Opcional: solo viaja si escogió uno.
    const paquete = Number(limpiar(document.getElementById("paqueteClases")));
    if (Number.isInteger(paquete) && paquete >= 1 && paquete <= 100) {
      datos.paqueteClases = paquete;
    }

    if (!datos.nombre || !datos.telefono) {
      throw new Error("Nombre y teléfono son obligatorios.");
    }

    // 3. Guardar en Firestore (las reglas validan ownerId + whitelist).
    await addDoc(collection(db, "alumnos_pendientes"), datos);

    // 4. Mostrar éxito y ocultar formulario.
    formulario.hidden = true;
    exito.hidden = false;
  } catch (e) {
    console.error(e);
    // Los errores de Firebase traen un `code` (p.ej. "permission-denied"):
    // a esos NO les mostramos el texto crudo (filtraría detalles de las
    // reglas). Los errores de validación propios (sin code) sí son mensajes
    // pensados para el alumno.
    const esErrorFirebase = typeof e?.code === "string";
    if (esErrorFirebase) {
      mostrarError(
        e.code === "permission-denied"
          ? "El enlace no es válido o expiró. Pídeselo de nuevo a tu instructor."
          : "No pudimos enviar tus datos. Verifica tu conexión e intenta de nuevo."
      );
    } else {
      mostrarError(
        e?.message ||
        "No pudimos enviar tus datos. Verifica tu conexión e intenta de nuevo."
      );
    }
    btnEnviar.disabled = false;
    btnEnviar.textContent = "Enviar mis datos";
  }
});
