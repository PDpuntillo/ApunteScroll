package com.apuntescroll.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Los esquemas exportados por Room (app/schemas). No hay pruebas instrumentadas para correr las
 * migraciones; esto revisa lo que hace que una AutoMigration sea segura: cada versión solo
 * agrega (no saca ni cambia tablas ni columnas, ni índices) y las columnas nuevas obligatorias
 * traen un valor por defecto para las filas que ya existen.
 */
class EsquemaBaseTest {

    private fun esquema(version: Int): Map<String, Any?> {
        val ruta = "schemas/com.apuntescroll.datos.bd.BaseDeDatos/$version.json"
        val archivo = listOf(File(ruta), File("app/$ruta")).firstOrNull { it.exists() } ?: error("No se encontró $ruta")
        @Suppress("UNCHECKED_CAST")
        return (Json(archivo.readText()).leer() as Map<String, Any?>)["database"] as Map<String, Any?>
    }

    @Suppress("UNCHECKED_CAST")
    private fun tablas(version: Int): Map<String, Map<String, Any?>> =
        (esquema(version)["entities"] as List<Map<String, Any?>>).associateBy { it["tableName"] as String }

    @Suppress("UNCHECKED_CAST")
    private fun columnas(tabla: Map<String, Any?>): Map<String, Map<String, Any?>> =
        (tabla["fields"] as List<Map<String, Any?>>).associateBy { it["columnName"] as String }

    @Suppress("UNCHECKED_CAST")
    private fun indices(tabla: Map<String, Any?>): Set<String> =
        (tabla["indices"] as List<Map<String, Any?>>?).orEmpty().map { it["createSql"] as String }.toSet()

    private fun versiones(): List<Int> = (1..20).filter { v ->
        val ruta = "schemas/com.apuntescroll.datos.bd.BaseDeDatos/$v.json"
        File(ruta).exists() || File("app/$ruta").exists()
    }

    @Test
    fun `cada version solo agrega tablas, columnas e indices`() {
        val lista = versiones()
        assertTrue("Faltan esquemas: $lista", lista.size >= 3 && lista == (1..lista.last()).toList())
        for ((antes, despues) in lista.zipWithNext()) {
            val viejas = tablas(antes)
            val nuevas = tablas(despues)
            for ((nombre, tabla) in viejas) {
                val nueva = nuevas[nombre]
                assertNotNull("$antes → $despues: se sacó la tabla $nombre", nueva)
                assertEquals("$antes → $despues: cambió la clave de $nombre", tabla["primaryKey"], nueva!!["primaryKey"])
                assertEquals("$antes → $despues: cambiaron las claves foráneas de $nombre", tabla["foreignKeys"], nueva["foreignKeys"])
                assertTrue("$antes → $despues: se sacó un índice de $nombre", indices(nueva).containsAll(indices(tabla)))
                val columnasNuevas = columnas(nueva)
                for ((columna, campo) in columnas(tabla)) {
                    val igual = columnasNuevas[columna]
                    assertNotNull("$antes → $despues: se sacó $nombre.$columna", igual)
                    assertEquals("$antes → $despues: cambió $nombre.$columna", campo["affinity"], igual!!["affinity"])
                    assertEquals("$antes → $despues: cambió $nombre.$columna", campo["notNull"], igual["notNull"])
                }
                for ((columna, campo) in columnasNuevas - columnas(tabla).keys) {
                    if (campo["notNull"] == true) {
                        assertNotNull("$antes → $despues: $nombre.$columna es obligatoria y no tiene valor por defecto", campo["defaultValue"])
                    }
                }
            }
        }
    }

    @Test
    fun `la version 3 tiene las preguntas de F4`() {
        val preguntas = tablas(3)["preguntas"]
        assertNotNull(preguntas)
        val columnas = columnas(preguntas!!)
        for (c in listOf("id", "documentoId", "tarjetaId", "tipo", "pregunta", "respuesta", "caja", "proximoRepaso", "descartada", "creada")) {
            assertTrue("Falta preguntas.$c", c in columnas)
        }
        // tarjetaId sin clave foránea a propósito: al rearmar, las tarjetas se borran antes de
        // insertar las nuevas (ProcesadorDocumentos.guardarArmado).
        @Suppress("UNCHECKED_CAST")
        val foraneas = (preguntas["foreignKeys"] as List<Map<String, Any?>>).map { it["table"] }
        assertEquals(listOf("documentos"), foraneas)
        assertEquals("0", columnas(tablas(3).getValue("documentos")).getValue("versionPreguntas")["defaultValue"])
    }

    /** Un lector de JSON mínimo (las pruebas locales no tienen una librería de JSON). */
    private class Json(private val texto: String) {
        private var i = 0

        fun leer(): Any? {
            espacios()
            val valor = when (val c = texto[i]) {
                '{' -> objeto()
                '[' -> lista()
                '"' -> cadena()
                't' -> palabra("true", true)
                'f' -> palabra("false", false)
                'n' -> palabra("null", null)
                else -> if (c == '-' || c.isDigit()) numero() else error("JSON inválido en $i: $c")
            }
            espacios()
            return valor
        }

        private fun objeto(): Map<String, Any?> {
            val mapa = LinkedHashMap<String, Any?>()
            i++
            espacios()
            if (texto[i] == '}') return mapa.also { i++ }
            while (true) {
                espacios()
                val clave = cadena()
                espacios()
                check(texto[i++] == ':')
                mapa[clave] = leer()
                when (texto[i++]) {
                    ',' -> continue
                    '}' -> return mapa
                    else -> error("JSON inválido en ${i - 1}")
                }
            }
        }

        private fun lista(): List<Any?> {
            val lista = mutableListOf<Any?>()
            i++
            espacios()
            if (texto[i] == ']') return lista.also { i++ }
            while (true) {
                lista += leer()
                when (texto[i++]) {
                    ',' -> continue
                    ']' -> return lista
                    else -> error("JSON inválido en ${i - 1}")
                }
            }
        }

        private fun cadena(): String {
            check(texto[i++] == '"')
            val sb = StringBuilder()
            while (texto[i] != '"') {
                if (texto[i] == '\\') {
                    i++
                    when (val e = texto[i]) {
                        'n' -> sb.append('\n')
                        't' -> sb.append('\t')
                        'u' -> {
                            sb.append(texto.substring(i + 1, i + 5).toInt(16).toChar())
                            i += 4
                        }
                        else -> sb.append(e)
                    }
                } else {
                    sb.append(texto[i])
                }
                i++
            }
            i++
            return sb.toString()
        }

        private fun numero(): Number {
            val inicio = i
            while (i < texto.length && (texto[i].isDigit() || texto[i] in "-+.eE")) i++
            return texto.substring(inicio, i).toDouble()
        }

        private fun palabra(p: String, valor: Any?): Any? {
            check(texto.startsWith(p, i))
            i += p.length
            return valor
        }

        private fun espacios() {
            while (i < texto.length && texto[i].isWhitespace()) i++
        }
    }
}
