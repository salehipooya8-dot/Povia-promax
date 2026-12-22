package com.povia.assistant

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Process
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.StorageService
import java.util.concurrent.atomic.AtomicBoolean

/** Offline, on-device speech recognition. It listens only while POVIA is open. */
class VoskSpeechEngine(
    private val context: Context,
    private val onText: (String) -> Unit,
    private val onStatus: (String) -> Unit
) {
    private var model: Model? = null
    private var recognizer: Recognizer? = null
    private var recorder: AudioRecord? = null
    private var worker: Thread? = null
    private val running = AtomicBoolean(false)
    private var language = "fa"

    fun prepare(selectedLanguage: String, onReady: () -> Unit) {
        stop()
        language = selectedLanguage
        val assetName = if (language == "en") "model-en" else "model-fa"
        val targetName = if (language == "en") "povia-model-en" else "povia-model-fa"
        onStatus("در حال آماده‌سازی مدل آفلاین...")
        StorageService.unpack(context, assetName, targetName,
            { unpacked ->
                model?.close()
                model = unpacked
                recognizer?.close()
                recognizer = Recognizer(unpacked, 16000.0f)
                onStatus("تشخیص گفتار آفلاین آماده است")
                onReady()
            },
            { error -> onStatus("مدل گفتار آماده نیست: ${error.message ?: "فایل مدل پیدا نشد"}") }
        )
    }

    fun start() {
        if (running.get() || recognizer == null) return
        val minBuffer = AudioRecord.getMinBufferSize(
            16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) {
            onStatus("میکروفون این دستگاه قابل راه‌اندازی نیست")
            return
        }
        val audio = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            16000,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuffer * 2, 8192)
        )
        if (audio.state != AudioRecord.STATE_INITIALIZED) {
            audio.release()
            onStatus("دسترسی به میکروفون برقرار نشد")
            return
        }
        recorder = audio
        running.set(true)
        audio.startRecording()
        worker = Thread {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val buffer = ByteArray(4096)
            try {
                while (running.get()) {
                    val count = audio.read(buffer, 0, buffer.size)
                    if (count > 0) {
                        val r = recognizer ?: break
                        if (r.acceptWaveForm(buffer, count)) {
                            val text = JSONObject(r.result).optString("text", "").trim()
                            if (text.isNotBlank()) onText(text)
                        }
                    }
                }
            } catch (e: Exception) {
                if (running.get()) onStatus("خطای میکروفون: ${e.message ?: "نامشخص"}")
            }
        }.also { it.name = "POVIA-Offline-ASR"; it.start() }
        onStatus("گوش‌به‌زنگم؛ بگو POVIA")
    }

    fun stop() {
        running.set(false)
        runCatching { recorder?.stop() }
        runCatching { worker?.join(500) }
        recorder?.release()
        recorder = null
        worker = null
    }

    fun close() {
        stop()
        recognizer?.close(); recognizer = null
        model?.close(); model = null
    }
}
