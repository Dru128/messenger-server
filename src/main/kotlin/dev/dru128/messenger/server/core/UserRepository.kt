package dev.dru128.messenger.server.core

import dev.dru128.messenger.server.common.Response
import dev.dru128.messenger.server.core.tool.IdGenerator
import dev.dru128.messenger.server.model.Credentials
import dev.dru128.messenger.server.model.User
import dev.dru128.messenger.server.model.UserWithPassword
import java.sql.Connection

class UserRepository(
    val authManagerConfig: AuthManagerConfig,
    private val database: Database,
    private val passwordHashService: PasswordHashService = PasswordHashService(),
) {
    fun loginIn(credentials: Credentials): Response<User> {
        return when (val isValidAuthData = validateCredentials(credentials)) {
            is Response.Success -> {
                val userWithPasswordHash = findUserWithPasswordHash(credentials.login)
                    ?: return Response.Fail("Incorrect Login or password")

                if (passwordHashService.verifyPassword(
                        password = credentials.password,
                        saltBase64 = userWithPasswordHash.passwordSalt,
                        hashBase64 = userWithPasswordHash.passwordHash,
                    )
                ) {
                    Response.Success(userWithPasswordHash.user)
                } else {
                    Response.Fail("Incorrect Login or password")
                }
            }
            is Response.Fail -> {
                isValidAuthData
            }
        }
    }

    fun registration(userWithPassword: UserWithPassword): Response<Boolean> {
        val login = userWithPassword.user.nickname

        val credentials = Credentials(
            login = login,
            password = userWithPassword.password,
        )

        return when (val isValidAuthData = validateCredentials(credentials)) {
            is Response.Success -> {
                val userId = generateUserId()
                val passwordHash = passwordHashService.hashPassword(userWithPassword.password)
                val user = userWithPassword.user.copy(id = userId)

                if (insertUser(user, passwordHash)) {
                    Response.Success(true)
                } else {
                    Response.Fail("Login is taken")
                }
            }

            is Response.Fail -> {
                isValidAuthData
            }
        }
    }

    fun isUserExist(userId: Long): Boolean {
        database.getConnection().use { connection ->
            connection.prepareStatement(
                """
                    SELECT 1
                    FROM users
                    WHERE id = ?
                """.trimIndent()
            ).use { statement ->
                statement.setLong(1, userId)
                statement.executeQuery().use { resultSet ->
                    return resultSet.next()
                }
            }
        }
    }

    fun getUser(userId: Long): User? {
        database.getConnection().use { connection ->
            return findUserById(connection, userId)
        }
    }

    fun getUserIdByNickname(nickname: String): Long? {
        database.getConnection().use { connection ->
            connection.prepareStatement(
                """
                    SELECT id
                    FROM users
                    WHERE nickname = ?
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, nickname)
                statement.executeQuery().use { resultSet ->
                    return if (resultSet.next()) {
                        resultSet.getLong("id")
                    } else {
                        null
                    }
                }
            }
        }
    }

    fun validateCredentials(credentials: Credentials): Response<Boolean> {
        val password = credentials.password
        val login = credentials.login

        if (password.length < authManagerConfig.minPasswordSize) {
            return Response.Fail(
                "Password must be at least ${authManagerConfig.minPasswordSize} characters long"
            )
        }

        if (login.length < authManagerConfig.minLoginSize) {
            return Response.Fail(
                "Login must be at least ${authManagerConfig.minLoginSize} characters long"
            )
        }

        val specSymbols = "_-."
        fun check(str: String): Boolean {
            str.forEach { ch ->
                if (!(ch.isLetterOrDigit() || ch in specSymbols)) {
                    return false
                }
            }
            return true
        }

        if (!login.first().isLetter()) {
            return Response.Fail("Login must start with a letter")
        }

        if (!check(login)) {
            return Response.Fail("Login contains invalid characters. Allowed: letters, digits, _, -, .")
        }

        if (!check(password)) {
            return Response.Fail("Password contains invalid characters. Allowed: letters, digits, _, -, .")
        }

        return Response.Success(true)
    }

    private fun findUserWithPasswordHash(login: String): UserWithPasswordHash? {
        database.getConnection().use { connection ->
            connection.prepareStatement(
                """
                    SELECT id, nickname, name, password_salt, password_hash
                    FROM users
                    WHERE nickname = ?
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, login)
                statement.executeQuery().use { resultSet ->
                    return if (resultSet.next()) {
                        UserWithPasswordHash(
                            user = User(
                                id = resultSet.getLong("id"),
                                nickname = resultSet.getString("nickname"),
                                name = resultSet.getString("name"),
                            ),
                            passwordSalt = resultSet.getString("password_salt"),
                            passwordHash = resultSet.getString("password_hash"),
                        )
                    } else {
                        null
                    }
                }
            }
        }
    }

    private fun findUserById(connection: Connection, userId: Long): User? {
        connection.prepareStatement(
            """
                SELECT id, nickname, name
                FROM users
                WHERE id = ?
            """.trimIndent()
        ).use { statement ->
            statement.setLong(1, userId)
            statement.executeQuery().use { resultSet ->
                return if (resultSet.next()) {
                    User(
                        id = resultSet.getLong("id"),
                        nickname = resultSet.getString("nickname"),
                        name = resultSet.getString("name"),
                    )
                } else {
                    null
                }
            }
        }
    }

    private fun insertUser(user: User, passwordHash: PasswordHashResult): Boolean {
        database.getConnection().use { connection ->
            return insertUser(connection, user, passwordHash)
        }
    }

    private fun insertUser(
        connection: Connection,
        user: User,
        passwordHash: PasswordHashResult,
    ): Boolean {
        connection.prepareStatement(
            """
                INSERT INTO users (id, nickname, name, password_salt, password_hash)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT DO NOTHING
            """.trimIndent()
        ).use { statement ->
            statement.setLong(1, user.id)
            statement.setString(2, user.nickname)
            statement.setString(3, user.name)
            statement.setString(4, passwordHash.salt)
            statement.setString(5, passwordHash.hash)

            return statement.executeUpdate() > 0
        }
    }

    private fun generateUserId(): Long {
        var userId = IdGenerator()
        while (isUserExist(userId)) {
            userId = IdGenerator()
        }
        return userId
    }

    private data class UserWithPasswordHash(
        val user: User,
        val passwordSalt: String,
        val passwordHash: String,
    )
}
