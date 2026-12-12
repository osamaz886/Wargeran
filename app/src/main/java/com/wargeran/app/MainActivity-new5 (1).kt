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
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material.icons.filled.PhotoLibrary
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDirection
import kotlinx.coroutines.withTimeoutOrNull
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
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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
        Lang("ckb", "کوردی سۆرانی", "سۆرانی", "🇮🇶", true),
        Lang("kmr", "کوردی بادینی", "بادینی • بە پیتی کوردی", "🇮🇶", true),
        Lang("kmrl", "کورمانجی (لاتین)", "Kurmancî • Latin", "☀️", true)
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

const val SHORT_RULES =
    "Output ONLY the translated text: no labels, no notes, no quotes. Keep every negation and command exactly; never add or invent words. "

const val QUALITY_RULES =
    "OUTPUT RULE: output ONLY the translated text itself. No labels, no 'Language detected', no notes, no explanations, no quotes, no prefixes or suffixes. " +
    "QUALITY RULES: translate faithfully and completely. ANIMALS, PLANTS AND PLACES: translate each animal as exactly that animal (cheetah is NOT leopard and NOT 'black panther'; hyena, rhinoceros, zebra, wildebeest, leopard, lion, elephant are all different). If you do not know the exact word of the target language, write the common international name in the target script (for example Sorani/Badini: چیتا، زیبرا، وایڵدبیست، کەرگەدەن) instead of inventing a word or using another animal. Keep every word of a caption and every heading, and never end a sentence unfinished. Spell country names normally (Tanzania = تانزانیا / Tanzanya, Kenya = کینیا / Kenya). 'Valley' = دۆڵ, 'peak' = لوتکە. WHO DOES WHAT: keep every speaker and subject exactly (I/you/he/she/we, seller vs buyer); never swap them. NUMBERS ARE SACRED: copy every number, quantity, time and unit exactly (120 stays 120, 7:30 stays 7:30); never change, round or re-spell a number, and re-check each number against the source before answering. NEVER invent words: for technical terms (filter, motor, pump, pressure, station) use the standard word of the target language, and write place names in the target language's own script and spelling (e.g. Arabic: سرجنار, Turkish: Serçinar, Persian: سرچنار). 'Early morning' = 'صبح زود' / 'sabah erkenden' / 'في الصباح الباكر', not 'tomorrow morning'. Use only letters of the target language's alphabet (no stray letters such as ū or ı in Kurmanji). Singular things stay singular (one filter = 'it', not 'they'). Prefer natural, native phrasing over word-for-word structure. Translate 'after Asr' / 'دوای عەسر' / 'after the afternoon prayer' as late afternoon or evening, never as 'after noon' (which is the hottest time). Keep every negation and command exactly " +
    "(for example 'Do not X' must stay a prohibition, never become a plain statement). " +
    "Never add words, ideas or details that are not in the source (do not invent adjectives such as 'civil'). " +
    "Never invent or garble words: use only real, correct words of the target language. " +
    "Translate 'incident' as an event/occurrence (not a disaster), 'factual' as based on facts, " +
    "and keep the same register (formal stays formal). Use natural, fluent target-language phrasing. " +
    "If the target is Kurdish, write only in the requested script, never mix in Latin letters or other dialect words. "

object Gemini {
    private val labelLine = Regex(
        "^(?:\\s*(?:language detected|detected language|source language|detected|translation|translated text|ئەنجام|وەرگێڕان)\\s*[:：]\\s*[^\\n]*(?:\\([^\\n]*\\))?[ \\t]*(?:\\n+|$))+",
        RegexOption.IGNORE_CASE
    )
    private val labelPrefix = Regex("^\\s*(?:translation|translated text)\\s*[:：]\\s*", RegexOption.IGNORE_CASE)

    fun clean(t: String): String {
        var r = t.trimStart()
        // drop leading "Language detected: X" style lines; only when something else follows
        val m = labelLine.find(r)
        if (m != null && m.value.length < r.length &&
            m.value.lowercase().let { it.contains("detected") || it.contains("source language") }) r = r.substring(m.value.length)
        r = labelPrefix.replace(r, "")
        return r.trimStart()
    }

    private val models = listOf("gemini-3.5-flash-lite", "gemini-3.1-flash-lite", "gemini-3.8-flash")
    // configs: model index x (thinking minimal | default)
    private val configs = models.flatMap { m -> listOf(m to true, m to false) }
    @Volatile private var good = 0

    class HttpErr(val code: Int, msg: String) : Exception(
        if (code == 503 || code == 429) "سێرڤەری Gemini ئێستا قەرەباڵغە، چەند چرکەیەکی تر دووبارە هەوڵ بدەوە"
        else "API $code: $msg")

    fun prewarm() {
        runCatching {
            val c = URL("https://generativelanguage.googleapis.com/").openConnection() as HttpURLConnection
            c.connectTimeout = 5000; c.readTimeout = 5000
            c.responseCode
            (c.errorStream ?: c.inputStream)?.use { it.readBytes() }
        }
    }

    suspend fun stream(key: String, prompt: String, onDelta: (suspend (String) -> Unit)?, media: List<Pair<String, ByteArray>> = emptyList(), strong: Boolean = false): String {
        var last: Exception? = null
        var i = if (strong) configs.size - 2 else good
        var attempts = 0
        while (attempts < configs.size + 4) {
            val (model, think) = configs[i]
            var overloaded = false
            try {
                val r = once(key, model, think, prompt, onDelta, media)
                if (!strong) good = i
                return r
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: HttpErr) {
                last = e
                overloaded = e.code == 429 || e.code >= 500
            } catch (e: Exception) {
                last = e
            }
            i = if (overloaded) ((i / 2) + 1) * 2 else i + 1
            i %= configs.size
            if (overloaded && i == 0) delay(1200)
            attempts++
        }
        throw last ?: IllegalStateException("API")
    }

    private suspend fun once(
        key: String, model: String, think: Boolean, prompt: String,
        onDelta: (suspend (String) -> Unit)?, media: List<Pair<String, ByteArray>> = emptyList()
    ): String = withContext(Dispatchers.IO) {
        val gen = JSONObject().put("temperature", 0.1)
        if (think) gen.put("thinkingConfig", JSONObject().put("thinkingLevel", "minimal"))
        val partsArr = JSONArray()
        for ((mime, bytes) in media) {
            val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            partsArr.put(JSONObject().put("inline_data",
                JSONObject().put("mime_type", mime).put("data", b64)))
        }
        partsArr.put(JSONObject().put("text", prompt))
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", partsArr)))
            .put("generationConfig", gen).toString()
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:streamGenerateContent?alt=sse&key=$key")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true
            connectTimeout = 15_000; readTimeout = if (media.isNotEmpty()) 180_000 else 60_000
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept-Encoding", "identity")
        }
        conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        if (code !in 200..299) {
            val err = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
            throw HttpErr(code, err.take(160))
        }
        val sb = StringBuilder()
        conn.inputStream.bufferedReader().use { br ->
            while (true) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val line = br.readLine() ?: break
                if (!line.startsWith("data:")) continue
                val js = line.substring(5).trim()
                if (js.isEmpty()) continue
                val parts = runCatching {
                    JSONObject(js).getJSONArray("candidates").getJSONObject(0)
                        .getJSONObject("content").getJSONArray("parts")
                }.getOrNull() ?: continue
                var added = false
                for (k in 0 until parts.length()) {
                    val p = parts.getJSONObject(k)
                    if (p.optBoolean("thought", false)) continue
                    val t = p.optString("text", "")
                    if (t.isNotEmpty()) { sb.append(t); added = true }
                }
                if (added && onDelta != null) onDelta(clean(sb.toString()))
            }
        }
        if (sb.isEmpty()) throw IllegalStateException("وەڵامی بەتاڵ")
        clean(sb.toString())
    }
}

class Translator(private val apiKey: String) {

    private fun name(code: String): String = when (code) {
        "auto" -> "the auto-detected source language"
        "ckb" -> "Kurdish Sorani (کوردی سۆرانی), written in the Arabic-based Kurdish script"
        "kmr" -> "Kurdish Badini / Kurmanji as spoken in Duhok, Zakho and Amedi (کوردی بادینی), written in the Arabic-based Kurdish script (NOT Latin letters). Use real Badini words and forms (e.g. گەلەک not زۆر, دبیت not ڕەنگە/بەلکی, گرتی not داخراو (never use ڤەگرتی for closed), ئەز/تە/ئەم/دێ), and avoid Sorani-only words. The text must be Badini in EVERY sentence, never Sorani. Badini grammar and words: past tense 'گۆت' (NOT گوتی), 'کر' (NOT کردی), 'گەهشتن' (NOT گەیشتن), 'زانین'; present with د- prefix 'دکەت/دچیت/دبیت' (NOT دەکات/دەچێت/دەبێت); 'دڤێت/دڤێم' (NOT دەمەوێت/دەیەوێت); 'ڤە' for 'ەوە' ('ڤەگەڕاندن', 'دەرکەفتن', 'دمینن ڤە' NOT 'دەمێننەوە'); no -ەکە definite suffix: use -ا/-ێ ('فلتەرا مەزن', 'مۆتۆرێ', 'گوندێ'), plural ezafe -ێن ('ئەندازیارێن'); 'ژ' = from/because, 'ژ بەر هندێ' or 'ژ ڤێ چەندێ' for 'بۆیە'; 'کو' for 'کە'; 'دەمێ' for 'کاتێک'; 'پشتی' for 'دوای'; 'بەری' for 'پێش'; 'نیڤرۆ', 'ئێڤار', 'ئەڤڕۆ', 'هەمی' for 'هەموو', 'ئاڤ' for 'ئاو', 'گەلەک جاران' for 'زۆرجار', 'ب لەز' for 'بە پەلە', 'ل' for 'لە', 'د ... دا' for 'لە ... دا', 'هەتا', 'ئەگەر'. Verbs like 'پشکنین' become 'پشکنین/ڤەکۆلان', 'پاک کرن'; use infinitive -ن/-ن forms with 'کرن' (پاقژکرن, گەڕاندن). More Badini: 'ئەگەر هوین نەبان' (NOT ئێوە نەبوونایە); 'دەستپێکر' (NOT دەست بە کار کر); 'ڤەگەڕاندن' (NOT ڤەگەڕێننەوە); 'بەری نیڤرۆ' (NOT بەر لە); 'دبیت' (NOT بەلکی); 'پاقژ' for clean; 'د دەمەکێ دا' for 'لە کاتێکدا'; 'کێم' / 'ل کێماسیێ' for 'کەم'; write 'بوار' with no extra letters. Badini endings: 'بارانەکا بەهێز' (NOT بارانەکە), 'ڤەگەڕیت' (NOT ڤەگەڕێتەوە), 'ببیت' (NOT ببە), 'ژ بۆ تە' for 'بۆ تۆ', 'تو' (NOT تۆ), never write the same ڤە twice in one verb. Never use Sorani forms such as گوتی, دەست پێ کرد, گەڕێنانەوە, پێش, هەموو, ئاو, زۆر"
        "kmrl" -> "Kurdish Kurmanji (Kurmancî) written ONLY in the Latin Hawar alphabet. Use real Kurmanji words and grammar (e.g. 'lê' for 'but', 'heke/eger' for 'if', 'ji ber ku', 'hê/hîn' for 'still', 'di van çend salên dawî de', 'rê/rêyan' for roads, 'sibeh', 'êvar'). Common traps: 'want' = 'bixwaze' (NOT 'bixwîne', which means 'read'); 'often' = 'pir caran'; 'hill/mound' = 'girek' or 'tepe'; 'car' = 'otomobîl' or 'erebe'; 'closed' = 'girtî'; 'afternoon (late, around Asr prayer)' = 'êvar' or 'piştî îkindî', never 'piştî nîvro' (that means after noon); 'exceeds 45' = 'ji 45 derbas dibe'. Kurmanji extras: 'yesterday' = 'duh' (NEVER 'meh' or 'mehê', which means month); 'at eight o'clock' = 'saet heşt' (NEVER 'heştê', which is 80); 'smile' = 'bişirîn', 'laugh' = 'ken'; a singular subject takes 'da' not 'dan'; 'before noon' = 'beriya nîvro'; 'dropped' = 'daketibû'; 'check/inspect' = 'kontrol kirin' or 'lê nihêrîn'; 'would not' = 'nebûya'; 'if you were not' = 'eger hûn nebûna'; numbers: 100='sed', 120='sed û bîst', 130='sed û sî' (never confuse them); 'starts working' = 'dest bi kar dike'. Plain Latin letters only: use û/î/ê/ç/ş, never ū. More traps: 'machine/device' = 'makîne' or 'alav' (write ONLY Latin letters, never Cyrillic or Arabic); 'pressure' = 'zext' (NOT 'pekef'); 'station' = 'stasyon'; 'electricity' = 'elektrîk' or 'kehreb' (NOT 'ceyran'); 'mud and sand' = 'heriyê û qûm'; 'therefore' = 'Ji ber vê yekê'; 'filter' = 'fîltere'; 'water' = 'av'; 'pump' = 'pompe'. Never invent words: if unsure, use the common Kurmanji word or a short descriptive phrase. NEVER output any Arabic-script letter or any English word; use Latin digits and punctuation only"
        "ar" -> "Arabic"; "en" -> "English"; "tr" -> "Turkish"; "fa" -> "Persian"
        "de" -> "German"; "fr" -> "French"; "es" -> "Spanish"; "ru" -> "Russian"
        "zh" -> "Chinese"; "hi" -> "Hindi"; "ur" -> "Urdu"
        else -> code
    }

    private val cache = object : LinkedHashMap<String, String>(64, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, String>?) = size > 200
    }

    private suspend fun purify(key: String, text: String, tgt: String): String {
        if (text.length < 4) return text
        val arabicCount = text.count { it in '\u0600'..'\u06FF' }
        val latinCount = text.count { it in 'A'..'Z' || it in 'a'..'z' }
        val letters = (arabicCount + latinCount).coerceAtLeast(1)
        val bad = when (tgt) {
            "kmrl" -> arabicCount > 0
            "ckb", "kmr" -> latinCount * 100 / letters > 20
            else -> false
        }
        if (!bad) return text
        val p = "The text below is a Kurdish translation that mixes scripts or contains English or wrong-script words. " +
            "Rewrite it completely in ${name(tgt)}. Replace every foreign or wrong-script word with the correct real word of that dialect, " +
            "fix typos and verb forms, keep the meaning and line breaks. Output ONLY the corrected text.\n---\n" + text
        return try {
            val r = withTimeoutOrNull(25_000) { Gemini.stream(key, p, null, emptyList(), true).trim() }
            if (!r.isNullOrBlank() && r.length > text.length * 0.5 && r.length < text.length * 2) r else text
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) { text }
    }

    suspend fun translateChunk(
        text: String, src: String, tgt: String,
        onDelta: (suspend (String) -> Unit)? = null,
        quality: Boolean = false
    ): String {
        val ck = (if (quality) "Q|" else "F|") + "$src|$tgt|$text"
        synchronized(cache) { cache[ck] }?.let { hit -> onDelta?.invoke(hit); return hit }
        val key = apiKey.ifBlank { BuildConfig.GEMINI_API_KEY }
        if (key.isBlank()) throw IllegalStateException("GEMINI_API_KEY بەتاڵە")
        fun mk(strong: Boolean): String {
            val head = if (src == "auto")
                "Silently detect the language of the text below (it may be Kurdish Sorani, Badini, Arabic, English or any other); NEVER mention or name the detected language in your answer. Translate the text into ${name(tgt)}. "
            else "Translate from ${name(src)} to ${name(tgt)}. "
            val extra = if (strong)
                "IMPORTANT: the text is NOT in the target language. You MUST translate it; never return the original text unchanged. "
            else ""
            return head + extra + SHORT_RULES +
                "Keep meaning, tone, names and line breaks. For Kurdish use exactly the dialect and script named. " +
                "Output ONLY the translation in ${name(tgt)}.\n---\n" + text
        }
        if (quality) {
            // 1) fast model streams the draft to the screen immediately
            val strongDraft = tgt == "kmrl" || src == "kmrl" || tgt == "kmr"
            var draft = Gemini.stream(key, mk(false), onDelta, emptyList(), strongDraft).trim()
            val srcLen = text.trim().length
            if (srcLen > 150 && draft.length < srcLen * 0.55) {
                // the model stopped early: redo the whole text with the strong model
                val again = Gemini.stream(key, mk(false) + "\nIMPORTANT: translate the ENTIRE text, every single sentence from the first to the last. Do not stop early or skip anything.", onDelta, emptyList(), true).trim()
                if (again.length > draft.length) draft = again
            }
            var res = draft
            // 2) strong model silently proofreads; its result replaces the draft when ready
            if (draft.isNotBlank() && text.trim().length >= 6) {
                val review = "You are a meticulous native-level editor and translator. Below are a SOURCE text and a DRAFT translation into ${name(tgt)}.\n" +
                    "Check the draft word by word and return the best final translation. Fix: mistranslations; lost or inverted negations and commands; " +
                    "added or missing information; garbled, misspelled or non-existent words; wrong grammar (verb forms, tenses); wrong dialect or script; unnatural phrasing. " +
                    QUALITY_RULES +
                    "Every sentence of the source must appear in the final translation: never shorten, summarize or drop anything. Output ONLY the final translation in ${name(tgt)}.\n" +
                    "=== SOURCE ===\n$text\n=== DRAFT ===\n$draft"
                val fin = try {
                    withTimeoutOrNull(30_000) { Gemini.stream(key, review, null, emptyList(), true).trim() }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) { null }
                if (!fin.isNullOrBlank() && fin.length > draft.length * 0.8 && fin.length < draft.length * 2.5 + 20) res = fin
            }
            res = purify(key, res, tgt)
            if (res.isNotBlank()) synchronized(cache) { cache[ck] = res }
            return res
        }
        var out = Gemini.stream(key, mk(false), onDelta).trim()
        if (src != tgt && text.trim().length > 1 && out.replace(Regex("\\s+"), " ") == text.trim().replace(Regex("\\s+"), " ")) {
            out = Gemini.stream(key, mk(true), onDelta).trim()
        }
        out = purify(key, out, tgt)
        if (out.isNotBlank()) synchronized(cache) { cache[ck] = out }
        return out
    }

    suspend fun extractImages(jpegs: List<ByteArray>): String {
        val key = apiKey.ifBlank { BuildConfig.GEMINI_API_KEY }
        if (key.isBlank()) throw IllegalStateException("GEMINI_API_KEY بەتاڵە")
        val p = "Extract ALL the text on these consecutive document pages exactly as written, in reading order, keeping the original language, script, numbers, line breaks, headings and list structure. Reply ONLY with the extracted text, no notes."
        return Gemini.stream(key, p, null, jpegs.map { "image/jpeg" to it }, false).trim()
    }

    suspend fun translateImages(
        jpegs: List<ByteArray>, src: String, tgt: String,
        onDelta: (suspend (String) -> Unit)? = null,
        quality: Boolean = false
    ): String {
        val key = apiKey.ifBlank { BuildConfig.GEMINI_API_KEY }
        if (key.isBlank()) throw IllegalStateException("GEMINI_API_KEY بەتاڵە")
        val from = if (src == "auto") "the language shown on them (detect it)" else name(src)
        val prompt = "The attached images are consecutive pages of a document written in $from. " +
            "Read all the text on them, including Arabic-script and Kurdish text, and translate it into ${name(tgt)}. " +
            QUALITY_RULES +
            "Keep the order, headings, paragraphs and lists. For Kurdish use exactly the dialect and script named. " +
            "If the pages are a language-learning lesson or exercise (for example English grammar) where the foreign-language words and sentences are what is being studied, keep those examples and answer options in their original language and add the translation after them, so that the exercise still works. " +
            "Output ONLY the translation, with no page labels or comments."
        val strong = quality || tgt == "kmr" || tgt == "kmrl" || tgt == "ckb"
        val out = Gemini.stream(key, prompt, onDelta, jpegs.map { "image/jpeg" to it }, strong).trim()
        return purify(key, out, tgt)
    }

    suspend fun translatePdf(
        pdf: ByteArray, src: String, tgt: String,
        onDelta: (suspend (String) -> Unit)? = null
    ): String {
        val key = apiKey.ifBlank { BuildConfig.GEMINI_API_KEY }
        if (key.isBlank()) throw IllegalStateException("GEMINI_API_KEY بەتاڵە")
        val from = if (src == "auto") "the language the document is written in (detect it)" else name(src)
        val prompt = "The attached PDF is a document written in $from. Read all its text, including Arabic-script and Kurdish text, " +
            "and translate the whole document into ${name(tgt)}. " + QUALITY_RULES + "Keep headings, paragraphs and lists in order. " +
            "For Kurdish use exactly the dialect and script named. Output ONLY the translation, no comments."
        return Gemini.stream(key, prompt, onDelta, listOf("application/pdf" to pdf)).trim()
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

    private fun toJpeg(bmp: Bitmap, maxSide: Int = 1280, quality: Int = 80): ByteArray {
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
        b.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }

    private suspend fun call(jpeg: ByteArray): String {
        val key = BuildConfig.GEMINI_API_KEY
        if (key.isBlank()) throw IllegalStateException("GEMINI_API_KEY بەتاڵە")
        val text = Gemini.stream(key, PROMPT, null, listOf("image/jpeg" to jpeg)).trim()
        return if (text == "NO_TEXT") "" else text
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
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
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

class Speaker(context: Context, private val onEnd: (String) -> Unit = {}) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    init {
        tts = TextToSpeech(context) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) { finish(utteranceId) }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { finish(utteranceId) }
                    override fun onError(utteranceId: String?, errorCode: Int) { finish(utteranceId) }
                    override fun onStop(utteranceId: String?, interrupted: Boolean) { finish(utteranceId) }
                })
            }
        }
    }

    private fun finish(id: String?) {
        if (id != null) main.post { onEnd(id) }
    }

    /** Returns false when speech could not be started. */
    fun speak(text: String, code: String, id: String): Boolean {
        if (!ready || text.isBlank()) return false
        val locale = when (code) {
            "ckb", "kmr", "auto" -> Locale("ar", "IQ")
            "kmrl" -> Locale("tr", "TR")
            else -> Locale.forLanguageTag(code)
        }
        tts?.language = locale
        val r = tts?.speak(text.take(3500), TextToSpeech.QUEUE_FLUSH, null, id)
        return r == TextToSpeech.SUCCESS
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
            "kmrl" -> "tr-TR"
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
    val mine: Boolean = true,
    val translated: String = "",
    val busy: Boolean = false,
    val src: String = "",
    val tgt: String = ""
)

class MainViewModel(app: android.app.Application) : AndroidViewModel(app) {

    private val store = Store(app)
    private val translator = Translator(BuildConfig.GEMINI_API_KEY)

    var speakingKey by mutableStateOf<String?>(null)
    private var currentUid = ""
    private var uidCounter = 0L
    val speaker = Speaker(app) { uid -> if (uid == currentUid) speakingKey = null }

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
    var chatFlipped by mutableStateOf(false)
    var scanning by mutableStateOf(false)

    fun refresh() {
        history = store.history()
        favorites = store.favorites()
        offlineSet = store.installed()
        phrases = store.phrases()
    }

    var pendingPdf by mutableStateOf<Uri?>(null)
    private var pdfCtx: Pair<Uri, List<Int>>? = null
    private var pdfLabel = ""
    private var lastSendAt = 0L
    var highQuality by mutableStateOf(true)
    private fun kurdish(c: String) = c == "ckb" || c == "kmr" || c == "kmrl"
    private fun useQ(src: String, tgt: String) = highQuality

    fun setQuality(v: Boolean) { highQuality = v; scheduleAuto(0) }
    private var job: Job? = null
    private var autoJob: Job? = null
    private var token = 0
    private var autoId: Long? = null

    init {
        viewModelScope.launch(Dispatchers.IO) { Gemini.prewarm() }
    }

    fun setSource(t: String) {
        if (t != pdfLabel) pdfCtx = null
        sourceText = t.take(5000)
        error = null
        scheduleAuto()
    }

    fun setSrc(l: Lang?) { srcLang = l; scheduleAuto(0) }
    fun setTgt(l: Lang) { tgtLang = l; scheduleAuto(0) }

    fun clearAll() {
        pdfCtx = null
        autoJob?.cancel(); job?.cancel(); token++
        sourceText = ""; translatedText = ""; error = null; lastId = null; isLoading = false
    }

    private fun scheduleAuto(wait: Long = 450) {
        val pc = pdfCtx
        if (pc != null && sourceText == pdfLabel) { translatePdfPages(pc.first, pc.second); return }
        autoJob?.cancel()
        if (sourceText.isBlank()) {
            job?.cancel(); token++; translatedText = ""; isLoading = false; return
        }
        autoJob = viewModelScope.launch {
            if (wait > 0) delay(wait)
            runTranslate(auto = true)
        }
    }

    fun swap() {
        pdfCtx = null
        val newTarget = srcLang ?: Langs.auto
        val tmp = sourceText
        sourceText = translatedText
        translatedText = tmp
        srcLang = tgtLang
        tgtLang = Langs.byCode(newTarget.code) ?: tgtLang
        lastId = null
    }

    fun translate() { autoJob?.cancel(); runTranslate(auto = false) }

    private fun runTranslate(auto: Boolean) {
        val text = sourceText.trim()
        if (text.isBlank()) return
        val src = srcLang?.code ?: "auto"
        val tgt = tgtLang.code
        job?.cancel()
        val my = ++token
        job = viewModelScope.launch {
            isLoading = true; error = null; progress = 0f
            try {
                val chunks = TextChunker.chunk(text)
                if (chunks.size <= 1) {
                    val r = translator.translateChunk(text, src, tgt, { d ->
                        if (my == token) translatedText = d
                    }, useQ(src, tgt))
                    if (my == token) translatedText = r
                } else {
                    val results = arrayOfNulls<String>(chunks.size)
                    val sem = Semaphore(3)
                    var done = 0
                    coroutineScope {
                        chunks.mapIndexed { i, c ->
                            async {
                                sem.withPermit {
                                    val r = translator.translateChunk(c, src, tgt, null, useQ(src, tgt))
                                    results[i] = r
                                    withContext(Dispatchers.Main) {
                                        done++
                                        if (my == token) {
                                            progress = done.toFloat() / chunks.size
                                            translatedText = results.filterNotNull().joinToString("\n\n")
                                        }
                                    }
                                }
                            }
                        }.awaitAll()
                    }
                }
                if (my != token) return@launch
                translatedText = translatedText.trim()
                if (translatedText.isBlank()) throw IllegalStateException("وەڵامی بەتاڵ")
                if (auto) autoId?.let { store.delete(it) }
                val rec = store.add(text, translatedText, src, tgt)
                autoId = if (auto) rec.id else null
                lastId = rec.id
                refresh()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (my == token) {
                    val offline = translator.offline(text, if (src == "auto") "en" else src, tgt)
                    if (offline != null) {
                        translatedText = offline
                        lastId = store.add(text, offline, src, tgt).id
                        refresh()
                    } else {
                        error = "وەرگێڕان سەرکەوتوو نەبوو: ${e.message ?: "هەڵە"}"
                    }
                }
            } finally {
                if (my == token) isLoading = false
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
                if (it.isNotBlank()) { sourceText = (sourceText + " " + it).trim().take(5000); scheduleAuto(0) }
                partialText = ""
                isListening = false
            },
            onStarted = { isListening = it },
            onError = { error = it; isListening = false }
        )
        voice?.start(srcLang?.code ?: "ar")
    }

    fun toggleSpeak(key: String, text: String, code: String) {
        if (speakingKey == key) { stopSpeaking(); return }
        val uid = "u" + (++uidCounter)
        currentUid = uid
        speakingKey = key
        if (!speaker.speak(text, code, uid)) {
            speakingKey = null
            error = "دەنگدانەوە بۆ ئەم زمانە بەردەست نییە"
        }
    }

    fun stopSpeaking() {
        currentUid = ""
        speakingKey = null
        speaker.stop()
    }

    fun speakSource() = toggleSpeak("src", sourceText, srcLang?.code ?: "ar")
    fun speakTarget() = toggleSpeak("tgt", translatedText, tgtLang.code)

    /** Camera / gallery: read the text, then translate straight away. */
    private suspend fun afterScan(text: String) {
        val t = text.trim()
        if (t.isBlank()) { error = "هیچ دەقێک نەبینرا"; return }
        sourceText = t.take(5000)
        translatedText = ""
        lastId = null
        scanning = false
        translate()
    }

    fun scanBitmap(bmp: Bitmap) = viewModelScope.launch(Dispatchers.Main) {
        scanning = true; error = null
        try {
            afterScan(Ocr.fromBitmap(bmp))
        } catch (e: Exception) {
            error = "خوێندنەوەی وێنە سەرنەکەوت: ${e.message}"
        } finally {
            scanning = false
        }
    }

    fun scanUri(uri: Uri) = viewModelScope.launch(Dispatchers.Main) {
        scanning = true; error = null
        try {
            afterScan(Ocr.fromUri(getApplication(), uri))
        } catch (e: Exception) {
            error = "خوێندنەوەی وێنە سەرنەکەوت: ${e.message}"
        } finally {
            scanning = false
        }
    }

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

    fun importDoc(uri: Uri) {
        val cr = getApplication<android.app.Application>().contentResolver
        val type = cr.getType(uri) ?: ""
        if (!type.contains("pdf") && !uri.toString().lowercase().endsWith(".pdf")) { importText(uri); return }
        pendingPdf = uri
    }

    fun cancelPdf() { pendingPdf = null }

    fun translatePdfPages(uri: Uri, pages: List<Int>) {
        pendingPdf = null
        if (pages.isEmpty()) return
        autoJob?.cancel(); job?.cancel()
        val my = ++token
        val src = srcLang?.code ?: "auto"
        val tgt = tgtLang.code
        val sorted = pages.sorted().take(30)
        val label = "📄 PDF  (پەڕە: " + sorted.joinToString("، ") { (it + 1).toString() } + ")"
        pdfCtx = uri to sorted
        pdfLabel = label
        job = viewModelScope.launch {
            isLoading = true; error = null; progress = 0f
            sourceText = label; translatedText = ""; lastId = null
            try {
                val imgs = withContext(Dispatchers.IO) {
                    val h = PdfHolder(getApplication(), uri)
                    try {
                        sorted.map { p ->
                            val bmp = h.render(p, 1400)
                            val out = java.io.ByteArrayOutputStream()
                            bmp.compress(Bitmap.CompressFormat.JPEG, 80, out)
                            bmp.recycle()
                            out.toByteArray()
                        }
                    } finally { h.close() }
                }
                val groups = imgs.chunked(4)
                val results = arrayOfNulls<String>(groups.size)
                val sem = Semaphore(2)
                var done = 0
                coroutineScope {
                    groups.mapIndexed { gi, g ->
                        async {
                            sem.withPermit {
                                val r = if (tgt == "kmr" || tgt == "kmrl") {
                                    val raw = translator.extractImages(g)
                                    if (raw.isBlank()) "" else translator.translateChunk(raw, src, tgt, { d ->
                                        if (groups.size == 1 && my == token) translatedText = d
                                    }, true)
                                } else translator.translateImages(g, src, tgt, { d ->
                                    if (groups.size == 1 && my == token) translatedText = d
                                }, useQ(src, tgt))
                                results[gi] = r
                                withContext(Dispatchers.Main) {
                                    done++
                                    if (my == token) {
                                        progress = done.toFloat() / groups.size
                                        translatedText = results.filterNotNull().joinToString("\n\n")
                                    }
                                }
                            }
                        }
                    }.awaitAll()
                }
                if (my != token) return@launch
                val r = results.filterNotNull().joinToString("\n\n").trim()
                translatedText = r
                if (r.isBlank()) throw IllegalStateException("هیچ دەقێک نەدۆزرایەوە")
                lastId = store.add(label, r, src, tgt).id
                refresh()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (my == token) error = "PDF: ${e.message ?: "هەڵە"}"
            } finally {
                if (my == token) isLoading = false
            }
        }
    }

    fun importText(uri: Uri) = viewModelScope.launch {
        try {
            val text = withContext(Dispatchers.IO) {
                getApplication<android.app.Application>().contentResolver
                    .openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            }
            if (text.isNotBlank()) { sourceText = text.take(5000); scheduleAuto(0) }
        } catch (e: Exception) {
            error = "نەتوانرا فایل بخوێنرێتەوە"
        }
    }

    /** Sends one message: it is translated at once from chatA into chatB. */
    fun sendChat(text: String) {
        val t = text.trim()
        if (t.isBlank()) return
        val now = System.currentTimeMillis()
        if (chat.lastOrNull()?.text == t && now - lastSendAt < 2500) return
        lastSendAt = now
        val msg = ChatMsg(text = t, mine = !chatFlipped, busy = true, src = chatA.code, tgt = chatB.code)
        chat = chat + msg
        translateChat(msg.id, t, chatA.code, chatB.code)
    }

    private fun translateChat(id: Long, text: String, src: String, tgt: String) {
        chat = chat.map { if (it.id == id) it.copy(busy = true, translated = "", tgt = tgt) else it }
        viewModelScope.launch {
            val result = runCatching {
                val parts = TextChunker.chunk(text)
                val r: String = if (parts.size <= 1) {
                    translator.translateChunk(text, src, tgt, onDelta = { d ->
                        chat = chat.map { if (it.id == id) it.copy(translated = d, busy = false) else it }
                    }, quality = true)
                } else {
                    val rs = arrayOfNulls<String>(parts.size)
                    coroutineScope {
                        parts.mapIndexed { i, p -> async { rs[i] = translator.translateChunk(p, src, tgt, null, true) } }.awaitAll()
                    }
                    rs.joinToString("\n\n") { it ?: "" }
                }
                r.trim()
            }.getOrElse { if (it is kotlinx.coroutines.CancellationException) throw it; "⚠️ ${it.message}" }
            chat = chat.map { if (it.id == id) it.copy(translated = result, busy = false) else it }
        }
    }

    fun setChatTarget(l: Lang) {
        chatB = l
        val last = chat.lastOrNull() ?: return
        translateChat(last.id, last.text, last.src, l.code)
    }

    fun swapChat() {
        val a = chatA
        chatA = chatB
        chatB = a
        chatFlipped = !chatFlipped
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
    primaryContainer = Color(0xFFCDEEE9),
    onPrimaryContainer = Color(0xFF00201C),
    secondary = Color(0xFFF9A825),
    secondaryContainer = Color(0xFFFFEFC7),
    background = Color(0xFFF2F6F5),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFDDE8E6),
    onSurfaceVariant = Color(0xFF3F4947),
    outlineVariant = Color(0xFFBFC9C6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF7FAF9),
    surfaceContainerHigh = Color(0xFFEEF3F2),
    surfaceContainerHighest = Color(0xFFE6EDEB)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF80CBC4),
    onPrimary = Color(0xFF00332E),
    primaryContainer = Color(0xFF004F48),
    onPrimaryContainer = Color(0xFFCDEEE9),
    secondary = Color(0xFFFFD54F),
    secondaryContainer = Color(0xFF4A3B00),
    background = Color(0xFF0F1514),
    surface = Color(0xFF151B1A),
    surfaceVariant = Color(0xFF3B4947),
    onSurfaceVariant = Color(0xFFBFC9C6),
    outlineVariant = Color(0xFF3B4947),
    surfaceContainerLowest = Color(0xFF0B1010),
    surfaceContainerLow = Color(0xFF1B2220),
    surfaceContainer = Color(0xFF202826),
    surfaceContainerHigh = Color(0xFF262E2C),
    surfaceContainerHighest = Color(0xFF2C3533)
)

private val BrandBrush = Brush.horizontalGradient(listOf(Color(0xFF00695C), Color(0xFF2BB5A5)))
private val TelegramBlue = Color(0xFF229ED9)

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

object LaunchAction { var go by mutableStateOf<String?>(null) }

class MainActivity : ComponentActivity() {
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        LaunchAction.go = intent.getStringExtra("go")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) LaunchAction.go = intent?.getStringExtra("go")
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
    Chat("گفتوگۆ", Icons.Filled.Forum, "ic_3d_chat"),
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
    val ctx = LocalContext.current
    var screen by remember { mutableStateOf(Scr.Home) }
    var showTelegram by remember { mutableStateOf(false) }

    LaunchedEffect(LaunchAction.go) {
        when (LaunchAction.go) {
            "chat" -> { screen = Scr.Chat; LaunchAction.go = null }
            "history" -> { screen = Scr.History; LaunchAction.go = null }
            "camera", "voice", "gallery", "document" -> screen = Scr.Home
        }
    }

    if (showTelegram) TelegramDialog { showTelegram = false }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(Modifier.padding(16.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(BrandBrush)
                            .padding(20.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(R.drawable.ic_wargeran_fg),
                                contentDescription = "logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(56.dp).clip(CircleShape)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text("Kurd Translation", fontSize = 22.sp, fontWeight = FontWeight.Bold,
                                    color = Color.White)
                                Text("سۆرانی • بادینی • ئینگلیزی …", fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.85f))
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (screen == Scr.Home) {
                                Image(
                                    painter = painterResource(R.drawable.ic_wargeran_fg),
                                    contentDescription = null,
                                    modifier = Modifier.size(34.dp).clip(CircleShape)
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(
                                if (screen == Scr.Home) "Kurd Translation" else screen.title,
                                fontWeight = FontWeight.Bold, fontSize = 22.sp
                            )
                        }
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
                    actions = {
                        IconButton(onClick = { showTelegram = true }) {
                            Icon(Icons.AutoMirrored.Filled.Send, "telegram", tint = TelegramBlue)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        ) { padding ->
            Box(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) {
                when (screen) {
                    Scr.Home -> HomeScreen(vm) { screen = Scr.Chat }
                    Scr.Chat -> ChatScreen(vm)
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
fun HomeScreen(vm: MainViewModel, onChat: () -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var showSrcPicker by remember { mutableStateOf(false) }
    var showTgtPicker by remember { mutableStateOf(false) }
    var reader by remember { mutableStateOf(false) }
    var showCamera by remember { mutableStateOf(false) }

    val audioPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.listen() else Toast.makeText(ctx, "مۆڵەتی مایک پێویستە", Toast.LENGTH_SHORT).show()
    }

    val cameraPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) showCamera = true
        else Toast.makeText(ctx, "مۆڵەتی کامێرا پێویستە", Toast.LENGTH_SHORT).show()
    }

    // System photo picker: opens straight onto the user's photos, no permission needed.
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let { vm.scanUri(it) } }

    val docLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { vm.importDoc(it) } }

    vm.pendingPdf?.let { u ->
        PdfPagePicker(u, onDismiss = { vm.cancelPdf() }) { pages -> vm.translatePdfPages(u, pages) }
    }

    LaunchedEffect(LaunchAction.go) {
        when (LaunchAction.go) {
            "camera" -> {
                LaunchAction.go = null
                val ok = ContextCompat.checkSelfPermission(
                    ctx, android.Manifest.permission.CAMERA
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                if (ok) showCamera = true else cameraPermission.launch(android.Manifest.permission.CAMERA)
            }
            "voice" -> {
                LaunchAction.go = null
                if (!vm.isListening) audioPermission.launch(android.Manifest.permission.RECORD_AUDIO)
            }
            "gallery" -> {
                LaunchAction.go = null
                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            "document" -> {
                LaunchAction.go = null
                docLauncher.launch(arrayOf("application/pdf", "text/*"))
            }
        }
    }

    if (reader) {
        ReaderOverlay(vm.translatedText) { reader = false }
        return
    }

    if (showCamera) {
        CameraScanScreen(
            onCaptured = { bmp -> showCamera = false; vm.scanBitmap(bmp) },
            onClose = { showCamera = false }
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        /* ---------- Language switcher ---------- */
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(BrandBrush)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LangButton(vm.srcLang, vm.srcLang == null, { showSrcPicker = true },
                        Modifier.weight(1f), Color.White)
                    var rotation by remember { mutableFloatStateOf(0f) }
                    IconButton(
                        onClick = { rotation += 180f; vm.swap() },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f))
                            .graphicsLayer { rotationZ = rotation }
                    ) {
                        Icon(Icons.Filled.SwapHoriz, "swap", Modifier.size(26.dp), tint = Color.White)
                    }
                    LangButton(vm.tgtLang, false, { showTgtPicker = true },
                        Modifier.weight(1f), Color.White)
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
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        maxLines = Int.MAX_VALUE,
                        textStyle = LocalTextStyle.current.copy(fontSize = 17.sp, lineHeight = 26.sp, textDirection = TextDirection.Content)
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
                            if (vm.speakingKey == "src") {
                                Icon(Icons.Filled.Stop, "stop", tint = MaterialTheme.colorScheme.error)
                            } else {
                                DynIcon("ic_3d_mic", Icons.AutoMirrored.Filled.VolumeUp, 22.dp, "listen")
                            }
                        }
                        AnimatedVisibility(vm.sourceText.isNotBlank()) {
                            IconButton(onClick = {
                                vm.clearAll()
                            }) { Icon(Icons.Filled.Close, "clear", Modifier.size(20.dp)) }
                        }
                    }
                }
            }
        }

        /* ---------- Quick actions ---------- */
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                QuickAction(Modifier.weight(1f), "ic_3d_mic", Icons.Filled.Mic, "دەنگ", accent = Color(0xFF00897B)) {
                    if (vm.isListening) vm.listen()
                    else audioPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                }
                QuickAction(Modifier.weight(1f), "ic_3d_camera", Icons.Filled.PhotoCamera, "کامێرا", accent = Color(0xFFF57C00)) {
                    val granted = ContextCompat.checkSelfPermission(
                        ctx, android.Manifest.permission.CAMERA
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (granted) showCamera = true
                    else cameraPermission.launch(android.Manifest.permission.CAMERA)
                }
                QuickAction(Modifier.weight(1f), "ic_3d_translate", Icons.Filled.PhotoLibrary, "گەلەری", accent = Color(0xFF5E35B1)) {
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
                QuickAction(Modifier.weight(1f), "ic_3d_book", Icons.Filled.UploadFile, "دۆکیومێنت", accent = Color(0xFF1E88E5)) {
                    docLauncher.launch(arrayOf("application/pdf", "text/*"))
                }
            }
        }

        /* ---------- Translate button ---------- */
        item {
            Button(
                onClick = { vm.translate() },
                enabled = vm.sourceText.isNotBlank() && !vm.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        if (vm.sourceText.isNotBlank()) BrandBrush
                        else Brush.horizontalGradient(
                            listOf(
                                MaterialTheme.colorScheme.surfaceVariant,
                                MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                    ),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = Color.White,
                    disabledContainerColor = Color.Transparent,
                    disabledContentColor = if (vm.isLoading) Color.White
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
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
            if (vm.scanning) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("دەقەکە دەخوێنرێتەوە…", fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary)
                }
            }
            vm.error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }
        }

        /* ---------- Output card ---------- */
        item {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(Modifier.padding(14.dp).animateContentSize()) {
                    when {
                        vm.isLoading && vm.translatedText.isBlank() ->
                            repeat(5) { ShimmerLine(if (it % 2 == 0) 1f else 0.65f) }
                        vm.translatedText.isBlank() ->
                            Text("وەرگێڕان لێرە دەردەکەوێت…",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 28.dp))
                        else -> SelectionContainer {
                            Text(vm.translatedText, fontSize = 17.sp, lineHeight = 28.sp,
                                style = LocalTextStyle.current.copy(textDirection = TextDirection.Content))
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
                            enabled = vm.translatedText.isNotBlank() || vm.speakingKey == "tgt"
                        ) {
                            if (vm.speakingKey == "tgt") {
                                Icon(Icons.Filled.Stop, "stop", tint = MaterialTheme.colorScheme.error)
                            } else {
                                DynIcon("ic_3d_mic", Icons.AutoMirrored.Filled.VolumeUp, 22.dp, "listen")
                            }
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
                modifier = Modifier.fillMaxWidth().clickable { onChat() }
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Forum, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("دۆخی گفتوگۆ", fontWeight = FontWeight.SemiBold)
                        Text("نامە بنووسە و یەکسەر دەگێڕدرێت", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null,
                        Modifier.graphicsLayer { rotationY = 180f })
                }
            }
        }

        item { Spacer(Modifier.height(40.dp)) }
    }

    if (showSrcPicker) LangPickerSheet(true, vm.srcLang,
        onSelect = { vm.setSrc(it); showSrcPicker = false },
        onDismiss = { showSrcPicker = false })

    if (showTgtPicker) LangPickerSheet(false, vm.tgtLang,
        onSelect = { it?.let { l -> vm.setTgt(l) }; showTgtPicker = false },
        onDismiss = { showTgtPicker = false })
}

/* ==================================================================
   SHARED COMPONENTS
   ================================================================== */

@Composable
fun LangButton(
    lang: Lang?, auto: Boolean, onClick: () -> Unit, modifier: Modifier,
    contentColor: Color = Color.Unspecified
) {
    val c = if (contentColor == Color.Unspecified) MaterialTheme.colorScheme.onSurface else contentColor
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        Box(
            Modifier.size(46.dp).clip(CircleShape).background(c.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Text(if (auto) "🌐" else (lang?.flag ?: ""), fontSize = 22.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            if (auto) "خۆکار" else (lang?.name ?: ""),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c
        )
    }
}

@Composable
fun QuickAction(
    modifier: Modifier, asset: String, fallback: ImageVector,
    label: String, accent: Color = Color(0xFF00897B), onClick: () -> Unit
) {
    ElevatedCard(modifier = modifier, shape = RoundedCornerShape(20.dp)) {
        Column(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.size(46.dp).clip(CircleShape).background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(fallback, label, Modifier.size(25.dp), tint = accent)
            }
            Spacer(Modifier.height(8.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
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

class PdfHolder(ctx: Context, uri: Uri) {
    private val pfd = ctx.contentResolver.openFileDescriptor(uri, "r")
        ?: throw IllegalStateException("PDF")
    private val r = android.graphics.pdf.PdfRenderer(pfd)
    val count: Int = r.pageCount

    @Synchronized
    fun render(i: Int, width: Int): Bitmap {
        val p = r.openPage(i)
        try {
            val h = (width.toFloat() * p.height / p.width).toInt().coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(android.graphics.Color.WHITE)
            p.render(bmp, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bmp
        } finally {
            p.close()
        }
    }

    @Synchronized
    fun close() {
        runCatching { r.close() }
        runCatching { pfd.close() }
    }
}

@Composable
fun PdfThumb(h: PdfHolder, i: Int, sel: Boolean, onClick: () -> Unit) {
    val bmp by produceState<Bitmap?>(null, i) {
        value = withContext(Dispatchers.IO) { runCatching { h.render(i, 360) }.getOrNull() }
    }
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .aspectRatio(0.72f)
            .clip(shape)
            .background(Color.White)
            .border(if (sel) 3.dp else 1.dp,
                if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick)
    ) {
        val b = bmp
        if (b != null) {
            Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        } else {
            CircularProgressIndicator(Modifier.align(Alignment.Center).size(20.dp), strokeWidth = 2.dp)
        }
        Text(
            "${i + 1}", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)
                .background(Color(0xAA000000), RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 1.dp)
        )
        if (sel) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(5.dp).size(22.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Check, null, Modifier.size(15.dp), tint = Color.White) }
        }
    }
}

@Composable
fun PdfPagePicker(uri: Uri, onDismiss: () -> Unit, onTranslate: (List<Int>) -> Unit) {
    val ctx = LocalContext.current
    var holder by remember { mutableStateOf<PdfHolder?>(null) }
    var failed by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<Int>()) }
    DisposableEffect(uri) {
        val h = runCatching { PdfHolder(ctx, uri) }.getOrNull()
        if (h == null) failed = true else holder = h
        onDispose { h?.close() }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, "close") }
                    Column(Modifier.weight(1f)) {
                        Text("پەڕەکان هەڵبژێرە", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("دەست بدە بە پەڕەکاندا بۆ هەڵبژاردن • زۆرینە ٣٠ پەڕە", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                val h = holder
                if (failed) {
                    Text("نەتوانرا PDFـەکە بکرێتەوە", Modifier.padding(24.dp),
                        color = MaterialTheme.colorScheme.error)
                } else if (h != null) {
                    val n = h.count
                    Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = { selected = (0 until n).take(30).toSet() }, label = { Text("هەموو") })
                        AssistChip(onClick = { selected = emptySet() }, label = { Text("هیچ") })
                        Text("${selected.size} / $n", Modifier.align(Alignment.CenterVertically),
                            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(n) { i ->
                            PdfThumb(h, i, i in selected) {
                                selected = if (i in selected) selected - i
                                else if (selected.size < 30) selected + i else selected
                            }
                        }
                    }
                    Button(
                        onClick = { onTranslate(selected.sorted()) },
                        enabled = selected.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().padding(12.dp).height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) { Text("وەرگێڕانی پەڕە هەڵبژێردراوەکان", fontSize = 16.sp) }
                } else {
                    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
        }
    }
}

@Composable
fun ChatScreen(vm: MainViewModel) {
    var input by remember { mutableStateOf("") }
    var pickA by remember { mutableStateOf(false) }
    var pickB by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val lastText = vm.chat.lastOrNull()?.translated
    LaunchedEffect(vm.chat.size, lastText) {
        if (vm.chat.isNotEmpty()) listState.animateScrollToItem(vm.chat.lastIndex)
    }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AssistChip(
                onClick = { pickA = true },
                label = { Text("${vm.chatA.flag} ${vm.chatA.name}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { vm.swapChat() }) { Icon(Icons.Filled.SwapHoriz, "swap") }
            AssistChip(
                onClick = { pickB = true },
                label = { Text("${vm.chatB.flag} ${vm.chatB.name}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.weight(1f)
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (vm.chat.isEmpty()) {
                item {
                    Text(
                        "نامەکەت بنووسە و ڕاستەوخۆ دەگێڕدرێت بۆ زمانی هەڵبژێردراو",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
            items(vm.chat, key = { it.id }) { ChatBubble(it, vm) }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input, onValueChange = { input = it },
                placeholder = { Text("بنووسە…") },
                textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                shape = RoundedCornerShape(24.dp),
                maxLines = 4,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            FilledIconButton(
                onClick = { vm.sendChat(input); input = "" },
                enabled = input.isNotBlank()
            ) { Icon(Icons.AutoMirrored.Filled.Send, "send") }
        }
    }
    if (pickA) LangPickerSheet(false, vm.chatA,
        onSelect = { it?.let { l -> vm.chatA = l }; pickA = false },
        onDismiss = { pickA = false })
    if (pickB) LangPickerSheet(false, vm.chatB,
        onSelect = { it?.let { l -> vm.setChatTarget(l) }; pickB = false },
        onDismiss = { pickB = false })
}

@Composable
fun ConversationBox(vm: MainViewModel) {
    var input by remember { mutableStateOf("") }
    var pickA by remember { mutableStateOf(false) }
    var pickB by remember { mutableStateOf(false) }

    Column {
        Spacer(Modifier.height(4.dp))
        Text(
            "نامەکەت بنووسە و ڕاستەوخۆ دەگێڕدرێت بۆ زمانی هەڵبژێردراو",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AssistChip(
                onClick = { pickA = true },
                label = { Text("${vm.chatA.flag} ${vm.chatA.name}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { vm.swapChat() }) {
                Icon(Icons.Filled.SwapHoriz, "swap")
            }
            AssistChip(
                onClick = { pickB = true },
                label = { Text("${vm.chatB.flag} ${vm.chatB.name}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        vm.chat.takeLast(6).forEach { ChatBubble(it, vm) }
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
                onClick = { vm.sendChat(input); input = "" },
                enabled = input.isNotBlank()
            ) { Icon(Icons.AutoMirrored.Filled.Send, "send") }
        }
    }

    if (pickA) LangPickerSheet(false, vm.chatA,
        onSelect = { it?.let { l -> vm.chatA = l }; pickA = false },
        onDismiss = { pickA = false })

    if (pickB) LangPickerSheet(false, vm.chatB,
        onSelect = { it?.let { l -> vm.setChatTarget(l) }; pickB = false },
        onDismiss = { pickB = false })
}

@Composable
fun ChatBubble(msg: ChatMsg, vm: MainViewModel) {
    val key = "chat" + msg.id
    Column(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalAlignment = if (msg.mine) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = if (msg.mine) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(Modifier.padding(10.dp).widthIn(max = 300.dp)) {
                Text(msg.text, fontSize = 15.sp, style = LocalTextStyle.current.copy(textDirection = TextDirection.Content))
                if (msg.busy) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("وەردەگێڕێت…", fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else if (msg.translated.isNotBlank()) {
                    HorizontalDivider(Modifier.padding(vertical = 5.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            msg.translated, fontSize = 15.sp,
                            style = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        IconButton(
                            onClick = { vm.toggleSpeak(key, msg.translated, msg.tgt) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            if (vm.speakingKey == key) {
                                Icon(Icons.Filled.Stop, "stop", Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.error)
                            } else {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, "listen", Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ==================================================================
   IN-APP CAMERA (fast scan)
   ================================================================== */

@Composable
fun CameraScanScreen(onCaptured: (Bitmap) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var capturing by remember { mutableStateOf(false) }

    val previewView = remember {
        PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
    }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setTargetResolution(android.util.Size(1200, 1600))
            .build()
    }

    DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(ctx)
        providerFuture.addListener({
            runCatching {
                val provider = providerFuture.get()
                val preview = Preview.Builder().build()
                preview.setSurfaceProvider(previewView.surfaceProvider)
                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture
                )
            }
        }, ContextCompat.getMainExecutor(ctx))
        onDispose { runCatching { providerFuture.get().unbindAll() } }
    }

    BackHandler(onBack = onClose)

    fun capture() {
        if (capturing) return
        capturing = true
        imageCapture.takePicture(
            ContextCompat.getMainExecutor(ctx),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val rotation = image.imageInfo.rotationDegrees
                    val raw = runCatching { image.toBitmap() }.getOrNull()
                    image.close()
                    if (raw == null) { capturing = false; return }
                    val bmp = if (rotation != 0) {
                        val m = android.graphics.Matrix().apply { postRotate(rotation.toFloat()) }
                        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
                    } else raw
                    onCaptured(bmp)
                }

                override fun onError(exception: ImageCaptureException) {
                    capturing = false
                }
            }
        )
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        IconButton(
            onClick = onClose,
            modifier = Modifier.align(Alignment.TopStart).padding(12.dp)
        ) { Icon(Icons.Filled.Close, "close", tint = Color.White) }

        Text(
            "دەقەکە لە ناوەڕاستدا دابنێ و دوگمەکە دابگرە",
            color = Color.White, fontSize = 14.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 140.dp)
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 48.dp)
                .size(78.dp)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(enabled = !capturing) { capture() },
            contentAlignment = Alignment.Center
        ) {
            if (capturing) {
                CircularProgressIndicator(modifier = Modifier.size(34.dp), strokeWidth = 3.dp)
            } else {
                Box(
                    Modifier.size(62.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

/* ==================================================================
   TELEGRAM
   ================================================================== */

private val telegramProfiles = listOf("osamanzeermustafa", "alankamaal")

private fun openTelegram(ctx: Context, user: String) {
    runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/$user")))
    }
}

@Composable
fun TelegramDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.AutoMirrored.Filled.Send, null, tint = TelegramBlue) },
        title = { Text("تیلیگرام") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("یەکێک لە پرۆفایلەکان هەڵبژێرە", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                telegramProfiles.forEach { user ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable { openTelegram(ctx, user); onDismiss() }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(42.dp).clip(CircleShape).background(TelegramBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(21.dp),
                                tint = Color.White)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("@$user", fontWeight = FontWeight.SemiBold)
                            Text("t.me/$user", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("داخستن") } }
    )
}

/* ==================================================================
   SETTINGS
   ================================================================== */

@Composable
fun SettingsScreen() {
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
        SettingRow("سنووری دەق", "٥٠٠٠ پیت") {}

        Spacer(Modifier.height(12.dp))
        Text("دەربارە", style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary)
        SettingRow("وەشان", "1.0.0") {}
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
