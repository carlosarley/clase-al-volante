package com.carlostamayo.clasealvolante

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/** En debug: proveedor de depuración (el token sale en logcat y se registra en la consola de Firebase). */
internal fun proveedorAppCheck(): AppCheckProviderFactory = DebugAppCheckProviderFactory.getInstance()
