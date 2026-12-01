package com.apuntescroll.feed

import kotlin.random.Random

/**
 * Arma el orden del feed (PLAN.md, sección 5).
 *
 * 1. **Nuevas** (nunca vistas ni marcadas), en orden de lectura: documento (en el orden en que se
 *    importaron; los de una misma importación, en el orden en que se eligieron), sección y
 *    tarjeta. Con varias materias se alterna de a una sección por materia, para que el feed no
 *    sea una sola materia seguida.
 * 2. **Repasos vencidos** (Leitner, dominio/Repaso.kt), el más atrasado primero.
 * 3. Se mezclan unas [NUEVAS_POR_TANDA] nuevas por cada [REPASOS_POR_TANDA] repasos, según lo que
 *    haya: las nuevas van de a tramos enteros (los de una sección, hasta
 *    [MAX_DIAPOSITIVAS]), así un carrusel no queda partido por la mitad; los repasos se reparten
 *    para mantener la proporción, y si se terminan las nuevas siguen todos los repasos.
 * 4. Las **sabidas** que todavía no vencen no aparecen, salvo en Guardadas y en el repaso libre.
 * 5. Cada [PUBLICACIONES_POR_PREGUNTA] publicaciones, una **pregunta** pendiente si hay
 *    ([preguntasPendientes], [intercalar]).
 *
 * El filtro de guardadas muestra todas las guardadas (sabidas o no) en orden de lectura, sin
 * preguntas.
 */
object ArmadorFeed {

    /** Máximo de diapositivas por publicación del Carrusel (como Instagram). */
    const val MAX_DIAPOSITIVAS = 10

    const val NUEVAS_POR_TANDA = 6
    const val REPASOS_POR_TANDA = 4
    const val PUBLICACIONES_POR_PREGUNTA = 5

    /** "Repasar pronto": la tarjeta reaparece unas tantas publicaciones más abajo. */
    const val DISTANCIA_REPASO = 10

    fun ordenar(tarjetas: List<TarjetaFeed>, filtro: FiltroFeed, ahora: Long): List<TarjetaFeed> {
        val candidatas = when (filtro) {
            FiltroFeed.Todas -> tarjetas
            is FiltroFeed.DeMateria -> tarjetas.filter { it.materiaId == filtro.materiaId }
            FiltroFeed.Guardadas -> return tarjetas.filter { it.guardada }.sortedWith(ORDEN_LECTURA)
        }
        val nuevas = candidatas.filter { it.nueva }
        val repasos = candidatas.filter { !it.nueva && it.pendiente(ahora) }.sortedWith(ORDEN_REPASO)
        return mezclar(tramos(alternarMaterias(nuevas)), repasos)
    }

    /**
     * Repaso libre (cuando ya no queda nada): las tarjetas ya vistas del filtro, al azar. Las
     * nuevas no entran (verlas acá las sacaría de su orden de lectura). [semilla] fija el orden
     * mientras dura el repaso.
     */
    fun repasoLibre(tarjetas: List<TarjetaFeed>, filtro: FiltroFeed, semilla: Long): List<TarjetaFeed> {
        val candidatas = when (filtro) {
            FiltroFeed.Todas, FiltroFeed.Guardadas -> tarjetas
            is FiltroFeed.DeMateria -> tarjetas.filter { it.materiaId == filtro.materiaId }
        }
        return candidatas.filter { !it.nueva }.sortedBy { it.id }.shuffled(Random(semilla))
    }

    /**
     * Las preguntas que van en el feed, en orden: primero las vencidas (la más atrasada primero),
     * después las nuevas en orden de lectura (la manual antes que las automáticas de la misma
     * tarjeta). Una nueva solo entra si ya se vio su tarjeta (preguntar sobre lo que ya se leyó),
     * salvo las manuales. Va una sola por tarjeta en cada armado, así la definición y su
     * "completar" no salen juntas. [tambien]: las que se respondieron en esta sesión (para la meta
     * del pase siguen contando aunque ya no estén pendientes).
     */
    fun preguntasPendientes(
        preguntas: List<PreguntaFeed>,
        filtro: FiltroFeed,
        ahora: Long,
        conAutomaticas: Boolean,
        tambien: Set<Long> = emptySet(),
    ): List<PreguntaFeed> {
        val candidatas = preguntas.filter { p ->
            enFiltro(p, filtro) && (conAutomaticas || p.manual) &&
                (p.id in tambien || (p.pendiente(ahora) && (!p.nueva || p.manual || (p.vistasTarjeta ?: 1) > 0)))
        }
        val (nuevas, vencidas) = candidatas.partition { it.nueva && it.id !in tambien }
        val orden = vencidas.sortedWith(compareBy<PreguntaFeed> { it.proximoRepaso ?: 0L }.then(ORDEN_PREGUNTAS)) +
            nuevas.sortedWith(ORDEN_PREGUNTAS)
        return unaPorTarjeta(orden)
    }

    /** Repaso libre: las preguntas del filtro al azar (sin las nuevas de tarjetas que no se vieron). */
    fun preguntasRepasoLibre(preguntas: List<PreguntaFeed>, filtro: FiltroFeed, conAutomaticas: Boolean, semilla: Long): List<PreguntaFeed> =
        unaPorTarjeta(
            preguntas.filter { p ->
                enFiltro(p, filtro) && (conAutomaticas || p.manual) && (!p.nueva || p.manual || (p.vistasTarjeta ?: 1) > 0)
            }.sortedBy { it.id }.shuffled(Random(semilla)),
        )

    /**
     * Una pregunta después de cada [cada] publicaciones de tarjetas. Las que sobran van al final
     * (si no quedan tarjetas, el feed sigue con preguntas).
     */
    fun intercalar(posts: List<PostFeed>, preguntas: List<PreguntaFeed>, cada: Int = PUBLICACIONES_POR_PREGUNTA): List<PublicacionFeed> {
        val resultado = ArrayList<PublicacionFeed>(posts.size + preguntas.size)
        var q = 0
        posts.forEachIndexed { i, post ->
            resultado += post
            if ((i + 1) % cada == 0 && q < preguntas.size) resultado += PostPregunta(preguntas[q++])
        }
        while (q < preguntas.size) resultado += PostPregunta(preguntas[q++])
        return resultado
    }

    /**
     * "Repasar pronto": [copia] entra [DISTANCIA_REPASO] publicaciones más abajo de [desde] (o al
     * final, si no hay tantas). Lo que está arriba no se mueve.
     */
    fun reinsertar(publicaciones: List<PublicacionFeed>, desde: Int, copia: PublicacionFeed): List<PublicacionFeed> {
        val lugar = (desde.coerceAtLeast(-1) + DISTANCIA_REPASO).coerceIn(0, publicaciones.size)
        return publicaciones.toMutableList().apply { add(lugar, copia) }
    }

    /**
     * Lo que queda por estudiar para la meta del pase (F3): tarjetas pendientes (nuevas o vencidas)
     * y [preguntas] (ya elegidas con [preguntasPendientes]), sin las de [excluir] (las que ya están
     * en el progreso; las preguntas, con [PreguntaFeed.clavePase]). Las tarjetas que estaban
     * pendientes cuando se tocaron en esta sesión ([tocadas]) siguen contando aunque ya no lo
     * estén: si no, verlas sin leerlas o marcar "Lo sé" sin leer bajaría la meta.
     */
    fun disponibles(
        tarjetas: List<TarjetaFeed>,
        preguntas: List<PreguntaFeed>,
        tocadas: Set<Long>,
        excluir: Set<Long>,
        ahora: Long,
    ): Int =
        tarjetas.count { (it.pendiente(ahora) || it.id in tocadas) && it.id !in excluir } +
            preguntas.count { it.clavePase !in excluir }

    /**
     * Agrupa el orden en publicaciones según la piel. [totalPorSeccion] es la cantidad de tarjetas
     * de cada sección completa (con las que ya se saben), para el "3/12" que abre el hilo.
     */
    fun publicaciones(orden: List<TarjetaFeed>, piel: PielFeed, totalPorSeccion: Map<Long, Int>): List<PostFeed> {
        // Posición (desde 1) de cada tarjeta entre las de su sección que están en el feed, en orden
        // de lectura: decide qué tarjetas van juntas en un carrusel.
        val posicion = HashMap<Long, Int>()
        orden.sortedWith(ORDEN_LECTURA).groupBy { it.seccionId }.values.forEach { lista ->
            lista.forEachIndexed { i, t -> posicion[t.id] = i + 1 }
        }
        // El título de la sección va donde el feed entra en ella (la tarjeta anterior es de otra).
        val entraEnSeccion = HashSet<Long>()
        orden.forEachIndexed { i, t -> if (i == 0 || orden[i - 1].seccionId != t.seccionId) entraEnSeccion += t.id }

        return when (piel) {
            PielFeed.HILO -> orden.map { t ->
                PostFeed(
                    clave = "t${t.id}",
                    tarjetas = listOf(t),
                    conTitulo = t.id in entraEnSeccion,
                    totalSeccion = totalSeccion(t, totalPorSeccion),
                )
            }
            PielFeed.CARRUSEL -> {
                val posts = mutableListOf<PostFeed>()
                var actual = mutableListOf<TarjetaFeed>()
                fun cerrar() {
                    if (actual.isEmpty()) return
                    val primera = actual.first()
                    posts += PostFeed(
                        // La clave cambia si cambian las diapositivas: así el carrusel no conserva
                        // una página que ya no existe (ver PielCarrusel).
                        clave = "c${primera.id}-${actual.size}-${actual.last().id}",
                        tarjetas = actual,
                        conTitulo = primera.id in entraEnSeccion,
                        totalSeccion = totalSeccion(primera, totalPorSeccion),
                    )
                    actual = mutableListOf()
                }
                for (t in orden) {
                    val anterior = actual.lastOrNull()
                    val sigue = anterior != null && anterior.seccionId == t.seccionId &&
                        posicion.getValue(t.id) == posicion.getValue(anterior.id) + 1
                    if (!sigue || actual.size == MAX_DIAPOSITIVAS) cerrar()
                    actual += t
                }
                cerrar()
                posts
            }
        }
    }

    fun totalSeccion(t: TarjetaFeed, totalPorSeccion: Map<Long, Int>): Int = maxOf(totalPorSeccion[t.seccionId] ?: 0, t.ordenTarjeta + 1)

    /**
     * Junta nuevas y repasos: tramos enteros de nuevas hasta llegar a [NUEVAS_POR_TANDA] (o más,
     * si el último tramo se pasa), y después los repasos que tocan para mantener la proporción
     * (la cuenta se arrastra de una tanda a la otra).
     */
    private fun mezclar(tramos: List<List<TarjetaFeed>>, repasos: List<TarjetaFeed>): List<TarjetaFeed> {
        val resultado = ArrayList<TarjetaFeed>(tramos.sumOf { it.size } + repasos.size)
        var i = 0
        var r = 0
        // En sextos de repaso: cada nueva suma REPASOS_POR_TANDA y cada repaso resta NUEVAS_POR_TANDA.
        var cuota = 0
        while (i < tramos.size) {
            var tomadas = 0
            while (i < tramos.size && tomadas < NUEVAS_POR_TANDA) {
                resultado += tramos[i]
                tomadas += tramos[i].size
                i++
            }
            cuota += tomadas * REPASOS_POR_TANDA
            while (cuota >= NUEVAS_POR_TANDA && r < repasos.size) {
                resultado += repasos[r++]
                cuota -= NUEVAS_POR_TANDA
            }
        }
        while (r < repasos.size) resultado += repasos[r++]
        return resultado
    }

    /** Corta las nuevas (ya en orden) en tramos: tarjetas seguidas de una sección, hasta [MAX_DIAPOSITIVAS]. */
    private fun tramos(nuevas: List<TarjetaFeed>): List<List<TarjetaFeed>> {
        val resultado = mutableListOf<List<TarjetaFeed>>()
        var actual = mutableListOf<TarjetaFeed>()
        for (t in nuevas) {
            if (actual.isNotEmpty() && (actual.last().seccionId != t.seccionId || actual.size == MAX_DIAPOSITIVAS)) {
                resultado += actual
                actual = mutableListOf()
            }
            actual += t
        }
        if (actual.isNotEmpty()) resultado += actual
        return resultado
    }

    /**
     * Intercala materias de a una sección: toma la próxima sección (completa, en orden) de cada
     * materia por turnos. Las materias se recorren en el orden en que aparece su primer documento.
     */
    private fun alternarMaterias(nuevas: List<TarjetaFeed>): List<TarjetaFeed> {
        val porMateria = nuevas.sortedWith(ORDEN_LECTURA)
            .groupBy { it.materiaId }
            .mapValues { (_, lista) -> ArrayDeque(lista.groupBy { it.seccionId }.values.toList()) }
        if (porMateria.size <= 1) return porMateria.values.flatMap { cola -> cola.flatten() }

        val resultado = ArrayList<TarjetaFeed>(nuevas.size)
        val colas = porMateria.values.toMutableList()
        while (colas.isNotEmpty()) {
            val iterador = colas.iterator()
            while (iterador.hasNext()) {
                val cola = iterador.next()
                resultado += cola.removeFirst()
                if (cola.isEmpty()) iterador.remove()
            }
        }
        return resultado
    }

    private fun enFiltro(p: PreguntaFeed, filtro: FiltroFeed): Boolean = when (filtro) {
        FiltroFeed.Todas -> true
        is FiltroFeed.DeMateria -> p.materiaId == filtro.materiaId
        FiltroFeed.Guardadas -> false
    }

    /** Deja la primera de cada tarjeta (las que quedaron sin tarjeta pasan todas). */
    private fun unaPorTarjeta(preguntas: List<PreguntaFeed>): List<PreguntaFeed> {
        val vistas = HashSet<Long>()
        return preguntas.filter { p -> p.tarjetaId == null || vistas.add(p.tarjetaId) }
    }

    /**
     * Orden de lectura. Los ids de documento crecen en el orden de importación (y, dentro de una
     * importación, en el orden en que se eligieron los PDFs).
     */
    private val ORDEN_LECTURA: Comparator<TarjetaFeed> =
        compareBy<TarjetaFeed>({ it.documentoId }, { it.ordenSeccion }, { it.ordenTarjeta })

    /**
     * Repasos: el más atrasado primero. Las que vencieron el mismo día suelen haberse visto
     * seguidas, así que quedan casi en orden de lectura (y forman carruseles). Las vistas en F2 sin
     * marcar no tienen próximo repaso: van por la última vez que se vieron.
     */
    private val ORDEN_REPASO: Comparator<TarjetaFeed> =
        compareBy<TarjetaFeed>({ it.proximoRepaso ?: it.ultimaVista ?: 0L }, { it.ultimaVista ?: 0L }).then(ORDEN_LECTURA)

    private val ORDEN_PREGUNTAS: Comparator<PreguntaFeed> = compareBy(
        { it.documentoId },
        { it.ordenSeccion ?: Int.MAX_VALUE },
        { it.ordenTarjeta ?: Int.MAX_VALUE },
        { it.tipo.ordinal },
        { it.id },
    )
}
