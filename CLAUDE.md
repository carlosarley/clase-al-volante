# Clase al Volante

App Android (Kotlin + Room) para instructores de conducción: alumnos, vehículos y agenda de clases, con sincronización a Firebase (Auth + Firestore) y un sitio público en Firebase Hosting (`hosting/`: registro, agenda y privacidad).

## Seguridad

Línea base de The Architect (`knowledge/building-blocks/security-baseline.md`). Se cumple en el servidor (reglas de Firestore, config de Firebase): lo que valida la app es UX. ⚠️ = pendiente.

1. **Claves**: la config de Firebase es pública por diseño (restringir la `apiKey` web por dominio en Google Cloud); ninguna llave de terceros va en la app ni en `hosting/`. Si aparece una, va a Cloud Functions + Secret Manager.
2. **Git**: `google-services.json`, `local.properties`, `keystore.properties`, `*.jks` y `*.keystore` ignorados (`ci/google-services.ejemplo.json` es el modelo). Si algo se filtra, se rota. gitleaks revisa todo el historial en CI (falsos positivos revisados en `.gitleaksignore`).
3. **Clave pública**: el cliente usa el SDK con la config pública; el Admin SDK solo en servidor, si algún día lo hay.
4. **Reglas**: toda colección nueva lleva su bloque en `firestore.rules` el mismo día; nunca `allow read, write: if true`. Probar con el emulador antes de `firebase deploy --only firestore:rules`.
5. **Datos sensibles**: datos de alumnos (nombre, celular, documento) solo bajo el `ownerId` del instructor. Evaluado el 2026-10-23: Room guarda nombre, teléfono y dirección (no son datos sensibles por la Ley 1581) y Android cifra el almacenamiento; si algún día se guarda un documento de identidad, pasar a SQLCipher.
6. **Acceso**: cada documento lleva `ownerId` y las reglas exigen `ownerId == request.auth.uid` para leer, crear, editar y borrar.
7. **Campos protegidos**: `ownerId` no cambia en un update y las creaciones limitan las llaves con `keys().hasOnly([...])`. Cada campo nuevo se agrega a esa lista a propósito, no por defecto.
8. **Sesión**: sin web autenticada (el sitio es público). Firebase Auth guarda la sesión en el celular; cerrar sesión borra la sesión local.
9. **Contraseñas**: solo Firebase Auth; nunca se guardan.
10. **Intentos de login**: protección de abuso de Firebase Auth activa; errores genéricos.
11. **Bots**: App Check con Play Integrity en la app (`AppContainer`) y reCAPTCHA v3 en la web (`hosting/app-check.js`, apagado mientras `RECAPTCHA_SITE_KEY` esté vacía). Se exige en la consola de Firebase (App Check → Firestore → Aplicar).
12. **Monitoreo**: alertas de presupuesto en Google Cloud y de uso de Firestore en la consola (configuración manual).
13. **Entradas**: las reglas validan tipos y longitudes de cada campo; los formularios de `hosting/` validan antes de escribir.
14. **Escape**: en `hosting/*.js` usar `textContent`, nunca `innerHTML` con datos del usuario.
15. **Subidas**: hoy no hay subida de archivos. Si llega, Storage con reglas de tipo, tamaño y ruta por `ownerId`.
16. **Respuestas**: consultas de Firestore con `where ownerId` + `limit`; nada de leer colecciones completas.
17. **Cabeceras**: CSP, HSTS, nosniff, `X-Frame-Options`, Referrer-Policy y Permissions-Policy ya están en `firebase.json`; mantenerlas al agregar páginas.
18. **HTTPS**: Hosting fuerza HTTPS + HSTS; sin tráfico en claro en Android.
19. **Dependencias**: Dependabot (gradle + actions) y gitleaks en `.github/workflows/ci.yml`.
