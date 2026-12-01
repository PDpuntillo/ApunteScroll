package com.apuntescroll.ui.acerca

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * La pantalla de licencias (P1) lee assets/licencias, que genera tools/licencias/generar.py. Si
 * alguna de estas pruebas falla después de cambiar una dependencia, hay que volver a correr el
 * generador.
 */
class LicenciasTest {

    /** Las pruebas corren desde el módulo (app/); como respaldo, desde la raíz del repositorio. */
    private fun archivo(ruta: String): File =
        listOf(File(ruta), File("app/$ruta")).firstOrNull { it.exists() } ?: error("No se encontró $ruta")

    private val dependencias by lazy { Licencias.dependencias(archivo("src/main/assets/${Licencias.ARCHIVO_DEPENDENCIAS}").readText()) }

    private fun busca(grupo: String, artefacto: String): Dependencia? =
        dependencias.firstOrNull { it.grupo == grupo && artefacto in it.artefactos }

    @Test
    fun `cada dependencia con version de build gradle esta en la lista, con esa version`() {
        val script = archivo("build.gradle.kts").readText()
        val declaradas = Regex("""(?:implementation|ksp)\("([\w.\-]+):([\w.\-]+):([\w.\-]+)"\)""").findAll(script)
            .map { it.groupValues }
            .filterNot { (_, grupo, artefacto, _) -> artefacto.endsWith("-compiler") || grupo == "junit" }
            .toList()
        assertTrue("No se encontraron dependencias en build.gradle.kts", declaradas.size >= 10)
        for ((_, grupo, artefacto, version) in declaradas) {
            val d = busca(grupo, artefacto) ?: throw AssertionError("Falta $grupo:$artefacto: correr tools/licencias/generar.py")
            assertEquals("Versión de $grupo:$artefacto: correr tools/licencias/generar.py", version, d.version)
        }
    }

    @Test
    fun `estan las transitivas importantes con su licencia`() {
        assertEquals(TipoLicencia.APACHE_2, busca("com.tom-roush", "pdfbox-android")?.licencia)
        assertEquals(TipoLicencia.BOUNCY_CASTLE, busca("org.bouncycastle", "bcprov-jdk15to18")?.licencia)
        assertEquals(TipoLicencia.ML_KIT, busca("com.google.mlkit", "vision-common")?.licencia)
        assertEquals(TipoLicencia.ANDROID_SDK, busca("com.google.android.gms", "play-services-basement")?.licencia)
        assertNotNull(busca("org.jetbrains.kotlin", "kotlin-stdlib"))
        assertNotNull(busca("androidx.compose.ui", "ui"))
        // Excluidos a propósito (app/build.gradle.kts): no tienen que figurar.
        assertTrue(dependencias.none { d -> d.artefactos.any { it.startsWith("bcpkix") || it.startsWith("bcutil") } })
    }

    @Test
    fun `cada licencia tiene su texto en assets o un enlace`() {
        for (tipo in TipoLicencia.entries) {
            assertTrue(tipo.url.startsWith("https://"))
            tipo.archivo?.let { assertTrue("Falta assets/$it", archivo("src/main/assets/$it").readText().isNotBlank()) }
        }
        assertTrue(Licencias.parrafos(archivo("src/main/assets/licencias/apache-2.0.txt").readText()).any { "Apache License" in it })
    }

    @Test
    fun `los avisos de Google se separan por componente`() {
        val avisos = Licencias.avisos(archivo("src/main/assets/${Licencias.ARCHIVO_AVISOS}").readText())
        assertTrue(avisos.size > 10)
        assertTrue(avisos.all { it.nombre.isNotBlank() && it.texto.isNotBlank() })
        assertEquals(avisos.size, avisos.map { it.nombre }.toSet().size)
    }

    @Test
    fun `lee el formato de la lista`() {
        val tsv = "# comentario\nKotlin\torg.jetbrains.kotlin\t2.4.21\tapache-2.0\tkotlin-stdlib,kotlin-stdlib-common\r\n\n"
        assertEquals(
            listOf(Dependencia("Kotlin", "org.jetbrains.kotlin", "2.4.21", TipoLicencia.APACHE_2, listOf("kotlin-stdlib", "kotlin-stdlib-common"))),
            Licencias.dependencias(tsv),
        )
    }

    @Test(expected = IllegalStateException::class)
    fun `una licencia desconocida es un error`() {
        Licencias.dependencias("X\tg\t1\tgpl\ta")
    }

    @Test
    fun `los parrafos unen los renglones y separan en las lineas vacias`() {
        val texto = "   Uno\n   sigue acá.\n\n  \nDos.\r\n\r\nTres\n"
        assertEquals(listOf("Uno sigue acá.", "Dos.", "Tres"), Licencias.parrafos(texto))
    }

    @Test
    fun `los avisos toman el nombre de la primera linea`() {
        val texto = "Uno\n\nTexto uno.\n\n\u000C\n\nDos\n\nTexto dos.\n"
        assertEquals(listOf(AvisoComponente("Uno", "Texto uno."), AvisoComponente("Dos", "Texto dos.")), Licencias.avisos(texto))
    }
}
