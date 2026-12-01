package com.apuntescroll.ui.acerca

/**
 * Licencias de las librerías que usa la app. [archivo] es el texto completo en los assets; las de
 * Google que no son de código abierto solo tienen [url].
 */
enum class TipoLicencia(val id: String, val nombre: String, val url: String, val archivo: String?) {
    APACHE_2("apache-2.0", "Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0", "licencias/apache-2.0.txt"),
    BOUNCY_CASTLE("bouncy-castle", "Licencia de Bouncy Castle (MIT)", "https://www.bouncycastle.org/licence.html", "licencias/bouncy-castle.txt"),
    ANDROID_SDK("android-sdk", "Android Software Development Kit License", "https://developer.android.com/studio/terms", null),
    ML_KIT("ml-kit", "Términos del servicio de ML Kit", "https://developers.google.com/ml-kit/terms", null),
    ;

    companion object {
        fun deId(id: String): TipoLicencia? = entries.firstOrNull { it.id == id }
    }
}

/** Una librería (o varias del mismo grupo y versión) con su licencia. */
data class Dependencia(
    val nombre: String,
    val grupo: String,
    val version: String,
    val licencia: TipoLicencia,
    val artefactos: List<String>,
)

/** Un aviso de los que traen adentro los componentes de Google (third_party_licenses). */
data class AvisoComponente(val nombre: String, val texto: String)

/**
 * Lee los archivos de assets/licencias, que genera tools/licencias/generar.py (PLAN.md, P1). Kotlin
 * puro: la pantalla le pasa el texto ya leído.
 */
object Licencias {

    const val ARCHIVO_DEPENDENCIAS = "licencias/dependencias.tsv"
    const val ARCHIVO_AVISOS = "licencias/avisos-google.txt"

    /** Las filas de dependencias.tsv (nombre, grupo, versión, licencia, artefactos), en orden. */
    fun dependencias(tsv: String): List<Dependencia> =
        tsv.lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { linea ->
                val c = linea.split('\t')
                require(c.size == 5) { "Fila con ${c.size} columnas: «$linea»" }
                Dependencia(
                    nombre = c[0],
                    grupo = c[1],
                    version = c[2],
                    licencia = TipoLicencia.deId(c[3]) ?: error("Licencia desconocida: «${c[3]}»"),
                    artefactos = c[4].split(',').filter { it.isNotEmpty() },
                )
            }
            .toList()

    /** Los avisos de avisos-google.txt: cada uno empieza con el nombre del componente y van separados por \f. */
    fun avisos(texto: String): List<AvisoComponente> =
        texto.split('\u000C')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { bloque ->
                val nombre = bloque.substringBefore('\n').trim()
                AvisoComponente(nombre, bloque.substringAfter('\n', "").trim())
            }

    /**
     * Corta un texto largo en párrafos (separados por una línea vacía), para mostrarlo en una lista
     * perezosa: un solo Text con cientos de KB traba la pantalla. Los renglones de cada párrafo se
     * unen (los textos vienen cortados a 80 columnas, que en el teléfono quedan desparejos).
     */
    fun parrafos(texto: String): List<String> =
        texto.replace("\r\n", "\n")
            .split(Regex("\n[ \t]*\n"))
            .map { parrafo -> parrafo.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" ") }
            .filter { it.isNotEmpty() }
}
