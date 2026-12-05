package com.example.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.cleanCubanNumber
import com.example.ui.components.rememberContactPicker
import com.example.ui.theme.QvaUtilsTheme

/** Se abre al colocar el widget de llamada: tipo (normal, *99, privada), número y nombre opcional. */
class CallWidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setResult(Activity.RESULT_CANCELED)
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val current = CallWidgetStore.load(this, widgetId)

        setContent {
            QvaUtilsTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize().systemBarsPadding(), contentAlignment = Alignment.TopCenter) {
                        var kind by remember { mutableStateOf(current?.kind ?: CallKind.NORMAL) }
                        var number by remember { mutableStateOf(current?.number.orEmpty()) }
                        var label by remember { mutableStateOf(current?.label.orEmpty()) }
                        val pick = rememberContactPicker { raw ->
                            val national = cleanCubanNumber(raw)
                            number = if (national.length == 8) national else raw.filter { it.isDigit() || it == '+' }.take(20)
                        }
                        Column(
                            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                "Widget de llamada",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                CallKind.entries.forEach { k ->
                                    FilterChip(
                                        selected = kind == k,
                                        onClick = { kind = k },
                                        label = { Text(k.title) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            OutlinedTextField(
                                number, { number = it.filter { c -> c.isDigit() || c == '+' }.take(20) },
                                label = { Text("Número") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                supportingText = {
                                    if (kind.prefix.isNotEmpty()) Text("Se marcará: ${kind.prefix}${number}")
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(onClick = pick, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Text("Elegir de mis contactos")
                            }
                            OutlinedTextField(
                                label, { label = it.take(12) }, label = { Text("Nombre en el widget (opcional)") },
                                singleLine = true, modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    if (number.isBlank()) {
                                        Toast.makeText(this@CallWidgetConfigActivity, "Escribe el número", Toast.LENGTH_SHORT).show()
                                    } else {
                                        save(widgetId, CallConfig(kind, number.trim(), label.trim()))
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Añadir widget", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }

    private fun save(widgetId: Int, cfg: CallConfig) {
        CallWidgetStore.save(this, widgetId, cfg)
        CallWidgetProvider.update(this, AppWidgetManager.getInstance(this), widgetId)
        setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }
}
