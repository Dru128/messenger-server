package dev.dru128.messenger.server.protocol

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class Packet(
    val id: Long? = null,
    val type: Type,
    val data: JsonElement,
) {
    enum class Type {
        LOGININ,
        MESSAGE,
        REGISTRATION_USER,
        CREATE_CHAT,
        CHAT_LIST,
        AUTH_RESULT,
//        PING,
    }
}
