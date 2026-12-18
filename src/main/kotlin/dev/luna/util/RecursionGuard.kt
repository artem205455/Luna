package dev.luna.util

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Keeps `/luna` from running itself: a second entry while a dispatch is in
 * progress is refused instead of recursing.
 */
class RecursionGuard {
    private val active = AtomicBoolean(false)

    /**
     * Enters the guarded section.
     *
     * @return true when the caller entered, false when it is already active
     */
    fun enter(): Boolean = active.compareAndSet(false, true)

    /**
     * Leaves the guarded section.
     */
    fun exit() {
        active.set(false)
    }

    val isActive: Boolean
        get() = active.get()
}
