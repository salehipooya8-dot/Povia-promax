package com.povia.assistant

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/** User-recorded phrase bank. Missing recordings are deliberately silent; no system TTS fallback. */
object VoiceLibrary {
    data class Phrase(val id: String, val fa: String, val en: String)

    val phrases = listOf(
        Phrase("greeting", "سلام! من پوویا هستم. آماده‌ام.", "Hello! I'm POVIA. I'm ready."),
        Phrase("yes", "بله؟", "Yes?"),
        Phrase("listening", "دارم گوش می‌دم.", "I'm listening."),
        Phrase("thinking", "یک لحظه فکر کنم.", "Let me think for a moment."),
        Phrase("done", "انجام شد.", "Done."),
        Phrase("sorry", "متوجه نشدم. دوباره بگو.", "I didn't understand. Please try again."),
        Phrase("not_heard", "صدات رو نشنیدم.", "I couldn't hear you."),
        Phrase("mic_permission", "برای استفاده از میکروفون، اجازه لازم دارم.", "I need microphone permission."),
        Phrase("mic_error", "میکروفون در دسترس نیست.", "The microphone is unavailable."),
        Phrase("offline_ready", "تشخیص گفتار آفلاین آماده است.", "Offline speech recognition is ready."),
        Phrase("model_loading", "در حال آماده‌سازی مدل گفتار هستم.", "Loading the speech model."),
        Phrase("model_missing", "مدل گفتار نصب نشده است.", "The speech model is missing."),
        Phrase("server_error", "به سرور وصل نشدم.", "I couldn't connect to the server."),
        Phrase("server_reply_missing", "پاسخی دریافت نشد.", "No reply was received."),
        Phrase("network_off", "اینترنت در دسترس نیست.", "The internet is unavailable."),
        Phrase("wake_confirm", "جانم؟", "I'm here."),
        Phrase("app_open", "برنامه باز شد.", "The app is open."),
        Phrase("app_not_found", "این برنامه رو پیدا نکردم.", "I couldn't find that app."),
        Phrase("command_unknown", "این دستور رو هنوز بلد نیستم.", "I don't know that command yet."),
        Phrase("goodbye", "فعلاً! هر وقت لازم داشتی من اینجام.", "Goodbye! I'll be here when you need me."),
        Phrase("thank_you", "خواهش می‌کنم.", "You're welcome."),
        Phrase("how_are_you", "خوبم و آماده‌ام کمک کنم.", "I'm doing well and ready to help."),
        Phrase("name", "من پوویا هستم، دستیار شخصی تو.", "I'm POVIA, your personal assistant."),
        Phrase("time", "برای دیدن ساعت دقیق، ساعت گوشی رو بررسی کن.", "Please check your phone for the exact time."),
        Phrase("record_start", "ضبط صدا شروع شد.", "Recording started."),
        Phrase("record_saved", "صدات ذخیره شد.", "Your recording has been saved."),
        Phrase("record_deleted", "صدای ضبط‌شده حذف شد.", "The recording has been deleted."),
        Phrase("record_missing", "برای این جمله هنوز صدایی ضبط نکردی.", "You haven't recorded this phrase yet."),
        Phrase("voice_settings", "مدیریت صدا باز شد.", "Voice settings are open."),
        Phrase("language_fa", "زبان فارسی انتخاب شد.", "Persian selected."),
        Phrase("language_en", "زبان انگلیسی انتخاب شد.", "English selected."),
        Phrase("wake_enabled", "بیدارباش پوویا فعاله.", "POVIA wake listening is on."),
        Phrase("wake_disabled", "بیدارباش پوویا متوقف شد.", "POVIA wake listening is off."),
        Phrase("busy", "هنوز مشغولم. یک لحظه صبر کن.", "I'm still working. Please wait."),
        Phrase("welcome_back", "خوش برگشتی.", "Welcome back."),
        Phrase("cancelled", "لغو شد.", "Cancelled."),
        Phrase("error", "یه خطای غیرمنتظره پیش اومد.", "Something went wrong.")
    )

    fun file(context: Context, id: String, language: String): File =
        File(File(context.filesDir, "povia_voice"), "${id}_${language}.m4a").also {
            it.parentFile?.mkdirs()
        }

    fun startRecording(context: Context, id: String, language: String): MediaRecorder {
        val out = file(context, id, language)
        if (out.exists()) out.delete()
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
        return recorder.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(96000)
            setAudioSamplingRate(44100)
            setOutputFile(out.absolutePath)
            prepare()
            start()
        }
    }

    fun play(context: Context, id: String, language: String, onComplete: (() -> Unit)? = null) {
        val f = file(context, id, language)
        if (!f.exists()) return
        runCatching {
            MediaPlayer().apply {
                setDataSource(f.absolutePath)
                setOnCompletionListener { it.release(); onComplete?.invoke() }
                setOnErrorListener { p, _, _ -> p.release(); true }
                prepare(); start()
            }
        }
    }
}
