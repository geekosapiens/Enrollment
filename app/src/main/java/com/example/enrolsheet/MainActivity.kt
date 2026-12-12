package com.example.enrolsheet

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : Activity() {

    private val edits = LinkedHashMap<String, EditText>()
    private lateinit var urlEdit: EditText
    private lateinit var tokenEdit: EditText
    private lateinit var status: TextView
    private val lock = Any()
    private val prefs by lazy { getSharedPreferences("enrolsheet", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        handleIntent(intent)
        syncPending()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(32))
        }
        status = TextView(this).apply { text = "Share a screenshot to this app." }
        root.addView(status)

        for (k in Parser.KEYS) {
            root.addView(TextView(this).apply { text = k; setPadding(0, dp(10), 0, 0) })
            val e = EditText(this).apply {
                inputType = InputType.TYPE_CLASS_TEXT
                setSingleLine(false)
            }
            edits[k] = e
            root.addView(e)
        }

        root.addView(Button(this).apply {
            text = "Save & send to sheet"
            setOnClickListener { saveAndSend() }
        })
        root.addView(Button(this).apply {
            text = "Retry pending"
            setOnClickListener { syncPending() }
        })

        root.addView(TextView(this).apply { text = "Settings"; setPadding(0, dp(24), 0, 0) })
        urlEdit = EditText(this).apply {
            hint = "Apps Script web app URL"
            setText(prefs.getString("url", ""))
            inputType = InputType.TYPE_TEXT_VARIATION_URI
        }
        tokenEdit = EditText(this).apply {
            hint = "Secret token"
            setText(prefs.getString("token", ""))
        }
        root.addView(urlEdit)
        root.addView(tokenEdit)

        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun handleIntent(i: Intent?) {
        if (i?.action != Intent.ACTION_SEND || i.type?.startsWith("image/") != true) return
        val uri: Uri? = if (Build.VERSION.SDK_INT >= 33)
            i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        else
            @Suppress("DEPRECATION") i.getParcelableExtra(Intent.EXTRA_STREAM)
        if (uri == null) return
        runOcr(uri)
    }

    private fun runOcr(uri: Uri) {
        status.text = "Reading screenshot…"
        try {
            val image = InputImage.fromFilePath(this, uri)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { text ->
                    val lines = text.textBlocks.flatMap { b -> b.lines }.map { it.text.trim() }
                    val parsed = Parser.parse(lines)
                    for ((k, v) in parsed) edits[k]?.setText(v)
                    val missing = parsed.filterValues { it.isBlank() }.keys
                    status.text = if (missing.isEmpty()) "Check the fields, then save."
                    else "Couldn't find: ${missing.joinToString()}. Fill in or fix, then save."
                }
                .addOnFailureListener { status.text = "OCR failed: ${it.message}" }
        } catch (e: Exception) {
            status.text = "Couldn't open image: ${e.message}"
        }
    }

    private fun saveAndSend() {
        val row = JSONObject()
        for (k in Parser.KEYS) row.put(k, edits[k]!!.text.toString().trim())
        if (row.getString("Enrolment ID").isEmpty()) {
            Toast.makeText(this, "Enrolment ID is required", Toast.LENGTH_SHORT).show()
            return
        }
        prefs.edit()
            .putString("url", urlEdit.text.toString().trim())
            .putString("token", tokenEdit.text.toString().trim())
            .apply()
        edits.values.forEach { it.setText("") }
        status.text = "Sending…"
        Thread {
            synchronized(lock) {
                val arr = JSONArray(prefs.getString("pending", "[]"))
                arr.put(row)
                prefs.edit().putString("pending", arr.toString()).apply()
                flushLocked()
            }
        }.start()
    }

    private fun syncPending() {
        Thread { synchronized(lock) { flushLocked() } }.start()
    }

    /** Must be called inside synchronized(lock). Keeps rows that fail so nothing is lost offline. */
    private fun flushLocked() {
        val url = prefs.getString("url", "") ?: ""
        val token = prefs.getString("token", "") ?: ""
        val arr = JSONArray(prefs.getString("pending", "[]"))
        val left = JSONArray()
        for (i in 0 until arr.length()) {
            val row = arr.getJSONObject(i)
            val ok = url.isNotBlank() && try {
                post(url, JSONObject(row.toString()).put("token", token).toString())
            } catch (e: Exception) { false }
            if (!ok) left.put(row)
        }
        prefs.edit().putString("pending", left.toString()).apply()
        val sent = arr.length() - left.length()
        runOnUiThread {
            status.text = "Sent: $sent · Pending: ${left.length()}" +
                if (left.length() > 0 && url.isBlank()) " (set the URL below)" else ""
        }
    }

    private fun post(url: String, body: String): Boolean {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.doOutput = true
            c.connectTimeout = 15000
            c.readTimeout = 20000
            c.instanceFollowRedirects = true
            c.setRequestProperty("Content-Type", "text/plain;charset=UTF-8")
            c.outputStream.use { it.write(body.toByteArray()) }
            val resp = (if (c.responseCode in 200..299) c.inputStream else c.errorStream)
                ?.bufferedReader()?.readText() ?: ""
            return c.responseCode in 200..299 && resp.contains("\"ok\":true")
        } finally {
            c.disconnect()
        }
    }
}
