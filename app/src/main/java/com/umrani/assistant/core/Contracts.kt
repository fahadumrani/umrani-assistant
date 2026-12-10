package com.umrani.assistant.core

import org.json.JSONObject

/**
 * Executes a named phone action requested by Gemini (function calling) or by
 * the offline command parser. Returns a short human-readable result string
 * that is spoken back / sent to Gemini as the function response.
 */
interface ToolHandler {
    suspend fun execute(name: String, args: JSONObject): String
}

/** Canonical tool names shared by Gemini declarations and the executor. */
object Tools {
    const val SET_TORCH = "set_torch"
    const val SET_VOLUME = "set_volume"
    const val SET_BRIGHTNESS = "set_brightness"
    const val SET_ALARM = "set_alarm"
    const val SET_TIMER = "set_timer"
    const val OPEN_APP = "open_app"
    const val CALL_CONTACT = "call_contact"
    const val ANSWER_CALL = "answer_call"
    const val REJECT_CALL = "reject_call"
    const val END_CALL = "end_call"
    const val SEND_SMS = "send_sms"
    const val READ_NOTIFICATIONS = "read_notifications"
    const val REPLY_NOTIFICATION = "reply_notification"
    const val SET_WIFI = "set_wifi"
    const val SET_BLUETOOTH = "set_bluetooth"
    const val SET_HOTSPOT = "set_hotspot"
    const val SET_MOBILE_DATA = "set_mobile_data"
    const val SET_AIRPLANE = "set_airplane_mode"
    const val SET_LOCATION = "set_location"
    const val PLAY_MUSIC = "play_music"
    const val NAVIGATE = "navigate"
    const val PRAYER_TIMES = "prayer_times"
    const val SOS = "sos"
    const val UNLOCK_PHONE = "unlock_phone"
    const val GENERATE_IMAGE = "generate_image"
    const val EXPLAIN_SCREEN = "explain_screen"
    const val SMART_HOME = "smart_home"
    const val GET_TIME_DATE = "get_time_date"
    const val BATTERY_STATUS = "battery_status"
}
