package com.mattario.studyassistant

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.database.sqlite.SQLiteException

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

internal data class AcademicDocument(
    val id: String,
    val name: String,
    val mimeType: String,
    val bytes: Long,
    val importedAt: Long,
)

internal data class DocumentChunk(
    val id: String,
    val documentId: String,
    val documentName: String,
    val pageStart: Int,
    val pageEnd: Int,
    val content: String,
)

internal data class MathVerification(
    val id: String,
    val expression: String,
    val claimedAnswer: String?,
    val computedAnswer: String,
    val isCorrect: Boolean,
    val createdAt: Long,
)

internal data class StudyQuestion(
    val id: String,
    val prompt: String,
    val answer: String,
    val documentId: String,
    val documentName: String,
    val pageStart: Int,
    val pageEnd: Int,
    val sourceText: String,
    val correctStreak: Int,
    val mastered: Boolean,
    val createdAt: Long,
)

internal data class QuestionAttempt(
    val id: String,
    val questionId: String,
    val answer: String,
    val isCorrect: Boolean,
    val createdAt: Long,
)

internal data class StoredAnswerAudit(
    val status: String,
    val reportJson: String,
)

internal class PocketAcademicDatabase(
    context: Context,
    databaseName: String = "pocket-academic.db",
) : SQLiteOpenHelper(context, databaseName, null, 5) {

    @Volatile
    private var ftsReady = false

    @Volatile
    private var ftsUnavailable = false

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
        db.execSQL(
            """CREATE TABLE documents (
                id TEXT PRIMARY KEY NOT NULL,
                name TEXT NOT NULL,
                mime_type TEXT NOT NULL,
                bytes INTEGER NOT NULL,
                imported_at INTEGER NOT NULL
            )""",
        )
        db.execSQL(
            """CREATE TABLE document_chunks (
                id TEXT PRIMARY KEY NOT NULL,
                document_id TEXT NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
                page_start INTEGER NOT NULL,
                page_end INTEGER NOT NULL,
                content TEXT NOT NULL
            )""",
        )
        db.execSQL("CREATE INDEX document_chunk_document ON document_chunks(document_id)")
        db.execSQL(
            """CREATE TABLE math_verifications (
                id TEXT PRIMARY KEY NOT NULL,
                expression TEXT NOT NULL,
                claimed_answer TEXT,
                computed_answer TEXT NOT NULL,
                is_correct INTEGER NOT NULL,
                created_at INTEGER NOT NULL
            )""",
        )
        db.execSQL(
            """CREATE TABLE study_questions (
                id TEXT PRIMARY KEY NOT NULL,
                prompt TEXT NOT NULL,
                answer TEXT NOT NULL,
                document_id TEXT NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
                page_start INTEGER NOT NULL,
                page_end INTEGER NOT NULL,
                source_text TEXT NOT NULL,
                correct_streak INTEGER NOT NULL DEFAULT 0,
                mastered INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )""",
        )
        db.execSQL(
            """CREATE TABLE question_attempts (
                id TEXT PRIMARY KEY NOT NULL,
                question_id TEXT NOT NULL REFERENCES study_questions(id) ON DELETE CASCADE,
                answer TEXT NOT NULL,
                is_correct INTEGER NOT NULL,
                created_at INTEGER NOT NULL
            )""",
        )
        db.execSQL("CREATE INDEX question_attempt_question ON question_attempts(question_id, created_at)")
        createAnswerAuditTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (newVersion == 5) {
            when (oldVersion) {
                1 -> {
                    createDocumentTables(db)
                    createMathTable(db)
                    createStudyTables(db)
                }
                2 -> {
                    createMathTable(db)
                    createStudyTables(db)
                }
                3 -> createStudyTables(db)
                4 -> Unit
                else -> throw IllegalStateException("Unsupported Pocket Academic database upgrade: $oldVersion to $newVersion")
            }
            createAnswerAuditTable(db)
            return
        }
        if (oldVersion == 1 && newVersion == 4) {
            createDocumentTables(db)
            createMathTable(db)
            createStudyTables(db)
            return
        }
        if (oldVersion == 2 && newVersion == 4) {
            createMathTable(db)
            createStudyTables(db)
            return
        }
        if (oldVersion == 3 && newVersion == 4) {
            db.execSQL(
                """CREATE TABLE study_questions (
                    id TEXT PRIMARY KEY NOT NULL,
                    prompt TEXT NOT NULL,
                    answer TEXT NOT NULL,
                    document_id TEXT NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
                    page_start INTEGER NOT NULL,
                    page_end INTEGER NOT NULL,
                    source_text TEXT NOT NULL,
                    correct_streak INTEGER NOT NULL DEFAULT 0,
                    mastered INTEGER NOT NULL DEFAULT 0,
                    created_at INTEGER NOT NULL
                )""",
            )
            db.execSQL(
                """CREATE TABLE question_attempts (
                    id TEXT PRIMARY KEY NOT NULL,
                    question_id TEXT NOT NULL REFERENCES study_questions(id) ON DELETE CASCADE,
                    answer TEXT NOT NULL,
                    is_correct INTEGER NOT NULL,
                    created_at INTEGER NOT NULL
                )""",
            )
            db.execSQL("CREATE INDEX question_attempt_question ON question_attempts(question_id, created_at)")
            return
        }
        if (oldVersion == 1 && newVersion == 3) {
            db.execSQL(
                """CREATE TABLE documents (
                    id TEXT PRIMARY KEY NOT NULL,
                    name TEXT NOT NULL,
                    mime_type TEXT NOT NULL,
                    bytes INTEGER NOT NULL,
                    imported_at INTEGER NOT NULL
                )""",
            )
            db.execSQL(
                """CREATE TABLE document_chunks (
                    id TEXT PRIMARY KEY NOT NULL,
                    document_id TEXT NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
                    page_start INTEGER NOT NULL,
                    page_end INTEGER NOT NULL,
                    content TEXT NOT NULL
                )""",
            )
            db.execSQL("CREATE INDEX document_chunk_document ON document_chunks(document_id)")
            db.execSQL(
                """CREATE TABLE math_verifications (
                    id TEXT PRIMARY KEY NOT NULL,
                    expression TEXT NOT NULL,
                    claimed_answer TEXT,
                    computed_answer TEXT NOT NULL,
                    is_correct INTEGER NOT NULL,
                    created_at INTEGER NOT NULL
                )""",
            )
            return
        }
        if (oldVersion == 2 && newVersion == 3) {
            db.execSQL(
                """CREATE TABLE math_verifications (
                    id TEXT PRIMARY KEY NOT NULL,
                    expression TEXT NOT NULL,
                    claimed_answer TEXT,
                    computed_answer TEXT NOT NULL,
                    is_correct INTEGER NOT NULL,
                    created_at INTEGER NOT NULL
                )""",
            )
            return
        }
        if (oldVersion == 1 && newVersion == 2) {
            db.execSQL(
                """CREATE TABLE documents (
                    id TEXT PRIMARY KEY NOT NULL,
                    name TEXT NOT NULL,
                    mime_type TEXT NOT NULL,
                    bytes INTEGER NOT NULL,
                    imported_at INTEGER NOT NULL
                )""",
            )
            db.execSQL(
                """CREATE TABLE document_chunks (
                    id TEXT PRIMARY KEY NOT NULL,
                    document_id TEXT NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
                    page_start INTEGER NOT NULL,
                    page_end INTEGER NOT NULL,
                    content TEXT NOT NULL
                )""",
            )
            db.execSQL("CREATE INDEX document_chunk_document ON document_chunks(document_id)")
            return
        }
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

    fun addMessage(message: ChatMessage, audit: StoredAnswerAudit? = null) {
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
            audit?.let {
                writableDatabase.insertOrThrow(
                    "answer_audits",
                    null,
                    ContentValues().apply {
                        put("message_id", message.id)
                        put("status", it.status)
                        put("report_json", it.reportJson)
                        put("created_at", message.createdAt)
                    },
                )
            }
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

    fun getAnswerAudit(messageId: String): StoredAnswerAudit? =
        readableDatabase.query(
            "answer_audits",
            arrayOf("status", "report_json"),
            "message_id = ?",
            arrayOf(messageId),
            null,
            null,
            null,
        ).use { cursor ->
            if (!cursor.moveToFirst()) null
            else StoredAnswerAudit(cursor.getString(0), cursor.getString(1))
        }

    fun insertDocument(document: AcademicDocument, chunks: List<DocumentChunk>) {
        writableDatabase.beginTransaction()
        try {
            writableDatabase.insertOrThrow("documents", null, document.toValues())
            chunks.forEach { chunk ->
                writableDatabase.insertOrThrow(
                    "document_chunks",
                    null,
                    ContentValues().apply {
                        put("id", chunk.id)
                        put("document_id", chunk.documentId)
                        put("page_start", chunk.pageStart)
                        put("page_end", chunk.pageEnd)
                        put("content", chunk.content)
                    },
                )
            }
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    fun listDocuments(): List<AcademicDocument> =
        readableDatabase.query(
            "documents",
            null,
            null,
            null,
            null,
            null,
            "imported_at DESC",
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        AcademicDocument(
                            id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                            name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                            mimeType = cursor.getString(cursor.getColumnIndexOrThrow("mime_type")),
                            bytes = cursor.getLong(cursor.getColumnIndexOrThrow("bytes")),
                            importedAt = cursor.getLong(cursor.getColumnIndexOrThrow("imported_at")),
                        ),
                    )
                }
            }
        }

    fun deleteDocument(id: String) {
        writableDatabase.delete("documents", "id = ?", arrayOf(id))
    }

    fun listChunks(): List<DocumentChunk> =
        readableDatabase.rawQuery(
            """SELECT c.id, c.document_id, d.name, c.page_start, c.page_end, c.content
               FROM document_chunks c
               JOIN documents d ON d.id = c.document_id""",
            null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        DocumentChunk(
                            id = cursor.getString(0),
                            documentId = cursor.getString(1),
                            documentName = cursor.getString(2),
                            pageStart = cursor.getInt(3),
                            pageEnd = cursor.getInt(4),
                            content = cursor.getString(5),
                        ),
                    )
                }
            }
        }

    fun searchChunks(query: String, limit: Int = 4): List<DocumentChunk> {
        val terms = LocalChunkRetriever.searchTerms(query)
        if (terms.isEmpty()) return emptyList()

        val safeLimit = limit.coerceIn(1, 8)

        // Short academic terms and superscripts are handled by exact lexical search.
        if (terms.any { it.length < 3 } || query.any { it in "²³¹" }) {
            return LocalChunkRetriever.search(listChunks(), query, safeLimit)
        }
        val db = readableDatabase

        if (ensureFtsIndex(db)) {
            try {
                val matchExpression = terms.joinToString(" OR ") { "\"$it\"" }
                val candidates = db.rawQuery(
                    """SELECT c.id, c.document_id, d.name,
                              c.page_start, c.page_end, c.content
                       FROM document_chunks_fts f
                       JOIN document_chunks c ON c.id = f.chunk_id
                       JOIN documents d ON d.id = c.document_id
                       WHERE document_chunks_fts MATCH ?
                       ORDER BY bm25(document_chunks_fts)
                       LIMIT ?""",
                    arrayOf(matchExpression, (safeLimit * 12).toString()),
                ).use { cursor ->
                    buildList {
                        while (cursor.moveToNext()) {
                            add(
                                DocumentChunk(
                                    id = cursor.getString(0),
                                    documentId = cursor.getString(1),
                                    documentName = cursor.getString(2),
                                    pageStart = cursor.getInt(3),
                                    pageEnd = cursor.getInt(4),
                                    content = cursor.getString(5),
                                ),
                            )
                        }
                    }
                }

                if (candidates.isNotEmpty()) {
                    return LocalChunkRetriever.search(candidates, query, safeLimit)
                }
            } catch (_: SQLiteException) {
                // A tokenizer or MATCH limitation must not break document search.
            }
        }

        return LocalChunkRetriever.search(listChunks(), query, safeLimit)
    }

    @Synchronized
    private fun ensureFtsIndex(db: SQLiteDatabase): Boolean {
        if (ftsReady) return true
        if (ftsUnavailable) return false

        return try {
            db.execSQL(
                """CREATE VIRTUAL TABLE IF NOT EXISTS document_chunks_fts
                   USING fts5(chunk_id UNINDEXED, content, tokenize='unicode61')""",
            )

            db.execSQL(
                """CREATE TRIGGER IF NOT EXISTS document_chunks_fts_insert
                   AFTER INSERT ON document_chunks BEGIN
                     INSERT INTO document_chunks_fts(chunk_id, content)
                     VALUES (new.id, new.content);
                   END""",
            )

            db.execSQL(
                """CREATE TRIGGER IF NOT EXISTS document_chunks_fts_delete
                   AFTER DELETE ON document_chunks BEGIN
                     DELETE FROM document_chunks_fts WHERE chunk_id = old.id;
                   END""",
            )

            db.execSQL(
                """CREATE TRIGGER IF NOT EXISTS document_chunks_fts_update
                   AFTER UPDATE OF content ON document_chunks BEGIN
                     DELETE FROM document_chunks_fts WHERE chunk_id = old.id;
                     INSERT INTO document_chunks_fts(chunk_id, content)
                     VALUES (new.id, new.content);
                   END""",
            )

            val indexedCount = db.rawQuery(
                "SELECT COUNT(*) FROM document_chunks_fts",
                null,
            ).use { cursor ->
                cursor.moveToFirst()
                cursor.getLong(0)
            }

            if (indexedCount == 0L) {
                db.execSQL(
                    """INSERT INTO document_chunks_fts(chunk_id, content)
                       SELECT id, content FROM document_chunks""",
                )
            }

            ftsReady = true
            true
        } catch (_: SQLiteException) {
            ftsUnavailable = true
            false
        }
    }

    fun insertMathVerification(verification: MathVerification) {
        writableDatabase.insertOrThrow(
            "math_verifications",
            null,
            ContentValues().apply {
                put("id", verification.id)
                put("expression", verification.expression)
                put("claimed_answer", verification.claimedAnswer)
                put("computed_answer", verification.computedAnswer)
                put("is_correct", if (verification.isCorrect) 1 else 0)
                put("created_at", verification.createdAt)
            },
        )
    }

    fun listMathVerifications(limit: Int = 20): List<MathVerification> =
        readableDatabase.query(
            "math_verifications",
            null,
            null,
            null,
            null,
            null,
            "created_at DESC",
            limit.coerceIn(1, 100).toString(),
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        MathVerification(
                            id = cursor.getString(cursor.getColumnIndexOrThrow("id")),
                            expression = cursor.getString(cursor.getColumnIndexOrThrow("expression")),
                            claimedAnswer = cursor.getString(cursor.getColumnIndexOrThrow("claimed_answer")),
                            computedAnswer = cursor.getString(cursor.getColumnIndexOrThrow("computed_answer")),
                            isCorrect = cursor.getInt(cursor.getColumnIndexOrThrow("is_correct")) != 0,
                            createdAt = cursor.getLong(cursor.getColumnIndexOrThrow("created_at")),
                        ),
                    )
                }
            }
        }

    fun insertStudyQuestion(question: StudyQuestion) {
            writableDatabase.insertOrThrow(
                "study_questions",
                null,
                ContentValues().apply {
                    put("id", question.id)
                    put("prompt", question.prompt)
                    put("answer", question.answer)
                    put("document_id", question.documentId)
                    put("page_start", question.pageStart)
                    put("page_end", question.pageEnd)
                    put("source_text", question.sourceText)
                    put("correct_streak", question.correctStreak)
                    put("mastered", if (question.mastered) 1 else 0)
                    put("created_at", question.createdAt)
                },
            )
    }

    fun listStudyQuestions(outstandingOnly: Boolean = false): List<StudyQuestion> {
            val where = if (outstandingOnly) " WHERE q.mastered = 0" else ""
            return readableDatabase.rawQuery(
                """SELECT q.id, q.prompt, q.answer, q.document_id, d.name,
                          q.page_start, q.page_end, q.source_text, q.correct_streak,
                          q.mastered, q.created_at
                   FROM study_questions q JOIN documents d ON d.id = q.document_id$where
                   ORDER BY q.created_at DESC""",
                null,
            ).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) add(cursor.toStudyQuestion())
                }
            }
    }

    fun getStudyQuestion(id: String): StudyQuestion? =
            readableDatabase.rawQuery(
                """SELECT q.id, q.prompt, q.answer, q.document_id, d.name,
                          q.page_start, q.page_end, q.source_text, q.correct_streak,
                          q.mastered, q.created_at
                   FROM study_questions q JOIN documents d ON d.id = q.document_id
                   WHERE q.id = ?""",
                arrayOf(id),
            ).use { cursor -> if (cursor.moveToFirst()) cursor.toStudyQuestion() else null }

    fun recordQuestionAttempt(attempt: QuestionAttempt, question: StudyQuestion) {
            writableDatabase.beginTransaction()
            try {
                writableDatabase.insertOrThrow(
                    "question_attempts",
                    null,
                    ContentValues().apply {
                        put("id", attempt.id)
                        put("question_id", attempt.questionId)
                        put("answer", attempt.answer)
                        put("is_correct", if (attempt.isCorrect) 1 else 0)
                        put("created_at", attempt.createdAt)
                    },
                )
                val streak = if (attempt.isCorrect) question.correctStreak + 1 else 0
                writableDatabase.update(
                    "study_questions",
                    ContentValues().apply {
                        put("correct_streak", streak)
                        put("mastered", if (streak >= 2) 1 else 0)
                    },
                    "id = ?",
                    arrayOf(question.id),
                )
                writableDatabase.setTransactionSuccessful()
            } finally {
                writableDatabase.endTransaction()
            }
    }

    private fun AcademicDocument.toValues() = ContentValues().apply {
        put("id", id)
        put("name", name)
        put("mime_type", mimeType)
        put("bytes", bytes)
        put("imported_at", importedAt)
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

    private fun android.database.Cursor.toStudyQuestion() = StudyQuestion(
        id = getString(0),
        prompt = getString(1),
        answer = getString(2),
        documentId = getString(3),
        documentName = getString(4),
        pageStart = getInt(5),
        pageEnd = getInt(6),
        sourceText = getString(7),
        correctStreak = getInt(8),
        mastered = getInt(9) != 0,
        createdAt = getLong(10),
    )

    private fun createDocumentTables(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE documents (
                id TEXT PRIMARY KEY NOT NULL,
                name TEXT NOT NULL,
                mime_type TEXT NOT NULL,
                bytes INTEGER NOT NULL,
                imported_at INTEGER NOT NULL
            )""",
        )
        db.execSQL(
            """CREATE TABLE document_chunks (
                id TEXT PRIMARY KEY NOT NULL,
                document_id TEXT NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
                page_start INTEGER NOT NULL,
                page_end INTEGER NOT NULL,
                content TEXT NOT NULL
            )""",
        )
        db.execSQL("CREATE INDEX document_chunk_document ON document_chunks(document_id)")
    }

    private fun createMathTable(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE math_verifications (
                id TEXT PRIMARY KEY NOT NULL,
                expression TEXT NOT NULL,
                claimed_answer TEXT,
                computed_answer TEXT NOT NULL,
                is_correct INTEGER NOT NULL,
                created_at INTEGER NOT NULL
            )""",
        )
    }

    private fun createStudyTables(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE study_questions (
                id TEXT PRIMARY KEY NOT NULL,
                prompt TEXT NOT NULL,
                answer TEXT NOT NULL,
                document_id TEXT NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
                page_start INTEGER NOT NULL,
                page_end INTEGER NOT NULL,
                source_text TEXT NOT NULL,
                correct_streak INTEGER NOT NULL DEFAULT 0,
                mastered INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )""",
        )
        db.execSQL(
            """CREATE TABLE question_attempts (
                id TEXT PRIMARY KEY NOT NULL,
                question_id TEXT NOT NULL REFERENCES study_questions(id) ON DELETE CASCADE,
                answer TEXT NOT NULL,
                is_correct INTEGER NOT NULL,
                created_at INTEGER NOT NULL
            )""",
        )
        db.execSQL("CREATE INDEX question_attempt_question ON question_attempts(question_id, created_at)")
    }

    private fun createAnswerAuditTable(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE answer_audits (
                message_id TEXT PRIMARY KEY NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
                status TEXT NOT NULL,
                report_json TEXT NOT NULL,
                created_at INTEGER NOT NULL
            )""",
        )
    }
}
