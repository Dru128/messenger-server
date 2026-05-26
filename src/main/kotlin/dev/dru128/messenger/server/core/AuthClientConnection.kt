package dev.dru128.messenger.server.core

import dev.dru128.messenger.server.common.Response
import dev.dru128.messenger.server.handlers.LoginHandler
import dev.dru128.messenger.server.logger.ConsoleLogger
import dev.dru128.messenger.server.protocol.PacketConverter
import dev.dru128.messenger.server.protocol.PacketWrapper
import java.io.DataInputStream
import java.io.EOFException
import java.io.DataOutputStream
import java.net.Socket

class AuthClientConnection(val userRepository: UserRepository) {
    fun auth(socket: Socket): Response<Long> {
        val input = DataInputStream(socket.getInputStream())
        val output = DataOutputStream(socket.getOutputStream())
        var authResponse: Response<Long>? = null

        val loginHandler = LoginHandler(
            userRepository = userRepository,
            onAuthResult = { authResult ->
                val encodeResult = PacketConverter.Encoder.encodeToByteArray(authResult)
                encodeResult.fold(
                    onSuccess = { bytes ->
                        val outputLength = bytes.size
                        output.apply {
                            writeInt(outputLength)
                            write(bytes)
                            flush()
                        }

                        authResponse = if (authResult.isSuccess && authResult.userWithPassword != null) {
                            Response.Success(authResult.userWithPassword.user.id)
                        } else {
                            null
                        }
                    },
                    onFailure = { err ->
                        ConsoleLogger.log("AUTH", "Error encode authResult ${err.message}")
                    }
                )
            }
        )

        try {
            while (true) {
                val inputLength = input.readInt()
                val buffer = ByteArray(inputLength)
                input.readFully(buffer)

                PacketConverter.Decoder.decodeToClientSendPacket(buffer).fold(
                    onSuccess = { clientSendPacket ->
                        if (clientSendPacket is PacketWrapper.ClientSendPacket.LoginPacket) {
                            loginHandler.handle(packet = clientSendPacket, userId = -1)
                            authResponse?.let { return it }
                        }
                    },
                    onFailure = { err ->
                        ConsoleLogger.log("AUTH", "Error decode LoginPacket ${err.message}")
                    }
                )
            }
        } catch (_: EOFException) {
            ConsoleLogger.log("AUTH", "Client disconnected before auth completed")
            return Response.Fail("Client disconnected before auth completed")
        }
    }
}
