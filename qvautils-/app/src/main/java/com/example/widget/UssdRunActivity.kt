package com.example.widget

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.UssdParser
import com.example.data.UssdQuery
import com.example.data.UssdResult
import com.example.qvaApp
import com.example.ui.theme.QvaUtilsTheme

private enum class Phase { Confirm, Running, Done }

/**
 * Ejecuta el USSD de un widget y muestra la respuesta en un cuadro flotante.
 * Las operaciones que cuestan saldo piden confirmación antes de enviarse.
 */
class UssdRunActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val code = intent.getStringExtra(EXTRA_CODE)
        if (code.isNullOrBlank()) {
            finish()
            return
        }
        val label = intent.getStringExtra(EXTRA_LABEL) ?: code
        val confirm = intent.getBooleanExtra(EXTRA_CONFIRM, false)
        setContent {
            QvaUtilsTheme { RunDialog(code, label, confirm, onClose = { finish() }) }
        }
    }

    companion object {
        private const val EXTRA_CODE = "code"
        private const val EXTRA_LABEL = "label"
        private const val EXTRA_CONFIRM = "confirm"

        fun intent(context: Context, code: String, label: String, confirm: Boolean): Intent =
            Intent(context, UssdRunActivity::class.java)
                .putExtra(EXTRA_CODE, code)
                .putExtra(EXTRA_LABEL, label)
                .putExtra(EXTRA_CONFIRM, confirm)
    }
}

@Composable
private fun RunDialog(code: String, label: String, confirm: Boolean, onClose: () -> Unit) {
    val app = LocalContext.current.qvaApp
    var phase by remember { mutableStateOf(if (confirm) Phase.Confirm else Phase.Running) }
    var message by remember { mutableStateOf("") }

    // La SIM se lee una sola vez, al abrir, para que el texto y la ejecución coincidan.
    val sim = remember { app.simManager.refresh(); app.simManager.activeSim.value }
    val simText = remember {
        val total = app.simManager.availableSims.value.size
        if (total > 1) QvaUtilsWidgetProvider.simLabel(sim, total) else null
    }

    LaunchedEffect(phase) {
        if (phase != Phase.Running) return@LaunchedEffect
        when (val result = app.ussdRepository.executeUssd(code, sim.subscriptionId)) {
            is UssdResult.Success -> {
                message = result.rawResponse
                if (code == UssdQuery.SALDO.code && app.settings.autoWidgetSync.value) {
                    val parsed = UssdParser.parseSaldo(result.rawResponse)
                    QvaUtilsWidgetProvider.pushData(
                        app, parsed.saldo, parsed.datos, parsed.voz,
                        QvaUtilsWidgetProvider.simLabel(sim, app.simManager.availableSims.value.size)
                    )
                }
            }
            is UssdResult.Error -> message = result.message
        }
        phase = Phase.Done
    }

    when (phase) {
        Phase.Confirm -> AlertDialog(
            onDismissRequest = onClose,
            title = { Text("¿Ejecutar «$label»?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (app.settings.showUssdCodes.value) Text("Código: $code")
                    if (simText != null) Text("Línea: $simText")
                    Text("Puede descontar saldo de tu cuenta.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { phase = Phase.Running }) { Text("Ejecutar") } },
            dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } }
        )

        Phase.Running -> AlertDialog(
            onDismissRequest = {},
            title = { Text(label) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                    Text(if (simText != null) "Consultando con $simText…" else "Consultando…")
                }
            },
            confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } }
        )

        Phase.Done -> AlertDialog(
            onDismissRequest = onClose,
            title = { Text(label) },
            text = {
                Text(
                    message,
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                )
            },
            confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } }
        )
    }
}
