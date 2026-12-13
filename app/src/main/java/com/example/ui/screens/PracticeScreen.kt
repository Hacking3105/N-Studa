package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.JsonPackCodec
import com.example.data.local.ManualEntity
import com.example.domain.DuolingoQuizPack
import com.example.domain.ExamPack
import com.example.ui.components.ActiveManualSelectorBar
import com.example.ui.theme.AmberFocus
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.RoseAlert
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeScreen(
    manuals: List<ManualEntity>,
    activeManual: ManualEntity?,
    onSelectManual: (Long) -> Unit,
    onOpenImport: () -> Unit,
    onRegenerateQuiz: () -> Unit,
    onQuizCompleted: (Int) -> Unit,
    onRecordMistake: (String) -> Unit,
    onEvaluateEssay: suspend (question: String, expectedPoints: String, answer: String) -> String,
    modifier: Modifier = Modifier
) {
    var selectedSubTab by remember { mutableIntStateOf(0) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            ActiveManualSelectorBar(
                manuals = manuals,
                activeManual = activeManual,
                onSelectManual = onSelectManual,
                onOpenImport = onOpenImport,
                modifier = Modifier.padding(top = 6.dp, bottom = 8.dp)
            )

            if (activeManual == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Psychology,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Text("Importa um manual para treinar", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "O Quiz estilo Duolingo e o Simulador de Prova são gerados automaticamente e funcionam offline.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(onClick = onOpenImport) { Text("Importar Material") }
                    }
                }
            } else {
                PrimaryTabRow(selectedTabIndex = selectedSubTab) {
                    Tab(
                        selected = selectedSubTab == 0,
                        onClick = { selectedSubTab = 0 },
                        text = { Text("Quiz Duolingo") },
                        icon = { Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                    Tab(
                        selected = selectedSubTab == 1,
                        onClick = { selectedSubTab = 1 },
                        text = { Text("Simulador Prova") },
                        icon = { Icon(Icons.Rounded.AssignmentTurnedIn, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                }

                when (selectedSubTab) {
                    0 -> DuolingoQuizSubScreen(
                        manual = activeManual,
                        onRegenerate = onRegenerateQuiz,
                        onCompleted = onQuizCompleted,
                        onMistake = onRecordMistake
                    )
                    else -> ExamSimulatorSubScreen(
                        manual = activeManual,
                        onEvaluateEssay = onEvaluateEssay,
                        onExamCompleted = onQuizCompleted
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DuolingoQuizSubScreen(
    manual: ManualEntity,
    onRegenerate: () -> Unit,
    onCompleted: (Int) -> Unit,
    onMistake: (String) -> Unit
) {
    val quiz: DuolingoQuizPack = remember(manual.id, manual.quizJson) {
        JsonPackCodec.decodeQuiz(manual.quizJson) ?: DuolingoQuizPack(emptyList(), emptyList())
    }

    var blankStep by remember(manual.id, manual.quizJson) { mutableIntStateOf(0) }
    var selectedWord by remember(manual.id, manual.quizJson) { mutableStateOf<String?>(null) }
    var checkedBlank by remember(manual.id, manual.quizJson) { mutableStateOf(false) }
    var hearts by remember(manual.id, manual.quizJson) { mutableIntStateOf(3) }
    var sessionXp by remember(manual.id, manual.quizJson) { mutableIntStateOf(0) }
    var inMatchPhase by remember(manual.id, manual.quizJson) { mutableStateOf(quiz.fillBlanks.isEmpty()) }
    var finished by remember(manual.id, manual.quizJson) { mutableStateOf(false) }

    // Match pairs state
    val pairs = quiz.matchPairs
    val shuffledDefs = remember(manual.id, manual.quizJson) { pairs.map { it.definition }.shuffled() }
    var selectedTerm by remember(manual.id, manual.quizJson) { mutableStateOf<String?>(null) }
    var matchedTerms by remember(manual.id, manual.quizJson) { mutableStateOf(setOf<String>()) }
    var matchFeedback by remember(manual.id, manual.quizJson) { mutableStateOf<String?>(null) }

    fun resetQuiz() {
        blankStep = 0
        selectedWord = null
        checkedBlank = false
        hearts = 3
        sessionXp = 0
        inMatchPhase = quiz.fillBlanks.isEmpty()
        finished = false
        selectedTerm = null
        matchedTerms = emptySet()
        matchFeedback = null
    }

    if (quiz.fillBlanks.isEmpty() && quiz.matchPairs.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Sem questões de quiz neste manual.", style = MaterialTheme.typography.titleMedium)
                Button(onClick = onRegenerate) { Text("Gerar Quiz com IA") }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Progress + Hearts + XP
        item {
            val totalSteps = quiz.fillBlanks.size + (if (pairs.isNotEmpty()) 1 else 0)
            val currentStep = if (finished) totalSteps else if (inMatchPhase) quiz.fillBlanks.size else blankStep
            val progress = if (totalSteps == 0) 1f else currentStep.toFloat() / totalSteps.toFloat()

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(3) { i ->
                            Icon(
                                imageVector = if (i < hearts) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Vidas",
                                tint = RoseAlert,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Surface(
                        color = EmeraldMint.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "+$sessionXp XP",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldMint,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                    FilledTonalButton(onClick = onRegenerate) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Novo")
                    }
                }

                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50)),
                    color = EmeraldMint,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            }
        }

        if (finished || hearts <= 0) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(
                        1.5.dp,
                        if (hearts > 0) EmeraldMint else RoseAlert
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = if (hearts > 0) "Sessão Concluída!" else "Vidas Esgotadas!",
                            style = MaterialTheme.typography.headlineSmall,
                            color = if (hearts > 0) EmeraldMint else RoseAlert
                        )
                        Text(
                            text = if (hearts > 0) "Excelente domínio de ${manual.title}. Ganhaste +$sessionXp XP."
                            else "Revê o resumo ou tenta novamente para consolidar os conceitos.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = ::resetQuiz) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Repetir")
                            }
                            Button(onClick = onRegenerate) {
                                Text("Gerar Novo Quiz")
                            }
                        }
                    }
                }
            }
        } else if (!inMatchPhase && blankStep < quiz.fillBlanks.size) {
            val q = quiz.fillBlanks[blankStep]
            val displaySentence = q.sentenceWithBlank.replace(
                "___",
                selectedWord?.let { " [$it] " } ?: " [ _____ ] "
            )
            val isCorrect = selectedWord.equals(q.correctWord, ignoreCase = true)

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            text = "COMPLETAR ESPAÇOS (${blankStep + 1}/${quiz.fillBlanks.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(displaySentence, style = MaterialTheme.typography.titleLarge)

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            q.wordBank.forEach { word ->
                                FilterChip(
                                    selected = selectedWord == word,
                                    onClick = { if (!checkedBlank) selectedWord = word },
                                    label = { Text(word) }
                                )
                            }
                        }

                        if (checkedBlank) {
                            Surface(
                                color = (if (isCorrect) EmeraldMint else RoseAlert).copy(alpha = 0.14f),
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, if (isCorrect) EmeraldMint else RoseAlert)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = if (isCorrect) "Correto! +20 XP" else "Resposta correta: ${q.correctWord}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isCorrect) EmeraldMint else RoseAlert
                                    )
                                    Text(q.explanation, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        if (!checkedBlank) {
                            Button(
                                onClick = {
                                    checkedBlank = true
                                    if (isCorrect) {
                                        sessionXp += 20
                                    } else {
                                        hearts = (hearts - 1).coerceAtLeast(0)
                                        onMistake(q.correctWord)
                                    }
                                },
                                enabled = selectedWord != null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quiz_check_blank_btn")
                            ) {
                                Text("Verificar")
                            }
                        } else {
                            Button(
                                onClick = {
                                    selectedWord = null
                                    checkedBlank = false
                                    if (blankStep + 1 < quiz.fillBlanks.size) {
                                        blankStep++
                                    } else if (pairs.isNotEmpty()) {
                                        inMatchPhase = true
                                    } else {
                                        finished = true
                                        onCompleted(sessionXp)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quiz_next_btn")
                            ) {
                                Text("Continuar")
                            }
                        }
                    }
                }
            }
        } else {
            // Connect matching pairs
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "CONECTAR PALAVRAS-CHAVE (${matchedTerms.size}/${pairs.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Seleciona um termo à esquerda e depois a definição correspondente à direita.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        matchFeedback?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (msg.startsWith("Par")) EmeraldMint else RoseAlert
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pairs.forEach { pair ->
                                    val isMatched = pair.term in matchedTerms
                                    val isSelected = selectedTerm == pair.term
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = when {
                                            isMatched -> EmeraldMint.copy(alpha = 0.16f)
                                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            when {
                                                isMatched -> EmeraldMint
                                                isSelected -> MaterialTheme.colorScheme.primary
                                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                            }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(MaterialTheme.shapes.small)
                                            .clickable(enabled = !isMatched) {
                                                selectedTerm = pair.term
                                                matchFeedback = null
                                            }
                                    ) {
                                        Text(
                                            text = pair.term,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1.25f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                shuffledDefs.forEach { def ->
                                    val ownerPair = pairs.firstOrNull { it.definition == def }
                                    val isMatched = ownerPair?.term in matchedTerms
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = if (isMatched) EmeraldMint.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isMatched) EmeraldMint else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(MaterialTheme.shapes.small)
                                            .clickable(enabled = !isMatched && selectedTerm != null) {
                                                val chosenTerm = selectedTerm ?: return@clickable
                                                if (ownerPair?.term == chosenTerm) {
                                                    val nextSet = matchedTerms + chosenTerm
                                                    matchedTerms = nextSet
                                                    selectedTerm = null
                                                    sessionXp += 15
                                                    matchFeedback = "Par correto! +15 XP"
                                                    if (nextSet.size == pairs.size) {
                                                        finished = true
                                                        onCompleted(sessionXp)
                                                    }
                                                } else {
                                                    hearts = (hearts - 1).coerceAtLeast(0)
                                                    matchFeedback = "Não corresponde a \"$chosenTerm\". Tenta outra!"
                                                    onMistake(chosenTerm)
                                                    selectedTerm = null
                                                }
                                            }
                                    ) {
                                        Text(
                                            text = def,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamSimulatorSubScreen(
    manual: ManualEntity,
    onEvaluateEssay: suspend (String, String, String) -> String,
    onExamCompleted: (Int) -> Unit
) {
    val exam: ExamPack = remember(manual.id, manual.examJson) {
        JsonPackCodec.decodeExam(manual.examJson) ?: ExamPack(15, emptyList())
    }
    val scope = rememberCoroutineScope()

    var examStarted by remember(manual.id) { mutableStateOf(false) }
    var examSubmitted by remember(manual.id) { mutableStateOf(false) }
    var secondsLeft by remember(manual.id) { mutableIntStateOf(exam.durationMinutes * 60) }
    val selectedOptions = remember(manual.id) { mutableStateMapOf<Int, Int>() }
    val essayAnswers = remember(manual.id) { mutableStateMapOf<Int, String>() }
    val essayFeedbacks = remember(manual.id) { mutableStateMapOf<Int, String>() }

    LaunchedEffect(examStarted, examSubmitted) {
        while (examStarted && !examSubmitted && secondsLeft > 0) {
            delay(1000L)
            secondsLeft--
        }
        if (examStarted && !examSubmitted && secondsLeft == 0) {
            examSubmitted = true
        }
    }

    if (exam.questions.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("Nenhuma prova gerada para este manual.", style = MaterialTheme.typography.bodyLarge)
        }
        return
    }

    val mins = secondsLeft / 60
    val secs = secondsLeft % 60
    val timeLabel = "%02d:%02d".format(mins, secs)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Timer, contentDescription = "Cronómetro", tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Simulador Cronometrado", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${exam.questions.size} questões • Escala 0–20",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        color = if (secondsLeft < 60 && examStarted) RoseAlert.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (secondsLeft < 60 && examStarted) RoseAlert else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        if (!examStarted) {
            item {
                Button(
                    onClick = {
                        secondsLeft = exam.durationMinutes * 60
                        examStarted = true
                        examSubmitted = false
                        selectedOptions.clear()
                        essayAnswers.clear()
                        essayFeedbacks.clear()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("start_exam_btn")
                ) {
                    Text("Iniciar Prova (${exam.durationMinutes} min)")
                }
            }
        } else {
            if (examSubmitted) {
                item {
                    val objectiveQs = exam.questions.withIndex().filter { !it.value.isEssay }
                    val correctCount = objectiveQs.count { (idx, q) -> selectedOptions[idx] == q.correctIndex }
                    val totalObj = objectiveQs.size.coerceAtLeast(1)
                    val score20 = (correctCount.toFloat() / totalObj.toFloat()) * 20f
                    val pct = (correctCount * 100) / totalObj

                    Card(
                        colors = CardDefaults.cardColors(containerColor = EmeraldMint.copy(alpha = 0.14f)),
                        border = BorderStroke(1.5.dp, EmeraldMint)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldMint)
                                Text(
                                    text = "Nota Objetiva: %.1f / 20 (%d%%)".format(score20, pct),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = EmeraldMint
                                )
                            }
                            Text(
                                text = "Acertaste $correctCount de $totalObj questões objetivas. Confere abaixo as correções detalhadas.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            itemsIndexed(exam.questions) { idx, q ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Questão ${idx + 1} • ${if (q.isEssay) "Dissertativa" else "Objetiva"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(q.prompt, style = MaterialTheme.typography.titleSmall)

                        if (!q.isEssay) {
                            q.options.forEachIndexed { optIdx, opt ->
                                val picked = selectedOptions[idx] == optIdx
                                val isRight = optIdx == q.correctIndex
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.small)
                                        .clickable(enabled = !examSubmitted) {
                                            selectedOptions[idx] = optIdx
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = picked,
                                        onClick = { if (!examSubmitted) selectedOptions[idx] = optIdx }
                                    )
                                    Text(
                                        text = opt,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = when {
                                            examSubmitted && isRight -> EmeraldMint
                                            examSubmitted && picked && !isRight -> RoseAlert
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = essayAnswers[idx].orEmpty(),
                                onValueChange = { if (!examSubmitted) essayAnswers[idx] = it },
                                label = { Text("A tua resposta dissertativa") },
                                minLines = 3,
                                enabled = !examSubmitted,
                                modifier = Modifier.fillMaxWidth()
                            )
                            essayFeedbacks[idx]?.let { fb ->
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = "Avaliação IA: $fb",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }

                        if (examSubmitted) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "Explicação: ${q.explanation}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                if (!examSubmitted) {
                    Button(
                        onClick = {
                            examSubmitted = true
                            val objectiveQs = exam.questions.withIndex().filter { !it.value.isEssay }
                            val correctCount = objectiveQs.count { (idx, q) -> selectedOptions[idx] == q.correctIndex }
                            onExamCompleted(30 + correctCount * 15)
                            exam.questions.forEachIndexed { idx, q ->
                                val ans = essayAnswers[idx].orEmpty()
                                if (q.isEssay && ans.isNotBlank()) {
                                    scope.launch {
                                        essayFeedbacks[idx] = onEvaluateEssay(q.prompt, q.expectedKeyPoints, ans)
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("submit_exam_btn")
                    ) {
                        Text("Finalizar & Corrigir Prova")
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            examStarted = false
                            examSubmitted = false
                            secondsLeft = exam.durationMinutes * 60
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Reiniciar Simulador")
                    }
                }
            }
        }
    }
}
