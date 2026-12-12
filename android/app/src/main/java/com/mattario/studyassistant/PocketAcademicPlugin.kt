package com.mattario.studyassistant

import android.app.Activity
import android.app.ActivityManager
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import androidx.activity.result.ActivityResult
import com.getcapacitor.JSArray
import com.getcapacitor.JSObject
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.ActivityCallback
import com.getcapacitor.annotation.CapacitorPlugin
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.FirebaseAI
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.java.GenerativeModelFutures
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.Executors
import org.json.JSONObject

@CapacitorPlugin(name = "PocketAcademic")
class PocketAcademicPlugin : Plugin() {
    private val worker = Executors.newSingleThreadExecutor()
    private val database by lazy { PocketAcademicDatabase(getContext().applicationContext) }

    @Volatile
    private var loadedModelId: String? = null

    @PluginMethod
    fun getState(call: PluginCall) = runAsync(call) {
        val models = JSArray()
        database.listModels().forEach { models.put(it.toJson()) }
        val conversations = JSArray()
        database.listConversations().forEach { conversations.put(it.toJson()) }
        val documents = JSArray()
        database.listDocuments().forEach { documents.put(it.toJson()) }
        val verifications = JSArray()
        database.listMathVerifications().forEach { verifications.put(it.toJson()) }
        val studyQuestions = JSArray()
        database.listStudyQuestions(true).forEach { studyQuestions.put(it.toJson()) }
        JSObject()
            .put("models", models)
            .put("conversations", conversations)
            .put("documents", documents)
            .put("mathVerifications", verifications)
            .put("studyQuestions", studyQuestions)
            .put("loadedModelId", loadedModelId ?: JSONObject.NULL)
    }

    @PluginMethod
    fun calculate(call: PluginCall) {
        val expression = call.getString("expression")?.trim().orEmpty()
        if (expression.isEmpty()) {
            call.reject("Enter a math expression.")
            return
        }
        runAsync(call) {
            val result = try {
                MathEngine.evaluate(expression)
            } catch (error: IllegalArgumentException) {
                throw IOException(error.message ?: "The expression is invalid.")
            }
            val verification = MathVerification(
                id = UUID.randomUUID().toString(),
                expression = expression,
                claimedAnswer = null,
                computedAnswer = result.value,
                isCorrect = true,
                createdAt = System.currentTimeMillis(),
            )
            database.insertMathVerification(verification)
            JSObject()
                .put("expression", result.expression)
                .put("value", result.value)
        }
    }

    @PluginMethod
    fun verifyMathAnswer(call: PluginCall) {
        val expression = call.getString("expression")?.trim().orEmpty()
        val claimed = call.getString("claimedAnswer")?.trim().orEmpty()
        if (expression.isEmpty()) {
            call.reject("Enter the expression to verify.")
            return
        }
        if (claimed.isEmpty()) {
            call.reject("Enter the proposed answer.")
            return
        }
        runAsync(call) {
            val result = try {
                MathEngine.evaluate(expression)
            } catch (error: IllegalArgumentException) {
                throw IOException(error.message ?: "The expression is invalid.")
            }
            val correct = MathEngine.matchesAnswer(expression, claimed)
            val verification = MathVerification(
                id = UUID.randomUUID().toString(),
                expression = expression,
                claimedAnswer = claimed,
                computedAnswer = result.value,
                isCorrect = correct,
                createdAt = System.currentTimeMillis(),
            )
            database.insertMathVerification(verification)
            JSObject()
                .put("expression", expression)
                .put("claimedAnswer", claimed)
                .put("computedAnswer", result.value)
                .put("isCorrect", correct)
        }
    }

    @PluginMethod
    fun calculateBinomialProbability(call: PluginCall) {
        val trials = call.getInt("trials")
        val successes = call.getInt("successes")
        val probability = call.getDouble("probability")
        val event = call.getString("event").orEmpty()
        if (trials == null || successes == null || probability == null ||
            event !in setOf("exactly", "atMost")
        ) {
            call.reject("Enter a valid binomial event, trial count, success count, and probability.")
            return
        }
        runAsync(call) {
            val result = try {
                if (event == "exactly") {
                    ProbabilityEngine.exactly(trials, successes, probability)
                } else {
                    ProbabilityEngine.atMost(trials, successes, probability)
                }
            } catch (error: IllegalArgumentException) {
                throw IOException(error.message ?: "The probability inputs are invalid.")
            }
            JSObject()
                .put("event", event)
                .put("trials", trials)
                .put("successes", successes)
                .put("probability", probability)
                .put("result", result)
        }
    }

    @PluginMethod
    fun calculateFinance(call: PluginCall) {
        val operation = call.getString("operation").orEmpty()
        val periodicRate = call.getDouble("periodicRate")
        if (periodicRate == null) {
            call.reject("Enter the interest rate per period.")
            return
        }
        val periods = call.getInt("periods") ?: 0
        val amount = call.getDouble("amount") ?: 0.0
        val cashFlows = call.getString("cashFlows").orEmpty()
        runAsync(call) {
            val result = try {
                when (operation) {
                    "futureValue" -> FinanceEngine.futureValue(amount, periodicRate, periods)
                    "presentValue" -> FinanceEngine.presentValue(amount, periodicRate, periods)
                    "periodicPayment" -> FinanceEngine.periodicPayment(amount, periodicRate, periods)
                    "netPresentValue" -> {
                        val values = cashFlows.split(";").map { token ->
                            token.trim().toDoubleOrNull()
                                ?: throw IllegalArgumentException("Separate finite cash flows with semicolons.")
                        }
                        FinanceEngine.netPresentValue(periodicRate, values)
                    }
                    else -> throw IllegalArgumentException("Choose a supported finance calculation.")
                }
            } catch (error: IllegalArgumentException) {
                throw IOException(error.message ?: "The finance inputs are invalid.")
            }
            JSObject()
                .put("operation", operation)
                .put("result", result)
        }
    }

    @PluginMethod
    fun generateStudyQuestions(call: PluginCall) {
        val topic = call.getString("topic")?.trim().orEmpty()
        runAsync(call) {
            val sourceChunks = database.searchChunks(topic, 8)
            if (sourceChunks.isEmpty()) {
                throw IOException(
                    "No document passages match this topic. Try different keywords or import relevant notes."
                )
            }
            val questions = StudyQuestionGenerator.generate(topic, sourceChunks)
            if (questions.isEmpty()) {
                throw IOException("No safe source-derived question could be created. Import a longer document.")
            }
            questions.forEach(database::insertStudyQuestion)
            val list = JSArray()
            database.listStudyQuestions(true).forEach { list.put(it.toJson()) }
            JSObject().put("questions", list)
        }
    }

    @PluginMethod
    fun submitStudyAnswer(call: PluginCall) {
        val questionId = call.getString("questionId")?.trim().orEmpty()
        val answer = call.getString("answer")?.trim().orEmpty()
        if (questionId.isEmpty()) {
            call.reject("Choose a study question.")
            return
        }
        if (answer.isEmpty()) {
            call.reject("Enter an answer.")
            return
        }
        runAsync(call) {
            val question = database.getStudyQuestion(questionId)
                ?: throw IOException("The study question is no longer available.")
            val correct = normalizeAnswer(answer) == normalizeAnswer(question.answer)
            val attempt = QuestionAttempt(
                id = UUID.randomUUID().toString(),
                questionId = question.id,
                answer = answer,
                isCorrect = correct,
                createdAt = System.currentTimeMillis(),
            )
            database.recordQuestionAttempt(attempt, question)
            val updated = database.getStudyQuestion(question.id)
                ?: throw IOException("Could not update the study question.")
            JSObject()
                .put("isCorrect", correct)
                .put("correctAnswer", question.answer)
                .put("sourceText", question.sourceText)
                .put("documentName", question.documentName)
                .put("pageStart", question.pageStart)
                .put("mastered", updated.mastered)
        }
    }

    @PluginMethod
    fun importDocument(call: PluginCall) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(call, intent, "handleDocumentPicked")
    }

    @ActivityCallback
    private fun handleDocumentPicked(call: PluginCall, result: ActivityResult) {
        if (result.resultCode != Activity.RESULT_OK) {
            call.reject("Document selection was cancelled.")
            return
        }
        val uri = result.data?.data
            ?: run {
                call.reject("The selected document could not be opened.")
                return
            }
        runAsync(call) { importDocumentFile(uri).toJson() }
    }

    @PluginMethod
    fun deleteDocument(call: PluginCall) {
        val documentId = call.getString("documentId")?.trim().orEmpty()
        if (documentId.isEmpty()) {
            call.reject("Choose a document to remove.")
            return
        }
        runAsync(call) {
            database.deleteDocument(documentId)
            JSObject().put("deletedDocumentId", documentId)
        }
    }

    @PluginMethod
    fun importModel(call: PluginCall) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(
                Intent.EXTRA_MIME_TYPES,
                arrayOf("application/octet-stream", "application/x-gguf", "application/gguf"),
            )
        }
        startActivityForResult(call, intent, "handleModelPicked")
    }

    @ActivityCallback
    private fun handleModelPicked(call: PluginCall, result: ActivityResult) {
        if (result.resultCode != Activity.RESULT_OK) {
            call.reject("Model selection was cancelled.")
            return
        }
        val uri = result.data?.data
        if (uri == null) {
            call.reject("The selected file could not be opened.")
            return
        }
        runAsync(call) { importModelFile(uri).toJson() }
    }

    @PluginMethod
    fun loadModel(call: PluginCall) {
        val modelId = call.getString("modelId")?.trim().orEmpty()
        if (modelId.isEmpty()) {
            call.reject("Choose an imported GGUF model first.")
            return
        }
        runAsync(call) {
            val model = database.getModel(modelId)
                ?: throw IOException("The selected model is no longer available.")
            val file = File(model.path)
            if (!file.isFile || file.length() != model.bytes) {
                throw IOException("The local model file is missing or damaged; remove and re-import it.")
            }
            val memory = getContext().getSystemService(ActivityManager::class.java)
            val memoryInfo = ActivityManager.MemoryInfo().also(memory::getMemoryInfo)
            val requiredBytes = ModelMemoryPolicy.estimatedRequiredBytes(model.bytes)
            if (memoryInfo.availMem < requiredBytes) {
                throw IOException(
                    "Not enough available RAM for this model. Estimated need: " +
                        "${formatBytes(requiredBytes)}; currently available: ${formatBytes(memoryInfo.availMem)}.",
                )
            }
            val threads = ModelMemoryPolicy.recommendedThreads(Runtime.getRuntime().availableProcessors())
            if (!LlamaNative.nativeLoadModel(file.absolutePath, threads)) {
                throw IOException("The local inference runtime could not load this model.")
            }
            database.selectModel(model.id)
            loadedModelId = model.id
            JSObject()
                .put("modelId", model.id)
                .put("name", model.name)
                .put("contextTokens", ModelMemoryPolicy.CONTEXT_TOKENS)
                .put("threads", threads)
                .put("estimatedRamBytes", requiredBytes)
        }
    }

    @PluginMethod
    fun unloadModel(call: PluginCall) = runAsync(call) {
        LlamaNative.nativeUnloadModel()
        loadedModelId = null
        JSObject().put("loadedModelId", JSONObject.NULL)
    }

    @PluginMethod
    fun deleteModel(call: PluginCall) {
        val modelId = call.getString("modelId")?.trim().orEmpty()
        if (modelId.isEmpty()) {
            call.reject("Choose a model to remove.")
            return
        }
        runAsync(call) {
            val model = database.getModel(modelId)
                ?: throw IOException("The selected model is no longer available.")
            if (loadedModelId == modelId) {
                LlamaNative.nativeUnloadModel()
                loadedModelId = null
            }
            val file = File(model.path)
            if (file.exists() && !file.delete()) {
                throw IOException("Could not remove the model file from app storage.")
            }
            database.deleteModel(modelId)
            JSObject().put("deletedModelId", modelId)
        }
    }

    @PluginMethod
    fun createConversation(call: PluginCall) = runAsync(call) {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        database.createConversation(id, "New conversation", now)
        JSObject()
            .put("id", id)
            .put("title", "New conversation")
            .put("updatedAt", now)
    }

    @PluginMethod
    fun getMessages(call: PluginCall) {
        val conversationId = call.getString("conversationId")?.trim().orEmpty()
        if (conversationId.isEmpty()) {
            call.reject("Choose a conversation first.")
            return
        }
        runAsync(call) {
            val messages = JSArray()
            database.listMessages(conversationId).forEach {
                messages.put(it.toJson(database.getAnswerAudit(it.id)))
            }
            JSObject().put("messages", messages)
        }
    }

    @PluginMethod
    fun sendMessage(call: PluginCall) {
        val prompt = call.getString("prompt")?.trim().orEmpty()
        val provider = call.getString("provider")?.trim()?.lowercase() ?: "qwen"

        if (prompt.isEmpty()) {
            call.reject("Enter a question before sending.")
            return
        }
        if (prompt.length > MAX_PROMPT_CHARS) {
            call.reject("Keep each message under $MAX_PROMPT_CHARS characters.")
            return
        }
        if (provider !in setOf("qwen", "gemini")) {
            call.reject("Choose Gemini or Qwen.")
            return
        }
        if (provider == "qwen" && loadedModelId == null) {
            call.reject("Import and load your local Qwen model first.")
            return
        }

        runAsync(call) {
            val conversationId = call.getString("conversationId")
                ?.takeIf(String::isNotBlank)
                ?: UUID.randomUUID().toString().also {
                    database.createConversation(
                        it,
                        prompt.take(MAX_TITLE_CHARS),
                        System.currentTimeMillis(),
                    )
                }

            val userMessage = ChatMessage(
                id = UUID.randomUUID().toString(),
                conversationId = conversationId,
                role = "user",
                content = prompt,
                createdAt = System.currentTimeMillis(),
            )
            database.addMessage(userMessage)

            val history = database.listMessages(conversationId, HISTORY_LIMIT).dropLast(1)
            val evidence = database.searchChunks(prompt, 4)

            val contextualPrompt = buildString {
                appendLine("You are Pocket Academic, a careful academic study assistant.")
                appendLine("Explain reasoning clearly. Never invent document citations.")
                if (history.isNotEmpty()) {
                    appendLine("Conversation history:")
                    history.forEach { message ->
                        append(message.role.replaceFirstChar(Char::uppercase))
                        append(": ")
                        appendLine(message.content)
                    }
                    appendLine()
                }
                if (evidence.isNotEmpty()) {
                    appendLine("Trusted local document excerpts:")
                    evidence.forEachIndexed { index, chunk ->
                        append("[${index + 1}] ")
                        append(chunk.documentName)
                        append(", page ")
                        append(chunk.pageStart)
                        if (chunk.pageEnd != chunk.pageStart) {
                            append("-")
                            append(chunk.pageEnd)
                        }
                        append(": ")
                        appendLine(chunk.content.take(1_200))
                    }
                    appendLine("For questions about these documents, answer only from the excerpts. Cite [1], [2], etc. If they do not answer the question, say so.")
                    appendLine()
                }
                append("Current question: ")
                append(prompt)
            }

            val response = when (provider) {
                "qwen" -> LlamaNative.nativeGenerate(
                    contextualPrompt,
                    MAX_RESPONSE_TOKENS,
                )?.trim()?.takeIf(String::isNotEmpty)
                    ?: throw IOException("The local model returned an empty response.")

                "gemini" -> {
                    val firebaseModel: GenerativeModel =
                        FirebaseAI.getInstance(FirebaseApp.getInstance(), GenerativeBackend.googleAI())
                            .generativeModel(GEMINI_MODEL_NAME)
                    val model = GenerativeModelFutures.from(firebaseModel)
                    val content = Content.Builder()
                        .text(contextualPrompt)
                        .build()
                    model.generateContent(content).get().text?.trim()
                        ?.takeIf(String::isNotEmpty)
                        ?: throw IOException("Gemini returned an empty response.")
                }

                else -> throw IOException("Unknown AI provider.")
            }

            val audit = AnswerEvidenceAuditor.audit(response, evidence)
            val assistantMessage = ChatMessage(
                id = UUID.randomUUID().toString(),
                conversationId = conversationId,
                role = "assistant",
                content = response,
                createdAt = System.currentTimeMillis(),
            )
            val auditJson = audit.toJson()
            database.addMessage(
                assistantMessage,
                StoredAnswerAudit(
                    status = audit.status,
                    reportJson = auditJson.toString(),
                ),
            )
            JSObject()
                .put("conversationId", conversationId)
                .put("message", assistantMessage.toJson(database.getAnswerAudit(assistantMessage.id)))
        }
    }

    override fun handleOnDestroy() {
        worker.execute {
            LlamaNative.nativeUnloadModel()
            loadedModelId = null
            database.close()
        }
        worker.shutdown()
        super.handleOnDestroy()
    }

    private fun importDocumentFile(uri: Uri): AcademicDocument {
        val resolver = getContext().contentResolver
        val metadata = resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        ).use { cursor -> cursor?.readModelMetadata() }
        val name = metadata?.first?.takeIf(String::isNotBlank) ?: "study-document"
        val extension = name.substringAfterLast('.', "").lowercase()
        val mimeType = when (extension) {
            "pdf" -> "application/pdf"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "txt", "md", "csv" -> "text/plain"
            else -> throw IOException("Supported document types are PDF, DOCX, TXT, MD, and CSV.")
        }
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("Android could not read the selected document.")
        if (bytes.isEmpty()) throw IOException("The selected document is empty.")
        if (bytes.size > MAX_DOCUMENT_BYTES) {
            throw IOException("Keep documents under ${MAX_DOCUMENT_BYTES / (1024 * 1024)} MiB for mobile indexing.")
        }

        val pages = when (extension) {
            "pdf" -> DocumentExtractor.extractPdf(getContext(), bytes)
            "docx" -> DocumentExtractor.extractDocx(bytes)
            else -> DocumentExtractor.extractText(bytes)
        }
        if (pages.isEmpty()) throw IOException("No readable text was found in the document.")

        val id = UUID.randomUUID().toString()
        val document = AcademicDocument(
            id = id,
            name = name,
            mimeType = mimeType,
            bytes = bytes.size.toLong(),
            importedAt = System.currentTimeMillis(),
        )
        val chunks = DocumentExtractor.chunkPages(pages, id).map { it.copy(documentName = name) }
        if (chunks.isEmpty()) throw IOException("The document did not produce any searchable chunks.")
        database.insertDocument(document, chunks)
        return document
    }

    private fun importModelFile(uri: Uri): LocalModel {
        val resolver = getContext().contentResolver
        val metadata = resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        ).use { cursor -> cursor?.readModelMetadata() }
        val name = metadata?.first?.takeIf(String::isNotBlank) ?: "local-model.gguf"
        if (!name.endsWith(".gguf", ignoreCase = true)) {
            throw IOException("Choose a GGUF model file. No model is downloaded by the app.")
        }
        val expectedBytes = metadata?.second ?: -1L
        val modelDirectory = File(getContext().filesDir, "models")
        if (!modelDirectory.exists() && !modelDirectory.mkdirs()) {
            throw IOException("Could not create private model storage.")
        }
        val initialFreeBytes = StatFs(modelDirectory.absolutePath).availableBytes
        if (expectedBytes > 0 && expectedBytes + DISK_RESERVE_BYTES > initialFreeBytes) {
            throw IOException("Not enough app storage to import this model.")
        }

        val id = UUID.randomUUID().toString()
        val temporaryFile = File(modelDirectory, "$id.gguf.part")
        val modelFile = File(modelDirectory, "$id.gguf")
        var copiedBytes = 0L
        try {
            val input = resolver.openInputStream(uri)
                ?: throw IOException("Android could not read the selected model.")
            input.use { source ->
                FileOutputStream(temporaryFile).use { destination ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        copiedBytes += count
                        if (copiedBytes + DISK_RESERVE_BYTES > initialFreeBytes) {
                            throw IOException("Model import stopped: insufficient app storage.")
                        }
                        destination.write(buffer, 0, count)
                    }
                    destination.fd.sync()
                }
            }
            if (copiedBytes == 0L || (expectedBytes > 0 && copiedBytes != expectedBytes)) {
                throw IOException("The selected model file is empty or incomplete.")
            }
            if (!temporaryFile.renameTo(modelFile)) {
                throw IOException("Could not finalize the imported model file.")
            }
            val model = LocalModel(
                id = id,
                name = name,
                path = modelFile.absolutePath,
                bytes = copiedBytes,
                importedAt = System.currentTimeMillis(),
                selected = false,
            )
            database.insertModel(model)
            return model
        } catch (error: Exception) {
            temporaryFile.delete()
            modelFile.delete()
            throw error
        }
    }

    private fun runAsync(call: PluginCall, task: () -> JSObject) {
        worker.execute {
            try {
                val value = task()
                getActivity().runOnUiThread { call.resolve(value) }
            } catch (error: Exception) {
                val message = error.message ?: "Offline operation failed."
                getActivity().runOnUiThread { call.reject(message) }
            }
        }
    }

    private fun Cursor.readModelMetadata(): Pair<String?, Long?> {
        if (!moveToFirst()) return null to null
        val nameIndex = getColumnIndex(OpenableColumns.DISPLAY_NAME)
        val sizeIndex = getColumnIndex(OpenableColumns.SIZE)
        val name = if (nameIndex >= 0) getString(nameIndex) else null
        val size = if (sizeIndex >= 0 && !isNull(sizeIndex)) getLong(sizeIndex) else null
        return name to size
    }

    private fun LocalModel.toJson() = JSObject()
        .put("id", id)
        .put("name", name)
        .put("bytes", bytes)
        .put("importedAt", importedAt)
        .put("selected", selected)

    private fun Conversation.toJson() = JSObject()
        .put("id", id)
        .put("title", title)
        .put("updatedAt", updatedAt)

    private fun AcademicDocument.toJson() = JSObject()
        .put("id", id)
        .put("name", name)
        .put("mimeType", mimeType)
        .put("bytes", bytes)
        .put("importedAt", importedAt)

    private fun MathVerification.toJson() = JSObject()
        .put("id", id)
        .put("expression", expression)
        .put("claimedAnswer", claimedAnswer ?: JSONObject.NULL)
        .put("computedAnswer", computedAnswer)
        .put("isCorrect", isCorrect)
        .put("createdAt", createdAt)

    private fun StudyQuestion.toJson() = JSObject()
        .put("id", id)
        .put("prompt", prompt)
        .put("answer", answer)
        .put("documentId", documentId)
        .put("documentName", documentName)
        .put("pageStart", pageStart)
        .put("pageEnd", pageEnd)
        .put("sourceText", sourceText)
        .put("correctStreak", correctStreak)
        .put("mastered", mastered)
        .put("createdAt", createdAt)

    private fun normalizeAnswer(answer: String): String =
        answer.lowercase().replace(Regex("[^a-z0-9]+"), "")

    private fun ChatMessage.toJson(audit: StoredAnswerAudit? = null) = JSObject()
        .put("id", id)
        .put("conversationId", conversationId)
        .put("role", role)
        .put("content", content)
        .put("createdAt", createdAt)
        .put("evidenceAudit", audit?.let { JSONObject(it.reportJson) } ?: JSONObject.NULL)

    private fun AnswerEvidenceAudit.toJson(): JSObject {
        val claims = JSArray()
        this.claims.forEach { claim ->
            val matches = JSArray()
            claim.matches.forEach { match ->
                val terms = JSArray()
                match.sharedTerms.forEach { terms.put(it) }
                matches.put(
                    JSObject()
                        .put("documentName", match.documentName)
                        .put("pageStart", match.pageStart)
                        .put("pageEnd", match.pageEnd)
                        .put("sharedTerms", terms)
                        .put("excerpt", match.excerpt),
                )
            }
            claims.put(JSObject().put("claim", claim.claim).put("matches", matches))
        }
        return JSObject().put("status", status).put("claims", claims)
    }

    private fun formatBytes(bytes: Long): String {
        val gib = bytes.toDouble() / (1024.0 * 1024 * 1024)
        return String.format("%.1f GiB", gib)
    }

    private companion object {
        const val GEMINI_MODEL_NAME = "gemini-4-hydrogen"
        const val MAX_PROMPT_CHARS = 8_000
        const val MAX_TITLE_CHARS = 60
        const val MAX_RESPONSE_TOKENS = 128
        const val HISTORY_LIMIT = 12
        const val DISK_RESERVE_BYTES = 64L * 1024 * 1024
        const val MAX_DOCUMENT_BYTES = 30 * 1024 * 1024
    }
}
