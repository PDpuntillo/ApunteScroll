package com.apuntescroll.dominio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeneradorPreguntasTest {

    private fun preguntas(texto: String) = GeneradorPreguntas.generar(1, texto)

    private fun definiciones(texto: String) = preguntas(texto).filter { it.tipo == TipoPregunta.DEFINICION }.map { it.pregunta }

    private fun completar(texto: String) = preguntas(texto).filter { it.tipo == TipoPregunta.COMPLETAR }.map { it.pregunta to it.respuesta }

    /** Todas las preguntas que salen de un apunte de ejemplo, armado en tarjetas como en la app. */
    private fun deApunte(paginas: List<PaginaExtraida>): List<PreguntaGenerada> =
        Comprobaciones.todasLasTarjetas(ArmadorTarjetas.armar(paginas)).mapIndexed { i, t -> i.toLong() to t.texto }
            .let { GeneradorPreguntas.generar(it) }

    // ------------------------------------------------------------------ los apuntes de ejemplo

    @Test
    fun `en los apuntes de ejemplo salen justo las definiciones que hay`() {
        val todas = listOf(
            EjemplosApuntes.ECONOMIA,
            EjemplosApuntes.OCR_COSTOS,
            EjemplosApuntes.HISTORIA_SIN_TITULOS,
            EjemplosApuntes.PORTADA_E_INDICE,
            EjemplosApuntes.EJERCICIOS,
            EjemplosApuntes.DERECHO,
        ).flatMap { deApunte(it) }
        assertEquals(
            listOf(
                "¿Qué son los costos de produccion?",
                "Los _____ son los gastos en que incurre una empresa para producir bienes y servicios.",
                "¿Qué es el costo marginal?",
                "El _____ es el aumento del costo total al producir una unidad adicional.",
                "¿Qué es un mercado?",
                "Un _____ es un conjunto de compradores y vendedores de un bien o de un servicio.",
            ),
            todas.map { it.pregunta },
        )
        assertEquals(listOf("costos de produccion", "costo marginal", "mercado"), todas.filter { it.tipo == TipoPregunta.COMPLETAR }.map { it.respuesta })
        assertEquals(
            "El costo marginal es el aumento del costo total al producir una unidad adicional.",
            todas.first { it.pregunta == "¿Qué es el costo marginal?" }.respuesta,
        )
    }

    @Test
    fun `en apuntes generados al azar no se rompe y todo lo que sale tiene forma de pregunta`() {
        for (semilla in 1..40) {
            val doc = DocumentoGenerado(semilla)
            for (p in deApunte(doc.paginas)) {
                assertTrue(p.pregunta, p.respuesta.isNotBlank())
                when (p.tipo) {
                    TipoPregunta.DEFINICION -> assertTrue(p.pregunta, p.pregunta.startsWith("¿") && p.pregunta.endsWith("?"))
                    TipoPregunta.COMPLETAR -> {
                        assertTrue(p.pregunta, GeneradorPreguntas.HUECO in p.pregunta)
                        assertTrue(p.respuesta, p.respuesta.split(' ').size <= GeneradorPreguntas.MAX_PALABRAS_TERMINO)
                    }
                    TipoPregunta.MANUAL -> error("El generador no hace manuales")
                }
            }
        }
    }

    @Test
    fun `siempre da lo mismo para el mismo texto`() {
        val texto = "El costo marginal es el aumento del costo total al producir una unidad adicional."
        assertEquals(preguntas(texto), preguntas(texto))
    }

    // ------------------------------------------------------------------ patrones

    @Test
    fun `x es y da que es x y el completar con el articulo a la vista`() {
        val texto = "La inflación es el aumento sostenido y generalizado de los precios de una economía."
        assertEquals(listOf("¿Qué es la inflación?"), definiciones(texto))
        assertEquals(
            listOf("La _____ es el aumento sostenido y generalizado de los precios de una economía." to "inflación"),
            completar(texto),
        )
    }

    @Test
    fun `x son y en plural`() {
        val texto = "Los bienes públicos son aquellos que no se pueden excluir del consumo de nadie."
        assertEquals(listOf("¿Qué son los bienes públicos?"), definiciones(texto))
    }

    @Test
    fun `un termino de varias palabras con preposiciones`() {
        val texto = "El costo de oportunidad es el valor de la mejor alternativa a la que se renuncia."
        assertEquals(listOf("¿Qué es el costo de oportunidad?"), definiciones(texto))
    }

    @Test
    fun `se denomina y se llama x a`() {
        assertEquals(
            listOf("¿A qué se denomina costo fijo?"),
            definiciones("Se denomina costo fijo a aquel que no varía con la cantidad producida."),
        )
        assertEquals(
            listOf("Se denomina _____ a aquel que no varía con la cantidad producida." to "costo fijo"),
            completar("Se denomina costo fijo a aquel que no varía con la cantidad producida."),
        )
        assertEquals(listOf("¿A qué se llama oferta?"), definiciones("Se llama oferta al conjunto de bienes que los productores quieren vender."))
        assertEquals(
            listOf("¿A qué se define como costo hundido?"),
            definiciones("Se define como costo hundido a aquel que ya se pagó y no se puede recuperar."),
        )
        assertEquals(
            listOf("¿A qué se le llama demanda derivada?"),
            definiciones("Se le llama demanda derivada a la que depende de la demanda de otro bien."),
        )
    }

    @Test
    fun `x se define como y`() {
        val texto = "La elasticidad se define como el cociente entre dos variaciones porcentuales."
        assertEquals(listOf("¿Cómo se define la elasticidad?"), definiciones(texto))
        assertEquals(listOf("La _____ se define como el cociente entre dos variaciones porcentuales." to "elasticidad"), completar(texto))
    }

    @Test
    fun `x consiste en y`() {
        val texto = "La práctica de recuperación consiste en intentar recordar antes de volver a mirar."
        assertEquals(listOf("¿En qué consiste la práctica de recuperación?"), definiciones(texto))
        assertEquals(
            listOf("La _____ consiste en intentar recordar antes de volver a mirar." to "práctica de recuperación"),
            completar(texto),
        )
    }

    @Test
    fun `glosario al comienzo de un renglon, tambien con vineta`() {
        assertEquals(
            listOf("¿Qué significa «Elasticidad»?"),
            definiciones("Elasticidad: grado de respuesta de una variable ante el cambio de otra."),
        )
        assertEquals(
            listOf("_____: grado de respuesta de una variable ante el cambio de otra." to "Elasticidad"),
            completar("Elasticidad: grado de respuesta de una variable ante el cambio de otra."),
        )
        assertEquals(
            listOf("¿Qué significa «Costos fijos»?", "¿Qué significa «PBI»?"),
            definiciones("Términos clave\n• Costos fijos: los que no cambian con la producción.\n- PBI: valor de los bienes y servicios finales producidos."),
        )
    }

    @Test
    fun `la respuesta de la definicion es la oracion entera y no toda la tarjeta`() {
        val texto = "Repasemos. El ahorro es la parte del ingreso que no se consume. Después vemos la inversión."
        val definicion = preguntas(texto).single { it.tipo == TipoPregunta.DEFINICION }
        assertEquals("El ahorro es la parte del ingreso que no se consume.", definicion.respuesta)
    }

    @Test
    fun `como mucho dos definiciones por tarjeta`() {
        val texto = "El ahorro es la parte del ingreso que no se consume. La inversión es el gasto en bienes de capital nuevos. " +
            "El consumo es el gasto de las familias en bienes y servicios."
        assertEquals(listOf("¿Qué es el ahorro?", "¿Qué es la inversión?"), definiciones(texto))
        assertEquals(4, preguntas(texto).size)
    }

    // ------------------------------------------------------------------ falsos positivos

    @Test
    fun `no salen preguntas de frases que no son definiciones`() {
        val noDefiniciones = listOf(
            // "es" en medio de otra cosa, o con lo que sigue que no es un determinante.
            "Este resultado es clave para entender las decisiones de las empresas.",
            "La elasticidad no es constante a lo largo de una recta.",
            "Cuando la elasticidad es mayor que 1, el gasto total baja.",
            "El gasto total de los consumidores es igual al precio por la cantidad.",
            "La elasticidad es importante para fijar los precios de una empresa.",
            "Si es positiva, los bienes son sustitutos del bien original.",
            "Por ejemplo, la elasticidad es de 0.5 en valor absoluto.",
            "Es decir, la demanda es inelástica en todo ese tramo de la curva.",
            "El esfuerzo de recordar es justamente lo que ayuda a fijar lo que estudiaste.",
            "Una forma simple de organizar los repasos es usar cajas de cartón.",
            "donde P es el precio de mercado y Q la cantidad demandada.",
            "Esta es la parte más importante de toda la unidad.",
            // Sujetos que delatan otra estructura, genéricos o demasiado largos.
            "La empresa que produce más bienes es la que tiene menores costos.",
            "El resultado es el valor que se obtiene al final del ejercicio.",
            "La principal causa es la emisión de dinero por parte del Estado.",
            "Los costos fijos, en cambio, son los que no dependen de la producción.",
            "El art. 14 es la norma que reconoce los derechos de los habitantes.",
            "La cantidad total de bienes y servicios finales producidos en un país es el PBI de ese país.",
            "La demanda es el.",
            // Preguntas, exclamaciones y oraciones cortadas.
            "¿Qué es la elasticidad precio de la demanda?",
            "¡La inflación es un problema de todos los argentinos!",
            "El costo marginal es el aumento del costo total al producir una unidad",
            // "Se denomina" con un término que no lo es.
            "Se denomina a esto que no sirve a la gente que pasa por acá.",
        )
        for (texto in noDefiniciones) assertEquals(texto, emptyList<String>(), preguntas(texto).map { it.pregunta })
    }

    @Test
    fun `no salen preguntas de rotulos ni encabezados con dos puntos`() {
        val rotulos = listOf(
            "UNIDAD 3: ELASTICIDAD",
            "ECONOMÍA POLÍTICA: la ciencia que estudia la producción y la distribución.",
            "Para pensar: ¿qué pasa con el gasto si el precio sube un 20 %?",
            "Nota: esto se ve con más detalle en la unidad siguiente.",
            "Ejemplos de costos variables:",
            "Ejemplo: una empresa que fabrica zapatos y alquila un local.",
            "La existencia de bienes sustitutos cercanos: cuantos más sustitutos tenga un bien, más elástica será su demanda.",
            "Fuente: INDEC, encuesta permanente de hogares de 2023.",
            "Mankiw, N. G. (2012). Principios de economía. México: Cengage.",
            "Horario: de 18 a 22 en el aula magna de la facultad.",
            "Unidad 3: la elasticidad y sus distintas formas de medirla.",
            "ApunteScroll usa esa idea: cuando marcás una tarjeta, tarda más en volver.",
            "Hay tres modos: ganar un pase, un recordatorio o reemplazar la red.",
            "Paso 1: identificar las variables del problema que se plantea.",
            "Ricardo dijo: hay que estudiar todos los días para aprobar el final.",
            "Keynes sostiene: la demanda agregada determina el nivel de empleo.",
        )
        for (texto in rotulos) assertEquals(texto, emptyList<String>(), preguntas(texto).map { it.pregunta })
    }

    @Test
    fun `una formula como definicion de glosario si sale`() {
        assertEquals(listOf("¿Qué significa «Costo marginal»?"), definiciones("Costo marginal: CMg = ΔCT / ΔQ"))
    }

    @Test
    fun `no salen preguntas de anotaciones ni instrucciones con dos puntos`() {
        // Casos reales de los apuntes de la S23 (Ratios y Derecho Privado).
        val anotaciones = listOf(
            "Fijá el tamaño: lo que arriesgás por ejercicio = intereses de la caución del capital.",
            "Cargar el cierre: relación de cada par seguido, costo del bull y del ratio.",
            "Mapear el perfil: ~0 debajo de A, máximo en B, equilibrio arriba.",
            "Tamaño: 200 lotes comprados contra 100 vendidos con todos los gastos.",
            "Intradía: \"armo, desarmo y me voy a mi casa\" en todos los cursos.",
            "Bulls: al 70-75% del ancho, o antes con +30% de ganancia.",
            "Síntesis operativa: qué estructura elegir, pasos concretos y checklist previo.",
            "Consiste en: 1' Registrar todas las operaciones de la empresa en orden.",
            "Resultado: precio promedio de la comprada 265 y el invertido pasa a costar menos.",
            "Código: y se Como ya adelantamos hay algunas concordancias y contradicciones.",
        )
        for (texto in anotaciones) assertEquals(texto, emptyList<String>(), preguntas(texto).map { it.pregunta })
    }

    @Test
    fun `no salen preguntas de sujetos que remiten a algo dicho antes`() {
        val anaforas = listOf(
            "Los antes enumerados son los únicos derechos reales que existen en el código.",
            "El ültimo aspecto es el que se tuvo en cuenta sobre los anteriores.",
            "Los citados son los requisitos que pide la ley para la validez del acto.",
        )
        for (texto in anaforas) assertEquals(texto, emptyList<String>(), preguntas(texto).map { it.pregunta })
    }

    @Test
    fun `un glosario de derecho con la definicion en mayuscula sigue saliendo`() {
        // Casos reales del libro de Derecho Privado (una tarjeta cada uno).
        val casos = mapOf(
            "Mora: Retardo injustificado e imputable al deudor en el cumplimiento de una prestación." to "Mora",
            "Beneficio de inventario: Principio que limita la responsabilidad del heredero a los bienes recibidos." to
                "Beneficio de inventario",
            "Derecho real: Es el que crea entre las personas y las cosas una relación directa." to "Derecho real",
        )
        for ((texto, termino) in casos) assertEquals(texto, listOf("¿Qué significa «$termino»?"), definiciones(texto))
    }

    @Test
    fun `un glosario con la definicion en el renglon siguiente no cuenta`() {
        assertTrue(preguntas("Elasticidad:\ngrado de respuesta de una variable ante el cambio de otra.").isEmpty())
    }
}
