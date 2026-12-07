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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val dark = isSystemInDarkTheme()
            val context = LocalContext.current
            var palette by rememberSaveable { mutableIntStateOf(0) }
            val scheme = when (palette) {
                1 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                else -> if (dark) darkColorScheme(
                    primary = Color(0xFFB8C6FF), onPrimary = Color(0xFF20306A),
                    primaryContainer = Color(0xFF354580), onPrimaryContainer = Color(0xFFDCE1FF),
                    secondary = Color(0xFFC1C5DD), secondaryContainer = Color(0xFF42465A),
                    onSecondaryContainer = Color(0xFFDEE1F9),
                    background = Color(0xFF121318), onBackground = Color(0xFFE4E2E9),
                    surface = Color(0xFF121318), onSurface = Color(0xFFE4E2E9),
                    surfaceVariant = Color(0xFF444650), onSurfaceVariant = Color(0xFFC6C5D0),
                    surfaceContainer = Color(0xFF1E2027), surfaceContainerHigh = Color(0xFF292B33),
                    outline = Color(0xFF90919C)
                ) else lightColorScheme(
                    primary = Color(0xFF4D5DA8), onPrimary = Color.White,
                    primaryContainer = Color(0xFFDCE1FF), onPrimaryContainer = Color(0xFF07164D),
                    secondary = Color(0xFF595D72), secondaryContainer = Color(0xFFDEE1F9),
                    onSecondaryContainer = Color(0xFF171B2C),
                    background = Color(0xFFF9F9FF), onBackground = Color(0xFF191B22),
                    surface = Color(0xFFF9F9FF), onSurface = Color(0xFF191B22),
                    surfaceVariant = Color(0xFFE2E1EC), onSurfaceVariant = Color(0xFF45464F),
                    surfaceContainer = Color(0xFFEDEDF5), surfaceContainerHigh = Color(0xFFE6E6EF),
                    outline = Color(0xFF767680)
                )
            }
            MaterialTheme(colorScheme = scheme, shapes = Shapes(
                small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(20.dp),
                large = RoundedCornerShape(28.dp), extraLarge = RoundedCornerShape(32.dp)
            )) {
                PowerApp(palette == 1) { palette = if (it) 1 else 0 }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PowerApp(dynamic: Boolean, onDynamic: (Boolean) -> Unit) {
    val context = LocalContext.current
    val battery by rememberBattery(context)
    val scope = rememberCoroutineScope()
    var saverBusy by remember { mutableStateOf(false) }
    val onSaverChange: (Boolean) -> Unit = { enabled ->
        if (!saverBusy) {
            saverBusy = true
            scope.launch {
                try {
                    val result = RootPowerSaver.setEnabled(context, enabled)
                    Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                } catch (_: Exception) {
                    Toast.makeText(context, "Не удалось изменить режим энергосбережения", Toast.LENGTH_LONG).show()
                } finally {
                    saverBusy = false
                }
            }
        }
    }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var simulated by rememberSaveable { mutableStateOf(false) }
    var demoLevel by rememberSaveable { mutableFloatStateOf(80f) }
    val titles = listOf("Обзор", "Питание", "Лаборатория")
    val icons = listOf(Icons.Filled.Home, Icons.Filled.Settings, Icons.Filled.Info)
    Scaffold(
        topBar = { TopAppBar(title = { Column { Text("Phoenix Power", fontWeight = FontWeight.SemiBold); Text(titles[page], style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } }) },
        bottomBar = { NavigationBar { titles.forEachIndexed { index, label -> NavigationBarItem(selected = page == index, onClick = { page = index }, icon = { Icon(icons[index], contentDescription = null) }, label = { Text(label) }) } } },
    ) { padding ->
        AnimatedContent(
            targetState = page,
            modifier = Modifier.fillMaxSize().padding(padding),
            transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                (fadeIn(tween(220)) + slideInHorizontally(tween(280)) { it / 10 * direction })
                    .togetherWith(fadeOut(tween(120)) + slideOutHorizontally(tween(220)) { -it / 12 * direction })
            },
            label = "navigation"
        ) { currentPage ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (currentPage) {
                    0 -> Overview(context, battery, saverBusy, onSaverChange)
                    1 -> Controls(context, battery, saverBusy, onSaverChange)
                    2 -> {
                        Lab(simulated, demoLevel, { simulated = it }, { demoLevel = it }, { simulated = false; demoLevel = 80f }, battery.level)
                        Section("Оформление") {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Цвета обоев", style = MaterialTheme.typography.titleMedium)
                                    Text("Material You / системная палитра", style = MaterialTheme.typography.bodySmall)
                                }
                                CheckedSwitch(dynamic, onDynamic)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Overview(context: Context, b: BatterySnapshot, saverBusy: Boolean, onSaverChange: (Boolean) -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Gauge(b.level, Modifier.size(172.dp))
            Text(b.statusText, style = MaterialTheme.typography.titleMedium)
            Text(b.source, style = MaterialTheme.typography.bodyMedium)
        }
    }
    Section("Энергосбережение") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                AnimatedContent(targetState = b.saver, label = "power saver status") { active ->
                    Text(if (active) "Включено" else "Выключено", style = MaterialTheme.typography.titleLarge)
                }
                Text("Фактическое состояние Android · переключение через root", style = MaterialTheme.typography.bodySmall)
            }
            CheckedSwitch(b.saver, if (saverBusy) null else onSaverChange)
        }
        if (saverBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
        OutlinedButton(onClick = { openSettings(context, Settings.ACTION_BATTERY_SAVER_SETTINGS) }, modifier = Modifier.fillMaxWidth()) {
            Text("Системные настройки")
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
}

@Composable
private fun Controls(context: Context, b: BatterySnapshot, saverBusy: Boolean, onSaverChange: (Boolean) -> Unit) {
    Section("Энергосбережение") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (b.saver) "Режим активен" else "Режим не активен", style = MaterialTheme.typography.titleMedium)
                Text("Состояние системы", style = MaterialTheme.typography.bodySmall)
            }
            CheckedSwitch(b.saver, if (saverBusy) null else onSaverChange)
        }
        Text("Включение и выключение через root; результат проверяется по состоянию Android.")
        if (saverBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
        OutlinedButton(onClick = { openSettings(context, Settings.ACTION_BATTERY_SAVER_SETTINGS) }, modifier = Modifier.fillMaxWidth()) { Text("Системные настройки энергосбережения") }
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
            CheckedSwitch(enabled, onEnabled)
        }
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Предпросмотр строки состояния", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                    val shown = if (enabled) level.roundToInt() else actual
                    AnimatedContent(targetState = shown, label = "preview percent") { value ->
                        Text(value?.let { "$it%" } ?: "—", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.width(6.dp))
                    val fill by animateFloatAsState((shown ?: 0) / 100f, tween(200), label = "battery icon fill")
                    val ink = MaterialTheme.colorScheme.onSurface
                    Canvas(Modifier.size(25.dp, 14.dp)) {
                        val stroke = 1.5.dp.toPx()
                        val body = size.width - 4.dp.toPx()
                        drawRoundRect(ink, size = Size(body, size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()), style = Stroke(stroke))
                        drawRoundRect(ink, topLeft = Offset(stroke * 1.5f, stroke * 1.5f), size = Size((body - stroke * 3).coerceAtLeast(0f) * fill, (size.height - stroke * 3).coerceAtLeast(0f)), cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx()))
                        drawRoundRect(ink, topLeft = Offset(body + 1.dp.toPx(), size.height * .3f), size = Size(3.dp.toPx(), size.height * .4f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx()))
                    }
                }
            }
        }
        Text("Тестовое значение: ${level.roundToInt()}%")
        Slider(value = level, onValueChange = onLevel, valueRange = 0f..100f, enabled = enabled)
        Text("Реальный заряд: ${actual?.let { "$it%" } ?: "—"}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick = reset, modifier = Modifier.fillMaxWidth()) { Text("Сбросить симуляцию") }
    }
    Text("Тестовое значение не меняет показания Android, физическую зарядку или работу других приложений.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Gauge(level: Int?, modifier: Modifier = Modifier) {
    val color by animateColorAsState(MaterialTheme.colorScheme.primary, tween(300), label = "gauge color")
    val progress by animateFloatAsState((level ?: 0) * 3.6f, tween(600), label = "gauge progress")
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(8.dp)) {
            val width = 11.dp.toPx()
            val inset = width / 2
            val arcSize = Size(size.width - width, size.height - width)
            val position = Offset(inset, inset)
            drawArc(track, -90f, 360f, false, position, arcSize, style = Stroke(width, cap = StrokeCap.Round))
            val sweep = progress
            if (sweep > 0) drawArc(color, -90f, sweep, false, position, arcSize, style = Stroke(width, cap = StrokeCap.Round))
        }
        AnimatedContent(targetState = level, transitionSpec = { fadeIn(tween(200)).togetherWith(fadeOut(tween(120))) }, label = "charge value") { value ->
            Text(value?.let { "$it%" } ?: "—", fontSize = 43.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Text(label, style = MaterialTheme.typography.labelMedium); Text(value, style = MaterialTheme.typography.titleLarge) } }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth().animateContentSize(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) { Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary); content() } }
}

@Composable
private fun CheckedSwitch(checked: Boolean, onChange: ((Boolean) -> Unit)?) {
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        thumbContent = {
            Icon(
                imageVector = if (checked) Icons.Filled.Check else Icons.Filled.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize)
            )
        }
    )
}

private fun openSettings(context: Context, vararg actions: String) {
    for (action in actions.toList() + Settings.ACTION_SETTINGS) {
        try { context.startActivity(Intent(action)); return }
        catch (_: ActivityNotFoundException) { }
        catch (_: SecurityException) { }
    }
    Toast.makeText(context, "Не удалось открыть настройки", Toast.LENGTH_SHORT).show()
}
