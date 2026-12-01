package com.apuntescroll.datos

import android.content.Context
import androidx.core.content.edit
import com.apuntescroll.dominio.Reloj
import com.apuntescroll.feed.PielFeed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Largo máximo de cada tarjeta, en caracteres (PLAN.md, sección 3.3). */
enum class LargoTarjeta(val maxCaracteres: Int) {
    CORTA(300),
    MEDIA(450),
    LARGA(600);

    companion object {
        val PREDETERMINADO = MEDIA

        fun desdeNombre(nombre: String?): LargoTarjeta =
            entries.firstOrNull { it.name == nombre } ?: PREDETERMINADO
    }
}

/** Ajustes del usuario, guardados en SharedPreferences y expuestos como flujos para Compose. */
class Ajustes(context: Context) {

    private val prefs = context.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    private val _largoTarjeta = MutableStateFlow(LargoTarjeta.desdeNombre(prefs.getString(CLAVE_LARGO, null)))
    val largoTarjeta: StateFlow<LargoTarjeta> = _largoTarjeta.asStateFlow()

    fun cambiarLargoTarjeta(largo: LargoTarjeta) {
        prefs.edit { putString(CLAVE_LARGO, largo.name) }
        _largoTarjeta.value = largo
    }

    private val _piel = MutableStateFlow(
        PielFeed.entries.firstOrNull { it.name == prefs.getString(CLAVE_PIEL, null) } ?: PielFeed.HILO,
    )

    /** Estilo del feed de Inicio. La pantalla interceptada usa el de la red (RedConocida.piel). */
    val piel: StateFlow<PielFeed> = _piel.asStateFlow()

    fun cambiarPiel(piel: PielFeed) {
        prefs.edit { putString(CLAVE_PIEL, piel.name) }
        _piel.value = piel
    }

    private val _preguntasAutomaticas = MutableStateFlow(prefs.getBoolean(CLAVE_PREGUNTAS_AUTOMATICAS, true))

    /** Mostrar en el feed las preguntas automáticas (PLAN.md, sección 6). Se generan igual. */
    val preguntasAutomaticas: StateFlow<Boolean> = _preguntasAutomaticas.asStateFlow()

    fun cambiarPreguntasAutomaticas(si: Boolean) {
        prefs.edit { putBoolean(CLAVE_PREGUNTAS_AUTOMATICAS, si) }
        _preguntasAutomaticas.value = si
    }

    private val _desfaseDias = MutableStateFlow(prefs.getInt(CLAVE_DESFASE_DIAS, 0))

    /**
     * Solo debug: días que se adelanta el reloj del repaso, para probar los vencimientos sin
     * cambiar la hora del teléfono ([RelojConDesfase]). En release no se usa.
     */
    val desfaseDias: StateFlow<Int> = _desfaseDias.asStateFlow()

    fun cambiarDesfaseDias(dias: Int) {
        val valor = dias.coerceAtLeast(0)
        prefs.edit { putInt(CLAVE_DESFASE_DIAS, valor) }
        _desfaseDias.value = valor
    }

    private companion object {
        const val ARCHIVO = "ajustes"
        const val CLAVE_LARGO = "largo_tarjeta"
        const val CLAVE_PIEL = "piel_feed"
        const val CLAVE_PREGUNTAS_AUTOMATICAS = "preguntas_automaticas"
        const val CLAVE_DESFASE_DIAS = "debug_desfase_dias"
    }
}

/** Solo debug: el reloj del sistema más los días de [Ajustes.desfaseDias]. */
class RelojConDesfase(private val ajustes: Ajustes) : Reloj {
    override fun ahora(): Long = Reloj.SISTEMA.ahora() + ajustes.desfaseDias.value * UN_DIA_MS
    override val zona get() = Reloj.SISTEMA.zona

    private companion object {
        const val UN_DIA_MS = 24 * 60 * 60 * 1000L
    }
}
