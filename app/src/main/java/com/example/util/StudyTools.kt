package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.domain.StructuredSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale

enum class TtsPlaybackState { IDLE, PLAYING, PAUSED }

class LocalTtsController(context: Context) {
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var fullChunks: List<String> = emptyList()
    private var currentIndex = 0
    private var speechRate = 1.0f
    private var languageTag = "pt-PT"

    private val _state = MutableStateFlow(TtsPlaybackState.IDLE)
    val state: StateFlow<TtsPlaybackState> = _state.asStateFlow()

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    isReady = true
                    applyLocaleAndSpeed()
                }
            }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    if (_state.value == TtsPlaybackState.PLAYING) {
                        currentIndex++
                        if (currentIndex < fullChunks.size) {
                            speakCurrentChunk()
                        } else {
                            _state.value = TtsPlaybackState.IDLE
                            currentIndex = 0
                        }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _state.value = TtsPlaybackState.IDLE
                }
            })
        } catch (e: Exception) {
            Log.w("LocalTts", "TTS init failed", e)
        }
    }

    fun configure(speed: Float, langTag: String) {
        speechRate = speed
        languageTag = langTag
        if (isReady) applyLocaleAndSpeed()
    }

    private fun applyLocaleAndSpeed() {
        try {
            val locale = Locale.forLanguageTag(languageTag)
            tts?.language = locale
            tts?.setSpeechRate(speechRate)
        } catch (e: Exception) {
            Log.w("LocalTts", "Locale fallback", e)
        }
    }

    fun play(text: String) {
        if (!isReady || text.isBlank()) return
        if (_state.value == TtsPlaybackState.PAUSED && fullChunks.isNotEmpty()) {
            _state.value = TtsPlaybackState.PLAYING
            speakCurrentChunk()
            return
        }
        fullChunks = text.split(Regex("(?<=[.!?])\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf(text) }
        currentIndex = 0
        _state.value = TtsPlaybackState.PLAYING
        speakCurrentChunk()
    }

    fun pause() {
        if (_state.value == TtsPlaybackState.PLAYING) {
            _state.value = TtsPlaybackState.PAUSED
            tts?.stop()
        }
    }

    fun stop() {
        _state.value = TtsPlaybackState.IDLE
        currentIndex = 0
        tts?.stop()
    }

    private fun speakCurrentChunk() {
        val chunk = fullChunks.getOrNull(currentIndex) ?: return
        applyLocaleAndSpeed()
        tts?.speak(chunk, TextToSpeech.QUEUE_FLUSH, null, "chunk_$currentIndex")
    }

    fun release() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
    }
}

object DocumentImportHelper {
    private const val TAG = "DocImportHelper"

    fun readTextFromUri(context: Context, uri: Uri): String {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BufferedReader(InputStreamReader(stream)).readText().take(24_000)
            }.orEmpty()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read TXT URI", e)
            ""
        }
    }

    fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int = 1280): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode bitmap", e)
            null
        }
    }

    fun renderPdfPagesToBitmaps(context: Context, uri: Uri, maxPages: Int = 4): List<Bitmap> {
        val bitmaps = mutableListOf<Bitmap>()
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = minOf(renderer.pageCount, maxPages)
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            val scale = 1024f / maxOf(page.width, page.height).coerceAtLeast(1)
                            val w = (page.width * scale).toInt().coerceAtLeast(400)
                            val h = (page.height * scale).toInt().coerceAtLeast(400)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmaps.add(bmp)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to render PDF", e)
        }
        return bitmaps
    }

    fun formatSummaryForShare(subject: String, summary: StructuredSummary): String = buildString {
        appendLine("📚 *Nô Studa — ${summary.title}*")
        appendLine("Disciplina: $subject")
        appendLine()
        appendLine("*Síntese Geral:*")
        appendLine(summary.overview)
        if (summary.keyPoints.isNotEmpty()) {
            appendLine()
            appendLine("*Pontos-Chave:*")
            summary.keyPoints.forEach { appendLine("• $it") }
        }
        if (summary.essentialConcepts.isNotEmpty()) {
            appendLine()
            appendLine("*Conceitos Essenciais:*")
            summary.essentialConcepts.forEach { appendLine("▸ *${it.term}:* ${it.explanation}") }
        }
        if (summary.formulasOrDefinitions.isNotEmpty()) {
            appendLine()
            appendLine("*Fórmulas & Definições:*")
            summary.formulasOrDefinitions.forEach { appendLine("◦ $it") }
        }
        if (summary.topicSyntheses.isNotEmpty()) {
            appendLine()
            appendLine("*Por Tópicos:*")
            summary.topicSyntheses.forEach { appendLine("▪ ${it.topic}: ${it.synthesis}") }
        }
    }

    fun shareSummaryText(context: Context, title: String, formattedText: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, formattedText)
        }
        val chooser = Intent.createChooser(sendIntent, "Partilhar resumo via")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    fun openYoutubeSearch(context: Context, query: String) {
        val encoded = Uri.encode(query)
        val uri = Uri.parse("https://www.youtube.com/results?search_query=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
