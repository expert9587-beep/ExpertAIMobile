package com.expertai.mobile.device

sealed class Command {
    data class OpenApp(val name: String) : Command()
    data class Volume(val up: Boolean) : Command()
    data class Flashlight(val on: Boolean) : Command()
    data class OpenSettings(val page: String) : Command()
    object OpenCamera : Command()
    data class Alarm(val hour: Int, val minute: Int) : Command()
    data class Search(val query: String) : Command()
    data class Call(val target: String) : Command()
    data class WhatsApp(val number: String, val message: String) : Command()

    /** Calls and messages are never executed without a yes from the user. */
    val needsConfirmation: Boolean
        get() = this is Call || this is WhatsApp
}

/**
 * Maps a Hinglish/English sentence to a device command.
 * Returns null when the text is not a device command, so it goes to the AI.
 */
object CommandRouter {

    private val alarmRegex = Regex("""(\d{1,2})(?::(\d{2}))?\s*(am|pm|baje|baj)?""")
    private val whatsappRegex = Regex("""(\+?\d[\d\s-]{8,14}\d)\s*(?:ko|par|pe)?\s*(.*)""")
    private val callNumberRegex = Regex("""^(?:call|phone|dial)\s+(\+?\d[\d\s-]{8,14}\d)$""")
    private val messagePrefixRegex = Regex("""^(bolo|likho|bhejo|message|msg)\s*(ki\s*)?""")

    fun parse(raw: String): Command? {
        val t = raw.lowercase().trim()
        return when {
            t.contains("whatsapp") -> parseWhatsApp(t)
            callNumberRegex.matches(t) -> Command.Call(digitsOf(callNumberRegex.find(t)!!.groupValues[1]))
            t.startsWith("call ") -> Command.Call(cleanName(t.removePrefix("call ")))
            t.contains("flash") || t.contains("torch") ->
                Command.Flashlight(!t.containsAny("band", "off", "bujh"))
            t.contains("volume") ->
                Command.Volume(up = !t.containsAny("kam", "low", "down", "decrease", "ghat"))
            t.contains("alarm") -> parseAlarm(t)
            t.contains("camera") -> Command.OpenCamera
            t.containsAny("wifi", "wi-fi", "wi fi") -> Command.OpenSettings("wifi")
            t.contains("bluetooth") -> Command.OpenSettings("bluetooth")
            t.contains("settings") -> Command.OpenSettings("main")
            t.startsWith("search ") -> Command.Search(t.removePrefix("search ").trim())
            t.startsWith("google ") -> Command.Search(t.removePrefix("google ").trim())
            t.startsWith("open ") -> Command.OpenApp(cleanName(t.removePrefix("open ")))
            t.startsWith("kholo ") -> Command.OpenApp(cleanName(t.removePrefix("kholo ")))
            else -> null
        }
    }

    fun describe(cmd: Command): String = when (cmd) {
        is Command.Call -> "${cmd.target} ko call karne ke liye dialer kholun?"
        is Command.WhatsApp -> "WhatsApp par ${cmd.number} ko" +
            (if (cmd.message.isNotBlank()) " \"${cmd.message}\"" else "") +
            " wala message kholun? Send tum karoge."
        else -> ""
    }

    private fun parseWhatsApp(t: String): Command {
        val m = whatsappRegex.find(t) ?: return Command.OpenApp("whatsapp")
        val number = digitsOf(m.groupValues[1])
        val message = m.groupValues[2].trim().replace(messagePrefixRegex, "").trim()
        return Command.WhatsApp(number, message)
    }

    private fun parseAlarm(t: String): Command? {
        val m = alarmRegex.find(t) ?: return null
        var hour = m.groupValues[1].toInt()
        val minute = m.groupValues[2].ifEmpty { "0" }.toInt()
        val meridiem = m.groupValues[3]
        if (meridiem == "pm" && hour < 12) hour += 12
        if (meridiem == "am" && hour == 12) hour = 0
        if (hour !in 0..23 || minute !in 0..59) return null
        return Command.Alarm(hour, minute)
    }

    private fun cleanName(s: String): String =
        s.trim().removeSuffix(" karo").removeSuffix(" kar do").removeSuffix(" karna").trim()

    private fun digitsOf(s: String): String = s.filter { it.isDigit() || it == '+' }

    private fun String.containsAny(vararg words: String): Boolean = words.any { contains(it) }
}
