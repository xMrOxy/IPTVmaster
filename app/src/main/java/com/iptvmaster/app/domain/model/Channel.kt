package com.iptvmaster.app.domain.model

data class Channel(
    val id: Long,
    val profileId: Long,
    val num: Int,
    val name: String,
    val streamUrl: String,
    val logoUrl: String? = null,
    val categoryId: String,
    val epgChannelId: String? = null,
    val hasArchive: Boolean = false,
)
