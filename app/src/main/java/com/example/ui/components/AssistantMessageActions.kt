package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantMessageActions(
    rawContent: String,
    isLatestAssistantMessage: Boolean,
    isGenerating: Boolean,
    onRegenerate: () -> Unit,
    onSelectFollowUp: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var copiedReply by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var isTtsReady by remember { mutableStateOf(false) }

    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val idLocale = Locale("id", "ID")
                val res = instance?.setLanguage(idLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    instance?.setLanguage(Locale.getDefault())
                }
                isTtsReady = true
            }
        }.apply {
            setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    isSpeaking = true
                }

                override fun onDone(utteranceId: String?) {
                    isSpeaking = false
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    isSpeaking = false
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    isSpeaking = false
                }
            })
        }
        instance
    }

    DisposableEffect(tts) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    LaunchedEffect(copiedReply) {
        if (copiedReply) {
            delay(1800)
            copiedReply = false
        }
    }

    val cleanCopyText = remember(rawContent) {
        rawContent
            .replace(Regex("""<thinking\b[^>]*>[\s\S]*?</thinking>""", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    val speakableText = remember(cleanCopyText) {
        buildSpeakableText(cleanCopyText)
    }

    val followUpSuggestions = remember(rawContent) {
        buildSmartFollowUps(rawContent)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("MirzzAiCode Reply", cleanCopyText))
                    copiedReply = true
                    Toast.makeText(context, "Jawaban disalin ke papan klip", Toast.LENGTH_SHORT).show()
                },
                shape = RoundedCornerShape(999.dp),
                color = if (copiedReply) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.testTag("copy_assistant_reply_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (copiedReply) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = "Salin jawaban",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (copiedReply) "Tersalin" else "Salin",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (speakableText.isNotEmpty()) {
                Surface(
                    onClick = {
                        if (isSpeaking) {
                            tts.stop()
                            isSpeaking = false
                        } else if (isTtsReady) {
                            isSpeaking = true
                            val utteranceId = UUID.randomUUID().toString()
                            tts.speak(
                                speakableText.take(3900),
                                TextToSpeech.QUEUE_FLUSH,
                                null,
                                utteranceId
                            )
                        } else {
                            Toast.makeText(
                                context,
                                "Mesin suara sedang disiapkan…",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = if (isSpeaking) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.testTag("tts_read_aloud_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                            contentDescription = if (isSpeaking) "Hentikan suara" else "Bacakan jawaban",
                            tint = if (isSpeaking) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isSpeaking) "Berhenti" else "Bacakan",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSpeaking) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            if (isLatestAssistantMessage && !isGenerating) {
                Surface(
                    onClick = onRegenerate,
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.testTag("regenerate_reply_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Buat ulang jawaban",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Buat Ulang",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (isLatestAssistantMessage && !isGenerating && followUpSuggestions.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(followUpSuggestions) { suggestion ->
                    Surface(
                        onClick = { onSelectFollowUp(suggestion) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.testTag("smart_followup_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildSpeakableText(cleanedText: String): String {
    return cleanedText
        .replace(Regex("""<artifact\b[^>]*>[\s\S]*?</artifact>""", RegexOption.IGNORE_CASE), " Artefak interaktif siap dibuka. ")
        .replace(Regex("""```[\s\S]*?```"""), " Blok kode tersedia di layar. ")
        .replace(Regex("""[`#*>_~]+"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()
}

private fun buildSmartFollowUps(rawContent: String): List<String> {
    val lower = rawContent.lowercase()
    return when {
        "<artifact" in lower && "type=\"game\"" in lower -> listOf(
            "Tambah level, boss & efek partikel",
            "Buat kontrol & gerak lebih smooth animate",
            "Tambahkan efek suara Web Audio"
        )
        "<artifact" in lower -> listOf(
            "Upgrade tampilannya jadi lebih canggih",
            "Optimalkan mode smooth animate 60fps",
            "Jelaskan arsitektur kodenya"
        )
        "```" in lower -> listOf(
            "Optimalkan performa & kompleksitasnya",
            "Buatkan unit test lengkap untuk kode ini",
            "Ubah jadi demo interaktif yang bisa dijalankan"
        )
        else -> listOf(
            "Buatkan contoh kode lengkapnya",
            "Wujudkan jadi simulasi interaktif",
            "Ringkas jadi poin-poin praktis"
        )
    }
}
