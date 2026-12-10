package com.umrani.assistant.commands

import com.umrani.assistant.core.Tools
import org.json.JSONObject

/**
 * Offline keyword parser for the most common commands, in English and basic
 * Roman Urdu. Used when there is no internet connection (and as a fast path
 * before asking Gemini). Returns the tool name with its arguments, or null
 * when nothing matches confidently.
 */
object LocalCommandParser {

    fun parse(text: String): Pair<String, JSONObject>? {
        val raw = text.trim()
        if (raw.isEmpty()) return null
        val t = raw.lowercase()
            .replace(Regex("[.!?,]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        // ---- SOS first: it must never be shadowed by another rule. ----
        if (t == "sos" || t.contains("sos") || t.contains("madad") ||
            t.contains("help me") || t.contains("emergency")
        ) {
            return Tools.SOS to JSONObject()
        }

        // ---- torch / flashlight ----
        if (t.contains("torch") || t.contains("flashlight") || t.contains("flash light")) {
            val on = !isOff(t)
            return Tools.SET_TORCH to JSONObject().put("on", on)
        }

        // ---- Wi-Fi / Bluetooth ----
        if (t.contains("wifi") || t.contains("wi-fi") || t.contains("wi fi")) {
            return Tools.SET_WIFI to JSONObject().put("on", !isOff(t))
        }
        if (t.contains("bluetooth")) {
            return Tools.SET_BLUETOOTH to JSONObject().put("on", !isOff(t))
        }
        if (t.contains("hotspot")) {
            return Tools.SET_HOTSPOT to JSONObject().put("on", !isOff(t))
        }
        if (t.contains("airplane") || t.contains("flight mode")) {
            return Tools.SET_AIRPLANE to JSONObject().put("on", !isOff(t))
        }
        if (t.contains("mobile data") || t.contains("data on") || t.contains("data off") ||
            t.contains("internet on") || t.contains("internet off")
        ) {
            return Tools.SET_MOBILE_DATA to JSONObject().put("on", !isOff(t))
        }
        if (t.contains("location") || t.contains("gps")) {
            if (t.contains("on") || t.contains("off") || t.contains("band") || t.contains("khol")) {
                return Tools.SET_LOCATION to JSONObject().put("on", !isOff(t))
            }
        }

        // ---- call answer / reject ----
        if (t.contains("answer") && t.contains("call") ||
            t == "answer" || t.contains("call uthao") || t.contains("call receive")
        ) {
            return Tools.ANSWER_CALL to JSONObject()
        }
        if ((t.contains("reject") || t.contains("decline") || t.contains("cut")) && t.contains("call") ||
            t.contains("call kaato") || t.contains("call kato")
        ) {
            return Tools.REJECT_CALL to JSONObject()
        }

        // ---- alarm: "set alarm for 6:30", "alarm 6 baje", "alarm 6:30 am" ----
        if (t.contains("alarm")) {
            val time = parseClockTime(t)
            if (time != null) {
                return Tools.SET_ALARM to JSONObject()
                    .put("hour", time.first)
                    .put("minute", time.second)
            }
        }

        // ---- timer: "timer 5 minutes", "5 minute ka timer" ----
        if (t.contains("timer")) {
            val minutes = Regex("""(\d+)\s*(minute|min)""").find(t)
                ?.groupValues?.get(1)?.toIntOrNull()
            val seconds = Regex("""(\d+)\s*(second|sec)""").find(t)
                ?.groupValues?.get(1)?.toIntOrNull()
            val total = (minutes ?: 0) * 60 + (seconds ?: 0)
            if (total > 0) {
                return Tools.SET_TIMER to JSONObject().put("seconds", total)
            }
        }

        // ---- volume ----
        if (t.contains("volume") || t.contains("awaz") || t.contains("awaaz")) {
            val percent = Regex("""(\d{1,3})\s*(percent|%)""").find(t)
                ?.groupValues?.get(1)?.toIntOrNull()
            if (percent != null) {
                return Tools.SET_VOLUME to JSONObject().put("level", percent.coerceIn(0, 100))
            }
            val direction = when {
                t.contains("up") || t.contains("increase") || t.contains("barhao") ||
                    t.contains("badhao") || t.contains("tez") || t.contains("zyada") -> "up"
                t.contains("down") || t.contains("decrease") || t.contains("kam") ||
                    t.contains("low") -> "down"
                t.contains("mute") || t.contains("silent") || t.contains("band") -> "mute"
                t.contains("full") || t.contains("max") -> "max"
                else -> null
            }
            if (direction != null) {
                return Tools.SET_VOLUME to JSONObject().put("direction", direction)
            }
        }

        // ---- brightness ----
        if (t.contains("brightness") || t.contains("roshni")) {
            val percent = Regex("""(\d{1,3})""").find(t)?.groupValues?.get(1)?.toIntOrNull()
            if (percent != null) {
                return Tools.SET_BRIGHTNESS to JSONObject().put("level", percent.coerceIn(0, 100))
            }
        }

        // ---- battery / time / prayer ----
        if (t.contains("battery")) {
            return Tools.BATTERY_STATUS to JSONObject()
        }
        if (t.contains("prayer") || t.contains("namaz") || t.contains("salah")) {
            return Tools.PRAYER_TIMES to JSONObject()
        }
        if (t.contains("what time") || t.contains("time kya") || t.contains("kitne baje") ||
            t.contains("kitnay bajay") || t == "time" || t.contains("date kya") ||
            t.contains("aaj ki date")
        ) {
            return Tools.GET_TIME_DATE to JSONObject()
        }

        // ---- notifications ----
        if (t.contains("notification")) {
            return Tools.READ_NOTIFICATIONS to JSONObject()
        }

        // ---- call <name>: "call Ahmed", "Ahmed ko call karo" ----
        val koCall = Regex("""^(.+?)\s+ko\s+(call|phone)\s*(karo|kar|lagao)?$""").find(t)
        if (koCall != null) {
            val who = koCall.groupValues[1].trim()
            if (who.isNotEmpty()) return Tools.CALL_CONTACT to JSONObject().put("name", who)
        }
        val callPrefix = Regex("""^(call|phone)\s+(.+)$""").find(t)
        if (callPrefix != null) {
            val who = callPrefix.groupValues[2]
                .removeSuffix(" ko").removeSuffix(" karo").trim()
            if (who.isNotEmpty()) return Tools.CALL_CONTACT to JSONObject().put("name", who)
        }

        // ---- open <app>: "open WhatsApp", "WhatsApp kholo" ----
        val kholo = Regex("""^(.+?)\s+(kholo|open karo|chala do|chalao)$""").find(t)
        if (kholo != null) {
            val app = kholo.groupValues[1].trim()
            if (app.isNotEmpty()) return Tools.OPEN_APP to JSONObject().put("name", app)
        }
        val openPrefix = Regex("""^(open|launch|start)\s+(.+)$""").find(t)
        if (openPrefix != null) {
            val app = openPrefix.groupValues[2].removeSuffix(" app").trim()
            if (app.isNotEmpty()) return Tools.OPEN_APP to JSONObject().put("name", app)
        }

        return null
    }

    /** True when the phrase asks to switch something off (English/Roman Urdu). */
    private fun isOff(t: String): Boolean {
        return t.contains("off") || t.contains("band") || t.contains("disable") ||
            t.contains("stop") || t.contains("close")
    }

    /**
     * Extracts an hour/minute pair from phrases like "6:30", "6 baje",
     * "6:30 am", "18:45". Returns null when no time is present.
     */
    private fun parseClockTime(t: String): Pair<Int, Int>? {
        val colon = Regex("""(\d{1,2}):(\d{2})\s*(am|pm)?""").find(t)
        if (colon != null) {
            var hour = colon.groupValues[1].toIntOrNull() ?: return null
            val minute = colon.groupValues[2].toIntOrNull() ?: 0
            hour = applyAmPm(hour, colon.groupValues[3], t)
            return hour.coerceIn(0, 23) to minute.coerceIn(0, 59)
        }
        val baje = Regex("""(\d{1,2})\s*(baje|bajay|o'clock|am|pm)""").find(t)
        if (baje != null) {
            var hour = baje.groupValues[1].toIntOrNull() ?: return null
            hour = applyAmPm(hour, baje.groupValues[2], t)
            return hour.coerceIn(0, 23) to 0
        }
        val plain = Regex("""alarm\D*(\d{1,2})\b""").find(t)
        if (plain != null) {
            var hour = plain.groupValues[1].toIntOrNull() ?: return null
            hour = applyAmPm(hour, "", t)
            return hour.coerceIn(0, 23) to 0
        }
        return null
    }

    private fun applyAmPm(hour: Int, marker: String, wholeText: String): Int {
        val pm = marker == "pm" || wholeText.contains("shaam") || wholeText.contains("raat")
        val am = marker == "am" || wholeText.contains("subah") || wholeText.contains("subha")
        return when {
            pm && hour < 12 -> hour + 12
            am && hour == 12 -> 0
            else -> hour
        }
    }
}
