
package com.movemate.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import android.animation.ObjectAnimator
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

data class Belonging(val id: String, val name: String, val packed: Boolean)

class MainActivity : Activity() {
    private val items = mutableListOf<Belonging>()
    private lateinit var input: EditText
    private lateinit var container: LinearLayout
    private lateinit var progressText: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var heading: TextView
    private var filter = "all"

    private val prefs by lazy {
        getSharedPreferences("movemate_store", MODE_PRIVATE)
    }

    private val voiceRequest = 4107

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        input = findViewById(R.id.itemInput)
        container = findViewById(R.id.itemsContainer)
        progressText = findViewById(R.id.progressText)
        progressBar = findViewById(R.id.progressBar)
        heading = findViewById(R.id.listHeading)

        loadItems()

        findViewById<Button>(R.id.addButton).setOnClickListener {
            animateTap(it)
            addFromInput()
        }

        findViewById<Button>(R.id.voiceButton).setOnClickListener {
            animateTap(it)
            startVoiceInput()
        }

        findViewById<Button>(R.id.allTab).setOnClickListener {
            filter = "all"
            render()
        }

        findViewById<Button>(R.id.pendingTab).setOnClickListener {
            filter = "pending"
            render()
        }

        findViewById<Button>(R.id.packedTab).setOnClickListener {
            filter = "packed"
            render()
        }

        render()
    }

    private fun animateTap(view: View) {
        view.animate()
            .scaleX(0.94f)
            .scaleY(0.94f)
            .setDuration(90)
            .withEndAction {
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(120)
                    .start()
            }
            .start()
    }

    private fun addFromInput() {
        val value = input.text.toString().trim()

        if (value.isBlank()) {
            Toast.makeText(this, "Say or type an item first", Toast.LENGTH_SHORT).show()
            return
        }

        processPhrase(value)
        input.text.clear()
    }

    private fun startVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                "Say an item to add, or say which item is packed"
            )
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                Locale.getDefault().toLanguageTag()
            )
        }

        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, voiceRequest)
        } catch (_: Exception) {
            Toast.makeText(
                this,
                "Voice input unavailable. You can type instead.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    @Deprecated("Deprecated by Android, retained for compatibility")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == voiceRequest && resultCode == RESULT_OK) {
            val spoken = data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                .orEmpty()

            if (spoken.isNotBlank()) processPhrase(spoken)
        }
    }

    private fun processPhrase(raw: String) {
        val phrase = raw.trim().trimEnd('.', '!', '?')
        val lower = phrase.lowercase(Locale.ROOT)

        val packPrefixes = listOf(
            "mark ", "packed ", "pack ",
            "i packed ", "i have packed ", "collected "
        )

        val packSuffixes = listOf(
            " packed", " collected", " is done", " done"
        )

        val prefix = packPrefixes.firstOrNull { lower.startsWith(it) }
        val suffix = packSuffixes.firstOrNull { lower.endsWith(it) }

        if (prefix != null || suffix != null) {
            var target = if (prefix != null) {
                phrase.substring(prefix.length)
            } else {
                phrase.dropLast(suffix!!.length)
            }

            target = target
                .replace(Regex("(?i)\\s+as\\s+packed$"), "")
                .replace(Regex("(?i)\\s+as\\s+done$"), "")
                .trim()

            target = target
                .replace(Regex("(?i)^(.+?)\\s+packed$"), "$1")
                .trim()

            val matched = items.filter {
                it.name.equals(target, true) ||
                    it.name.contains(target, true) ||
                    target.contains(it.name, true)
            }

            if (matched.isNotEmpty()) {
                matched.forEach { updateItem(it.id, true) }
                Toast.makeText(
                    this,
                    "Marked packed: $target",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(
                    this,
                    "Couldn't find $target. Add it first.",
                    Toast.LENGTH_LONG
                ).show()
            }
        } else {
            val addText = phrase
                .replace(Regex("(?i)^add\\s+"), "")
                .trim()

            addText.split(
                Regex("\\s*,\\s*|\\s+and\\s+|\\s*&\\s*")
            )
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .forEach { name ->
                    items.add(
                        Belonging(
                            UUID.randomUUID().toString(),
                            name.replaceFirstChar { it.uppercase() },
                            false
                        )
                    )
                }

            saveItems()
            render()

            Toast.makeText(
                this,
                "Added to your shifting list",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun updateItem(id: String, packed: Boolean) {
        val index = items.indexOfFirst { it.id == id }

        if (index >= 0) {
            items[index] = items[index].copy(packed = packed)
            saveItems()
            render()
        }
    }

    private fun removeItem(id: String) {
        items.removeAll { it.id == id }
        saveItems()
        render()
    }

    private fun render() {
        container.removeAllViews()

        val total = items.size
        val packed = items.count { it.packed }
        val percent = if (total == 0) 0 else packed * 100 / total

        val oldProgress = progressBar.progress

        progressText.text = "$packed of $total packed · $percent%"

        ObjectAnimator.ofInt(
            progressBar,
            "progress",
            oldProgress,
            percent
        ).apply {
            duration = 500
            interpolator = DecelerateInterpolator()
            start()
        }

        heading.text = when (filter) {
            "pending" -> "PENDING ITEMS"
            "packed" -> "PACKED ITEMS"
            else -> "YOUR ITEMS"
        }

        val visible = items.filter {
            when (filter) {
                "pending" -> !it.packed
                "packed" -> it.packed
                else -> true
            }
        }

        if (visible.isEmpty()) {
            val empty = TextView(this).apply {
                text = when (filter) {
                    "pending" -> "Nothing pending. Nice work! 🎉"
                    "packed" -> "No packed items yet."
                    else -> "Your list is empty. Add an item or tap Speak."
                }
                textSize = 14f
                setTextColor(0xFF718078.toInt())
                setPadding(8, 22, 8, 22)
                gravity = Gravity.CENTER
            }

            container.addView(empty)
        }

        visible.forEachIndexed { index, item ->

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(10, 7, 4, 7)
                setBackgroundColor(0xFFFFFFFF.toInt())

                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )

                params.bottomMargin = dp(6)
                layoutParams = params
            }

            val check = CheckBox(this).apply {
                text = item.name
                isChecked = item.packed
                textSize = 15f
                setTextColor(0xFF203D30.toInt())

                if (item.packed) {
                    paintFlags = paintFlags or
                        android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
                }

                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                )

                setOnCheckedChangeListener { _, checked ->
                    updateItem(item.id, checked)
                }
            }

            val delete = Button(this).apply {
                text = "Delete"
                textSize = 11f
                isAllCaps = false
                minHeight = dp(36)

                setOnClickListener {
                    animateTap(this)
                    removeItem(item.id)
                }
            }

            row.addView(check)
            row.addView(delete)
            container.addView(row)

            // Slide and fade animation for each item
            row.alpha = 0f
            row.translationY = dp(18).toFloat()

            row.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(index * 45L)
                .setDuration(300)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun saveItems() {
        val array = JSONArray()

        items.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("packed", item.packed)
            })
        }

        prefs.edit()
            .putString("items", array.toString())
            .apply()
    }

    private fun loadItems() {
        items.clear()

        val raw = prefs.getString("items", "[]") ?: "[]"

        try {
            val array = JSONArray(raw)

            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)

                items.add(
                    Belonging(
                        obj.optString(
                            "id",
                            UUID.randomUUID().toString()
                        ),
                        obj.optString("name", "Unnamed item"),
                        obj.optBoolean("packed", false)
                    )
                )
            }
        } catch (_: Exception) {
            items.clear()
        }
    }
}
