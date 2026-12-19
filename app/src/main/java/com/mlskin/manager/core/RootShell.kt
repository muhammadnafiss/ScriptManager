package com.mlskin.manager.core

import com.mlskin.manager.data.RootCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter

data class ShellResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String
) {
    val isSuccess: Boolean get() = exitCode == 0
}

object RootShell {

    /**
     * Safely quotes a string for POSIX sh using single quotes.
     */
    fun quote(value: String): String {
        return "'" + value.replace("'", "'\\''") + "'"
    }

    /**
     * Executes a multi-line shell script via `su` stdin so long batch scripts
     * never exceed Android's ARG_MAX limit.
     */
    suspend fun exec(
        script: String,
        useGlobalMountNamespace: Boolean = true
    ): ShellResult = withContext(Dispatchers.IO) {
        if (useGlobalMountNamespace) {
            val mmResult = runSuProcess(listOf("su", "-mm"), script)
            // If `su -mm` is rejected by a root binary that doesn't recognize -mm,
            // fall back transparently to plain `su`.
            if (mmResult.exitCode == 0 || !mmResult.stderr.contains("invalid option", ignoreCase = true)) {
                return@withContext mmResult
            }
        }
        runSuProcess(listOf("su"), script)
    }

    private fun runSuProcess(command: List<String>, script: String): ShellResult {
        return try {
            val process = ProcessBuilder(command)
                .redirectErrorStream(false)
                .start()

            OutputStreamWriter(process.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(script)
                if (!script.endsWith("\n")) {
                    writer.write("\n")
                }
                writer.write("exit $?\n")
                writer.flush()
            }

            val stdout = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            val stderr = BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }
            val code = process.waitFor()
            ShellResult(code, stdout.trim(), stderr.trim())
        } catch (e: Exception) {
            ShellResult(-1, "", e.message ?: "Gagal menjalankan proses su")
        }
    }

    suspend fun installApkSilent(
        apkFilePath: String,
        useGlobalMountNamespace: Boolean
    ): ShellResult = withContext(Dispatchers.IO) {
        val tmpApk = "/data/local/tmp/scriptmanager_update.apk"
        val script = """
            cp -f ${quote(apkFilePath)} ${quote(tmpApk)} &&
            chmod 644 ${quote(tmpApk)} &&
            pm install -r ${quote(tmpApk)}
            rc=$?
            rm -f ${quote(tmpApk)}
            exit ${'$'}rc
        """.trimIndent()
        exec(script, useGlobalMountNamespace)
    }

    suspend fun checkRootAndTarget(
        targetPath: String,
        useGlobalMountNamespace: Boolean
    ): RootCheckResult = withContext(Dispatchers.IO) {
        val idResult = exec("id", useGlobalMountNamespace)
        if (!idResult.isSuccess || !idResult.stdout.contains("uid=0")) {
            return@withContext RootCheckResult(
                isRooted = false,
                errorMessage = idResult.stderr.ifBlank { "Akses root ditolak atau perangkat belum di-root." }
            )
        }

        val verResult = runCatching {
            val proc = ProcessBuilder("su", "-v").redirectErrorStream(true).start()
            val out = BufferedReader(InputStreamReader(proc.inputStream)).use { it.readText().trim() }
            proc.waitFor()
            out
        }.getOrDefault("Root Aktif")

        val cleanTarget = targetPath.trimEnd('/')
        val targetCheck = exec(
            "if [ -d ${quote(cleanTarget)} ]; then echo EXISTS; else echo MISSING; fi",
            useGlobalMountNamespace
        )
        val targetExists = targetCheck.stdout.contains("EXISTS")

        RootCheckResult(
            isRooted = true,
            suVersion = verResult.ifBlank { "Root (uid=0)" },
            targetExists = targetExists,
            errorMessage = if (!targetExists) "Folder target MLBB tidak ditemukan di path saat ini." else null
        )
    }
}
