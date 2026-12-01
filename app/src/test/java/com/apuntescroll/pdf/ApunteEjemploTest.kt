package com.apuntescroll.pdf

import com.apuntescroll.datos.LargoTarjeta
import com.apuntescroll.dominio.ArmadorTarjetas
import com.apuntescroll.dominio.Comprobaciones.assertConservaPalabras
import com.apuntescroll.dominio.Comprobaciones.assertTarjetasBienFormadas
import com.apuntescroll.dominio.Comprobaciones.describir
import com.apuntescroll.dominio.Comprobaciones.palabras
import com.apuntescroll.dominio.Comprobaciones.palabrasEsperadas
import com.apuntescroll.dominio.Comprobaciones.todasLasTarjetas
import com.apuntescroll.dominio.DocumentoArmado
import com.apuntescroll.dominio.GeneradorPreguntas
import com.apuntescroll.dominio.PaginaExtraida
import com.apuntescroll.dominio.TipoPregunta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * El apunte de ejemplo (assets/apunte-ejemplo.pdf, PLAN.md fase P1): que esté al día con su texto
 * (tools/apunte-ejemplo) y que el armado lo convierta en secciones con título, sin el encabezado ni
 * el pie. Lee el PDF sin PdfBox (que en la JVM no encuentra sus fuentes): generar.py escribe un
 * renglón por operador Tj, sin comprimir, en el orden de lectura.
 */
class ApunteEjemploTest {

    /** Las pruebas corren desde el módulo (app/); como respaldo, desde la raíz del repositorio. */
    private fun archivo(vararg rutas: String): File =
        rutas.flatMap { listOf(File(it), File("app/$it"), File(it.removePrefix("../"))) }.firstOrNull { it.exists() }
            ?: error("No se encontró ${rutas.first()}")

    private val pdf by lazy { archivo("src/main/assets/${ArchivosPdf.ASSET_EJEMPLO}").readBytes() }
    private val fuente by lazy { archivo("../tools/apunte-ejemplo/apunte-ejemplo.txt").readText() }
    private val paginas by lazy { LectorPdfSimple.paginas(pdf) }

    private fun esEncabezadoOPie(linea: String) =
        linea == "ApunteScroll – Apunte de ejemplo" || Regex("Página \\d+ de \\d+").matches(linea)

    private fun armar(largo: LargoTarjeta = LargoTarjeta.MEDIA): DocumentoArmado = ArmadorTarjetas.armar(paginas, largo.maxCaracteres)

    @Test
    fun `tiene entre 2 y 4 paginas, todas con texto digital`() {
        assertTrue("Páginas: ${paginas.size}", paginas.size in 2..4)
        for (p in paginas) assertFalse("La página ${p.numero} parece escaneada", ExtractorTexto.pareceEscaneada(p.texto))
    }

    @Test
    fun `el PDF esta al dia con su texto (si falla, correr tools - apunte-ejemplo - generar py)`() {
        val esperadas = palabras(
            fuente.lines()
                .filterNot { it.startsWith("@") }
                .joinToString("\n") { it.removePrefix("# ").removePrefix("- ") },
        )
        val enElPdf = palabras(paginas.joinToString("\n") { p -> p.texto.lines().filterNot(::esEncabezadoOPie).joinToString("\n") })
        assertEquals(esperadas, enElPdf)
        val paginasFuente = fuente.lines().count { it == "@pagina" } + 1
        assertEquals(paginasFuente, paginas.size)
    }

    @Test
    fun `cada titulo numerado es una seccion, en orden y con tarjetas`() {
        val titulos = fuente.lines().filter { it.startsWith("# ") }.map { it.removePrefix("# ") }
        for (largo in LargoTarjeta.entries) {
            val doc = armar(largo)
            assertEquals(describir(doc), titulos.size, doc.secciones.size)
            doc.secciones.zip(titulos).forEach { (seccion, titulo) ->
                val sinNumero = titulo.substringAfter(". ")
                assertTrue("«${seccion.titulo}» no corresponde a «$titulo»", seccion.titulo?.contains(sinNumero) == true)
            }
            assertTarjetasBienFormadas(doc, largo.maxCaracteres)
        }
    }

    @Test
    fun `no se pierde ninguna palabra y no quedan ni el encabezado ni el pie`() {
        val doc = armar()
        assertConservaPalabras(palabrasEsperadas(paginas, ::esEncabezadoOPie), doc)
        for (t in todasLasTarjetas(doc)) {
            assertFalse("Quedó el encabezado: «${t.texto}»", "Apunte de ejemplo" in t.texto)
            assertFalse("Quedó el pie: «${t.texto}»", Regex("Página \\d de \\d").containsMatchIn(t.texto))
        }
    }

    @Test
    fun `las listas quedan como listas y cada seccion empieza en su pagina`() {
        val doc = armar()
        val conVinetas = todasLasTarjetas(doc).filter { it.texto.lines().any { l -> l.startsWith("•") } }
        assertTrue(describir(doc), conVinetas.isNotEmpty())
        val paginaDe = { fragmento: String -> paginas.first { fragmento in it.texto }.numero }
        val repaso = doc.secciones.first { it.titulo?.contains("repaso espaciado") == true }
        assertEquals(paginaDe("El repaso espaciado"), repaso.paginaInicio)
    }

    @Test
    fun `trae preguntas automaticas y ninguna de mas (F4)`() {
        val tarjetas = todasLasTarjetas(armar()).mapIndexed { i, t -> i.toLong() to t.texto }
        val definiciones = GeneradorPreguntas.generar(tarjetas).filter { it.tipo == TipoPregunta.DEFINICION }.map { it.pregunta }
        assertEquals(listOf("¿En qué consiste la práctica de recuperación?", "¿Qué es el repaso espaciado?"), definiciones)
    }

    @Test
    fun `el lector simple decodifica acentos y escapes`() {
        val texto = paginas.joinToString("\n") { it.texto }
        assertTrue("¿Faltan los acentos?", "Qué es este apunte" in texto)
        assertTrue("¿Faltan las comillas?", "«Lo sé»" in texto)
        assertTrue("¿Falta la viñeta?", texto.lines().any { it.startsWith("• ") })
    }
}

/**
 * Lector mínimo para los PDFs que escribe tools/apunte-ejemplo/generar.py: flujos sin comprimir,
 * un `(texto) Tj` por renglón, en WinAnsi con escapes octales. No sirve para otros PDFs.
 */
internal object LectorPdfSimple {

    private val FLUJO = Regex("stream\n(.*?)endstream", RegexOption.DOT_MATCHES_ALL)
    private val CADENA = Regex("\\(((?:\\\\.|[^\\\\)])*)\\) Tj")
    private val WIN_ANSI = charset("windows-1252")

    fun paginas(pdf: ByteArray): List<PaginaExtraida> {
        // ISO-8859-1 deja cada byte como un carácter: las posiciones del texto son las del archivo.
        val crudo = String(pdf, Charsets.ISO_8859_1)
        return FLUJO.findAll(crudo).mapIndexed { i, flujo ->
            val renglones = CADENA.findAll(flujo.groupValues[1]).map { decodificar(it.groupValues[1]) }
            PaginaExtraida(i + 1, renglones.joinToString("\n"))
        }.toList()
    }

    private fun decodificar(literal: String): String {
        val bytes = mutableListOf<Byte>()
        var i = 0
        while (i < literal.length) {
            val c = literal[i]
            if (c == '\\') {
                val octal = literal.substring(i + 1).takeWhile { it in '0'..'7' }.take(3)
                if (octal.isNotEmpty()) {
                    bytes += octal.toInt(8).toByte()
                    i += 1 + octal.length
                } else {
                    bytes += literal[i + 1].code.toByte()
                    i += 2
                }
            } else {
                bytes += c.code.toByte()
                i++
            }
        }
        return String(bytes.toByteArray(), WIN_ANSI)
    }
}
