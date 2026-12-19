package com.mlskin.manager.core

import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import kotlin.system.exitProcess

/**
 * Runs inside Shizuku's privileged ADB/shell UserService process.
 */
class ShizukuShellService : IShizukuShellService.Stub() {

    override fun execScript(script: String): Array<String> {
        return try {
            val process = ProcessBuilder("sh")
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
            arrayOf(code.toString(), stdout.trim(), stderr.trim())
        } catch (e: Exception) {
            arrayOf("-1", "", e.message ?: "Gagal menjalankan perintah via Shizuku")
        }
    }

    override fun destroy() {
        exitProcess(0)
    }
}
