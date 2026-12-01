package com.apuntescroll.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class RepasoTest {

    private val zona: ZoneId = ZoneId.of("America/Argentina/Buenos_Aires")

    /** Un reloj fijo que se puede adelantar, como el de debug. */
    private class RelojDePrueba(var ahoraMs: Long, override val zona: ZoneId) : Reloj {
        override fun ahora(): Long = ahoraMs
        fun adelantarDias(dias: Int) {
            ahoraMs += dias * 86_400_000L
        }
    }

    private fun ms(texto: String): Long = LocalDateTime.parse(texto).atZone(zona).toInstant().toEpochMilli()

    private fun dia(ms: Long): String = java.time.Instant.ofEpochMilli(ms).atZone(zona).toLocalDateTime().toString()

    // ------------------------------------------------------------------ días de estudio

    @Test
    fun `en un dia es manana a las 4 aunque se estudie a la noche`() {
        assertEquals("2026-12-02T04:00", dia(Leitner.dentroDeDias(ms("2026-12-01T23:30"), 1, zona)))
        assertEquals("2026-12-02T04:00", dia(Leitner.dentroDeDias(ms("2026-12-01T09:00"), 1, zona)))
    }

    @Test
    fun `a la una de la manana todavia cuenta el dia anterior`() {
        assertEquals("2026-12-02T04:00", dia(Leitner.dentroDeDias(ms("2026-12-02T01:00"), 1, zona)))
        assertEquals("2026-12-03T04:00", dia(Leitner.dentroDeDias(ms("2026-12-02T04:00"), 1, zona)))
    }

    @Test
    fun `las cajas vuelven en 1, 3, 7, 16 y 35 dias`() {
        assertEquals(listOf(1, 1, 3, 7, 16, 35), (0..5).map { Leitner.dias(it) })
        val ahora = ms("2026-12-01T10:00")
        var e = EstadoRepaso()
        val fechas = (1..5).map {
            e = Leitner.loSe(e, ahora, zona)
            e.caja to dia(e.proximoRepaso!!)
        }
        assertEquals(
            listOf(
                1 to "2026-12-02T04:00",
                2 to "2026-12-04T04:00",
                3 to "2026-12-08T04:00",
                4 to "2026-12-17T04:00",
                5 to "2027-01-05T04:00",
            ),
            fechas,
        )
    }

    @Test
    fun `la caja 5 es el tope y cuenta como dominada`() {
        val ahora = ms("2026-12-01T10:00")
        val e = Leitner.loSe(EstadoRepaso(5, ahora), ahora, zona)
        assertEquals(5, e.caja)
        assertEquals("2027-01-05T04:00", dia(e.proximoRepaso!!))
        assertTrue(Leitner.dominada(e))
        assertFalse(Leitner.dominada(EstadoRepaso(4, ahora)))
    }

    @Test
    fun `vencida y sabida`() {
        val ahora = ms("2026-12-01T10:00")
        assertTrue(Leitner.vencida(EstadoRepaso(), ahora))
        assertTrue(Leitner.vencida(EstadoRepaso(2, ahora), ahora))
        assertFalse(Leitner.vencida(EstadoRepaso(2, ahora + 1), ahora))
        assertTrue(Leitner.sabida(EstadoRepaso(1, ahora + 1), ahora))
        assertFalse(Leitner.sabida(EstadoRepaso(0, ahora + 1), ahora))
        assertFalse(Leitner.sabida(EstadoRepaso(3, ahora), ahora))
    }

    @Test
    fun `ver una nueva la deja en la caja 0 y vuelve manana`() {
        val e = Leitner.alVer(EstadoRepaso(), ms("2026-12-01T10:00"), zona)
        assertEquals(0, e.caja)
        assertEquals("2026-12-02T04:00", dia(e.proximoRepaso!!))
    }

    @Test
    fun `pasar de largo una vencida no castiga y la repite manana`() {
        val ahora = ms("2026-12-10T21:00")
        val e = Leitner.alVer(EstadoRepaso(3, ms("2026-12-08T04:00")), ahora, zona)
        assertEquals(3, e.caja)
        assertEquals("2026-12-11T04:00", dia(e.proximoRepaso!!))
    }

    @Test
    fun `ver una que no vence no cambia nada`() {
        val ahora = ms("2026-12-01T10:00")
        val sabida = EstadoRepaso(2, ms("2026-12-04T04:00"))
        assertEquals(sabida, Leitner.alVer(sabida, ahora, zona))
    }

    @Test
    fun `repasar pronto y no la sabia vuelven a la caja 0`() {
        val ahora = ms("2026-12-01T10:00")
        assertEquals(EstadoRepaso(0, ahora), Leitner.repasarPronto(ahora))
        assertEquals(EstadoRepaso(0, ms("2026-12-02T04:00")), Leitner.noLaSabia(ahora, zona))
    }

    @Test
    fun `con el reloj adelantado las fechas vencen`() {
        val reloj = RelojDePrueba(ms("2026-12-01T10:00"), zona)
        val e = Leitner.loSe(EstadoRepaso(1, null), reloj.ahora(), reloj.zona)
        assertEquals(2, e.caja)
        reloj.adelantarDias(2)
        assertFalse(Leitner.vencida(e, reloj.ahora()))
        reloj.adelantarDias(1)
        assertTrue(Leitner.vencida(e, reloj.ahora()))
    }

    // ------------------------------------------------------------------ sesión (deshacer)

    private val ahora = ms("2026-12-01T10:00")
    private val manana = ms("2026-12-02T04:00")

    @Test
    fun `lo se en una nueva y deshacer vuelve exactamente a como estaba`() {
        val s = SesionRepaso.desde(EstadoRepaso(), ahora)
        assertFalse(s.sabida)
        assertTrue(s.pendienteAntes)
        val marcada = s.alternarLoSe(ahora, zona)
        assertTrue(marcada.sabida)
        assertEquals(EstadoRepaso(1, manana), marcada.estado)
        val deshecha = marcada.alternarLoSe(ahora, zona)
        assertFalse(deshecha.sabida)
        assertEquals(EstadoRepaso(), deshecha.estado)
    }

    @Test
    fun `deshacer un lo se de la caja 3 vuelve a la caja 3 con su fecha`() {
        // Una vencida de la caja 3: se ve (vuelve mañana, misma caja), "Lo sé" la sube a la 4, y
        // deshacer la deja en la 3 para mañana (como si solo se hubiera visto).
        val vencida = EstadoRepaso(3, ms("2026-11-30T04:00"))
        val vista = SesionRepaso.desde(vencida, ahora).alVer(ahora, zona)
        assertEquals(EstadoRepaso(3, manana), vista.estado)
        val marcada = vista.alternarLoSe(ahora, zona)
        assertEquals(4, marcada.estado.caja)
        assertEquals("2026-12-17T04:00", dia(marcada.estado.proximoRepaso!!))
        assertEquals(EstadoRepaso(3, manana), marcada.alternarLoSe(ahora, zona).estado)
    }

    @Test
    fun `lo se dos veces seguidas no acumula cajas`() {
        val s = SesionRepaso.desde(EstadoRepaso(2, ahora - 1), ahora)
        val ida = s.alternarLoSe(ahora, zona).alternarLoSe(ahora, zona).alternarLoSe(ahora, zona)
        assertEquals(3, ida.estado.caja)
    }

    @Test
    fun `desmarcar una que ya se sabia la manda a repasar y otra vez la recupera`() {
        val sabida = EstadoRepaso(3, ms("2026-12-05T04:00"))
        val s = SesionRepaso.desde(sabida, ahora)
        assertTrue(s.sabida)
        assertFalse(s.pendienteAntes)
        val olvidada = s.alternarLoSe(ahora, zona)
        assertFalse(olvidada.sabida)
        assertEquals(AccionRepaso.OLVIDAR, olvidada.accion)
        assertEquals(EstadoRepaso(0, ahora), olvidada.estado)
        val recuperada = olvidada.alternarLoSe(ahora, zona)
        assertTrue(recuperada.sabida)
        assertEquals(sabida, recuperada.estado)
    }

    @Test
    fun `repasar pronto reemplaza un lo se y deshacerlo vuelve al original`() {
        val original = EstadoRepaso(2, ahora - 1)
        val s = SesionRepaso.desde(original, ahora).alternarLoSe(ahora, zona)
        val repasar = s.alternarRepasar(ahora, zona)
        assertTrue(repasar.repasar)
        assertFalse(repasar.sabida)
        assertEquals(EstadoRepaso(0, ahora), repasar.estado)
        val deshecho = repasar.alternarRepasar(ahora, zona)
        assertFalse(deshecho.repasar)
        assertEquals(original, deshecho.estado)
        assertEquals(AccionRepaso.NINGUNA, deshecho.accion)
    }

    @Test
    fun `lo se despues de repasar pronto empieza desde la caja 0`() {
        val s = SesionRepaso.desde(EstadoRepaso(4, ahora - 1), ahora).alternarRepasar(ahora, zona)
        val sabida = s.alternarLoSe(ahora, zona)
        assertTrue(sabida.sabida)
        assertTrue(sabida.repasar)
        assertEquals(EstadoRepaso(1, manana), sabida.estado)
        // Desmarcar vuelve a "repasar pronto", no a la caja 4.
        assertEquals(EstadoRepaso(0, ahora), sabida.alternarLoSe(ahora, zona).estado)
    }

    @Test
    fun `verla despues de repasar pronto la pasa para manana en la caja 0`() {
        val s = SesionRepaso.desde(EstadoRepaso(2, ahora - 1), ahora).alternarRepasar(ahora, zona)
        val vista = s.alVer(ahora + 60_000, zona)
        assertEquals(EstadoRepaso(0, manana), vista.estado)
        assertTrue(vista.repasar)
    }

    @Test
    fun `verla despues de lo se no pisa el lo se`() {
        val s = SesionRepaso.desde(EstadoRepaso(), ahora).alternarLoSe(ahora, zona)
        val vista = s.alVer(ahora, zona)
        assertEquals(EstadoRepaso(1, manana), vista.estado)
        // Pero si se deshace, queda como vista (mañana), no como nueva.
        assertEquals(EstadoRepaso(0, manana), vista.alternarLoSe(ahora, zona).estado)
    }

    @Test
    fun `responder una pregunta usa el mismo repaso y se puede cambiar o deshacer`() {
        val s = SesionPregunta.desde(EstadoRepaso(), ahora)
        assertTrue(s.pendienteAntes)
        val sabia = s.responder(true, ahora, zona)
        assertEquals(true, sabia.sabia)
        assertEquals(EstadoRepaso(1, manana), sabia.estado)
        val noSabia = sabia.responder(false, ahora, zona)
        assertEquals(false, noSabia.sabia)
        assertEquals(EstadoRepaso(0, manana), noSabia.estado)
        val deshecha = noSabia.responder(false, ahora, zona)
        assertNull(deshecha.sabia)
        assertEquals(EstadoRepaso(), deshecha.estado)
    }

    @Test
    fun `la sabia en la caja 2 sube a la 3 aunque se cambie de idea en el medio`() {
        val s = SesionPregunta.desde(EstadoRepaso(2, ahora - 1), ahora)
        val final = s.responder(false, ahora, zona).responder(true, ahora, zona)
        assertEquals(3, final.estado.caja)
    }
}
