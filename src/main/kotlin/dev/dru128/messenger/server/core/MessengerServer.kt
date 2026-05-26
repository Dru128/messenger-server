package dev.dru128.messenger.server.core

import dev.dru128.messenger.server.common.Response
import dev.dru128.messenger.server.core.chats.ChatRepository
import dev.dru128.messenger.server.logger.ConsoleLogger
import dev.dru128.messenger.server.protocol.PacketWrapper
import java.net.InetAddress
import java.net.ServerSocket


interface ClientSender {
    fun sendPacket(clientId: Long, packet: PacketWrapper.ServerSendPacket): Boolean
    fun sendPacket(packets: Map<Long, PacketWrapper.ServerSendPacket>): Boolean
}
class MessengerServer(
    var config: MessengerServerConfig,
    val userRepository: UserRepository,
    val chatRepository: ChatRepository,
): ClientSender {
    var state = State.TURNED_OFF
        private set

    val clientConnections = mutableMapOf<Long, ClientConnection>()

    fun start() {
        state = State.INIT

        ConsoleLogger.log("SERVER_START", "config: port=${config.port}")
        meetClients()

        state = State.WORK
    }

    private fun meetClients() {
        val serverSocket = ServerSocket(config.port)
        while (true) {
            val clientSocket = serverSocket.accept()
            ConsoleLogger.log("NEW_CONNECTION", "Client connected: ${clientSocket.inetAddress.hostAddress}")

            Thread {
                val authClientConnection = AuthClientConnection(userRepository)
                when (val authResult = authClientConnection.auth(clientSocket)) {
                    is Response.Success -> {
                        val userId = authResult.data
                        ConsoleLogger.log("AUTH", "user is auth, id=$userId")

                        clientConnections[userId]?.close()
                        var currentConnection: ClientConnection? = null
                        val clientConnection = ClientConnection(
                            clientId = userId,
                            socket = clientSocket,
                            clientSender = this,
                            closeConnection = {
                                if (clientConnections[userId] === currentConnection) {
                                    clientConnections.remove(userId)
                                }
                            },
                            userRepository = userRepository,
                            chatRepository = chatRepository,
                        )

                        currentConnection = clientConnection
                        clientConnections[userId] = clientConnection
                    }
                    is Response.Fail -> {
                        ConsoleLogger.log("AUTH", "Connection auth not established: ${authResult.message}")
                    }
                }

            }.start()
        }
    }


    override fun sendPacket(
        clientId: Long,
        packet: PacketWrapper.ServerSendPacket
    ): Boolean {
        val clientConnection = clientConnections[clientId]
            ?: return false

        clientConnection.outgoingPackets.put(packet)
        return true
    }

    override fun sendPacket(packets: Map<Long, PacketWrapper.ServerSendPacket>): Boolean {
        var isSuccess = true
        packets.forEach { clientId, packet ->
            isSuccess =  isSuccess && sendPacket(clientId, packet)
        }
        return isSuccess
    }


    fun updateConfig(newConfig: MessengerServerConfig) {
        config = newConfig
        state = State.REBOOT
        TODO()
        state = State.WORK
    }
    enum class State {
        TURNED_OFF,
        INIT,
        WORK,
        SHUTDOWN,
        REBOOT,
    }

}
