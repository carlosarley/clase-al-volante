// Formato estándar de direcciones colombianas para el formulario web.
//
// Es el gemelo de `DireccionColombia.kt` en la app: las mismas reglas, para que
// la dirección salga igual la escriba el alumno desde el navegador o el
// instructor desde el teléfono. Si aquí se cambia una regla, allá también.
//
//     "cra45#23-12"        → "Carrera 45 #23-12"
//     "Kr 45 No 23 - 12"   → "Carrera 45 #23-12"
//     "calle 45 a # 23 b-12, barrio laureles"
//                          → "Calle 45A #23B-12, Barrio Laureles"
//
// Con la dirección así, Waze y Google Maps la encuentran. Escrita "a la
// colombiana suelta" ("por la iglesia, casa blanca") no hay mapa que ayude, y
// para eso está `pistaDireccion`, que avisa qué le falta.

export const EJEMPLO_DIRECCION = "Calle 45 #23-12, Barrio Laureles";

/** Abreviatura (en minúscula, sin tildes ni punto) → forma canónica. */
const TIPOS_VIA = mapaDeTipos({
  Calle: ["calle", "cl", "cll", "clle", "cle", "c"],
  Carrera: ["carrera", "cra", "crra", "cr", "kra", "kr", "krra", "k", "car"],
  Avenida: ["avenida", "av", "avd", "avda", "ave"],
  Diagonal: ["diagonal", "dg", "diag", "dgnal"],
  Transversal: ["transversal", "tv", "trans", "transv", "tr", "tras"],
  Circular: ["circular", "cq", "circ"],
  Autopista: ["autopista", "aut", "autop"],
  Vereda: ["vereda", "vda"],
  Km: ["km", "kilometro"],
  Manzana: ["manzana", "mz", "mza", "mzn"],
  Barrio: ["barrio", "brr", "bro"],
  Conjunto: ["conjunto", "cjto", "conj"],
  "Urbanización": ["urbanizacion", "urb"],
  Edificio: ["edificio", "ed", "edif"],
  Bloque: ["bloque", "bl", "blq", "blo"],
  Torre: ["torre", "tor", "tre"],
  Apto: ["apartamento", "apto", "apt", "ap", "apr"],
  Interior: ["interior", "int"],
  Piso: ["piso", "ps"],
  Casa: ["casa", "csa"],
  Oficina: ["oficina", "of", "ofc"],
  Local: ["local", "lc"],
  Sur: ["sur"],
  Norte: ["norte", "nte"],
  Este: ["este"],
  Oeste: ["oeste", "occidente"],
  Bis: ["bis"]
});

/** Palabras que se quedan en minúscula dentro de un nombre ("Barrio de la Paz"). */
const MINUSCULAS = new Set(["de", "del", "la", "las", "los", "el", "y", "en", "a", "con"]);

const MARCA_NUMERO = /(?:#|n[°ºo]\.?|nros?\.?|n[uú]m(?:ero)?\.?)\s*(?=\d)/gi;
const PLACA = /(\d[A-Za-z]?)\s*[-–—]\s*(\d)/g;
/** "#23-12 Sur - 40": el guion también une después del cardinal. */
const PLACA_FINAL = /(\d[A-Za-z]?|Sur|Norte|Este|Oeste|Bis)\s*[-–—]\s*(\d)/g;
const TIPO_PEGADO = /(?<=\p{L})(?=\d)/gu;
const NUMERO_PEGADO = /(?<=\d)(?=\p{L}{2,})/gu;
/** "45 a #" → "45a #". Solo a–h: son las letras de la nomenclatura. */
const LETRA_SUELTA = /(\d)\s+([a-hA-H])(?![A-Za-z])/g;
const LETRA_PEGADA = /(\d)([a-z])(?![a-z])/g;

/** Devuelve la dirección en el formato estándar. El texto vacío se queda vacío. */
export function normalizarDireccion(texto) {
  const base = (texto || "").trim().replace(/\s+/g, " ");
  if (!base) return "";

  const conMarcas = base
    .replace(TIPO_PEGADO, " ")
    .replace(NUMERO_PEGADO, " ")
    .replace(MARCA_NUMERO, " # ")
    .replace(PLACA, "$1-$2")
    .replace(LETRA_SUELTA, "$1$2")
    .replace(/\s+/g, " ");

  return conMarcas
    .split(",")
    .map(arreglarSegmento)
    .filter((s) => s.length > 0)
    .join(", ")
    // La letra de nomenclatura ya quedó pegada: ahora sí se une "23B - 12".
    .replace(PLACA_FINAL, "$1-$2")
    // El "#" va pegado a la placa: "Calle 45 #23-12".
    .replace(/#\s+/g, "#")
    .trim();
}

/**
 * Qué le falta a la dirección para que el mapa la encuentre, o "" si está bien.
 * La dirección vacía no se advierte: es opcional.
 */
export function pistaDireccion(texto) {
  // Se juzga la dirección ya estandarizada: "Kr 45 No 23-12" está bien escrita
  // aunque no traiga "#".
  const limpio = normalizarDireccion(texto);
  if (!limpio) return "";
  if (!/\d/.test(limpio)) return `Agrégale el número: "${EJEMPLO_DIRECCION}".`;
  if (!limpio.includes("#")) {
    return `Escríbela como "${EJEMPLO_DIRECCION}" para que Waze la encuentre.`;
  }
  return "";
}

// -----------------------------------------------------------------
// Interno
// -----------------------------------------------------------------

function arreglarSegmento(segmento) {
  const palabras = segmento.trim().split(" ").filter(Boolean);
  if (palabras.length === 0) return "";

  const canonicas = palabras.map((p) => TIPOS_VIA[clave(p)] || capitalizar(p));

  // "45 A #23-12" → "45A #23-12": una letra sola después de un número es
  // nomenclatura, no una palabra.
  const pegadas = [];
  for (const palabra of canonicas) {
    const previa = pegadas[pegadas.length - 1];
    const esLetraSola = /^[a-hA-H]$/.test(palabra);
    if (esLetraSola && previa && /\d$/.test(previa)) {
      pegadas[pegadas.length - 1] = previa + palabra.toUpperCase();
    } else {
      pegadas.push(palabra);
    }
  }

  return pegadas
    .map((p) => p.replace(LETRA_PEGADA, (_, d, l) => d + l.toUpperCase()))
    .join(" ");
}

/** "Cra.," → "cra": minúsculas, sin tildes y sin puntuación de los bordes. */
function clave(palabra) {
  return sinTildes(palabra).replace(/^[.,·\-°º]+|[.,·\-°º]+$/g, "");
}

function capitalizar(palabra) {
  if (/\d/.test(palabra)) return palabra;
  const k = sinTildes(palabra);
  if (MINUSCULAS.has(k)) return k;
  return palabra.charAt(0).toUpperCase() + palabra.slice(1).toLowerCase();
}

function sinTildes(texto) {
  return texto.trim().toLowerCase().normalize("NFD").replace(/\p{M}+/gu, "");
}

function mapaDeTipos(porCanonica) {
  const mapa = {};
  for (const [canonica, claves] of Object.entries(porCanonica)) {
    for (const c of claves) mapa[c] = canonica;
  }
  return mapa;
}
