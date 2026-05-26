package dev.dru128.messenger.server

import dev.dru128.messenger.server.core.UserRepository
import dev.dru128.messenger.server.core.AuthManagerConfig
import dev.dru128.messenger.server.core.Database
import dev.dru128.messenger.server.core.DatabaseConfig
import dev.dru128.messenger.server.core.MessengerServer
import dev.dru128.messenger.server.core.MessengerServerConfig
import dev.dru128.messenger.server.core.chats.ChatRepository

fun main() {
    val config = MessengerServerConfig(port = 9990)

    val authManagerConfig = AuthManagerConfig(
        minPasswordSize = 8,
        minLoginSize = 3
    )

    val database = Database(
        DatabaseConfig(
            url = System.getenv("DB_URL") ?: "jdbc:postgresql://localhost:5432/messenger",
            user = System.getenv("DB_USER") ?: "messenger_app",
            password = System.getenv("DB_PASSWORD") ?: "messenger_password",
        )
    )

    val userRepository = UserRepository(
        authManagerConfig = authManagerConfig,
        database = database,
    )
    val server = MessengerServer(
        config = config,
        userRepository = userRepository,
        chatRepository = ChatRepository(
            database = database,
        ),
    )
    server.start()
}
