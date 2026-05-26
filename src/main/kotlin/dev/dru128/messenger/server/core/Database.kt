package dev.dru128.messenger.server.core

import java.sql.Connection
import java.sql.DriverManager

class Database(
    private val config: DatabaseConfig,
) {
    init {
        Class.forName("org.postgresql.Driver")
    }

    fun getConnection(): Connection {
        return DriverManager.getConnection(config.url, config.user, config.password)
    }
}
