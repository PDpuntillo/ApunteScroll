package com.apuntescroll.feed

import com.apuntescroll.datos.bd.ColorMateria
import com.apuntescroll.dominio.EstadoRepaso
import com.apuntescroll.dominio.Leitner
import com.apuntescroll.dominio.TipoPregunta

/**
 * Una tarjeta con todo lo que el feed necesita para mostrarla (resultado de una consulta de Room
 * que junta tarjeta, sección, documento y materia).
 */
data class TarjetaFeed(
    val id: Long,
    val texto: String,
    val pagina: Int,
    val ordenTarjeta: Int,
    val caja: Int,
    val proximoRepaso: Long?,
    val vecesVista: Int,
    val ultimaVista: Long?,
    val guardada: Boolean,
    val documentoId: Long,
    val tituloDocumento: String,
    val seccionId: Long,
    val ordenSeccion: Int,
    val tituloSeccion: String?,
    val paginaInicioSeccion: Int,
    val materiaId: Long,
    val nombreMateria: String,
    val emoji: String,
    val color: ColorMateria,
) {
    val repaso: EstadoRepaso get() = EstadoRepaso(caja, proximoRepaso)

    /** Nunca se vio ni se marcó: va con las nuevas, en orden de lectura. */
    val nueva: Boolean get() = vecesVista == 0 && caja == 0 && proximoRepaso == null

    /** Le toca: nueva o vencida (PLAN.md, sección 5). */
    fun pendiente(ahora: Long): Boolean = Leitner.vencida(repaso, ahora)

    /** "Lo sé" vigente (el ♥ se ve lleno si no se tocó en esta sesión). */
    fun sabida(ahora: Long): Boolean = Leitner.sabida(repaso, ahora)

    fun conRepaso(estado: EstadoRepaso): TarjetaFeed = copy(caja = estado.caja, proximoRepaso = estado.proximoRepaso)
}

/**
 * Una pregunta con lo que el feed necesita para mostrarla. Los datos de la tarjeta son null si su
 * tarjeta ya no existe (una manual que quedó sola después de rearmar el PDF).
 */
data class PreguntaFeed(
    val id: Long,
    val tarjetaId: Long?,
    val documentoId: Long,
    val tipo: TipoPregunta,
    val pregunta: String,
    val respuesta: String?,
    val caja: Int,
    val proximoRepaso: Long?,
    val textoTarjeta: String?,
    val vistasTarjeta: Int?,
    val pagina: Int?,
    val seccionId: Long?,
    val ordenSeccion: Int?,
    val ordenTarjeta: Int?,
    val tituloDocumento: String,
    val materiaId: Long,
    val nombreMateria: String,
    val emoji: String,
    val color: ColorMateria,
) {
    val repaso: EstadoRepaso get() = EstadoRepaso(caja, proximoRepaso)
    val manual: Boolean get() = tipo == TipoPregunta.MANUAL
    val nueva: Boolean get() = caja == 0 && proximoRepaso == null

    /** Lo que se muestra al tocar "Ver respuesta": la escrita o, si no hay, el texto de la tarjeta. */
    val respuestaVisible: String get() = respuesta?.takeIf { it.isNotBlank() } ?: textoTarjeta.orEmpty()

    fun pendiente(ahora: Long): Boolean = Leitner.vencida(repaso, ahora)

    fun conRepaso(estado: EstadoRepaso): PreguntaFeed = copy(caja = estado.caja, proximoRepaso = estado.proximoRepaso)

    /**
     * En el progreso del pase (ProgresoPase, F3) las preguntas van con el id negativo, para no
     * confundirse con las tarjetas: una pregunta respondida cuenta como una tarjeta leída.
     */
    val clavePase: Long get() = clavePasePregunta(id)
}

fun clavePasePregunta(preguntaId: Long): Long = -preguntaId

/** Qué tarjetas muestra el feed. */
sealed interface FiltroFeed {
    data object Todas : FiltroFeed
    data class DeMateria(val materiaId: Long) : FiltroFeed
    data object Guardadas : FiltroFeed
}

/** Estilo del feed (PLAN.md, sección 4). */
enum class PielFeed { HILO, CARRUSEL }

/** Una publicación del feed: tarjetas ([PostFeed]) o una pregunta ([PostPregunta]). */
sealed interface PublicacionFeed {
    /** Clave estable para la lista (única en el feed). */
    val clave: String
}

/**
 * Una publicación de tarjetas.
 * - En Hilo: una tarjeta ([tarjetas] tiene una sola).
 * - En Carrusel: un tramo de hasta [ArmadorFeed.MAX_DIAPOSITIVAS] tarjetas de una sección, seguidas
 *   entre las que están en el feed.
 */
data class PostFeed(
    override val clave: String,
    val tarjetas: List<TarjetaFeed>,
    /** El feed entra acá en la sección (la publicación anterior es de otra): se muestra su título. */
    val conTitulo: Boolean,
    /** Tarjetas de la sección completa (también las que ya se saben y no están en el feed). */
    val totalSeccion: Int,
) : PublicacionFeed {
    val primera: TarjetaFeed get() = tarjetas.first()
}

/** Una pregunta ❓ con la respuesta oculta (PLAN.md, sección 6). Igual en las dos pieles. */
data class PostPregunta(val pregunta: PreguntaFeed) : PublicacionFeed {
    override val clave: String get() = "p${pregunta.id}"
}
