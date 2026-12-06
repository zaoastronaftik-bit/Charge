package dev.phoenix.power

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val dark = isSystemInDarkTheme()
            val context = LocalContext.current
            MaterialTheme(colorScheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)) {
                PowerApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PowerApp() {
    val context = LocalContext.current
    val battery by rememberBattery(context)
    var page by rememberSaveable { mutableIntStateOf(0) }
    var simulated by rememberSaveable { mutableStateOf(false) }
    var demoLevel by rememberSaveable { mutableFloatStateOf(80f) }
    val titles = listOf("Обзор", "Питание", "Лаборатория")
    val icons = listOf(Icons.Filled.Home, Icons.Filled.Settings, Icons.Filled.Info)
    Scaffold(
        topBar = { TopAppBar(title = { Column { Text("Phoenix Power", fontWeight = FontWeight.SemiBold); Text(titles[page], style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } }) },
        bottomBar = { NavigationBar { titles.forEachIndexed { index, label -> NavigationBarItem(selected = page == index, onClick = { page = index }, icon = { Icon(icons[index], contentDescription = null) }, label = { Text(label) }) } } },
    ) { padding ->
        key(page) {
            Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (page) {
                    0 -> Overview(battery)
                    1 -> Controls(context, battery)
                    2 -> Lab(simulated, demoLevel, { simulated = it }, { demoLevel = it }, { simulated = false; demoLevel = 80f }, battery.level)
                }
            }
        }
    }
}

@Composable
private fun Overview(b: BatterySnapshot) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Gauge(b.level, Modifier.size(172.dp))
            Text(b.statusText, style = MaterialTheme.typography.titleMedium)
            Text(b.source, style = MaterialTheme.typography.bodyMedium)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Metric("Температура", b.temperature?.let { String.format(Locale.getDefault(), "%.1f °C", it) } ?: "—", Modifier.weight(1f))
        Metric("Напряжение", b.voltage?.let { "$it мВ" } ?: "—", Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Metric("Ток батареи", b.current?.let { "${(it / 1000.0).roundToInt()} мА" } ?: "—", Modifier.weight(1f))
        Metric("Остаток заряда", b.chargeCounter?.let { "${(it / 1000.0).roundToInt()} мА·ч" } ?: "—", Modifier.weight(1f))
    }
    Section("Энергосбережение") {
        Text(if (b.saver) "Включено" else "Выключено", style = MaterialTheme.typography.titleLarge)
        Text("Фактическое состояние Android", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Controls(context: Context, b: BatterySnapshot) {
    Section("Энергосбережение") {
        Text(if (b.saver) "Режим активен" else "Режим не активен", style = MaterialTheme.typography.titleMedium)
        Text("Управление через системные настройки с учётом действующих политик устройства.")
        Button(onClick = { openSettings(context, Settings.ACTION_BATTERY_SAVER_SETTINGS) }, modifier = Modifier.fillMaxWidth()) { Text("Настройки энергосбережения") }
    }
    Section("Зарядка") {
        Text(b.source, style = MaterialTheme.typography.titleMedium)
        Text("Ограничение максимального заряда, быстрая зарядка и защита аккумулятора зависят от прошивки.")
        OutlinedButton(onClick = { openSettings(context, "android.intent.action.POWER_USAGE_SUMMARY", Settings.ACTION_BATTERY_SAVER_SETTINGS) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть настройки батареи") }
    }
}

@Composable
private fun Lab(enabled: Boolean, level: Float, onEnabled: (Boolean) -> Unit, onLevel: (Float) -> Unit, reset: () -> Unit, actual: Int?) {
    Section("Тестовый заряд") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text("Симуляция", style = MaterialTheme.typography.titleMedium); Text("Только внутри Phoenix Power", style = MaterialTheme.typography.bodySmall) }
            Switch(checked = enabled, onCheckedChange = onEnabled)
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Gauge(if (enabled) level.roundToInt() else actual, Modifier.size(156.dp)) }
        Text("Тестовое значение: ${level.roundToInt()}%")
        Slider(value = level, onValueChange = onLevel, valueRange = 0f..100f, enabled = enabled)
        Text("Реальный заряд: ${actual?.let { "$it%" } ?: "—"}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick = reset, modifier = Modifier.fillMaxWidth()) { Text("Сбросить симуляцию") }
    }
    Text("Тестовое значение не меняет показания Android, физическую зарядку или работу других приложений.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Gauge(level: Int?, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(8.dp)) {
            val width = 11.dp.toPx()
            val inset = width / 2
            val arcSize = Size(size.width - width, size.height - width)
            val position = Offset(inset, inset)
            drawArc(track, -90f, 360f, false, position, arcSize, style = Stroke(width, cap = StrokeCap.Round))
            val sweep = (level ?: 0) * 3.6f
            if (sweep > 0) drawArc(color, -90f, sweep, false, position, arcSize, style = Stroke(width, cap = StrokeCap.Round))
        }
        Text(level?.let { "$it%" } ?: "—", fontSize = 43.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Text(label, style = MaterialTheme.typography.labelMedium); Text(value, style = MaterialTheme.typography.titleLarge) } }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) { Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary); content() } }
}

private fun openSettings(context: Context, vararg actions: String) {
    for (action in actions.toList() + Settings.ACTION_SETTINGS) {
        try { context.startActivity(Intent(action)); return }
        catch (_: ActivityNotFoundException) { }
        catch (_: SecurityException) { }
    }
    Toast.makeText(context, "Не удалось открыть настройки", Toast.LENGTH_SHORT).show()
}
