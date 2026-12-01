package com.apuntescroll.datos.bd

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MateriaDao {

    @Query(
        """
        SELECT m.*,
            (SELECT COUNT(*) FROM documentos d WHERE d.materiaId = m.id) AS documentos,
            (SELECT COUNT(*) FROM tarjetas t JOIN documentos d ON t.documentoId = d.id
                WHERE d.materiaId = m.id) AS tarjetas,
            (SELECT COUNT(*) FROM documentos d WHERE d.materiaId = m.id
                AND d.estado IN ('PENDIENTE', 'EXTRAYENDO', 'ARMANDO')) AS procesando
        FROM materias m
        ORDER BY m.nombre COLLATE NOCASE
        """,
    )
    fun observarConResumen(): Flow<List<MateriaConResumen>>

    @Query("SELECT * FROM materias WHERE id = :id")
    fun observar(id: Long): Flow<Materia?>

    @Query("SELECT * FROM materias ORDER BY nombre COLLATE NOCASE")
    suspend fun todas(): List<Materia>

    @Query("SELECT * FROM materias WHERE id = :id")
    suspend fun obtener(id: Long): Materia?

    @Query("SELECT * FROM materias WHERE nombre = :nombre ORDER BY id LIMIT 1")
    suspend fun porNombre(nombre: String): Materia?

    @Insert
    suspend fun insertar(materia: Materia): Long

    @Update
    suspend fun actualizar(materia: Materia)

    @Delete
    suspend fun borrar(materia: Materia)
}

@Dao
interface DocumentoDao {

    @Query("SELECT * FROM documentos WHERE materiaId = :materiaId ORDER BY creado DESC")
    fun observarPorMateria(materiaId: Long): Flow<List<Documento>>

    @Query("SELECT * FROM documentos WHERE id = :id")
    fun observar(id: Long): Flow<Documento?>

    @Query("SELECT * FROM documentos WHERE id = :id")
    suspend fun obtener(id: Long): Documento?

    @Query("SELECT * FROM documentos WHERE materiaId = :materiaId")
    suspend fun porMateria(materiaId: Long): List<Documento>

    @Query("SELECT COUNT(*) FROM documentos WHERE titulo = :titulo")
    suspend fun contarConTitulo(titulo: String): Int

    @Query("SELECT * FROM documentos WHERE estado IN ('PENDIENTE', 'EXTRAYENDO', 'ARMANDO')")
    suspend fun sinTerminar(): List<Documento>

    /** Documentos listos cuyas tarjetas salieron de un armado anterior a [version]. */
    @Query("SELECT id FROM documentos WHERE estado = 'LISTO' AND versionArmado < :version")
    suspend fun armadosAntesDe(version: Int): List<Long>

    @Query("UPDATE documentos SET versionArmado = :version, largoArmado = :largo WHERE id = :id")
    suspend fun fijarArmado(id: Long, version: Int, largo: Int)

    /** Documentos listos cuyas preguntas automáticas salieron de un generador anterior a [version]. */
    @Query("SELECT id FROM documentos WHERE estado = 'LISTO' AND versionPreguntas < :version")
    suspend fun preguntasAntesDe(version: Int): List<Long>

    @Query("UPDATE documentos SET versionPreguntas = :version WHERE id = :id")
    suspend fun fijarVersionPreguntas(id: Long, version: Int)

    @Query("SELECT archivo FROM documentos")
    suspend fun archivos(): List<String>

    @Insert
    suspend fun insertar(documento: Documento): Long

    @Query("UPDATE documentos SET estado = :estado, error = :error WHERE id = :id")
    suspend fun cambiarEstado(id: Long, estado: EstadoDocumento, error: String? = null)

    @Query("UPDATE documentos SET paginas = :paginas WHERE id = :id")
    suspend fun fijarPaginas(id: Long, paginas: Int)

    @Query("UPDATE documentos SET paginasProcesadas = :procesadas, paginasOcr = :ocr WHERE id = :id")
    suspend fun fijarProgreso(id: Long, procesadas: Int, ocr: Int)

    @Delete
    suspend fun borrar(documento: Documento)
}

@Dao
interface PaginaDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardar(pagina: PaginaTexto)

    @Query("SELECT * FROM paginas WHERE documentoId = :documentoId ORDER BY numero")
    suspend fun deDocumento(documentoId: Long): List<PaginaTexto>
}

@Dao
interface TarjetaDao {

    @Transaction
    @Query("SELECT * FROM secciones WHERE documentoId = :documentoId ORDER BY orden")
    fun observarSecciones(documentoId: Long): Flow<List<SeccionConTarjetas>>

    @Query("SELECT COUNT(*) FROM tarjetas")
    fun observarTotal(): Flow<Int>

    /**
     * Cuántas tarjetas hay y el id más alto. Cambia cuando se agregan, se borran o se rearman
     * tarjetas (los ids nunca se reusan), no cuando se marcan.
     */
    @Query("SELECT COUNT(*) AS total, COALESCE(MAX(id), 0) AS ultimoId FROM tarjetas")
    fun observarFirma(): Flow<FirmaTarjetas>

    /** Cuántas tarjetas con id hasta [ultimoId] siguen en la base. */
    @Query("SELECT COUNT(*) FROM tarjetas WHERE id <= :ultimoId")
    suspend fun cuantasHasta(ultimoId: Long): Int

    @Query("SELECT * FROM tarjetas WHERE documentoId = :documentoId ORDER BY id")
    suspend fun deDocumento(documentoId: Long): List<Tarjeta>

    @Query("SELECT * FROM secciones WHERE documentoId = :documentoId ORDER BY orden")
    suspend fun seccionesDe(documentoId: Long): List<Seccion>

    /** Todas las tarjetas de documentos listos, con lo que necesita el feed. */
    @Query(
        """
        SELECT t.id, t.texto, t.pagina, t.orden AS ordenTarjeta, t.caja, t.proximoRepaso, t.vecesVista,
            t.ultimaVista, t.guardada, t.documentoId, d.titulo AS tituloDocumento,
            t.seccionId, s.orden AS ordenSeccion, s.titulo AS tituloSeccion,
            s.paginaInicio AS paginaInicioSeccion, m.id AS materiaId, m.nombre AS nombreMateria,
            m.emoji, m.color
        FROM tarjetas t
        JOIN secciones s ON s.id = t.seccionId
        JOIN documentos d ON d.id = t.documentoId
        JOIN materias m ON m.id = d.materiaId
        WHERE d.estado = 'LISTO'
        """,
    )
    suspend fun paraFeed(): List<com.apuntescroll.feed.TarjetaFeed>

    /** Las tarjetas de una sección, en orden, con los mismos datos que el feed (para ver el hilo). */
    @Query(
        """
        SELECT t.id, t.texto, t.pagina, t.orden AS ordenTarjeta, t.caja, t.proximoRepaso, t.vecesVista,
            t.ultimaVista, t.guardada, t.documentoId, d.titulo AS tituloDocumento,
            t.seccionId, s.orden AS ordenSeccion, s.titulo AS tituloSeccion,
            s.paginaInicio AS paginaInicioSeccion, m.id AS materiaId, m.nombre AS nombreMateria,
            m.emoji, m.color
        FROM tarjetas t
        JOIN secciones s ON s.id = t.seccionId
        JOIN documentos d ON d.id = t.documentoId
        JOIN materias m ON m.id = d.materiaId
        WHERE t.seccionId = :seccionId
        ORDER BY t.orden
        """,
    )
    fun observarSeccion(seccionId: Long): Flow<List<com.apuntescroll.feed.TarjetaFeed>>

    /**
     * Se vio: si le tocaba (nueva o vencida), vuelve en [proximoRepaso] (mañana) en la misma caja;
     * si no, el repaso no cambia (Leitner.alVer). La condición va en la consulta para no pisar un
     * "Lo sé" que se guardó antes.
     */
    @Query(
        """
        UPDATE tarjetas SET vecesVista = vecesVista + 1, ultimaVista = :ahora,
            proximoRepaso = CASE WHEN proximoRepaso IS NULL OR proximoRepaso <= :ahora
                THEN :proximoRepaso ELSE proximoRepaso END
        WHERE id = :id
        """,
    )
    suspend fun marcarVista(id: Long, ahora: Long, proximoRepaso: Long)

    @Query("UPDATE tarjetas SET caja = :caja, proximoRepaso = :proximoRepaso WHERE id = :id")
    suspend fun fijarRepaso(id: Long, caja: Int, proximoRepaso: Long?)

    /** Tarjetas dominadas (caja 5) por materia. Lista para el perfil de F5. */
    @Query(
        """
        SELECT d.materiaId AS materiaId, COUNT(*) AS dominadas
        FROM tarjetas t JOIN documentos d ON d.id = t.documentoId
        WHERE t.caja >= 5 AND d.estado = 'LISTO'
        GROUP BY d.materiaId
        """,
    )
    fun observarDominadasPorMateria(): Flow<List<DominadasMateria>>

    @Query("UPDATE tarjetas SET guardada = :guardada WHERE id IN (:ids)")
    suspend fun fijarGuardada(ids: List<Long>, guardada: Boolean)

    @Query("DELETE FROM secciones WHERE documentoId = :documentoId")
    suspend fun borrarArmado(documentoId: Long)

    @Insert
    suspend fun insertarSeccion(seccion: Seccion): Long

    /** Devuelve los ids, en el mismo orden. */
    @Insert
    suspend fun insertarTarjetas(tarjetas: List<Tarjeta>): List<Long>
}

@Dao
interface PreguntaDao {

    /**
     * Las preguntas de documentos listos (sin las automáticas borradas), con lo que necesita el
     * feed. Las manuales sin tarjeta (se rearmó el PDF) traen null en los datos de la tarjeta.
     */
    @Query(
        """
        SELECT p.id, p.tarjetaId, p.documentoId, p.tipo, p.pregunta, p.respuesta, p.caja, p.proximoRepaso,
            t.texto AS textoTarjeta, t.vecesVista AS vistasTarjeta, t.pagina, t.seccionId,
            s.orden AS ordenSeccion, t.orden AS ordenTarjeta, d.titulo AS tituloDocumento,
            m.id AS materiaId, m.nombre AS nombreMateria, m.emoji, m.color
        FROM preguntas p
        JOIN documentos d ON d.id = p.documentoId
        JOIN materias m ON m.id = d.materiaId
        LEFT JOIN tarjetas t ON t.id = p.tarjetaId
        LEFT JOIN secciones s ON s.id = t.seccionId
        WHERE d.estado = 'LISTO' AND p.descartada = 0
        """,
    )
    suspend fun paraFeed(): List<com.apuntescroll.feed.PreguntaFeed>

    /** Todas las de un documento, también las automáticas borradas (para regenerarlas). */
    @Query("SELECT * FROM preguntas WHERE documentoId = :documentoId")
    suspend fun deDocumento(documentoId: Long): List<Pregunta>

    @Insert
    suspend fun insertar(pregunta: Pregunta): Long

    @Insert
    suspend fun insertarTodas(preguntas: List<Pregunta>)

    @Update
    suspend fun actualizarTodas(preguntas: List<Pregunta>)

    /** De a tandas chicas: SQLite (en Android 8) no acepta más de 999 valores en un IN. */
    @Query("DELETE FROM preguntas WHERE id IN (:ids)")
    suspend fun borrar(ids: List<Long>)

    @Query("UPDATE preguntas SET pregunta = :pregunta, respuesta = :respuesta WHERE id = :id")
    suspend fun editar(id: Long, pregunta: String, respuesta: String?)

    /** Una automática que el usuario borró: no se muestra ni se vuelve a generar. */
    @Query("UPDATE preguntas SET descartada = 1 WHERE id = :id")
    suspend fun descartar(id: Long)

    @Query("UPDATE preguntas SET caja = :caja, proximoRepaso = :proximoRepaso WHERE id = :id")
    suspend fun fijarRepaso(id: Long, caja: Int, proximoRepaso: Long?)

    /** Preguntas dominadas (caja 5). Lista para el perfil de F5. */
    @Query(
        """
        SELECT COUNT(*) FROM preguntas p JOIN documentos d ON d.id = p.documentoId
        WHERE p.caja >= 5 AND p.descartada = 0 AND d.estado = 'LISTO'
        """,
    )
    fun observarDominadas(): Flow<Int>
}
