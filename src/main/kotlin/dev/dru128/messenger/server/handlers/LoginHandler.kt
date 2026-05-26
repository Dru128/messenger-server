package dev.dru128.messenger.server.handlers

import dev.dru128.messenger.server.common.Response
import dev.dru128.messenger.server.core.UserRepository
import dev.dru128.messenger.server.model.UserWithPassword
import dev.dru128.messenger.server.protocol.PacketWrapper

class LoginHandler(
    val userRepository: UserRepository,
    val onAuthResult: (PacketWrapper.ServerSendPacket.AuthResult) -> Unit,
): PacketHandler<PacketWrapper.ClientSendPacket.LoginPacket> {
    override fun handle(
        packet: PacketWrapper.ClientSendPacket.LoginPacket,
        userId: Long
    ) {
        val authResult = when (val response = userRepository.loginIn(packet.credentials)) {
            is Response.Success -> {
                PacketWrapper.ServerSendPacket.AuthResult(
                    isSuccess = true,
                    userWithPassword = UserWithPassword(
                        user = response.data,
                        password = packet.credentials.password,
                    )
                )
            }
            is Response.Fail -> {
                PacketWrapper.ServerSendPacket.AuthResult(
                    isSuccess = false,
                    message = response.message,
                )
            }
        }

        onAuthResult.invoke(authResult)
    }
}
