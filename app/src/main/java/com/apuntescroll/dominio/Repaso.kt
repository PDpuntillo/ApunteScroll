package com.apuntescroll.dominio

import java.time.Instant
import java.time.ZoneId

/**
 * Dónde está una tarjeta o una pregunta en el repaso espaciado (PLAN.md, sección 5).
 * [proximoRepaso] null: vence ya (una tarjeta o pregunta nueva, o una tarjeta que en F2 se vio sin
 * marcarla).
 */
data class EstadoRepaso(val caja: Int = 0, val proximoRepaso: Long? = null)

/** La hora del repaso. Se inyecta para poder probarlo (y, en debug, adelantarlo). */
interface Reloj {
    fun ahora(): Long
    val zona: ZoneId

    companion object {
        val SISTEMA: Reloj = object : Reloj {
            override fun ahora(): Long = System.currentTimeMillis()
            override val zona: ZoneId get() = ZoneId.systemDefault()
        }
    }
}

/**
 * Leitner simplificado (PLAN.md, sección 5). Las fechas van por **días de estudio**: un día
 * empieza a las [HORA_CAMBIO_DE_DIA] de la mañana, así lo que se estudia a la 1 de la mañana
 * cuenta para el día anterior, y "en 1 día" quiere decir "mañana", no "dentro de 24 horas" (una
 * tarjeta vista a las 23 vuelve en la sesión de la tarde siguiente).
 *
 * | Evento | Efecto |
 * |---|---|
 * | Se ve una nueva o una vencida | Misma caja, vuelve mañana (pasar de largo no castiga). |
 * | "Lo sé" / "La sabía" | Sube una caja (hasta la 5) y vuelve en 1, 3, 7, 16 o 35 días. |
 * | "Repasar pronto" | Caja 0, vence ya (y el feed la repite unas publicaciones más abajo). |
 * | Desmarcar "Lo sé" de una que ya se sabía | Caja 0, vence ya. |
 * | "No la sabía" (preguntas) | Caja 0, vuelve mañana. |
 * | Caja 5 | Dominada. |
 */
object Leitner {
    const val CAJA_DOMINADA = 5
    const val HORA_CAMBIO_DE_DIA = 4

    /** Días hasta el próximo repaso al quedar en cada caja (0 a 5). */
    private val DIAS = intArrayOf(1, 1, 3, 7, 16, 35)

    fun dias(caja: Int): Int = DIAS[caja.coerceIn(0, CAJA_DOMINADA)]

    /** El comienzo del día de estudio que cae [dias] días después del de [ahora]. */
    fun dentroDeDias(ahora: Long, dias: Int, zona: ZoneId): Long {
        val dia = Instant.ofEpochMilli(ahora).atZone(zona).minusHours(HORA_CAMBIO_DE_DIA.toLong()).toLocalDate()
        return dia.plusDays(dias.toLong()).atTime(HORA_CAMBIO_DE_DIA, 0).atZone(zona).toInstant().toEpochMilli()
    }

    /** Le toca repasarla (o es nueva). */
    fun vencida(e: EstadoRepaso, ahora: Long): Boolean = e.proximoRepaso == null || e.proximoRepaso <= ahora

    /** "Lo sé" vigente: subió de la caja 0 y todavía no le toca. */
    fun sabida(e: EstadoRepaso, ahora: Long): Boolean = e.caja > 0 && !vencida(e, ahora)

    fun dominada(e: EstadoRepaso): Boolean = e.caja >= CAJA_DOMINADA

    /** Se vio (o se pasó de largo): si le tocaba, vuelve mañana en la misma caja; si no, nada. */
    fun alVer(e: EstadoRepaso, ahora: Long, zona: ZoneId): EstadoRepaso =
        if (vencida(e, ahora)) e.copy(proximoRepaso = dentroDeDias(ahora, 1, zona)) else e

    fun loSe(e: EstadoRepaso, ahora: Long, zona: ZoneId): EstadoRepaso {
        val caja = (e.caja + 1).coerceAtMost(CAJA_DOMINADA)
        return EstadoRepaso(caja, dentroDeDias(ahora, dias(caja), zona))
    }

    fun repasarPronto(ahora: Long): EstadoRepaso = EstadoRepaso(0, ahora)

    /** Se desmarcó "Lo sé" en una tarjeta que ya se sabía: vuelve a empezar y queda para repasar. */
    fun olvidar(ahora: Long): EstadoRepaso = EstadoRepaso(0, ahora)

    fun noLaSabia(ahora: Long, zona: ZoneId): EstadoRepaso = EstadoRepaso(0, dentroDeDias(ahora, 1, zona))
}

/** Lo que se hizo con una tarjeta en esta sesión del feed (ver [SesionRepaso]). */
enum class AccionRepaso { NINGUNA, LO_SE, OLVIDAR, REPASAR, REPASAR_Y_LO_SE }

/**
 * Una tarjeta tocada en esta sesión del feed: guarda cómo estaba antes, para poder deshacer, y lo
 * que se hizo. Cada acción se calcula desde [original], así deshacer siempre vuelve exactamente a
 * la caja y la fecha de antes, aunque fuera la caja 3 (PLAN.md, sección 5).
 *
 * - ♥ en una que no se sabía: "Lo sé" (sube una caja). Otra vez: deshace.
 * - ♥ en una que ya se sabía (Guardadas, el hilo, el repaso libre): la desmarca ("ya no la sé":
 *   caja 0, vence ya). Otra vez: deshace.
 * - 🔁: "Repasar pronto" (caja 0, vence ya). Reemplaza un "Lo sé" o un desmarcado. Otra vez:
 *   deshace todo.
 * - ♥ después de 🔁 (cuando reaparece): "Lo sé" desde la caja 0 (caja 1). Otra vez: vuelve a 🔁.
 */
data class SesionRepaso(
    /** Antes de la primera acción, con la vista de esta sesión ya aplicada (deshacer vuelve acá). */
    val original: EstadoRepaso,
    /** Se sabía cuando se tocó por primera vez: el ♥ se ve lleno. */
    val sabidaAntes: Boolean,
    /** Le tocaba estudiarla (nueva o vencida) cuando se tocó por primera vez (meta del pase). */
    val pendienteAntes: Boolean,
    val accion: AccionRepaso = AccionRepaso.NINGUNA,
    /** Cómo queda ahora (lo que se guarda en la base). */
    val estado: EstadoRepaso = original,
) {
    /** El ♥ se ve lleno. */
    val sabida: Boolean
        get() = when (accion) {
            AccionRepaso.LO_SE, AccionRepaso.REPASAR_Y_LO_SE -> true
            AccionRepaso.OLVIDAR, AccionRepaso.REPASAR -> false
            AccionRepaso.NINGUNA -> sabidaAntes
        }

    /** 🔁 activo. */
    val repasar: Boolean get() = accion == AccionRepaso.REPASAR || accion == AccionRepaso.REPASAR_Y_LO_SE

    fun alternarLoSe(ahora: Long, zona: ZoneId): SesionRepaso = con(
        when (accion) {
            AccionRepaso.NINGUNA -> if (sabidaAntes) AccionRepaso.OLVIDAR else AccionRepaso.LO_SE
            AccionRepaso.LO_SE, AccionRepaso.OLVIDAR -> AccionRepaso.NINGUNA
            AccionRepaso.REPASAR -> AccionRepaso.REPASAR_Y_LO_SE
            AccionRepaso.REPASAR_Y_LO_SE -> AccionRepaso.REPASAR
        },
        ahora,
        zona,
    )

    fun alternarRepasar(ahora: Long, zona: ZoneId): SesionRepaso =
        con(if (repasar) AccionRepaso.NINGUNA else AccionRepaso.REPASAR, ahora, zona)

    /** Contó como vista: lo que estaba vencido vuelve mañana (también lo de deshacer). */
    fun alVer(ahora: Long, zona: ZoneId): SesionRepaso {
        val vista = Leitner.alVer(original, ahora, zona)
        return if (accion == AccionRepaso.NINGUNA) {
            copy(original = vista, estado = vista)
        } else {
            copy(original = vista, estado = Leitner.alVer(estado, ahora, zona))
        }
    }

    private fun con(nueva: AccionRepaso, ahora: Long, zona: ZoneId): SesionRepaso = copy(
        accion = nueva,
        estado = when (nueva) {
            AccionRepaso.NINGUNA -> original
            AccionRepaso.LO_SE -> Leitner.loSe(original, ahora, zona)
            AccionRepaso.OLVIDAR -> Leitner.olvidar(ahora)
            AccionRepaso.REPASAR -> Leitner.repasarPronto(ahora)
            AccionRepaso.REPASAR_Y_LO_SE -> Leitner.loSe(Leitner.repasarPronto(ahora), ahora, zona)
        },
    )

    companion object {
        /** La primera vez que se toca una tarjeta en la sesión. */
        fun desde(estado: EstadoRepaso, ahora: Long): SesionRepaso =
            SesionRepaso(estado, sabidaAntes = Leitner.sabida(estado, ahora), pendienteAntes = Leitner.vencida(estado, ahora))
    }
}

/**
 * Una pregunta respondida en esta sesión. Igual que con las tarjetas, cada respuesta se calcula
 * desde [original]: cambiar de respuesta o tocar otra vez la misma (deshacer) no acumula cajas.
 */
data class SesionPregunta(
    val original: EstadoRepaso,
    val pendienteAntes: Boolean,
    /** null: sin responder (o se deshizo). */
    val sabia: Boolean? = null,
    val estado: EstadoRepaso = original,
) {
    fun responder(sabia: Boolean, ahora: Long, zona: ZoneId): SesionPregunta = when (sabia) {
        this.sabia -> copy(sabia = null, estado = original)
        true -> copy(sabia = true, estado = Leitner.loSe(original, ahora, zona))
        false -> copy(sabia = false, estado = Leitner.noLaSabia(ahora, zona))
    }

    companion object {
        fun desde(estado: EstadoRepaso, ahora: Long): SesionPregunta =
            SesionPregunta(estado, pendienteAntes = Leitner.vencida(estado, ahora))
    }
}
