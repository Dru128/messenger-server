package dev.dru128.messenger.server.handlers

import dev.dru128.messenger.server.common.Response
import dev.dru128.messenger.server.core.UserRepository
import dev.dru128.messenger.server.protocol.PacketWrapper

class RegistrationUserHandler(
    val userRepository: UserRepository,
): PacketHandler<PacketWrapper.ClientSendPacket.RegistrationUserPacket> {
    override fun handle(
        packet: PacketWrapper.ClientSendPacket.RegistrationUserPacket,
        userId: Long
    ) {
        val authResult = when (val response = userRepository.registration(packet.userWithPassword)) {
            is Response.Success -> {
                PacketWrapper.ServerSendPacket.AuthResult(
                    isSuccess = true,
                )
            }
            is Response.Fail -> {
                PacketWrapper.ServerSendPacket.AuthResult(
                    isSuccess = false,
                    message = response.message,
                )
            }
        }
    }
}
