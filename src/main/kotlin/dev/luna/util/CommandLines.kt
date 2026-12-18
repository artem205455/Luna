package dev.luna.util

import java.util.Locale

/**
 * Small helpers for reading the first word of a command line.
 */
object CommandLines {

    /**
     * Returns the command label of a command line: the first word, without a leading
     * slash and without a namespace prefix, lower-cased.
     *
     * `"/minecraft:say hi"` becomes `"say"`, `"  /MUTE  x"` becomes `"mute"`,
     * and a blank line returns an empty string.
     */
    fun label(commandLine: String?): String {
        var line = commandLine?.trim().orEmpty()
        while (line.startsWith("/")) {
            line = line.substring(1).trim()
        }
        if (line.isEmpty()) {
            return ""
        }
        val end = line.indexOfFirst { it.isWhitespace() }.let { if (it < 0) line.length else it }
        val label = line.substring(0, end).lowercase(Locale.ROOT)
        val colon = label.indexOf(':')
        return if (colon >= 0) label.substring(colon + 1) else label
    }

    /**
     * True when the command line invokes the `/luna` command itself.
     */
    fun isLunaCommand(commandLine: String?): Boolean = label(commandLine) == "luna"
}
