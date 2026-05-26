package dev.dru128.messenger.server.model

import kotlinx.serialization.Serializable

@Serializable
data class Message(
    val id: Long,
    val chatId: Long,
    val senderId: Long,
    val text: String,
)