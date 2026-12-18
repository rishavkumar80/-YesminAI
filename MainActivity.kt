package com.yesmin.ai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {
    private lateinit var page: LinearLayout
    private lateinit var transcript: TextView
    private lateinit var prompt: EditText
    private lateinit var tts: TextToSpeech
    private val prefs by lazy { getSharedPreferences("yesmin_settings", MODE_PRIVATE) }
    private val client = OkHttpClient.Builder()
        .callTimeout(45, TimeUnit.SECONDS)
        .build()
    private val history = JSONArray()
    private var currentScreen = "home"

    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) listen() else toast("Microphone permission is needed for voice input.")
    }
    private val speechResult = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val words = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!words.isNullOrBlank()) {
                if (::prompt.isInitialized) prompt.setText(words)
                handleCommand(words)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        showHome()
    }

    private fun root(title: String): LinearLayout {
        currentScreen = title
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            setBackgroundColor(Color.rgb(5, 8, 22))
        }
        val heading = TextView(this).apply {
            text = title
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(103, 232, 249))
            setPadding(0, dp(8), 0, dp(12))
        }
        outer.addView(heading)
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        nav.addView(actionButton("HOME") { showHome() }, weighted())
        nav.addView(actionButton("CODING") { showCoding() }, weighted())
        nav.addView(actionButton("APPS") { showApps() }, weighted())
        nav.addView(actionButton("SETTINGS") { showSettings() }, weighted())
        outer.addView(nav)
        return outer
    }

    private fun showHome() {
        val box = root("YESMIN AI")
        val tagline = label("Your personal AI assistant • Hindi + English", 13f, 0xFF9FB4D9.toInt())
        box.addView(tagline)
        val core = TextView(this).apply {
            text = "◉"
            textSize = 92f
            gravity = Gravity.CENTER
            setTextColor(0xFF60A5FA.toInt())
            setPadding(0, dp(16), 0, dp(16))
        }
        box.addView(core)
        transcript = TextView(this).apply {
            text = "Namaste! Main Yesmin hoon. Aap kya karna chahenge?"
            textSize = 16f
            setTextColor(Color.WHITE)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = getDrawable(R.drawable.yesmin_bg)
        }
        val scroll = ScrollView(this).apply { addView(transcript) }
        box.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        prompt = EditText(this).apply {
            hint = "Type a message or command..."
            setHintTextColor(0xFF8797B8.toInt())
            setTextColor(Color.WHITE)
            setSingleLine(false)
            minLines = 1
            maxLines = 4
        }
        box.addView(prompt)
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(actionButton("🎙 SPEAK") { requestMic() }, weighted())
        actions.addView(actionButton("SEND") { handleCommand(prompt.text.toString()) }, weighted())
        box.addView(actions)
        setContentView(box)
    }

    private fun showCoding() {
        val box = root("CODING WORKSPACE")
        box.addView(label("Ask Gemini to generate, explain or debug code.", 14f))
        val task = EditText(this).apply {
            hint = "Example: Create a simple HTML calculator"
            minLines = 3
            setTextColor(Color.WHITE)
            setHintTextColor(0xFF8797B8.toInt())
        }
        box.addView(task)
        val result = TextView(this).apply {
            text = "Generated code will appear here."
            textSize = 13f
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = getDrawable(R.drawable.yesmin_bg)
        }
        val scroll = ScrollView(this).apply { addView(result) }
        box.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        box.addView(actionButton("GENERATE CODE") {
            val question = task.text.toString().trim()
            if (question.isNotEmpty()) callGemini(
                "You are a coding assistant. Provide correct, complete code and explain how to use it. User request: $question",
                onAnswer = { result.text = it }
            )
        })
        box.addView(actionButton("COPY CODE") {
            val clip = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clip.setPrimaryClip(android.content.ClipData.newPlainText("YESMIN code", result.text))
            toast("Copied.")
        })
        box.addView(actionButton("SAVE AS TXT") { saveText(result.text) })
        setContentView(box)
    }

    private fun showApps() {
        val box = root("APP LAUNCHER")
        box.addView(label("Choose an installed app to open.", 14f))
        box.addView(actionButton("CHOOSE INSTALLED APP") { showInstalledApps() })
        box.addView(actionButton("OPEN YOUTUBE") { openYouTube("") })
        box.addView(actionButton("OPEN ANDROID SETTINGS") {
            startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
        })
        setContentView(box)
    }

    private fun showSettings() {
        val box = root("YESMIN SETTINGS")
        box.addView(label("Gemini API key", 14f))
        val keyField = EditText(this).apply {
            hint = "Paste your Gemini API key"
            setText(prefs.getString("api_key", ""))
            setTextColor(Color.WHITE)
            setHintTextColor(0xFF8797B8.toInt())
        }
        box.addView(keyField)
        val modelField = EditText(this).apply {
            hint = "Gemini model (default: gemini-2.0-flash)"
            setText(prefs.getString("model", "gemini-2.0-flash"))
            setTextColor(Color.WHITE)
            setHintTextColor(0xFF8797B8.toInt())
        }
        box.addView(modelField)
        val language = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("Hindi", "English"))
            setSelection(if (prefs.getString("language", "Hindi") == "English") 1 else 0)
        }
        box.addView(label("Assistant language", 14f))
        box.addView(language)
        val speed = SeekBar(this).apply {
            max = 15
            progress = prefs.getInt("speech_speed", 10)
        }
        box.addView(label("Speech speed", 14f))
        box.addView(speed)
        box.addView(actionButton("SAVE SETTINGS") {
            prefs.edit()
                .putString("api_key", keyField.text.toString().trim())
                .putString("model", modelField.text.toString().trim().ifBlank { "gemini-2.0-flash" })
                .putString("language", language.selectedItem.toString())
                .putInt("speech_speed", speed.progress.coerceAtLeast(1))
                .apply()
            applyVoiceSettings()
            toast("Settings saved on this device.")
        })
        box.addView(actionButton("TEST GEMINI CONNECTION") {
            prefs.edit().putString("api_key", keyField.text.toString().trim())
                .putString("model", modelField.text.toString().trim().ifBlank { "gemini-2.0-flash" }).apply()
            callGemini("Reply only: Gemini connection successful.", onAnswer = { toast(it) })
        })
        box.addView(label("Privacy: this prototype stores the API key in local app preferences. For a public app, use a secure backend proxy and never embed a shared key in an APK.", 12f, 0xFFFFD38A.toInt()))
        setContentView(box)
    }

    private fun handleCommand(raw: String) {
        val text = raw.trim()
        if (text.isBlank()) return
        when {
            text.contains("youtube", true) || text.contains("play", true) ||
                text.contains("song", true) || text.contains("गाना") || text.contains("चलाओ") ->
                openYouTube(text)
            text.contains("whatsapp", true) -> launchPackage("com.whatsapp")
            text.contains("chrome", true) -> launchPackage("com.android.chrome")
            text.contains("settings", true) || text.contains("सेटिंग", true) ->
                startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
            text.contains("open app", true) || text.contains("apps", true) -> showInstalledApps()
            else -> {
                if (currentScreen != "YESMIN AI") showHome()
                transcript.text = "You: $text\n\nYesmin: Thinking..."
                callGemini(text) { answer ->
                    transcript.text = "You: $text\n\nYesmin: $answer"
                    speak(answer)
                }
            }
        }
    }

    private fun openYouTube(command: String) {
        val cleaned = command.replace(Regex("(?i)yesmin|youtube|play|song|music|गाना|चलाओ|बजाओ"), "").trim()
        val search = cleaned.ifBlank { "" }
        val uri = if (search.isBlank()) Uri.parse("https://www.youtube.com/")
            else Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(search)}")
        startActivity(Intent(Intent.ACTION_VIEW, uri))
        speak(if (search.isBlank()) "YouTube khol diya hai." else "YouTube par $search search kar diya hai.")
    }

    private fun launchPackage(pkg: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent == null) toast("This app is not installed.")
        else startActivity(intent)
    }

    private fun showInstalledApps() {
        val apps = packageManager.getInstalledApplications(PackageManager.MATCH_ALL)
            .filter { packageManager.getLaunchIntentForPackage(it.packageName) != null }
            .sortedBy { packageManager.getApplicationLabel(it).toString() }
        val names = apps.map { packageManager.getApplicationLabel(it).toString() }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Installed apps").setItems(names) { _, index ->
            packageManager.getLaunchIntentForPackage(apps[index].packageName)?.let { startActivity(it) }
        }.setNegativeButton("Cancel", null).show()
    }

    private fun callGemini(question: String, onAnswer: (String) -> Unit) {
        val key = prefs.getString("api_key", "").orEmpty()
        if (key.isBlank()) {
            onAnswer("Please add your Gemini API key in SETTINGS first.")
            return
        }
        val model = prefs.getString("model", "gemini-2.0-flash").orEmpty()
        val language = prefs.getString("language", "Hindi").orEmpty()
        val fullPrompt = "You are Yesmin, a friendly and respectful female-voiced personal AI assistant. " +
            "Reply in $language unless the user requests another language. Do not claim to be human. " +
            "Be helpful, concise and safe. $question"
        lifecycleScope.launch {
            try {
                val answer = withContext(Dispatchers.IO) {
                    val contents = JSONObject().put("contents", JSONArray().put(
                        JSONObject().put("role", "user").put("parts",
                            JSONArray().put(JSONObject().put("text", fullPrompt)))
                    ))
                    val request = Request.Builder()
                        .url("https://generativelanguage.googleapis.com/v1beta/models/${Uri.encode(model)}:generateContent")
                        .addHeader("x-goog-api-key", key)
                        .post(contents.toString().toRequestBody("application/json".toMediaType()))
                        .build()
                    client.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        if (!response.isSuccessful) throw Exception("HTTP ${response.code}: ${body.take(500)}")
                        val json = JSONObject(body)
                        json.getJSONArray("candidates").getJSONObject(0)
                            .getJSONObject("content").getJSONArray("parts")
                            .getJSONObject(0).getString("text")
                    }
                }
                onAnswer(answer)
            } catch (e: Exception) {
                onAnswer("Gemini connection failed: ${e.message ?: "Unknown error"}")
            }
        }
    }

    private fun requestMic() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
            listen() else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun listen() {
        val locale = if (prefs.getString("language", "Hindi") == "English") "en-US" else "hi-IN"
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Yesmin")
        }
        try { speechResult.launch(intent) }
        catch (_: Exception) { toast("Speech recognition service is unavailable.") }
    }

    private fun speak(text: String) {
        if (::tts.isInitialized) {
            tts.stop()
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "yesmin_speech")
        }
    }

    private fun applyVoiceSettings() {
        if (!::tts.isInitialized) return
        val lang = if (prefs.getString("language", "Hindi") == "English") Locale.US else Locale("hi", "IN")
        tts.language = lang
        tts.setSpeechRate((prefs.getInt("speech_speed", 10).coerceAtLeast(1) / 10f).coerceIn(0.5f, 1.5f))
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) applyVoiceSettings()
    }

    private fun saveText(content: String) {
        val name = "yesmin_code_${System.currentTimeMillis()}.txt"
        try {
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name)
                put(android.provider.MediaStore.Downloads.MIME_TYPE, "text/plain")
            }
            val uri = contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
            toast(if (uri != null) "Saved in Downloads/$name" else "Could not save file.")
        } catch (e: Exception) { toast("Save failed: ${e.message}") }
    }

    private fun actionButton(text: String, action: () -> Unit) = Button(this).apply {
        this.text = text
        isAllCaps = false
        setOnClickListener { action() }
    }

    private fun label(text: String, size: Float, color: Int = Color.WHITE) = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(color)
        setPadding(0, dp(7), 0, dp(7))
    }

    private fun weighted() = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    override fun onDestroy() {
        if (::tts.isInitialized) { tts.stop(); tts.shutdown() }
        super.onDestroy()
    }
}
