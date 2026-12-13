package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.remote.CloudReleaseInfo
import com.example.data.remote.CloudUpgradeNote
import com.example.domain.UserPreferences
import com.example.notifications.NotificationHelper
import com.example.ui.MainViewModel
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.theme.AmberFocus
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.RoseAlert

@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    currentUserId: String?,
    userDisplayName: String?,
    userEmail: String?,
    isSyncing: Boolean,
    cloudSyncStatus: String?,
    customTutorNote: String,
    upgradeNotes: List<CloudUpgradeNote>,
    releaseInfo: CloudReleaseInfo?,
    isCheckingRelease: Boolean,
    releaseCheckStatus: String?,
    onCheckReleaseUpdate: () -> Unit,
    onSyncNow: () -> Unit,
    onConnectGoogleSuccess: () -> Unit,
    onSignOut: () -> Unit,
    onSaveCustomTutorNote: (String) -> Unit,
    onSaveUpgradePrompt: (String) -> Unit,
    onBuildFormattedUpgradePrompt: (String) -> String,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleOfflineEconomy: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onChangeTtsSpeed: (Float) -> Unit,
    onChangeTtsLanguage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onToggleNotifications(granted)
    }

    var tutorNoteDraft by remember { mutableStateOf(customTutorNote) }
    LaunchedEffect(customTutorNote) {
        if (customTutorNote != tutorNoteDraft && tutorNoteDraft.isBlank()) {
            tutorNoteDraft = customTutorNote
        }
    }

    var upgradeDraft by remember { mutableStateOf("") }
    var authError by remember { mutableStateOf<String?>(null) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("Definições & Nuvem v${MainViewModel.APP_VERSION}", style = MaterialTheme.typography.headlineMedium)
            }

            // Developer Attribution Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("developer_attribution_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_nostuda_symbol_1797199644359),
                            contentDescription = "Logótipo Nô Studa",
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(id = R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Surface(
                                    color = EmeraldMint.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "v${MainViewModel.APP_VERSION}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldMint,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = stringResource(id = R.string.app_tagline),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Code,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = stringResource(id = R.string.developer_credit),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Firebase Account & Cloud Sync Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(
                        1.dp,
                        if (currentUserId != null) EmeraldMint.copy(alpha = 0.5f) else AmberFocus.copy(alpha = 0.45f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (currentUserId != null) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = if (currentUserId != null) EmeraldMint else AmberFocus
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = if (currentUserId != null) {
                                        "Conta Google Ligada (${userDisplayName ?: "Estudante"})"
                                    } else {
                                        "Modo Local (Sem Login)"
                                    },
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = if (currentUserId != null) {
                                        userEmail ?: (cloudSyncStatus ?: "Firebase Firestore ativo")
                                    } else {
                                        "Os teus manuais e revisões estão seguros no dispositivo. Liga a tua conta Google para sincronizar na Firebase."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!cloudSyncStatus.isNullOrBlank() && currentUserId != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = cloudSyncStatus,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        authError?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = RoseAlert)
                        }

                        if (currentUserId != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onSyncNow,
                                    enabled = !isSyncing,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("sync_now_btn")
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else {
                                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isSyncing) "A sincronizar..." else "Sincronizar Agora")
                                }

                                OutlinedButton(
                                    onClick = onSignOut,
                                    modifier = Modifier.testTag("sign_out_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Sair")
                                }
                            }
                        } else {
                            GoogleSignInButton(
                                label = "Ligar Conta Google & Sincronizar",
                                onAuthSuccess = {
                                    authError = null
                                    onConnectGoogleSuccess()
                                },
                                onAuthError = { msg -> authError = msg }
                            )
                        }
                    }
                }
            }

            // Firebase App Distribution & Cloud Release Check
            item {
                val hasUpdate = releaseInfo != null && releaseInfo.latestVersionCode > MainViewModel.APP_VERSION_CODE
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(
                        1.dp,
                        if (hasUpdate) EmeraldMint.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier.testTag("app_distribution_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = if (hasUpdate) EmeraldMint else MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Distribuição & Atualizações (App Distribution)",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }

                        Text(
                            text = "Versão atual: v${MainViewModel.APP_VERSION} (Build ${MainViewModel.APP_VERSION_CODE})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Canal: ${releaseInfo?.channel?.ifBlank { MainViewModel.DISTRIBUTION_CHANNEL } ?: MainViewModel.DISTRIBUTION_CHANNEL}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (!releaseCheckStatus.isNullOrBlank()) {
                            Surface(
                                color = if (hasUpdate) EmeraldMint.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = releaseCheckStatus,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (hasUpdate) EmeraldMint else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        if (hasUpdate && releaseInfo != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, EmeraldMint.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Nova build disponível: v${releaseInfo.latestVersionName} (Build ${releaseInfo.latestVersionCode})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = EmeraldMint
                                    )
                                    if (releaseInfo.releaseNotes.isNotBlank()) {
                                        Text(
                                            text = releaseInfo.releaseNotes,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Text(
                                        text = "Atualização segura: os teus manuais locais (Room/DataStore) e a sincronização Firebase são mantidos intactos.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val url = releaseInfo.downloadUrl.trim()
                                    if (url.startsWith("https://")) {
                                        Button(
                                            onClick = {
                                                try {
                                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                    context.startActivity(intent)
                                                } catch (_: Exception) {
                                                    Toast.makeText(
                                                        context,
                                                        "Não foi possível abrir o navegador para o link de atualização.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("open_app_distribution_url_btn")
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Abrir no Firebase App Distribution")
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onCheckReleaseUpdate,
                            enabled = !isCheckingRelease,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("check_app_distribution_btn")
                        ) {
                            if (isCheckingRelease) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (isCheckingRelease) "A verificar na nuvem..." else "Verificar Atualizações na Nuvem")
                        }
                    }
                }
            }

            // Remote Prompt Upgrades & Live Tutor Customization
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Upgrade Remoto via Prompts", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            text = "Personaliza o comportamento do Tutor IA em tempo real ou cria pedidos de evolução para enviares por prompt sempre que quiseres novas funcionalidades.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = tutorNoteDraft,
                            onValueChange = { tutorNoteDraft = it },
                            label = { Text("Instrução ativa do Tutor IA (ex: foca em Engenharia)") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("remote_tutor_note_input")
                        )
                        OutlinedButton(
                            onClick = {
                                onSaveCustomTutorNote(tutorNoteDraft)
                                Toast.makeText(context, "Instrução do Tutor atualizada!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_tutor_note_btn")
                        ) {
                            Text(
                                if (currentUserId != null) {
                                    "Aplicar & Sincronizar na Firebase"
                                } else {
                                    "Guardar Instrução Localmente"
                                }
                            )
                        }

                        Spacer(Modifier.height(2.dp))

                        OutlinedTextField(
                            value = upgradeDraft,
                            onValueChange = { upgradeDraft = it },
                            label = { Text("Descreve a nova função que queres no próximo upgrade") },
                            placeholder = { Text("Ex: Adiciona leitor de fórmulas LaTeX e resumo em áudio MP3") },
                            minLines = 2,
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("upgrade_prompt_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val formatted = onBuildFormattedUpgradePrompt(upgradeDraft)
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Upgrade Nô Studa", formatted))
                                    Toast.makeText(context, "Prompt de upgrade copiado! Cola na conversa para atualizar o app.", Toast.LENGTH_LONG).show()
                                },
                                enabled = upgradeDraft.isNotBlank(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("copy_upgrade_prompt_btn")
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copiar Prompt")
                            }

                            OutlinedButton(
                                onClick = {
                                    val formatted = onBuildFormattedUpgradePrompt(upgradeDraft)
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Upgrade Nô Studa v${MainViewModel.APP_VERSION}")
                                        putExtra(Intent.EXTRA_TEXT, formatted)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Enviar Prompt de Upgrade"))
                                },
                                enabled = upgradeDraft.isNotBlank()
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = "Partilhar Prompt", modifier = Modifier.size(16.dp))
                            }
                        }

                        if (currentUserId != null) {
                            OutlinedButton(
                                onClick = {
                                    onSaveUpgradePrompt(upgradeDraft)
                                    upgradeDraft = ""
                                },
                                enabled = upgradeDraft.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("save_upgrade_cloud_btn")
                            ) {
                                Text("Guardar Pedido no Histórico Firebase")
                            }
                        }

                        if (upgradeNotes.isNotEmpty()) {
                            Text(
                                text = "Pedidos Guardados na Firebase (${upgradeNotes.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            upgradeNotes.take(5).forEach { note ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "v${note.appVersion} • ${note.status.uppercase()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldMint
                                        )
                                        Text(
                                            text = note.promptText,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Appearance & Offline Economy
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text("Modo Escuro Cibernético", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Contraste otimizado para leitura prolongada",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = prefs.darkMode,
                                onCheckedChange = onToggleDarkMode,
                                modifier = Modifier.testTag("dark_mode_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.DataSaverOn, contentDescription = null, tint = EmeraldMint)
                                Column {
                                    Text("Modo Economia de Dados", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Prioriza cache local SQLite para resumos, mapas, flashcards e provas",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = prefs.offlineEconomyMode,
                                onCheckedChange = onToggleOfflineEconomy,
                                modifier = Modifier.testTag("offline_economy_switch")
                            )
                        }
                    }
                }
            }

            // Voice & Language Settings
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text("Voz Offline (Text-to-Speech)", style = MaterialTheme.typography.titleSmall)
                        }

                        Text("Velocidade de Leitura", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0.85f to "0.85x", 1.0f to "1.0x", 1.25f to "1.25x", 1.5f to "1.5x").forEach { (spd, lbl) ->
                                FilterChip(selected = prefs.ttsSpeed == spd, onClick = { onChangeTtsSpeed(spd) }, label = { Text(lbl) })
                            }
                        }

                        Text("Idioma da Voz", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("pt-PT" to "Português (PT)", "pt-BR" to "Português (BR)", "en-US" to "English").forEach { (tag, lbl) ->
                                FilterChip(selected = prefs.ttsLanguageTag == tag, onClick = { onChangeTtsLanguage(tag) }, label = { Text(lbl) })
                            }
                        }
                    }
                }
            }

            // Notifications
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text("Lembretes Pré-Aula", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Notificações locais seguras antes de cada aula",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = prefs.notificationsEnabled,
                                onCheckedChange = { wantEnable ->
                                    if (wantEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !NotificationHelper.hasNotificationPermission(context)
                                    ) {
                                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        onToggleNotifications(wantEnable)
                                    }
                                }
                            )
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !NotificationHelper.hasNotificationPermission(context)
                        ) {
                            OutlinedButton(
                                onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Spacer(Modifier.width(4.dp))
                                Text("Autorizar Notificações no Android")
                            }
                        }
                    }
                }
            }

            // Stats Summary
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Estatísticas de Progresso", style = MaterialTheme.typography.titleSmall)
                        Text("• Ciclos Pomodoro: ${prefs.completedPomodoros}", style = MaterialTheme.typography.bodySmall)
                        Text("• Quizzes Concluídos: ${prefs.completedQuizzes}", style = MaterialTheme.typography.bodySmall)
                        Text("• Flashcards Revistos: ${prefs.reviewedFlashcards}", style = MaterialTheme.typography.bodySmall)
                        Text("• Tempo Total Investido: ${prefs.totalStudyMinutes} min", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
