@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.wargeran.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.tasks.await
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

// Gemini model used for translation + OCR. Change here if Google retires it.
const val GEMINI_MODEL = "gemini-3.1-flash-lite"

/* ==================================================================
   MODELS
   ================================================================== */

data class Lang(
    val code: String,
    val name: String,
    val native: String,
    val flag: String,
    val pinned: Boolean = false
)

object Langs {
    val auto = Lang("auto", "خۆکار دەستنیشان بکە", "Auto Detect", "🌐")
    val pinned = listOf(
        Lang("ckb", "کوردی سۆرانی", "کوردی", "🇮🇶", true),
        Lang("kmr", "کوردی بادینی", "Kurmancî", "🇮🇶", true)
    )
    val all: List<Lang> = pinned + listOf(
        Lang("ar", "عەرەبی", "العربية", "🇸🇦"),
        Lang("en", "ئینگلیزی", "English", "🇬🇧"),
        Lang("tr", "تورکی", "Türkçe", "🇹🇷"),
        Lang("fa", "فارسی", "فارسی", "🇮🇷"),
        Lang("de", "ئەڵمانی", "Deutsch", "🇩🇪"),
        Lang("fr", "فەڕەنسی", "Français", "🇫🇷"),
        Lang("es", "ئیسپانی", "Español", "🇪🇸"),
        Lang("ru", "ڕووسی", "Русский", "🇷🇺"),
        Lang("zh", "چینی", "中文", "🇨🇳"),
        Lang("hi", "هیندی", "हिन्दी", "🇮🇳"),
        Lang("ur", "ئوردوو", "اردو", "🇵🇰")
    )
    fun byCode(code: String): Lang? = all.firstOrNull { it.code == code }
}

data class Rec(
    val id: Long,
    val source: String,
    val translated: String,
    val src: String,
    val tgt: String,
    val time: Long,
    val fav: Boolean
)

data class Phrase(
    val id: Long,
    val category: String,
    val original: String,
    val translated: String
)

/* ==================================================================
   SMART TEXT CHUNKER (long paragraphs, sentence-safe)
   ================================================================== */

object TextChunker {
    private const val MAX = 1800
    private val enders = charArrayOf('۔', '!', '?', '؟', '.', '؛', ';', ':', '।')

    fun chunk(text: String, max: Int = MAX): List<String> {
        if (text.length <= max) return listOf(text.trim())
        val out = mutableListOf<String>()
        val buffer = StringBuilder()
        fun flush() { if (buffer.isNotBlank()) out += buffer.toString().trim(); buffer.clear() }

        for (para in text.split(Regex("\\n{2,}"))) {
            val p = para.trim()
            if (p.isEmpty()) continue
            if (buffer.length + p.length + 2 <= max) {
                if (buffer.isNotEmpty()) buffer.append("\n\n")
                buffer.append(p)
            } else {
                flush()
                if (p.length <= max) buffer.append(p)
                else splitSentences(p, max).forEachIndexed { i, s ->
                    if (i == 0) buffer.append(s) else { flush(); buffer.append(s) }
                }
            }
        }
        flush()
        return out.ifEmpty { listOf(text.trim()) }
    }

    private fun splitSentences(para: String, max: Int): List<String> {
        val sentences = mutableListOf<String>()
        val sb = StringBuilder()
        for (c in para) {
            sb.append(c)
            if (c in enders) { sentences += sb.toString(); sb.clear() }
        }
        if (sb.isNotBlank()) sentences += sb.toString()

        val out = mutableListOf<String>()
        val cur = StringBuilder()
        for (s in sentences) {
            if (cur.length + s.length <= max) cur.append(s)
            else {
                if (cur.isNotBlank()) { out += cur.toString().trim(); cur.clear() }
                if (s.length > max) out += splitWords(s, max) else cur.append(s)
            }
        }
        if (cur.isNotBlank()) out += cur.toString().trim()
        return out
    }

    private fun splitWords(s: String, max: Int): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        for (w in s.split(" ")) {
            if (sb.length + w.length + 1 > max) { out += sb.toString().trim(); sb.clear() }
            sb.append(w).append(' ')
        }
        if (sb.isNotBlank()) out += sb.toString().trim()
        return out
    }
}

/* ==================================================================
   LOCAL STORAGE (SharedPreferences + org.json)
   ================================================================== */

class Store(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("wargeran_db", Context.MODE_PRIVATE)

    fun all(): List<Rec> {
        val raw = prefs.getString("items", "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Rec(
                    o.optLong("id"),
                    o.optString("source"),
                    o.optString("translated"),
                    o.optString("src"),
                    o.optString("tgt"),
                    o.optLong("time"),
                    o.optBoolean("fav")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun saveItems(list: List<Rec>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id); put("source", r.source); put("translated", r.translated)
                put("src", r.src); put("tgt", r.tgt); put("time", r.time); put("fav", r.fav)
            })
        }
        prefs.edit().putString("items", arr.toString()).apply()
    }

    fun add(source: String, translated: String, src: String, tgt: String): Rec {
        val rec = Rec(System.currentTimeMillis(), source, translated, src, tgt, System.currentTimeMillis(), false)
        saveItems(listOf(rec) + all())
        return rec
    }

    fun delete(id: Long) = saveItems(all().filterNot { it.id == id })

    fun toggleFav(id: Long) = saveItems(all().map { if (it.id == id) it.copy(fav = !it.fav) else it })

    fun history(): List<Rec> = all().filterNot { it.fav }
    fun favorites(): List<Rec> = all().filter { it.fav }

    fun installed(): Set<String> = prefs.getStringSet("offline", emptySet()) ?: emptySet()

    fun setInstalled(code: String, on: Boolean) {
        val cur = installed().toMutableSet()
        if (on) cur.add(code) else cur.remove(code)
        prefs.edit().putStringSet("offline", cur).apply()
    }

    fun phrases(): List<Phrase> {
        val raw = prefs.getString("phrases", "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Phrase(o.optLong("id"), o.optString("category"), o.optString("original"), o.optString("translated"))
            }
        }.getOrDefault(emptyList())
    }

    private fun savePhrases(list: List<Phrase>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id); put("category", p.category)
                put("original", p.original); put("translated", p.translated)
            })
        }
        prefs.edit().putString("phrases", arr.toString()).apply()
    }

    fun addPhrase(category: String, original: String, translated: String) =
        savePhrases(phrases() + Phrase(System.currentTimeMillis(), category, original, translated))

    fun deletePhrase(id: Long) = savePhrases(phrases().filterNot { it.id == id })
}

/* ==================================================================
   TRANSLATION ENGINE (Gemini REST + ML Kit offline fallback)
   ================================================================== */

class Translator(private val apiKey: String) {

    private fun name(code: String): String = when (code) {
        "auto" -> "the auto-detected source language"
        "ckb" -> "Kurdish Sorani (کوردی سۆرانی)"
        "kmr" -> "Kurdish Kurmanji / Badini (کوردی کورمانجی)"
        "ar" -> "Arabic"; "en" -> "English"; "tr" -> "Turkish"; "fa" -> "Persian"
        "de" -> "German"; "fr" -> "French"; "es" -> "Spanish"; "ru" -> "Russian"
        "zh" -> "Chinese"; "hi" -> "Hindi"; "ur" -> "Urdu"
        else -> code
    }

    suspend fun translateChunk(text: String, src: String, tgt: String): String =
        withContext(Dispatchers.IO) {
            val key = apiKey.ifBlank { BuildConfig.GEMINI_API_KEY }
            if (key.isBlank()) throw IllegalStateException("GEMINI_API_KEY بەتاڵە — لە gradle.properties دایبنێ")
            val prompt = buildString {
                append("You are a professional translator, expert in Kurdish dialects. ")
                append("Translate from ${name(src)} to ${name(tgt)}. ")
                append("Preserve meaning, tone, names and paragraph breaks. ")
                append("Reply ONLY with the translation, no notes.\n---\n")
                append(text)
            }
            val body = JSONObject()
                .put("contents", JSONArray().put(
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                )).toString()

            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_MODEL:generateContent?key=$key")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 30_000
                readTimeout = 90_000
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            try {
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val resp = stream?.bufferedReader()?.use { it.readText() } ?: ""
                if (code !in 200..299) throw IllegalStateException("API $code: ${resp.take(160)}")
                val json = JSONObject(resp)
                json.getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts")
                    .getJSONObject(0).getString("text").trim()
            } finally {
                conn.disconnect()
            }
        }

    /** ML Kit on-device fallback (major languages only). */
    suspend fun offline(text: String, src: String, tgt: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val s = TranslateLanguage.fromLanguageTag(src) ?: return@runCatching null
            val t = TranslateLanguage.fromLanguageTag(tgt) ?: return@runCatching null
            val options = TranslatorOptions.Builder().setSourceLanguage(s).setTargetLanguage(t).build()
            val client = Translation.getClient(options)
            client.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            val out = client.translate(text).await()
            client.close()
            out
        }.getOrNull()
    }
}

/* ==================================================================
   OCR
   ================================================================== */

object Ocr {
    private const val PROMPT =
        "Extract ALL the text visible in this image exactly as written, preserving line breaks " +
        "and the original language and script (Kurdish Sorani, Arabic, English, etc). " +
        "Reply ONLY with the extracted text, no notes. If there is no text, reply with exactly: NO_TEXT"

    private fun toJpeg(bmp: Bitmap): ByteArray {
        val maxSide = 1600
        val scale = minOf(1f, maxSide.toFloat() / maxOf(bmp.width, bmp.height))
        val b = if (scale < 1f)
            Bitmap.createScaledBitmap(
                bmp,
                (bmp.width * scale).toInt().coerceAtLeast(1),
                (bmp.height * scale).toInt().coerceAtLeast(1),
                true
            )
        else bmp
        val out = java.io.ByteArrayOutputStream()
        b.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return out.toByteArray()
    }

    private suspend fun call(jpeg: ByteArray): String = withContext(Dispatchers.IO) {
        val key = BuildConfig.GEMINI_API_KEY
        if (key.isBlank()) throw IllegalStateException("GEMINI_API_KEY بەتاڵە")
        val b64 = android.util.Base64.encodeToString(jpeg, android.util.Base64.NO_WRAP)
        val body = JSONObject().put(
            "contents", JSONArray().put(
                JSONObject().put(
                    "parts", JSONArray()
                        .put(JSONObject().put("inline_data",
                            JSONObject().put("mime_type", "image/jpeg").put("data", b64)))
                        .put(JSONObject().put("text", PROMPT))
                )
            )
        ).toString()

        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_MODEL:generateContent?key=$key")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 30_000
            readTimeout = 90_000
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val resp = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw IllegalStateException("API $code: ${resp.take(160)}")
            val text = JSONObject(resp).getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts")
                .getJSONObject(0).getString("text").trim()
            if (text == "NO_TEXT") "" else text
        } finally {
            conn.disconnect()
        }
    }

    suspend fun fromBitmap(bmp: Bitmap): String {
        val jpeg = withContext(Dispatchers.Default) { toJpeg(bmp) }
        return call(jpeg)
    }

    suspend fun fromUri(ctx: Context, uri: Uri): String {
        val bmp = withContext(Dispatchers.IO) {
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use {
                android.graphics.BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2400) sample *= 2
            val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
            ctx.contentResolver.openInputStream(uri)?.use {
                android.graphics.BitmapFactory.decodeStream(it, null, opts)
            }
        } ?: throw IllegalStateException("نەتوانرا وێنەکە بخوێنرێتەوە")
        return fromBitmap(bmp)
    }
}

/* ==================================================================
   SPEAKER (TTS) + VOICE INPUT (STT)
   ================================================================== */

class Speaker(context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(context) { ready = it == TextToSpeech.SUCCESS }
    }

    fun speak(text: String, code: String) {
        if (!ready || text.isBlank()) return
        val locale = when (code) {
            "ckb", "kmr", "auto" -> Locale("ar", "IQ")
            else -> Locale.forLanguageTag(code)
        }
        tts?.language = locale
        tts?.speak(text.take(3500), TextToSpeech.QUEUE_FLUSH, null, "wargeran_speech")
    }

    fun stop() { tts?.stop() }

    fun release() {
        tts?.stop(); tts?.shutdown(); tts = null
    }
}

class VoiceInput(
    private val context: Context,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onStarted: (Boolean) -> Unit,
    private val onError: (String) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null

    fun start(langCode: String) {
        stop()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            this.onError("ناسینەوەی دەنگ لەم ئامێرە بەردەست نییە")
            return
        }
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = onStarted(true)
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onError(error: Int) {
                onStarted(false)
                this@VoiceInput.onError("هەڵەی ناسینەوەی دەنگ ($error)")
                stop()
            }
            override fun onPartialResults(partialResults: Bundle?) {
                onPartial(
                    partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull() ?: ""
                )
            }
            override fun onResults(results: Bundle?) {
                onStarted(false)
                onFinal(
                    results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull() ?: ""
                )
                stop()
            }
        })

        val langTag = when (langCode) {
            "ckb", "kmr", "auto" -> "ar-IQ"
            else -> langCode
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        r.startListening(intent)
    }

    fun stop() {
        onStarted(false)
        recognizer?.destroy()
        recognizer = null
    }
}

/* ==================================================================
   VIEWMODEL
   ================================================================== */

data class ChatMsg(
    val id: Long = System.nanoTime(),
    val text: String,
    val mine: Boolean,
    val translated: String = "",
    val busy: Boolean = false
)

class MainViewModel(app: android.app.Application) : AndroidViewModel(app) {

    private val store = Store(app)
    private val translator = Translator(BuildConfig.GEMINI_API_KEY)
    val speaker = Speaker(app)

    private var voice: VoiceInput? = null

    var sourceText by mutableStateOf("")
    var translatedText by mutableStateOf("")
    var srcLang by mutableStateOf<Lang?>(null)
    var tgtLang by mutableStateOf(Langs.pinned.first())
    var isLoading by mutableStateOf(false)
    var progress by mutableFloatStateOf(0f)
    var error by mutableStateOf<String?>(null)
    var isListening by mutableStateOf(false)
    var partialText by mutableStateOf("")
    var lastId by mutableStateOf<Long?>(null)

    var history by mutableStateOf(store.history())
    var favorites by mutableStateOf(store.favorites())
    var offlineSet by mutableStateOf(store.installed())
    var phrases by mutableStateOf(store.phrases())

    var chat by mutableStateOf(listOf<ChatMsg>())
    var chatA by mutableStateOf(Langs.pinned.first())
    var chatB by mutableStateOf(Langs.all.first { it.code == "en" })

    fun refresh() {
        history = store.history()
        favorites = store.favorites()
        offlineSet = store.installed()
        phrases = store.phrases()
    }

    fun setSource(t: String) {
        sourceText = t.take(5000)
        error = null
    }

    fun swap() {
        val newTarget = srcLang ?: Langs.auto
        val tmp = sourceText
        sourceText = translatedText
        translatedText = tmp
        srcLang = tgtLang
        tgtLang = Langs.byCode(newTarget.code) ?: tgtLang
        lastId = null
    }

    fun translate() {
        if (sourceText.isBlank() || isLoading) return
        viewModelScope.launch {
            isLoading = true; error = null; progress = 0f; translatedText = ""
            val chunks = TextChunker.chunk(sourceText)
            val sb = StringBuilder()
            try {
                chunks.forEachIndexed { i, chunk ->
                    sb.append(translator.translateChunk(chunk, srcLang?.code ?: "auto", tgtLang.code))
                    if (i < chunks.lastIndex) sb.append("\n\n")
                    progress = (i + 1f) / chunks.size
                }
                translatedText = sb.toString().trim()
                val rec = store.add(sourceText, translatedText, srcLang?.code ?: "auto", tgtLang.code)
                lastId = rec.id
                refresh()
            } catch (e: Exception) {
                val offline = translator.offline(sourceText, srcLang?.code ?: "en", tgtLang.code)
                if (offline != null) {
                    translatedText = offline
                    lastId = store.add(sourceText, offline, srcLang?.code ?: "en", tgtLang.code).id
                    refresh()
                } else {
                    error = "وەرگێڕان سەرکەوتوو نەبوو: ${e.message ?: "هەڵە"}"
                }
            } finally {
                isLoading = false
            }
        }
    }

    fun isFavorite(): Boolean =
        lastId?.let { id -> favorites.any { it.id == id } } ?: false

    fun toggleFavorite() {
        if (translatedText.isBlank()) return
        val id = lastId ?: store.add(
            sourceText, translatedText, srcLang?.code ?: "auto", tgtLang.code
        ).id.also { lastId = it }
        store.toggleFav(id)
        refresh()
    }

    fun loadRecord(rec: Rec) {
        sourceText = rec.source
        translatedText = rec.translated
        srcLang = Langs.byCode(rec.src)
        tgtLang = Langs.byCode(rec.tgt) ?: Langs.pinned.first()
        lastId = rec.id
        error = null
    }

    fun deleteRecord(rec: Rec) {
        store.delete(rec.id)
        if (lastId == rec.id) lastId = null
        refresh()
    }

    fun toggleFav(rec: Rec) {
        store.toggleFav(rec.id)
        refresh()
    }

    fun markOffline(code: String, installed: Boolean) {
        store.setInstalled(code, installed)
        refresh()
        if (installed) {
            viewModelScope.launch {
                runCatching {
                    val tag = TranslateLanguage.fromLanguageTag(code) ?: return@runCatching
                    val en = TranslateLanguage.ENGLISH
                    val client = Translation.getClient(
                        TranslatorOptions.Builder().setSourceLanguage(tag).setTargetLanguage(en).build()
                    )
                    client.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
                    client.close()
                }
            }
        }
    }

    fun listen() {
        if (isListening) { voice?.stop(); isListening = false; return }
        voice = VoiceInput(
            getApplication(),
            onPartial = { partialText = it },
            onFinal = {
                if (it.isNotBlank()) sourceText = (sourceText + " " + it).trim().take(5000)
                partialText = ""
                isListening = false
            },
            onStarted = { isListening = it },
            onError = { error = it; isListening = false }
        )
        voice?.start(srcLang?.code ?: "ar")
    }

    fun speakSource() = speaker.speak(sourceText, srcLang?.code ?: "ar")
    fun speakTarget() = speaker.speak(translatedText, tgtLang.code)

    fun ocrBitmap(bmp: Bitmap) = viewModelScope.launch(Dispatchers.Main) {
        try {
            val text = Ocr.fromBitmap(bmp)
            if (text.isNotBlank()) sourceText = text.trim().take(5000) else error = "هیچ دەقێک نەبینرا"
        } catch (e: Exception) {
            error = "OCR: ${e.message}"
        }
    }

    fun ocrUri(uri: Uri) = viewModelScope.launch(Dispatchers.Main) {
        try {
            val text = Ocr.fromUri(getApplication(), uri)
            if (text.isNotBlank()) sourceText = text.trim().take(5000) else error = "هیچ دەقێک نەبینرا"
        } catch (e: Exception) {
            error = "OCR: ${e.message}"
        }
    }

    fun importText(uri: Uri) = viewModelScope.launch {
        try {
            val text = withContext(Dispatchers.IO) {
                getApplication<android.app.Application>().contentResolver
                    .openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            }
            if (text.isNotBlank()) sourceText = text.take(5000)
        } catch (e: Exception) {
            error = "نەتوانرا فایل بخوێنرێتەوە"
        }
    }

    fun sendChat(text: String, mine: Boolean) {
        if (text.isBlank()) return
        val msg = ChatMsg(text = text, mine = mine, busy = true)
        chat = chat + msg
        viewModelScope.launch {
            val src = if (mine) chatA.code else chatB.code
            val tgt = if (mine) chatB.code else chatA.code
            val result = runCatching {
                val sb = StringBuilder()
                val parts = TextChunker.chunk(text)
                parts.forEachIndexed { i, p ->
                    sb.append(translator.translateChunk(p, src, tgt))
                    if (i < parts.lastIndex) sb.append("\n\n")
                }
                sb.toString().trim()
            }.getOrElse { "⚠️ ${it.message}" }
            chat = chat.map { if (it.id == msg.id) it.copy(translated = result, busy = false) else it }
        }
    }

    fun addPhrase(cat: String, orig: String, trans: String) {
        store.addPhrase(cat.ifBlank { "گشتی" }, orig, trans)
        refresh()
    }

    fun deletePhrase(p: Phrase) {
        store.deletePhrase(p.id)
        refresh()
    }

    override fun onCleared() {
        voice?.stop()
        speaker.release()
        super.onCleared()
    }
}

/* ==================================================================
   THEME
   ================================================================== */

private val LightColors = lightColorScheme(
    primary = Color(0xFF00695C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB2DFDB),
    secondary = Color(0xFFF9A825),
    background = Color(0xFFF8F6F2),
    surface = Color(0xFFFDFBF7)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF80CBC4),
    onPrimary = Color(0xFF00332E),
    primaryContainer = Color(0xFF004F48),
    secondary = Color(0xFFFFD54F),
    background = Color(0xFF141218),
    surface = Color(0xFF1C1B1F)
)

@Composable
fun WargeranTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            content = content
        )
    }
}

/* ==================================================================
   ASSET ICON HELPER (3D png/webp/gif with Material fallback)
   ================================================================== */

@Composable
fun DynIcon(
    name: String,
    fallback: ImageVector,
    size: Dp = 24.dp,
    desc: String? = null,
    tint: Color? = null
) {
    val ctx = LocalContext.current
    val id = remember(name) {
        ctx.resources.getIdentifier(name, "drawable", ctx.packageName)
    }
    if (id != 0) {
        AsyncImage(
            model = ImageRequest.Builder(ctx).data(id).crossfade(150).build(),
            contentDescription = desc,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(size)
        )
    } else {
        Icon(
            imageVector = fallback,
            contentDescription = desc,
            modifier = Modifier.size(size),
            tint = tint ?: LocalContentColor.current
        )
    }
}

/* ==================================================================
   ACTIVITY
   ================================================================== */

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WargeranTheme {
                WargeranRoot()
            }
        }
    }
}

/* ==================================================================
   ROOT + DRAWER
   ================================================================== */

enum class Scr(val title: String, val icon: ImageVector, val asset: String) {
    Home("سەرەتا", Icons.Filled.Home, "ic_3d_globe"),
    History("مێژوو", Icons.Filled.History, "ic_3d_history"),
    Favorites("دڵخوازەکان", Icons.Filled.Star, "ic_3d_star"),
    Offline("زمانەکانی ئۆفلاین", Icons.Filled.Download, "ic_3d_download"),
    Phrasebook("کتێبی ڕستەکان", Icons.Filled.MenuBook, "ic_3d_book"),
    Settings("ڕێکخستنەکان", Icons.Filled.Settings, "ic_3d_settings")
}

@Composable
fun WargeranRoot() {
    val vm: MainViewModel = viewModel()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf(Scr.Home) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 20.dp)
                    ) {
                        DynIcon("ic_3d_translate", Icons.Filled.Translate, 44.dp, "logo")
                        Spacer(Modifier.width(12.dp))
                        Text("وەرگێران", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))
                    Scr.entries.forEach { s ->
                        NavigationDrawerItem(
                            icon = { DynIcon(s.asset, s.icon, 24.dp, s.title) },
                            label = { Text(s.title) },
                            selected = screen == s,
                            onClick = {
                                screen = s
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            if (screen == Scr.Home) "وەرگێران" else screen.title,
                            fontWeight = FontWeight.Bold, fontSize = 22.sp
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            if (screen == Scr.Home) {
                                DynIcon("ic_3d_globe", Icons.Filled.Menu, 24.dp, "menu")
                            } else {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, "back",
                                    Modifier.clickable { screen = Scr.Home })
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
                when (screen) {
                    Scr.Home -> HomeScreen(vm)
                    Scr.History -> HistoryScreen(vm) { screen = Scr.Home }
                    Scr.Favorites -> FavoritesScreen(vm) { screen = Scr.Home }
                    Scr.Offline -> OfflineScreen(vm)
                    Scr.Phrasebook -> PhrasebookScreen(vm)
                    Scr.Settings -> SettingsScreen()
                }
            }
        }
    }
}

/* ==================================================================
   HOME SCREEN
   ================================================================== */

@Composable
fun HomeScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var showSrcPicker by remember { mutableStateOf(false) }
    var showTgtPicker by remember { mutableStateOf(false) }
    var reader by remember { mutableStateOf(false) }

    val audioPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.listen() else Toast.makeText(ctx, "مۆڵەتی مایک پێویستە", Toast.LENGTH_SHORT).show()
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bmp -> bmp?.let { vm.ocrBitmap(it) } }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> uri?.let { vm.ocrUri(it) } }

    val docLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> uri?.let { vm.importText(it) } }

    if (reader) {
        ReaderOverlay(vm.translatedText) { reader = false }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        /* ---------- Language switcher ---------- */
        item {
            ElevatedCard(shape = RoundedCornerShape(20.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LangButton(vm.srcLang, vm.srcLang == null, { showSrcPicker = true }, Modifier.weight(1f))
                    var rotation by remember { mutableFloatStateOf(0f) }
                    IconButton(
                        onClick = { rotation += 180f; vm.swap() },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .graphicsLayer { rotationZ = rotation }
                    ) {
                        DynIcon("ic_3d_swap", Icons.Filled.SwapHoriz, 24.dp, "swap")
                    }
                    LangButton(vm.tgtLang, false, { showTgtPicker = true }, Modifier.weight(1f))
                }
            }
        }

        /* ---------- Input card ---------- */
        item {
            ElevatedCard(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(14.dp)) {
                    val words = vm.sourceText.trim()
                        .split(Regex("\\s+")).count { it.isNotBlank() }
                    OutlinedTextField(
                        value = if (vm.isListening && vm.partialText.isNotBlank()) vm.partialText else vm.sourceText,
                        onValueChange = vm::setSource,
                        placeholder = { Text("دەق بنووسە، بلکێنە، یان دەنگ بکە...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp, max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        shape = RoundedCornerShape(14.dp),
                        maxLines = Int.MAX_VALUE,
                        textStyle = LocalTextStyle.current.copy(fontSize = 17.sp, lineHeight = 26.sp)
                    )
                    if (vm.isListening) {
                        Text("🎤 دەنگ دەگرم… ${vm.partialText}",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${vm.sourceText.length} / 5000  •  $words وشە",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val t = cm.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
                            if (t.isNotBlank()) vm.setSource(t)
                        }) { Icon(Icons.Filled.ContentPaste, "paste", Modifier.size(20.dp)) }
                        IconButton(onClick = { vm.speakSource() }) {
                            DynIcon("ic_3d_mic", Icons.AutoMirrored.Filled.VolumeUp, 22.dp, "listen")
                        }
                        AnimatedVisibility(vm.sourceText.isNotBlank()) {
                            IconButton(onClick = {
                                vm.sourceText = ""; vm.translatedText = ""; vm.error = null; vm.lastId = null
                            }) { Icon(Icons.Filled.Close, "clear", Modifier.size(20.dp)) }
                        }
                    }
                }
            }
        }

        /* ---------- Quick actions ---------- */
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                QuickAction(Modifier.weight(1f), "ic_3d_mic", Icons.Filled.Mic, "دەنگ") {
                    if (vm.isListening) vm.listen()
                    else audioPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                }
                QuickAction(Modifier.weight(1f), "ic_3d_camera", Icons.Filled.PhotoCamera, "کامێرا") {
                    cameraLauncher.launch(null)
                }
                QuickAction(Modifier.weight(1f), "ic_3d_translate", Icons.Filled.Forum, "گەلەری") {
                    galleryLauncher.launch("image/*")
                }
                QuickAction(Modifier.weight(1f), "ic_3d_book", Icons.Filled.UploadFile, "دۆکیومێنت") {
                    docLauncher.launch("text/*")
                }
            }
        }

        /* ---------- Translate button ---------- */
        item {
            Button(
                onClick = { vm.translate() },
                enabled = vm.sourceText.isNotBlank() && !vm.isLoading,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (vm.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp), strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text("وەرگێڕان", fontSize = 17.sp)
                if (vm.isLoading) {
                    Spacer(Modifier.width(10.dp))
                    Text("${(vm.progress * 100).toInt()}%", fontSize = 13.sp)
                }
            }
            vm.error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }
        }

        /* ---------- Output card ---------- */
        item {
            ElevatedCard(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(14.dp).animateContentSize()) {
                    when {
                        vm.isLoading && vm.translatedText.isBlank() ->
                            repeat(5) { ShimmerLine(if (it % 2 == 0) 1f else 0.65f) }
                        vm.translatedText.isBlank() ->
                            Text("وەرگێڕان لێرە دەردەکەوێت…",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 28.dp))
                        else -> SelectionContainer {
                            Text(vm.translatedText, fontSize = 17.sp, lineHeight = 28.sp)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("t", vm.translatedText))
                                Toast.makeText(ctx, "کۆپی کرا", Toast.LENGTH_SHORT).show()
                            },
                            enabled = vm.translatedText.isNotBlank()
                        ) { Icon(Icons.Filled.ContentCopy, "copy") }

                        IconButton(
                            onClick = {
                                val i = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, vm.translatedText)
                                }
                                ctx.startActivity(Intent.createChooser(i, "هاوبەشکردن"))
                            },
                            enabled = vm.translatedText.isNotBlank()
                        ) { Icon(Icons.Filled.Share, "share") }

                        IconButton(
                            onClick = { vm.toggleFavorite() },
                            enabled = vm.translatedText.isNotBlank()
                        ) {
                            Icon(
                                if (vm.isFavorite()) Icons.Filled.Star else Icons.Filled.StarBorder,
                                "favorite",
                                tint = if (vm.isFavorite()) MaterialTheme.colorScheme.secondary
                                else LocalContentColor.current
                            )
                        }

                        IconButton(
                            onClick = { vm.speakTarget() },
                            enabled = vm.translatedText.isNotBlank()
                        ) {
                            DynIcon("ic_3d_mic", Icons.AutoMirrored.Filled.VolumeUp, 22.dp, "listen")
                        }

                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = { reader = true },
                            enabled = vm.translatedText.length > 100
                        ) {
                            Icon(Icons.Filled.Fullscreen, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("خوێندنەوەی تەواو", fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        /* ---------- Conversation shortcut ---------- */
        item {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().clickable { scope.launch { } }
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("دۆخی گفتوگۆ", fontWeight = FontWeight.SemiBold)
                    ConversationBox(vm)
                }
            }
        }

        item { Spacer(Modifier.height(40.dp)) }
    }

    if (showSrcPicker) LangPickerSheet(true, vm.srcLang,
        onSelect = { vm.srcLang = it; showSrcPicker = false },
        onDismiss = { showSrcPicker = false })

    if (showTgtPicker) LangPickerSheet(false, vm.tgtLang,
        onSelect = { it?.let { l -> vm.tgtLang = l }; showTgtPicker = false },
        onDismiss = { showTgtPicker = false })
}

/* ==================================================================
   SHARED COMPONENTS
   ================================================================== */

@Composable
fun LangButton(lang: Lang?, auto: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        DynIcon("ic_3d_globe", Icons.Filled.Public, 30.dp, "language")
        Spacer(Modifier.height(4.dp))
        Text(
            if (auto) "🌐 خۆکار" else "${lang?.flag ?: ""} ${lang?.name ?: ""}",
            maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp
        )
    }
}

@Composable
fun QuickAction(
    modifier: Modifier, asset: String, fallback: ImageVector,
    label: String, onClick: () -> Unit
) {
    ElevatedCard(modifier = modifier, shape = RoundedCornerShape(16.dp)) {
        Column(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DynIcon(asset, fallback, 28.dp, label)
            Spacer(Modifier.height(6.dp))
            Text(label, fontSize = 12.sp)
        }
    }
}

@Composable
fun ShimmerLine(fraction: Float) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(
        initialValue = -300f, targetValue = 1400f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "x"
    )
    Box(
        Modifier
            .fillMaxWidth(fraction)
            .height(16.dp)
            .padding(vertical = 2.dp)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                    start = Offset(x, 0f),
                    end = Offset(x + 240f, 0f)
                ),
                RoundedCornerShape(6.dp)
            )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LangPickerSheet(
    isSource: Boolean,
    current: Lang?,
    onSelect: (Lang?) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val pinned = Langs.pinned.filter {
        it.name.contains(query, true) || it.native.contains(query, true)
    }
    val rest = Langs.all.filter { !it.pinned }.filter {
        it.name.contains(query, true) || it.native.contains(query, true)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 16.dp).navigationBarsPadding()) {
            Text(
                if (isSource) "زمانی سەرچاوە هەڵبژێرە" else "زمانی ئامانج هەڵبژێرە",
                fontSize = 19.sp, fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("گەڕان…") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.height(400.dp)) {
                if (isSource && query.isBlank()) {
                    item { LangRow(Langs.auto, current?.code == "auto") { onSelect(null) } }
                    item {
                        Text("★ پینکراوەکان", fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(vertical = 6.dp))
                    }
                }
                items(pinned, key = { it.code }) { l ->
                    LangRow(l, current?.code == l.code) { onSelect(l) }
                }
                if (rest.isNotEmpty()) {
                    item {
                        Text("هەموو زمانەکان", fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(vertical = 6.dp))
                    }
                }
                items(rest, key = { it.code }) { l ->
                    LangRow(l, current?.code == l.code) { onSelect(l) }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
fun LangRow(l: Lang, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(l.flag, fontSize = 20.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(l.name, fontSize = 16.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
            Text(l.native, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (l.pinned) Icon(Icons.Filled.Star, null, Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.secondary)
        if (selected) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderOverlay(text: String, onClose: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "close") }
                Text("دۆخی خوێندنەوە", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            HorizontalDivider()
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                SelectionContainer {
                    Text(text, fontSize = 19.sp, lineHeight = 32.sp)
                }
            }
        }
    }
}

/* ==================================================================
   HISTORY SCREEN
   ================================================================== */

@Composable
fun HistoryScreen(vm: MainViewModel, onLoaded: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val list = vm.history.filter {
        query.isBlank() || it.source.contains(query, true) || it.translated.contains(query, true)
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text("گەڕان لە مێژوو…") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        )
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("هیچ مێژوویەک نییە", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(list, key = { it.id }) { rec ->
                    ElevaredHistoryRow(rec, vm) { vm.loadRecord(rec); onLoaded() }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ElevaredHistoryRow(rec: Rec, vm: MainViewModel, onClick: () -> Unit) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = {
            if (it == SwipeToDismissBoxValue.EndToStart || it == SwipeToDismissBoxValue.StartToEnd) {
                vm.deleteRecord(rec); true
            } else false
        }
    )
    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(Icons.Filled.Delete, "delete",
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(end = 16.dp))
            }
        }
    ) {
        ElevatedCard(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
        ) {
            Column(Modifier.padding(14.dp)) {
                val date = android.text.format.DateFormat
                    .format("dd/MM/yyyy HH:mm", rec.time).toString()
                Text(date, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text(rec.source, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold)
                Text(rec.translated, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/* ==================================================================
   FAVORITES SCREEN
   ================================================================== */

@Composable
fun FavoritesScreen(vm: MainViewModel, onLoaded: () -> Unit) {
    if (vm.favorites.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                DynIcon("ic_3d_star", Icons.Filled.Star, 60.dp, "favorites")
                Spacer(Modifier.height(12.dp))
                Text("هێشتا هیچ دڵخوازێک نییە")
            }
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(vm.favorites, key = { it.id }) { rec ->
            ElevatedCard(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().clickable {
                    vm.loadRecord(rec); onLoaded()
                }
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(rec.source, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(rec.translated, maxLines = 3, overflow = TextOverflow.Ellipsis,
                            fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { vm.toggleFav(rec) }) {
                        Icon(Icons.Filled.Star, "unfavorite",
                            tint = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }
}

/* ==================================================================
   OFFLINE SCREEN
   ================================================================== */

@Composable
fun OfflineScreen(vm: MainViewModel) {
    val installed = vm.offlineSet
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(
                "ئەم زمانانە بەبێ ئینتەرنێت کار دەکەن. هەر مۆدێلێک نزیکەی ٣٠ مێگابایتە.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
        }
        items(Langs.all.filter { !it.pinned }, key = { it.code }) { l ->
            val isInstalled = l.code in installed
            ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(l.flag, fontSize = 22.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(l.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (isInstalled) "داگیراوە" else "بۆ داگرتن بەردەستە",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isInstalled) {
                        Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary)
                        IconButton(onClick = { vm.markOffline(l.code, false) }) {
                            Icon(Icons.Filled.Delete, "remove")
                        }
                    } else {
                        IconButton(onClick = { vm.markOffline(l.code, true) }) {
                            DynIcon("ic_3d_download", Icons.Filled.Download, 24.dp, "download")
                        }
                    }
                }
            }
        }
    }
}

/* ==================================================================
   PHRASEBOOK SCREEN
   ================================================================== */

@Composable
fun PhrasebookScreen(vm: MainViewModel) {
    var showDialog by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        if (vm.phrases.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("هێشتا ڕستەیەک زیاد نەکراوە")
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(vm.phrases, key = { it.id }) { p ->
                    ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("📁 ${p.category}", fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(p.original, fontWeight = FontWeight.SemiBold)
                                Text(p.translated, fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { vm.deletePhrase(p) }) {
                                Icon(Icons.Filled.Delete, "delete")
                            }
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { showDialog = true },
            icon = { Icon(Icons.Filled.Add, "add") },
            text = { Text("زیادکردن") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        )
    }

    if (showDialog) {
        var cat by remember { mutableStateOf("") }
        var orig by remember { mutableStateOf("") }
        var trans by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("ڕستەیەک زیاد بکە") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(cat, { cat = it }, label = { Text("پۆل") })
                    OutlinedTextField(orig, { orig = it }, label = { Text("ڕستەی سەرەکی") })
                    OutlinedTextField(trans, { trans = it }, label = { Text("وەرگێڕان") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (orig.isNotBlank()) {
                        vm.addPhrase(cat, orig, trans)
                        showDialog = false
                    }
                }) { Text("زیادکردن") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("پاشگەزبوونەوە") }
            }
        )
    }
}

/* ==================================================================
   CONVERSATION
   ================================================================== */

@Composable
fun ConversationBox(vm: MainViewModel) {
    var input by remember { mutableStateOf("") }
    var mine by remember { mutableStateOf(true) }

    Column {
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mine, onClick = { mine = true },
                label = { Text("${vm.chatA.flag} ${vm.chatA.name}") }
            )
            FilterChip(
                selected = !mine, onClick = { mine = false },
                label = { Text("${vm.chatB.flag} ${vm.chatB.name}") }
            )
        }
        Spacer(Modifier.height(8.dp))
        vm.chat.takeLast(6).forEach { ChatBubble(it) }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input, onValueChange = { input = it },
                placeholder = { Text("بنووسە…") },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            IconButton(
                onClick = { vm.sendChat(input, mine); input = "" },
                enabled = input.isNotBlank()
            ) { Icon(Icons.AutoMirrored.Filled.Send, "send") }
        }
    }
}

@Composable
fun ChatBubble(msg: ChatMsg) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalAlignment = if (msg.mine) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = if (msg.mine) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(Modifier.padding(10.dp).widthIn(max = 280.dp)) {
                Text(msg.text, fontSize = 15.sp)
                if (msg.busy) {
                    Text("…", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (msg.translated.isNotBlank()) {
                    HorizontalDivider(Modifier.padding(vertical = 5.dp))
                    Text(msg.translated, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

/* ==================================================================
   SETTINGS
   ================================================================== */

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("گشتی", style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary)
        SettingRow("زمانی بەرنامە", "کوردی سۆرانی") {}
        SettingRow("دۆخی تاریک", "لە سیستەمەوە") {}

        Spacer(Modifier.height(12.dp))
        Text("وەرگێڕان", style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary)
        SettingRow("جۆری وەرگێڕان", "Gemini AI + ئۆفلاین") {}
        SettingRow("سنووری دەق", "٥٠٠٠ پیت") {}

        Spacer(Modifier.height(12.dp))
        Text("دەربارە", style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary)
        SettingRow("وەشان", "1.0.0") {}
        SettingRow("پەیوەندی", "support@wargeran.app") {
            runCatching {
                ctx.startActivity(Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:support@wargeran.app")
                })
            }
        }
    }
}

@Composable
fun SettingRow(title: String, subtitle: String, onClick: () -> Unit) {
    ElevatedCard(
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
