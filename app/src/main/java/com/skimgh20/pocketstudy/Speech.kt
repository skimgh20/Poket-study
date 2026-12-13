package com.skimgh20.pocketstudy

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * 받아쓰기 문장을 한국어로 천천히 읽어 주는 도우미.
 *
 * - 기기에 한국어 TTS 엔진이 없거나, 엔진이 늦게 준비되거나, 테스트 환경이라
 *   소리를 낼 수 없어도 **절대 앱이 죽지 않는다**. 실패하면 조용히 null 로 남고
 *   화면의 힌트(띄어쓰기·글자 수·첫 글자)로 계속 풀 수 있다.
 * - 준비되기 전에 부탁한 문장은 준비되는 순간 한 번 읽어 준다.
 */
class Speech(context: Context) {

    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: String? = null

    /** 엔진이 끝내 준비되지 않았을 때 화면이 힌트로 넘어가게 알려 주는 길 */
    var onUnavailable: (() -> Unit)? = null

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status -> onInit(status) }
        }.onFailure { tts = null }
    }

    /** 엔진이 준비되면 속도를 맞추고, 기다리던 문장을 한 번 읽어 준다. */
    private fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            // 엔진이 없거나 깨졌으면 소리는 포기하고, 화면이 첫 글자 힌트를 열게 한다.
            runCatching { tts?.shutdown() }
            tts = null
            ready = false
            pending = null
            runCatching { onUnavailable?.invoke() }
            return
        }
        runCatching {
            ready = true
            val t = tts ?: return
            // 한국어 음성·속도 설정은 엔진마다 다를 수 있어 하나씩 조용히 시도한다.
            runCatching { t.language = Locale.KOREAN }
            runCatching { t.setSpeechRate(SPEECH_RATE) }
            runCatching { t.setPitch(1.0f) }
            val queued = pending
            pending = null
            if (!queued.isNullOrBlank()) t.speak(queued, TextToSpeech.QUEUE_FLUSH, null, utteranceId())
        }
    }

    /** 소리를 낼 수 있는 엔진이 있는지 (아직 준비 중이어도 true 로 본다) */
    val available: Boolean get() = tts != null

    /**
     * 문장을 읽어 준다.
     * @return 소리를 낼 수 있는 엔진이 있으면 true, 아예 없으면 false
     */
    fun speak(text: String): Boolean {
        val t = tts ?: return false
        if (text.isBlank()) return false
        if (!ready) {
            pending = text
            return true
        }
        val ok = runCatching { t.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId()) }.isSuccess
        return ok
    }

    /** 읽던 소리를 멈춘다. */
    fun stop() {
        pending = null
        runCatching { tts?.stop() }
    }

    /** 화면을 닫을 때 엔진을 정리한다. */
    fun shutdown() {
        pending = null
        ready = false
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
    }

    private fun utteranceId(): String = "dictation-${System.nanoTime()}"

    companion object {
        /** 천천히 또박또박 — 기본 1.0 보다 느리게 읽는다. */
        const val SPEECH_RATE = 0.8f
    }
}
