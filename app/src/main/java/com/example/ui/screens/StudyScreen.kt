package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.FlashcardEntity
import com.example.data.local.JsonPackCodec
import com.example.data.local.ManualEntity
import com.example.data.repository.AnkiRating
import com.example.domain.MindMapData
import com.example.domain.StructuredSummary
import com.example.ui.components.ActiveManualSelectorBar
import com.example.ui.theme.AmberFocus
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.RoseAlert
import com.example.util.DocumentImportHelper
import com.example.util.LocalTtsController
import com.example.util.TtsPlaybackState
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyScreen(
    manuals: List<ManualEntity>,
    activeManual: ManualEntity?,
    flashcards: List<FlashcardEntity>,
    ttsController: LocalTtsController,
    ttsState: TtsPlaybackState,
    ttsSpeed: Float,
    onSpeedChange: (Float) -> Unit,
    onSelectManual: (Long) -> Unit,
    onOpenImport: () -> Unit,
    onReviewFlashcard: (FlashcardEntity, AnkiRating) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSubTab by remember { mutableIntStateOf(0) }
    val subTabs = listOf("Resumo", "Mapa Mental", "Flashcards")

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
                EmptyStudyState(onOpenImport = onOpenImport)
            } else {
                PrimaryTabRow(selectedTabIndex = selectedSubTab) {
                    subTabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedSubTab == index,
                            onClick = { selectedSubTab = index },
                            text = { Text(title) },
                            icon = {
                                Icon(
                                    imageVector = when (index) {
                                        0 -> Icons.Rounded.AutoStories
                                        1 -> Icons.Rounded.AccountTree
                                        else -> Icons.Rounded.Style
                                    },
                                    contentDescription = title,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                }

                when (selectedSubTab) {
                    0 -> SummarySubScreen(
                        manual = activeManual,
                        ttsController = ttsController,
                        ttsState = ttsState,
                        ttsSpeed = ttsSpeed,
                        onSpeedChange = onSpeedChange
                    )
                    1 -> MindMapSubScreen(manual = activeManual)
                    else -> FlashcardsAnkiSubScreen(
                        flashcards = flashcards,
                        onReview = onReviewFlashcard
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyStudyState(onOpenImport: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_manual),
            contentDescription = "Sem manual selecionado",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(MaterialTheme.shapes.large)
        )
        Spacer(Modifier.height(16.dp))
        Text("Estudo & Mapas Mentais", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Importa um PDF, ficheiro TXT ou foto de apontamentos para gerar resumos, mapas mentais, áudio local e flashcards.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onOpenImport) {
            Text("Importar Primeiro Manual")
        }
    }
}

@Composable
private fun SummarySubScreen(
    manual: ManualEntity,
    ttsController: LocalTtsController,
    ttsState: TtsPlaybackState,
    ttsSpeed: Float,
    onSpeedChange: (Float) -> Unit
) {
    val context = LocalContext.current
    val summary: StructuredSummary = remember(manual.id, manual.summaryJson) {
        JsonPackCodec.decodeSummary(manual.summaryJson) ?: StructuredSummary(
            title = manual.title,
            overview = manual.rawContent,
            keyPoints = emptyList(),
            essentialConcepts = emptyList(),
            formulasOrDefinitions = emptyList(),
            topicSyntheses = emptyList()
        )
    }

    val speechText = remember(summary) {
        buildString {
            appendLine(summary.title)
            appendLine(summary.overview)
            summary.keyPoints.forEach { appendLine(it) }
            summary.essentialConcepts.forEach { appendLine("${it.term}: ${it.explanation}") }
            summary.topicSyntheses.forEach { appendLine("${it.topic}: ${it.synthesis}") }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Offline Voice TTS & Share Bar
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Modo Voz", tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Modo Voz Offline", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Sem gasto de dados móveis",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = {
                                    if (ttsState == TtsPlaybackState.PLAYING) {
                                        ttsController.pause()
                                    } else {
                                        ttsController.play(speechText)
                                    }
                                },
                                modifier = Modifier.testTag("tts_play_pause_btn")
                            ) {
                                Icon(
                                    imageVector = if (ttsState == TtsPlaybackState.PLAYING) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (ttsState == TtsPlaybackState.PLAYING) "Pausar voz" else "Ouvir resumo"
                                )
                            }
                            IconButton(
                                onClick = { ttsController.stop() },
                                modifier = Modifier.testTag("tts_stop_btn")
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = "Parar voz")
                            }
                            IconButton(
                                onClick = {
                                    val formatted = DocumentImportHelper.formatSummaryForShare(manual.subject, summary)
                                    DocumentImportHelper.shareSummaryText(context, summary.title, formatted)
                                },
                                modifier = Modifier.testTag("share_summary_btn")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = "Exportar e partilhar resumo")
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.85f to "0.85x", 1.0f to "1.0x", 1.25f to "1.25x", 1.5f to "1.5x").forEach { (spd, label) ->
                            FilterChip(
                                selected = ttsSpeed == spd,
                                onClick = { onSpeedChange(spd) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        // Overview
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(summary.title, style = MaterialTheme.typography.headlineSmall)
                    Text(summary.overview, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        if (summary.keyPoints.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Pontos-Chave", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        summary.keyPoints.forEach { pt ->
                            Text("• $pt", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        if (summary.essentialConcepts.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Conceitos Essenciais", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                        summary.essentialConcepts.forEach { c ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(c.term, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(c.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (summary.formulasOrDefinitions.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Fórmulas & Definições", style = MaterialTheme.typography.titleMedium, color = EmeraldMint)
                        summary.formulasOrDefinitions.forEach { f ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = f,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (summary.topicSyntheses.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Síntese por Tópicos", style = MaterialTheme.typography.titleMedium)
                        summary.topicSyntheses.forEach { t ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(t.topic, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                Text(t.synthesis, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MindMapSubScreen(manual: ManualEntity) {
    val mindMap: MindMapData = remember(manual.id, manual.mindMapJson) {
        JsonPackCodec.decodeMindMap(manual.mindMapJson) ?: MindMapData(
            centralTopic = manual.title,
            branches = emptyList()
        )
    }
    var expandedBranchIndex by remember(manual.id) { mutableIntStateOf(0) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = EmeraldMint

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Interactive Canvas Orbit Visualization
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mapa Conceitual Interativo", style = MaterialTheme.typography.titleMedium)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val branches = mindMap.branches
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radiusX = size.width * 0.34f
                            val radiusY = size.height * 0.34f
                            val count = branches.size.coerceAtLeast(1)

                            for (i in 0 until count) {
                                val angle = (2.0 * Math.PI * i / count) - Math.PI / 2.0
                                val target = Offset(
                                    x = center.x + (radiusX * cos(angle)).toFloat(),
                                    y = center.y + (radiusY * sin(angle)).toFloat()
                                )
                                val path = Path().apply {
                                    moveTo(center.x, center.y)
                                    quadraticTo(
                                        (center.x + target.x) / 2f,
                                        center.y,
                                        target.x,
                                        target.y
                                    )
                                }
                                val branchColor = when (i % 3) {
                                    0 -> primaryColor
                                    1 -> secondaryColor
                                    else -> tertiaryColor
                                }
                                drawPath(
                                    path = path,
                                    color = branchColor.copy(alpha = if (i == expandedBranchIndex) 0.95f else 0.4f),
                                    style = Stroke(width = if (i == expandedBranchIndex) 6f else 3f, cap = StrokeCap.Round)
                                )
                                drawCircle(
                                    color = branchColor,
                                    radius = if (i == expandedBranchIndex) 16f else 11f,
                                    center = target
                                )
                            }
                            drawCircle(color = primaryColor, radius = 26f, center = center)
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        ) {
                            Text(
                                text = mindMap.centralTopic,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                maxLines = 2
                            )
                        }
                    }
                    Text(
                        text = "Toca num ramo abaixo para expandir os subtópicos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Expandable Hierarchy Nodes
        mindMap.branches.forEachIndexed { index, branch ->
            item(key = "${manual.id}_branch_$index") {
                val expanded = expandedBranchIndex == index
                val accent = when (index % 3) {
                    0 -> MaterialTheme.colorScheme.primary
                    1 -> MaterialTheme.colorScheme.secondary
                    else -> EmeraldMint
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { expandedBranchIndex = if (expanded) -1 else index },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, accent.copy(alpha = if (expanded) 0.7f else 0.3f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(branch.title, style = MaterialTheme.typography.titleMedium, color = accent)
                                if (branch.summary.isNotBlank()) {
                                    Text(
                                        branch.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = "Expandir ramo"
                            )
                        }

                        AnimatedVisibility(visible = expanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                branch.subtopics.forEach { sub ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text("↳ ${sub.title}", style = MaterialTheme.typography.titleSmall)
                                            if (sub.note.isNotBlank()) {
                                                Text(
                                                    sub.note,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
    }
}

@Composable
private fun FlashcardsAnkiSubScreen(
    flashcards: List<FlashcardEntity>,
    onReview: (FlashcardEntity, AnkiRating) -> Unit
) {
    var currentIndex by remember(flashcards.size) { mutableIntStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }

    if (flashcards.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Sem flashcards para este manual.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val safeIndex = currentIndex.coerceIn(0, flashcards.lastIndex)
    val card = flashcards[safeIndex]
    val now = System.currentTimeMillis()
    val dueCount = flashcards.count { it.nextReviewAt <= now }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Cartão ${safeIndex + 1} de ${flashcards.size}",
                style = MaterialTheme.typography.titleSmall
            )
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "$dueCount para rever hoje • Int: ${card.intervalDays}d",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(MaterialTheme.shapes.large)
                .clickable { isFlipped = !isFlipped }
                .testTag("anki_flashcard_surface"),
            colors = CardDefaults.cardColors(
                containerColor = if (isFlipped) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer
            ),
            border = BorderStroke(
                1.5.dp,
                if (isFlipped) EmeraldMint.copy(alpha = 0.6f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    color = (if (isFlipped) EmeraldMint else MaterialTheme.colorScheme.primary).copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = if (isFlipped) "RESPOSTA" else "PERGUNTA",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isFlipped) EmeraldMint else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = if (isFlipped) card.back else card.front,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        Icons.Rounded.Flip,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Toca no cartão para virar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (!isFlipped) {
            FilledTonalButton(
                onClick = { isFlipped = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("anki_reveal_btn")
            ) {
                Text("Mostrar Resposta")
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onReview(card, AnkiRating.HARD)
                        isFlipped = false
                        currentIndex = (safeIndex + 1) % flashcards.size
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseAlert),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("anki_hard_btn")
                ) {
                    Text("Difícil\n(10 min)", textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = {
                        onReview(card, AnkiRating.MEDIUM)
                        isFlipped = false
                        currentIndex = (safeIndex + 1) % flashcards.size
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberFocus, contentColor = MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("anki_medium_btn")
                ) {
                    Text("Médio\n(+3d)", textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = {
                        onReview(card, AnkiRating.EASY)
                        isFlipped = false
                        currentIndex = (safeIndex + 1) % flashcards.size
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldMint, contentColor = MaterialTheme.colorScheme.onTertiary),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("anki_easy_btn")
                ) {
                    Text("Fácil\n(+${(card.intervalDays * 2).coerceAtLeast(3)}d)", textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
