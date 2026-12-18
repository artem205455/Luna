package dev.luna.filter

/**
 * Where an incoming chat message came from.
 */
enum class MessageOrigin {
    /** A real player talking in chat: never filtered. */
    PLAYER,

    /** The server console (commands typed in the console, console chat). */
    CONSOLE,

    /** The server itself (broadcasts, vanilla /say, any non-player sender). */
    SERVER,
}
