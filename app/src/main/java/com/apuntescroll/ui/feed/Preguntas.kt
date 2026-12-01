package com.apuntescroll.ui.feed

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apuntescroll.R
import com.apuntescroll.dominio.Leitner
import com.apuntescroll.dominio.TipoPregunta
import com.apuntescroll.feed.PreguntaFeed
import com.apuntescroll.ui.componentes.AvatarMateria

private const val MAX_PREGUNTA = 300
private const val MAX_RESPUESTA = 1_000

/**
 * Una pregunta ❓ en el feed (PLAN.md, sección 6), igual en las dos pieles: la pregunta, "Ver
 * respuesta" y, con la respuesta a la vista, "La sabía" / "No la sabía" (con el mismo repaso
 * espaciado que las tarjetas). En ⋮: editar (las manuales) y borrar.
 */
@Composable
fun PostPreguntaFeed(pregunta: PreguntaFeed, marca: MarcaPregunta, acciones: AccionesFeed, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarMateria(pregunta.emoji, pregunta.color, tamano = 40.dp)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(pregunta.nombreMateria, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val documento = pregunta.pagina?.let { stringResource(R.string.feed_detalle_carrusel, pregunta.tituloDocumento, it) }
                    ?: pregunta.tituloDocumento
                Text(
                    if (pregunta.manual) documento else stringResource(R.string.pregunta_detalle_automatica, documento),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            MenuPregunta(pregunta, acciones)
        }
        OutlinedCard(Modifier.fillMaxWidth().padding(top = 8.dp, end = 8.dp)) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painterResource(R.drawable.ic_pregunta_feed),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        stringResource(etiqueta(pregunta.tipo)),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                Text(
                    pregunta.pregunta,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                )
                EtiquetaRepasoDepuracion(marca.repaso ?: pregunta.repaso, nueva = pregunta.nueva && marca.repaso == null)
                if (!marca.revelada) {
                    FilledTonalButton(onClick = { acciones.alRevelar(pregunta) }, modifier = Modifier.padding(top = 12.dp)) {
                        Text(stringResource(R.string.pregunta_ver_respuesta))
                    }
                } else {
                    Respuesta(pregunta, marca, acciones)
                }
            }
        }
    }
}

@Composable
private fun Respuesta(pregunta: PreguntaFeed, marca: MarcaPregunta, acciones: AccionesFeed) {
    // Se anuncia una vez, al aparecer (TalkBack).
    Column(Modifier.padding(top = 12.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        Text(
            stringResource(R.string.pregunta_respuesta),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(pregunta.respuestaVisible, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
    }
    FlowRow(
        modifier = Modifier.padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        BotonRespuesta(R.string.pregunta_la_sabia, elegida = marca.sabia == true) { acciones.alResponder(pregunta, true) }
        BotonRespuesta(R.string.pregunta_no_la_sabia, elegida = marca.sabia == false) { acciones.alResponder(pregunta, false) }
    }
    marca.sabia?.let { sabia ->
        val dias = if (sabia) Leitner.dias(marca.repaso?.caja ?: 1) else 1
        Text(
            if (dias <= 1) stringResource(R.string.pregunta_vuelve_manana) else pluralStringResource(R.plurals.pregunta_vuelve_en_dias, dias, dias),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** "La sabía" / "No la sabía": la elegida va llena y con un tilde. Tocarla otra vez la deshace. */
@Composable
private fun BotonRespuesta(@StringRes texto: Int, elegida: Boolean, alTocar: () -> Unit) {
    val estado = stringResource(if (elegida) R.string.pregunta_elegida else R.string.feed_estado_no_sabida)
    val semantica = Modifier.semantics { stateDescription = estado }
    if (elegida) {
        Button(onClick = alTocar, modifier = semantica) {
            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(texto), modifier = Modifier.padding(start = 6.dp))
        }
    } else {
        OutlinedButton(onClick = alTocar, modifier = semantica) { Text(stringResource(texto)) }
    }
}

@Composable
private fun MenuPregunta(pregunta: PreguntaFeed, acciones: AccionesFeed) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { abierto = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.pregunta_opciones))
        }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            if (pregunta.manual) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.pregunta_editar)) },
                    onClick = {
                        abierto = false
                        acciones.alEditarPregunta(pregunta)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.pregunta_borrar)) },
                onClick = {
                    abierto = false
                    acciones.alBorrarPregunta(pregunta)
                },
            )
        }
    }
}

@StringRes
private fun etiqueta(tipo: TipoPregunta): Int = when (tipo) {
    TipoPregunta.MANUAL -> R.string.pregunta_etiqueta_manual
    TipoPregunta.DEFINICION -> R.string.pregunta_etiqueta_definicion
    TipoPregunta.COMPLETAR -> R.string.pregunta_etiqueta_completar
}

/**
 * Los diálogos de preguntas del [viewModel]: crear (💬), editar y confirmar el borrado. Los
 * muestran el feed y el hilo (comparten el FeedViewModel).
 */
@Composable
fun DialogosPregunta(viewModel: FeedViewModel) {
    val dialogo by viewModel.dialogo.collectAsStateWithLifecycle()
    val context = LocalContext.current.applicationContext
    when (val d = dialogo) {
        null -> Unit
        is DialogoPregunta.Nueva -> DialogoEditarPregunta(
            titulo = R.string.pregunta_nueva_titulo,
            textoTarjeta = d.tarjeta.texto,
            preguntaInicial = "",
            respuestaInicial = "",
            clave = "n${d.tarjeta.id}",
            alGuardar = { pregunta, respuesta ->
                viewModel.guardarPregunta(pregunta, respuesta)
                Toast.makeText(context, R.string.pregunta_guardada, Toast.LENGTH_SHORT).show()
            },
            alCancelar = viewModel::cerrarDialogo,
        )
        is DialogoPregunta.Editar -> DialogoEditarPregunta(
            titulo = R.string.pregunta_editar_titulo,
            textoTarjeta = d.pregunta.textoTarjeta,
            preguntaInicial = d.pregunta.pregunta,
            respuestaInicial = d.pregunta.respuesta.orEmpty(),
            clave = "e${d.pregunta.id}",
            alGuardar = viewModel::guardarPregunta,
            alCancelar = viewModel::cerrarDialogo,
        )
        is DialogoPregunta.Borrar -> AlertDialog(
            onDismissRequest = viewModel::cerrarDialogo,
            title = { Text(stringResource(R.string.pregunta_borrar_titulo)) },
            text = {
                Text(stringResource(if (d.pregunta.manual) R.string.pregunta_borrar_manual else R.string.pregunta_borrar_automatica))
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmarBorrarPregunta) { Text(stringResource(R.string.accion_borrar)) }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cerrarDialogo) { Text(stringResource(R.string.accion_cancelar)) }
            },
        )
    }
}

/** Escribir o corregir una pregunta. Sin respuesta, la respuesta es la tarjeta ([textoTarjeta]). */
@Composable
private fun DialogoEditarPregunta(
    @StringRes titulo: Int,
    textoTarjeta: String?,
    preguntaInicial: String,
    respuestaInicial: String,
    clave: String,
    alGuardar: (pregunta: String, respuesta: String) -> Unit,
    alCancelar: () -> Unit,
) {
    var pregunta by rememberSaveable(clave) { mutableStateOf(preguntaInicial) }
    var respuesta by rememberSaveable(clave) { mutableStateOf(respuestaInicial) }
    var mostrarError by rememberSaveable(clave) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = alCancelar,
        title = { Text(stringResource(titulo)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (!textoTarjeta.isNullOrBlank()) {
                    Text(
                        textoTarjeta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                OutlinedTextField(
                    value = pregunta,
                    onValueChange = {
                        pregunta = it.take(MAX_PREGUNTA)
                        mostrarError = false
                    },
                    label = { Text(stringResource(R.string.pregunta_campo)) },
                    placeholder = { Text(stringResource(R.string.pregunta_campo_ejemplo)) },
                    isError = mostrarError,
                    supportingText = if (mostrarError) {
                        { Text(stringResource(R.string.pregunta_vacia)) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = respuesta,
                    onValueChange = { respuesta = it.take(MAX_RESPUESTA) },
                    label = { Text(stringResource(R.string.pregunta_campo_respuesta)) },
                    supportingText = { Text(stringResource(R.string.pregunta_respuesta_ayuda)) },
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (pregunta.isBlank()) mostrarError = true else alGuardar(pregunta, respuesta) }) {
                Text(stringResource(R.string.accion_guardar))
            }
        },
        dismissButton = {
            TextButton(onClick = alCancelar) { Text(stringResource(R.string.accion_cancelar)) }
        },
    )
}
