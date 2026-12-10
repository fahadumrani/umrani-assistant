package com.umrani.assistant.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.umrani.assistant.IAssistantService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import kotlin.coroutines.resume

/**
 * Thin, crash-safe wrapper around the Shizuku API.
 *
 * Shizuku gives the app shell-level access (started once by the user through
 * wireless debugging or ADB), which is what makes no-touch toggles for
 * Wi-Fi, Bluetooth, hotspot, mobile data, airplane mode and location
 * possible. Every function here fails soft: callers get null/false and fall
 * back to opening the relevant system settings panel.
 */
object ShizukuManager {

    @Volatile
    private var service: IAssistantService? = null

    @Volatile
    private var appContext: Context? = null

    /** Stores the application context so [exec] can be called without one. */
    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            service = if (binder != null && binder.pingBinder()) {
                IAssistantService.Stub.asInterface(binder)
            } else {
                null
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
        }
    }

    /** True when the Shizuku server process is alive and reachable. */
    fun isRunning(): Boolean = try {
        Shizuku.pingBinder()
    } catch (_: Throwable) {
        false
    }

    /** True when the user has granted this app Shizuku permission. */
    fun hasPermission(): Boolean = try {
        isRunning() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) {
        false
    }

    /** Asks Shizuku to show its permission dialog for this app. */
    fun requestPermission(requestCode: Int) {
        try {
            if (isRunning() && !hasPermission()) {
                Shizuku.requestPermission(requestCode)
            }
        } catch (_: Throwable) {
            // Shizuku not running; the caller explains this to the user.
        }
    }

    /**
     * Runs [command] in the shell-privileged user service and returns its
     * output, or null when Shizuku is unavailable for any reason (not
     * running, permission not granted, bind failure, remote error).
     */
    /** Context-free variant; requires [init] to have been called first. */
    suspend fun exec(command: String): String? {
        val ctx = appContext ?: return null
        return exec(ctx, command)
    }

    suspend fun exec(context: Context, command: String): String? {
        init(context)
        if (!hasPermission()) return null
        val svc = obtainService(context) ?: return null
        return try {
            withContext(Dispatchers.IO) { svc.exec(command) }
        } catch (_: Throwable) {
            service = null
            null
        }
    }

    private suspend fun obtainService(context: Context): IAssistantService? {
        service?.let { existing ->
            val alive = try {
                existing.asBinder().pingBinder()
            } catch (_: Throwable) {
                false
            }
            if (alive) return existing
            service = null
        }
        return withTimeoutOrNull(5000) {
            suspendCancellableCoroutine { cont ->
                val args = Shizuku.UserServiceArgs(
                    ComponentName(context.packageName, AssistantUserService::class.java.name)
                )
                    .daemon(false)
                    .processNameSuffix("assistant")
                    .debuggable(false)
                    .version(1)
                val bindConnection = object : ServiceConnection {
                    override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                        connection.onServiceConnected(name, binder)
                        if (cont.isActive) cont.resume(service)
                    }

                    override fun onServiceDisconnected(name: ComponentName?) {
                        connection.onServiceDisconnected(name)
                    }
                }
                try {
                    Shizuku.bindUserService(args, bindConnection)
                } catch (_: Throwable) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }
}
