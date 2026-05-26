package dev.dru128.messenger.server.model

import kotlinx.serialization.Serializable

@Serializable
data class UserWithPassword(
    val user: User,
    val password: String,
)
