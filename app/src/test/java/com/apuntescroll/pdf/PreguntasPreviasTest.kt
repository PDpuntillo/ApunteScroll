package com.apuntescroll.pdf

import com.apuntescroll.datos.bd.OrigenTexto
import com.apuntescroll.datos.bd.Pregunta
import com.apuntescroll.datos.bd.Tarjeta
import com.apuntescroll.dominio.GeneradorPreguntas
import com.apuntescroll.dominio.PreguntaGenerada
import com.apuntescroll.dominio.TipoPregunta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Las preguntas al rearmar un PDF (PLAN.md, sección 3.4): las manuales no se pierden nunca. */
class PreguntasPreviasTest {

    private fun manual(id: Long, tarjeta: Long?, respuesta: String? = null) = Pregunta(
        id = id, documentoId = 1, tarjetaId = tarjeta, tipo = TipoPregunta.MANUAL,
        pregunta = "¿Pregunta $id?", respuesta = respuesta, creada = 0,
    )

    private fun automatica(id: Long, tarjeta: Long, tipo: TipoPregunta, pregunta: String, respuesta: String, caja: Int = 0, descartada: Boolean = false) =
        Pregunta(
            id = id, documentoId = 1, tarjetaId = tarjeta, tipo = tipo, pregunta = pregunta, respuesta = respuesta,
            caja = caja, proximoRepaso = if (caja > 0) 99L else null, descartada = descartada, creada = 0,
        )

    @Test
    fun `una manual cuya tarjeta sigue igual no cambia`() {
        assertTrue(PreguntasPrevias.reubicarManuales(listOf(manual(1, tarjeta = 10)), vigentes = setOf(10, 11), textoPrevio = mapOf(10L to "A")).isEmpty())
    }

    @Test
    fun `si su tarjeta desaparece queda suelta con el texto de la tarjeta como respuesta`() {
        val sueltas = PreguntasPrevias.reubicarManuales(listOf(manual(1, tarjeta = 10)), vigentes = setOf(20), textoPrevio = mapOf(10L to "Texto viejo"))
        assertEquals(1, sueltas.size)
        assertNull(sueltas[0].tarjetaId)
        assertEquals("Texto viejo", sueltas[0].respuesta)
        assertEquals(1L, sueltas[0].id)
    }

    @Test
    fun `si tenia respuesta escrita la conserva`() {
        val sueltas = PreguntasPrevias.reubicarManuales(listOf(manual(1, tarjeta = 10, respuesta = "Mía")), setOf(20), mapOf(10L to "Texto viejo"))
        assertEquals("Mía", sueltas.single().respuesta)
    }

    @Test
    fun `una que ya estaba suelta no se toca`() {
        assertTrue(PreguntasPrevias.reubicarManuales(listOf(manual(1, tarjeta = null, respuesta = "R")), emptySet(), emptyMap()).isEmpty())
    }

    @Test
    fun `las automaticas iguales conservan id, repaso y borrado, y las demas se reemplazan`() {
        val previas = listOf(
            automatica(1, 10, TipoPregunta.DEFINICION, "¿Qué es el ahorro?", "El ahorro es…", caja = 3),
            automatica(2, 10, TipoPregunta.COMPLETAR, "El _____ es…", "ahorro", descartada = true),
            automatica(3, 11, TipoPregunta.DEFINICION, "¿Qué es la inversión?", "La inversión es…"),
            manual(4, tarjeta = 10),
        )
        val generadas = listOf(
            PreguntaGenerada(10, TipoPregunta.DEFINICION, "¿Qué es el ahorro?", "El ahorro es…"),
            PreguntaGenerada(10, TipoPregunta.COMPLETAR, "El _____ es…", "ahorro"),
            PreguntaGenerada(12, TipoPregunta.DEFINICION, "¿Qué es el consumo?", "El consumo es…"),
        )
        val fusion = PreguntasPrevias.fusionarAutomaticas(previas, generadas, documentoId = 1, ahora = 5)
        // La 1 y la 2 siguen como estaban (la 2 sigue borrada); la 3 ya no sale; la manual no se toca.
        assertEquals(listOf(3L), fusion.borrar)
        assertTrue(fusion.actualizar.isEmpty())
        assertEquals(listOf("¿Qué es el consumo?"), fusion.insertar.map { it.pregunta })
        assertEquals(12L, fusion.insertar.single().tarjetaId)
        assertEquals(0, fusion.insertar.single().caja)
    }

    @Test
    fun `si cambia solo la respuesta se actualiza sin perder el repaso`() {
        val previas = listOf(automatica(1, 10, TipoPregunta.DEFINICION, "¿Qué es el ahorro?", "Vieja", caja = 2))
        val fusion = PreguntasPrevias.fusionarAutomaticas(
            previas,
            listOf(PreguntaGenerada(10, TipoPregunta.DEFINICION, "¿Qué es el ahorro?", "Nueva")),
            documentoId = 1,
            ahora = 5,
        )
        assertEquals("Nueva", fusion.actualizar.single().respuesta)
        assertEquals(2, fusion.actualizar.single().caja)
        assertTrue(fusion.insertar.isEmpty() && fusion.borrar.isEmpty())
    }

    @Test
    fun `rearmado completo, con progreso previo, preguntas manuales y automaticas`() {
        // Antes: tres tarjetas; la 11 tiene una definición. Después del rearmado la 10 sigue igual
        // (conserva el id por ProgresoPrevio), la 11 cambió de texto (id nuevo) y aparece otra.
        fun tarjeta(id: Long, texto: String, orden: Int) =
            Tarjeta(id = id, documentoId = 1, seccionId = 1, orden = orden, texto = texto, pagina = 1, origen = OrigenTexto.TEXTO)
        val previas = listOf(
            tarjeta(10, "Introducción al tema de la unidad.", 0),
            tarjeta(11, "El ahorro es la parte del ingreso que no se consume.", 1),
        )
        val progreso = ProgresoPrevio(previas)
        val nuevas = listOf(
            progreso.pasarA(tarjeta(0, "Introducción al tema de la unidad.", 0)),
            progreso.pasarA(tarjeta(0, "El ahorro es la parte del ingreso disponible que no se consume.", 1)),
        ).mapIndexed { i, t -> if (t.id == 0L) t.copy(id = 100L + i) else t }
        assertEquals(listOf(10L, 101L), nuevas.map { it.id })

        val preguntas = listOf(
            manual(1, tarjeta = 10),
            manual(2, tarjeta = 11),
        ) + GeneradorPreguntas.generar(previas.map { it.id to it.texto }).mapIndexed { i, g ->
            automatica(50L + i, g.tarjetaId, g.tipo, g.pregunta, g.respuesta, caja = 2)
        }
        val sueltas = PreguntasPrevias.reubicarManuales(
            preguntas.filter { it.tipo == TipoPregunta.MANUAL },
            nuevas.map { it.id }.toSet(),
            previas.associate { it.id to it.texto },
        )
        // La manual de la 10 sigue colgando de su tarjeta; la de la 11 queda suelta con su texto.
        assertEquals(listOf(2L), sueltas.map { it.id })
        assertEquals("El ahorro es la parte del ingreso que no se consume.", sueltas.single().respuesta)

        val fusion = PreguntasPrevias.fusionarAutomaticas(preguntas, GeneradorPreguntas.generar(nuevas.map { it.id to it.texto }), 1, 0)
        // Las de la tarjeta vieja se borran y se generan las de la nueva (otro texto, otro id).
        assertEquals(listOf(50L, 51L), fusion.borrar.sorted())
        assertEquals(setOf(101L), fusion.insertar.map { it.tarjetaId }.toSet())
        assertEquals(2, fusion.insertar.size)
    }
}
