package com.movemate.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.*
import android.animation.ObjectAnimator
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.Color
import android.content.res.ColorStateList
import android.text.InputType
import java.util.Locale
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import android.view.Window
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : Activity() {

    private lateinit var snapshot: MoveMateSnapshot

    private lateinit var input: EditText
    private lateinit var container: LinearLayout
    private lateinit var progressText: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var heading: TextView
    private lateinit var roommateSpinner: Spinner
    private lateinit var roommateProgress: TextView

    private var filter = "all"
    private var section = "personal"
    private var spinnerReady = false

    private val voiceRequest = 4107

    private val selectedRoommateId: String
        get() = snapshot.selectedRoommateId

    private val visibleOwnerId: String
        get() = if (section == "shared") {
            MoveMateStore.SHARED_OWNER
        } else {
            selectedRoommateId
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
// Status bar colour and white icons
    window.statusBarColor = Color.rgb(91, 63, 180)

    WindowCompat.getInsetsController(
        window,
        window.decorView
    ).isAppearanceLightStatusBars = false
val root = findViewById<View>(android.R.id.content)

ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
    val systemBars = insets.getInsets(
        WindowInsetsCompat.Type.systemBars()
    )

    view.setPadding(
        view.paddingLeft,
        systemBars.top,
        view.paddingRight,
        systemBars.bottom
    )

    insets
}

        input = findViewById(R.id.itemInput)
        container = findViewById(R.id.itemsContainer)
        progressText = findViewById(R.id.progressText)
        progressBar = findViewById(R.id.progressBar)
        heading = findViewById(R.id.listHeading)
        roommateSpinner = findViewById(R.id.roommateSpinner)
        roommateProgress = findViewById(R.id.roommateProgress)

        snapshot = MoveMateStore.load(this)

        setupRoommateSelector()

        findViewById<Button>(R.id.addRoommateButton)
            .setOnClickListener {
                animateTap(it)
                showAddRoommateDialog()
            }

        findViewById<Button>(R.id.personalTab)
            .setOnClickListener {
                section = "personal"
                filter = "all"
                render()
            }

        findViewById<Button>(R.id.sharedTab)
            .setOnClickListener {
                section = "shared"
                filter = "all"
                render()
            }

        findViewById<Button>(R.id.addButton)
            .setOnClickListener {
                animateTap(it)
                addFromInput()
            }

        findViewById<Button>(R.id.voiceButton)
            .setOnClickListener {
                animateTap(it)
                startVoiceInput()
            }

        findViewById<Button>(R.id.allTab)
            .setOnClickListener {
                filter = "all"
                render()
            }

        findViewById<Button>(R.id.pendingTab)
            .setOnClickListener {
                filter = "pending"
                render()
            }

        findViewById<Button>(R.id.packedTab)
            .setOnClickListener {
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

    private fun setupRoommateSelector() {
        val names = snapshot.roommates.map { it.name }

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            names
        )

        adapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )

        roommateSpinner.adapter = adapter

        val position = snapshot.roommates.indexOfFirst {
            it.id == selectedRoommateId
        }.coerceAtLeast(0)

        roommateSpinner.setSelection(position, false)

        roommateSpinner.onItemSelectedListener =
            object : android.widget.AdapterView.OnItemSelectedListener {

                override fun onNothingSelected(
                    parent: android.widget.AdapterView<*>?
                ) = Unit

                override fun onItemSelected(
                    parent: android.widget.AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    if (!spinnerReady) {
                        spinnerReady = true
                        return
                    }

                    if (position in snapshot.roommates.indices) {
                        snapshot = snapshot.copy(
                            selectedRoommateId =
                                snapshot.roommates[position].id
                        )

                        save()
                        section = "personal"
                        filter = "all"
                        render()
                    }
                }
            }
    }

    private fun refreshRoommateSelector() {
        spinnerReady = false

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            snapshot.roommates.map { it.name }
        )

        adapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )

        roommateSpinner.adapter = adapter

        val position = snapshot.roommates.indexOfFirst {
            it.id == selectedRoommateId
        }.coerceAtLeast(0)

        roommateSpinner.setSelection(position, false)
    }

    private fun showAddRoommateDialog() {
        val nameInput = EditText(this).apply {
            hint = "Enter roommate name"
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_CAP_WORDS
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }

        AlertDialog.Builder(this)
            .setTitle("Add a roommate")
            .setMessage("Create a personal checklist for this person.")
            .setView(nameInput)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Add") { _, _ ->
                val name = nameInput.text.toString().trim()

                if (name.isBlank()) {
                    Toast.makeText(
                        this,
                        "Please enter a name",
                        Toast.LENGTH_SHORT
                    ).show()
                } else if (snapshot.roommates.any {
                        it.name.equals(name, true)
                    }) {
                    Toast.makeText(
                        this,
                        "This roommate already exists",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    val roommate = MoveMateRoommate(
                        MoveMateStore.newId(),
                        name
                    )

                    snapshot.roommates.add(roommate)
                    snapshot = snapshot.copy(
                        selectedRoommateId = roommate.id
                    )

                    save()
                    refreshRoommateSelector()
                    section = "personal"
                    filter = "all"
                    render()

                    Toast.makeText(
                        this,
                        "$name added successfully!",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .show()
    }

    private fun save() {
        MoveMateStore.save(this, snapshot)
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
                "Say an item to add or say which item is packed"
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
                "Voice input unavailable. Type instead.",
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
            "i have packed ",
            "i packed ",
            "mark ",
            "packed ",
            "pack ",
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
            val target = if (prefix != null) {
                phrase.substring(prefix.length).trim()
            } else {
                phrase.dropLast(suffix!!.length).trim()
            }

            val matched = snapshot.items.filter {
                it.ownerId == visibleOwnerId &&
                    (
                        it.name.equals(target, true) ||
                        it.name.contains(target, true) ||
                        target.contains(it.name, true)
                    )
            }

            if (matched.isNotEmpty()) {
                matched.forEach { item ->
                    updateItem(item.id, true, false)
                }

                save()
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
                    "Couldn't find $target in this list. Add it first.",
                    Toast.LENGTH_LONG
                ).show()
            }

        } else {
            val addText = phrase
                .replace(Regex("(?i)^add\\s+"), "")
                .trim()

            val names = addText.split(
                Regex("\\s*,\\s*|\\s+and\\s+|\\s*&\\s*")
            ).map { it.trim() }.filter { it.isNotBlank() }

            names.forEach { name ->
                snapshot.items.add(
                    MoveMateItem(
                        MoveMateStore.newId(),
                        name.replaceFirstChar { it.uppercase() },
                        false,
                        visibleOwnerId
                    )
                )
            }

            save()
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
        val index = snapshot.items.indexOfFirst {
            it.id == id
        }

        if (index >= 0) {
            val old = snapshot.items[index]

            snapshot.items[index] = old.copy(
                packed = packed
            )

            save()

            if (shouldRender) {
                render()
            }

            if (packed && !old.packed) {
                celebrateIfComplete()
            }
        }
    }

    private fun removeItem(id: String) {
        snapshot.items.removeAll { it.id == id }
        save()
        render()
    }

    private fun celebrateIfComplete() {
        val visibleItems = snapshot.items.filter {
            it.ownerId == visibleOwnerId
        }

        if (visibleItems.isNotEmpty() &&
            visibleItems.all { it.packed }
        ) {
            Toast.makeText(
                this,
                "Amazing! This list is fully packed! 🎉",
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

    private fun render() {
        container.removeAllViews()

        val total = snapshot.items.size
        val packed = snapshot.items.count { it.packed }

        val percent = if (total == 0) 0 else packed * 100 / total

        progressText.text =
            "$packed of $total packed · $percent%"

        ObjectAnimator.ofInt(
            progressBar,
            "progress",
            progressBar.progress,
            percent
        ).apply {
            duration = 500
            interpolator = DecelerateInterpolator()
            start()
        }

        val selectedName = snapshot.roommates.firstOrNull {
            it.id == selectedRoommateId
        }?.name ?: "Roommate"

        heading.text = if (section == "shared") {
            "SHARED HOUSEHOLD ITEMS"
        } else {
            "$selectedName's ITEMS"
        }

        findViewById<Button>(R.id.personalTab).apply {
            background = if (section == "personal") {
                getDrawable(R.drawable.bg_tab_selected)
            } else null
        }

        findViewById<Button>(R.id.sharedTab).apply {
            background = if (section == "shared") {
                getDrawable(R.drawable.bg_tab_selected)
            } else null
        }

        updateFilterStyles()
        updateRoommateProgress()

        val visible = snapshot.items.filter {
            it.ownerId == visibleOwnerId &&
                when (filter) {
                    "pending" -> !it.packed
                    "packed" -> it.packed
                    else -> true
                }
        }

        if (visible.isEmpty()) {
            val empty = TextView(this).apply {
                text = when {
                    section == "shared" ->
                        "🏠 No shared items yet. Add your household belongings."

                    filter == "pending" ->
                        "🎉 Nothing pending. Nice work!"

                    filter == "packed" ->
                        "Your packed items will appear here."

                    else ->
                        "🧳 Your list is empty. Add an item or tap Speak."
                }

                textSize = 14f
                setTextColor(Color.parseColor("#85839A"))
                setPadding(dp(12), dp(25), dp(12), dp(25))
                gravity = Gravity.CENTER
                background = getDrawable(R.drawable.bg_input_card)
            }

            container.addView(empty)
            return
        }

        visible.forEachIndexed { index, item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(9), dp(8), dp(9))
                background = getDrawable(R.drawable.bg_item_card)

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

                isChecked = item.packed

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
                setPadding(dp(10), 0, dp(10), 0)
                setTextColor(Color.parseColor("#E35F70"))
                background = getDrawable(R.drawable.bg_delete)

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
                .setStartDelay(index * 40L)
                .setDuration(300)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
    }

    private fun updateFilterStyles() {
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

            button.background = if (selected) {
                getDrawable(R.drawable.bg_tab_selected)
            } else {
                null
            }

            button.setTextColor(
                if (selected) {
                    Color.parseColor("#7257E8")
                } else {
                    Color.parseColor("#77738C")
                }
            )
        }
    }

    private fun updateRoommateProgress() {
        val lines = mutableListOf<String>()

        snapshot.roommates.forEach { roommate ->
            val theirItems = snapshot.items.filter {
                it.ownerId == roommate.id
            }

            val packed = theirItems.count { it.packed }

            lines.add(
                "${roommate.name}: $packed/${theirItems.size} packed"
            )
        }

        val sharedItems = snapshot.items.filter {
            it.ownerId == MoveMateStore.SHARED_OWNER
        }

        val sharedPacked = sharedItems.count { it.packed }

        lines.add(
            "Shared household: $sharedPacked/${sharedItems.size} packed"
        )

        roommateProgress.text =
            "ROOMMATE PROGRESS\n\n" + lines.joinToString("\n")
    }

    private fun dp(value: Int): Int {
        return (
            value * resources.displayMetrics.density
        ).toInt()
    }
}
