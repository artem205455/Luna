package dev.luna.util

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RecursionGuardTest {

    @Test
    fun secondEntryIsRefusedUntilExit() {
        val guard = RecursionGuard()
        assertFalse(guard.isActive)
        assertTrue(guard.enter())
        assertTrue(guard.isActive)
        assertFalse(guard.enter())
        guard.exit()
        assertFalse(guard.isActive)
        assertTrue(guard.enter())
        guard.exit()
    }
}
