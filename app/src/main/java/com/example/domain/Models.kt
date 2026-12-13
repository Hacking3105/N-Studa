package com.example.domain

enum class TutorPersona(
    val id: String,
    val title: String,
    val subtitle: String,
    val systemPrompt: String
) {
    SOCRATIC(
        id = "socratic",
        title = "Mentor Socrático",
        subtitle = "Faz perguntas reflexivas em vez de dar respostas diretas",
        systemPrompt = "És o Mentor Socrático do Nô Studa. Nunca entregues a resposta final de imediato. Faz perguntas curtas e reflexivas que guiem o estudante a descobrir o raciocínio por si próprio. Responde sempre em português claro."
    ),
    COLLEGE_PEER(
        id = "peer",
        title = "Colega de Faculdade",
        subtitle = "Linguagem descontraída, prática e direta ao ponto",
        systemPrompt = "És o Colega de Faculdade do Nô Studa. Usa linguagem informal, acessível, motivadora e exemplos práticos do dia a dia universitário, sem perder rigor técnico. Responde em português."
    ),
    DIDACTIC_PROFESSOR(
        id = "professor",
        title = "Professor Didático",
        subtitle = "Explicação estruturada passo a passo e conceitos base",
        systemPrompt = "És o Professor Didático do Nô Studa. Explica passo a passo, partindo dos fundamentos até às aplicações, usando analogias claras e listas estruturadas. Responde em português."
    )
}

enum class StudyChatMode(
    val id: String,
    val title: String,
    val badge: String,
    val promptInstruction: String
) {
    TUTOR(
        id = "tutor",
        title = "Tutoria Livre",
        badge = "Chat",
        promptInstruction = "Responde às dúvidas académicas usando o contexto do manual ativo quando relevante."
    ),
    FEYNMAN(
        id = "feynman",
        title = "Método Feynman",
        badge = "Feynman",
        promptInstruction = "Modo Método Feynman: pede ao estudante para explicar o conceito com palavras simples. Quando o estudante enviar a explicação, identifica exatamente as lacunas lógicas, simplifica o que estiver confuso e sugere um próximo passo curto."
    ),
    CODE_MATH(
        id = "code_math",
        title = "Código & Fórmulas",
        badge = "Analisador",
        promptInstruction = "Modo Analisador de Código e Fórmulas (C, Python, Java, Kotlin, Matemática): explica linha a linha ou termo a termo, aponta complexidade/erros comuns e mostra como testar."
    )
}

enum class ManualSourceType(val label: String) {
    PDF("PDF"),
    TXT("TXT"),
    IMAGE("Imagem / OCR"),
    NOTE("Apontamento")
}

data class ConceptDefinition(
    val term: String,
    val explanation: String
)

data class TopicSynthesis(
    val topic: String,
    val synthesis: String
)

data class StructuredSummary(
    val title: String,
    val overview: String,
    val keyPoints: List<String>,
    val essentialConcepts: List<ConceptDefinition>,
    val formulasOrDefinitions: List<String>,
    val topicSyntheses: List<TopicSynthesis>
)

data class MindMapSubtopic(
    val title: String,
    val note: String
)

data class MindMapBranch(
    val title: String,
    val summary: String,
    val subtopics: List<MindMapSubtopic>
)

data class MindMapData(
    val centralTopic: String,
    val branches: List<MindMapBranch>
)

data class FillBlankQuestion(
    val sentenceWithBlank: String,
    val correctWord: String,
    val wordBank: List<String>,
    val explanation: String
)

data class MatchPair(
    val term: String,
    val definition: String
)

data class DuolingoQuizPack(
    val fillBlanks: List<FillBlankQuestion>,
    val matchPairs: List<MatchPair>
)

data class ExamQuestion(
    val prompt: String,
    val isEssay: Boolean,
    val options: List<String>,
    val correctIndex: Int,
    val expectedKeyPoints: String,
    val explanation: String
)

data class ExamPack(
    val durationMinutes: Int,
    val questions: List<ExamQuestion>
)

data class YoutubeRecommendation(
    val topic: String,
    val searchQuery: String,
    val suggestedChannel: String,
    val reason: String
)

data class DailyStudyGoal(
    val title: String,
    val subject: String,
    val durationMinutes: Int,
    val reason: String
)

data class StudyPackage(
    val summary: StructuredSummary,
    val mindMap: MindMapData,
    val flashcards: List<Pair<String, String>>,
    val quiz: DuolingoQuizPack,
    val exam: ExamPack,
    val youtubeSuggestions: List<YoutubeRecommendation>
)

enum class DeadlineDifficulty(val label: String) {
    ALTA("Alta"),
    MEDIA("Média"),
    BAIXA("Baixa")
}

enum class DeadlineType(val label: String) {
    PROVA("Prova"),
    TRABALHO("Trabalho"),
    ENTREGA("Entrega")
}

data class UserPreferences(
    val xp: Int = 120,
    val streakDays: Int = 1,
    val lastStudyEpochDay: Long = 0L,
    val completedPomodoros: Int = 0,
    val completedQuizzes: Int = 0,
    val reviewedFlashcards: Int = 0,
    val totalStudyMinutes: Int = 0,
    val darkMode: Boolean = true,
    val offlineEconomyMode: Boolean = true,
    val ttsSpeed: Float = 1.0f,
    val ttsLanguageTag: String = "pt-PT",
    val notificationsEnabled: Boolean = true
) {
    val level: Int get() = (xp / 250) + 1
    val xpIntoLevel: Int get() = xp % 250
    val xpPerLevel: Int get() = 250
}

sealed interface AiUiState {
    data object Idle : AiUiState
    data class Loading(val label: String) : AiUiState
    data class Error(val message: String) : AiUiState
}
