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
  cargarTerminosPersonalizados().catch((e) => console.warn("Terminos:", e));
}

async function cargarTerminosPersonalizados() {
  // Los términos viven en la colección PÚBLICA (solo el texto que el alumno
  // debe ver). La configuración privada del instructor no es legible desde
  // aquí. No requiere login para leer un doc concreto por ?ref=<uid>.
  const ref = doc(db, "configuraciones_publicas", ownerId);
  const snap = await getDoc(ref);
  if (!snap.exists()) return;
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
      direccion:      limpiar(document.getElementById("direccion")),
      profesion:      limpiar(document.getElementById("profesion")),
      categoriaCarro: limpiar(document.getElementById("categoriaCarro")),
      categoriaMoto:  limpiar(document.getElementById("categoriaMoto")),
      modalidad:      limpiar(document.getElementById("modalidad")) || "NORMAL",
      aceptaTerminos: true,
      aceptaTerminosAt: serverTimestamp(),
      createdAt:      serverTimestamp()
    };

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
