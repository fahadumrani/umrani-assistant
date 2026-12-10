package com.umrani.assistant.commands

import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.umrani.assistant.calls.CallMonitor
import com.umrani.assistant.core.ToolHandler
import com.umrani.assistant.core.Tools
import com.umrani.assistant.notify.NotificationStore
import com.umrani.assistant.shizuku.ShizukuManager
import com.umrani.assistant.sos.SosManager
import org.json.JSONObject

/**
 * Central dispatch for every tool in [Tools]. Called by Gemini function
 * calling and by the offline [LocalCommandParser]. Argument names are read
 * flexibly (several common aliases per field) because the model does not
 * always use the exact declared name. This class never throws.
 */
class CommandExecutor(private val context: Context) : ToolHandler {

    override suspend fun execute(name: String, args: JSONObject): String {
        return try {
            when (name) {
                Tools.SET_TORCH -> PhoneTasks.setTorch(context, boolArg(args, true, "on", "enabled", "state", "value"))
                Tools.SET_VOLUME -> PhoneTasks.setVolume(
                    context,
                    intArgOrNull(args, "level", "percent", "percentage", "value", "volume"),
                    stringArgOrNull(args, "direction", "action", "change")
                )
                Tools.SET_BRIGHTNESS -> PhoneTasks.setBrightness(
                    context,
                    intArg(args, 50, "level", "percent", "percentage", "value", "brightness")
                )
                Tools.SET_ALARM -> alarm(args)
                Tools.SET_TIMER -> timer(args)
                Tools.OPEN_APP -> PhoneTasks.openApp(
                    context,
                    stringArg(args, "name", "app", "app_name", "application")
                )
                Tools.CALL_CONTACT -> PhoneTasks.callContact(
                    context,
                    stringArg(args, "name", "contact", "number", "phone", "phone_number", "who")
                )
                Tools.ANSWER_CALL -> CallMonitor.answer(context)
                Tools.REJECT_CALL -> CallMonitor.reject(context)
                Tools.END_CALL -> CallMonitor.end(context)
                Tools.SEND_SMS -> PhoneTasks.sendSms(
                    context,
                    stringArg(args, "name", "contact", "number", "phone", "phone_number", "to", "who"),
                    stringArg(args, "message", "text", "body", "content")
                )
                Tools.READ_NOTIFICATIONS -> NotificationStore.recentSummary()
                Tools.REPLY_NOTIFICATION -> NotificationStore.reply(
                    stringArg(args, "app_or_sender", "app", "sender", "name", "from", "who"),
                    stringArg(args, "message", "text", "reply", "body")
                )
                Tools.SET_WIFI -> setWifi(boolArg(args, true, "on", "enabled", "state", "value"))
                Tools.SET_BLUETOOTH -> setBluetooth(boolArg(args, true, "on", "enabled", "state", "value"))
                Tools.SET_HOTSPOT -> setHotspot(boolArg(args, true, "on", "enabled", "state", "value"))
                Tools.SET_MOBILE_DATA -> setMobileData(boolArg(args, true, "on", "enabled", "state", "value"))
                Tools.SET_AIRPLANE -> setAirplane(boolArg(args, true, "on", "enabled", "state", "value"))
                Tools.SET_LOCATION -> setLocation(boolArg(args, true, "on", "enabled", "state", "value"))
                Tools.PLAY_MUSIC -> PhoneTasks.playMusic(
                    context,
                    stringArg(args, "query", "song", "music", "name", "title", "search")
                )
                Tools.NAVIGATE -> PhoneTasks.navigate(
                    context,
                    stringArg(args, "destination", "place", "location", "address", "to", "query")
                )
                Tools.PRAYER_TIMES -> PhoneTasks.prayerTimes(
                    stringArgOrNull(args, "city", "place", "location")
                )
                Tools.SOS -> SosManager.trigger(context)
                Tools.UNLOCK_PHONE -> "Voice unlock is not available in this build yet. Please unlock with fingerprint or PIN."
                Tools.GENERATE_IMAGE -> "Image generation is not available in this build yet."
                Tools.EXPLAIN_SCREEN -> "Screen explanation is not available in this build yet."
                Tools.SMART_HOME ->
                    "Smart home control is ready, but no smart devices are configured yet. " +
                        "Once devices are added in settings, I will be able to control them."
                Tools.GET_TIME_DATE -> PhoneTasks.timeDate()
                Tools.BATTERY_STATUS -> PhoneTasks.batteryStatus(context)
                else -> "I don't know how to do that yet."
            }
        } catch (e: Exception) {
            "Sorry, that failed: ${e.message ?: "unknown error"}"
        }
    }

    // ------------------------------------------------------------ alarm etc

    private fun alarm(args: JSONObject): String {
        var hour = intArgOrNull(args, "hour", "hours")
        var minute = intArgOrNull(args, "minute", "minutes") ?: 0
        // Accept a combined time string such as "6:30" or "18:45".
        val time = stringArgOrNull(args, "time", "at")
        if (hour == null && time != null) {
            val parts = time.split(":")
            hour = parts.getOrNull(0)?.filter { it.isDigit() }?.toIntOrNull()
            minute = parts.getOrNull(1)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
            val lower = time.lowercase()
            if (hour != null && lower.contains("pm") && hour < 12) hour += 12
            if (hour != null && lower.contains("am") && hour == 12) hour = 0
        }
        val h = hour ?: return "What time should I set the alarm for?"
        return PhoneTasks.setAlarm(context, h, minute, stringArgOrNull(args, "label", "message", "name"))
    }

    private fun timer(args: JSONObject): String {
        val seconds = intArgOrNull(args, "seconds", "second")
        val minutes = intArgOrNull(args, "minutes", "minute")
        val duration = intArgOrNull(args, "duration", "length", "value")
        val total = when {
            seconds != null && minutes != null -> minutes * 60 + seconds
            seconds != null -> seconds
            minutes != null -> minutes * 60
            duration != null -> duration
            else -> return "For how long should I set the timer?"
        }
        return PhoneTasks.setTimer(context, total, stringArgOrNull(args, "label", "message", "name"))
    }

    // ------------------------------------------- Shizuku toggles + fallback

    private suspend fun shizuku(command: String): Boolean {
        // A null result means Shizuku is unavailable; any output (even an
        // error line from the shell) means the command was attempted.
        val result = ShizukuManager.exec(context, command) ?: return false
        return !result.startsWith("Error:")
    }

    private fun openSettings(action: String): Boolean {
        return try {
            context.startActivity(
                Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun setWifi(on: Boolean): String {
        if (shizuku(if (on) "svc wifi enable" else "svc wifi disable")) {
            return if (on) "Wi-Fi is on." else "Wi-Fi is off."
        }
        openSettings(Settings.Panel.ACTION_WIFI)
        return "Shizuku is not available, so I opened the Wi-Fi panel. " +
            "Please tap once to turn Wi-Fi " + if (on) "on." else "off."
    }

    private suspend fun setBluetooth(on: Boolean): String {
        if (shizuku(if (on) "svc bluetooth enable" else "svc bluetooth disable")) {
            return if (on) "Bluetooth is on." else "Bluetooth is off."
        }
        if (on) {
            val opened = try {
                context.startActivity(
                    Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                true
            } catch (_: Exception) {
                openSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
            }
            return if (opened) {
                "Shizuku is not available, so I opened the Bluetooth prompt. Please tap Allow once."
            } else {
                "I could not open Bluetooth settings."
            }
        }
        openSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
        return "Shizuku is not available, so I opened Bluetooth settings. Please tap once to turn it off."
    }

    private suspend fun setHotspot(on: Boolean): String {
        val command = if (on) {
            "cmd wifi start-softap UmraniHotspot wpa2 umrani1234"
        } else {
            "cmd wifi stop-softap"
        }
        if (shizuku(command)) {
            return if (on) {
                "Hotspot is on. Network name UmraniHotspot, password umrani1234."
            } else {
                "Hotspot is off."
            }
        }
        openSettings(Settings.ACTION_WIRELESS_SETTINGS)
        return "Shizuku is not available, so I opened wireless settings. " +
            "Please tap once to turn the hotspot " + if (on) "on." else "off."
    }

    private suspend fun setMobileData(on: Boolean): String {
        if (shizuku(if (on) "svc data enable" else "svc data disable")) {
            return if (on) "Mobile data is on." else "Mobile data is off."
        }
        openSettings(Settings.ACTION_DATA_ROAMING_SETTINGS)
        return "Shizuku is not available, so I opened mobile network settings. " +
            "Please tap once to turn mobile data " + if (on) "on." else "off."
    }

    private suspend fun setAirplane(on: Boolean): String {
        val value = if (on) "1" else "0"
        val command = "settings put global airplane_mode_on $value; " +
            "am broadcast -a android.intent.action.AIRPLANE_MODE --ez state ${if (on) "true" else "false"}"
        if (shizuku(command)) {
            return if (on) "Airplane mode is on." else "Airplane mode is off."
        }
        openSettings(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
        return "Shizuku is not available, so I opened airplane mode settings. " +
            "Please tap once to turn it " + if (on) "on." else "off."
    }

    private suspend fun setLocation(on: Boolean): String {
        // location_mode 3 = high accuracy (GPS + network), 0 = off.
        if (shizuku("settings put secure location_mode " + if (on) "3" else "0")) {
            return if (on) "Location is on." else "Location is off."
        }
        openSettings(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        return "Shizuku is not available, so I opened location settings. " +
            "Please tap once to turn location " + if (on) "on." else "off."
    }

    // --------------------------------------------------------- arg helpers

    private fun stringArg(args: JSONObject, vararg keys: String): String =
        stringArgOrNull(args, *keys) ?: ""

    private fun stringArgOrNull(args: JSONObject, vararg keys: String): String? {
        for (key in keys) {
            if (args.has(key) && !args.isNull(key)) {
                val value = args.optString(key, "").trim()
                if (value.isNotEmpty()) return value
            }
        }
        return null
    }

    private fun intArg(args: JSONObject, default: Int, vararg keys: String): Int =
        intArgOrNull(args, *keys) ?: default

    private fun intArgOrNull(args: JSONObject, vararg keys: String): Int? {
        for (key in keys) {
            if (args.has(key) && !args.isNull(key)) {
                val raw = args.opt(key)
                when (raw) {
                    is Number -> return raw.toInt()
                    is String -> raw.filter { it.isDigit() || it == '-' }
                        .toIntOrNull()?.let { return it }
                }
            }
        }
        return null
    }

    private fun boolArg(args: JSONObject, default: Boolean, vararg keys: String): Boolean {
        for (key in keys) {
            if (args.has(key) && !args.isNull(key)) {
                val raw = args.opt(key)
                when (raw) {
                    is Boolean -> return raw
                    is Number -> return raw.toInt() != 0
                    is String -> {
                        val v = raw.trim().lowercase()
                        if (v in listOf("true", "on", "yes", "enable", "enabled", "1", "open", "start")) return true
                        if (v in listOf("false", "off", "no", "disable", "disabled", "0", "close", "stop")) return false
                    }
                }
            }
        }
        return default
    }
}
