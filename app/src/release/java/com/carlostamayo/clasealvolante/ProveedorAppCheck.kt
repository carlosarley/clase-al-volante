package com.carlostamayo.clasealvolante

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/** En la versión publicada: Play Integrity. La librería de depuración no entra en este build. */
internal fun proveedorAppCheck(): AppCheckProviderFactory = PlayIntegrityAppCheckProviderFactory.getInstance()
