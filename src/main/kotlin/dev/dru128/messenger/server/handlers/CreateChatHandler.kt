package dev.dru128.messenger.server.handlers

import dev.dru128.messenger.server.core.chats.ChatRepository
import dev.dru128.messenger.server.core.UserRepository
import dev.dru128.messenger.server.core.ClientSender
import dev.dru128.messenger.server.protocol.PacketWrapper

class CreateChatHandler(
    val clientSender: ClientSender,
    val chatRepository: ChatRepository,
    val userRepository: UserRepository,
): PacketHandler<PacketWrapper.ClientSendPacket.CreateChatPacket> {
    override fun handle(
        packet: PacketWrapper.ClientSendPacket.CreateChatPacket,
        userId: Long
    ) {
        val memberNicknames = packet.memberNicknames
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        val members = memberNicknames.map { nickname ->
                val memberId = userRepository.getUserIdByNickname(nickname)
                    ?: return

                userRepository.getUser(memberId)
                    ?: return
            }

        if (memberNicknames.isEmpty() || members.none { member -> member.id == userId }) {
            return
        }

        val chat = chatRepository.createChat(members)
        val outgoingPacket = PacketWrapper.ServerSendPacket.ChatListPacket(
            listOf(chat)
        )

        members.forEach { member ->
            clientSender.sendPacket(member.id, outgoingPacket)
        }
    }
}
