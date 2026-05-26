package dev.dru128.messenger.server.core.tool

import kotlin.random.Random

object IdGenerator {
    operator fun invoke(): Long {
        return Random.nextLong(0L, Long.MAX_VALUE)
    }
}