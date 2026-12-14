package com.turnero.app.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/**
 * Marca un título de sección como encabezado: TalkBack permite saltar de encabezado en
 * encabezado, que en una ficha larga es la forma de llegar rápido a "Historial".
 */
fun Modifier.encabezado(): Modifier = semantics { heading() }
