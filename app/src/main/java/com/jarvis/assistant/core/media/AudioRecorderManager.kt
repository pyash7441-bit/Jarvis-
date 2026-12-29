package com.jarvis.assistant.core.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class RecordingState(
    val isRecording: Boolean = false,
    val filePath: String? = null,
    val elapsedSeconds: Int = 0,
    val error: String? = null
)

/**
 * Local meeting audio recorder saving `.m4a` files inside app-private storage (`filesDir/meetings`).
 * IMPORTANT: UI MUST obtain explicit confirmation that ALL participants agreed before calling start().
 */
class AudioRecorderManager(private val appContext: Context) {

    private var recorder: MediaRecorder? = null
    private var timerJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(RecordingState())
    val state: StateFlow<RecordingState> = _state.asStateFlow()

    fun start(titleHint: String = "meeting"): Result<String> {
        if (_state.value.isRecording) {
            return Result.failure(IllegalStateException("Already recording."))
        }
        return runCatching {
            val dir = File(appContext.filesDir, "meetings").apply { mkdirs() }
            val safeName = titleHint.lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifBlank { "meeting" }
            val outFile = File(dir, "${safeName}_${System.currentTimeMillis()}.m4a")

            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(64_000)
            mr.setAudioSamplingRate(22_050)
            mr.setOutputFile(outFile.absolutePath)
            mr.prepare()
            mr.start()

            recorder = mr
            _state.value = RecordingState(
                isRecording = true,
                filePath = outFile.absolutePath,
                elapsedSeconds = 0,
                error = null
            )
            timerJob?.cancel()
            timerJob = scope.launch {
                while (_state.value.isRecording) {
                    delay(1_000)
                    _state.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
                }
            }
            outFile.absolutePath
        }.onFailure { err ->
            releaseQuietly()
            _state.value = RecordingState(error = err.message ?: "Could not start recording.")
        }
    }

    fun stop(): Pair<String?, Int> {
        val path = _state.value.filePath
        val duration = _state.value.elapsedSeconds
        timerJob?.cancel()
        timerJob = null
        runCatching { recorder?.stop() }
        releaseQuietly()
        _state.value = RecordingState(isRecording = false)
        return path to duration
    }

    fun releaseQuietly() {
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
    }
}
