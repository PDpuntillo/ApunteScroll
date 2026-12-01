package com.apuntescroll.ui.acerca

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.apuntescroll.BuildConfig
import com.apuntescroll.R
import com.apuntescroll.intercepcion.abrirUrl
import com.apuntescroll.ui.componentes.PantallaBase

/**
 * "Acerca de ApunteScroll" (P1, desde Ajustes): versión, qué es, qué pasa con tus datos, la
 * aclaración de marcas (PLAN.md, sección 10.1) y los enlaces a la política de privacidad y a las
 * licencias.
 */
@Composable
fun PantallaAcercaDe(alVolver: () -> Unit, alAbrirLicencias: () -> Unit) {
    val context = LocalContext.current
    val urlPrivacidad = stringResource(R.string.url_privacidad)
    PantallaBase(titulo = stringResource(R.string.acerca_titulo), alVolver = alVolver) { margenes ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(margenes)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
        ) {
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
            )
            Text(
                stringResource(R.string.acerca_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Parrafo(R.string.acerca_que_es)
            Parrafo(R.string.acerca_datos)
            Subtitulo(R.string.acerca_marcas_titulo)
            Parrafo(R.string.acerca_marcas)

            HorizontalDivider(Modifier.padding(top = 16.dp))
            if (urlPrivacidad.isNotEmpty()) {
                Enlace(R.string.acerca_privacidad, R.string.acerca_privacidad_detalle) {
                    if (!abrirUrl(context, urlPrivacidad)) {
                        Toast.makeText(context, R.string.acerca_sin_navegador, Toast.LENGTH_LONG).show()
                    }
                }
            }
            Enlace(R.string.acerca_licencias, R.string.acerca_licencias_detalle, alAbrirLicencias)
        }
    }
}

@Composable
private fun Subtitulo(@StringRes texto: Int) {
    Text(
        stringResource(texto),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp).semantics { heading() },
    )
}

@Composable
private fun Parrafo(@StringRes texto: Int) {
    Text(
        stringResource(texto),
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
    )
}

@Composable
private fun Enlace(@StringRes titulo: Int, @StringRes detalle: Int, alTocar: () -> Unit) {
    ListItem(onClick = alTocar, supportingContent = { Text(stringResource(detalle)) }) {
        Text(stringResource(titulo))
    }
}
