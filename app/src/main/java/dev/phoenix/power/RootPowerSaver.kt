package dev.phoenix.power

import android.content.Context
import android.os.PowerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.TimeUnit

internal data class SaverToggleResult(val success: Boolean, val message: String)

/**
 * Changes the actual Android Battery Saver mode, rather than just updating UI state.
 * Root may be denied by the user or the ROM; in that case the real state is preserved.
 */
internal object RootPowerSaver {
    suspend fun setEnabled(context: Context, enabled: Boolean): SaverToggleResult =
        withContext(Dispatchers.IO) {
            val power = context.applicationContext.getSystemService(PowerManager::class.java)
            val requestedState = if (enabled) "включён" else "выключен"

            if (power.isPowerSaveMode == enabled) {
                return@withContext SaverToggleResult(true, "Энергосбережение уже $requestedState")
            }

            val rootCheck = runAsRoot("id -u")
            if (rootCheck.exitCode != 0 || rootCheck.output.trim() != "0") {
                return@withContext SaverToggleResult(
                    false,
                    "Root недоступен. Предоставь Charge доступ в Magisk или KernelSU."
                )
            }

            val value = if (enabled) "1" else "0"
            // PowerManager service first; Global setting is a compatibility fallback.
            val commands = listOf(
                "cmd power set-mode $value",
                "settings put global low_power $value"
            )

            for (command in commands) {
                runAsRoot(command)
                repeat(6) {
                    if (power.isPowerSaveMode == enabled) {
                        return@withContext SaverToggleResult(true, "Энергосбережение $requestedState")
                    }
                    delay(200)
                }
            }

            SaverToggleResult(
                false,
                "Android не применил режим даже через root. " +
                    "Проверь ограничения прошивки, зарядки или политики устройства."
            )
        }

    private data class ShellResult(val exitCode: Int, val output: String)

    private fun runAsRoot(command: String): ShellResult {
        var process: Process? = null
        return try {
            process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()

            if (!process.waitFor(15, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                ShellResult(-1, "Timeout")
            } else {
                val output = process.inputStream.bufferedReader().use { it.readText() }
                ShellResult(process.exitValue(), output.trim())
            }
        } catch (e: IOException) {
            ShellResult(-1, e.message.orEmpty())
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            ShellResult(-1, "Interrupted")
        } finally {
            process?.destroy()
        }
    }
}
