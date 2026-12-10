package com.umrani.assistant.sos

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.umrani.assistant.commands.PhoneTasks
import com.umrani.assistant.core.Prefs
import com.umrani.assistant.core.AssistantSession

/**
 * Emergency SOS. Sends an SMS with the current location to every emergency
 * contact saved in settings. SOS deliberately needs no voice recognition
 * check: when help is needed, it just works.
 */
object SosManager {

    /**
     * Triggers the SOS alert and returns a spoken confirmation, or clear
     * guidance when it cannot be sent (no contacts, no SMS permission).
     */
    fun trigger(context: Context): String {
        return try {
            val contacts = parseContacts(Prefs.emergencyContacts)
            if (contacts.isEmpty()) {
                val guidance = "No emergency contacts are saved yet. " +
                    "Please add them in the assistant settings so SOS can alert them."
                AssistantSession.speak(context, guidance)
                return guidance
            }
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                val guidance = "I need SMS permission to send the SOS alert. " +
                    "Please allow it in the app settings."
                AssistantSession.speak(context, guidance)
                return guidance
            }

            val location = if (Prefs.sosSendLocation) lastKnownLocation(context) else null
            val message = buildString {
                append("SOS! I need help.")
                if (location != null) {
                    append(" My location: https://maps.google.com/?q=")
                    append(location.latitude)
                    append(",")
                    append(location.longitude)
                }
            }

            val sms = PhoneTasks.smsManager(context)
            var sent = 0
            val names = mutableListOf<String>()
            for ((name, number) in contacts) {
                try {
                    val parts = sms.divideMessage(message)
                    if (parts.size > 1) {
                        sms.sendMultipartTextMessage(number, null, parts, null, null)
                    } else {
                        sms.sendTextMessage(number, null, message, null, null)
                    }
                    sent++
                    names.add(name)
                } catch (_: Exception) {
                    // Keep trying the remaining contacts.
                }
            }

            val result = if (sent > 0) {
                val where = if (location != null) " with your location" else ""
                "SOS sent$where to ${names.joinToString(", ")}. Help is on the way."
            } else {
                "I could not send the SOS message. Please call for help directly."
            }
            AssistantSession.speak(context, result)
            result
        } catch (e: Exception) {
            val failure = "SOS failed: ${e.message ?: "unknown error"}. Please call for help directly."
            try {
                AssistantSession.speak(context, failure)
            } catch (_: Exception) {
                // Speech is best effort here.
            }
            failure
        }
    }

    /** Parses Prefs.emergencyContacts: "Name|number;Name|number". */
    private fun parseContacts(raw: String): List<Pair<String, String>> {
        return raw.split(";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { entry ->
                val parts = entry.split("|")
                val number = parts.getOrNull(1)?.trim().orEmpty()
                if (number.isEmpty()) {
                    // Tolerate a bare number with no name.
                    val bare = entry.trim()
                    if (PhoneTasks.looksLikeNumber(bare)) Pair(bare, bare) else null
                } else {
                    val name = parts[0].trim().ifEmpty { number }
                    Pair(name, number)
                }
            }
    }

    /** Most recent last-known location from any provider, permission-safe. */
    private fun lastKnownLocation(context: Context): Location? {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return null
        return try {
            val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            var best: Location? = null
            for (provider in manager.getProviders(true)) {
                try {
                    @Suppress("MissingPermission")
                    val candidate = manager.getLastKnownLocation(provider) ?: continue
                    if (best == null || candidate.time > best.time) {
                        best = candidate
                    }
                } catch (_: Exception) {
                    // Provider unavailable; try the next one.
                }
            }
            best
        } catch (_: Exception) {
            null
        }
    }
}
