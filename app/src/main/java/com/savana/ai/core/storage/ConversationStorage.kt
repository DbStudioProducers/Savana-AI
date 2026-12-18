package com.savana.ai.core.storage

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.UUID

/**
 * Persistência local de conversas. O banco permanece no armazenamento privado do app.
 * Não depende de internet nem de um provedor de nuvem.
 */
data class StoredConversation(
    val id: String,
    val title: String,
    val topic: String,
    val createdAt: Long,
    val updatedAt: Long,
    val messages: List<StoredMessage>
)

data class StoredMessage(
    val id: String,
    val role: String,
    val content: String,
    val createdAt: Long
)

interface ConversationStore {
    fun create(title: String, topic: String = "Geral"): String
    fun appendMessage(conversationId: String, role: String, content: String): String
    fun updateMetadata(conversationId: String, title: String, topic: String)
    fun list(topic: String? = null, query: String? = null): List<StoredConversation>
    fun get(conversationId: String): StoredConversation?
    fun delete(conversationId: String)
}

/**
 * Contrato para sincronização futura. A implementação remota deverá cuidar de
 * autenticação, criptografia em trânsito, conflitos, exclusão e consentimento.
 * Nenhuma implementação de nuvem é ativada por esta interface.
 */
interface CloudConversationSync {
    suspend fun upload(conversation: StoredConversation): CloudSyncResult
    suspend fun download(accountId: String, changedAfter: Long?): List<StoredConversation>
    suspend fun deleteRemote(conversationId: String): CloudSyncResult
}

sealed class CloudSyncResult {
    data object Success : CloudSyncResult()
    data class Failure(val reason: String) : CloudSyncResult()
    data object NotConfigured : CloudSyncResult()
}

class LocalConversationStore(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
), ConversationStore {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE conversations (
                id TEXT PRIMARY KEY NOT NULL,
                title TEXT NOT NULL,
                topic TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )""".trimIndent()
        )
        db.execSQL(
            """CREATE TABLE messages (
                id TEXT PRIMARY KEY NOT NULL,
                conversation_id TEXT NOT NULL,
                role TEXT NOT NULL,
                content TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                FOREIGN KEY(conversation_id) REFERENCES conversations(id) ON DELETE CASCADE
            )""".trimIndent()
        )
        db.execSQL("CREATE INDEX idx_conversations_updated ON conversations(updated_at DESC)")
        db.execSQL("CREATE INDEX idx_conversations_topic ON conversations(topic)")
        db.execSQL("CREATE INDEX idx_messages_conversation ON messages(conversation_id, created_at)")
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Migrações incrementais serão adicionadas sem descartar o histórico existente.
        if (oldVersion < 2) {
            // Reservado para a primeira migração de esquema.
        }
    }

    override fun create(title: String, topic: String): String {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("id", id)
            put("title", title.trim().ifBlank { "Nova conversa" }.take(MAX_TITLE_LENGTH))
            put("topic", topic.trim().ifBlank { "Geral" }.take(MAX_TOPIC_LENGTH))
            put("created_at", now)
            put("updated_at", now)
        }
        writableDatabase.insertOrThrow("conversations", null, values)
        return id
    }

    override fun appendMessage(conversationId: String, role: String, content: String): String {
        require(role in ALLOWED_ROLES) { "Papel de mensagem inválido." }
        require(content.length <= MAX_MESSAGE_LENGTH) { "Mensagem excede o tamanho permitido." }
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val db = writableDatabase
        db.beginTransaction()
        try {
            val exists = db.query(
                "conversations", arrayOf("id"), "id = ?", arrayOf(conversationId),
                null, null, null, "1"
            ).use { it.moveToFirst() }
            require(exists) { "Conversa não encontrada." }
            val message = ContentValues().apply {
                put("id", id)
                put("conversation_id", conversationId)
                put("role", role)
                put("content", content)
                put("created_at", now)
            }
            db.insertOrThrow("messages", null, message)
            db.update(
                "conversations",
                ContentValues().apply { put("updated_at", now) },
                "id = ?",
                arrayOf(conversationId)
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return id
    }

    override fun updateMetadata(conversationId: String, title: String, topic: String) {
        val values = ContentValues().apply {
            put("title", title.trim().ifBlank { "Nova conversa" }.take(MAX_TITLE_LENGTH))
            put("topic", topic.trim().ifBlank { "Geral" }.take(MAX_TOPIC_LENGTH))
            put("updated_at", System.currentTimeMillis())
        }
        check(writableDatabase.update("conversations", values, "id = ?", arrayOf(conversationId)) == 1) {
            "Conversa não encontrada."
        }
    }

    override fun list(topic: String?, query: String?): List<StoredConversation> {
        val ids = mutableListOf<String>()
        val clauses = mutableListOf<String>()
        val args = mutableListOf<String>()
        if (!topic.isNullOrBlank()) {
            clauses += "topic = ?"
            args += topic
        }
        if (!query.isNullOrBlank()) {
            clauses += "(title LIKE ? OR topic LIKE ? OR id IN (SELECT conversation_id FROM messages WHERE content LIKE ?))"
            val pattern = "%${query.take(MAX_QUERY_LENGTH)}%"
            args += pattern
            args += pattern
            args += pattern
        }
        val where = clauses.takeIf { it.isNotEmpty() }?.joinToString(" AND ")
        readableDatabase.query(
            "conversations", arrayOf("id"), where, args.takeIf { it.isNotEmpty() }?.toTypedArray(),
            null, null, "updated_at DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) ids += cursor.getString(0)
        }
        return ids.mapNotNull(::get)
    }

    override fun get(conversationId: String): StoredConversation? {
        val db = readableDatabase
        val metadata = db.query(
            "conversations",
            arrayOf("id", "title", "topic", "created_at", "updated_at"),
            "id = ?", arrayOf(conversationId), null, null, null, "1"
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            arrayOf(
                cursor.getString(0), cursor.getString(1), cursor.getString(2),
                cursor.getLong(3).toString(), cursor.getLong(4).toString()
            )
        }
        val messages = mutableListOf<StoredMessage>()
        db.query(
            "messages", arrayOf("id", "role", "content", "created_at"),
            "conversation_id = ?", arrayOf(conversationId), null, null, "created_at ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                messages += StoredMessage(
                    cursor.getString(0), cursor.getString(1),
                    cursor.getString(2), cursor.getLong(3)
                )
            }
        }
        return StoredConversation(
            metadata[0], metadata[1], metadata[2],
            metadata[3].toLong(), metadata[4].toLong(), messages
        )
    }

    override fun delete(conversationId: String) {
        writableDatabase.delete("conversations", "id = ?", arrayOf(conversationId))
    }

    companion object {
        private const val DATABASE_NAME = "savana_conversations.db"
        private const val DATABASE_VERSION = 1
        private const val MAX_TITLE_LENGTH = 160
        private const val MAX_TOPIC_LENGTH = 100
        private const val MAX_QUERY_LENGTH = 120
        private const val MAX_MESSAGE_LENGTH = 100_000
        private val ALLOWED_ROLES = setOf("user", "assistant", "tool", "system")
    }
}
