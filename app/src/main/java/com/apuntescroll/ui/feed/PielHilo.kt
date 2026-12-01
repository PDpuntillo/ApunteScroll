package com.apuntescroll.ui.feed

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apuntescroll.R
import com.apuntescroll.feed.FiltroFeed
import com.apuntescroll.feed.ItemEnPantalla
import com.apuntescroll.feed.Lectura
import com.apuntescroll.feed.PostFeed
import com.apuntescroll.feed.PostPregunta
import com.apuntescroll.feed.PreguntaFeed
import com.apuntescroll.feed.TarjetaFeed
import com.apuntescroll.ui.componentes.AvatarMateria
import com.apuntescroll.ui.componentes.margenesDeLista
import kotlin.math.max
import kotlin.math.min

/** Acciones que el feed le pasa a cada publicación. */
class AccionesFeed(
    val alLoSe: (PostFeed) -> Unit,
    val alLoSeTarjeta: (TarjetaFeed) -> Unit,
    val alGuardar: (PostFeed) -> Unit,
    val alVer: (TarjetaFeed) -> Unit,
    /** Abre el hilo completo de la sección de la tarjeta, en esa tarjeta. */
    val alAbrirHilo: (TarjetaFeed) -> Unit,
    val alFiltrar: (FiltroFeed) -> Unit,
    val alVolverAEmpezar: () -> Unit,
    /** La tarjeta en foco se leyó (pantalla interceptada, F3). null: no se cuentan lecturas. */
    val alLeer: ((TarjetaFeed) -> Unit)? = null,
    /** 🔁 en una tarjeta. La clave es la de la publicación donde se tocó (null en el hilo). */
    val alRepasarPronto: (TarjetaFeed, String?) -> Unit = { _, _ -> },
    /** 💬: escribir una pregunta sobre la tarjeta. */
    val alCrearPregunta: (TarjetaFeed) -> Unit = {},
    val alRevelar: (PreguntaFeed) -> Unit = {},
    /** "La sabía" (true) o "No la sabía" (false). */
    val alResponder: (PreguntaFeed, Boolean) -> Unit = { _, _ -> },
    val alEditarPregunta: (PreguntaFeed) -> Unit = {},
    val alBorrarPregunta: (PreguntaFeed) -> Unit = {},
    val alRepasoLibre: () -> Unit = {},
    val alSalirRepasoLibre: () -> Unit = {},
)

/**
 * Hilo (estilo X): una tarjeta por publicación, en una lista con separadores, y las preguntas ❓
 * entre ellas. [margenes] no incluye la barra de arriba (la lista empieza debajo de ella).
 * [cabecera] y [pie] van como primer y último elemento de la lista.
 */
@Composable
fun FeedHilo(
    estado: EstadoFeed,
    marcas: Map<Long, MarcaTarjeta>,
    marcasPreguntas: Map<Long, MarcaPregunta>,
    margenes: PaddingValues,
    lista: LazyListState,
    acciones: AccionesFeed,
    cabecera: @Composable () -> Unit = {},
    pie: @Composable () -> Unit = {},
) {
    val visibles by remember(lista) { derivedStateOf { clavesVisibles(lista) } }
    val foco by remember(lista) { derivedStateOf { claveEnFoco(lista) } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val conTextoLoSe = maxWidth >= anchoParaTextoLoSe(ANCHO_HILO_CON_TEXTO)
        LazyColumn(
            state = lista,
            modifier = Modifier.fillMaxSize(),
            contentPadding = margenesDeLista(margenes),
        ) {
            item(key = CLAVE_CABECERA, contentType = CLAVE_CABECERA) { cabecera() }
            item(key = "filtros", contentType = "filtros") {
                FilaFiltros(estado.materias, estado.filtro, estado.hayGuardadas, acciones.alFiltrar)
                HorizontalDivider()
            }
            if (estado.repasoLibre) {
                item(key = CLAVE_LIBRE, contentType = CLAVE_LIBRE) { AvisoRepasoLibre(acciones.alSalirRepasoLibre) }
            }
            items(estado.posts, key = { it.clave }, contentType = { if (it is PostPregunta) "pregunta" else "hilo" }) { publicacion ->
                when (publicacion) {
                    is PostPregunta -> PostPreguntaFeed(
                        pregunta = publicacion.pregunta,
                        marca = marcasPreguntas[publicacion.pregunta.id] ?: MarcaPregunta(),
                        acciones = acciones,
                        modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                    )
                    is PostFeed -> {
                        val tarjeta = publicacion.primera
                        PostHilo(
                            post = publicacion,
                            marca = marcaDe(tarjeta, marcas, estado.ahora),
                            acciones = acciones,
                            conBotonHilo = publicacion.totalSeccion > 1,
                            conTextoLoSe = conTextoLoSe,
                        )
                        RegistrarVista(clave = publicacion.clave, activo = publicacion.clave in visibles) { acciones.alVer(tarjeta) }
                        acciones.alLeer?.let { alLeer ->
                            RegistrarVista(
                                clave = "l${publicacion.clave}",
                                activo = publicacion.clave == foco,
                                ms = Lectura.msLectura(tarjeta.texto.length),
                            ) { alLeer(tarjeta) }
                        }
                    }
                }
                HorizontalDivider()
            }
            item(key = "fin", contentType = "fin") {
                EstasAlDia(
                    vacio = estado.posts.isEmpty(),
                    filtro = estado.filtro,
                    repasoLibre = estado.repasoLibre,
                    acciones = acciones,
                )
            }
            item(key = CLAVE_PIE, contentType = CLAVE_PIE) { pie() }
        }
    }
}

/** Claves de los elementos de la lista que no son publicaciones. */
const val CLAVE_CABECERA = "cabecera"
const val CLAVE_PIE = "pie"
const val CLAVE_LIBRE = "libre"
private val CLAVES_FIJAS = setOf(CLAVE_CABECERA, CLAVE_PIE, CLAVE_LIBRE, "filtros", "historias", "fin")

/** Desde este ancho de la lista, el ♥ del Hilo lleva el texto "Lo sé" (si no, solo el ícono). */
private val ANCHO_HILO_CON_TEXTO = 420.dp

/** [base] más lo que crecen los textos con la letra agrandada. */
@Composable
internal fun anchoParaTextoLoSe(base: Dp): Dp = base + 80.dp * (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)

/**
 * Una tarjeta como publicación del Hilo. También la usa la pantalla del hilo completo. Acciones:
 * ♥ lo sé, 💬 pregunta, 🔁 repasar pronto y 🔖 guardar; el botón "3/12" (posición en la sección
 * completa) abre el hilo en esta tarjeta. [conTextoLoSe]: si hay lugar, el ♥ dice "Lo sé".
 */
@Composable
fun PostHilo(post: PostFeed, marca: MarcaTarjeta, acciones: AccionesFeed, conBotonHilo: Boolean, conTextoLoSe: Boolean = true) {
    val t = post.primera
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp)) {
        AvatarMateria(t.emoji, t.color, tamano = 40.dp)
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            // Materia · documento · página en un renglón. La página no se corta nunca (en el hilo
            // es lo único que cambia de una tarjeta a otra); la materia tiene un tope, y el
            // documento usa lo que queda y se corta con "…" si no entra.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    t.nombreMateria,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 140.dp),
                )
                Text(
                    stringResource(R.string.feed_detalle_documento, t.tituloDocumento),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 6.dp).weight(1f, fill = false),
                )
                Text(
                    stringResource(R.string.feed_detalle_pagina, t.pagina),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            if (post.conTitulo) {
                Text(
                    t.tituloSeccion ?: stringResource(R.string.seccion_pagina, t.paginaInicioSeccion),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 2.dp).semantics { heading() },
                )
            }
            Text(
                t.texto,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 4.dp),
            )
            EtiquetaRepasoDepuracion(marca.repaso ?: t.repaso, nueva = t.nueva && marca.repaso == null, Modifier.padding(top = 4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                BotonLoSe(marca.sabida, alTocar = { acciones.alLoSe(post) }, conTexto = conTextoLoSe)
                BotonPregunta(alTocar = { acciones.alCrearPregunta(t) })
                BotonRepasar(marca.repasar, alTocar = { acciones.alRepasarPronto(t, post.clave) })
                BotonGuardar(marca.guardada, alTocar = { acciones.alGuardar(post) })
                Spacer(Modifier.weight(1f))
                if (conBotonHilo) {
                    BotonHilo(t.ordenTarjeta + 1, post.totalSeccion) { acciones.alAbrirHilo(t) }
                }
            }
        }
    }
}

/**
 * La publicación en foco (Lectura.enFoco), entre los márgenes de la lista. Solo cuenta para las
 * lecturas del pase (F3): de a una, así los tiempos de lectura no corren en paralelo.
 */
fun claveEnFoco(lista: LazyListState): Any? {
    val info = lista.layoutInfo
    val inicio = info.viewportStartOffset + info.beforeContentPadding
    val fin = info.viewportEndOffset - info.afterContentPadding
    val items = info.visibleItemsInfo
        .filter { it.key !in CLAVES_FIJAS }
        .map { ItemEnPantalla(it.key, it.offset, it.size) }
    return Lectura.enFoco(items, inicio, fin)
}

/**
 * Publicaciones que están al menos al 60 % a la vista (o que ocupan el 60 % de la pantalla, si son
 * más altas que ella). Se usa para contar una tarjeta como vista. Cuenta lo que queda entre los
 * márgenes de la lista (lo que está detrás de la barra de navegación no se ve).
 */
fun clavesVisibles(lista: LazyListState): Set<Any> {
    val info = lista.layoutInfo
    val inicio = info.viewportStartOffset + info.beforeContentPadding
    val fin = info.viewportEndOffset - info.afterContentPadding
    val alto = (fin - inicio).coerceAtLeast(1)
    return info.visibleItemsInfo.filter { item ->
        val visible = min(item.offset + item.size, fin) - max(item.offset, inicio)
        item.size > 0 && (visible >= item.size * 0.6f || visible >= alto * 0.6f)
    }.map { it.key }.toSet()
}
