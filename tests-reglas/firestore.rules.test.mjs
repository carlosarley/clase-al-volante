// Pruebas de firestore.rules. Correr: `npm test` dentro de tests-reglas/.
import { test, before, after, beforeEach } from "node:test";
import { readFileSync } from "node:fs";
import {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails
} from "@firebase/rules-unit-testing";
import { doc, getDoc, setDoc, deleteDoc, serverTimestamp, Timestamp } from "firebase/firestore";

const OWNER = "instructor-uid";
const TOKEN = "tok_abcdefghijklmnopqrstuvwxyz123456";
let env;

const iso = (d) => d.toISOString().slice(0, 10);
const enDias = (n) => iso(new Date(Date.now() + n * 86400000));

before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-clase-al-volante",
    firestore: {
      rules: readFileSync(new URL("../firestore.rules", import.meta.url), "utf8"),
      host: "127.0.0.1",
      port: Number(process.env.FIRESTORE_EMULATOR_HOST?.split(":")[1] ?? 8080)
    }
  });
});
after(async () => env?.cleanup());

beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, "configuraciones_publicas", OWNER), { ownerId: OWNER });
    await setDoc(doc(db, "accesos_agenda", TOKEN), {
      ownerId: OWNER, nombre: "Ana", tipos: ["CARRO"]
    });
  });
});

const anonimo = () => env.authenticatedContext("anon-1", {
  firebase: { sign_in_provider: "anonymous" }
}).firestore();
const google = (uid = OWNER) => env.authenticatedContext(uid, {
  email: `${uid}@gmail.com`, firebase: { sign_in_provider: "google.com" }
}).firestore();

const reserva = (extra = {}) => ({
  ownerId: OWNER, token: TOKEN, nombre: "Ana", telefono: "3001234567",
  fecha: enDias(2), inicio: "08:30", numeroClases: 2, tipoClase: "CARRO",
  aceptaTerminos: true, createdAt: serverTimestamp(), ...extra
});
const idReserva = (r) => `${r.token}_${r.fecha}_${r.inicio}`;

// ---- Punto 1: poison pill (createdAt tiene que ser la hora del servidor) ----
test("reserva legitima de la web con token: permitida", async () => {
  const r = reserva();
  await assertSucceeds(setDoc(doc(anonimo(), "solicitudes_clase", idReserva(r)), r));
});
test("reserva con createdAt de otro tipo: rechazada", async () => {
  for (const malo of ["hola", 12345, Timestamp.fromDate(new Date(2000, 1, 1)), null]) {
    const r = reserva({ createdAt: malo });
    await assertFails(setDoc(doc(anonimo(), "solicitudes_clase", idReserva(r)), r));
  }
});
test("reserva sin createdAt: rechazada", async () => {
  const r = reserva(); delete r.createdAt;
  await assertFails(setDoc(doc(anonimo(), "solicitudes_clase", idReserva(r)), r));
});
test("cancelacion legitima: permitida; con createdAt raro: rechazada", async () => {
  const base = { ownerId: OWNER, token: TOKEN, sesionRef: "abc", motivo: "me enfermé" };
  await assertSucceeds(setDoc(doc(anonimo(), "cancelaciones_clase", `${TOKEN}_abc`),
    { ...base, createdAt: serverTimestamp() }));
  await assertFails(setDoc(doc(anonimo(), "cancelaciones_clase", `${TOKEN}_xyz`),
    { ...base, sesionRef: "xyz", createdAt: "ayer" }));
});
test("cambio de hora legitimo: permitido", async () => {
  await assertSucceeds(setDoc(doc(anonimo(), "cancelaciones_clase", `${TOKEN}_abc`), {
    ownerId: OWNER, token: TOKEN, sesionRef: "abc", motivo: "",
    nuevaFecha: enDias(3), nuevoInicio: "10:00", nuevasClases: 2,
    createdAt: serverTimestamp()
  }));
});
const inscripcion = (extra = {}) => ({
  ownerId: OWNER, nombre: "Luis", telefono: "3009998888", aceptaTerminos: true,
  aceptaTerminosAt: serverTimestamp(), createdAt: serverTimestamp(), ...extra
});
test("inscripcion legitima: permitida", async () => {
  await assertSucceeds(setDoc(doc(anonimo(), "alumnos_pendientes", "p1"), inscripcion()));
});
test("inscripcion con createdAt o aceptaTerminosAt raros: rechazada", async () => {
  await assertFails(setDoc(doc(anonimo(), "alumnos_pendientes", "p2"), inscripcion({ createdAt: 5 })));
  await assertFails(setDoc(doc(anonimo(), "alumnos_pendientes", "p3"),
    inscripcion({ aceptaTerminosAt: "x" })));
});

// ---- Punto 2: colecciones de la app cerradas a anonimos ----
test("anonimo no escribe ni lee colecciones de la app aunque ponga su propio ownerId", async () => {
  const db = anonimo();
  for (const col of ["sesiones", "alumnos", "vehiculos", "pagos", "cotizaciones",
    "registros_fotos", "clases_teoria"]) {
    await assertFails(setDoc(doc(db, col, "x"), { ownerId: "anon-1" }));
  }
  await assertFails(setDoc(doc(db, "configuraciones", "anon-1"), { ownerId: "anon-1" }));
  await assertFails(setDoc(doc(db, "configuraciones_publicas", "anon-1"), { ownerId: "anon-1" }));
  await assertFails(setDoc(doc(db, "disponibilidad_publica", "anon-1"), { ownerId: "anon-1" }));
  await assertFails(setDoc(doc(db, "accesos_agenda", "nuevo-token"), { ownerId: "anon-1" }));
});
test("instructor con Google si escribe y lee lo suyo; otro no", async () => {
  await assertSucceeds(setDoc(doc(google(), "alumnos", "a1"), { ownerId: OWNER, nombre: "x" }));
  await assertSucceeds(getDoc(doc(google(), "alumnos", "a1")));
  await assertFails(getDoc(doc(google("otro"), "alumnos", "a1")));
  await assertSucceeds(setDoc(doc(google(), "configuraciones_publicas", OWNER), { ownerId: OWNER }));
});
test("la web puede leer lo publico con get", async () => {
  await assertSucceeds(getDoc(doc(anonimo(), "accesos_agenda", TOKEN)));
  await assertSucceeds(getDoc(doc(anonimo(), "configuraciones_publicas", OWNER)));
  await assertFails(getDoc(doc(anonimo(), "alumnos", "a1")));
});

// ---- Punto 4: spam de fechas e inscripciones a instructores inexistentes ----
test("reserva en el pasado o a mas de 90 dias: rechazada", async () => {
  for (const f of [enDias(-10), enDias(120), "2026-13-45"]) {
    const r = reserva({ fecha: f });
    await assertFails(setDoc(doc(anonimo(), "solicitudes_clase", idReserva(r)), r));
  }
  const dentro = reserva({ fecha: enDias(89) });
  await assertSucceeds(setDoc(doc(anonimo(), "solicitudes_clase", idReserva(dentro)), dentro));
});
test("reserva con hora invalida: rechazada", async () => {
  const r = reserva({ inicio: "25:99" });
  await assertFails(setDoc(doc(anonimo(), "solicitudes_clase", idReserva(r)), r));
});
test("cambio de hora a fecha pasada: rechazado", async () => {
  await assertFails(setDoc(doc(anonimo(), "cancelaciones_clase", `${TOKEN}_abc`), {
    ownerId: OWNER, token: TOKEN, sesionRef: "abc",
    nuevaFecha: enDias(-5), nuevoInicio: "10:00", createdAt: serverTimestamp()
  }));
});
test("inscripcion hacia un instructor que no existe: rechazada", async () => {
  await assertFails(setDoc(doc(anonimo(), "alumnos_pendientes", "p9"),
    inscripcion({ ownerId: "uid-inventado" })));
});
test("reserva con token ajeno al instructor: rechazada", async () => {
  const r = reserva({ ownerId: "otro-instructor" });
  await assertFails(setDoc(doc(anonimo(), "solicitudes_clase", idReserva(r)), r));
});

// ---- Punto 5: accesos_agenda ----
test("accesos_agenda: el dueno crea uno nuevo", async () => {
  await assertSucceeds(setDoc(doc(google(), "accesos_agenda", "tok_nuevo_1234567890"),
    { ownerId: OWNER, nombre: "Beto", tipos: ["CARRO", "MOTO"], actualizadoAt: serverTimestamp() }));
});
test("accesos_agenda: no se puede pisar el token de otro instructor", async () => {
  await assertFails(setDoc(doc(google("otro"), "accesos_agenda", TOKEN),
    { ownerId: "otro", nombre: "Robo", tipos: ["CARRO"] }));
});
test("accesos_agenda: el dueno actualiza (merge) pero no cambia de dueno", async () => {
  await assertSucceeds(setDoc(doc(google(), "accesos_agenda", TOKEN),
    { restantes: 3, restantesAt: serverTimestamp() }, { merge: true }));
  await assertFails(setDoc(doc(google(), "accesos_agenda", TOKEN),
    { ownerId: "otro" }, { merge: true }));
});
test("accesos_agenda: campos extra o tipos invalidos rechazados", async () => {
  await assertFails(setDoc(doc(google(), "accesos_agenda", "tok_extra_1234567890"),
    { ownerId: OWNER, nombre: "x", tipos: ["CARRO"], basura: 1 }));
  await assertFails(setDoc(doc(google(), "accesos_agenda", "tok_tipos_1234567890"),
    { ownerId: OWNER, nombre: "x", tipos: ["AVION"] }));
});
test("accesos_agenda: anonimo no actualiza", async () => {
  await assertFails(setDoc(doc(anonimo(), "accesos_agenda", TOKEN),
    { tipos: ["CARRO", "MOTO"] }, { merge: true }));
  await assertFails(deleteDoc(doc(anonimo(), "accesos_agenda", TOKEN)));
});
