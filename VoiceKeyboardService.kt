package com.example.voicetextime
import android.inputmethodservice.InputMethodService
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.InputConnection
import android.widget.Button
import android.widget.ProgressBar
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

interface GroqApiService {
    @Multipart
    @POST("audio/transcriptions")
    suspend fun transcribeAudio(
        @Header("Authorization") authorization: String,
        @Part audio: MultipartBody.Part
    ): TranscriptionResponse
}

data class TranscriptionResponse(
    val text: String
)
class VoiceKeyboardService : InputMethodService() {

    private val TAG = "VoiceKeyboardService"
    private var mediaRecorder: MediaRecorder? = null
    private lateinit var outputFile: File
    private var isRecording = false
    private lateinit var voiceButton: Button
    private lateinit var progressBar: ProgressBar

    // API client setup
    private val client = OkHttpClient.Builder()
        .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY })
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    // Replace with your Groq API Key
    private val groqApiKey = "YOUR_GROQ_API_KEY"

    // Retrofit instance for Groq API
    private val retrofit = Retrofit.Builder()
        .baseUrl("https://api.groq.com/openai/v1/")
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    private val groqApiService: GroqApiService = retrofit.create(GroqApiService::class.java)

    // Coroutine scope for managing background tasks
    private val serviceJob = Job()
    private val coroutineScope = CoroutineScope(Dispatchers.IO + serviceJob)

    override fun onCreateInputView(): View {
        val keyboardView = LayoutInflater.from(this).inflate(R.layout.keyboard_layout, null)
        voiceButton = keyboardView.findViewById(R.id.voice_button)
        progressBar = keyboardView.findViewById(R.id.progress_bar)
        setupButtonListeners()
        return keyboardView
    }

    private fun setupButtonListeners() {
        voiceButton.setOnTouchListener { view, event ->
            view.onTouchEvent(event)
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    startRecording()
                    true
                }
                android.view.MotionEvent.ACTION_UP -> {
                    // Change this line to call the correct function
                    stopRecordingAndTranscribe()
                    view.performClick()
                    true
                }
                else -> false
            }
        }
    }

    // This is the correct startRecording() function
    private fun startRecording() {
        if (isRecording) {
            return
        }

        // Set up MediaRecorder
        mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            MediaRecorder()
        }

        // Prepare the output file
        outputFile = File(externalCacheDir, "audio_record.mp4")

        mediaRecorder?.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setOutputFile(outputFile.absolutePath)

            try {
                prepare()
                start()
                isRecording = true
                Log.d(TAG, "Recording started.")
                updateUiForRecording(true)
            } catch (e: IOException) {
                Log.e(TAG, "MediaRecorder prepare() failed", e)
                Toast.makeText(this@VoiceKeyboardService, "Recording failed: ${e.message}", Toast.LENGTH_SHORT).show()
                // The fix is here: call the correct function
                stopRecordingAndTranscribe()
            }
        }
    }

    private fun stopRecordingAndTranscribe() {
        if (!isRecording) {
            return
        }

        mediaRecorder?.apply {
            try {
                stop()
                reset()
                release()
                Log.d(TAG, "Recording stopped.")
                updateUiForRecording(false)
                transcribeAudio()
            } catch (e: Exception) {
                Log.e(TAG, "MediaRecorder stop() failed", e)
                Toast.makeText(this@VoiceKeyboardService, "Stop recording failed: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                mediaRecorder = null
                isRecording = false
            }
        }
    }

    private fun transcribeAudio() {
        if (!outputFile.exists() || outputFile.length() == 0L) {
            Log.e(TAG, "Audio file does not exist or is empty.")
            Toast.makeText(this, "Audio file is empty. Please try again.", Toast.LENGTH_SHORT).show()
            return
        }

        updateUiForProcessing(true)

        coroutineScope.launch {
            try {
                // Create a multipart body part for the audio file
                val requestBody = outputFile.asRequestBody("audio/mp4".toMediaTypeOrNull())
                val audioPart = MultipartBody.Part.createFormData("file", outputFile.name, requestBody)

                // Make the API call
                val response = groqApiService.transcribeAudio(
                    authorization = "Bearer $groqApiKey",
                    audio = audioPart
                )

                Log.d(TAG, "Transcription result: ${response.text}")

                with(Dispatchers.Main) {
                    insertText(response.text)
                }

            } catch (e: Exception) {
                Log.e(TAG, "Transcription failed", e)
                with(Dispatchers.Main) {
                    Toast.makeText(this@VoiceKeyboardService, "Transcription failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            } finally {
                // Clean up temporary file and update UI
                outputFile.delete()
                with(Dispatchers.Main) {
                    updateUiForProcessing(false)
                }
            }
        }
    }

    private fun insertText(text: String) {
        val inputConnection: InputConnection? = currentInputConnection
        if (inputConnection != null) {
            // Commit the text to the current input field
            inputConnection.commitText(text, 1)
            Toast.makeText(this, "Text inserted.", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "No active input field.", Toast.LENGTH_SHORT).show()
        }
    }

    // UI update functions
    private fun updateUiForRecording(isRecording: Boolean) {
        if (isRecording) {
            voiceButton.text = "Recording..."
            voiceButton.backgroundTintList = resources.getColorStateList(android.R.color.holo_red_light, theme)
        } else {
            voiceButton.text = "Hold to Speak"
            voiceButton.backgroundTintList = resources.getColorStateList(android.R.color.holo_blue_light, theme)
        }
    }

    private fun updateUiForProcessing(isProcessing: Boolean) {
        if (isProcessing) {
            voiceButton.visibility = View.GONE
            progressBar.visibility = View.VISIBLE
        } else {
            voiceButton.visibility = View.VISIBLE
            progressBar.visibility = View.GONE
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceJob.cancel()
    }
}
