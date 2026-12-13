package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.DeadlineEntity
import com.example.data.local.ScheduleEntity
import com.example.domain.DeadlineDifficulty
import com.example.domain.DeadlineType
import com.example.ui.theme.AmberFocus
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.RoseAlert
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchedulePomodoroScreen(
    initialSubTab: Int,
    schedules: List<ScheduleEntity>,
    deadlines: List<DeadlineEntity>,
    pomodoroWorkMinutes: Int,
    pomodoroSecondsLeft: Int,
    pomodoroRunning: Boolean,
    isBreakPhase: Boolean,
    pomodoroAiTip: String?,
    onAddSchedule: (subject: String, room: String, professor: String, dayOfWeek: Int, startHour: Int, startMinute: Int, endHour: Int, endMinute: Int, lastTopics: String, notifyBefore: Int) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
    onTestNotification: (ScheduleEntity) -> Unit,
    onAddDeadline: (title: String, subject: String, type: String, daysFromNow: Int, difficulty: String) -> Unit,
    onToggleDeadline: (DeadlineEntity) -> Unit,
    onDeleteDeadline: (Long) -> Unit,
    onSetPomodoroDuration: (Int) -> Unit,
    onTogglePomodoro: () -> Unit,
    onResetPomodoro: () -> Unit,
    onRequestBreakTip: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSubTab by remember { mutableIntStateOf(initialSubTab) }
    LaunchedEffect(initialSubTab) { selectedSubTab = initialSubTab }

    var showAddScheduleDialog by remember { mutableStateOf(false) }
    var showAddDeadlineDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedSubTab) {
                Tab(
                    selected = selectedSubTab == 0,
                    onClick = { selectedSubTab = 0 },
                    text = { Text("Horários") },
                    icon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedSubTab == 1,
                    onClick = { selectedSubTab = 1 },
                    text = { Text("Avaliações") },
                    icon = { Icon(Icons.Rounded.EventNote, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedSubTab == 2,
                    onClick = { selectedSubTab = 2 },
                    text = { Text("Pomodoro") },
                    icon = { Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            when (selectedSubTab) {
                0 -> ScheduleListTab(
                    schedules = schedules,
                    onDelete = onDeleteSchedule,
                    onTestNotif = onTestNotification,
                    onOpenAdd = { showAddScheduleDialog = true }
                )
                1 -> DeadlinesTab(
                    deadlines = deadlines,
                    onToggle = onToggleDeadline,
                    onDelete = onDeleteDeadline,
                    onOpenAdd = { showAddDeadlineDialog = true }
                )
                else -> PomodoroTab(
                    workMinutes = pomodoroWorkMinutes,
                    secondsLeft = pomodoroSecondsLeft,
                    isRunning = pomodoroRunning,
                    isBreakPhase = isBreakPhase,
                    aiTip = pomodoroAiTip,
                    onSetDuration = onSetPomodoroDuration,
                    onToggle = onTogglePomodoro,
                    onReset = onResetPomodoro,
                    onRequestTip = onRequestBreakTip
                )
            }
        }
    }

    if (showAddScheduleDialog) {
        AddScheduleDialog(
            onDismiss = { showAddScheduleDialog = false },
            onSave = { s, r, p, d, sh, sm, eh, em, t, nb ->
                onAddSchedule(s, r, p, d, sh, sm, eh, em, t, nb)
                showAddScheduleDialog = false
            }
        )
    }

    if (showAddDeadlineDialog) {
        AddDeadlineDialog(
            onDismiss = { showAddDeadlineDialog = false },
            onSave = { title, subject, type, days, diff ->
                onAddDeadline(title, subject, type, days, diff)
                showAddDeadlineDialog = false
            }
        )
    }
}

@Composable
private fun ScheduleListTab(
    schedules: List<ScheduleEntity>,
    onDelete: (Long) -> Unit,
    onTestNotif: (ScheduleEntity) -> Unit,
    onOpenAdd: () -> Unit
) {
    val dayNames = mapOf(
        1 to "Segunda",
        2 to "Terça",
        3 to "Quarta",
        4 to "Quinta",
        5 to "Sexta",
        6 to "Sábado",
        7 to "Domingo"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (schedules.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Sem aulas registadas", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Adiciona as tuas disciplinas, salas e tópicos da última aula para receberes lembretes inteligentes pré-aula.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(schedules, key = { it.id }) { item ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(item.subject, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${dayNames[item.dayOfWeek] ?: "Dia"} • %02d:%02d – %02d:%02d • Sala ${item.room}".format(
                                        item.startHour, item.startMinute, item.endHour, item.endMinute
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { onDelete(item.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remover aula")
                            }
                        }
                        if (item.professor.isNotBlank()) {
                            Text(
                                text = "Prof.: ${item.professor}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (item.lastClassTopics.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Última aula: ${item.lastClassTopics}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Aviso ${item.notifyBeforeMinutes} min antes",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldMint
                            )
                            TextButton(onClick = { onTestNotif(item) }) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Testar Aviso")
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onOpenAdd,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("add_schedule_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Adicionar aula")
        }
    }
}

@Composable
private fun DeadlinesTab(
    deadlines: List<DeadlineEntity>,
    onToggle: (DeadlineEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onOpenAdd: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (deadlines.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Nenhuma prova ou entrega registada", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Regista provas, trabalhos e entregas para acompanhar a contagem regressiva e a prioridade.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(deadlines, key = { it.id }) { d ->
                val diffMillis = d.dueTimestamp - System.currentTimeMillis()
                val daysLeft = TimeUnit.MILLISECONDS.toDays(diffMillis).coerceAtLeast(0)
                val diffColor = when (d.difficulty) {
                    DeadlineDifficulty.ALTA.label -> RoseAlert
                    DeadlineDifficulty.MEDIA.label -> AmberFocus
                    else -> EmeraldMint
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, diffColor.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(onClick = { onToggle(d) }) {
                            Icon(
                                imageVector = if (d.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = "Concluir avaliação",
                                tint = if (d.completed) EmeraldMint else MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(d.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${d.subject} • ${d.type}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(color = diffColor.copy(alpha = 0.16f), shape = RoundedCornerShape(50)) {
                                    Text(
                                        text = "Prioridade ${d.difficulty}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = diffColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(50)) {
                                    Text(
                                        text = if (d.completed) "Concluído" else "Faltam ${daysLeft}d",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { onDelete(d.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Apagar prazo")
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onOpenAdd,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("add_deadline_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Adicionar avaliação")
        }
    }
}

@Composable
private fun PomodoroTab(
    workMinutes: Int,
    secondsLeft: Int,
    isRunning: Boolean,
    isBreakPhase: Boolean,
    aiTip: String?,
    onSetDuration: (Int) -> Unit,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onRequestTip: () -> Unit
) {
    val totalSeconds = if (isBreakPhase) 5 * 60 else workMinutes * 60
    val progress = (secondsLeft.toFloat() / totalSeconds.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val mins = secondsLeft / 60
    val secs = secondsLeft % 60
    val ringColor = if (isBreakPhase) EmeraldMint else MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(25, 45, 50).forEach { m ->
                    FilterChip(
                        selected = workMinutes == m && !isBreakPhase,
                        onClick = { onSetDuration(m) },
                        label = { Text("$m min") }
                    )
                }
            }
        }

        item {
            Box(
                modifier = Modifier.size(230.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isBreakPhase) "PAUSA BIO-RÍTMICA" else "FOCO PROFUNDO",
                        style = MaterialTheme.typography.labelSmall,
                        color = ringColor
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "%02d:%02d".format(mins, secs),
                        style = MaterialTheme.typography.displaySmall
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onToggle,
                    modifier = Modifier.testTag("pomodoro_toggle_btn")
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isRunning) "Pausar" else "Iniciar")
                }
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier.testTag("pomodoro_reset_btn")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Reiniciar")
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Dica Bio-Rítmica IA", style = MaterialTheme.typography.titleMedium)
                        FilledTonalButton(onClick = onRequestTip) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sugerir")
                        }
                    }
                    Text(
                        text = aiTip ?: "Ao terminar cada ciclo de foco, a IA sugere alongamentos, hidratação e uma curiosidade rápida da tua matéria.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AddScheduleDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Int, Int, Int, Int, Int, String, Int) -> Unit
) {
    var subject by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("Sala 204") }
    var professor by remember { mutableStateOf("") }
    var dayOfWeek by remember { mutableIntStateOf(1) }
    var startHour by remember { mutableStateOf("09") }
    var startMin by remember { mutableStateOf("00") }
    var endHour by remember { mutableStateOf("11") }
    var endMin by remember { mutableStateOf("00") }
    var lastTopics by remember { mutableStateOf("") }

    val days = listOf(1 to "Seg", 2 to "Ter", 3 to "Qua", 4 to "Qui", 5 to "Sex", 6 to "Sáb")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nova Aula no Horário") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Disciplina") }, singleLine = true)
                OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Sala") }, singleLine = true)
                OutlinedTextField(value = professor, onValueChange = { professor = it }, label = { Text("Professor") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    days.forEach { (d, label) ->
                        FilterChip(
                            selected = dayOfWeek == d,
                            onClick = { dayOfWeek = d },
                            label = { Text(label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startHour,
                        onValueChange = { startHour = it.filter(Char::isDigit).take(2) },
                        label = { Text("Início H") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = startMin,
                        onValueChange = { startMin = it.filter(Char::isDigit).take(2) },
                        label = { Text("Min") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endHour,
                        onValueChange = { endHour = it.filter(Char::isDigit).take(2) },
                        label = { Text("Fim H") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endMin,
                        onValueChange = { endMin = it.filter(Char::isDigit).take(2) },
                        label = { Text("Min") },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = lastTopics,
                    onValueChange = { lastTopics = it },
                    label = { Text("Resumo da última aula (para o aviso)") },
                    maxLines = 2
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        subject.ifBlank { "Disciplina" },
                        room.ifBlank { "—" },
                        professor,
                        dayOfWeek,
                        startHour.toIntOrNull()?.coerceIn(0, 23) ?: 9,
                        startMin.toIntOrNull()?.coerceIn(0, 59) ?: 0,
                        endHour.toIntOrNull()?.coerceIn(0, 23) ?: 11,
                        endMin.toIntOrNull()?.coerceIn(0, 59) ?: 0,
                        lastTopics,
                        15
                    )
                }
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun AddDeadlineDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, subject: String, type: String, daysFromNow: Int, difficulty: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var daysStr by remember { mutableStateOf("5") }
    var selectedType by remember { mutableStateOf(DeadlineType.PROVA) }
    var selectedDifficulty by remember { mutableStateOf(DeadlineDifficulty.ALTA) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nova Avaliação / Prazo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título") }, singleLine = true)
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Disciplina") }, singleLine = true)
                OutlinedTextField(
                    value = daysStr,
                    onValueChange = { daysStr = it.filter(Char::isDigit).take(3) },
                    label = { Text("Daqui a quantos dias?") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DeadlineType.entries.forEach { t ->
                        FilterChip(selected = selectedType == t, onClick = { selectedType = t }, label = { Text(t.label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DeadlineDifficulty.entries.forEach { d ->
                        FilterChip(selected = selectedDifficulty == d, onClick = { selectedDifficulty = d }, label = { Text(d.label) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        title.ifBlank { "Avaliação" },
                        subject.ifBlank { "Geral" },
                        selectedType.label,
                        daysStr.toIntOrNull() ?: 5,
                        selectedDifficulty.label
                    )
                }
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
