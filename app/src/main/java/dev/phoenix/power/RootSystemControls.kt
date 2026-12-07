package dev.phoenix.power

import android.content.Context
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import kotlin.math.abs

internal data class RootOperationResult(val success: Boolean, val message: String)

internal object RootSystemControls {
    suspend fun checkRoot(): String = withContext(Dispatchers.IO) {
        if (runRoot("id -u")) "Root предоставлен приложению Charge"
        else "Root недоступен: проверь разрешение Charge в Magisk/KernelSU."
    }

    suspend fun setAnimationScale(context: Context, scale: Float): RootOperationResult =
        withContext(Dispatchers.IO) {
            if (scale !in listOf(0f, .5f, 1f)) {
                return@withContext RootOperationResult(false, "Недопустимый масштаб")
            }
            if (!runRoot("id -u")) {
                return@withContext RootOperationResult(false,
                    "Root не предоставлен Charge в Magisk или KernelSU.")
            }
            val value = scale.toString()
            val command = listOf(
                "settings put global window_animation_scale $value",
                "settings put global transition_animation_scale $value",
                "settings put global animator_duration_scale $value"
            ).joinToString(" && ")
            val executed = runRoot(command)
            val keys = listOf("window_animation_scale",
                "transition_animation_scale", "animator_duration_scale")
            val verified = keys.all { key ->
                abs(Settings.Global.getFloat(context.contentResolver, key, -1f) - scale) < .01f
            }
            RootOperationResult(executed && verified,
                if (executed && verified) "Масштаб анимаций изменён на ${scale}×"
                else "Android отклонил изменение масштаба анимаций")
        }

    /**
     * Android developer option: keep the display on while AC, USB or wireless
     * power is connected. Does not bypass device administration policies.
     */
    suspend fun setStayAwakeWhileCharging(context: Context, enabled: Boolean): RootOperationResult =
        withContext(Dispatchers.IO) {
            if (!runRoot("id -u")) {
                return@withContext RootOperationResult(
                    false, "Для управления режимом требуется root-доступ Charge."
                )
            }
            val desired = if (enabled) 7 else 0
            val applied = runRoot("settings put global stay_on_while_plugged_in $desired")
            val actual = Settings.Global.getInt(
                context.contentResolver, Settings.Global.STAY_ON_WHILE_PLUGGED_IN, -1
            )
            val verified = actual == desired
            RootOperationResult(
                applied && verified,
                if (applied && verified) {
                    if (enabled) "Экран будет оставаться включённым при зарядке"
                    else "Постоянное включение экрана при зарядке отключено"
                } else {
                    "Прошивка не приняла настройку. Текущее значение: $actual"
                }
            )
        }

    private fun runRoot(command: String): Boolean {
        var process: Process? = null
        return try {
            process = ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
            if (!process.waitFor(10, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                false
            } else if (process.exitValue() != 0) {
                false
            } else {
                if (command == "id -u") process.inputStream.bufferedReader().use {
                    it.readText().trim() == "0"
                } else true
            }
        } catch (_: Exception) {
            false
        } finally {
            process?.destroy()
        }
    }
}
