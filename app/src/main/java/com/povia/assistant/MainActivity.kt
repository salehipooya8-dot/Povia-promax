package com.povia.assistant

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private val Forest = Color(0xFF10251F)
private val Panel = Color(0xFF1A342B)
private val Mint = Color(0xFF80D6AE)
private val SoftText = Color(0xFFE7F1EC)

// Keep blank for fully local/demo replies. Set only to your own HTTPS backend when desired.
private const val BACKEND_URL = ""

class MainActivity : ComponentActivity() {
    private lateinit var speech: VoskSpeechEngine
    private var armedForCommand = false
    private var activeLanguage = "fa"
    private var phraseRecorder: MediaRecorder? = null
    private var recordingId: String? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var screenCallback: ((String) -> Unit)? = null

    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) prepareAndListen() else screenCallback?.invoke("برای استفاده از گفتار باید اجازه میکروفون بدی.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        speech = VoskSpeechEngine(
            this,
            onText = { text -> mainHandler.post { handleRecognizedText(text) } },
            onStatus = { status -> mainHandler.post { screenCallback?.invoke(status) } }
        )
        setContent {
            PoviaScreen(
                onListen = { armForCommand() },
                onLanguage = { lang -> activeLanguage = lang; prepareAndListen() },
                onVoiceRecordStart = { id, lang -> startPhraseRecording(id, lang) },
                onVoiceRecordStop = { stopPhraseRecording() },
                onVoicePlay = { id, lang -> VoiceLibrary.play(this, id, lang) },
                onVoiceDelete = { id, lang -> VoiceLibrary.file(this, id, lang).delete() },
                onStatusCallback = { screenCallback = it },
                onRecognized = { spoken -> handleTypedOrRecognized(spoken) }
            )
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            prepareAndListen()
        } else {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun prepareAndListen() {
        speech.prepare(activeLanguage) { speech.start() }
    }

    private fun armForCommand() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        armedForCommand = true
        screenCallback?.invoke(if (activeLanguage == "fa") "بله؟ بگو، گوش می‌دم." else "I'm listening. Go ahead.")
        speech.start()
    }

    private fun handleRecognizedText(raw: String) {
        val text = raw.trim()
        val normalized = text.lowercase(Locale.ROOT)
            .replace("پوویا", "پوویا").replace("پویا", "پوویا")
            .replace("povia", "povia").replace("povya", "povia")
        val wakeWords = listOf("پوویا", "povia")
        val wakeIndex = wakeWords.map { normalized.indexOf(it) }.filter { it >= 0 }.minOrNull()
        if (wakeIndex != null) {
            val wake = wakeWords.first { normalized.indexOf(it) == wakeIndex }
            val after = normalized.substring(wakeIndex + wake.length).trim(' ', ',', '،', '.', '؟', '?')
            if (after.isNotBlank()) {
                armedForCommand = false
                handleTypedOrRecognized(after)
            } else {
                armedForCommand = true
                screenCallback?.invoke(if (activeLanguage == "fa") "جانم؟" else "I'm here.")
                speakFixed("yes", activeLanguage)
            }
        } else if (armedForCommand) {
            armedForCommand = false
            handleTypedOrRecognized(text)
        }
    }

    private fun handleTypedOrRecognized(text: String) {
        screenCallback?.invoke("VOICE_INPUT:$text")
    }

    private fun speakFixed(id: String, language: String) {
        VoiceLibrary.play(this, id, language)
    }

    private fun startPhraseRecording(id: String, language: String) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            micPermission.launch(Manifest.permission.RECORD_AUDIO); return
        }
        runCatching {
            speech.stop()
            recordingId = id
            phraseRecorder = VoiceLibrary.startRecording(this, id, language)
            screenCallback?.invoke("RECORDING:$id:$language")
        }.onFailure { screenCallback?.invoke("ضبط صدا شروع نشد: ${it.message}") }
    }

    private fun stopPhraseRecording() {
        runCatching { phraseRecorder?.stop() }
        runCatching { phraseRecorder?.release() }
        phraseRecorder = null
        recordingId = null
        screenCallback?.invoke("RECORDING_SAVED")
        speech.start()
    }

    override fun onStart() {
        super.onStart()
        if (::speech.isInitialized) speech.start()
    }

    override fun onStop() {
        if (::speech.isInitialized) speech.stop()
        super.onStop()
    }

    override fun onDestroy() {
        runCatching { phraseRecorder?.stop(); phraseRecorder?.release() }
        speech.close()
        super.onDestroy()
    }
}

@Composable
private fun PoviaScreen(
    onListen: () -> Unit,
    onLanguage: (String) -> Unit,
    onVoiceRecordStart: (String, String) -> Unit,
    onVoiceRecordStop: () -> Unit,
    onVoicePlay: (String, String) -> Unit,
    onVoiceDelete: (String, String) -> Unit,
    onStatusCallback: (((String) -> Unit) -> Unit),
    onRecognized: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("در حال آماده‌سازی...") }
    var language by remember { mutableStateOf("fa") }
    var voiceStudio by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var messages = remember { mutableStateListOf("POVIA آماده‌ست. چی کار می‌تونم برات انجام بدم؟") }

    DisposableEffect(Unit) {
        onStatusCallback { message ->
            when {
                message.startsWith("VOICE_INPUT:") -> {
                    val spoken = message.removePrefix("VOICE_INPUT:")
                    input = spoken
                    scope.launch {
                        busy = true
                        messages.add("تو: $spoken")
                        val reply = getReply(spoken)
                        messages.add("POVIA: $reply")
                        playKnownReply(reply, language, onVoicePlay)
                        busy = false
                        input = ""
                    }
                }
                message.startsWith("RECORDING:") -> recording = true
                message == "RECORDING_SAVED" -> recording = false
                else -> status = message
            }
        }
        onDispose { onStatusCallback {} }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Mint, background = Forest, surface = Panel, onBackground = SoftText, onSurface = SoftText)) {
        if (voiceStudio) {
            VoiceStudio(
                language = language,
                recording = recording,
                onBack = { voiceStudio = false },
                onLanguage = { language = it; onLanguage(it) },
                onRecordStart = onVoiceRecordStart,
                onRecordStop = onVoiceRecordStop,
                onPlay = onVoicePlay,
                onDelete = onVoiceDelete
            )
        } else {
            Column(Modifier.fillMaxSize().background(Forest).padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text("POVIA", color = Mint, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                        Text("PERSONAL VOICE ASSISTANT", color = SoftText.copy(alpha = .65f), fontSize = 11.sp)
                    }
                    TextButton(onClick = { voiceStudio = true }) { Text("مدیریت صدا", color = Mint) }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = language == "fa", onClick = { language = "fa"; onLanguage("fa") }, label = { Text("فارسی") })
                    FilterChip(selected = language == "en", onClick = { language = "en"; onLanguage("en") }, label = { Text("English") })
                }
                Text(status, color = Mint.copy(alpha = .85f), fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().weight(1f).background(Panel, RoundedCornerShape(22.dp)).padding(16.dp)) {
                    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(messages) { line -> Text(line, color = SoftText, fontSize = 15.sp) }
                        if (busy) item { Text("در حال فکر کردن…", color = Mint) }
                    }
                }
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = input, onValueChange = { input = it }, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("پیامت رو بنویس…", color = SoftText.copy(alpha = .5f)) },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = SoftText, unfocusedTextColor = SoftText, focusedBorderColor = Mint, unfocusedBorderColor = Mint.copy(alpha = .35f), cursorColor = Mint),
                    trailingIcon = {
                        IconButton(enabled = input.isNotBlank() && !busy, onClick = {
                            val q = input.trim(); input = ""
                            scope.launch { busy = true; messages.add("تو: $q"); val reply = getReply(q); messages.add("POVIA: $reply"); playKnownReply(reply, language, onVoicePlay); busy = false }
                        }) { Icon(Icons.Default.Send, contentDescription = "Send", tint = Mint) }
                    }
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = onListen, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Forest)) {
                    Icon(Icons.Default.Mic, contentDescription = null); Spacer(Modifier.width(8.dp)); Text("صحبت با POVIA", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun VoiceStudio(
    language: String,
    recording: Boolean,
    onBack: () -> Unit,
    onLanguage: (String) -> Unit,
    onRecordStart: (String, String) -> Unit,
    onRecordStop: () -> Unit,
    onPlay: (String, String) -> Unit,
    onDelete: (String, String) -> Unit
) {
    val context = LocalContext.current
    var selectedId by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(Forest).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Mint) }
            Text("استودیوی صدای POVIA", color = Mint, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Text("برای هر عبارت، صدای خودت رو جداگانه ضبط کن. ضبط‌ها فقط روی همین گوشی ذخیره می‌شن.", color = SoftText, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = language == "fa", onClick = { onLanguage("fa") }, label = { Text("فارسی") })
            FilterChip(selected = language == "en", onClick = { onLanguage("en") }, label = { Text("English") })
        }
        if (recording) {
            Button(onClick = { onRecordStop(); selectedId = ""; refresh++ }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB85C5C))) {
                Icon(Icons.Default.Stop, contentDescription = null); Text("پایان ضبط")
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(VoiceLibrary.phrases) { phrase ->
                val text = if (language == "fa") phrase.fa else phrase.en
                val exists = VoiceLibrary.file(context, phrase.id, language).exists()
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(text, color = SoftText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(if (exists) "صدای شخصی ذخیره شده" else "هنوز ضبط نشده", color = if (exists) Mint else SoftText.copy(alpha = .55f), fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(enabled = !recording, onClick = { selectedId = phrase.id; onRecordStart(phrase.id, language) }) { Icon(Icons.Default.Mic, contentDescription = null); Text("ضبط") }
                            TextButton(enabled = exists && !recording, onClick = { onPlay(phrase.id, language) }) { Icon(Icons.Default.PlayArrow, contentDescription = null); Text("پخش") }
                            TextButton(enabled = exists && !recording, onClick = { onDelete(phrase.id, language); refresh++ }) { Text("حذف") }
                        }
                    }
                }
            }
        }
    }
}

private fun playKnownReply(reply: String, language: String, onPlay: (String, String) -> Unit) {
    val normalized = reply.trim()
    val phrase = VoiceLibrary.phrases.firstOrNull {
        (if (language == "fa") it.fa else it.en).trim() == normalized
    }
    if (phrase != null) onPlay(phrase.id, language)
}

private suspend fun getReply(message: String): String = withContext(Dispatchers.IO) {
    if (BACKEND_URL.isBlank()) return@withContext localReply(message)
    try {
        val connection = (URL(BACKEND_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 15000; readTimeout = 30000; doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        connection.outputStream.use { it.write(JSONObject().put("message", message).toString().toByteArray(Charsets.UTF_8)) }
        val responseCode = connection.responseCode
        val stream = if (responseCode in 200..299) connection.inputStream else connection.errorStream
        val body = stream.bufferedReader().use { it.readText() }
        connection.disconnect()
        if (responseCode !in 200..299) return@withContext "ارتباط با سرور خطا داد: HTTP $responseCode"
        JSONObject(body).optString("reply", "پاسخی از سرور دریافت نشد.")
    } catch (_: Exception) { "به سرور POVIA وصل نشدم. اینترنت و آدرس سرور رو بررسی کن." }
}

private fun localReply(message: String): String {
    val q = message.lowercase(Locale.ROOT)
    val english = q.any { it in 'a'..'z' }
    return when {
        "سلام" in q || "hello" in q || q == "hi" -> if (english) "Hello! I'm POVIA. I'm ready." else "سلام! من پوویا هستم. آماده‌ام."
        "ساعت" in q || "time" in q -> if (english) "Please check your phone for the exact time." else "برای دیدن ساعت دقیق، ساعت گوشی رو بررسی کن."
        "اسمت" in q || "your name" in q -> if (english) "I'm POVIA, your personal assistant." else "من پوویا هستم، دستیار شخصی تو."
        "خداحافظ" in q || "goodbye" in q -> if (english) "Goodbye! I'll be here when you need me." else "فعلاً! هر وقت لازم داشتی من اینجام."
        else -> if (english) "I'm currently in demo mode. Connect the secure POVIA server for smarter replies." else "فعلاً در حالت آزمایشی هستم. برای پاسخ هوشمند، سرور امن POVIA رو وصل کن."
    }
}
