package com.garmentiva.core

enum class ReminderStatus { PLANNED, RUNNING, PAUSED, COMPLETED, CANCELLED }

/** An app reminder, never a report of appliance state. All transitions are explicit. */
data class Reminder(
    val durationMinutes: Int = 60,
    val endsAt: Long? = null,
    val pausedRemaining: Long? = null,
    val completed: Boolean = false,
    val cancelled: Boolean = false
) {
    init {
        require(durationMinutes in 1..1440)
        require(!completed || !cancelled)
        require(endsAt == null || endsAt >= 0)
        require(pausedRemaining == null || pausedRemaining in 0..MAX_REMAINING)
        require(pausedRemaining == null || endsAt == null)
    }
    val status: ReminderStatus get() = when {
        completed -> ReminderStatus.COMPLETED
        cancelled -> ReminderStatus.CANCELLED
        pausedRemaining != null -> ReminderStatus.PAUSED
        endsAt != null -> ReminderStatus.RUNNING
        else -> ReminderStatus.PLANNED
    }
    fun remaining(now: Long): Long {
        require(now >= 0)
        return when (status) {
            ReminderStatus.RUNNING -> (endsAt!! - now).coerceAtLeast(0)
            ReminderStatus.PAUSED -> pausedRemaining!!
            else -> 0
        }
    }
    fun start(now: Long): Reminder {
        require(status == ReminderStatus.PLANNED && now >= 0)
        return copy(endsAt = Math.addExact(now, durationMinutes * 60_000L))
    }
    fun pause(now: Long): Reminder {
        require(status == ReminderStatus.RUNNING)
        val remaining = remaining(now)
        require(remaining in 1..MAX_REMAINING)
        return copy(endsAt = null, pausedRemaining = remaining)
    }
    fun resume(now: Long): Reminder {
        require(status == ReminderStatus.PAUSED && now >= 0 && pausedRemaining!! > 0)
        return copy(endsAt = Math.addExact(now, pausedRemaining), pausedRemaining = null)
    }
    fun extend(now: Long, minutes: Int): Reminder {
        require(status in setOf(ReminderStatus.RUNNING, ReminderStatus.PAUSED))
        require(minutes in 1..1440)
        val remaining = Math.addExact(remaining(now), minutes * 60_000L)
        require(remaining <= MAX_REMAINING)
        return if (status == ReminderStatus.PAUSED) copy(pausedRemaining = remaining)
        else copy(endsAt = Math.addExact(now, remaining))
    }
    fun cancel(): Reminder {
        require(status in setOf(ReminderStatus.PLANNED, ReminderStatus.RUNNING, ReminderStatus.PAUSED))
        return copy(endsAt = null, pausedRemaining = null, cancelled = true)
    }
    fun complete(): Reminder {
        require(status in setOf(ReminderStatus.RUNNING, ReminderStatus.PAUSED))
        return copy(endsAt = null, pausedRemaining = null, completed = true)
    }
    companion object { const val MAX_REMAINING = 86_400_000L }
}
