package dev.dru128.messenger.server.protocol

import dev.dru128.messenger.server.model.Chat
import dev.dru128.messenger.server.model.Credentials
import dev.dru128.messenger.server.model.Message
import dev.dru128.messenger.server.model.UserWithPassword
import kotlinx.serialization.Serializable

sealed interface PacketWrapper {
    sealed interface ServerSendPacket: PacketWrapper {
        @Serializable
        data class MessagePacket(val message: Message): ServerSendPacket
        @Serializable
        data class ChatListPacket(val chats: List<Chat>): ServerSendPacket

        @Serializable
        data class AuthResult(
            val isSuccess: Boolean,
            val message: String? = null,
            val userWithPassword: UserWithPassword? = null,
        ): ServerSendPacket
    }


    sealed interface ClientSendPacket: PacketWrapper {
        data class MessagePacket(val message: Message): ClientSendPacket
        data class LoginPacket(val credentials: Credentials): ClientSendPacket
        data class RegistrationUserPacket(val userWithPassword: UserWithPassword): ClientSendPacket
        data class CreateChatPacket(val memberNicknames: List<String>) : ClientSendPacket
    }
}

