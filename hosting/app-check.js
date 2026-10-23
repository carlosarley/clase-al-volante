// App Check en la web (regla 11 de seguridad): con reCAPTCHA v3 Firestore sabe
// que el pedido sale de esta página y no de un bot. Mientras RECAPTCHA_SITE_KEY
// esté vacía no se activa (y en la consola de Firebase App Check no se exige).
import {
  initializeAppCheck,
  ReCaptchaV3Provider
} from "https://www.gstatic.com/firebasejs/10.13.0/firebase-app-check.js";

// Site key pública de reCAPTCHA v3 (consola de Firebase → App Check → Web).
const RECAPTCHA_SITE_KEY = "";

export function activarAppCheck(app) {
  if (!RECAPTCHA_SITE_KEY) return;
  initializeAppCheck(app, {
    provider: new ReCaptchaV3Provider(RECAPTCHA_SITE_KEY),
    isTokenAutoRefreshEnabled: true
  });
}
