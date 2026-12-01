package com.apuntescroll.ui.feed

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.apuntescroll.R
import com.apuntescroll.feed.FiltroFeed
import com.apuntescroll.feed.PielFeed
import com.apuntescroll.feed.TarjetaFeed
import com.apuntescroll.ui.componentes.PantallaBase
import com.apuntescroll.ui.pantallas.EstadoVacio
import kotlinx.coroutines.launch

/**
 * Inicio: el feed de tarjetas con la piel elegida (F2). [cabecera] va arriba del feed (el aviso de
 * la intercepción, F3) y [pie], al final de la lista y debajo del estado vacío. El estado vacío
 * ofrece el apunte de ejemplo ([alProbarEjemplo], P1).
 */
@Composable
fun PantallaFeed(
    viewModel: FeedViewModel,
    alAbrirHilo: (seccionId: Long, tarjetaId: Long) -> Unit,
    alIrABiblioteca: () -> Unit,
    alProbarEjemplo: () -> Unit,
    cabecera: @Composable () -> Unit = {},
    pie: @Composable () -> Unit = {},
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val piel by viewModel.piel.collectAsStateWithLifecycle()
    val lista = rememberLazyListState()
    val acciones = rememberAccionesFeed(viewModel, lista, alAbrirHilo)

    // Lo que se leyó en la pantalla interceptada se aplica al volver a Inicio (OpcionesFeed.cambiosFuera).
    LifecycleResumeEffect(viewModel) {
        viewModel.alReanudar()
        onPauseOrDispose { viewModel.alPausar() }
    }

    PantallaBase(
        titulo = stringResource(R.string.app_name),
        acciones = {
            if (viewModel.puedeCambiarPiel && estado.hayTarjetas) {
                val otra = if (piel == PielFeed.HILO) PielFeed.CARRUSEL else PielFeed.HILO
                IconButton(onClick = { viewModel.cambiarPiel(otra) }) {
                    Icon(
                        painterResource(if (otra == PielFeed.CARRUSEL) R.drawable.ic_piel_carrusel else R.drawable.ic_piel_hilo),
                        contentDescription = stringResource(
                            if (otra == PielFeed.CARRUSEL) R.string.feed_cambiar_a_carrusel else R.string.feed_cambiar_a_hilo,
                        ),
                    )
                }
            }
        },
        botonFlotante = {
            if (estado.hayNuevas) {
                ExtendedFloatingActionButton(
                    onClick = acciones.alVolverAEmpezar,
                    text = { Text(stringResource(R.string.feed_hay_nuevas)) },
                    icon = { Icon(painterResource(R.drawable.ic_inicio), contentDescription = null) },
                )
            }
        },
    ) { margenes ->
        ContenidoFeed(
            viewModel = viewModel,
            margenes = margenes,
            lista = lista,
            acciones = acciones,
            cabecera = cabecera,
            pie = pie,
            vacio = { m ->
                EstadoVacio(R.string.inicio_titulo, R.string.inicio_vacio, m) {
                    Button(onClick = alIrABiblioteca, modifier = Modifier.padding(top = 24.dp)) {
                        Text(stringResource(R.string.inicio_ir_biblioteca))
                    }
                    TextButton(onClick = alProbarEjemplo) {
                        Text(stringResource(R.string.ejemplo_probar))
                    }
                    pie()
                }
            },
        )
    }
}

/**
 * Cuerpo del feed: los estados (cargando, rearmando, procesando, vacío), deslizar para actualizar y
 * la piel. Lo usan Inicio y la pantalla interceptada (F3). [cabecera] se ve también con el feed
 * vacío o esperando; con la lista cargada va como su primer elemento y se scrollea con ella.
 * [vacio] recibe los márgenes ya aplicados en el Modifier.
 */
@Composable
fun ContenidoFeed(
    viewModel: FeedViewModel,
    margenes: PaddingValues,
    lista: LazyListState,
    acciones: AccionesFeed,
    vacio: @Composable (Modifier) -> Unit,
    cabecera: @Composable () -> Unit = {},
    pie: @Composable () -> Unit = {},
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val marcas by viewModel.marcas.collectAsStateWithLifecycle()
    val marcasPreguntas by viewModel.marcasPreguntas.collectAsStateWithLifecycle()
    val piel by viewModel.piel.collectAsStateWithLifecycle()
    DialogosPregunta(viewModel)

    // Al cambiar de filtro, de piel o al entrar y salir del repaso libre, empezar desde arriba.
    // Solo cuando cambian: al volver del hilo, de otra pestaña o al rotar, la lista queda donde
    // estaba.
    val vista = "${claveFiltro(estado.filtro)}|$piel|${estado.repasoLibre}"
    var vistaAnterior by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(vista) {
        if (vistaAnterior != null && vistaAnterior != vista) lista.scrollToItem(0)
        vistaAnterior = vista
    }
    // Cada vez que se lee la base el orden es otro (las vistas pasan al final): volver arriba,
    // donde está la próxima tarjeta sin ver. También cubre una posición que quedó guardada de
    // antes (por ejemplo, si Android cerró la app y la volvió a abrir).
    var fotoAnterior by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(estado.idFoto) {
        if (estado.idFoto == 0L) return@LaunchedEffect
        if (fotoAnterior != null && fotoAnterior != estado.idFoto) lista.scrollToItem(0)
        fotoAnterior = estado.idFoto
    }

    if (!estado.cargando && estado.hayTarjetas) {
        // La lista empieza debajo de la barra de arriba (que es opaca): así el indicador de
        // "deslizar para actualizar" no queda tapado.
        PullToRefreshBox(
            isRefreshing = estado.actualizando,
            onRefresh = acciones.alVolverAEmpezar,
            modifier = Modifier.fillMaxSize().padding(top = margenes.calculateTopPadding()),
        ) {
            val resto = sinMargenArriba(margenes)
            when (piel) {
                PielFeed.HILO -> FeedHilo(estado, marcas, marcasPreguntas, resto, lista, acciones, cabecera, pie)
                PielFeed.CARRUSEL -> FeedCarrusel(estado, marcas, marcasPreguntas, resto, lista, acciones, cabecera, pie)
            }
        }
        return
    }
    Column(Modifier.fillMaxSize().padding(top = margenes.calculateTopPadding())) {
        cabecera()
        Box(Modifier.weight(1f)) {
            val resto = Modifier.padding(sinMargenArriba(margenes))
            when {
                estado.cargando && estado.rearmando -> Esperando(
                    titulo = stringResource(R.string.feed_rearmando),
                    texto = stringResource(R.string.feed_rearmando_detalle),
                    modifier = resto,
                )
                estado.cargando -> Box(Modifier.fillMaxSize().then(resto), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                estado.procesando > 0 -> Esperando(
                    titulo = pluralStringResource(R.plurals.procesando_pdfs, estado.procesando, estado.procesando),
                    texto = stringResource(R.string.documento_procesando),
                    modifier = resto,
                )
                else -> vacio(resto)
            }
        }
    }
}

/**
 * Las acciones que el feed le pasa a sus publicaciones. Si el feed cuenta lecturas (pantalla
 * interceptada), también la de "leída" para el pase.
 */
@Composable
fun rememberAccionesFeed(
    viewModel: FeedViewModel,
    lista: LazyListState,
    alAbrirHilo: (seccionId: Long, tarjetaId: Long) -> Unit,
): AccionesFeed {
    val alcance = rememberCoroutineScope()
    val context = LocalContext.current.applicationContext
    return remember(viewModel) {
        accionesFeed(
            viewModel,
            context,
            alAbrirHilo = { t -> alAbrirHilo(t.seccionId, t.id) },
            alFiltrar = viewModel::elegirFiltro,
            alVolverAEmpezar = {
                viewModel.recargar()
                alcance.launch { lista.scrollToItem(0) }
            },
        )
    }
}

/**
 * Las acciones de las publicaciones, que van todas al [viewModel]. El hilo completo (que no filtra
 * ni actualiza) pasa funciones vacías en [alAbrirHilo], [alFiltrar] y [alVolverAEmpezar].
 */
fun accionesFeed(
    viewModel: FeedViewModel,
    context: Context,
    alAbrirHilo: (TarjetaFeed) -> Unit,
    alFiltrar: (com.apuntescroll.feed.FiltroFeed) -> Unit,
    alVolverAEmpezar: () -> Unit,
): AccionesFeed = AccionesFeed(
    alLoSe = viewModel::alternarSabida,
    alLoSeTarjeta = viewModel::marcarSabida,
    alGuardar = viewModel::alternarGuardada,
    alVer = viewModel::vista,
    alAbrirHilo = alAbrirHilo,
    alFiltrar = alFiltrar,
    alVolverAEmpezar = alVolverAEmpezar,
    alLeer = if (viewModel.cuentaLecturas) viewModel::leida else null,
    alRepasarPronto = { t, clave ->
        if (viewModel.repasarPronto(t, clave)) Toast.makeText(context, R.string.feed_repasar_toast, Toast.LENGTH_SHORT).show()
    },
    alCrearPregunta = viewModel::nuevaPregunta,
    alRevelar = viewModel::revelar,
    alResponder = viewModel::responder,
    alEditarPregunta = viewModel::editarPregunta,
    alBorrarPregunta = viewModel::pedirBorrarPregunta,
    alRepasoLibre = viewModel::empezarRepasoLibre,
    alSalirRepasoLibre = viewModel::salirRepasoLibre,
)

/**
 * Inicio mientras espera algo que tarda: los primeros PDFs que se procesan, o el rearmado de las
 * tarjetas al abrir la app después de una actualización.
 */
@Composable
private fun Esperando(titulo: String, texto: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Text(
            titulo,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 24.dp),
        )
        Text(
            texto,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/** Texto estable del filtro, para recordarlo entre recreaciones de la pantalla. */
private fun claveFiltro(filtro: FiltroFeed): String = when (filtro) {
    FiltroFeed.Todas -> "todas"
    FiltroFeed.Guardadas -> "guardadas"
    is FiltroFeed.DeMateria -> "m${filtro.materiaId}"
}
