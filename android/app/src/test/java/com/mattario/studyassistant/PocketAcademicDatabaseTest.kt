package com.mattario.studyassistant

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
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
        val oldDatabase = VersionFourDatabase(context, name)
        try {
            oldDatabase.writableDatabase.execSQL("INSERT INTO conversations VALUES ('conversation', 'Old', 1, 1)")
            oldDatabase.writableDatabase.execSQL("INSERT INTO messages VALUES ('message', 'conversation', 'assistant', 'Retained', 2)")
        } finally {
            oldDatabase.close()
        }

        try {
            val upgraded = PocketAcademicDatabase(context, name)
            try {
                assertEquals("Retained", upgraded.listMessages("conversation").single().content)
                upgraded.addMessage(
                    ChatMessage("new-message", "conversation", "assistant", "Stored", 3L),
                    StoredAnswerAudit("no_evidence", """{"status":"no_evidence","claims":[]}"""),
                )
                assertNotNull(upgraded.getAnswerAudit("new-message"))
            } finally {
                upgraded.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    private class VersionFourDatabase(context: Context, name: String) :
        SQLiteOpenHelper(context, name, null, 4) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE conversations (id TEXT PRIMARY KEY NOT NULL, title TEXT NOT NULL, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL)",
            )
            db.execSQL(
                "CREATE TABLE messages (id TEXT PRIMARY KEY NOT NULL, conversation_id TEXT NOT NULL, role TEXT NOT NULL, content TEXT NOT NULL, created_at INTEGER NOT NULL)",
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }

    @Test
    fun indexedSearchFindsShortTermsAndDocumentDeletionRemovesResults() {
        val context: Context = RuntimeEnvironment.getApplication()
        val name = "fts-${UUID.randomUUID()}.db"
        val database = PocketAcademicDatabase(context, name)

        try {
            database.insertDocument(
                AcademicDocument("fts-document", "Finance.txt", "text/plain", 20L, 1L),
                listOf(
                    DocumentChunk(
                        "fts-chunk",
                        "fts-document",
                        "Finance.txt",
                        3,
                        3,
                        "GDP and AI analysis use variable x and R².",
                    ),
                ),
            )

            assertEquals("fts-chunk", database.searchChunks("GDP").single().id)
            assertEquals("fts-chunk", database.searchChunks("x").single().id)

            database.deleteDocument("fts-document")
            assertTrue(database.searchChunks("GDP").isEmpty())
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }
}
