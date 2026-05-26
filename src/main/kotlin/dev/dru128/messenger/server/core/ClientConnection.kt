package dev.dru128.messenger.server.core

import dev.dru128.messenger.server.core.chats.ChatRepository
import dev.dru128.messenger.server.handlers.CreateChatHandler
import dev.dru128.messenger.server.handlers.MessageHandler
import dev.dru128.messenger.server.logger.ConsoleLogger
import dev.dru128.messenger.server.protocol.PacketConverter
import dev.dru128.messenger.server.protocol.PacketWrapper
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.net.Socket
import java.util.concurrent.LinkedBlockingQueue

class ClientConnection(
    val clientId: Long,
    val socket: Socket,
    val clientSender: ClientSender,
    val closeConnection: () -> Unit,
    val userRepository: UserRepository,
    val chatRepository: ChatRepository,
) {
    val outgoingPackets = LinkedBlockingQueue<PacketWrapper.ServerSendPacket>()

    @Volatile
    var isRunning = true

    init {
        startReader()
        startWriter()

        outgoingPackets.put(
            PacketWrapper.ServerSendPacket.ChatListPacket(
                chatRepository.getAllUserChats(clientId)
            )
        )
    }

    private fun startReader() {
        val input = DataInputStream(socket.getInputStream())
        val readerThread = Thread {
            try {
                while (isRunning && !socket.isClosed) {
                    val length = input.readInt()
                    val buffer = ByteArray(length)
                    input.readFully(buffer)

                    PacketConverter.Decoder.decodeToClientSendPacket(buffer).fold(
                        onSuccess = { clientSendPacket ->
                            when (clientSendPacket) {
                                is PacketWrapper.ClientSendPacket.LoginPacket -> {
                                    userRepository.loginIn(clientSendPacket.credentials)

                                }
                                is PacketWrapper.ClientSendPacket.RegistrationUserPacket -> {
                                    userRepository.registration(clientSendPacket.userWithPassword)
                                }
                                is PacketWrapper.ClientSendPacket.MessagePacket -> {
                                    val messageHandler = MessageHandler(
                                        clientSender = clientSender,
                                        chatRepository = chatRepository,
                                    )
                                    messageHandler.handle(clientSendPacket, clientId)

                                }
                                is PacketWrapper.ClientSendPacket.CreateChatPacket -> {
                                    val createChatHandler = CreateChatHandler(
                                        clientSender = clientSender,
                                        chatRepository = chatRepository,
                                        userRepository = userRepository,
                                    )
                                    createChatHandler.handle(clientSendPacket, clientId)
                                }
                            }
                        },
                        onFailure = { error ->
                            println("[ERROR] ClientConnection readSocket decode response: ${error.message}")
                        }
                    )
                }
            } catch (_: EOFException) {
                ConsoleLogger.log("CLIENT_CONNECTION", "Client disconnected")
                close()
            } catch (error: IOException) {
                ConsoleLogger.log("CLIENT_CONNECTION", "Client disconnected")
                close()
            }
        }

        readerThread.start()
    }

    private fun startWriter() {
        Thread {
            try {
                val serverWriter = DataOutputStream(socket.getOutputStream())
                while (isRunning && socket.isConnected && !socket.isClosed) {
                    val packet = outgoingPackets.take()
                    val encodeResult = PacketConverter.Encoder.encodeToByteArray(packet)

                    encodeResult.fold(
                        onSuccess = { bytes ->
                            val length = bytes.size
                            serverWriter.apply {
                                writeInt(length)
                                write(bytes)
                                flush()
                            }
                        },
                        onFailure = {

                        }
                    )
                }
            } catch (_: InterruptedException) {
                close()
            } catch (error: IOException) {
                ConsoleLogger.log("CLIENT_CONNECTION", "Client writer stopped: ${error.message}")
                close()
            }
        }.start()
    }

    fun sendPacket(packet: PacketWrapper.ServerSendPacket) {
        if (isRunning && !socket.isClosed) {
            outgoingPackets.put(packet)
        }
    }

    fun close() {
        if (!isRunning) return
        isRunning = false
        runCatching { socket.close() }
        closeConnection.invoke()
    }
}
