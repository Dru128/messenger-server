package dev.dru128.messenger.server.handlers

import dev.dru128.messenger.server.protocol.PacketWrapper

interface PacketHandler<T: PacketWrapper.ClientSendPacket> {
    fun handle(packet: T, userId: Long)
}
