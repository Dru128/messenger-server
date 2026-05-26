package dev.dru128.messenger.server.model

import kotlinx.serialization.Serializable

@Serializable
data class Chat(
    val id: Long,
    val members: List<User>,
    val messages: MutableList<Message>,
)
