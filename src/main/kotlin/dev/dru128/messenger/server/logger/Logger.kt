package dev.dru128.messenger.server.logger

interface Logger {
    fun log(tag: String, message: String)
    fun e(errorMessage: String)
}