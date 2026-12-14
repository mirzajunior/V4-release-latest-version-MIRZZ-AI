package com.example.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.MessageEntity
import com.example.domain.ArtifactParser
import com.example.domain.MessageSegment
import com.example.ui.components.ArtifactCard
import com.example.ui.components.ArtifactStudioOverlay
import com.example.ui.components.AssistantMessageActions
import com.example.ui.components.BuildingArtifactCard
import com.example.ui.components.ClaudeComposer
import com.example.ui.components.ClaudePreferencesSheet
import com.example.ui.components.ClaudeSparkMark
import com.example.ui.components.GalleryScreen
import com.example.ui.components.KaryaDrawerContent
import com.example.ui.components.MarkdownMessageText
import com.example.ui.components.TemplateCatalogSheet
import com.example.ui.components.ThinkingAccordionCard
import com.example.ui.components.WelcomeEmptyState
import com.example.ui.theme.EditorialSerifFamily
import com.example.ui.viewmodel.AiUiState
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.KaryaViewModel
import com.example.util.ArtifactExportHelper
import kotlinx.coroutines.launch

@Composable
fun KaryaApp(
    viewModel: KaryaViewModel,
    userDisplayName: String? = null,
    userEmail: String? = null,
    onSignOut: () -> Unit = {}
) {
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val allArtifacts by viewModel.allArtifacts.collectAsStateWithLifecycle()
    val aiUiState by viewModel.aiUiState.collectAsStateWithLifecycle()
    val creationMode by viewModel.creationMode.collectAsStateWithLifecycle()
    val themePreference by viewModel.themePreference.collectAsStateWithLifecycle()
    val openedArtifact by viewModel.openedArtifact.collectAsStateWithLifecycle()
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val attachedBitmap by viewModel.attachedBitmap.collectAsStateWithLifecycle()
    val attachedDocument by viewModel.attachedDocument.collectAsStateWithLifecycle()
    val isEnhancingPrompt by viewModel.isEnhancingPrompt.collectAsStateWithLifecycle()
    val isDeepThink by viewModel.isDeepThink.collectAsStateWithLifecycle()
    val responseStyle by viewModel.responseStyle.collectAsStateWithLifecycle()
    val customInstructions by viewModel.customInstructions.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var composerText by rememberSaveable { mutableStateOf("") }
    var showTemplatesSheet by rememberSaveable { mutableStateOf(false) }
    var showPreferencesSheet by rememberSaveable { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachImageFromUri(uri)
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.attachDocumentFromUri(uri)
        }
    }

    val voiceInputLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spokenText = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.trim()
        if (!spokenText.isNullOrEmpty()) {
            composerText = if (composerText.isBlank()) spokenText else "$composerText $spokenText"
        }
    }

    val activeTitle = remember(conversations, activeConversationId, currentScreen) {
        when (currentScreen) {
            AppScreen.GALLERY -> "Galeri Karya"
            AppScreen.CHAT -> conversations.firstOrNull { it.id == activeConversationId }?.title ?: "MirzzAiCode"
        }
    }

    val isGenerating = aiUiState is AiUiState.Loading || aiUiState is AiUiState.Streaming

    Box(modifier = Modifier.fillMaxSize()) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = openedArtifact == null,
            drawerContent = {
                KaryaDrawerContent(
                    conversations = conversations,
                    activeConversationId = activeConversationId,
                    artifactCount = allArtifacts.size,
                    currentScreen = currentScreen,
                    themePreference = themePreference,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail,
                    onNewChat = {
                        viewModel.startNewChat()
                        scope.launch { drawerState.close() }
                    },
                    onOpenGallery = {
                        viewModel.navigateTo(AppScreen.GALLERY)
                        scope.launch { drawerState.close() }
                    },
                    onSelectConversation = { id ->
                        viewModel.selectConversation(id)
                        scope.launch { drawerState.close() }
                    },
                    onRenameConversation = { id, newTitle ->
                        viewModel.renameConversation(id, newTitle)
                    },
                    onDeleteConversation = { id -> viewModel.deleteConversation(id) },
                    onSelectTheme = { pref -> viewModel.setThemePreference(pref) },
                    onSignOut = {
                        scope.launch { drawerState.close() }
                        onSignOut()
                    }
                )
            }
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        tonalElevation = 0.dp
                    ) {
                        Column(modifier = Modifier.statusBarsPadding()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (currentScreen == AppScreen.GALLERY) {
                                    IconButton(
                                        onClick = { viewModel.navigateTo(AppScreen.CHAT) },
                                        modifier = Modifier.testTag("topbar_back_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Kembali"
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("topbar_menu_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Menu,
                                            contentDescription = stringResource(R.string.open_menu)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ClaudeSparkMark(size = 20.dp, isAnimating = isGenerating)
                                    Text(
                                        text = activeTitle,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = if (activeConversationId == null || currentScreen == AppScreen.GALLERY) {
                                                EditorialSerifFamily
                                            } else {
                                                MaterialTheme.typography.titleMedium.fontFamily
                                            }
                                        ),
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (currentScreen == AppScreen.CHAT && messages.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            val md = viewModel.buildMarkdownTranscript(activeTitle, messages)
                                            val ok = ArtifactExportHelper.shareArtifactFile(
                                                context = context,
                                                title = activeTitle,
                                                content = md,
                                                extension = "md",
                                                mimeType = "text/markdown"
                                            )
                                            if (!ok) {
                                                Toast.makeText(context, "Gagal mengekspor transkrip.", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier.testTag("topbar_export_chat_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = "Ekspor obrolan ke Markdown"
                                        )
                                    }
                                }

                                if (currentScreen == AppScreen.CHAT && messages.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            val md = viewModel.buildMarkdownTranscript(activeTitle, messages)
                                            val ok = ArtifactExportHelper.shareArtifactFile(
                                                context = context,
                                                title = activeTitle,
                                                content = md,
                                                extension = "md",
                                                mimeType = "text/markdown"
                                            )
                                            if (!ok) {
                                                Toast.makeText(context, "Gagal mengekspor transkrip.", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier.testTag("topbar_export_chat_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = "Ekspor obrolan ke Markdown"
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = { showTemplatesSheet = true },
                                    modifier = Modifier.testTag("topbar_templates_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DashboardCustomize,
                                        contentDescription = stringResource(R.string.open_templates)
                                    )
                                }

                                IconButton(
                                    onClick = { viewModel.startNewChat() },
                                    modifier = Modifier.testTag("topbar_new_chat_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EditNote,
                                        contentDescription = stringResource(R.string.new_chat)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (currentScreen) {
                        AppScreen.GALLERY -> {
                            GalleryScreen(
                                artifacts = allArtifacts,
                                onOpenArtifact = { artifact -> viewModel.openArtifact(artifact) },
                                onDeleteArtifact = { id -> viewModel.deleteArtifact(id) },
                                onBackToChat = { viewModel.navigateTo(AppScreen.CHAT) }
                            )
                        }
                        AppScreen.CHAT -> {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                if (messages.isEmpty() && aiUiState is AiUiState.Idle) {
                                    WelcomeEmptyState(
                                        onSelectStarter = { prompt, mode ->
                                            viewModel.setCreationMode(mode)
                                            viewModel.sendMessage(prompt, overrideMode = mode)
                                        },
                                        onOpenTemplates = { showTemplatesSheet = true }
                                    )
                                } else {
                                    ChatTimeline(
                                        messages = messages,
                                        aiUiState = aiUiState,
                                        isGenerating = isGenerating,
                                        onOpenArtifact = { msgId, title, type, html ->
                                            val saved = allArtifacts.firstOrNull {
                                                it.messageId == msgId && it.title == title
                                            }
                                            if (saved != null) {
                                                viewModel.openArtifact(saved)
                                            } else {
                                                viewModel.openInlineArtifact(
                                                    conversationId = activeConversationId ?: 0L,
                                                    messageId = msgId,
                                                    title = title,
                                                    type = type,
                                                    htmlCode = html
                                                )
                                            }
                                        },
                                        onRegenerate = { viewModel.regenerateLastReply() },
                                        onFollowUp = { prompt -> viewModel.sendMessage(prompt) },
                                        onReusePrompt = { promptText ->
                                            composerText = promptText
                                        },
                                        onDismissError = { viewModel.dismissError() },
                                        modifier = Modifier
                                            .widthIn(max = 720.dp)
                                            .fillMaxSize()
                                    )
                                }
                            }

                            ClaudeComposer(
                                text = composerText,
                                onTextChange = { composerText = it },
                                selectedMode = creationMode,
                                onSelectMode = { viewModel.setCreationMode(it) },
                                attachedBitmap = attachedBitmap,
                                onPickImage = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onClearImage = { viewModel.clearAttachedImage() },
                                attachedDocument = attachedDocument,
                                onPickDocument = {
                                    documentPickerLauncher.launch(arrayOf("*/*"))
                                },
                                onClearDocument = { viewModel.clearAttachedDocument() },
                                isEnhancingPrompt = isEnhancingPrompt,
                                onEnhancePrompt = {
                                    viewModel.enhanceComposerPrompt(composerText) { upgraded ->
                                        composerText = upgraded
                                    }
                                },
                                onOpenTemplates = { showTemplatesSheet = true },
                                isDeepThink = isDeepThink,
                                onToggleDeepThink = { viewModel.toggleDeepThink() },
                                responseStyle = responseStyle,
                                hasCustomInstructions = customInstructions.isNotBlank(),
                                onOpenPreferences = { showPreferencesSheet = true },
                                onVoiceInput = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                        )
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Ucapkan ide atau perintah kodingmu…")
                                    }
                                    try {
                                        voiceInputLauncher.launch(intent)
                                    } catch (_: ActivityNotFoundException) {
                                        Toast.makeText(
                                            context,
                                            "Pengenalan suara tidak tersedia di perangkat ini.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                isGenerating = isGenerating,
                                onSend = {
                                    val prompt = composerText
                                    composerText = ""
                                    viewModel.sendMessage(prompt)
                                },
                                onStop = { viewModel.stopGeneration() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .imePadding()
                            )
                        }
                    }
                }
            }
        }

        if (showTemplatesSheet) {
            TemplateCatalogSheet(
                onDismiss = { showTemplatesSheet = false },
                onSelectTemplate = { prompt, mode ->
                    viewModel.setCreationMode(mode)
                    viewModel.sendMessage(prompt, overrideMode = mode)
                }
            )
        }

        if (showPreferencesSheet) {
            ClaudePreferencesSheet(
                selectedStyle = responseStyle,
                customInstructions = customInstructions,
                onSelectStyle = { style -> viewModel.setResponseStyle(style) },
                onSaveCustomInstructions = { instructions -> viewModel.setCustomInstructions(instructions) },
                onDismiss = { showPreferencesSheet = false }
            )
        }

        AnimatedVisibility(
            visible = openedArtifact != null,
            enter = slideInVertically(initialOffsetY = { it / 6 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 6 }) + fadeOut()
        ) {
            openedArtifact?.let { artifact ->
                ArtifactStudioOverlay(
                    artifact = artifact,
                    isStreaming = isGenerating,
                    onClose = { viewModel.closeArtifactStudio() },
                    onRemix = { instruction -> viewModel.remixArtifact(artifact, instruction) },
                    onAutoFix = { jsError -> viewModel.autoFixArtifact(artifact, jsError) }
                )
            }
        }
    }
}

@Composable
private fun ChatTimeline(
    messages: List<MessageEntity>,
    aiUiState: AiUiState,
    isGenerating: Boolean,
    onOpenArtifact: (messageId: Long, title: String, type: String, htmlCode: String) -> Unit,
    onRegenerate: () -> Unit,
    onFollowUp: (String) -> Unit,
    onReusePrompt: (String) -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val lastAssistantId = remember(messages) {
        messages.lastOrNull { it.role != "user" }?.id
    }

    val itemCount = messages.size + if (aiUiState !is AiUiState.Idle) 1 else 0
    LaunchedEffect(itemCount, (aiUiState as? AiUiState.Streaming)?.text?.length) {
        if (itemCount > 0) {
            listState.animateScrollToItem(itemCount - 1)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(messages, key = { it.id }) { msg ->
            if (msg.role == "user") {
                UserMessageBubble(
                    text = msg.content,
                    onReusePrompt = onReusePrompt
                )
            } else {
                AssistantMessageBlock(
                    rawContent = msg.content,
                    isStreaming = false,
                    isLatestAssistantMessage = msg.id == lastAssistantId,
                    isGenerating = isGenerating,
                    onOpenArtifact = { title, type, html ->
                        onOpenArtifact(msg.id, title, type, html)
                    },
                    onRegenerate = onRegenerate,
                    onFollowUp = onFollowUp
                )
            }
        }

        when (aiUiState) {
            is AiUiState.Loading -> {
                item(key = "loading_state") {
                    SmoothThinkingLoadingCard()
                }
            }
            is AiUiState.Streaming -> {
                item(key = "streaming_state") {
                    AssistantMessageBlock(
                        rawContent = aiUiState.text,
                        isStreaming = true,
                        isLatestAssistantMessage = false,
                        isGenerating = true,
                        onOpenArtifact = { title, type, html ->
                            onOpenArtifact(0L, title, type, html)
                        },
                        onRegenerate = {},
                        onFollowUp = {}
                    )
                }
            }
            is AiUiState.Error -> {
                item(key = "error_state") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = aiUiState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismissError) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Tutup"
                                )
                            }
                        }
                    }
                }
            }
            AiUiState.Idle -> Unit
        }
    }
}

@Composable
private fun SmoothThinkingLoadingCard() {
    val transition = rememberInfiniteTransition(label = "thinking_shimmer")
    val shimmerAlpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 780),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmer_alpha"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        ClaudeSparkMark(
            size = 22.dp,
            isAnimating = true,
            modifier = Modifier.padding(top = 2.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "MirzzAiCode sedang berpikir & merakit…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .alpha(shimmerAlpha)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .alpha(shimmerAlpha)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            )
        }
    }
}

@Composable
private fun UserMessageBubble(
    text: String,
    onReusePrompt: (String) -> Unit
) {
    val parsed = remember(text) {
        var remaining = text
        var hasImage = false
        var attachedFileName: String? = null

        val firstLineEnd = remaining.indexOf('\n')
        val headerLine = if (firstLineEnd >= 0) remaining.substring(0, firstLineEnd) else remaining
        val bodyPart = if (firstLineEnd >= 0) remaining.substring(firstLineEnd + 1) else ""

        val fileMatch = Regex("""\[File:\s*([^\]]+)]""").find(headerLine)
        if ("[Gambar Terlampir]" in headerLine || fileMatch != null) {
            hasImage = "[Gambar Terlampir]" in headerLine
            attachedFileName = fileMatch?.groupValues?.getOrNull(1)?.trim()
            remaining = bodyPart.trimStart('\n', ' ')
        }
        Triple(hasImage, attachedFileName, remaining)
    }
    val hasImagePrefix = parsed.first
    val attachedFileName = parsed.second
    val displayBody = parsed.third

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (hasImagePrefix || attachedFileName != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hasImagePrefix) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Image,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Gambar",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        if (attachedFileName != null) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = attachedFileName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
                if (displayBody.isNotEmpty()) {
                    Text(
                        text = displayBody,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (displayBody.isNotBlank()) {
            Surface(
                onClick = { onReusePrompt(displayBody) },
                shape = RoundedCornerShape(999.dp),
                color = androidx.compose.ui.graphics.Color.Transparent,
                modifier = Modifier
                    .padding(top = 2.dp, end = 4.dp)
                    .testTag("reuse_user_prompt_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit dan pakai ulang prompt",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Pakai Ulang",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AssistantMessageBlock(
    rawContent: String,
    isStreaming: Boolean,
    isLatestAssistantMessage: Boolean,
    isGenerating: Boolean,
    onOpenArtifact: (title: String, type: String, htmlCode: String) -> Unit,
    onRegenerate: () -> Unit,
    onFollowUp: (String) -> Unit
) {
    val segments = remember(rawContent, isStreaming) {
        ArtifactParser.parseSegments(rawContent, isStreaming = isStreaming)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        ClaudeSparkMark(
            size = 22.dp,
            isAnimating = isStreaming,
            modifier = Modifier.padding(top = 3.dp)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            segments.forEach { segment ->
                when (segment) {
                    is MessageSegment.ThinkingSegment -> {
                        ThinkingAccordionCard(
                            text = segment.text,
                            isComplete = segment.isComplete
                        )
                    }
                    is MessageSegment.TextSegment -> {
                        MarkdownMessageText(text = segment.text)
                    }
                    is MessageSegment.ArtifactSegment -> {
                        ArtifactCard(
                            title = segment.title,
                            type = segment.type,
                            lineCount = segment.htmlCode.lines().size,
                            onOpen = { onOpenArtifact(segment.title, segment.type, segment.htmlCode) }
                        )
                    }
                    is MessageSegment.BuildingArtifactSegment -> {
                        BuildingArtifactCard(
                            title = segment.title,
                            type = segment.type,
                            lineCount = segment.lineCount
                        )
                    }
                }
            }

            if (!isStreaming && rawContent.isNotBlank()) {
                AssistantMessageActions(
                    rawContent = rawContent,
                    isLatestAssistantMessage = isLatestAssistantMessage,
                    isGenerating = isGenerating,
                    onRegenerate = onRegenerate,
                    onSelectFollowUp = onFollowUp
                )
            }
        }
    }
}
