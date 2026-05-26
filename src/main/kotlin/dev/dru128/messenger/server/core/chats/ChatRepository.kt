package dev.dru128.messenger.server.core.chats

import dev.dru128.messenger.server.core.Database
import dev.dru128.messenger.server.core.tool.IdGenerator
import dev.dru128.messenger.server.model.Chat
import dev.dru128.messenger.server.model.Message
import dev.dru128.messenger.server.model.User
import java.sql.Connection

class ChatRepository(
    private val database: Database,
) {
    fun validateMessage(message: Message): Boolean {
        if (!isChatExist(message.chatId)) {
            return false
        }

        return isUserMemberOfChat(message.senderId, message.chatId)
    }

    fun isUserMemberOfChat(userId: Long, chatId: Long): Boolean {
        database.getConnection().use { connection ->
            connection.prepareStatement(
                """
                    SELECT 1
                    FROM chat_members
                    WHERE chat_id = ? AND user_id = ?
                """.trimIndent()
            ).use { statement ->
                statement.setLong(1, chatId)
                statement.setLong(2, userId)
                statement.executeQuery().use { resultSet ->
                    return resultSet.next()
                }
            }
        }
    }

    fun getChatMembers(chatId: Long): List<User>? {
        database.getConnection().use { connection ->
            if (!isChatExist(connection, chatId)) {
                return null
            }

            return getChatMembers(connection, chatId)
        }
    }

    fun getChatMemberIds(chatId: Long): List<Long>? {
        database.getConnection().use { connection ->
            if (!isChatExist(connection, chatId)) {
                return null
            }

            connection.prepareStatement(
                """
                    SELECT user_id
                    FROM chat_members
                    WHERE chat_id = ?
                    ORDER BY user_id
                """.trimIndent()
            ).use { statement ->
                statement.setLong(1, chatId)
                statement.executeQuery().use { resultSet ->
                    val memberIds = mutableListOf<Long>()
                    while (resultSet.next()) {
                        memberIds.add(resultSet.getLong("user_id"))
                    }
                    return memberIds
                }
            }
        }
    }

    fun getAllUserChats(userId: Long): List<Chat> {
        database.getConnection().use { connection ->
            connection.prepareStatement(
                """
                    SELECT chat_id
                    FROM chat_members
                    WHERE user_id = ?
                    ORDER BY chat_id
                """.trimIndent()
            ).use { statement ->
                statement.setLong(1, userId)
                statement.executeQuery().use { resultSet ->
                    val chatIds = mutableListOf<Long>()
                    while (resultSet.next()) {
                        chatIds.add(resultSet.getLong("chat_id"))
                    }

                    return chatIds.mapNotNull { chatId ->
                        getChat(connection, chatId)
                    }
                }
            }
        }
    }

    fun createChat(members: List<User>): Chat {
        val uniqueMembers = members.distinctBy { member -> member.id }

        database.getConnection().use { connection ->
            connection.autoCommit = false
            return try {
                var chatId = IdGenerator.invoke()
                while (!insertChat(connection, chatId)) {
                    chatId = IdGenerator.invoke()
                }

                insertChatMembers(connection, chatId, uniqueMembers.map { member -> member.id })
                connection.commit()

                Chat(
                    id = chatId,
                    members = uniqueMembers,
                    messages = mutableListOf(),
                )
            } catch (error: Exception) {
                connection.rollback()
                throw error
            } finally {
                connection.autoCommit = true
            }
        }
    }

    fun addMessage(message: Message): Message? {
        if (!validateMessage(message)) {
            return null
        }

        val messageId = generateMessageId()
        val savedMessage = message.copy(id = messageId)

        database.getConnection().use { connection ->
            connection.prepareStatement(
                """
                    INSERT INTO messages (id, chat_id, sender_id, text)
                    VALUES (?, ?, ?, ?)
                """.trimIndent()
            ).use { statement ->
                statement.setLong(1, savedMessage.id)
                statement.setLong(2, savedMessage.chatId)
                statement.setLong(3, savedMessage.senderId)
                statement.setString(4, savedMessage.text)
                statement.executeUpdate()
            }
        }

        return savedMessage
    }

    private fun getChat(connection: Connection, chatId: Long): Chat? {
        if (!isChatExist(connection, chatId)) {
            return null
        }

        return Chat(
            id = chatId,
            members = getChatMembers(connection, chatId),
            messages = getChatMessages(connection, chatId).toMutableList(),
        )
    }

    private fun getChatMembers(connection: Connection, chatId: Long): List<User> {
        connection.prepareStatement(
            """
                SELECT u.id, u.nickname, u.name
                FROM users u
                JOIN chat_members cm ON cm.user_id = u.id
                WHERE cm.chat_id = ?
                ORDER BY u.id
            """.trimIndent()
        ).use { statement ->
            statement.setLong(1, chatId)
            statement.executeQuery().use { resultSet ->
                val members = mutableListOf<User>()
                while (resultSet.next()) {
                    members.add(
                        User(
                            id = resultSet.getLong("id"),
                            nickname = resultSet.getString("nickname"),
                            name = resultSet.getString("name"),
                        )
                    )
                }
                return members
            }
        }
    }

    private fun getChatMessages(connection: Connection, chatId: Long): List<Message> {
        connection.prepareStatement(
            """
                SELECT id, chat_id, sender_id, text
                FROM messages
                WHERE chat_id = ?
                ORDER BY id
            """.trimIndent()
        ).use { statement ->
            statement.setLong(1, chatId)
            statement.executeQuery().use { resultSet ->
                val messages = mutableListOf<Message>()
                while (resultSet.next()) {
                    messages.add(
                        Message(
                            id = resultSet.getLong("id"),
                            chatId = resultSet.getLong("chat_id"),
                            senderId = resultSet.getLong("sender_id"),
                            text = resultSet.getString("text"),
                        )
                    )
                }
                return messages
            }
        }
    }

    private fun isChatExist(chatId: Long): Boolean {
        database.getConnection().use { connection ->
            return isChatExist(connection, chatId)
        }
    }

    private fun isChatExist(connection: Connection, chatId: Long): Boolean {
        connection.prepareStatement(
            """
                SELECT 1
                FROM chats
                WHERE id = ?
            """.trimIndent()
        ).use { statement ->
            statement.setLong(1, chatId)
            statement.executeQuery().use { resultSet ->
                return resultSet.next()
            }
        }
    }

    private fun isMessageExist(messageId: Long): Boolean {
        database.getConnection().use { connection ->
            connection.prepareStatement(
                """
                    SELECT 1
                    FROM messages
                    WHERE id = ?
                """.trimIndent()
            ).use { statement ->
                statement.setLong(1, messageId)
                statement.executeQuery().use { resultSet ->
                    return resultSet.next()
                }
            }
        }
    }

    private fun insertChat(connection: Connection, chatId: Long): Boolean {
        connection.prepareStatement(
            """
                INSERT INTO chats (id)
                VALUES (?)
                ON CONFLICT DO NOTHING
            """.trimIndent()
        ).use { statement ->
            statement.setLong(1, chatId)
            return statement.executeUpdate() > 0
        }
    }

    private fun insertChatMembers(
        connection: Connection,
        chatId: Long,
        memberIds: List<Long>,
    ) {
        connection.prepareStatement(
            """
                INSERT INTO chat_members (chat_id, user_id)
                VALUES (?, ?)
                ON CONFLICT DO NOTHING
            """.trimIndent()
        ).use { statement ->
            memberIds.forEach { memberId ->
                statement.setLong(1, chatId)
                statement.setLong(2, memberId)
                statement.addBatch()
            }
            statement.executeBatch()
        }
    }

    private fun generateMessageId(): Long {
        var messageId = IdGenerator()
        while (isMessageExist(messageId)) {
            messageId = IdGenerator()
        }
        return messageId
    }
}
