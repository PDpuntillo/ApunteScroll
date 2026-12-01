package com.apuntescroll.pdf

import com.apuntescroll.datos.bd.Pregunta
import com.apuntescroll.dominio.PreguntaGenerada
import com.apuntescroll.dominio.TipoPregunta

/**
 * Qué pasa con las preguntas de un PDF cuando se rearman sus tarjetas o se regeneran sus
 * automáticas (PLAN.md, secciones 3.4 y 6). Kotlin puro, para probarlo sin base.
 */
internal object PreguntasPrevias {

    /**
     * Las manuales nunca se pierden. Las tarjetas que no cambiaron conservan su id
     * ([ProgresoPrevio]), así que su pregunta sigue colgando de la misma tarjeta. Si la tarjeta ya
     * no está ([vigentes] son los ids de las tarjetas nuevas), la pregunta queda sola, con su
     * respuesta escrita o, si no tenía, con el texto de la tarjeta copiado ([textoPrevio]: id de
     * cada tarjeta anterior → texto). Devuelve solo las que cambian.
     */
    fun reubicarManuales(manuales: List<Pregunta>, vigentes: Set<Long>, textoPrevio: Map<Long, String>): List<Pregunta> =
        manuales.mapNotNull { p ->
            val tarjeta = p.tarjetaId ?: return@mapNotNull null
            if (tarjeta in vigentes) return@mapNotNull null
            p.copy(tarjetaId = null, respuesta = p.respuesta?.takeIf { it.isNotBlank() } ?: textoPrevio[tarjeta] ?: p.respuesta)
        }

    /** Lo que hay que hacer con las automáticas de un documento. */
    class Fusion(val insertar: List<Pregunta>, val actualizar: List<Pregunta>, val borrar: List<Long>)

    /**
     * Regenera las automáticas: una generada igual a una anterior (misma tarjeta, tipo y
     * pregunta) conserva el id, el repaso y si se había borrado (así una borrada no vuelve); las
     * nuevas se insertan y las anteriores que ya no salen se borran.
     */
    fun fusionarAutomaticas(previas: List<Pregunta>, generadas: List<PreguntaGenerada>, documentoId: Long, ahora: Long): Fusion {
        val porClave = previas.filter { it.tipo != TipoPregunta.MANUAL }
            .sortedBy { it.id }
            .groupBy { Triple(it.tarjetaId, it.tipo, it.pregunta) }
            .mapValues { (_, lista) -> ArrayDeque(lista) }
        val insertar = mutableListOf<Pregunta>()
        val actualizar = mutableListOf<Pregunta>()
        for (g in generadas) {
            val previa = porClave[Triple(g.tarjetaId, g.tipo, g.pregunta)]?.removeFirstOrNull()
            when {
                previa == null -> insertar += Pregunta(
                    documentoId = documentoId,
                    tarjetaId = g.tarjetaId,
                    tipo = g.tipo,
                    pregunta = g.pregunta,
                    respuesta = g.respuesta,
                    creada = ahora,
                )
                previa.respuesta != g.respuesta -> actualizar += previa.copy(respuesta = g.respuesta)
            }
        }
        return Fusion(insertar, actualizar, porClave.values.flatMap { cola -> cola.map { it.id } })
    }
}
