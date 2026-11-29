package com.iptvmaster.app.domain.model

data class Category(
    val id: String,
    val profileId: Long,
    val type: MediaType,
    val name: String,
    val sortOrder: Int = 0,
)
