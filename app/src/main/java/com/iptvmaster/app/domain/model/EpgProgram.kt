package com.iptvmaster.app.domain.model

data class EpgProgram(
    val id: Long = 0L,
    val profileId: Long,
    val epgChannelId: String,
    val title: String,
    val description: String? = null,
    val startTimeMs: Long,
    val endTimeMs: Long,
) {
    fun progressFraction(nowMs: Long): Float {
        if (endTimeMs <= startTimeMs) return 0f
        if (nowMs <= startTimeMs) return 0f
        if (nowMs >= endTimeMs) return 1f
        return ((nowMs - startTimeMs).toFloat() / (endTimeMs - startTimeMs).toFloat()).coerceIn(0f, 1f)
    }
}
