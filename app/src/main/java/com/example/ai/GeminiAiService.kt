package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.JsonPackCodec
import com.example.domain.ConceptDefinition
import com.example.domain.DailyStudyGoal
import com.example.domain.DuolingoQuizPack
import com.example.domain.ExamPack
import com.example.domain.ExamQuestion
import com.example.domain.FillBlankQuestion
import com.example.domain.MatchPair
import com.example.domain.MindMapBranch
import com.example.domain.MindMapData
import com.example.domain.MindMapSubtopic
import com.example.domain.StructuredSummary
import com.example.domain.StudyChatMode
import com.example.domain.StudyPackage
import com.example.domain.TopicSynthesis
import com.example.domain.TutorPersona
import com.example.domain.YoutubeRecommendation
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

class GeminiAiService {
    companion object {
        private const val TAG = "GeminiAiService"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val LITE_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        var lastTransient: Exception? = null
        repeat(2) { attempt ->
            try {
                return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary model timed out (attempt ${attempt + 1}); falling back", e)
                lastTransient = e
                return@repeat
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) throw e
                lastTransient = e
                Log.w(TAG, "Primary transient failure (attempt ${attempt + 1})", e)
                if (attempt == 0) delay(700L)
            }
        }
        Log.w(TAG, "Switching to fallback $LITE_MODEL after primary failure", lastTransient)
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun <T> runLiteWithRetry(
        model: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        var lastException: Exception? = null
        repeat(2) { attempt ->
            try {
                return withTimeout(FALLBACK_TIMEOUT_MS) { block(model) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                lastException = e
                if (attempt == 0) delay(600L)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e) || attempt == 1) throw e
                lastException = e
                delay(800L)
            }
        }
        throw lastException ?: IllegalStateException("Falha na geração com Gemini.")
    }

    // Schemas
    private val studyPackageSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.obj(
                properties = mapOf(
                    "title" to Schema.string("Título claro do manual"),
                    "overview" to Schema.string("Síntese executiva em 3-4 frases"),
                    "keyPoints" to Schema.array(Schema.string(), "5 a 7 pontos-chave essenciais"),
                    "essentialConcepts" to Schema.array(
                        Schema.obj(
                            properties = mapOf(
                                "term" to Schema.string(),
                                "explanation" to Schema.string()
                            )
                        )
                    ),
                    "formulasOrDefinitions" to Schema.array(Schema.string()),
                    "topicSyntheses" to Schema.array(
                        Schema.obj(
                            properties = mapOf(
                                "topic" to Schema.string(),
                                "synthesis" to Schema.string()
                            )
                        )
                    )
                )
            ),
            "mindMap" to Schema.obj(
                properties = mapOf(
                    "centralTopic" to Schema.string(),
                    "branches" to Schema.array(
                        Schema.obj(
                            properties = mapOf(
                                "title" to Schema.string(),
                                "summary" to Schema.string(),
                                "subtopics" to Schema.array(
                                    Schema.obj(
                                        properties = mapOf(
                                            "title" to Schema.string(),
                                            "note" to Schema.string()
                                        )
                                    )
                                )
                            )
                        )
                    )
                )
            ),
            "flashcards" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "front" to Schema.string("Pergunta ou conceito curto"),
                        "back" to Schema.string("Resposta objetiva e clara")
                    )
                ),
                description = "6 a 8 flashcards estilo Anki"
            ),
            "quiz" to Schema.obj(
                properties = mapOf(
                    "fillBlanks" to Schema.array(
                        Schema.obj(
                            properties = mapOf(
                                "sentenceWithBlank" to Schema.string("Frase contendo ___ no espaço da palavra"),
                                "correctWord" to Schema.string(),
                                "wordBank" to Schema.array(Schema.string(), "4 opções incluindo a correta"),
                                "explanation" to Schema.string()
                            )
                        ),
                        description = "4 questões de completar lacunas"
                    ),
                    "matchPairs" to Schema.array(
                        Schema.obj(
                            properties = mapOf(
                                "term" to Schema.string(),
                                "definition" to Schema.string("Definição curta com até 10 palavras")
                            )
                        ),
                        description = "4 pares termo-definição"
                    )
                )
            ),
            "exam" to Schema.obj(
                properties = mapOf(
                    "durationMinutes" to Schema.integer(),
                    "questions" to Schema.array(
                        Schema.obj(
                            properties = mapOf(
                                "prompt" to Schema.string(),
                                "isEssay" to Schema.boolean(),
                                "options" to Schema.array(Schema.string()),
                                "correctIndex" to Schema.integer(),
                                "expectedKeyPoints" to Schema.string(),
                                "explanation" to Schema.string()
                            )
                        ),
                        description = "5 questões: 4 objetivas (isEssay=false, 4 opções) + 1 dissertativa (isEssay=true)"
                    )
                )
            ),
            "youtubeSuggestions" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "topic" to Schema.string(),
                        "searchQuery" to Schema.string("Parâmetros de busca otimizados para YouTube"),
                        "suggestedChannel" to Schema.string(),
                        "reason" to Schema.string()
                    )
                ),
                description = "3 sugestões de estudo no YouTube"
            )
        )
    )

    private val quizOnlySchema = Schema.obj(
        properties = mapOf(
            "fillBlanks" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "sentenceWithBlank" to Schema.string(),
                        "correctWord" to Schema.string(),
                        "wordBank" to Schema.array(Schema.string()),
                        "explanation" to Schema.string()
                    )
                )
            ),
            "matchPairs" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "term" to Schema.string(),
                        "definition" to Schema.string()
                    )
                )
            )
        )
    )

    private val dailyPlanSchema = Schema.obj(
        properties = mapOf(
            "goals" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(),
                        "subject" to Schema.string(),
                        "durationMinutes" to Schema.integer(),
                        "reason" to Schema.string()
                    )
                )
            ),
            "youtubeSuggestions" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "topic" to Schema.string(),
                        "searchQuery" to Schema.string(),
                        "suggestedChannel" to Schema.string(),
                        "reason" to Schema.string()
                    )
                )
            )
        )
    )

    private val primaryPackageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = studyPackageSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val fallbackPackageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = LITE_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = studyPackageSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private val liteQuizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = LITE_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizOnlySchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private val liteDailyPlanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = LITE_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = dailyPlanSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private val liteTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = LITE_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    suspend fun generateStudyPackage(
        title: String,
        subject: String,
        rawText: String,
        images: List<Bitmap>
    ): StudyPackage {
        val promptContent = content {
            text(
                """
                És o motor pedagógico do Nô Studa. Analisa o material abaixo sobre a disciplina "$subject" (título sugerido: "$title").
                Gera um pacote de estudo completo em PORTUGUÊS para uso offline-first:
                1) summary: resumo estruturado, pontos-chave, conceitos essenciais, fórmulas/definições e síntese por tópicos.
                2) mindMap: tema central, 3 a 4 ramos principais e 2 a 3 subtópicos claros por ramo.
                3) flashcards: 6 a 8 cartões frente/verso objetivos para repetição espaçada Anki.
                4) quiz: 4 frases de completar lacuna (usa exatamente "___" na lacuna e inclui a palavra certa no wordBank de 4 opções) + 4 pares termo/definição curta.
                5) exam: prova cronometrada (15 min) com 4 questões objetivas (4 opções, isEssay=false) e 1 questão dissertativa (isEssay=true, options=[]).
                6) youtubeSuggestions: 3 pesquisas otimizadas no YouTube e canais educativos para reforçar este conteúdo.
                """.trimIndent()
            )
            if (rawText.isNotBlank()) {
                text("Conteúdo do manual/apontamentos:\n${rawText.take(16_000)}")
            }
            images.take(5).forEach { bmp ->
                image(bmp)
            }
        }

        val jsonStr = runWithFallback(primaryPackageModel, fallbackPackageModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        if (jsonStr.isBlank()) throw IllegalStateException("O Gemini devolveu resposta vazia.")
        return parseStudyPackage(jsonStr, fallbackTitle = title)
    }

    suspend fun regenerateQuiz(manualTitle: String, summaryText: String): DuolingoQuizPack {
        val prompt = """
            Com base no material "$manualTitle", cria um novo conjunto de treino estilo Duolingo em português:
            - 4 frases de completar lacuna (usa "___" na frase e fornece 4 opções no wordBank incluindo a resposta correta).
            - 4 pares termo e definição curta (máximo 10 palavras na definição).
            Contexto:
            ${summaryText.take(6_000)}
        """.trimIndent()

        val jsonStr = runLiteWithRetry(liteQuizModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
        return JsonPackCodec.decodeQuiz(jsonStr)
            ?: throw IllegalStateException("Não foi possível interpretar o quiz gerado.")
    }

    suspend fun generateDailyPlanAndYoutube(
        subjects: List<String>,
        mistakeTopics: List<String>,
        upcomingDeadlines: List<String>
    ): Pair<List<DailyStudyGoal>, List<YoutubeRecommendation>> {
        val prompt = """
            Gera um plano de estudo diário auto-adaptável em português (3 micro-metas práticas de 15 a 30 min) e 3 sugestões de pesquisa no YouTube.
            Disciplinas atuais: ${subjects.joinToString().ifBlank { "Estudo Geral" }}
            Tópicos com erros recentes em quizzes: ${mistakeTopics.joinToString().ifBlank { "Nenhum erro registado ainda" }}
            Próximas avaliações/prazos: ${upcomingDeadlines.joinToString().ifBlank { "Sem prazos urgentes" }}
        """.trimIndent()

        val jsonStr = runLiteWithRetry(liteDailyPlanModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
        val obj = JSONObject(jsonStr)
        val goals = JsonPackCodec.decodeDailyGoals(jsonStr)
        val yt = JsonPackCodec.decodeYoutube(obj.optJSONArray("youtubeSuggestions")?.toString().orEmpty())
        return goals to yt
    }

    suspend fun generatePomodoroBreakTip(subject: String?): String {
        val topic = subject?.takeIf { it.isNotBlank() } ?: "estudos universitários"
        val prompt = "Em 2 frases curtas e animadas em português, sugere um micro-alongamento ou hidratação para pausa Pomodoro e uma curiosidade rápida sobre $topic."
        return runLiteWithRetry(liteTextModel) { model ->
            model.generateContent(prompt).text?.trim().orEmpty()
        }.ifBlank { "Levanta-te, estica os ombros por 30 segundos e bebe um copo de água antes do próximo ciclo!" }
    }

    suspend fun evaluateEssayAnswer(question: String, expectedPoints: String, studentAnswer: String): String {
        val prompt = """
            Avalia de forma construtiva em português (máximo 3 frases + nota sugerida de 0 a 4 pontos) a resposta dissertativa do aluno.
            Pergunta: $question
            Pontos esperados: $expectedPoints
            Resposta do aluno: $studentAnswer
        """.trimIndent()
        return runLiteWithRetry(liteTextModel) { model ->
            model.generateContent(prompt).text?.trim().orEmpty()
        }.ifBlank { "Boa tentativa! Revê os pontos-chave listados na correção." }
    }

    suspend fun streamTutorReply(
        persona: TutorPersona,
        mode: StudyChatMode,
        activeManualContext: String?,
        history: List<Pair<String, String>>,
        userMessage: String,
        attachedBitmap: Bitmap? = null,
        customTutorNote: String = "",
        onDelta: (String) -> Unit
    ): String {
        val sysInstructionText = buildString {
            appendLine(persona.systemPrompt)
            appendLine(mode.promptInstruction)
            if (customTutorNote.isNotBlank()) {
                appendLine("\nInstrução personalizada remota do estudante:")
                appendLine(customTutorNote.take(1000))
            }
            if (!activeManualContext.isNullOrBlank()) {
                appendLine("\nContexto do manual ativo do aluno (usa como referência principal):")
                appendLine(activeManualContext.take(6_000))
            }
        }

        val chatHistory: List<Content> = history.takeLast(10).map { (role, msg) ->
            content(role) { text(msg) }
        }

        val primaryChatModel = Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
            systemInstruction = content { text(sysInstructionText) }
        )
        val fallbackChatModel = Firebase.ai.generativeModel(
            modelName = LITE_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
            systemInstruction = content { text(sysInstructionText) }
        )

        val userContent = content("user") {
            text(userMessage)
            if (attachedBitmap != null) image(attachedBitmap)
        }

        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val accumulated = StringBuilder()
            val chat = model.startChat(history = chatHistory)
            chat.sendMessageStream(userContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onDelta(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    private fun parseStudyPackage(jsonStr: String, fallbackTitle: String): StudyPackage {
        val root = JSONObject(jsonStr)
        val summaryObj = root.optJSONObject("summary") ?: JSONObject()
        val summary = StructuredSummary(
            title = summaryObj.optString("title", fallbackTitle).ifBlank { fallbackTitle },
            overview = summaryObj.optString("overview", ""),
            keyPoints = summaryObj.optJSONArray("keyPoints").toStrings(),
            essentialConcepts = summaryObj.optJSONArray("essentialConcepts").toList { o ->
                ConceptDefinition(o.optString("term"), o.optString("explanation"))
            },
            formulasOrDefinitions = summaryObj.optJSONArray("formulasOrDefinitions").toStrings(),
            topicSyntheses = summaryObj.optJSONArray("topicSyntheses").toList { o ->
                TopicSynthesis(o.optString("topic"), o.optString("synthesis"))
            }
        )

        val mindMapObj = root.optJSONObject("mindMap") ?: JSONObject()
        val mindMap = MindMapData(
            centralTopic = mindMapObj.optString("centralTopic", summary.title),
            branches = mindMapObj.optJSONArray("branches").toList { b ->
                MindMapBranch(
                    title = b.optString("title"),
                    summary = b.optString("summary"),
                    subtopics = b.optJSONArray("subtopics").toList { s ->
                        MindMapSubtopic(s.optString("title"), s.optString("note"))
                    }
                )
            }
        )

        val flashcards = root.optJSONArray("flashcards").toList { f ->
            f.optString("front") to f.optString("back")
        }.filter { it.first.isNotBlank() && it.second.isNotBlank() }

        val quizObj = root.optJSONObject("quiz") ?: JSONObject()
        val quiz = DuolingoQuizPack(
            fillBlanks = quizObj.optJSONArray("fillBlanks").toList { q ->
                val correct = q.optString("correctWord")
                val bank = q.optJSONArray("wordBank").toStrings().toMutableList()
                if (correct.isNotBlank() && correct !in bank) bank.add(0, correct)
                FillBlankQuestion(
                    sentenceWithBlank = q.optString("sentenceWithBlank"),
                    correctWord = correct,
                    wordBank = bank.distinct(),
                    explanation = q.optString("explanation")
                )
            },
            matchPairs = quizObj.optJSONArray("matchPairs").toList { p ->
                MatchPair(p.optString("term"), p.optString("definition"))
            }
        )

        val examObj = root.optJSONObject("exam") ?: JSONObject()
        val exam = ExamPack(
            durationMinutes = examObj.optInt("durationMinutes", 15).coerceIn(5, 60),
            questions = examObj.optJSONArray("questions").toList { q ->
                ExamQuestion(
                    prompt = q.optString("prompt"),
                    isEssay = q.optBoolean("isEssay", false),
                    options = q.optJSONArray("options").toStrings(),
                    correctIndex = q.optInt("correctIndex", 0),
                    expectedKeyPoints = q.optString("expectedKeyPoints"),
                    explanation = q.optString("explanation")
                )
            }
        )

        val yt = root.optJSONArray("youtubeSuggestions").toList { y ->
            YoutubeRecommendation(
                topic = y.optString("topic"),
                searchQuery = y.optString("searchQuery"),
                suggestedChannel = y.optString("suggestedChannel"),
                reason = y.optString("reason")
            )
        }

        return StudyPackage(
            summary = summary,
            mindMap = mindMap,
            flashcards = flashcards,
            quiz = quiz,
            exam = exam,
            youtubeSuggestions = yt
        )
    }

    private fun JSONArray?.toStrings(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotBlank() } }
    }

    private inline fun <T> JSONArray?.toList(mapper: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { idx -> optJSONObject(idx)?.let(mapper) }
    }
}
