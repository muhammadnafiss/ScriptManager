package com.mlskin.manager.core

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.mlskin.manager.BuildConfig
import com.mlskin.manager.data.RootCheckResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

object ShizukuBackend {

    const val SHIZUKU_PERMISSION_REQUEST_CODE = 10042

    fun isAvailable(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun hasPermission(): Boolean {
        if (!isAvailable()) return false
        return runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    fun requestPermission() {
        if (!isAvailable()) return
        runCatching {
            Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
        }
    }

    suspend fun exec(context: Context, script: String): ShellResult = withContext(Dispatchers.IO) {
        if (!isAvailable()) {
            return@withContext ShellResult(-1, "", "Shizuku belum berjalan. Buka aplikasi Shizuku lalu aktifkan layanannya.")
        }
        if (!hasPermission()) {
            return@withContext ShellResult(-1, "", "Izin Shizuku belum diberikan. Ketuk 'Cek Ulang' untuk meminta izin Shizuku.")
        }

        val serviceDeferred = CompletableDeferred<IShizukuShellService?>()
        val args = Shizuku.UserServiceArgs(ComponentName(context, ShizukuShellService::class.java))
            .daemon(false)
            .processNameSuffix("shell_service")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)

        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                if (binder != null && binder.pingBinder()) {
                    serviceDeferred.complete(IShizukuShellService.Stub.asInterface(binder))
                } else {
                    serviceDeferred.complete(null)
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                if (!serviceDeferred.isCompleted) {
                    serviceDeferred.complete(null)
                }
            }
        }

        try {
            Shizuku.bindUserService(args, connection)
            val service = withTimeoutOrNull(8_000L) { serviceDeferred.await() }
                ?: return@withContext ShellResult(-1, "", "Gagal terhubung ke Shizuku UserService (timeout).")

            val res = service.execScript(script)
            val code = res.getOrNull(0)?.toIntOrNull() ?: -1
            val out = res.getOrNull(1).orEmpty()
            val err = res.getOrNull(2).orEmpty()
            ShellResult(code, out, err)
        } catch (e: Exception) {
            ShellResult(-1, "", e.message ?: "Error eksekusi Shizuku")
        } finally {
            runCatching { Shizuku.unbindUserService(args, connection, true) }
        }
    }

    suspend fun checkShizukuAndTarget(
        context: Context,
        targetPath: String
    ): RootCheckResult = withContext(Dispatchers.IO) {
        if (!isAvailable()) {
            return@withContext RootCheckResult(
                isRooted = false,
                errorMessage = "Shizuku tidak aktif. Install & jalankan aplikasi Shizuku terlebih dahulu."
            )
        }
        if (!hasPermission()) {
            requestPermission()
            return@withContext RootCheckResult(
                isRooted = false,
                errorMessage = "Izin Shizuku diperlukan. Izinkan popup Shizuku lalu ketuk 'Cek Ulang'."
            )
        }

        val cleanTarget = targetPath.trimEnd('/')
        val check = exec(
            context,
            "if [ -d ${RootShell.quote(cleanTarget)} ]; then echo EXISTS; else echo MISSING; fi"
        )
        val targetExists = check.stdout.contains("EXISTS")

        RootCheckResult(
            isRooted = check.isSuccess,
            suVersion = "Shizuku (Non-Root)",
            targetExists = targetExists,
            errorMessage = when {
                !check.isSuccess -> check.stderr.ifBlank { "Gagal mengakses shell via Shizuku." }
                !targetExists -> "Folder target MLBB tidak ditemukan di path saat ini."
                else -> null
            }
        )
    }
}
