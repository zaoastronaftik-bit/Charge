package dev.phoenix.power

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private val timeouts = listOf(
    15_000 to "15 секунд",
    30_000 to "30 секунд",
    60_000 to "1 минута",
    120_000 to "2 минуты",
    300_000 to "5 минут",
    600_000 to "10 минут"
)

private data class DisplaySettingsState(
    val brightness: Int,
    val automaticBrightness: Boolean,
    val autoRotate: Boolean,
    val timeout: Int,
    val animationScale: Float
)

private fun readState(context: Context): DisplaySettingsState {
    val r = context.contentResolver
    return DisplaySettingsState(
        brightness = Settings.System.getInt(r, Settings.System.SCREEN_BRIGHTNESS, 128),
        automaticBrightness = Settings.System.getInt(r,
            Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL) ==
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
        autoRotate = Settings.System.getInt(r, Settings.System.ACCELEROMETER_ROTATION, 0) != 0,
        timeout = Settings.System.getInt(r, Settings.System.SCREEN_OFF_TIMEOUT, 30_000),
        animationScale = Settings.Global.getFloat(r, "animator_duration_scale", 1f)
    )
}

@Composable
internal fun DevicePage() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember(context) { mutableStateOf(readState(context)) }
    var canWrite by remember(context) { mutableStateOf(Settings.System.canWrite(context)) }
    var brightnessSlider by remember(context) {
        mutableFloatStateOf(state.brightness.coerceIn(1, 255) * 100f / 255f)
    }
    var timeoutMenu by remember { mutableStateOf(false) }
    var animationBusy by remember { mutableStateOf(false) }
    var rootMessage by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        state = readState(context)
        canWrite = Settings.System.canWrite(context)
        brightnessSlider = state.brightness.coerceIn(1, 255) * 100f / 255f
    }

    val activity = context as? ComponentActivity
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer) }
    }

    fun permission() {
        try {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
            )
        } catch (_: Exception) {
            Toast.makeText(context, "Не удалось открыть управление разрешением", Toast.LENGTH_LONG).show()
        }
    }

    fun applySetting(label: String, block: () -> Boolean) {
        if (!Settings.System.canWrite(context)) {
            permission()
            return
        }
        val ok = try { block() } catch (_: SecurityException) { false }
        refresh()
        Toast.makeText(context, if (ok) "$label: применено" else "$label: изменение отклонено системой",
            Toast.LENGTH_SHORT).show()
    }

    ToolCard("Экран") {
        Text("Реальные системные настройки, не симуляция",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!canWrite) {
            Text("Для управления экраном разреши Charge изменять системные настройки.")
            Button(onClick = ::permission, modifier = Modifier.fillMaxWidth()) {
                Text("Разрешить управление экраном")
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Автояркость", style = MaterialTheme.typography.titleMedium)
                Text("Автоматическая регулировка яркости",
                    style = MaterialTheme.typography.bodySmall)
            }
            Switch(
                checked = state.automaticBrightness,
                onCheckedChange = { enabled ->
                    applySetting("Автояркость") {
                        val target = if (enabled)
                            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                        else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                        Settings.System.putInt(context.contentResolver,
                            Settings.System.SCREEN_BRIGHTNESS_MODE, target) &&
                            Settings.System.getInt(context.contentResolver,
                                Settings.System.SCREEN_BRIGHTNESS_MODE, -1) == target
                    }
                }
            )
        }
        Text("Яркость: ${brightnessSlider.roundToInt()}%")
        Slider(
            value = brightnessSlider,
            onValueChange = { brightnessSlider = it },
            valueRange = 1f..100f,
            enabled = !state.automaticBrightness,
            onValueChangeFinished = {
                val value = (brightnessSlider * 255f / 100f).roundToInt().coerceIn(1, 255)
                applySetting("Яркость") {
                    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value) &&
                        Settings.System.getInt(context.contentResolver,
                            Settings.System.SCREEN_BRIGHTNESS, -1) == value
                }
            }
        )
        HorizontalDivider()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Автоповорот", style = MaterialTheme.typography.titleMedium)
                Text("Автоматическая ориентация экрана",
                    style = MaterialTheme.typography.bodySmall)
            }
            Switch(
                checked = state.autoRotate,
                onCheckedChange = { enabled ->
                    applySetting("Автоповорот") {
                        val value = if (enabled) 1 else 0
                        Settings.System.putInt(context.contentResolver,
                            Settings.System.ACCELEROMETER_ROTATION, value) &&
                            Settings.System.getInt(context.contentResolver,
                                Settings.System.ACCELEROMETER_ROTATION, -1) == value
                    }
                }
            )
        }
        HorizontalDivider()
        Text("Выключать экран через", style = MaterialTheme.typography.titleMedium)
        Box {
            OutlinedButton(onClick = { timeoutMenu = true }, modifier = Modifier.fillMaxWidth()) {
                Text(timeouts.firstOrNull { it.first == state.timeout }?.second ?:
                    "${state.timeout / 1000} секунд")
            }
            DropdownMenu(expanded = timeoutMenu, onDismissRequest = { timeoutMenu = false }) {
                timeouts.forEach { (ms, label) ->
                    DropdownMenuItem(text = { Text(label) }, onClick = {
                        timeoutMenu = false
                        applySetting("Тайм-аут экрана") {
                            Settings.System.putInt(context.contentResolver,
                                Settings.System.SCREEN_OFF_TIMEOUT, ms) &&
                                Settings.System.getInt(context.contentResolver,
                                    Settings.System.SCREEN_OFF_TIMEOUT, -1) == ms
                        }
                    })
                }
            }
        }
    }

    ToolCard("Системные анимации") {
        Text("Изменяет анимации всего Android. Требуется root.",
            style = MaterialTheme.typography.bodySmall)
        Text("Текущая скорость: ${String.format(Locale.ROOT, "%.1f", state.animationScale)}×")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (scale in listOf(0f, .5f, 1f)) {
                OutlinedButton(
                    enabled = !animationBusy,
                    onClick = {
                        animationBusy = true
                        scope.launch {
                            try {
                                val result = RootSystemControls.setAnimationScale(context, scale)
                                rootMessage = result.message
                            } catch (_: Exception) {
                                rootMessage = "Не удалось применить масштаб анимаций"
                            } finally {
                                refresh()
                                animationBusy = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("${String.format(Locale.ROOT, "%.1f", scale)}×") }
            }
        }
        if (animationBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
        rootMessage?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        OutlinedButton(onClick = {
            scope.launch {
                rootMessage = RootSystemControls.checkRoot()
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Проверить root-доступ") }
    }

    ToolCard("Устройство") {
        val am = remember(context) { context.getSystemService(ActivityManager::class.java) }
        var mem by remember { mutableStateOf(ActivityManager.MemoryInfo()) }
        fun refreshMemory() {
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            mem = info
        }
        LaunchedEffect(context) { refreshMemory() }
        Text("${Build.MANUFACTURER} ${Build.MODEL}",
            style = MaterialTheme.typography.titleMedium)
        Text("Android ${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}")
        Text("Процессор: ${Build.SOC_MODEL.takeIf { it.isNotBlank() } ?: Build.HARDWARE}")
        Text("ОЗУ: свободно ${formatRam(mem.availMem)} из ${formatRam(mem.totalMem)}")
        Text("Время работы: ${SystemClock.elapsedRealtime() / 3_600_000} ч")
        OutlinedButton(onClick = ::refreshMemory, modifier = Modifier.fillMaxWidth()) {
            Text("Обновить сведения")
        }
    }
}

private fun formatRam(bytes: Long): String =
    String.format(Locale.ROOT, "%.1f ГБ", bytes / 1_073_741_824.0)

@Composable
private fun ToolCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}
