package com.mattario.studyassistant

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

internal data class LocalModel(
    val id: String,
    val name: String,
    val path: String,
    val bytes: Long,
    val importedAt: Long,
    val selected: Boolean,
)

internal data class Conversation(
    val id: String,
    val title: String,
    val updatedAt: Long,
)

internal data class ChatMessage(
    val id: String,
    val conversationId: String,
    val role: String,
    val content: String,
    val createdAt: Long,
)

internal class PocketAcademicDatabase(context: Context) :
    SQLiteOpenHelper(context, "pocket-academic.db", null, 1) {

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE models (
                id TEXT PRIMARY KEY NOT NULL,
                name TEXT NOT NULL,
                path TEXT NOT NULL UNIQUE,
                bytes INTEGER NOT NULL,
                imported_at INTEGER NOT NULL,
                selected INTEGER NOT NULL DEFAULT 0
            )""",
        )
        db.execSQL(
            """CREATE TABLE conversations (
                id TEXT PRIMARY KEY NOT NULL,
                title TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )""",
        )
        db.execSQL(
            """CREATE TABLE messages (
                id TEXT PRIMARY KEY NOT NULL,
                conversation_id TEXT NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
                role TEXT NOT NULL CHECK(role IN ('user', 'assistant')),
                content TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )""",
        )
        db.execSQL("CREATE INDEX messages_conversation_time ON messages(conversation_id, created_at)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        throw IllegalStateException("Unsupported Pocket Academic database upgrade: $oldVersion to $newVersion")
    }

    fun insertModel(model: LocalModel) {
        writableDatabase.insertOrThrow("models", null, model.toValues())
    }

    fun getModel(id: String): LocalModel? =
        readableDatabase.query(
            "models",
            null,
            "id = ?",
            arrayOf(id),
            null,
            null,
            null,
        ).use { cursor -> if (cursor.moveToFirst()) cursor.toModel() else null }

    fun listModels(): List<LocalModel> =
        readableDatabase.query("models", null, null, null, null, null, "imported_at DESC").use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(cursor.toModel())
            }
        }

    fun selectModel(id: String) {
        writableDatabase.beginTransaction()
        try {
            writableDatabase.execSQL("UPDATE models SET selected = 0")
            writableDatabase.execSQL("UPDATE models SET selected = 1 WHERE id = ?", arrayOf(id))
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    fun deleteModel(id: String) {
        writableDatabase.delete("models", "id = ?", arrayOf(id))
    }

    fun createConversation(id: String, title: String, timestamp: Long) {
        val values = ContentValues().apply {
            put("id", id)
            put("title", title)
            put("created_at", timestamp)
            put("updated_at", timestamp)
        }
        writableDatabase.insertOrThrow("conversations", null, values)
    }

    fun listConversations(): List<Conversation> =
        readableDatabase.query(
            "conversations",
            arrayOf("id", "title", "updated_at"),
            null,
            null,
            null,
            null,
            "updated_at DESC",
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        Conversation(
                            id = cursor.getString(0),
                            title = cursor.getString(1),
                            updatedAt = cursor.getLong(2),
                        ),
                    )
                }
            }
        }

    fun addMessage(message: ChatMessage) {
        val values = ContentValues().apply {
            put("id", message.id)
            put("conversation_id", message.conversationId)
            put("role", message.role)
            put("content", message.content)
            put("created_at", message.createdAt)
        }
        writableDatabase.beginTransaction()
        try {
            writableDatabase.insertOrThrow("messages", null, values)
            writableDatabase.update(
                "conversations",
                ContentValues().apply { put("updated_at", message.createdAt) },
                "id = ?",
                arrayOf(message.conversationId),
            )
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    fun listMessages(conversationId: String, limit: Int = 100): List<ChatMessage> =
        readableDatabase.query(
            "messages",
            arrayOf("id", "conversation_id", "role", "content", "created_at"),
            "conversation_id = ?",
            arrayOf(conversationId),
            null,
            null,
            "created_at DESC",
            limit.coerceIn(1, 500).toString(),
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        ChatMessage(
                            id = cursor.getString(0),
                            conversationId = cursor.getString(1),
                            role = cursor.getString(2),
                            content = cursor.getString(3),
                            createdAt = cursor.getLong(4),
                        ),
                    )
                }
            }.asReversed()
        }

    private fun LocalModel.toValues() = ContentValues().apply {
        put("id", id)
        put("name", name)
        put("path", path)
        put("bytes", bytes)
        put("imported_at", importedAt)
        put("selected", if (selected) 1 else 0)
    }

    private fun android.database.Cursor.toModel() = LocalModel(
        id = getString(getColumnIndexOrThrow("id")),
        name = getString(getColumnIndexOrThrow("name")),
        path = getString(getColumnIndexOrThrow("path")),
        bytes = getLong(getColumnIndexOrThrow("bytes")),
        importedAt = getLong(getColumnIndexOrThrow("imported_at")),
        selected = getInt(getColumnIndexOrThrow("selected")) == 1,
    )
}
