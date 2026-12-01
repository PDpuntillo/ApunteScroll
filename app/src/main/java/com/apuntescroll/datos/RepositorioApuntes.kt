package com.apuntescroll.datos

import android.net.Uri
import android.util.Log
import androidx.room.withTransaction
import com.apuntescroll.datos.bd.BaseDeDatos
import com.apuntescroll.datos.bd.ColorMateria
import com.apuntescroll.datos.bd.Documento
import com.apuntescroll.datos.bd.DominadasMateria
import com.apuntescroll.datos.bd.EstadoDocumento
import com.apuntescroll.datos.bd.FirmaTarjetas
import com.apuntescroll.datos.bd.Materia
import com.apuntescroll.datos.bd.MateriaConResumen
import com.apuntescroll.datos.bd.Pregunta
import com.apuntescroll.datos.bd.SeccionConTarjetas
import com.apuntescroll.dominio.EstadoRepaso
import com.apuntescroll.dominio.TipoPregunta
import com.apuntescroll.feed.PreguntaFeed
import com.apuntescroll.feed.TarjetaFeed
import com.apuntescroll.pdf.ArchivosPdf
import com.apuntescroll.pdf.ProgramadorProcesamiento
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** PDF ya copiado a la carpeta de la app, todavía sin materia. */
data class PdfPreparado(val titulo: String, val archivo: String)

data class Preparacion(val pdfs: List<PdfPreparado>, val fallidos: Int)

/** Resultado de [RepositorioApuntes.importarEjemplo]. */
enum class ResultadoEjemplo { IMPORTADO, YA_ESTABA, ERROR }

/** Punto único de acceso a materias, documentos y tarjetas para las pantallas. */
class RepositorioApuntes(
    private val bd: BaseDeDatos,
    private val archivos: ArchivosPdf,
    private val programador: ProgramadorProcesamiento,
) {

    /** Para que dos toques seguidos en "Probar con un apunte de ejemplo" no lo importen dos veces. */
    private val candadoEjemplo = Mutex()

    fun materias(): Flow<List<MateriaConResumen>> = bd.materias().observarConResumen()

    fun materia(id: Long): Flow<Materia?> = bd.materias().observar(id)

    fun documentos(materiaId: Long): Flow<List<Documento>> = bd.documentos().observarPorMateria(materiaId)

    fun documento(id: Long): Flow<Documento?> = bd.documentos().observar(id)

    /** Secciones en orden, cada una con sus tarjetas en orden. */
    fun secciones(documentoId: Long): Flow<List<SeccionConTarjetas>> =
        bd.tarjetas().observarSecciones(documentoId).map { secciones ->
            secciones.map { it.copy(tarjetas = it.tarjetas.sortedBy { t -> t.orden }) }
        }

    fun totalTarjetas(): Flow<Int> = bd.tarjetas().observarTotal()

    // ---------------------------------------------------------------------- feed (F2 y F4)

    suspend fun tarjetasParaFeed(): List<TarjetaFeed> = bd.tarjetas().paraFeed()

    suspend fun preguntasParaFeed(): List<PreguntaFeed> = bd.preguntas().paraFeed()

    /** Cambia cuando se agregan, se borran o se rearman tarjetas (no cuando se marcan). */
    fun firmaTarjetas(): Flow<FirmaTarjetas> = bd.tarjetas().observarFirma().distinctUntilChanged()

    suspend fun cuantasTarjetasHasta(ultimoId: Long): Int = bd.tarjetas().cuantasHasta(ultimoId)

    fun tarjetasDeSeccion(seccionId: Long): Flow<List<TarjetaFeed>> = bd.tarjetas().observarSeccion(seccionId)

    /**
     * Contó como vista a las [ahora]: si le tocaba, su próximo repaso pasa a [proximoRepaso]
     * (Leitner.alVer). Las horas vienen del reloj del feed (en debug se puede adelantar).
     */
    suspend fun marcarVista(tarjetaId: Long, ahora: Long, proximoRepaso: Long) =
        bd.tarjetas().marcarVista(tarjetaId, ahora, proximoRepaso)

    /** Guarda la caja y el próximo repaso de cada tarjeta ("Lo sé", deshacer, "Repasar pronto"). */
    suspend fun fijarRepaso(cambios: Map<Long, EstadoRepaso>) {
        if (cambios.isEmpty()) return
        bd.withTransaction {
            cambios.forEach { (id, e) -> bd.tarjetas().fijarRepaso(id, e.caja, e.proximoRepaso) }
        }
    }

    suspend fun guardar(ids: List<Long>, guardada: Boolean) {
        if (ids.isNotEmpty()) bd.tarjetas().fijarGuardada(ids, guardada)
    }

    // ---------------------------------------------------------------------- preguntas (F4)

    /** 💬 desde una tarjeta. Sin [respuesta] (vacía), la respuesta es la tarjeta. Devuelve el id. */
    suspend fun crearPregunta(tarjeta: TarjetaFeed, pregunta: String, respuesta: String?): Long =
        bd.preguntas().insertar(
            Pregunta(
                documentoId = tarjeta.documentoId,
                tarjetaId = tarjeta.id,
                tipo = TipoPregunta.MANUAL,
                pregunta = pregunta.trim(),
                respuesta = respuesta?.trim()?.takeIf { it.isNotEmpty() },
                creada = System.currentTimeMillis(),
            ),
        )

    suspend fun editarPregunta(id: Long, pregunta: String, respuesta: String?) =
        bd.preguntas().editar(id, pregunta.trim(), respuesta?.trim()?.takeIf { it.isNotEmpty() })

    /** Una manual se borra; una automática queda descartada, para que no se vuelva a generar. */
    suspend fun borrarPregunta(pregunta: PreguntaFeed) {
        if (pregunta.manual) bd.preguntas().borrar(listOf(pregunta.id)) else bd.preguntas().descartar(pregunta.id)
    }

    suspend fun fijarRepasoPregunta(id: Long, estado: EstadoRepaso) =
        bd.preguntas().fijarRepaso(id, estado.caja, estado.proximoRepaso)

    /** Tarjetas dominadas (caja 5) por materia, para el perfil (F5). */
    fun dominadasPorMateria(): Flow<List<DominadasMateria>> = bd.tarjetas().observarDominadasPorMateria()

    /** Preguntas dominadas (caja 5), para el perfil (F5). */
    fun preguntasDominadas(): Flow<Int> = bd.preguntas().observarDominadas()

    suspend fun materiasParaElegir(): List<Materia> = bd.materias().todas()

    suspend fun crearMateria(nombre: String, color: ColorMateria, emoji: String): Long =
        bd.materias().insertar(
            Materia(nombre = nombre.trim(), color = color, emoji = emoji, creada = System.currentTimeMillis()),
        )

    suspend fun actualizarMateria(materia: Materia) = bd.materias().actualizar(materia.copy(nombre = materia.nombre.trim()))

    /** Borra la materia con todos sus PDFs (archivos, texto y tarjetas). */
    suspend fun borrarMateria(materia: Materia) {
        bd.documentos().porMateria(materia.id).forEach { limpiarArchivo(it) }
        bd.materias().borrar(materia)
    }

    /**
     * Copia cada PDF elegido a la carpeta de la app. Se hace apenas se eligen, porque el permiso
     * para leer lo que devuelve el selector de archivos puede vencer (por ejemplo, si se rota la
     * pantalla mientras se elige la materia).
     */
    suspend fun preparar(uris: List<Uri>): Preparacion {
        val listos = mutableListOf<PdfPreparado>()
        var fallidos = 0
        for (uri in uris) {
            try {
                listos += PdfPreparado(titulo = archivos.nombreVisible(uri), archivo = archivos.copiar(uri))
            } catch (e: CancellationException) {
                // Se canceló la importación: no dejar copias sueltas.
                withContext(NonCancellable) { descartar(listos) }
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo copiar $uri", e)
                fallidos++
            }
        }
        return Preparacion(listos, fallidos)
    }

    /**
     * Registra los PDFs ya copiados en [materiaId] y empieza a procesarlos. Devuelve false si no
     * se pudo (por ejemplo, porque la materia se borró mientras se copiaban); en ese caso las
     * copias se borran.
     */
    suspend fun registrar(pdfs: List<PdfPreparado>, materiaId: Long): Boolean {
        val ahora = System.currentTimeMillis()
        val ids = try {
            bd.withTransaction {
                if (bd.materias().obtener(materiaId) == null) return@withTransaction null
                pdfs.mapIndexed { i, pdf ->
                    bd.documentos().insertar(
                        // -i para que el orden "más nuevo primero" respete el orden en que se eligieron.
                        Documento(materiaId = materiaId, titulo = pdf.titulo, archivo = pdf.archivo, creado = ahora - i),
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "No se pudieron registrar los PDFs en la materia $materiaId", e)
            null
        }
        if (ids == null) {
            descartar(pdfs)
            return false
        }
        // Se encola recién después de confirmar la transacción: el worker tiene que encontrar la fila.
        ids.forEach { programador.programar(it) }
        return true
    }

    /** Borra las copias de PDFs que al final no se importaron. */
    suspend fun descartar(pdfs: List<PdfPreparado>) {
        pdfs.forEach { archivos.borrar(it.archivo) }
    }

    /** [preparar] + [registrar] en un paso. Devuelve cuántos no se pudieron importar. */
    suspend fun importar(uris: List<Uri>, materiaId: Long): Int {
        val preparacion = preparar(uris)
        if (preparacion.pdfs.isEmpty()) return preparacion.fallidos
        return if (registrar(preparacion.pdfs, materiaId)) preparacion.fallidos else uris.size
    }

    /**
     * "Probar con un apunte de ejemplo" (P1, Inicio y Biblioteca vacías): copia el PDF de ejemplo de
     * los assets y lo registra en la materia [MATERIA_EJEMPLO] (la crea si no existe) por el flujo
     * de siempre, así lo procesa el mismo worker que a cualquier PDF. Si ya está (por el título),
     * no lo importa de nuevo; el candado evita que dos toques seguidos lo importen dos veces.
     */
    suspend fun importarEjemplo(): ResultadoEjemplo = candadoEjemplo.withLock {
        if (bd.documentos().contarConTitulo(TITULO_EJEMPLO) > 0) return@withLock ResultadoEjemplo.YA_ESTABA
        val pdf = try {
            PdfPreparado(titulo = TITULO_EJEMPLO, archivo = archivos.copiarAsset(ArchivosPdf.ASSET_EJEMPLO))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo copiar el apunte de ejemplo", e)
            return@withLock ResultadoEjemplo.ERROR
        }
        val materiaId = try {
            bd.materias().porNombre(MATERIA_EJEMPLO)?.id ?: crearMateria(MATERIA_EJEMPLO, COLOR_EJEMPLO, EMOJI_EJEMPLO)
        } catch (e: CancellationException) {
            withContext(NonCancellable) { descartar(listOf(pdf)) }
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo crear la materia del apunte de ejemplo", e)
            descartar(listOf(pdf))
            return@withLock ResultadoEjemplo.ERROR
        }
        if (registrar(listOf(pdf), materiaId)) ResultadoEjemplo.IMPORTADO else ResultadoEjemplo.ERROR
    }

    suspend fun borrarDocumento(documento: Documento) {
        limpiarArchivo(documento)
        bd.documentos().borrar(documento)
    }

    /** Vuelve a intentar un documento que quedó en ERROR, desde donde había quedado. */
    suspend fun reintentar(documento: Documento) {
        val estado = if (documento.paginas > 0 && documento.paginasProcesadas >= documento.paginas) {
            EstadoDocumento.ARMANDO
        } else {
            EstadoDocumento.PENDIENTE
        }
        bd.documentos().cambiarEstado(documento.id, estado)
        programador.programar(documento.id)
    }

    /**
     * Al abrir la app: vuelve a encolar lo que quedó a medias (por ejemplo, si se cerró a la
     * fuerza) y borra copias de PDFs que quedaron sin documento (importaciones interrumpidas).
     */
    suspend fun mantenimientoAlIniciar() {
        bd.documentos().sinTerminar().forEach { programador.programar(it.id) }
        archivos.borrarHuerfanos(bd.documentos().archivos().toSet(), antiguedadMs = 60 * 60 * 1000L)
    }

    private suspend fun limpiarArchivo(documento: Documento) {
        programador.cancelar(documento.id)
        archivos.borrar(documento.archivo)
    }

    companion object {
        private const val TAG = "RepositorioApuntes"

        /** Así se reconoce el apunte de ejemplo ya importado (los documentos no se renombran). */
        const val TITULO_EJEMPLO = "Cómo estudiar mejor (ejemplo)"
        const val MATERIA_EJEMPLO = "Ejemplo"
        val COLOR_EJEMPLO = ColorMateria.AMBAR
        const val EMOJI_EJEMPLO = "💡"
    }
}
