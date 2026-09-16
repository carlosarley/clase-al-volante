package com.carlostamayo.clasealvolante.data.sync

/**
 * Estado de sincronización de cada registro local frente a Firebase.
 * Base del modelo offline-first: Room es la fuente de verdad; estos
 * estados indican qué falta empujar a la nube.
 */
enum class SyncStatus {
    PENDING_UPLOAD, // creado/modificado localmente, falta subir
    SYNCED,         // alineado con Firebase
    PENDING_DELETE  // borrado localmente, falta borrar en la nube
}
