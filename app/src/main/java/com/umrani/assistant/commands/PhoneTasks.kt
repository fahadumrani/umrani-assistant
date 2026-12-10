package com.umrani.assistant.commands

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/**
 * Direct phone actions that need no special privilege. Every function
 * returns a short human-readable result string and never throws: missing
 * permissions and missing apps are reported as plain guidance instead.
 */
object PhoneTasks {

    // ---------------------------------------------------------------- torch

    fun setTorch(context: Context, on: Boolean): String {
        return try {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return "This phone has no camera flash to use as a torch."
            manager.setTorchMode(cameraId, on)
            if (on) "Torch is on." else "Torch is off."
        } catch (e: Exception) {
            "I could not change the torch: ${e.message ?: "unknown error"}"
        }
    }

    // --------------------------------------------------------------- volume

    /**
     * Sets or steps the media volume (and the ring volume too, when a
     * direction is given). [level] is a percentage 0-100; [direction] is
     * "up", "down", "max" or "mute".
     */
    fun setVolume(context: Context, level: Int?, direction: String?): String {
        return try {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val streams = if (direction != null) {
                listOf(AudioManager.STREAM_MUSIC, AudioManager.STREAM_RING)
            } else {
                listOf(AudioManager.STREAM_MUSIC)
            }
            var percent = -1
            for (stream in streams) {
                val max = audio.getStreamMaxVolume(stream)
                val current = audio.getStreamVolume(stream)
                val target = when {
                    level != null -> (level.coerceIn(0, 100) * max + 50) / 100
                    direction == "up" -> (current + max / 5 + 1).coerceAtMost(max)
                    direction == "down" -> (current - max / 5 - 1).coerceAtLeast(0)
                    direction == "max" -> max
                    direction == "mute" -> 0
                    else -> current
                }
                audio.setStreamVolume(stream, target, 0)
                if (stream == AudioManager.STREAM_MUSIC && max > 0) {
                    percent = target * 100 / max
                }
            }
            if (percent >= 0) "Volume is now $percent percent." else "Volume changed."
        } catch (e: Exception) {
            "I could not change the volume: ${e.message ?: "unknown error"}"
        }
    }

    // ----------------------------------------------------------- brightness

    fun setBrightness(context: Context, level: Int): String {
        return try {
            if (!Settings.System.canWrite(context)) {
                val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
                    .setData(Uri.parse("package:" + context.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return "I need permission to change system settings. " +
                    "I have opened the settings page; please allow it once, then ask me again."
            }
            val value = (level.coerceIn(0, 100) * 255 + 50) / 100
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                value.coerceIn(1, 255)
            )
            "Brightness is now ${level.coerceIn(0, 100)} percent."
        } catch (e: Exception) {
            "I could not change the brightness: ${e.message ?: "unknown error"}"
        }
    }

    // -------------------------------------------------------- alarm / timer

    fun setAlarm(context: Context, hour: Int, minute: Int, label: String?): String {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
                putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                if (!label.isNullOrBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, label)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            val shown = String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
            "Alarm set for $shown" + if (!label.isNullOrBlank()) " ($label)." else "."
        } catch (e: Exception) {
            "I could not set the alarm. No clock app may be available."
        }
    }

    fun setTimer(context: Context, seconds: Int, label: String?): String {
        return try {
            val safe = seconds.coerceIn(1, 24 * 60 * 60)
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, safe)
                putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                if (!label.isNullOrBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, label)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            val minutes = safe / 60
            val rest = safe % 60
            val spoken = when {
                minutes > 0 && rest > 0 -> "$minutes minutes and $rest seconds"
                minutes > 0 -> "$minutes minutes"
                else -> "$rest seconds"
            }
            "Timer set for $spoken."
        } catch (e: Exception) {
            "I could not set the timer. No clock app may be available."
        }
    }

    // -------------------------------------------------------------- open app

    fun openApp(context: Context, name: String): String {
        return try {
            val query = name.trim().lowercase(Locale.US)
            if (query.isEmpty()) return "Which app should I open?"
            val pm = context.packageManager
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val apps = pm.queryIntentActivities(launcherIntent, 0)
            var bestPackage: String? = null
            var bestLabel: String? = null
            var bestScore = -1
            for (info in apps) {
                val label = info.loadLabel(pm).toString()
                val pkg = info.activityInfo.packageName
                val labelLower = label.lowercase(Locale.US)
                val score = when {
                    labelLower == query -> 100
                    labelLower.startsWith(query) -> 80
                    labelLower.contains(query) -> 60
                    query.contains(labelLower) && labelLower.length >= 3 -> 50
                    pkg.lowercase(Locale.US).contains(query.replace(" ", "")) -> 40
                    else -> -1
                }
                if (score > bestScore) {
                    bestScore = score
                    bestPackage = pkg
                    bestLabel = label
                }
            }
            val pkg = bestPackage ?: return "I could not find an app called $name on this phone."
            val launch = pm.getLaunchIntentForPackage(pkg)
                ?: return "I found ${bestLabel ?: name}, but it cannot be opened directly."
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            "Opening ${bestLabel ?: name}."
        } catch (e: Exception) {
            "I could not open $name: ${e.message ?: "unknown error"}"
        }
    }

    // --------------------------------------------------------- call and SMS

    /** True when the text looks like a phone number rather than a name. */
    fun looksLikeNumber(text: String): Boolean {
        val cleaned = text.trim().replace(" ", "").replace("-", "")
        return cleaned.matches(Regex("""\+?\d{5,15}"""))
    }

    /**
     * Resolves a contact display name to a phone number using a LIKE match.
     * Returns Pair(displayName, number), or null when nothing matches or the
     * contacts permission is missing.
     */
    fun resolveContact(context: Context, name: String): Pair<String, String>? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        return try {
            val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            context.contentResolver.query(
                uri,
                projection,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?",
                arrayOf("%" + name.trim() + "%"),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val display = cursor.getString(0) ?: name
                    val number = cursor.getString(1) ?: return null
                    Pair(display, number)
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun callContact(context: Context, nameOrNumber: String): String {
        return try {
            val target = nameOrNumber.trim()
            if (target.isEmpty()) return "Whom should I call?"
            val number: String
            val who: String
            if (looksLikeNumber(target)) {
                number = target
                who = target
            } else {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
                    != PackageManager.PERMISSION_GRANTED
                ) {
                    return "I need contacts permission to find $target. " +
                        "Please allow it in the app settings, or tell me the number."
                }
                val found = resolveContact(context, target)
                    ?: return "I could not find a contact called $target."
                who = found.first
                number = found.second
            }
            val canCall = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
                PackageManager.PERMISSION_GRANTED
            val intent = Intent(
                if (canCall) Intent.ACTION_CALL else Intent.ACTION_DIAL,
                Uri.parse("tel:" + Uri.encode(number))
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            if (canCall) "Calling $who." else "I have opened the dialer for $who; please tap call."
        } catch (e: Exception) {
            "I could not start the call: ${e.message ?: "unknown error"}"
        }
    }

    fun sendSms(context: Context, nameOrNumber: String, message: String): String {
        return try {
            val target = nameOrNumber.trim()
            if (target.isEmpty()) return "Whom should I send the message to?"
            if (message.isBlank()) return "What should the message say?"
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                return "I need SMS permission to send messages. Please allow it in the app settings."
            }
            val number: String
            val who: String
            if (looksLikeNumber(target)) {
                number = target
                who = target
            } else {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
                    != PackageManager.PERMISSION_GRANTED
                ) {
                    return "I need contacts permission to find $target. " +
                        "Please allow it in the app settings, or tell me the number."
                }
                val found = resolveContact(context, target)
                    ?: return "I could not find a contact called $target."
                who = found.first
                number = found.second
            }
            val sms = smsManager(context)
            val parts = sms.divideMessage(message)
            if (parts.size > 1) {
                sms.sendMultipartTextMessage(number, null, parts, null, null)
            } else {
                sms.sendTextMessage(number, null, message, null, null)
            }
            "Message sent to $who."
        } catch (e: Exception) {
            "I could not send the message: ${e.message ?: "unknown error"}"
        }
    }

    @Suppress("DEPRECATION")
    fun smsManager(context: Context): SmsManager {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            SmsManager.getDefault()
        }
    }

    // ----------------------------------------------------- music / navigate

    fun playMusic(context: Context, query: String): String {
        val q = query.trim()
        if (q.isEmpty()) return "What should I play?"
        return try {
            val encoded = URLEncoder.encode(q, "UTF-8")
            val youtube = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=$encoded")
            ).apply {
                setPackage("com.google.android.youtube")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(youtube)
            } catch (_: Exception) {
                // YouTube app missing; fall back to the browser.
                val browser = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/results?search_query=$encoded")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(browser)
            }
            "Searching YouTube for $q."
        } catch (e: Exception) {
            "I could not open YouTube: ${e.message ?: "unknown error"}"
        }
    }

    fun navigate(context: Context, destination: String): String {
        val dest = destination.trim()
        if (dest.isEmpty()) return "Where should I navigate to?"
        return try {
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("google.navigation:q=" + Uri.encode(dest))
            ).apply {
                setPackage("com.google.android.apps.maps")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
                val geo = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("geo:0,0?q=" + Uri.encode(dest))
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(geo)
            }
            "Navigating to $dest."
        } catch (e: Exception) {
            "I could not open maps: ${e.message ?: "unknown error"}"
        }
    }

    // --------------------------------------------------------- prayer times

    /**
     * Approximate prayer times computed locally from the sun's position.
     * Coordinates are Karachi (24.86, 67.00), Fajr and Isha use an 18 degree
     * depression angle, and Asr uses shadow factor 1 (Shafi'i). Results are
     * close to published Karachi tables but should be treated as approximate.
     */
    fun prayerTimes(city: String?): String {
        return try {
            val latitude = 24.86
            val longitude = 67.00
            val timeZone = 5.0 // Pakistan Standard Time, UTC+5, no daylight saving.

            val now = Calendar.getInstance()
            val year = now.get(Calendar.YEAR)
            val month = now.get(Calendar.MONTH) + 1
            val day = now.get(Calendar.DAY_OF_MONTH)

            // Julian day number for today (at noon, close enough for this).
            val a = (14 - month) / 12
            val y = year + 4800 - a
            val m = month + 12 * a - 3
            val julian = day + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
            val d = julian - 2451545.0

            fun rad(deg: Double) = Math.toRadians(deg)
            fun deg(radValue: Double) = Math.toDegrees(radValue)
            fun fixAngle(angle: Double): Double {
                var value = angle % 360.0
                if (value < 0) value += 360.0
                return value
            }
            fun fixHour(hour: Double): Double {
                var value = hour % 24.0
                if (value < 0) value += 24.0
                return value
            }

            // Sun position (compact PrayTimes-style calculation).
            val g = fixAngle(357.529 + 0.98560028 * d)
            val q = fixAngle(280.459 + 0.98564736 * d)
            val eclipticLongitude = fixAngle(
                q + 1.915 * sin(rad(g)) + 0.020 * sin(rad(2 * g))
            )
            val obliquity = 23.439 - 0.00000036 * d
            var rightAscension = deg(
                atan2(cos(rad(obliquity)) * sin(rad(eclipticLongitude)), cos(rad(eclipticLongitude)))
            ) / 15.0
            rightAscension = fixHour(rightAscension)
            val declination = deg(asin(sin(rad(obliquity)) * sin(rad(eclipticLongitude))))
            val equationOfTime = q / 15.0 - rightAscension

            val dhuhr = fixHour(12.0 + timeZone - longitude / 15.0 - equationOfTime)

            // Hours from solar noon until the sun is [angle] degrees below
            // the horizon (a negative angle means above the horizon).
            fun sunAngleTime(angle: Double): Double {
                val cosHour = (-sin(rad(angle)) - sin(rad(declination)) * sin(rad(latitude))) /
                    (cos(rad(declination)) * cos(rad(latitude)))
                return deg(acos(cosHour.coerceIn(-1.0, 1.0))) / 15.0
            }

            val fajr = fixHour(dhuhr - sunAngleTime(18.0))
            val sunrise = fixHour(dhuhr - sunAngleTime(0.833))
            val asrAltitude = deg(
                atan(1.0 / (1.0 + tan(rad(abs(latitude - declination)))))
            )
            val asr = fixHour(dhuhr + sunAngleTime(-asrAltitude))
            val maghrib = fixHour(dhuhr + sunAngleTime(0.833))
            val isha = fixHour(dhuhr + sunAngleTime(18.0))

            fun format(hourValue: Double): String {
                val totalMinutes = floor(fixHour(hourValue) * 60.0 + 0.5).toInt()
                var h = (totalMinutes / 60) % 24
                val minute = totalMinutes % 60
                val suffix = if (h >= 12) "PM" else "AM"
                h = h % 12
                if (h == 0) h = 12
                return String.format(Locale.US, "%d:%02d %s", h, minute, suffix)
            }

            val place = if (city.isNullOrBlank()) "Karachi" else city.trim()
            val note = if (place.equals("Karachi", ignoreCase = true)) {
                ""
            } else {
                " (computed for Karachi coordinates)"
            }
            "Prayer times for $place today$note, approximate: " +
                "Fajr ${format(fajr)}, Sunrise ${format(sunrise)}, " +
                "Dhuhr ${format(dhuhr)}, Asr ${format(asr)}, " +
                "Maghrib ${format(maghrib)}, Isha ${format(isha)}."
        } catch (e: Exception) {
            "I could not calculate prayer times: ${e.message ?: "unknown error"}"
        }
    }

    // ------------------------------------------------------ battery / clock

    fun batteryStatus(context: Context): String {
        return try {
            val manager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val level = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            val charging = manager.isCharging
            when {
                level < 0 -> "I could not read the battery level."
                charging -> "Battery is $level percent and charging."
                else -> "Battery is $level percent and not charging."
            }
        } catch (e: Exception) {
            "I could not read the battery: ${e.message ?: "unknown error"}"
        }
    }

    fun timeDate(): String {
        val format = SimpleDateFormat("EEEE, d MMMM yyyy, h:mm a", Locale.US)
        return "It is " + format.format(Date()) + "."
    }
}
