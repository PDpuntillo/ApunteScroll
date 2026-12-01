package com.apuntescroll.ui.pantallas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apuntescroll.BuildConfig
import com.apuntescroll.R
import com.apuntescroll.datos.Ajustes
import com.apuntescroll.datos.LargoTarjeta
import com.apuntescroll.ui.componentes.PantallaBase

/**
 * Ajustes. [seccionRedes] (F3) va arriba de "Largo de las tarjetas" y avisa con [SnackbarHostState].
 * Después, "Preguntas" (F4) y, solo en debug, el reloj del repaso. Al final, "Acerca de
 * ApunteScroll" (P1), con la versión.
 */
@Composable
fun PantallaAjustes(
    ajustes: Ajustes,
    modifier: Modifier = Modifier,
    seccionRedes: @Composable (SnackbarHostState) -> Unit = {},
    alAbrirAcercaDe: () -> Unit = {},
) {
    val largo by ajustes.largoTarjeta.collectAsStateWithLifecycle()
    val avisos = remember { SnackbarHostState() }

    PantallaBase(titulo = stringResource(R.string.ajustes_titulo), modifier = modifier, avisos = avisos) { margenes ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(margenes)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
        ) {
            seccionRedes(avisos)

            Text(
                text = stringResource(R.string.ajustes_largo_tarjeta),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.ajustes_largo_explicacion),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(Modifier.selectableGroup()) {
                LargoTarjeta.entries.forEach { opcion ->
                    FilaOpcion(
                        texto = stringResource(etiqueta(opcion)),
                        elegida = opcion == largo,
                        alElegir = { ajustes.cambiarLargoTarjeta(opcion) },
                    )
                }
            }

            SeccionPreguntas(ajustes)
            if (BuildConfig.DEBUG) SeccionRelojDepuracion(ajustes)

            HorizontalDivider(Modifier.padding(top = 16.dp))
            ListItem(
                onClick = alAbrirAcercaDe,
                supportingContent = { Text(stringResource(R.string.ajustes_version, BuildConfig.VERSION_NAME)) },
            ) { Text(stringResource(R.string.ajustes_acerca)) }
        }
    }
}

/** Preguntas automáticas (F4): se pueden apagar; las que escribe el usuario salen siempre. */
@Composable
private fun SeccionPreguntas(ajustes: Ajustes) {
    val automaticas by ajustes.preguntasAutomaticas.collectAsStateWithLifecycle()
    TituloSeccion(R.string.ajustes_preguntas_titulo)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = automaticas, role = Role.Switch, onValueChange = ajustes::cambiarPreguntasAutomaticas)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(stringResource(R.string.ajustes_preguntas_automaticas), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.ajustes_preguntas_automaticas_detalle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // El cambio lo maneja la fila entera; el interruptor es solo visual.
        Switch(checked = automaticas, onCheckedChange = null)
    }
}

/**
 * Solo debug: adelanta el reloj del repaso (RelojConDesfase) de a un día, para probar los
 * vencimientos en el teléfono sin cambiar la hora del sistema (que también movería otras cosas).
 */
@Composable
private fun SeccionRelojDepuracion(ajustes: Ajustes) {
    val dias by ajustes.desfaseDias.collectAsStateWithLifecycle()
    TituloSeccion(R.string.ajustes_reloj_titulo)
    Text(
        text = stringResource(R.string.ajustes_reloj_explicacion),
        modifier = Modifier.padding(horizontal = 16.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = if (dias == 0) stringResource(R.string.ajustes_reloj_hoy) else pluralStringResource(R.plurals.ajustes_reloj_dias, dias, dias),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
        style = MaterialTheme.typography.titleSmall,
    )
    FlowRow(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(onClick = { ajustes.cambiarDesfaseDias(0) }) { Text(stringResource(R.string.ajustes_reloj_volver)) }
        OutlinedButton(onClick = { ajustes.cambiarDesfaseDias(dias - 1) }, enabled = dias > 0) { Text("−1") }
        OutlinedButton(onClick = { ajustes.cambiarDesfaseDias(dias + 1) }) { Text("+1") }
        OutlinedButton(onClick = { ajustes.cambiarDesfaseDias(dias + 7) }) { Text("+7") }
    }
}

@Composable
private fun TituloSeccion(texto: Int) {
    Text(
        text = stringResource(texto),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
    )
}

/** Una opción de una lista de elección única, con un [detalle] opcional debajo. */
@Composable
internal fun FilaOpcion(texto: String, elegida: Boolean, alElegir: () -> Unit, detalle: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = elegida, onClick = alElegir, role = Role.RadioButton)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // El clic lo maneja la fila entera; el botón es solo visual.
        RadioButton(selected = elegida, onClick = null)
        Column(Modifier.padding(start = 16.dp)) {
            Text(text = texto, style = MaterialTheme.typography.bodyLarge)
            if (detalle != null) {
                Text(
                    text = detalle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun etiqueta(largo: LargoTarjeta): Int = when (largo) {
    LargoTarjeta.CORTA -> R.string.ajustes_largo_corta
    LargoTarjeta.MEDIA -> R.string.ajustes_largo_media
    LargoTarjeta.LARGA -> R.string.ajustes_largo_larga
}
