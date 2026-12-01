package com.apuntescroll.feed

import com.apuntescroll.datos.bd.ColorMateria
import com.apuntescroll.dominio.TipoPregunta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArmadorFeedTest {

    private var siguienteId = 1L

    private val ahora = 1_000_000_000L
    private val ayer = ahora - DIA
    private val manana = ahora + DIA

    /**
     * Crea las tarjetas de una sección (en orden) de un documento de una materia. [vistas]: vistas
     * y vencidas (le toca repasarlas); [sabidas]: "lo sé" que todavía no vence; [vencenEn]: vistas
     * con su próximo repaso a esa hora.
     */
    private fun seccion(
        materia: Long,
        documento: Long,
        orden: Int,
        cantidad: Int,
        vistas: Set<Int> = emptySet(),
        sabidas: Set<Int> = emptySet(),
        guardadas: Set<Int> = emptySet(),
        ultimaVista: Long? = null,
        proximo: Long? = null,
    ): List<TarjetaFeed> = (0 until cantidad).map { i ->
        TarjetaFeed(
            id = siguienteId++,
            texto = "m$materia d$documento s$orden t$i",
            pagina = 1,
            ordenTarjeta = i,
            caja = if (i in sabidas) 1 else 0,
            proximoRepaso = when (i) {
                in sabidas -> manana
                in vistas -> proximo
                else -> null
            },
            vecesVista = if (i in vistas || i in sabidas) 1 else 0,
            ultimaVista = if (i in vistas) ultimaVista else null,
            guardada = i in guardadas,
            documentoId = documento,
            tituloDocumento = "Documento $documento",
            seccionId = documento * 100 + orden,
            ordenSeccion = orden,
            tituloSeccion = "Sección $orden",
            paginaInicioSeccion = 1,
            materiaId = materia,
            nombreMateria = "Materia $materia",
            emoji = "📘",
            color = ColorMateria.INDIGO,
        )
    }

    private fun textos(lista: List<TarjetaFeed>) = lista.map { it.texto }

    private fun ordenar(tarjetas: List<TarjetaFeed>, filtro: FiltroFeed = FiltroFeed.Todas) = ArmadorFeed.ordenar(tarjetas, filtro, ahora)

    @Test
    fun `una sola materia sale en orden de lectura`() {
        val tarjetas = (seccion(1, 1, 1, 2) + seccion(1, 1, 0, 2)).shuffled(java.util.Random(3))
        val orden = ordenar(tarjetas)
        assertEquals(listOf("m1 d1 s0 t0", "m1 d1 s0 t1", "m1 d1 s1 t0", "m1 d1 s1 t1"), textos(orden))
    }

    @Test
    fun `con varias materias se alterna de a una seccion`() {
        val tarjetas = seccion(1, 1, 0, 2) + seccion(1, 1, 1, 1) + seccion(2, 2, 0, 1) + seccion(2, 2, 1, 2)
        val orden = ordenar(tarjetas)
        assertEquals(
            listOf("m1 d1 s0 t0", "m1 d1 s0 t1", "m2 d2 s0 t0", "m1 d1 s1 t0", "m2 d2 s1 t0", "m2 d2 s1 t1"),
            textos(orden),
        )
    }

    @Test
    fun `los repasos vencidos van despues de las nuevas y las sabidas no aparecen`() {
        val tarjetas = seccion(1, 1, 0, 4, vistas = setOf(0), sabidas = setOf(1), ultimaVista = 50)
        val orden = ordenar(tarjetas)
        assertEquals(listOf("m1 d1 s0 t2", "m1 d1 s0 t3", "m1 d1 s0 t0"), textos(orden))
    }

    @Test
    fun `las vistas en F2 sin proximo repaso salen de la mas vieja a la mas nueva`() {
        val tarjetas = seccion(1, 1, 0, 1, vistas = setOf(0), ultimaVista = 200) +
            seccion(1, 1, 1, 1, vistas = setOf(0), ultimaVista = 100)
        val orden = ordenar(tarjetas)
        assertEquals(listOf("m1 d1 s1 t0", "m1 d1 s0 t0"), textos(orden))
    }

    @Test
    fun `los repasos salen del mas atrasado al menos atrasado`() {
        val tarjetas = seccion(1, 1, 0, 1, vistas = setOf(0), proximo = ayer) +
            seccion(1, 1, 1, 1, vistas = setOf(0), proximo = ayer - DIA) +
            seccion(1, 1, 2, 1, vistas = setOf(0), proximo = ahora)
        assertEquals(listOf("m1 d1 s1 t0", "m1 d1 s0 t0", "m1 d1 s2 t0"), textos(ordenar(tarjetas)))
    }

    @Test
    fun `una vista que todavia no vence no aparece`() {
        val tarjetas = seccion(1, 1, 0, 3, vistas = setOf(0, 1), proximo = manana)
        assertEquals(listOf("m1 d1 s0 t2"), textos(ordenar(tarjetas)))
    }

    @Test
    fun `se mezclan unas seis nuevas por cada cuatro repasos`() {
        // 12 nuevas de a secciones de 3 tarjetas y 20 repasos.
        val nuevas = (0 until 4).flatMap { seccion(1, 1, it, 3) }
        val repasos = (0 until 20).flatMap { seccion(1, 2, it, 1, vistas = setOf(0), proximo = ayer + it) }
        val orden = ordenar(nuevas + repasos)
        val tipos = orden.joinToString("") { if (it.documentoId == 1L) "N" else "R" }
        // Tandas: 6 nuevas (dos secciones enteras) y 4 repasos; al terminarse las nuevas, el resto.
        assertEquals("NNNNNNRRRR" + "NNNNNNRRRR" + "R".repeat(12), tipos)
    }

    @Test
    fun `una seccion nueva larga no se parte por los repasos antes de diez tarjetas`() {
        val nuevas = seccion(1, 1, 0, 23)
        val repasos = (0 until 30).flatMap { seccion(1, 2, it, 1, vistas = setOf(0), proximo = ayer + it) }
        val orden = ordenar(nuevas + repasos)
        val tipos = orden.joinToString("") { if (it.documentoId == 1L) "N" else "R" }
        // 10 nuevas → 6 repasos (40 sextos), 10 → 7 (sobraban 4), 3 → 2: siempre en proporción.
        assertEquals("N".repeat(10) + "R".repeat(6) + "N".repeat(10) + "R".repeat(7) + "N".repeat(3) + "R".repeat(17), tipos)
        // En el carrusel, cada tramo de nuevas es una publicación entera.
        val posts = ArmadorFeed.publicaciones(orden, PielFeed.CARRUSEL, totales(nuevas + repasos))
        assertEquals(listOf(10, 10, 3), posts.filter { it.primera.documentoId == 1L }.map { it.tarjetas.size })
    }

    @Test
    fun `sin nuevas el feed son todos los repasos y sin repasos todas las nuevas`() {
        val repasos = seccion(1, 1, 0, 5, vistas = (0 until 5).toSet(), proximo = ayer)
        assertEquals(5, ordenar(repasos).size)
        val nuevas = seccion(1, 2, 0, 15)
        assertEquals(textos(nuevas), textos(ordenar(nuevas)))
    }

    @Test
    fun `el filtro por materia deja solo esa materia`() {
        val tarjetas = seccion(1, 1, 0, 2) + seccion(2, 2, 0, 2)
        val orden = ordenar(tarjetas, FiltroFeed.DeMateria(2))
        assertTrue(orden.all { it.materiaId == 2L })
        assertEquals(2, orden.size)
    }

    @Test
    fun `el filtro de guardadas muestra todas las guardadas aunque se sepan`() {
        val tarjetas = seccion(1, 1, 0, 3, sabidas = setOf(0), guardadas = setOf(0, 2))
        val orden = ordenar(tarjetas, FiltroFeed.Guardadas)
        assertEquals(listOf("m1 d1 s0 t0", "m1 d1 s0 t2"), textos(orden))
    }

    @Test
    fun `el documento importado antes va primero`() {
        // Los ids de documento crecen con cada importación (y en el orden en que se eligieron).
        val tarjetas = seccion(1, 2, 0, 1) + seccion(1, 1, 0, 1) + seccion(1, 3, 0, 1)
        val orden = ordenar(tarjetas)
        assertEquals(listOf("m1 d1 s0 t0", "m1 d2 s0 t0", "m1 d3 s0 t0"), textos(orden))
    }

    @Test
    fun `el repaso libre tiene las ya vistas del filtro al azar y fijo para la misma semilla`() {
        val tarjetas = seccion(1, 1, 0, 6, vistas = setOf(0, 1, 2), sabidas = setOf(3, 4), proximo = manana) + seccion(2, 2, 0, 2, sabidas = setOf(0))
        val libre = ArmadorFeed.repasoLibre(tarjetas, FiltroFeed.DeMateria(1), semilla = 7)
        // Sin la nueva (t5) ni la otra materia.
        assertEquals(setOf("m1 d1 s0 t0", "m1 d1 s0 t1", "m1 d1 s0 t2", "m1 d1 s0 t3", "m1 d1 s0 t4"), textos(libre).toSet())
        assertEquals(textos(libre), textos(ArmadorFeed.repasoLibre(tarjetas.shuffled(java.util.Random(1)), FiltroFeed.DeMateria(1), semilla = 7)))
        assertEquals(6, ArmadorFeed.repasoLibre(tarjetas, FiltroFeed.Todas, semilla = 7).size)
    }

    private fun totales(tarjetas: List<TarjetaFeed>) = tarjetas.groupingBy { it.seccionId }.eachCount()

    @Test
    fun `en hilo cada tarjeta es una publicacion y el titulo va en la primera`() {
        val tarjetas = seccion(1, 1, 0, 3)
        val posts = ArmadorFeed.publicaciones(ordenar(tarjetas), PielFeed.HILO, totales(tarjetas))
        assertEquals(3, posts.size)
        assertEquals(listOf(true, false, false), posts.map { it.conTitulo })
        assertTrue(posts.all { it.totalSeccion == 3 && it.tarjetas.size == 1 })
    }

    @Test
    fun `el total de la seccion cuenta tambien las que ya se saben`() {
        // t0 y t1 ya se saben: el feed empieza en t2, que lleva el título y dice "3/4".
        val tarjetas = seccion(1, 1, 0, 4, sabidas = setOf(0, 1))
        val posts = ArmadorFeed.publicaciones(ordenar(tarjetas), PielFeed.HILO, totales(tarjetas))
        assertEquals(listOf(2, 3), posts.map { it.primera.ordenTarjeta })
        assertEquals(listOf(true, false), posts.map { it.conTitulo })
        assertTrue(posts.all { it.totalSeccion == 4 })
    }

    @Test
    fun `el titulo va donde el feed entra en la seccion aunque sus primeras ya se hayan visto`() {
        // m1: t0 ya se vio y vence (va con los repasos); el feed entra en la sección por t1.
        val tarjetas = seccion(1, 1, 0, 3, vistas = setOf(0), ultimaVista = 5) + seccion(2, 2, 0, 1)
        val orden = ordenar(tarjetas)
        val posts = ArmadorFeed.publicaciones(orden, PielFeed.HILO, totales(tarjetas))
        assertEquals(listOf("m1 d1 s0 t1", "m1 d1 s0 t2", "m2 d2 s0 t0", "m1 d1 s0 t0"), posts.map { it.primera.texto })
        assertEquals(listOf(true, false, true, true), posts.map { it.conTitulo })
    }

    @Test
    fun `en guardadas el total sigue siendo el de la seccion completa`() {
        val tarjetas = seccion(1, 1, 0, 20, guardadas = setOf(14, 17))
        val orden = ordenar(tarjetas, FiltroFeed.Guardadas)
        val posts = ArmadorFeed.publicaciones(orden, PielFeed.HILO, totales(tarjetas))
        assertEquals(listOf(14, 17), posts.map { it.primera.ordenTarjeta })
        assertTrue(posts.all { it.totalSeccion == 20 })
    }

    @Test
    fun `en carrusel una seccion es una publicacion y se parte cada diez tarjetas`() {
        val tarjetas = seccion(1, 1, 0, 23) + seccion(1, 1, 1, 2)
        val posts = ArmadorFeed.publicaciones(ordenar(tarjetas), PielFeed.CARRUSEL, totales(tarjetas))
        assertEquals(listOf(10, 10, 3, 2), posts.map { it.tarjetas.size })
        assertEquals(listOf(0, 10, 20, 0), posts.map { it.primera.ordenTarjeta })
        assertEquals(listOf(true, false, false, true), posts.map { it.conTitulo })
        assertEquals(listOf(23, 23, 23, 2), posts.map { it.totalSeccion })
    }

    @Test
    fun `en carrusel las tarjetas que quedan de una seccion forman una sola publicacion`() {
        // La t1 ya se sabe y no sale: t0 y t2 quedan juntas como una publicación de dos diapositivas.
        val tarjetas = seccion(1, 1, 0, 3, sabidas = setOf(1))
        val posts = ArmadorFeed.publicaciones(ordenar(tarjetas), PielFeed.CARRUSEL, totales(tarjetas))
        assertEquals(1, posts.size)
        assertEquals(2, posts.first().tarjetas.size)
        assertEquals(3, posts.first().totalSeccion)
    }

    @Test
    fun `en carrusel los repasos seguidos de una seccion van juntos`() {
        val tarjetas = seccion(1, 1, 0, 4, vistas = setOf(0, 1, 2, 3), proximo = ayer)
        val posts = ArmadorFeed.publicaciones(ordenar(tarjetas), PielFeed.CARRUSEL, totales(tarjetas))
        assertEquals(listOf(4), posts.map { it.tarjetas.size })
    }

    @Test
    fun `la clave de un carrusel cambia si cambian sus diapositivas`() {
        val tarjetas = seccion(1, 1, 0, 3)
        val antes = ArmadorFeed.publicaciones(ordenar(tarjetas), PielFeed.CARRUSEL, totales(tarjetas))
        val sinLaUltima = tarjetas.mapIndexed { i, t -> if (i == 2) t.copy(caja = 1, proximoRepaso = manana) else t }
        val despues = ArmadorFeed.publicaciones(ordenar(sinLaUltima), PielFeed.CARRUSEL, totales(tarjetas))
        assertEquals(antes.first().primera.id, despues.first().primera.id)
        assertTrue(antes.first().clave != despues.first().clave)
    }

    @Test
    fun `sin tarjetas el feed queda vacio`() {
        assertEquals(
            emptyList<PostFeed>(),
            ArmadorFeed.publicaciones(ordenar(emptyList()), PielFeed.CARRUSEL, emptyMap()),
        )
    }

    // ------------------------------------------------------------------ preguntas

    private var siguientePregunta = 1L

    private fun pregunta(
        tarjeta: TarjetaFeed?,
        tipo: TipoPregunta = TipoPregunta.DEFINICION,
        caja: Int = 0,
        proximo: Long? = null,
        vistasTarjeta: Int? = tarjeta?.vecesVista,
        materia: Long = tarjeta?.materiaId ?: 1,
    ) = PreguntaFeed(
        id = siguientePregunta++,
        tarjetaId = tarjeta?.id,
        documentoId = tarjeta?.documentoId ?: 1,
        tipo = tipo,
        pregunta = "¿${tipo.name} ${tarjeta?.texto}?",
        respuesta = null,
        caja = caja,
        proximoRepaso = proximo,
        textoTarjeta = tarjeta?.texto,
        vistasTarjeta = vistasTarjeta,
        pagina = tarjeta?.pagina,
        seccionId = tarjeta?.seccionId,
        ordenSeccion = tarjeta?.ordenSeccion,
        ordenTarjeta = tarjeta?.ordenTarjeta,
        tituloDocumento = "D",
        materiaId = materia,
        nombreMateria = "M",
        emoji = "📘",
        color = ColorMateria.INDIGO,
    )

    private fun pendientes(preguntas: List<PreguntaFeed>, filtro: FiltroFeed = FiltroFeed.Todas, conAutomaticas: Boolean = true) =
        ArmadorFeed.preguntasPendientes(preguntas, filtro, ahora, conAutomaticas)

    @Test
    fun `una automatica nueva solo sale si ya se vio su tarjeta`() {
        val vistas = seccion(1, 1, 0, 2, vistas = setOf(0, 1), proximo = manana)
        val nuevas = seccion(1, 1, 1, 1)
        val deVista = pregunta(vistas[0])
        val deNueva = pregunta(nuevas[0])
        val manual = pregunta(nuevas[0], TipoPregunta.MANUAL)
        assertEquals(listOf(deVista.id, manual.id), pendientes(listOf(deVista, deNueva, manual)).map { it.id })
    }

    @Test
    fun `primero las vencidas y despues las nuevas en orden de lectura y una por tarjeta`() {
        val t = seccion(1, 1, 0, 3, vistas = setOf(0, 1, 2), proximo = manana)
        val completar0 = pregunta(t[0], TipoPregunta.COMPLETAR)
        val definicion0 = pregunta(t[0], TipoPregunta.DEFINICION)
        val nueva2 = pregunta(t[2])
        val vencida1 = pregunta(t[1], caja = 2, proximo = ayer)
        val sabida = pregunta(t[2], caja = 3, proximo = manana)
        val orden = pendientes(listOf(nueva2, completar0, sabida, vencida1, definicion0))
        // De la tarjeta 0 sale la definición (antes que el completar); la sabida no sale.
        assertEquals(listOf(vencida1.id, definicion0.id, nueva2.id), orden.map { it.id })
    }

    @Test
    fun `sin automaticas quedan las manuales y el filtro deja las de esa materia`() {
        val t1 = seccion(1, 1, 0, 1, vistas = setOf(0), proximo = manana)
        val t2 = seccion(2, 2, 0, 1, vistas = setOf(0), proximo = manana)
        val auto = pregunta(t1[0])
        val manual = pregunta(t1[0], TipoPregunta.MANUAL)
        val otra = pregunta(t2[0], TipoPregunta.MANUAL)
        assertEquals(listOf(manual.id, otra.id), pendientes(listOf(auto, manual, otra), conAutomaticas = false).map { it.id })
        assertEquals(listOf(otra.id), pendientes(listOf(auto, manual, otra), FiltroFeed.DeMateria(2)).map { it.id })
        assertTrue(pendientes(listOf(auto, manual, otra), FiltroFeed.Guardadas).isEmpty())
    }

    @Test
    fun `una manual que quedo sin tarjeta sigue saliendo`() {
        val suelta = pregunta(null, TipoPregunta.MANUAL, vistasTarjeta = null)
        val otraSuelta = pregunta(null, TipoPregunta.MANUAL, vistasTarjeta = null)
        assertEquals(2, pendientes(listOf(suelta, otraSuelta)).size)
    }

    @Test
    fun `una pregunta cada cinco publicaciones y las que sobran al final`() {
        val tarjetas = seccion(1, 1, 0, 12)
        val posts = ArmadorFeed.publicaciones(ordenar(tarjetas), PielFeed.HILO, totales(tarjetas))
        val preguntas = (0 until 4).map { pregunta(null, TipoPregunta.MANUAL, vistasTarjeta = null) }
        val feed = ArmadorFeed.intercalar(posts, preguntas)
        val forma = feed.joinToString("") { if (it is PostPregunta) "?" else "t" }
        assertEquals("ttttt?ttttt?tt??", forma)
        assertEquals(feed.size, feed.map { it.clave }.toSet().size)
    }

    @Test
    fun `sin preguntas el feed son solo las publicaciones`() {
        val tarjetas = seccion(1, 1, 0, 7)
        val posts = ArmadorFeed.publicaciones(ordenar(tarjetas), PielFeed.HILO, totales(tarjetas))
        assertEquals(posts, ArmadorFeed.intercalar(posts, emptyList()))
    }

    @Test
    fun `repasar pronto la deja diez publicaciones mas abajo sin mover lo de arriba`() {
        val tarjetas = seccion(1, 1, 0, 15)
        val posts: List<PublicacionFeed> = ArmadorFeed.publicaciones(ordenar(tarjetas), PielFeed.HILO, totales(tarjetas))
        val copia = PostFeed("r1-1", listOf(tarjetas[2]), conTitulo = true, totalSeccion = 15)
        val nuevo = ArmadorFeed.reinsertar(posts, desde = 2, copia)
        assertEquals(posts.subList(0, 12), nuevo.subList(0, 12))
        assertEquals(12, nuevo.indexOf(copia))
        // Cerca del final, va al final.
        assertEquals(posts.size, ArmadorFeed.reinsertar(posts, desde = 13, copia).indexOf(copia))
        // Sin lugar conocido, cerca de arriba.
        assertEquals(9, ArmadorFeed.reinsertar(posts, desde = -1, copia).indexOf(copia))
    }

    @Test
    fun `una tarjeta pendiente es nueva o vencida`() {
        val t = seccion(1, 1, 0, 4, vistas = setOf(1), sabidas = setOf(2), proximo = ayer)
        assertTrue(t[0].nueva && t[0].pendiente(ahora))
        assertTrue(!t[1].nueva && t[1].pendiente(ahora))
        assertFalse(t[2].pendiente(ahora))
        assertTrue(t[2].sabida(ahora))
        assertFalse(t[1].sabida(ahora))
    }

    private companion object {
        const val DIA = 86_400_000L
    }
}
