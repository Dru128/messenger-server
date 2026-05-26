package dev.dru128.messenger.server.protocol

import dev.dru128.messenger.server.model.Credentials
import dev.dru128.messenger.server.model.Message
import dev.dru128.messenger.server.model.UserWithPassword
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement


object PacketConverter {
    object Encoder {
        fun encodeToPacket(packet: PacketWrapper.ServerSendPacket): Result<Packet> {
            return runCatching {
                when (packet) {
                    is PacketWrapper.ServerSendPacket.AuthResult -> buildServerSendPacket(
                        type = Packet.Type.AUTH_RESULT,
                        serializer = PacketWrapper.ServerSendPacket.AuthResult.serializer(),
                        data = packet
                    )
                    is PacketWrapper.ServerSendPacket.ChatListPacket -> buildServerSendPacket(
                        type = Packet.Type.CHAT_LIST,
                        serializer = PacketWrapper.ServerSendPacket.ChatListPacket.serializer(),
                        data = packet
                    )

                    is PacketWrapper.ServerSendPacket.MessagePacket -> buildServerSendPacket(
                        type = Packet.Type.MESSAGE,
                        serializer = Message.serializer(),
                        data = packet.message
                    )
                }
            }
        }

        fun encodeToByteArray(packet: PacketWrapper.ServerSendPacket): Result<ByteArray> {
            return encodeToPacket(packet).map { serverSendPacket ->
                Json.encodeToString(serverSendPacket).toByteArray(Charsets.UTF_8)
            }
        }

        private fun <T> buildServerSendPacket(
            type: Packet.Type,
            serializer: SerializationStrategy<T>,
            data: T,
        ): Packet {
            return Packet(
                type = type,
                data = Json.encodeToJsonElement(serializer, data)
            )
        }
    }

    object Decoder {
        fun decodeToClientSendPacket(byteArray: ByteArray): Result<PacketWrapper.ClientSendPacket> {
            return decodeToPacket(byteArray).fold(
                onSuccess = { packet -> decodeToClientSendPacket(packet) },
                onFailure = { error -> Result.failure(error) }
            )
        }

        fun decodeToClientSendPacket(packet: Packet): Result<PacketWrapper.ClientSendPacket> {
            return when (packet.type) {
                Packet.Type.CREATE_CHAT -> {
                    buildClientSendPacketResult(
                        { memberIds -> PacketWrapper.ClientSendPacket.CreateChatPacket(memberIds) },
                        ListSerializer(String.serializer()),
                        packet.data
                    )
                }
                Packet.Type.LOGININ -> {
                    buildClientSendPacketResult(
                        { credentials -> PacketWrapper.ClientSendPacket.LoginPacket(credentials) },
                        Credentials.serializer(),
                        packet.data
                    )
                }
                Packet.Type.MESSAGE -> {
                    buildClientSendPacketResult(
                        { message -> PacketWrapper.ClientSendPacket.MessagePacket(message) },
                        Message.serializer(),
                        packet.data
                    )
                }
                Packet.Type.REGISTRATION_USER -> {
                    buildClientSendPacketResult(
                        { userWithPassword -> PacketWrapper.ClientSendPacket.RegistrationUserPacket(userWithPassword) },
                        UserWithPassword.serializer(),
                        packet.data
                    )
                }
                else -> {
                    Result.failure(
                        IllegalArgumentException("Client send packet type ${packet.type} is not supported in PacketConverter")
                    )
                }
            }
        }

        fun decodeToPacket(buffer: ByteArray): Result<Packet> {
            return runCatching {
                val strPacket = String(buffer, Charsets.UTF_8)
                Json.decodeFromString<Packet>(strPacket)
            }
        }

        private fun <T> buildClientSendPacketResult(
            clientSendPacket: (T) -> PacketWrapper.ClientSendPacket,
            deserializer: DeserializationStrategy<T>,
            data: JsonElement
        ): Result<PacketWrapper.ClientSendPacket> {
            return runCatching {
                val decodedData = Json.decodeFromJsonElement(
                    deserializer = deserializer,
                    element = data
                )

                clientSendPacket.invoke(decodedData)
            }
        }
    }
}


