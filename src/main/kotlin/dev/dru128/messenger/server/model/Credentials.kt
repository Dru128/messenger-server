package dev.dru128.messenger.server.model

import kotlinx.serialization.Serializable

@Serializable
data class Credentials(
    val login: String,
    val password: String,
)