package dev.dru128.messenger.server.handlers

import dev.dru128.messenger.server.core.chats.ChatRepository
import dev.dru128.messenger.server.core.ClientSender
import dev.dru128.messenger.server.protocol.PacketWrapper

class MessageHandler(
    val clientSender: ClientSender,
    val chatRepository: ChatRepository,
): PacketHandler<PacketWrapper.ClientSendPacket.MessagePacket> {
    override fun handle(
        packet: PacketWrapper.ClientSendPacket.MessagePacket,
        userId: Long
    ) {
        val message = packet.message
        if (userId == message.senderId){
            if (chatRepository.validateMessage(message)) {
                val savedMessage = chatRepository.addMessage(message) ?: return
                val outgoingPacket = PacketWrapper.ServerSendPacket.MessagePacket(savedMessage)
                chatRepository.getChatMemberIds(savedMessage.chatId)?.forEach { memberId ->
                    clientSender.sendPacket(memberId, outgoingPacket)
                }
            }
        }
    }
}
