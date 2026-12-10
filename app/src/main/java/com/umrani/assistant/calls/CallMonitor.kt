package com.umrani.assistant.calls

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.umrani.assistant.core.AssistantSession
import java.util.concurrent.Executors

/**
 * Watches incoming calls and announces the caller aloud so the user can
 * answer or reject by voice ("answer" / "reject") without touching the
 * phone. Answering also turns the speakerphone on for hands-free talk.
 */
object CallMonitor {

    @Volatile
    private var monitoring = false

    @Volatile
    private var lastAnnouncedNumber: String? = null

    /** Starts listening for ringing calls. Safe to call more than once. */
    fun startMonitoring(context: Context) {
        if (monitoring) return
        val appContext = context.applicationContext
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            val telephony = appContext.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) {
                        onState(appContext, state, null)
                    }
                }
                telephony.registerTelephonyCallback(Executors.newSingleThreadExecutor(), callback)
            } else {
                @Suppress("DEPRECATION")
                val listener = object : PhoneStateListener() {
                    @Deprecated("Deprecated in API 31")
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                        onState(appContext, state, phoneNumber)
                    }
                }
                @Suppress("DEPRECATION")
                telephony.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
            }
            monitoring = true
        } catch (_: Exception) {
            // Monitoring is best effort; voice answer still works on demand.
        }
    }

    private fun onState(context: Context, state: Int, phoneNumber: String?) {
        try {
            when (state) {
                TelephonyManager.CALL_STATE_RINGING -> {
                    val number = phoneNumber ?: lastIncomingNumber(context)
                    if (number != null && number == lastAnnouncedNumber) return
                    lastAnnouncedNumber = number
                    val who = number?.let { lookupName(context, it) } ?: number ?: "an unknown number"
                    AssistantSession.speak(context, "Call from $who. Say answer or reject.")
                }
                TelephonyManager.CALL_STATE_IDLE -> lastAnnouncedNumber = null
            }
        } catch (_: Exception) {
            // Never let call monitoring crash the assistant.
        }
    }

    /**
     * On Android 12+ the call-state callback no longer carries the number;
     * it needs the separate READ_CALL_LOG permission. Without it the caller
     * is announced as unknown, which is acceptable.
     */
    private fun lastIncomingNumber(context: Context): String? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        return try {
            context.contentResolver.query(
                android.provider.CallLog.Calls.CONTENT_URI,
                arrayOf(android.provider.CallLog.Calls.NUMBER),
                android.provider.CallLog.Calls.TYPE + " = ?",
                arrayOf(android.provider.CallLog.Calls.INCOMING_TYPE.toString()),
                android.provider.CallLog.Calls.DATE + " DESC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Looks up a contact display name for a number, or null. */
    private fun lookupName(context: Context, number: String): String? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(number)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Answers the ringing call and switches to speakerphone. */
    fun answer(context: Context): String {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return "I need the answer-calls permission to pick up calls. " +
                "Please allow it in the app settings."
        }
        return try {
            val telecom = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            @Suppress("MissingPermission")
            telecom.acceptRingingCall()
            try {
                val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                audio.mode = AudioManager.MODE_IN_CALL
                @Suppress("DEPRECATION")
                audio.isSpeakerphoneOn = true
            } catch (_: Exception) {
                // Speakerphone is a convenience; the call itself matters.
            }
            "Call answered on speakerphone."
        } catch (e: Exception) {
            "I could not answer the call: ${e.message ?: "unknown error"}"
        }
    }

    /** Rejects the ringing call (same system action as ending it). */
    fun reject(context: Context): String = endInternal(context, "Call rejected.")

    /** Ends the current call. */
    fun end(context: Context): String = endInternal(context, "Call ended.")

    private fun endInternal(context: Context, success: String): String {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return "I need the answer-calls permission to end calls. " +
                "Please allow it in the app settings."
        }
        return try {
            val telecom = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            @Suppress("MissingPermission")
            val done = telecom.endCall()
            if (done) success else "There is no call to end right now."
        } catch (e: Exception) {
            "I could not end the call: ${e.message ?: "unknown error"}"
        }
    }
}
