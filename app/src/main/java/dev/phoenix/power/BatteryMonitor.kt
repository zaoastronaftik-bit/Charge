package dev.phoenix.power

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.repeatOnLifecycle

internal data class BatterySnapshot(
    val level: Int? = null,
    val temperature: Float? = null,
    val voltage: Int? = null,
    val current: Int? = null,
    val chargeCounter: Int? = null,
    val plugged: Int = 0,
    val status: Int = BatteryManager.BATTERY_STATUS_UNKNOWN,
    val saver: Boolean = false,
) {
    val source: String get() = when {
        plugged and BatteryManager.BATTERY_PLUGGED_AC != 0 -> "Сетевой адаптер"
        plugged and BatteryManager.BATTERY_PLUGGED_USB != 0 -> "USB"
        plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS != 0 -> "Беспроводная зарядка"
        plugged != 0 -> "Внешнее питание"
        else -> "От аккумулятора"
    }
    val statusText: String get() = when (status) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "Заряжается"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "Разряжается"
        BatteryManager.BATTERY_STATUS_FULL -> "Полностью заряжен"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Не заряжается"
        else -> "Неизвестно"
    }
}

@Composable
internal fun rememberBattery(context: Context): State<BatterySnapshot> {
    val app = context.applicationContext
    val manager = remember(app) { app.getSystemService(BatteryManager::class.java) }
    val power = remember(app) { app.getSystemService(PowerManager::class.java) }
    val batteryIntent = remember(app) { java.util.concurrent.atomic.AtomicReference<Intent?>(null) }
    val snapshot = remember(app) { mutableStateOf(BatterySnapshot()) }
    val scope = rememberCoroutineScope()
    val lifecycle = (context as? LifecycleOwner)?.lifecycle

    // BatteryManager and PowerManager may call system services; never poll them on the UI thread.
    suspend fun refresh() {
        val intent = batteryIntent.get()
        val updated = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 0) ?: 0
            val rawLevel = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            fun property(id: Int): Int? =
                manager.getIntProperty(id).takeUnless { it == Int.MIN_VALUE }
            BatterySnapshot(
                level = if (scale > 0 && rawLevel >= 0) (rawLevel * 100 / scale).coerceIn(0, 100) else null,
                temperature = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
                    ?.takeUnless { it == Int.MIN_VALUE }?.div(10f),
                voltage = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)?.takeIf { it > 0 },
                current = property(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW),
                chargeCounter = property(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER),
                plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0,
                status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
                    ?: BatteryManager.BATTERY_STATUS_UNKNOWN,
                saver = power.isPowerSaveMode,
            )
        }
        // Compose compares immutable snapshots and skips equivalent updates.
        snapshot.value = updated
    }

    DisposableEffect(app) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == Intent.ACTION_BATTERY_CHANGED) batteryIntent.set(intent)
                scope.launch { refresh() }
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED).apply {
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        @Suppress("DEPRECATION")
        val sticky = if (android.os.Build.VERSION.SDK_INT >= 33) {
            app.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            app.registerReceiver(receiver, filter)
        }
        if (sticky != null) batteryIntent.set(sticky)
        scope.launch { refresh() }
        onDispose { app.unregisterReceiver(receiver) }
    }

    LaunchedEffect(app, lifecycle) {
        lifecycle?.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                refresh()
                delay(5000)
            }
        }
    }
    return snapshot
}
