package com.turnero.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale

/**
 * Idioma de la configuración actual, **observable**: si el usuario cambia el idioma del
 * teléfono (o el de la app, en Android 13+) la composición se rehace con el nuevo.
 *
 * `Locale.getDefault()` dentro de un composable lee una global que Compose no observa, y los
 * nombres de días y meses quedaban en el idioma viejo hasta recrear la actividad (lint
 * `NonObservableLocale`).
 */
@Composable
@ReadOnlyComposable
fun localeActual(): Locale = LocalConfiguration.current.locales[0]
