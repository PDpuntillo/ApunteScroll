package com.apuntescroll.ui.acerca

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.apuntescroll.R
import com.apuntescroll.intercepcion.abrirUrl
import com.apuntescroll.ui.componentes.PantallaBase
import com.apuntescroll.ui.componentes.margenesDeLista
import com.apuntescroll.ui.pantallas.EstadoVacio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** Id de [PantallaTextoLicencia] para los avisos de los componentes de Google (no es una [TipoLicencia]). */
const val ID_AVISOS_GOOGLE = "avisos-google"

/** Estado de un archivo de assets que se lee en segundo plano. */
private sealed interface Carga<out T> {
    data object Cargando : Carga<Nothing>
    data object Error : Carga<Nothing>
    data class Lista<T>(val valor: T) : Carga<T>
}

@Composable
private fun <T> rememberAsset(ruta: String, convertir: (String) -> T): Carga<T> {
    val context = LocalContext.current
    val carga by produceState<Carga<T>>(Carga.Cargando, ruta) {
        value = withContext(Dispatchers.IO) {
            try {
                Carga.Lista(convertir(leerAsset(context, ruta)))
            } catch (e: IOException) {
                Log.w("Licencias", "No se pudo leer $ruta", e)
                Carga.Error
            } catch (e: IllegalArgumentException) {
                Log.w("Licencias", "Formato inválido en $ruta", e)
                Carga.Error
            } catch (e: IllegalStateException) {
                Log.w("Licencias", "Formato inválido en $ruta", e)
                Carga.Error
            }
        }
    }
    return carga
}

private fun leerAsset(context: Context, ruta: String): String =
    context.assets.open(ruta).bufferedReader(Charsets.UTF_8).use { it.readText() }

/**
 * "Licencias de código abierto" (P1): cada librería del release con su versión y su licencia.
 * Tocar una abre el texto de su licencia ([alAbrirTexto] con el id de [TipoLicencia]) o, si es de
 * Google y no tiene texto en la app, su página.
 */
@Composable
fun PantallaLicencias(alVolver: () -> Unit, alAbrirTexto: (String) -> Unit) {
    val context = LocalContext.current
    val carga = rememberAsset(Licencias.ARCHIVO_DEPENDENCIAS, Licencias::dependencias)
    PantallaBase(titulo = stringResource(R.string.licencias_titulo), alVolver = alVolver) { margenes ->
        when (carga) {
            Carga.Cargando -> Cargando(Modifier.padding(margenes))
            Carga.Error -> EstadoVacio(R.string.licencias_error, null, Modifier.padding(margenes))
            is Carga.Lista -> LazyColumn(Modifier.fillMaxSize(), contentPadding = margenesDeLista(margenes, abajo = 16.dp)) {
                item {
                    Text(
                        stringResource(R.string.licencias_explicacion),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                items(carga.valor, key = { "${it.grupo}:${it.version}:${it.artefactos.firstOrNull()}" }) { d ->
                    ListItem(
                        onClick = {
                            if (d.licencia.archivo != null) {
                                alAbrirTexto(d.licencia.id)
                            } else if (!abrirUrl(context, d.licencia.url)) {
                                Toast.makeText(context, R.string.acerca_sin_navegador, Toast.LENGTH_LONG).show()
                            }
                        },
                        supportingContent = {
                            Text(stringResource(R.string.licencias_detalle, d.version, d.licencia.nombre, d.artefactos.joinToString(", ")))
                        },
                    ) { Text(d.nombre) }
                }
                item {
                    HorizontalDivider()
                    ListItem(
                        onClick = { alAbrirTexto(ID_AVISOS_GOOGLE) },
                        supportingContent = { Text(stringResource(R.string.licencias_avisos_google_detalle)) },
                    ) { Text(stringResource(R.string.licencias_avisos_google)) }
                }
            }
        }
    }
}

/** El texto de una licencia ([id] de [TipoLicencia]) o los avisos de los componentes de Google ([ID_AVISOS_GOOGLE]). */
@Composable
fun PantallaTextoLicencia(id: String, alVolver: () -> Unit) {
    val context = LocalContext.current
    val tipo = TipoLicencia.deId(id)
    val titulo = tipo?.nombre ?: stringResource(R.string.licencias_avisos_google)
    // Cada elemento de la lista es un título (true) o un párrafo (false).
    val carga = when {
        tipo?.archivo != null -> rememberAsset(tipo.archivo) { texto -> Licencias.parrafos(texto).map { false to it } }
        id == ID_AVISOS_GOOGLE -> rememberAsset(Licencias.ARCHIVO_AVISOS) { texto ->
            Licencias.avisos(texto).flatMap { a -> listOf(true to a.nombre) + Licencias.parrafos(a.texto).map { false to it } }
        }
        else -> Carga.Error
    }
    PantallaBase(titulo = titulo, alVolver = alVolver) { margenes ->
        when (carga) {
            Carga.Cargando -> Cargando(Modifier.padding(margenes))
            Carga.Error -> EstadoVacio(R.string.licencias_error, null, Modifier.padding(margenes))
            is Carga.Lista -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = margenesDeLista(margenes, lados = 16.dp, arriba = 8.dp, abajo = 16.dp),
            ) {
                if (tipo != null) {
                    item {
                        TextButton(onClick = {
                            if (!abrirUrl(context, tipo.url)) {
                                Toast.makeText(context, R.string.acerca_sin_navegador, Toast.LENGTH_LONG).show()
                            }
                        }) { Text(stringResource(R.string.licencias_ver_en_la_web)) }
                    }
                }
                items(carga.valor) { (esTitulo, texto) ->
                    if (esTitulo) {
                        Text(
                            texto,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 24.dp, bottom = 4.dp).semantics { heading() },
                        )
                    } else {
                        Text(texto, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Cargando(modifier: Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}
