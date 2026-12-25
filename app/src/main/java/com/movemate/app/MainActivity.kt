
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
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.Color
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

data class Belonging(
    val id: String,
    val name: String,
    val packed: Boolean
)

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

        findViewById<View>(R.id.headerCard).apply {
            alpha = 0f
            translationY = dp(18).toFloat()

            animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(550)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }

        render()
    }

    private fun animateTap(view: View) {
        view.animate()
            .scaleX(0.96f)
            .scaleY(0.96f)
            .setDuration(85)
            .withEndAction {
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(130)
                    .start()
            }
            .start()
    }

    private fun addFromInput() {
        val value = input.text.toString().trim()

        if (value.isBlank()) {
            Toast.makeText(
                this,
                "Say or type an item first",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        processPhrase(value)
        input.text.clear()
    }

    private fun startVoiceInput() {
        val intent = Intent(
            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        ).apply {

            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )

            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                "Say an item to add, or say which item is packed"
            )

            putExtra(
                RecognizerIntent.EXTRA_MAX_RESULTS,
                3
            )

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
        super.onActivityResult(
            requestCode,
            resultCode,
            data
        )

        if (requestCode == voiceRequest &&
            resultCode == RESULT_OK
        ) {

            val spoken = data
                ?.getStringArrayListExtra(
                    RecognizerIntent.EXTRA_RESULTS
                )
                ?.firstOrNull()
                .orEmpty()

            if (spoken.isNotBlank()) {
                processPhrase(spoken)
            }
        }
    }

    private fun processPhrase(raw: String) {

        val phrase = raw.trim().trimEnd('.', '!', '?')
        val lower = phrase.lowercase(Locale.ROOT)

        val prefixes = listOf(
            "mark ",
            "packed ",
            "pack ",
            "i packed ",
            "i have packed ",
            "collected "
        )

        val suffixes = listOf(
            " packed",
            " collected",
            " is done",
            " done"
        )

        val prefix = prefixes.firstOrNull {
            lower.startsWith(it)
        }

        val suffix = suffixes.firstOrNull {
            lower.endsWith(it)
        }

        if (prefix != null || suffix != null) {

            var target = if (prefix != null) {
                phrase.substring(prefix.length)
            } else {
                phrase.dropLast(suffix!!.length)
            }

            target = target
                .replace(
                    Regex("(?i)\\s+as\\s+packed$"),
                    ""
                )
                .replace(
                    Regex("(?i)\\s+as\\s+done$"),
                    ""
                )
                .trim()
                .replace(
                    Regex("(?i)^(.+?)\\s+packed$"),
                    "$1"
                )
                .trim()

            val matched = items.filter {
                it.name.equals(target, true) ||
                    it.name.contains(target, true) ||
                    target.contains(it.name, true)
            }

            if (matched.isNotEmpty()) {

                matched.forEach {
                    updateItem(it.id, true, false)
                }

                saveItems()
                render()

                Toast.makeText(
                    this,
                    "Marked packed: $target",
                    Toast.LENGTH_SHORT
                ).show()

                celebrateIfComplete()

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

            val names = addText.split(
                Regex("\\s*,\\s*|\\s+and\\s+|\\s*&\\s*")
            )
                .map { it.trim() }
                .filter { it.isNotBlank() }

            names.forEach { name ->

                items.add(
                    Belonging(
                        UUID.randomUUID().toString(),
                        name.replaceFirstChar {
                            it.uppercase()
                        },
                        false
                    )
                )
            }

            saveItems()
            render()

            Toast.makeText(
                this,
                "Added ${names.size} item(s)",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun updateItem(
        id: String,
        packed: Boolean,
        shouldRender: Boolean = true
    ) {

        val index = items.indexOfFirst {
            it.id == id
        }

        if (index >= 0) {

            val wasPacked = items[index].packed

            items[index] = items[index].copy(
                packed = packed
            )

            saveItems()

            if (shouldRender) {
                render()
            }

            if (packed && !wasPacked) {
                celebrateIfComplete()
            }
        }
    }

    private fun celebrateIfComplete() {

        if (items.isNotEmpty() &&
            items.all { it.packed }
        ) {

            Toast.makeText(
                this,
                "Amazing! Everything is packed! 🎉",
                Toast.LENGTH_LONG
            ).show()

            findViewById<View>(R.id.headerCard)
                .animate()
                .scaleX(1.025f)
                .scaleY(1.025f)
                .setDuration(180)
                .withEndAction {

                    findViewById<View>(R.id.headerCard)
                        .animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(220)
                        .start()
                }
                .start()
        }
    }

    private fun removeItem(id: String) {
        items.removeAll {
            it.id == id
        }

        saveItems()
        render()
    }

    private fun render() {

        container.removeAllViews()

        val total = items.size
        val packed = items.count { it.packed }

        val percent = if (total == 0) {
            0
        } else {
            packed * 100 / total
        }

        val oldProgress = progressBar.progress

        progressText.text =
            "$packed of $total packed · $percent%"

        ObjectAnimator.ofInt(
            progressBar,
            "progress",
            oldProgress,
            percent
        ).apply {
            duration = 550
            interpolator = DecelerateInterpolator()
            start()
        }

        heading.text = when (filter) {
            "pending" -> "PENDING ITEMS"
            "packed" -> "PACKED ITEMS"
            else -> "YOUR ITEMS"
        }

        updateTabStyles()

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
                    "pending" ->
                        "🎉  Nothing pending. Nice work!"

                    "packed" ->
                        "Your packed items will appear here."

                    else ->
                        "🧳  Your list is empty. Add an item or tap Speak."
                }

                textSize = 14f

                setTextColor(
                    Color.parseColor("#85839A")
                )

                setPadding(
                    dp(12),
                    dp(25),
                    dp(12),
                    dp(25)
                )

                gravity = Gravity.CENTER

                background = rounded(
                    "#FFFFFF",
                    18
                )
            }

            container.addView(empty)
            return
        }

        visible.forEachIndexed { index, item ->

            val row = LinearLayout(this).apply {

                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL

                setPadding(
                    dp(12),
                    dp(9),
                    dp(8),
                    dp(9)
                )

                background = getDrawable(
                    R.drawable.bg_item_card
                )

                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )

                params.bottomMargin = dp(9)
                layoutParams = params

                elevation = dp(2).toFloat()
            }

            val check = CheckBox(this).apply {

                text = item.name
                isChecked = item.packed

                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD

                setTextColor(
                    if (item.packed) {
                        Color.parseColor("#9A98A8")
                    } else {
                        Color.parseColor("#302D47")
                    }
                )

                if (item.packed) {
                    paintFlags =
                        paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                }

                buttonTintList = ColorStateList.valueOf(
                    if (item.packed) {
                        Color.parseColor("#43C99B")
                    } else {
                        Color.parseColor("#795CE8")
                    }
                )

                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                )

                setOnCheckedChangeListener { _, checked ->

                    animateTap(row)
                    updateItem(item.id, checked)
                }
            }

            val delete = Button(this).apply {

                text = "Remove"
                textSize = 11f
                isAllCaps = false

                minHeight = dp(36)
                minWidth = dp(0)

                setPadding(
                    dp(10),
                    0,
                    dp(10),
                    0
                )

                setTextColor(
                    Color.parseColor("#E35F70")
                )

                background = getDrawable(
                    R.drawable.bg_delete
                )

                setOnClickListener {

                    animateTap(this)

                    row.animate()
                        .alpha(0f)
                        .translationX(dp(30).toFloat())
                        .setDuration(160)
                        .withEndAction {
                            removeItem(item.id)
                        }
                        .start()
                }
            }

            row.addView(check)
            row.addView(delete)

            container.addView(row)

            row.alpha = 0f
            row.translationY = dp(16).toFloat()

            row.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(index * 45L)
                .setDuration(300)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
    }

    private fun updateTabStyles() {

        val ids = listOf(
            R.id.allTab,
            R.id.pendingTab,
            R.id.packedTab
        )

        val values = listOf(
            "all",
            "pending",
            "packed"
        )

        ids.forEachIndexed { index, id ->

            val button = findViewById<Button>(id)

            val selected = filter == values[index]

            button.background = getDrawable(
                if (selected) {
                    R.drawable.bg_tab_selected
                } else {
                    android.R.color.transparent
                }
            )

            button.setTextColor(
                if (selected) {
                    Color.parseColor("#7257E8")
                } else {
                    Color.parseColor("#77738C")
                }
            )

            button.animate()
                .scaleX(if (selected) 1f else 0.98f)
                .scaleY(if (selected) 1f else 0.98f)
                .setDuration(120)
                .start()
        }
    }

    private fun rounded(
        color: String,
        radiusDp: Int
    ): GradientDrawable {

        return GradientDrawable().apply {
            setColor(Color.parseColor(color))
            cornerRadius = dp(radiusDp).toFloat()
        }
    }

    private fun dp(value: Int): Int {
        return (
            value * resources.displayMetrics.density
        ).toInt()
    }

    private fun saveItems() {

        val array = JSONArray()

        items.forEach { item ->

            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("packed", item.packed)
                }
            )
        }

        prefs.edit()
            .putString("items", array.toString())
            .apply()
    }

    private fun loadItems() {

        items.clear()

        val raw = prefs.getString(
            "items",
            "[]"
        ) ?: "[]"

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
                        obj.optString(
                            "name",
                            "Unnamed item"
                        ),
                        obj.optBoolean(
                            "packed",
                            false
                        )
                    )
                )
            }

        } catch (_: Exception) {
            items.clear()
        }
    }
}
