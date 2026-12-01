package com.apuntescroll.dominio

import java.text.Normalizer

/** De dónde sale una pregunta del feed (PLAN.md, sección 6). */
enum class TipoPregunta {
    /** La escribió el usuario con 💬 desde una tarjeta. */
    MANUAL,

    /** Automática: "¿Qué es X?" a partir de una definición del texto. */
    DEFINICION,

    /** Automática: la misma definición con el término tapado ("El _____ es…"). */
    COMPLETAR,
}

/** Una pregunta automática sacada del texto de una tarjeta. */
data class PreguntaGenerada(val tarjetaId: Long, val tipo: TipoPregunta, val pregunta: String, val respuesta: String)

/** Una definición encontrada en el texto: el término, las dos preguntas y la oración entera. */
internal data class Definicion(val termino: String, val pregunta: String, val completar: String, val oracion: String)

/**
 * Preguntas automáticas, sin IA (PLAN.md, sección 6). Busca definiciones en el texto de cada
 * tarjeta y arma dos preguntas por definición: [TipoPregunta.DEFINICION] (la respuesta es la
 * oración entera) y [TipoPregunta.COMPLETAR] (la oración con el término tapado; la respuesta es
 * el término). Kotlin puro y determinista.
 *
 * Patrones, de a una oración (o renglón, en el último caso):
 * - "Se denomina / llama / define como / conoce como X a …" → "¿A qué se denomina X?".
 * - "El X se define como …" → "¿Cómo se define el X?".
 * - "El X consiste en …" → "¿En qué consiste el X?".
 * - "El X es / Los X son el / un / lo … (4 palabras o más)" → "¿Qué es el X?".
 * - "X: …" al comienzo de un renglón (un glosario) → "¿Qué significa «X»?". Para un término
 *   suelto no hay artículo seguro ("¿Qué es elasticidad?" / "¿Qué son costos fijos?"): por eso
 *   se pregunta qué significa.
 *
 * Contra los falsos positivos ("es" en medio de otra cosa, encabezados, rótulos, frases largas):
 * el término va al principio de la oración, empieza con artículo (salvo en el glosario y en
 * "se denomina"), tiene hasta [MAX_PALABRAS_TERMINO] palabras, sin puntuación, sin palabras que
 * delatan otra estructura (que, no, cuando, demostrativos, verbos comunes) y sin ser una palabra
 * genérica ("El resultado", "La idea"); lo que sigue a "es" tiene que empezar con un determinante
 * ("es el…", "es un…", "es lo que…"), así "es importante", "es mayor que" o "es igual a" no cuentan;
 * se descartan las preguntas, las exclamaciones, las oraciones cortadas o de más de
 * [MAX_CARACTERES] caracteres, y en el glosario los rótulos ("Nota:", "Para pensar:", "Ejemplos
 * de…:" sin nada después), las citas ("Keynes sostiene:"), lo escrito en mayúsculas salvo una sigla
 * corta ("UNIDAD TRES:") y lo que lleva números. Un nombre propio solo ("Ricardo: …") pasa: sin IA no
 * se distingue de un término.
 *
 * Si cambia lo que genera, subir [VERSION]: al abrir la app se regeneran las automáticas de todos
 * los PDFs, conservando el repaso de las que no cambiaron y sin revivir las que se borraron
 * (ProcesadorDocumentos.actualizarPreguntas).
 */
object GeneradorPreguntas {

    /**
     * 3: filtros contra anotaciones e instrucciones con dos puntos ("Fijá el tamaño: …",
     * "Resultado: …", "Código: y se…") y contra sujetos que remiten a algo anterior.
     */
    const val VERSION = 3
    const val HUECO = "_____"
    const val MAX_PALABRAS_TERMINO = 6
    const val MAX_DEFINICIONES_POR_TARJETA = 2
    const val MAX_CARACTERES = 320

    private const val MAX_CARACTERES_TERMINO = 60
    private const val MAX_PALABRAS_GLOSARIO = 5
    private const val MAX_LETRAS_SIGLA = 6
    private const val MIN_PALABRAS_PREDICADO = 4
    private const val MIN_PALABRAS_DEFINICION = 3
    private const val MIN_CARACTERES_ORACION = 20

    fun generar(tarjetaId: Long, texto: String): List<PreguntaGenerada> =
        definiciones(texto).take(MAX_DEFINICIONES_POR_TARJETA).flatMap { d ->
            listOf(
                PreguntaGenerada(tarjetaId, TipoPregunta.DEFINICION, d.pregunta, d.oracion),
                PreguntaGenerada(tarjetaId, TipoPregunta.COMPLETAR, d.completar, d.termino),
            )
        }

    /** [tarjetas]: id y texto de cada tarjeta. */
    fun generar(tarjetas: List<Pair<Long, String>>): List<PreguntaGenerada> =
        tarjetas.flatMap { (id, texto) -> generar(id, texto) }

    internal fun definiciones(texto: String): List<Definicion> {
        val resultado = mutableListOf<Definicion>()
        for (renglon in texto.lines()) {
            val linea = VINETA.replaceFirst(renglon.trim(), "").trim()
            if (linea.isEmpty()) continue
            val glosario = glosario(linea)
            if (glosario != null) {
                resultado += glosario
                continue
            }
            for (oracion in DivisorOraciones.dividir(linea)) {
                definicionEn(oracion.trim())?.let { resultado += it }
            }
        }
        return resultado.distinctBy { it.pregunta }
    }

    // ------------------------------------------------------------------ glosario ("X: …")

    private fun glosario(linea: String): Definicion? {
        if (linea.length > MAX_CARACTERES) return null
        val m = GLOSARIO.matchEntire(linea) ?: return null
        val termino = m.groupValues[1].trim()
        val definicion = m.groupValues[2].trim()
        if (!esTerminoDeGlosario(termino)) return null
        if (palabras(definicion).size < MIN_PALABRAS_DEFINICION) return null
        if (definicion.any { it in "?¿" }) return null
        // Lo que sigue a los dos puntos tiene que arrancar como una definición: con una letra y no
        // con una preposición o una pregunta ("Tamaño: 200 lotes…", "Intradía: \"armo…\"",
        // "Bulls: al 70 %…", "Síntesis: qué estructura…" son anotaciones, no un glosario).
        if (!definicion.first().isLetter()) return null
        if (sinTildes(palabras(definicion).first()) in NO_EMPIEZAN_DEFINICION) return null
        return Definicion(
            termino = termino,
            pregunta = "¿Qué significa «$termino»?",
            completar = "$HUECO: $definicion",
            oracion = linea,
        )
    }

    private fun esTerminoDeGlosario(termino: String): Boolean {
        val lista = palabras(termino)
        if (lista.size !in 1..MAX_PALABRAS_GLOSARIO || termino.length > MAX_CARACTERES_TERMINO) return false
        if (!termino.first().isUpperCase()) return false
        if (termino.any { !it.isLetter() && it != ' ' && it != '-' }) return false
        val primera = lista.first().lowercase()
        if (primera in ARTICULOS || primera in ROTULOS) return false
        // Una palabra genérica sola ("Resultado: …", "Idea: …") rotula una anotación.
        if (lista.size == 1 && primera in GENERICAS) return false
        if (lista.any { it.lowercase() in PROHIBIDAS || it.lowercase() in VERBOS_DE_CITA }) return false
        // "Fijá el tamaño:", "Cargar el cierre:": un verbo con su objeto, una instrucción. En un
        // término la segunda palabra no es un artículo ("Derecho real", "Beneficio de inventario").
        if (lista.size > 1 && lista[1].lowercase() in ARTICULOS) return false
        // "Consiste en:", "Se aplica a:": termina en una palabra que pide continuación.
        if (lista.last().lowercase() in NO_TERMINAN_TERMINO) return false
        // En mayúsculas: solo una sigla corta ("ADN", "PBI"); si no, es un encabezado.
        val letras = termino.filter { it.isLetter() }
        if (letras.all { it.isUpperCase() } && (lista.size > 1 || letras.length > MAX_LETRAS_SIGLA)) return false
        return true
    }

    // ------------------------------------------------------------------ oraciones

    private fun definicionEn(oracion: String): Definicion? {
        if (oracion.length !in MIN_CARACTERES_ORACION..MAX_CARACTERES) return null
        if (!oracion.first().isUpperCase()) return null
        if (oracion.any { it in "?¿!¡" }) return null
        // Una oración cortada (la primera parte de una oración larga) no sirve.
        if (!FIN_DE_ORACION.containsMatchIn(oracion)) return null
        return seDenomina(oracion) ?: seDefineComo(oracion) ?: consisteEn(oracion) ?: esOSon(oracion)
    }

    /** "Se denomina costo fijo a aquel que…" → "¿A qué se denomina costo fijo?". */
    private fun seDenomina(oracion: String): Definicion? {
        val m = SE_DENOMINA.matchEntire(oracion) ?: return null
        val (pronombre, verbo, como, termino, _, resto) = m.destructured
        if (!esTerminoSuelto(termino)) return null
        if (palabras(resto).size < MIN_PALABRAS_DEFINICION) return null
        val forma = "se $pronombre$verbo$como"
        return Definicion(
            termino = termino,
            pregunta = "¿A qué $forma $termino?",
            completar = oracion.replaceFirst(" $termino ", " $HUECO "),
            oracion = oracion,
        )
    }

    /** "La elasticidad se define como el cociente…" → "¿Cómo se define la elasticidad?". */
    private fun seDefineComo(oracion: String): Definicion? {
        val m = SE_DEFINE_COMO.matchEntire(oracion) ?: return null
        val (sujeto, verbo, resto) = m.destructured
        val (articulo, nucleo) = partirSujeto(sujeto) ?: return null
        if (palabras(resto).size < MIN_PALABRAS_DEFINICION) return null
        return Definicion(
            termino = nucleo,
            pregunta = "¿Cómo se $verbo ${articulo.lowercase()} $nucleo?",
            completar = "$articulo $HUECO se $verbo como $resto",
            oracion = oracion,
        )
    }

    /** "La práctica de recuperación consiste en…" → "¿En qué consiste la práctica de recuperación?". */
    private fun consisteEn(oracion: String): Definicion? {
        val m = CONSISTE_EN.matchEntire(oracion) ?: return null
        val (sujeto, verbo, resto) = m.destructured
        val (articulo, nucleo) = partirSujeto(sujeto) ?: return null
        if (palabras(resto).size < MIN_PALABRAS_DEFINICION) return null
        return Definicion(
            termino = nucleo,
            pregunta = "¿En qué $verbo ${articulo.lowercase()} $nucleo?",
            completar = "$articulo $HUECO $verbo en $resto",
            oracion = oracion,
        )
    }

    /** "El costo marginal es el aumento…" → "¿Qué es el costo marginal?". */
    private fun esOSon(oracion: String): Definicion? {
        val m = ES_O_SON.matchEntire(oracion) ?: return null
        val (sujeto, verbo, predicado) = m.destructured
        val (articulo, nucleo) = partirSujeto(sujeto) ?: return null
        val enPredicado = palabras(predicado)
        if (enPredicado.size < MIN_PALABRAS_PREDICADO) return null
        if (enPredicado.first().lowercase() !in DETERMINANTES) return null
        return Definicion(
            termino = nucleo,
            pregunta = "¿Qué $verbo ${articulo.lowercase()} $nucleo?",
            completar = "$articulo $HUECO $verbo $predicado",
            oracion = oracion,
        )
    }

    /**
     * El sujeto de una definición: artículo + hasta [MAX_PALABRAS_TERMINO] palabras, sin
     * puntuación ni palabras que delaten otra estructura. Devuelve (artículo, término) o null.
     */
    private fun partirSujeto(sujeto: String): Pair<String, String>? {
        if (sujeto.length > MAX_CARACTERES_TERMINO || sujeto.any { it in PUNTUACION }) return null
        val lista = sujeto.split(' ')
        if (lista.any { it.isEmpty() }) return null
        val articulo = lista.first()
        if (articulo.lowercase() !in ARTICULOS) return null
        val nucleo = lista.drop(1)
        if (nucleo.size !in 1..MAX_PALABRAS_TERMINO) return null
        val primera = nucleo.first().lowercase()
        // Sin tildes: el OCR a veces cambia la vocal acentuada ("El ültimo aspecto es…").
        if (!primera.first().isLetter() || sinTildes(primera) in ANTEPUESTAS_SIN_TILDES) return null
        if (nucleo.size == 1 && primera in GENERICAS) return null
        if (nucleo.any { it.lowercase() in PROHIBIDAS }) return null
        return articulo to nucleo.joinToString(" ")
    }

    /** El término de "se denomina X a…": sin artículo obligatorio, con las mismas reglas. */
    private fun esTerminoSuelto(termino: String): Boolean {
        if (termino.length > MAX_CARACTERES_TERMINO || termino.any { it in PUNTUACION }) return false
        val lista = termino.split(' ')
        if (lista.any { it.isEmpty() } || lista.size !in 1..MAX_PALABRAS_TERMINO) return false
        if (!lista.first().first().isLetter()) return false
        val sinArticulo = if (lista.first().lowercase() in ARTICULOS) lista.drop(1) else lista
        if (sinArticulo.isEmpty()) return false
        return sinArticulo.none { it.lowercase() in PROHIBIDAS }
    }

    private fun palabras(texto: String): List<String> = texto.split(' ', '\n').filter { it.isNotBlank() }

    /** En minúsculas y sin tildes ni diéresis, para comparar con las listas a pesar del OCR. */
    private fun sinTildes(palabra: String): String =
        Normalizer.normalize(palabra.lowercase(), Normalizer.Form.NFD).filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }

    // ------------------------------------------------------------------ patrones y listas

    /** Viñeta o numeración al comienzo de un renglón ("• ", "- ", "a) ", "1. ", "2) "). */
    private val VINETA = Regex("^(?:[•·▪◦‣∙*\\-–—]\\s*|\\(?[a-zA-Z]\\)\\s+|\\d{1,2}[.)]\\s+)")

    private val GLOSARIO = Regex("^([^:]{1,60}):\\s+(.+)$")

    /** Termina en punto (o puntos suspensivos), con comillas o paréntesis de cierre opcionales. */
    private val FIN_DE_ORACION = Regex("[.…][\"'»”’)\\]]*$")

    private val SE_DENOMINA = Regex(
        "^Se ((?:le|lo|la|les|los|las) )?(define|denomina|llama|conoce|designa)( como)? (.+?) (a|al) (.+)$",
    )
    private val SE_DEFINE_COMO = Regex("^(.+?) se (define|definen) como (.+)$")
    private val CONSISTE_EN = Regex("^(.+?) (consiste|consisten) en (.+)$")

    /** La primera aparición de " es " o " son " (lo que viene antes es el sujeto). */
    private val ES_O_SON = Regex("^(.+?) (es|son) (.+)$")

    private const val PUNTUACION = ",;:.()[]{}\"'«»“”‘’=/%+*<>|¿?¡!…·•"

    private val ARTICULOS = setOf("el", "la", "los", "las", "un", "una", "unos", "unas")

    /** Con qué puede empezar lo que sigue a "es" en una definición. */
    private val DETERMINANTES = ARTICULOS + setOf(
        "lo", "aquel", "aquella", "aquellos", "aquellas", "todo", "toda", "todos", "todas", "cualquier", "cada", "uno",
    )

    /** Si aparecen en el sujeto, "es" no es el verbo de una definición ("Este resultado es…", "La elasticidad no es…"). */
    private val PROHIBIDAS = setOf(
        "que", "quien", "quienes", "cual", "cuales", "cuyo", "cuya", "cuyos", "cuyas",
        "no", "ni", "nunca", "jamás", "también", "tampoco", "ya", "siempre", "solo", "sólo", "muy", "tan", "más", "menos",
        "se", "le", "les", "lo", "me", "te", "nos", "os",
        "cuando", "si", "sí", "donde", "como", "cómo", "porque", "pero", "aunque", "sino", "mientras", "pues", "entonces",
        "este", "esta", "esto", "estos", "estas", "ese", "esa", "eso", "esos", "esas",
        "aquel", "aquella", "aquello", "aquellos", "aquellas", "ello", "él", "ella", "ellos", "ellas",
        "yo", "tú", "vos", "usted", "ustedes", "nosotros", "nosotras",
        "es", "son", "fue", "fueron", "era", "eran", "será", "serán", "sea", "sean", "está", "están", "estaba",
        "hay", "había", "ha", "han", "he", "puede", "pueden", "debe", "deben", "tiene", "tienen", "hace", "hacen",
        "va", "van", "aquí", "allí", "ahí", "acá", "allá", "hoy", "ayer",
    )

    /** Palabras que, solas, no son un término ("El resultado es…", "La idea es…"). */
    private val GENERICAS = setOf(
        "idea", "ideas", "resultado", "resultados", "objetivo", "objetivos", "problema", "problemas",
        "diferencia", "diferencias", "respuesta", "motivo", "razón", "razones", "clave", "punto", "caso", "casos",
        "ejemplo", "ejemplos", "tema", "cosa", "cosas", "parte", "forma", "formas", "manera", "verdad", "cuestión",
        "pregunta", "conclusión", "solución", "tabla", "figura", "gráfico", "cuadro", "texto", "autor", "capítulo",
        "unidad", "apunte", "sección", "página", "mayoría", "minoría", "resto", "total", "fin", "final", "objeto",
        "hecho", "tipo", "efecto", "consecuencia", "objetivo", "propósito", "dato", "datos",
    )

    /** Adjetivos que van antes del sustantivo: "La principal causa es…", "El mayor problema es…". */
    private val ANTEPUESTAS = setOf(
        "mayor", "menor", "mejor", "peor", "único", "única", "principal", "primer", "primero", "primera",
        "segundo", "segunda", "tercer", "tercero", "tercera", "último", "última", "mismo", "misma", "otro", "otra",
        "otros", "otras", "siguiente", "siguientes", "anterior", "gran", "verdadero", "verdadera",
        // Remiten a algo dicho antes: "Los antes enumerados son…", "Los citados son…".
        "antes", "anteriores", "ambos", "ambas", "demás", "dicho", "dicha", "dichos", "dichas",
        "citado", "citada", "citados", "citadas", "mencionado", "mencionada", "mencionados", "mencionadas",
        "enumerado", "enumerada", "enumerados", "enumeradas", "señalado", "señalada", "señalados", "señaladas",
        "nombrado", "nombrada", "nombrados", "nombradas", "precedente", "precedentes",
    )

    private val ANTEPUESTAS_SIN_TILDES = ANTEPUESTAS.map { sinTildes(it) }.toSet()

    /** Con qué no empieza la definición de un glosario: preposiciones y palabras de pregunta. */
    private val NO_EMPIEZAN_DEFINICION = setOf(
        "a", "al", "en", "de", "del", "con", "por", "para", "desde", "hasta", "sobre", "entre", "sin",
        "y", "e", "o", "u", "ni", "pero", "sino",
        "que", "como", "cuando", "donde", "cual", "cuales", "cuanto", "cuanta", "cuantos", "cuantas", "quien", "quienes",
    )

    /** Palabras con que no termina un término de glosario ("Consiste en:", "Se aplica a:"). */
    private val NO_TERMINAN_TERMINO = setOf(
        "a", "al", "en", "de", "del", "con", "por", "para", "y", "o", "u", "e", "que", "como", "el", "la", "los", "las",
    )

    /** "Keynes sostiene: …", "El autor dice: …": una cita, no un término. */
    private val VERBOS_DE_CITA = setOf(
        "dice", "dijo", "decía", "afirma", "afirmó", "sostiene", "sostuvo", "explica", "explicó", "señala", "señaló",
        "plantea", "planteó", "escribe", "escribió", "responde", "respondió", "agrega", "agregó", "aclara", "aclaró",
        "concluye", "concluyó", "propone", "propuso", "menciona", "mencionó", "indica", "indicó", "destaca", "destacó",
        "advierte", "advirtió", "opina", "opinó", "cree", "creía", "pregunta", "preguntó",
    )

    /** Primeras palabras de rótulos y frases con dos puntos que no son un glosario. */
    private val ROTULOS = setOf(
        "para", "por", "según", "segun", "nota", "notas", "ejemplo", "ejemplos", "ej", "atención", "importante",
        "observación", "observaciones", "respuesta", "respuestas", "pregunta", "preguntas", "ejercicio", "ejercicios",
        "actividad", "actividades", "fuente", "fuentes", "tabla", "figura", "gráfico", "cuadro", "unidad", "capítulo",
        "tema", "clase", "página", "ver", "bibliografía", "resumen", "conclusión", "conclusiones", "objetivo",
        "objetivos", "definición", "definiciones", "caso", "paso", "etapa", "fecha", "autor", "autores", "lugar",
        "recordar", "recordá", "recuerde", "aclaración", "consigna", "solución", "resolución", "datos", "dato",
        "total", "subtotal", "hora", "horario", "aula", "docente", "profesor", "profesora", "cátedra", "materia",
        "año", "curso", "módulo", "parte", "punto", "apartado", "anexo", "advertencia", "cuidado", "clave", "idea",
        "ideas", "pista", "tip", "ojo", "sugerencia", "problema", "enunciado", "planteo", "dado", "dados",
        "demostración", "prueba", "hipótesis", "tesis", "introducción", "comentario", "comentarios", "esquema",
        "si", "cuando", "como", "donde", "en", "con", "de", "a", "al", "del", "desde", "hasta", "entre", "sobre",
        "ante", "tras", "durante", "mediante", "sin", "y", "o", "que", "lo", "es", "hay", "así", "entonces",
        "además", "luego", "después", "antes", "primero", "segundo", "tercero", "finalmente", "pero", "aunque",
    )
}
