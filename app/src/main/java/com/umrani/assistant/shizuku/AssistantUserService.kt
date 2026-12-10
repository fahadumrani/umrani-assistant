package com.umrani.assistant.shizuku

import android.content.Context
import com.umrani.assistant.IAssistantService
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Shizuku user service. This class runs in a separate process with shell
 * (ADB) privileges, which lets the app toggle Wi-Fi, Bluetooth, mobile data
 * and similar settings without any user tap.
 *
 * Shizuku instantiates user services reflectively, so a public no-argument
 * constructor is required; the Context constructor is also supported.
 */
class AssistantUserService : IAssistantService.Stub {

    constructor() : super()

    @Suppress("UNUSED_PARAMETER")
    constructor(context: Context) : super()

    override fun exec(command: String): String {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            // Drain stdout and stderr together so the process cannot block
            // on a full pipe buffer.
            val output = StringBuilder()
            val stdout = BufferedReader(InputStreamReader(process.inputStream))
            val stderr = BufferedReader(InputStreamReader(process.errorStream))
            val errThread = Thread {
                try {
                    var line = stderr.readLine()
                    while (line != null) {
                        synchronized(output) { output.append(line).append('\n') }
                        line = stderr.readLine()
                    }
                } catch (_: Exception) {
                    // Stream closed; nothing more to read.
                }
            }
            errThread.start()
            var line = stdout.readLine()
            while (line != null) {
                synchronized(output) { output.append(line).append('\n') }
                line = stdout.readLine()
            }
            process.waitFor()
            errThread.join(1000)
            val result = output.toString().trim()
            if (result.isEmpty()) "OK" else result
        } catch (e: Exception) {
            "Error: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    override fun destroy() {
        System.exit(0)
    }
}
