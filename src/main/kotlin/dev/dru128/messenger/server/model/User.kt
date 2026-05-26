package dev.dru128.messenger.server.model

import kotlinx.serialization.Serializable

@Serializable
data class User(
    val id: Long,
    val nickname: String,
    val name: String,
)
