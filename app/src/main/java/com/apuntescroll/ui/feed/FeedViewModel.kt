package com.apuntescroll.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.apuntescroll.datos.RepositorioApuntes
import com.apuntescroll.datos.bd.ColorMateria
import com.apuntescroll.datos.bd.FirmaTarjetas
import com.apuntescroll.dominio.EstadoRepaso
import com.apuntescroll.dominio.Leitner
import com.apuntescroll.dominio.Reloj
import com.apuntescroll.dominio.SesionPregunta
import com.apuntescroll.dominio.SesionRepaso
import com.apuntescroll.dominio.TipoPregunta
import com.apuntescroll.feed.ArmadorFeed
import com.apuntescroll.feed.FiltroFeed
import com.apuntescroll.feed.PielFeed
import com.apuntescroll.feed.PostFeed
import com.apuntescroll.feed.PostPregunta
import com.apuntescroll.feed.PreguntaFeed
import com.apuntescroll.feed.PublicacionFeed
import com.apuntescroll.feed.TarjetaFeed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Una materia en la fila de filtros (historias del Carrusel o chips del Hilo). */
data class MateriaFiltro(
    val id: Long,
    val nombre: String,
    val emoji: String,
    val color: ColorMateria,
    /** Tarjetas nuevas (nunca vistas) que le quedan. */
    val nuevas: Int,
    /** Repasos vencidos que le quedan. */
    val repasos: Int,
) {
    /** El anillo de la historia se pinta si le quedan nuevas o repasos (PLAN.md, sección 4). */
    val conPendientes: Boolean get() = nuevas > 0 || repasos > 0
}

data class EstadoFeed(
    val cargando: Boolean = true,
    val filtro: FiltroFeed = FiltroFeed.Todas,
    val materias: List<MateriaFiltro> = emptyList(),
    val posts: List<PublicacionFeed> = emptyList(),
    /** false si todavía no hay ninguna tarjeta en la app (ningún PDF procesado). */
    val hayTarjetas: Boolean = false,
    val hayGuardadas: Boolean = false,
    /** Se terminaron de procesar PDFs después de armar el feed: hay tarjetas que no están. */
    val hayNuevas: Boolean = false,
    val actualizando: Boolean = false,
    /** PDFs que se están procesando (para Inicio vacío: "Procesando 1 PDF…"). */
    val procesando: Int = 0,
    /** Se están rearmando PDFs al abrir la app: el feed espera (ver ProcesadorDocumentos). */
    val rearmando: Boolean = false,
    /**
     * Cambia cada vez que se lee la base y el orden se arma de nuevo (0 = todavía no). La lista
     * vuelve arriba cuando cambia: lo visto ya no está, así que arriba está lo próximo por
     * estudiar (y una posición guardada de antes apuntaría a otra tarjeta).
     */
    val idFoto: Long = 0L,
    /** Repaso libre: tarjetas ya vistas al azar, cuando no queda nada por estudiar. */
    val repasoLibre: Boolean = false,
    /** Hora (del reloj del repaso) en que se armó la foto: decide qué ♥ se ven llenos. */
    val ahora: Long = 0L,
)

/**
 * Lo que el usuario cambió en esta sesión: ♥ (lo sé), 🔖 (guardada) y 🔁 (repasar pronto).
 * [repaso]: cómo quedó la caja (null si no se tocó; lo muestra la etiqueta de debug).
 */
data class MarcaTarjeta(val sabida: Boolean, val guardada: Boolean, val repasar: Boolean = false, val repaso: EstadoRepaso? = null)

/** Lo marcado en esta sesión o, si la tarjeta no se tocó, lo que dice la base a la hora [ahora]. */
fun marcaDe(t: TarjetaFeed, marcas: Map<Long, MarcaTarjeta>, ahora: Long): MarcaTarjeta =
    marcas[t.id] ?: MarcaTarjeta(t.sabida(ahora), t.guardada)

/** Una pregunta en esta sesión: si se mostró la respuesta, qué se respondió y cómo quedó su repaso. */
data class MarcaPregunta(val revelada: Boolean = false, val sabia: Boolean? = null, val repaso: EstadoRepaso? = null)

/** El diálogo de preguntas abierto (lo comparten el feed y el hilo). */
sealed interface DialogoPregunta {
    /** 💬 desde una tarjeta. */
    data class Nueva(val tarjeta: TarjetaFeed) : DialogoPregunta
    data class Editar(val pregunta: PreguntaFeed) : DialogoPregunta
    data class Borrar(val pregunta: PreguntaFeed) : DialogoPregunta
}

/** Cuenta lo que se estudia para el pase (F3; lo implementa InterceptadoViewModel). */
interface ObservadorEstudio {
    fun alVer(tarjetaId: Long)
    fun alLeer(tarjetaId: Long)
    fun alMarcarSabidas(tarjetaIds: List<Long>)

    /** Se respondió una pregunta (F4): cuenta para el pase como una tarjeta leída. */
    fun alResponder(preguntaId: Long)
}

/** Lo que cambia entre el feed de Inicio y el de la pantalla interceptada (F3). */
class OpcionesFeed(
    /** null: la piel la fija otro (la red interceptada) y no hay botón para cambiarla. */
    val alCambiarPiel: ((PielFeed) -> Unit)? = null,
    /** Si no es null, cuenta las lecturas para el pase (solo la pantalla interceptada). */
    val estudio: ObservadorEstudio? = null,
    /** Cambia cuando otra pantalla escribió en la base: se recarga al volver a primer plano. */
    val cambiosFuera: StateFlow<Long>? = null,
    /** Al cerrarse este feed, si escribió algo, cuando terminan sus escrituras. */
    val alCerrarConCambios: (() -> Unit)? = null,
)

/**
 * Feed de tarjetas y preguntas (F2 y F4). El orden se arma una vez (al abrir, al cambiar de filtro
 * o de piel, o al actualizar) y no se reacomoda mientras se scrollea ("foto"): lo que se marca se
 * ve al instante con [marcas] y [marcasPreguntas] y se guarda en la base. Las únicas excepciones
 * van más abajo de lo que se está leyendo: "Repasar pronto" y una pregunta recién creada
 * reaparecen unas publicaciones más abajo, y una pregunta borrada se va.
 *
 * Cada tarjeta tocada (vista o marcada) tiene una [SesionRepaso] mientras vive el feed: guarda cómo
 * estaba, así deshacer vuelve a la caja y la fecha de antes. Las horas salen de [reloj].
 *
 * La pantalla del hilo usa esta misma instancia (AppRaiz), así lo que se marca o se ve en el hilo
 * queda también en el feed. Lo usan Inicio y la pantalla interceptada (F3), con distintas [OpcionesFeed].
 */
class FeedViewModel(
    private val repositorio: RepositorioApuntes,
    /** Inicio: la elegida en Ajustes. Pantalla interceptada: la de la red. */
    val piel: StateFlow<PielFeed>,
    private val alcanceApp: CoroutineScope,
    /** true mientras se rearman PDFs al abrir la app (ProcesadorDocumentos.rearmando). */
    private val rearmando: StateFlow<Boolean>,
    private val opciones: OpcionesFeed = OpcionesFeed(),
    private val reloj: Reloj = Reloj.SISTEMA,
    /** Ajustes.preguntasAutomaticas. */
    private val preguntasAutomaticas: StateFlow<Boolean> = MutableStateFlow(true),
) : ViewModel() {

    val puedeCambiarPiel: Boolean get() = opciones.alCambiarPiel != null
    val cuentaLecturas: Boolean get() = opciones.estudio != null

    private val _estado = MutableStateFlow(EstadoFeed())
    val estado: StateFlow<EstadoFeed> = _estado.asStateFlow()

    /** ♥, 🔖 y 🔁 de las tarjetas tocadas en esta sesión. */
    private val _marcas = MutableStateFlow<Map<Long, MarcaTarjeta>>(emptyMap())
    val marcas: StateFlow<Map<Long, MarcaTarjeta>> = _marcas.asStateFlow()

    private val _marcasPreguntas = MutableStateFlow<Map<Long, MarcaPregunta>>(emptyMap())
    val marcasPreguntas: StateFlow<Map<Long, MarcaPregunta>> = _marcasPreguntas.asStateFlow()

    private val _dialogo = MutableStateFlow<DialogoPregunta?>(null)
    val dialogo: StateFlow<DialogoPregunta?> = _dialogo.asStateFlow()

    /** Todas las tarjetas de documentos listos, con lo de esta sesión ya aplicado. */
    private var todas: List<TarjetaFeed> = emptyList()
    private var porId: Map<Long, TarjetaFeed> = emptyMap()
    private var totales: Map<Long, Int> = emptyMap()
    private var preguntas: List<PreguntaFeed> = emptyList()

    private val sesiones = HashMap<Long, SesionRepaso>()
    private val sesionesPreguntas = HashMap<Long, SesionPregunta>()

    /** Número del último cambio de cada sesión (ver [descartarSesionesViejas]). */
    private val cambioDe = HashMap<Long, Long>()
    private val cambioDePregunta = HashMap<Long, Long>()
    private var cambios = 0L

    /** 🔖 de esta sesión que todavía no se aplicaron a [todas] (se aplican al rearmar). */
    private val guardadas = HashMap<Long, Boolean>()

    /** Vistas que todavía no se aplicaron a [todas] (vecesVista; se aplican al rearmar). */
    private val vistasPendientes = HashSet<Long>()

    /** Tarjetas ya contadas como vistas mientras vive el feed (cada una se cuenta una vez). */
    private val contadas = HashSet<Long>()

    /** Tarjetas y preguntas que estaban pendientes cuando se tocaron (meta del pase). */
    private val tocadas = HashSet<Long>()
    private val preguntasTocadas = HashSet<Long>()

    /** La última tarjeta que contó como vista (para ubicar "Repasar pronto" desde el hilo). */
    private var ultimaVista: Long? = null

    /** "Repasar pronto" y preguntas nuevas: id → clave de su copia en la foto actual. */
    private val reinsertadas = HashMap<Long, String>()
    private var copias = 0

    /** Repaso libre: la semilla del orden al azar (null: feed normal). */
    private var semillaLibre: Long? = null

    /** false hasta la primera lectura: antes no se arma nada (evita mostrar "no hay tarjetas"). */
    private var cargado = false

    /**
     * Las escrituras van en fila, cada una espera a la anterior: así "Lo sé" y deshacer (o una
     * vista y un "Lo sé") llegan a la base en el orden en que se hicieron.
     */
    private var ultimaEscritura: Job? = null

    private var recarga: Job? = null
    private var ultimaFirma: FirmaTarjetas? = null
    private var huboEscrituras = false
    private var enPrimerPlano = false
    private var recargaPendiente = false
    private var vistoFuera = opciones.cambiosFuera?.value

    private fun escribir(bloque: suspend () -> Unit): Job {
        huboEscrituras = true
        val anterior = ultimaEscritura
        return alcanceApp.launch {
            anterior?.join()
            bloque()
        }.also { ultimaEscritura = it }
    }

    init {
        viewModelScope.launch {
            rearmando.collect { r -> _estado.update { it.copy(rearmando = r) } }
        }
        viewModelScope.launch {
            // Si al abrir la app se están rearmando PDFs, esperar: si no, el feed mostraría
            // tarjetas que están por reemplazarse.
            rearmando.first { !it }
            recargar()
        }
        viewModelScope.launch {
            // Si cambia la piel se rearman las publicaciones con el mismo orden.
            piel.collect { rearmar() }
        }
        viewModelScope.launch {
            preguntasAutomaticas.drop(1).collect { rearmar() }
        }
        viewModelScope.launch {
            repositorio.firmaTarjetas().collect { firma ->
                ultimaFirma = firma
                revisarCambios(firma)
            }
        }
        viewModelScope.launch {
            repositorio.materias().collect { materias ->
                _estado.update { it.copy(procesando = materias.sumOf { m -> m.procesando }) }
            }
        }
        opciones.cambiosFuera?.let { flujo ->
            viewModelScope.launch {
                // Lo que se leyó en la pantalla interceptada no tiene que reaparecer como nuevo.
                flujo.collect { v ->
                    if (v == vistoFuera) return@collect
                    vistoFuera = v
                    if (!cargado) return@collect
                    if (enPrimerPlano) recargar(automatica = true) else recargaPendiente = true
                }
            }
        }
    }

    /** PantallaFeed (Inicio) lo llama al pasar a primer plano. */
    fun alReanudar() {
        enPrimerPlano = true
        if (recargaPendiente) {
            recargaPendiente = false
            recargar(automatica = true)
        }
    }

    fun alPausar() {
        enPrimerPlano = false
    }

    override fun onCleared() {
        val aviso = opciones.alCerrarConCambios ?: return
        if (!huboEscrituras) return
        val pendiente = ultimaEscritura
        // alcanceApp sigue vivo: avisa cuando las escrituras terminan.
        alcanceApp.launch {
            pendiente?.join()
            aviso()
        }
    }

    /** La tarjeta en foco estuvo a la vista su tiempo de lectura (Lectura.msLectura). */
    fun leida(tarjeta: TarjetaFeed) {
        opciones.estudio?.alLeer(tarjeta.id)
    }

    /**
     * Lo que queda por estudiar (tarjetas y preguntas, de todas las materias) sin lo que está en
     * [ids], para la meta del pase; null si el feed todavía no cargó. Lo que estaba pendiente
     * cuando se tocó en esta pantalla sigue contando (ArmadorFeed.disponibles).
     */
    fun disponiblesSin(ids: Set<Long>): Int? {
        if (!cargado) return null
        val ahora = reloj.ahora()
        val pendientes = ArmadorFeed.preguntasPendientes(preguntas, FiltroFeed.Todas, ahora, preguntasAutomaticas.value, preguntasTocadas)
        return ArmadorFeed.disponibles(todas, pendientes, tocadas, ids, ahora)
    }

    /** Vuelve a leer la base y arma el feed de nuevo. Sale del repaso libre. */
    fun recargar() = recargar(automatica = false)

    /** [automatica]: la pidió la app (no el usuario), sin el indicador de "actualizando". */
    private fun recargar(automatica: Boolean) {
        recarga?.cancel()
        if (!automatica) {
            semillaLibre = null
            _estado.update { it.copy(actualizando = cargado) }
        }
        recarga = viewModelScope.launch {
            // Antes de leer, esperar a que se escriba lo de esta sesión. Lo que se marque mientras
            // se lee se vuelve a aplicar sobre la lectura nueva (rearmar).
            ultimaEscritura?.join()
            val firmaAntes = ultimaFirma
            val desde = cambios
            val leidas = repositorio.tarjetasParaFeed()
            val leidasPreguntas = repositorio.preguntasParaFeed()
            descartarSesionesViejas(leidas, leidasPreguntas, desde)
            todas = leidas
            preguntas = leidasPreguntas
            cargado = true
            rearmar(recargado = true)
            // Si la base cambió mientras se leía, revisar de nuevo.
            ultimaFirma?.takeIf { it != firmaAntes }?.let { revisarCambios(it) }
        }
    }

    /**
     * Una sesión cuyo estado no coincide con la base, si no cambió desde que se empezó a leer, es
     * vieja: otra pantalla (la interceptada) marcó esa tarjeta después. Se descarta y vale la base.
     */
    private fun descartarSesionesViejas(leidas: List<TarjetaFeed>, leidasPreguntas: List<PreguntaFeed>, desde: Long) {
        val enBase = leidas.associate { it.id to it.repaso }
        sesiones.entries.removeAll { (id, s) -> (cambioDe[id] ?: 0) <= desde && enBase[id].let { it != null && it != s.estado } }
        val preguntasEnBase = leidasPreguntas.associate { it.id to it.repaso }
        sesionesPreguntas.entries.removeAll { (id, s) ->
            (cambioDePregunta[id] ?: 0) <= desde && preguntasEnBase[id].let { it != null && it != s.estado }
        }
        _marcasPreguntas.update { m -> m.filterKeys { it in sesionesPreguntas || m[it]?.sabia == null } }
    }

    /**
     * Se agregaron o se borraron tarjetas. Si falta alguna de las del feed (se borró su PDF), se
     * recarga: "lo sé" sobre una tarjeta que ya no existe no haría nada. Si hay nuevas, se avisa,
     * para no mover lo que se está leyendo (o se recarga si el feed está vacío); si las nuevas ya
     * no están (se borraron antes de actualizar), el aviso se va.
     */
    private suspend fun revisarCambios(firma: FirmaTarjetas) {
        if (!cargado) return
        val cargadas = todas
        val siguen = repositorio.cuantasTarjetasHasta(cargadas.maxOfOrNull { it.id } ?: 0L)
        when {
            siguen < cargadas.size -> recargar(automatica = true)
            cargadas.isEmpty() && firma.total > 0 -> recargar(automatica = true)
            else -> _estado.update { it.copy(hayNuevas = firma.total > siguen) }
        }
    }

    fun elegirFiltro(filtro: FiltroFeed) {
        if (filtro == _estado.value.filtro && semillaLibre == null) return
        semillaLibre = null
        _estado.update { it.copy(filtro = filtro) }
        rearmar()
    }

    fun cambiarPiel(piel: PielFeed) {
        opciones.alCambiarPiel?.invoke(piel)
    }

    /** "Repaso libre" (al final del feed): las tarjetas ya vistas del filtro, al azar. */
    fun empezarRepasoLibre() {
        semillaLibre = System.nanoTime()
        rearmar()
    }

    fun salirRepasoLibre() {
        semillaLibre = null
        rearmar()
    }

    fun marca(tarjeta: TarjetaFeed): MarcaTarjeta = marcaDe(tarjeta, _marcas.value, _estado.value.ahora)

    // ------------------------------------------------------------------ repaso de tarjetas

    /** La tarjeta estuvo a la vista el tiempo suficiente (ver RegistrarVista). */
    fun vista(tarjeta: TarjetaFeed) {
        if (!contadas.add(tarjeta.id)) return
        vistasPendientes += tarjeta.id
        ultimaVista = tarjeta.id
        val ahora = reloj.ahora()
        guardarSesion(tarjeta, sesion(tarjeta, ahora).alVer(ahora, reloj.zona))
        val proximo = Leitner.dentroDeDias(ahora, 1, reloj.zona)
        escribir { repositorio.marcarVista(tarjeta.id, ahora, proximo) }
        opciones.estudio?.alVer(tarjeta.id)
    }

    /** ♥ de una publicación: si todas sus tarjetas se ven sabidas, lo deshace; si no, las marca. */
    fun alternarSabida(post: PostFeed) {
        val sabidas = post.tarjetas.all { marca(it).sabida }
        cambiarRepaso(post.tarjetas.filter { marca(it).sabida == sabidas }) { s, ahora -> s.alternarLoSe(ahora, reloj.zona) }
    }

    /** Doble toque sobre una diapositiva: marca esa tarjeta como sabida (no la desmarca). */
    fun marcarSabida(tarjeta: TarjetaFeed) {
        if (!marca(tarjeta).sabida) cambiarRepaso(listOf(tarjeta)) { s, ahora -> s.alternarLoSe(ahora, reloj.zona) }
    }

    /**
     * 🔁 "Repasar pronto": caja 0, y la tarjeta reaparece unas publicaciones más abajo de
     * [clavePost] (la publicación donde se tocó; null desde el hilo). Otra vez: deshace. Devuelve
     * true si quedó marcada.
     */
    fun repasarPronto(tarjeta: TarjetaFeed, clavePost: String?): Boolean {
        var activa = false
        cambiarRepaso(listOf(tarjeta)) { s, ahora -> s.alternarRepasar(ahora, reloj.zona).also { activa = it.repasar } }
        if (activa) {
            // Cuando reaparezca, verla cuenta otra vez (y la pasa para mañana).
            contadas -= tarjeta.id
            val base = porId[tarjeta.id] ?: tarjeta
            reinsertar(
                tarjeta.id,
                desde = indiceDe(clavePost, tarjeta.id),
                PostFeed(clave = "r${tarjeta.id}-${++copias}", tarjetas = listOf(base), conTitulo = true, totalSeccion = ArmadorFeed.totalSeccion(base, totales)),
            )
        } else {
            quitarCopia(tarjeta.id, clavePost)
        }
        return activa
    }

    /** 🔖 de una publicación: guarda o deja de guardar todas sus tarjetas. */
    fun alternarGuardada(post: PostFeed) {
        val nuevo = !post.tarjetas.all { marca(it).guardada }
        post.tarjetas.forEach { guardadas[it.id] = nuevo }
        _marcas.update { actuales -> actuales + post.tarjetas.associate { it.id to marca(it).copy(guardada = nuevo) } }
        _estado.update { it.copy(hayGuardadas = nuevo || todas.any { t -> marca(t).guardada }) }
        escribir { repositorio.guardar(post.tarjetas.map { it.id }, nuevo) }
    }

    private fun sesion(t: TarjetaFeed, ahora: Long): SesionRepaso =
        sesiones[t.id] ?: SesionRepaso.desde((porId[t.id] ?: t).repaso, ahora).also { if (it.pendienteAntes) tocadas += t.id }

    private fun guardarSesion(t: TarjetaFeed, s: SesionRepaso) {
        sesiones[t.id] = s
        cambioDe[t.id] = ++cambios
        _marcas.update { it + (t.id to MarcaTarjeta(s.sabida, marca(t).guardada, s.repasar, s.estado)) }
    }

    private fun cambiarRepaso(tarjetas: List<TarjetaFeed>, cambio: (SesionRepaso, Long) -> SesionRepaso) {
        if (tarjetas.isEmpty()) return
        val ahora = reloj.ahora()
        val estados = LinkedHashMap<Long, EstadoRepaso>()
        val nuevasSabidas = mutableListOf<Long>()
        for (t in tarjetas) {
            val antes = sesion(t, ahora)
            val despues = cambio(antes, ahora)
            guardarSesion(t, despues)
            estados[t.id] = despues.estado
            if (despues.sabida && !antes.sabida) nuevasSabidas += t.id
        }
        escribir { repositorio.fijarRepaso(estados) }
        if (nuevasSabidas.isNotEmpty()) opciones.estudio?.alMarcarSabidas(nuevasSabidas)
    }

    // ------------------------------------------------------------------ preguntas

    fun revelar(pregunta: PreguntaFeed) {
        _marcasPreguntas.update { it + (pregunta.id to (it[pregunta.id] ?: MarcaPregunta()).copy(revelada = true)) }
    }

    /** "La sabía" / "No la sabía". Tocar otra vez la misma respuesta la deshace. */
    fun responder(pregunta: PreguntaFeed, sabia: Boolean) {
        val ahora = reloj.ahora()
        val antes = sesionesPreguntas[pregunta.id]
            ?: SesionPregunta.desde(pregunta.repaso, ahora).also { if (it.pendienteAntes) preguntasTocadas += pregunta.id }
        val despues = antes.responder(sabia, ahora, reloj.zona)
        sesionesPreguntas[pregunta.id] = despues
        cambioDePregunta[pregunta.id] = ++cambios
        _marcasPreguntas.update { it + (pregunta.id to MarcaPregunta(revelada = true, sabia = despues.sabia, repaso = despues.estado)) }
        escribir { repositorio.fijarRepasoPregunta(pregunta.id, despues.estado) }
        if (antes.sabia == null && despues.sabia != null) opciones.estudio?.alResponder(pregunta.id)
    }

    fun nuevaPregunta(tarjeta: TarjetaFeed) {
        _dialogo.value = DialogoPregunta.Nueva(tarjeta)
    }

    fun editarPregunta(pregunta: PreguntaFeed) {
        _dialogo.value = DialogoPregunta.Editar(pregunta)
    }

    fun pedirBorrarPregunta(pregunta: PreguntaFeed) {
        _dialogo.value = DialogoPregunta.Borrar(pregunta)
    }

    fun cerrarDialogo() {
        _dialogo.value = null
    }

    /**
     * Guarda la pregunta del diálogo. Una nueva aparece unas publicaciones más abajo de su
     * tarjeta, para responderla al rato; una editada cambia donde está.
     */
    fun guardarPregunta(texto: String, respuesta: String) {
        val respuestaFinal = respuesta.trim().takeIf { it.isNotEmpty() }
        when (val d = _dialogo.value) {
            is DialogoPregunta.Nueva -> {
                val t = porId[d.tarjeta.id] ?: d.tarjeta
                escribir {
                    val id = repositorio.crearPregunta(t, texto, respuestaFinal)
                    withContext(Dispatchers.Main) { agregarPregunta(nuevaPreguntaFeed(id, t, texto.trim(), respuestaFinal)) }
                }
            }
            is DialogoPregunta.Editar -> {
                val editada = d.pregunta.copy(pregunta = texto.trim(), respuesta = respuestaFinal)
                escribir { repositorio.editarPregunta(editada.id, editada.pregunta, editada.respuesta) }
                reemplazarPregunta(editada)
            }
            is DialogoPregunta.Borrar, null -> Unit
        }
        _dialogo.value = null
    }

    /** Borra la pregunta del diálogo de confirmación (una automática queda descartada). */
    fun confirmarBorrarPregunta() {
        val d = _dialogo.value as? DialogoPregunta.Borrar ?: return
        val id = d.pregunta.id
        escribir { repositorio.borrarPregunta(d.pregunta) }
        preguntas = preguntas.filterNot { it.id == id }
        _estado.update { it.copy(posts = it.posts.filterNot { p -> p is PostPregunta && p.pregunta.id == id }) }
        _dialogo.value = null
    }

    private fun agregarPregunta(pregunta: PreguntaFeed) {
        // Si una recarga ya la leyó de la base, ya está (y repetirla repetiría su clave en la lista).
        if (!cargado || preguntas.any { it.id == pregunta.id }) return
        preguntas = preguntas + pregunta
        reinsertar(-pregunta.id, desde = indiceDe(null, pregunta.tarjetaId ?: -1), PostPregunta(pregunta))
    }

    private fun reemplazarPregunta(pregunta: PreguntaFeed) {
        preguntas = preguntas.map { if (it.id == pregunta.id) pregunta else it }
        _estado.update { e ->
            e.copy(posts = e.posts.map { p -> if (p is PostPregunta && p.pregunta.id == pregunta.id) PostPregunta(pregunta) else p })
        }
    }

    private fun nuevaPreguntaFeed(id: Long, t: TarjetaFeed, texto: String, respuesta: String?) = PreguntaFeed(
        id = id,
        tarjetaId = t.id,
        documentoId = t.documentoId,
        tipo = TipoPregunta.MANUAL,
        pregunta = texto,
        respuesta = respuesta,
        caja = 0,
        proximoRepaso = null,
        textoTarjeta = t.texto,
        vistasTarjeta = maxOf(1, t.vecesVista),
        pagina = t.pagina,
        seccionId = t.seccionId,
        ordenSeccion = t.ordenSeccion,
        ordenTarjeta = t.ordenTarjeta,
        tituloDocumento = t.tituloDocumento,
        materiaId = t.materiaId,
        nombreMateria = t.nombreMateria,
        emoji = t.emoji,
        color = t.color,
    )

    // ------------------------------------------------------------------ foto

    /**
     * Dónde está lo que se acaba de tocar en la foto: la publicación [clave] o, si no (desde el
     * hilo), la que tiene la tarjeta [tarjetaId] o la última vista. -1 si no está.
     */
    private fun indiceDe(clave: String?, tarjetaId: Long): Int {
        val posts = _estado.value.posts
        fun conTarjeta(id: Long) = posts.indexOfFirst { it is PostFeed && it.tarjetas.any { t -> t.id == id } }
        return clave?.let { c -> posts.indexOfFirst { it.clave == c } }?.takeIf { it >= 0 }
            ?: conTarjeta(tarjetaId).takeIf { it >= 0 }
            ?: ultimaVista?.let { conTarjeta(it) }
            ?: -1
    }

    /** [copia] entra unas publicaciones más abajo de [desde] (ArmadorFeed.reinsertar). */
    private fun reinsertar(id: Long, desde: Int, copia: PublicacionFeed) {
        quitarCopia(id, null)
        if (_estado.value.posts.any { it.clave == copia.clave }) return
        reinsertadas[id] = copia.clave
        _estado.update { it.copy(posts = ArmadorFeed.reinsertar(it.posts, desde, copia)) }
    }

    /** Saca la copia de "Repasar pronto", salvo que se haya deshecho desde la copia misma ([desdeClave]). */
    private fun quitarCopia(id: Long, desdeClave: String?) {
        val clave = reinsertadas.remove(id) ?: return
        if (clave == desdeClave) return
        _estado.update { it.copy(posts = it.posts.filterNot { p -> p.clave == clave }) }
    }

    /**
     * Arma el feed con el filtro, la piel y el modo actuales, aplicando lo de esta sesión.
     * [recargado] es true si se acaba de leer la base (entonces ya no faltan tarjetas nuevas).
     */
    private fun rearmar(recargado: Boolean = false) {
        if (!cargado) return
        val ahora = reloj.ahora()
        val actuales = todas.map { t ->
            val s = sesiones[t.id]
            val g = guardadas[t.id]
            val vista = t.id in vistasPendientes
            if (s == null && g == null && !vista) {
                t
            } else {
                t.copy(
                    caja = s?.estado?.caja ?: t.caja,
                    proximoRepaso = if (s != null) s.estado.proximoRepaso else t.proximoRepaso,
                    guardada = g ?: t.guardada,
                    vecesVista = if (vista) t.vecesVista + 1 else t.vecesVista,
                    ultimaVista = if (vista) ahora else t.ultimaVista,
                )
            }
        }
        todas = actuales
        porId = actuales.associateBy { it.id }
        totales = actuales.groupingBy { it.seccionId }.eachCount()
        preguntas = preguntas.map { p -> sesionesPreguntas[p.id]?.let { p.conRepaso(it.estado) } ?: p }
        // Con una lectura en curso, lo guardado y lo visto quedan para aplicarlo también sobre ella
        // (esa lectura puede ser de antes de que se escribiera). Aplicarlo dos veces da lo mismo.
        if (recargado || recarga?.isActive != true) {
            guardadas.clear()
            vistasPendientes.clear()
        }

        val filtro = _estado.value.filtro.let { f ->
            when {
                // La materia del filtro ya no tiene tarjetas (se borró), o ya no queda ninguna
                // guardada: volver a "Todas".
                f is FiltroFeed.DeMateria && actuales.none { it.materiaId == f.materiaId } -> FiltroFeed.Todas
                f == FiltroFeed.Guardadas && actuales.none { it.guardada } -> FiltroFeed.Todas
                else -> f
            }
        }
        val libre = semillaLibre?.takeIf { filtro != FiltroFeed.Guardadas }
        val conAutomaticas = preguntasAutomaticas.value
        val orden = if (libre != null) ArmadorFeed.repasoLibre(actuales, filtro, libre) else ArmadorFeed.ordenar(actuales, filtro, ahora)
        val listaPreguntas = when {
            filtro == FiltroFeed.Guardadas -> emptyList()
            libre != null -> ArmadorFeed.preguntasRepasoLibre(preguntas, filtro, conAutomaticas, libre)
            else -> ArmadorFeed.preguntasPendientes(preguntas, filtro, ahora, conAutomaticas)
        }
        val posts = ArmadorFeed.intercalar(ArmadorFeed.publicaciones(orden, piel.value, totales), listaPreguntas)
        reinsertadas.clear()
        _marcas.value = sesiones.mapNotNull { (id, s) ->
            porId[id]?.let { t -> id to MarcaTarjeta(s.sabida, t.guardada, s.repasar, s.estado) }
        }.toMap()
        _estado.update {
            it.copy(
                cargando = false,
                filtro = filtro,
                materias = materiasDe(actuales, ahora),
                posts = posts,
                hayTarjetas = actuales.isNotEmpty(),
                hayGuardadas = actuales.any { t -> t.guardada },
                hayNuevas = if (recargado) false else it.hayNuevas,
                actualizando = if (recargado) false else it.actualizando,
                idFoto = if (recargado) maxOf(it.idFoto + 1, System.nanoTime()) else it.idFoto,
                repasoLibre = libre != null,
                ahora = ahora,
            )
        }
    }

    private fun materiasDe(tarjetas: List<TarjetaFeed>, ahora: Long): List<MateriaFiltro> =
        tarjetas.groupBy { it.materiaId }.map { (id, lista) ->
            val primera = lista.first()
            MateriaFiltro(
                id = id,
                nombre = primera.nombreMateria,
                emoji = primera.emoji,
                color = primera.color,
                nuevas = lista.count { it.nueva },
                repasos = lista.count { !it.nueva && it.pendiente(ahora) },
            )
        }.sortedBy { it.nombre.lowercase() }
}
