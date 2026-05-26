package dev.dru128.messenger.server.logger

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object ConsoleLogger: Logger {
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    override fun log(tag: String, message: String) {
        val timestamp = LocalDateTime.now().format(dateTimeFormatter)
        println("[$timestamp] [$tag] $message")
    }

    override fun e(errorMessage: String) {
        val timestamp = LocalDateTime.now().format(dateTimeFormatter)
        println("[$timestamp] $errorMessage")
    }
}