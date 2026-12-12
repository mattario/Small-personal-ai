package com.mattario.studyassistant

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
class PocketAcademicDatabaseTest {
    @Test
    fun persistsDocumentsMessagesAndAnswerAuditsAcrossReopen() {
        val context: Context = RuntimeEnvironment.getApplication()
        val name = "persistence-${UUID.randomUUID()}.db"
        val database = PocketAcademicDatabase(context, name)
        try {
            database.createConversation("conversation", "Test", 1L)
            database.addMessage(
                ChatMessage("message", "conversation", "assistant", "Answer.", 2L),
                StoredAnswerAudit("no_evidence", """{"status":"no_evidence","claims":[]}"""),
            )
            database.insertDocument(
                AcademicDocument("document", "Notes.txt", "text/plain", 10L, 3L),
                listOf(
                    DocumentChunk(
                        "chunk",
                        "document",
                        "Notes.txt",
                        1,
                        1,
                        "Price elasticity measures demand response.",
                    ),
                ),
            )
            database.close()

            val reopened = PocketAcademicDatabase(context, name)
            try {
                assertEquals("Answer.", reopened.listMessages("conversation").single().content)
                assertEquals("no_evidence", reopened.getAnswerAudit("message")?.status)
                assertEquals("document", reopened.listDocuments().single().id)
                assertEquals("chunk", reopened.searchChunks("price elasticity").single().id)
            } finally {
                reopened.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun upgradesVersionFourWithoutLosingExistingMessages() {
        val context: Context = RuntimeEnvironment.getApplication()
        val name = "upgrade-${UUID.randomUUID()}.db"
        val oldDatabase = context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null)
        try {
            oldDatabase.execSQL(
                "CREATE TABLE conversations (id TEXT PRIMARY KEY NOT NULL, title TEXT NOT NULL, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL)",
            )
            oldDatabase.execSQL(
                "CREATE TABLE messages (id TEXT PRIMARY KEY NOT NULL, conversation_id TEXT NOT NULL, role TEXT NOT NULL, content TEXT NOT NULL, created_at INTEGER NOT NULL)",
            )
            oldDatabase.execSQL("INSERT INTO conversations VALUES ('conversation', 'Old', 1, 1)")
            oldDatabase.execSQL("INSERT INTO messages VALUES ('message', 'conversation', 'assistant', 'Retained', 2)")
            oldDatabase.version = 4
        } finally {
            oldDatabase.close()
        }

        try {
            PocketAcademicDatabase(context, name).use { upgraded ->
                assertEquals("Retained", upgraded.listMessages("conversation").single().content)
                upgraded.addMessage(
                    ChatMessage("new-message", "conversation", "assistant", "Stored", 3L),
                    StoredAnswerAudit("no_evidence", """{"status":"no_evidence","claims":[]}"""),
                )
                assertNotNull(upgraded.getAnswerAudit("new-message"))
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
