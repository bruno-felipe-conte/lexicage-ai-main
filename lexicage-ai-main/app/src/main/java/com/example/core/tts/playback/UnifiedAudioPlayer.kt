package com.example.core.tts.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import com.example.core.tts.SpokenWordHighlight
import com.example.core.tts.SpokenWordTiming
import com.example.core.tts.TtsAudioOutput
import com.example.data.diagnostics.AppErrorReporter
import com.example.data.diagnostics.ErrorDomain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

internal fun estimateWordTimings(text: String, totalDurationMs: Long): List<SpokenWordTiming> {
    if (text.isBlank() || totalDurationMs <= 0L) return emptyList()
    val matches = Regex("[\\p{L}\\p{N}]+(?:['’\\-][\\p{L}\\p{N}]+)*").findAll(text).toList()
    if (matches.isEmpty()) return emptyList()
    val weights = matches.map { it.value.length.coerceAtLeast(1) }
    val totalWeight = weights.sum().coerceAtLeast(1)
    var cursorMs = 0L
    return matches.mapIndexed { idx, match ->
        val sliceMs = if (idx == matches.lastIndex) {
            (totalDurationMs - cursorMs).coerceAtLeast(40L)
        } else {
            ((totalDurationMs * weights[idx]) / totalWeight).coerceAtLeast(40L)
        }
        val timing = SpokenWordTiming(
            text = match.value,
            startChar = match.range.first,
            endChar = match.range.last + 1,
            offsetMs = cursorMs,
            durationMs = sliceMs
        )
        cursorMs = (cursorMs + sliceMs).coerceAtMost(totalDurationMs)
        timing
    }
}

interface AudioPlaybackAdapter {
    suspend fun playEncodedFile(file: File, playbackSpeed: Float, applyPlayerSpeed: Boolean)
    suspend fun playRawPcm(samples: FloatArray, sampleRate: Int)
    fun currentPlaybackPositionMs(): Long = -1L
    fun totalDurationMs(): Long = -1L
    fun stopImmediate()
    fun release()
}

/**
 * Reprodutor Unificado com fila `Channel(capacity = 2)` para prefetch de frases,
 * `MediaPlayer` (com `PlaybackParams.setSpeed` para Chirp3-HD) + `AudioTrack` (PCM Piper),
 * AudioFocus (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`), receiver `ACTION_AUDIO_BECOMING_NOISY`
 * e barge-in `stopAll()` em menos de 100 ms.
 */
class UnifiedAudioPlayer(
    context: Context,
    private val adapter: AudioPlaybackAdapter = AndroidAudioPlaybackAdapter(),
    private val onStopExternalEngines: () -> Unit = {},
    private val onQueueDrained: () -> Unit = {},
    private val onPlaybackError: (Throwable) -> Unit = {},
    private val onWordHighlight: (SpokenWordHighlight?) -> Unit = {}
) {
    data class QueuedItem(
        val sequenceId: Long,
        val speed: Float,
        val synthesizer: suspend () -> TtsAudioOutput,
        val spokenText: String = "",
        val onResolvedLayer: (String) -> Unit = {},
        val onError: (Throwable) -> Unit = {}
    )

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var sessionJob: Job? = null
    private var preparedChannel: Channel<Triple<TtsAudioOutput, Float, String>>? = null
    private val pendingQueue = Channel<QueuedItem>(capacity = Channel.UNLIMITED)
    private val focusLock = Any()
    @Volatile
    private var focusGranted = false
    private val noisyReceiverRegistered = AtomicBoolean(false)

    private var audioFocusRequest: AudioFocusRequest? = null
    private val focusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        if (focusChange == AudioManager.AUDIOFOCUS_LOSS || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            stopAll()
        }
    }

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                stopAll()
            }
        }
    }

    init {
        ensureSessionPipeline()
    }

    fun registerNoisyReceiver() {
        if (noisyReceiverRegistered.compareAndSet(false, true)) {
            runCatching {
                val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    appContext.registerReceiver(becomingNoisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    @Suppress("DEPRECATION")
                    appContext.registerReceiver(becomingNoisyReceiver, filter)
                }
            }
        }
    }

    fun unregisterNoisyReceiver() {
        if (noisyReceiverRegistered.compareAndSet(true, false)) {
            runCatching { appContext.unregisterReceiver(becomingNoisyReceiver) }
        }
    }

    fun enqueue(item: QueuedItem) {
        ensureSessionPipeline()
        pendingQueue.trySend(item)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun ensureSessionPipeline() {
        if (sessionJob?.isActive == true) return
        val channel = Channel<Triple<TtsAudioOutput, Float, String>>(capacity = 2)
        preparedChannel = channel

        sessionJob = scope.launch {
            val producer = launch(Dispatchers.IO) {
                for (item in pendingQueue) {
                    if (!isActive) break
                    val output = try {
                        requestTransientAudioFocus()
                        registerNoisyReceiver()
                        item.synthesizer()
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        AppErrorReporter.report(
                            domain = ErrorDomain.SPEECH_AUDIO,
                            code = "ERR-TTS-SYNTHESIS",
                            operation = "UnifiedAudioPlayer.producer",
                            throwable = t,
                            userMessage = t.message ?: "Falha ao sintetizar áudio."
                        )
                        item.onError(t)
                        onPlaybackError(t)
                        if (channel.isEmpty && pendingQueue.isEmpty) {
                            abandonAudioFocus()
                            onQueueDrained()
                        }
                        continue
                    }
                    item.onResolvedLayer(
                        when (output) {
                            is TtsAudioOutput.EncodedFile -> output.providerTag
                            is TtsAudioOutput.RawPcm -> output.providerTag
                            is TtsAudioOutput.HandledBySystemTts -> output.providerTag
                        }
                    )
                    channel.send(Triple(output, item.speed, item.spokenText))
                }
            }

            try {
                for ((output, speed, spokenText) in channel) {
                    if (!isActive) break
                    requestTransientAudioFocus()
                    registerNoisyReceiver()
                    val highlightJob = if (spokenText.isNotBlank() && output !is TtsAudioOutput.HandledBySystemTts) {
                        launch(Dispatchers.Default) {
                            val startMs = System.currentTimeMillis()
                            var fallbackTimings: List<SpokenWordTiming>? = null
                            val knownTimings = (output as? TtsAudioOutput.EncodedFile)?.wordTimings.orEmpty()
                            while (isActive) {
                                val posMs = adapter.currentPlaybackPositionMs().takeIf { it >= 0L }
                                    ?: (System.currentTimeMillis() - startMs)
                                val timings = if (knownTimings.isNotEmpty()) {
                                    knownTimings
                                } else {
                                    if (fallbackTimings == null) {
                                        val estDur = adapter.totalDurationMs().takeIf { it > 0L }
                                            ?: if (output is TtsAudioOutput.RawPcm && output.sampleRate > 0) {
                                                ((output.samples.size * 1000L) / output.sampleRate).coerceAtLeast(300L)
                                            } else {
                                                (spokenText.length * 65L).coerceAtLeast(450L)
                                            }
                                        fallbackTimings = estimateWordTimings(spokenText, estDur)
                                    }
                                    fallbackTimings.orEmpty()
                                }
                                val match = timings.lastOrNull { posMs >= it.offsetMs }
                                    ?: timings.firstOrNull()
                                if (match != null) {
                                    onWordHighlight(SpokenWordHighlight(spokenText, match.startChar, match.endChar))
                                }
                                delay(40L)
                            }
                        }
                    } else {
                        null
                    }
                    try {
                        when (output) {
                            is TtsAudioOutput.EncodedFile -> {
                                adapter.playEncodedFile(
                                    file = output.file,
                                    playbackSpeed = speed,
                                    applyPlayerSpeed = output.applyPlayerSpeed
                                )
                            }
                            is TtsAudioOutput.RawPcm -> {
                                adapter.playRawPcm(output.samples, output.sampleRate)
                            }
                            is TtsAudioOutput.HandledBySystemTts -> {
                                output.deferredPlay?.invoke()
                            }
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        AppErrorReporter.report(
                            domain = ErrorDomain.SPEECH_AUDIO,
                            code = "ERR-TTS-PLAYBACK",
                            operation = "UnifiedAudioPlayer.consumer",
                            throwable = t,
                            userMessage = t.message ?: "Falha na reprodução do áudio."
                        )
                        onPlaybackError(t)
                    } finally {
                        highlightJob?.cancel()
                        onWordHighlight(null)
                    }
                    if (channel.isEmpty && pendingQueue.isEmpty) {
                        abandonAudioFocus()
                        onQueueDrained()
                    }
                }
            } finally {
                producer.cancel()
                abandonAudioFocus()
            }
        }
    }

    /**
     * Barge-in imediato (< 100ms): cancela sessão atual, esvazia fila/prefetch, para players e libera AudioFocus.
     */
    fun stopAll() {
        sessionJob?.cancel()
        sessionJob = null
        while (pendingQueue.tryReceive().isSuccess) {
            // drain pending
        }
        preparedChannel?.let { ch ->
            while (ch.tryReceive().isSuccess) {
                // drain prefetched
            }
            ch.close()
        }
        preparedChannel = null
        adapter.stopImmediate()
        onStopExternalEngines()
        onWordHighlight(null)
        abandonAudioFocus()
        onQueueDrained()
    }

    fun destroy() {
        stopAll()
        pendingQueue.close()
        unregisterNoisyReceiver()
        adapter.release()
    }

    @Suppress("DEPRECATION")
    private fun requestTransientAudioFocus() {
        val am = audioManager ?: return
        synchronized(focusLock) {
            if (focusGranted) return
            val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(attrs)
                    .setOnAudioFocusChangeListener(focusListener)
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                am.requestAudioFocus(
                    focusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
            focusGranted = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    @Suppress("DEPRECATION")
    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        synchronized(focusLock) {
            if (!focusGranted) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { runCatching { am.abandonAudioFocusRequest(it) } }
            } else {
                runCatching { am.abandonAudioFocus(focusListener) }
            }
            focusGranted = false
        }
    }
}

internal class AndroidAudioPlaybackAdapter : AudioPlaybackAdapter {
    private val mediaPlayerRef = AtomicReference<MediaPlayer?>(null)
    private val audioTrackRef = AtomicReference<AudioTrack?>(null)

    override fun currentPlaybackPositionMs(): Long {
        mediaPlayerRef.get()?.let { mp ->
            val pos = runCatching { if (mp.isPlaying) mp.currentPosition.toLong() else -1L }.getOrDefault(-1L)
            if (pos >= 0L) return pos
        }
        return -1L
    }

    override fun totalDurationMs(): Long {
        mediaPlayerRef.get()?.let { mp ->
            val dur = runCatching { mp.duration.toLong() }.getOrDefault(-1L)
            if (dur > 0L) return dur
        }
        return -1L
    }

    override suspend fun playEncodedFile(file: File, playbackSpeed: Float, applyPlayerSpeed: Boolean) {
        val done = CompletableDeferred<Unit>()
        var preparedPlayer: MediaPlayer? = null
        try {
            preparedPlayer = withContext(Dispatchers.IO) {
                val mp = MediaPlayer()
                try {
                    mp.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .build()
                    )
                    mp.setDataSource(file.absolutePath)
                    mp.prepare()
                    if (applyPlayerSpeed) {
                        runCatching {
                            mp.playbackParams = PlaybackParams().setSpeed(playbackSpeed.coerceIn(0.8f, 1.5f))
                        }
                    }
                    mp
                } catch (t: Throwable) {
                    runCatching { mp.release() }
                    throw t
                }
            }
            val player = preparedPlayer
            withContext(Dispatchers.Main) {
                player.setOnCompletionListener { mp ->
                    if (mediaPlayerRef.compareAndSet(mp, null)) {
                        runCatching { mp.release() }
                    }
                    done.complete(Unit)
                }
                player.setOnErrorListener { mp, what, extra ->
                    AppErrorReporter.report(
                        domain = ErrorDomain.SPEECH_AUDIO,
                        code = "ERR-TTS-MEDIAPLAYER",
                        operation = "AndroidAudioPlaybackAdapter.MediaPlayer.onError",
                        throwable = IllegalStateException("MediaPlayer error what=$what extra=$extra file=${file.name}"),
                        userMessage = "Erro ao reproduzir arquivo de áudio TTS.",
                        metadata = mapOf("what" to what.toString(), "extra" to extra.toString())
                    )
                    if (mediaPlayerRef.compareAndSet(mp, null)) {
                        runCatching { mp.release() }
                    }
                    done.completeExceptionally(
                        IllegalStateException("MediaPlayer falhou (what=$what, extra=$extra)")
                    )
                    true
                }
                mediaPlayerRef.getAndSet(player)?.let { stale ->
                    runCatching {
                        if (stale.isPlaying) stale.stop()
                    }
                    runCatching { stale.release() }
                }
                player.start()
            }
            done.await()
        } catch (ce: CancellationException) {
            preparedPlayer?.let { mp ->
                if (mediaPlayerRef.compareAndSet(mp, null) || mediaPlayerRef.get() !== mp) {
                    runCatching { mp.release() }
                }
            }
            throw ce
        } catch (e: Exception) {
            AppErrorReporter.report(
                domain = ErrorDomain.SPEECH_AUDIO,
                code = "ERR-TTS-MEDIAPLAYER",
                operation = "AndroidAudioPlaybackAdapter.playEncodedFile",
                throwable = e,
                userMessage = "Falha ao reproduzir áudio codificado TTS."
            )
            preparedPlayer?.let { mp ->
                if (mediaPlayerRef.compareAndSet(mp, null) || mediaPlayerRef.get() !== mp) {
                    runCatching { mp.release() }
                }
            }
            throw e
        }
    }

    override suspend fun playRawPcm(samples: FloatArray, sampleRate: Int) {
        if (samples.isEmpty() || sampleRate <= 0) return
        withContext(Dispatchers.IO) {
            var track: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_FLOAT
                )
                val streamBuf = (if (minBuf > 0) minBuf else 4096 * 4).coerceAtLeast(4096 * 4)

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(streamBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                audioTrackRef.set(track)
                track.play()
                val chunkSize = 2048
                var offset = 0
                while (isActive && offset < samples.size) {
                    val toWrite = minOf(chunkSize, samples.size - offset)
                    val written = track.write(samples, offset, toWrite, AudioTrack.WRITE_BLOCKING)
                    if (written <= 0) break
                    offset += written
                }
                if (isActive && offset > 0) {
                    runCatching { track.stop() }
                    val deadlineMs = System.currentTimeMillis() +
                        ((samples.size * 1000L) / sampleRate).coerceAtLeast(100L) + 1_500L
                    while (isActive && System.currentTimeMillis() < deadlineMs) {
                        val playedFrames = track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                        if (playedFrames >= offset.toLong()) break
                        delay(20L)
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppErrorReporter.report(
                    domain = ErrorDomain.SPEECH_AUDIO,
                    code = "ERR-TTS-AUDIOTRACK",
                    operation = "AndroidAudioPlaybackAdapter.playRawPcm",
                    throwable = t,
                    userMessage = "Falha no reprodutor PCM (AudioTrack)."
                )
                throw t
            } finally {
                track?.let { t ->
                    audioTrackRef.compareAndSet(t, null)
                    runCatching { t.pause() }
                    runCatching { t.flush() }
                    runCatching { t.release() }
                }
            }
        }
    }

    override fun stopImmediate() {
        mediaPlayerRef.getAndSet(null)?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.release() }
        }

        // Em AudioTrack, stopImmediate apenas pausa/para; o finally de playRawPcm possui release() exclusivo.
        audioTrackRef.get()?.let { track ->
            runCatching { track.pause() }
            runCatching { track.stop() }
        }
    }

    override fun release() {
        stopImmediate()
    }
}
