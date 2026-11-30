package de.marween.gta6wiki

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.HorizontalScrollView
import android.widget.ImageView
import java.io.File
import java.net.URLEncoder
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

/** Farben im Vice-City-Look */
object C {
    val BG = Color.parseColor("#120A1F")
    val CARD = Color.parseColor("#1F1433")
    val CARD2 = Color.parseColor("#2A1B45")
    val PINK = Color.parseColor("#FF3FA4")
    val PINK_DARK = Color.parseColor("#8E1F5C")
    val ORANGE = Color.parseColor("#FF9A3C")
    val TEAL = Color.parseColor("#3FE0D0")
    val GREEN = Color.parseColor("#4CE68A")
    val TEXT = Color.parseColor("#F5ECFF")
    val DIM = Color.parseColor("#A897C2")
}

class MainActivity : Activity() {

    private lateinit var store: Store
    private lateinit var data: WikiData

    /** Ein Bildschirm: Schlüssel (für Scroll-Position) + Bau-Funktion */
    private class Screen(val key: String, val render: () -> View)

    private val stack = ArrayList<Screen>()
    private val scrollPos = HashMap<String, Int>()
    private var currentScroll: ScrollView? = null

    private var homeQuery = ""
    private val catFilter = HashMap<String, String>()
    private var onlyOpen = false

    /** Für welchen Eintrag gerade ein Screenshot ausgewählt wird */
    private var pendingShotId: String? = null

    companion object {
        private const val REQ_SHOT = 41
        const val PAD_IMG = "controller_bild"
        const val MAP_IMG = "karten_bild"
        const val MAP_URL = "https://www.gtabase.com/gta-6/map/"
        /** In diesen Bereichen gibt es den Knopf „Bilder im Netz ansehen“ */
        private val IMAGE_CATS = setOf("figuren", "regionen", "fundorte", "sammeln", "aktiv", "ultimate")
        /** In diesen Bereichen gibt es den Link zur interaktiven Karte */
        private val MAP_CATS = setOf("regionen", "fundorte", "sammeln", "aktiv")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        data = Repo.load(this)
        pendingShotId = savedInstanceState?.getString("pendingShot")
        push(Screen("home") { homeView() })

        // einmal am Tag still nach neuen Inhalten schauen
        if (System.currentTimeMillis() - store.lastUpdateCheck > 24L * 60 * 60 * 1000) {
            runUpdate(silent = true)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        pendingShotId?.let { outState.putString("pendingShot", it) }
    }

    // ------------------------------------------------------------------
    // Navigation
    // ------------------------------------------------------------------

    private fun push(s: Screen) {
        stack.lastOrNull()?.let { saveScroll(it.key) }
        stack.add(s)
        show()
    }

    private fun saveScroll(key: String) {
        currentScroll?.let { scrollPos[key] = it.scrollY }
    }

    private fun show() {
        val s = stack.last()
        setContentView(s.render())
        val y = scrollPos[s.key] ?: 0
        val sv = currentScroll
        sv?.post { sv.scrollTo(0, y) }
    }

    /** Aktuellen Bildschirm neu zeichnen (Scroll-Position bleibt) */
    private fun refresh() {
        stack.lastOrNull()?.let { saveScroll(it.key) }
        show()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (stack.size > 1) {
            scrollPos.remove(stack.last().key)
            stack.removeAt(stack.size - 1)
            show()
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    private fun openCategory(cat: Category) = push(Screen("cat_${cat.id}") { categoryView(cat) })

    private fun openEntry(e: Entry) = push(Screen("entry_${e.id}") { entryView(e) })

    private fun openMap() = push(Screen("map") { mapView() })

    private fun openControls() = push(Screen("controls") { controlsView() })

    private fun openById(id: String) {
        allEntries().firstOrNull { it.id == id }?.let { openEntry(it) }
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, "Kein Browser gefunden", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openImageSearch(query: String) {
        openUrl("https://www.google.com/search?tbm=isch&q=" + URLEncoder.encode(query, "UTF-8"))
    }

    // ------------------------------------------------------------------
    // Daten-Hilfen
    // ------------------------------------------------------------------

    private fun entriesOf(catId: String): List<Entry> =
        data.entries.filter { it.cat == catId } + store.ownEntries().filter { it.cat == catId }

    private fun allEntries(): List<Entry> = data.entries + store.ownEntries()

    private fun categoryOf(e: Entry): Category? = data.categories.firstOrNull { it.id == e.cat }

    /** In jeder Kategorie bleibt der Titel der nächsten offenen verdeckten Mission sichtbar. */
    private fun nextVisibleIds(): Set<String> {
        val out = HashSet<String>()
        for (c in data.categories) {
            entriesOf(c.id).firstOrNull { it.hideTitle && !store.isDone(it) }?.let { out.add(it.id) }
        }
        return out
    }

    private fun isHidden(e: Entry, next: Set<String>): Boolean =
        e.hideTitle && !store.showSpoilers && !store.isRevealed(e.id) &&
            !store.isDone(e) && e.id !in next

    private fun matches(e: Entry, q: String, hidden: Boolean): Boolean {
        if (hidden) return e.subtitle.lowercase().contains(q)
        val spoilerOk = store.showSpoilers || store.isRevealed("sp_" + e.id)
        return e.title.lowercase().contains(q) ||
            e.subtitle.lowercase().contains(q) ||
            e.text.lowercase().contains(q) ||
            e.tags.any { it.lowercase().contains(q) } ||
            store.note(e.id).lowercase().contains(q) ||
            (spoilerOk && e.spoiler.lowercase().contains(q))
    }

    // ------------------------------------------------------------------
    // Bausteine
    // ------------------------------------------------------------------

    private fun tv(text: CharSequence, size: Float = 15f, color: Int = C.TEXT, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setLineSpacing(0f, 1.15f)
        }

    private fun rounded(color: Int, radius: Int = 14): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    private fun clickableBg(color: Int, radius: Int = 14) =
        RippleDrawable(ColorStateList.valueOf(Color.argb(70, 255, 63, 164)), rounded(color, radius), null)

    private fun vbox() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun LinearLayout.addV(v: View, top: Int = 0, bottom: Int = 8, side: Int = 12) {
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.setMargins(dp(side), dp(top), dp(side), dp(bottom))
        addView(v, lp)
    }

    private fun card(): LinearLayout = vbox().apply {
        setPadding(dp(14), dp(12), dp(14), dp(12))
        background = rounded(C.CARD)
    }

    private fun button(label: String, color: Int = C.CARD2, onClick: () -> Unit) =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 15f
            setTextColor(C.TEXT)
            background = clickableBg(color, 12)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            stateListAnimator = null
            setOnClickListener { onClick() }
        }

    private fun editText(hint: String, value: String, multi: Boolean = false) = EditText(this).apply {
        this.hint = hint
        setText(value)
        setTextColor(C.TEXT)
        setHintTextColor(C.DIM)
        textSize = 15f
        background = rounded(C.CARD2, 12)
        setPadding(dp(14), dp(10), dp(14), dp(10))
        if (multi) {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 3
            gravity = Gravity.TOP or Gravity.START
        } else {
            setSingleLine(true)
        }
    }

    private fun watcher(f: (String) -> Unit) = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun afterTextChanged(s: Editable?) = f(s?.toString() ?: "")
    }

    /** Farbiger Fortschrittsbalken */
    private fun progressBar(done: Int, total: Int): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(C.CARD2, 6)
            clipToOutline = true
        }
        val filled = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(C.PINK, C.ORANGE)
            ).apply { cornerRadius = dp(6).toFloat() }
        }
        val d = done.coerceIn(0, total)
        bar.addView(filled, LinearLayout.LayoutParams(0, dp(8), d.toFloat()))
        bar.addView(View(this), LinearLayout.LayoutParams(0, dp(8), (total - d).toFloat()))
        if (total == 0) bar.visibility = View.GONE
        return bar
    }

    private fun header(title: String, sub: String?, back: Boolean): View {
        val box = vbox().apply {
            setPadding(dp(16), dp(18), dp(16), dp(16))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(C.PINK_DARK, C.PINK, C.ORANGE)
            )
        }
        if (back) {
            box.addView(tv("←  Zurück", 14f, Color.WHITE).apply {
                setPadding(0, 0, 0, dp(8))
                setOnClickListener { onBackPressed() }
            })
        }
        box.addView(tv(title, 24f, Color.WHITE, true))
        if (!sub.isNullOrBlank()) {
            box.addView(tv(sub, 13f, Color.argb(230, 255, 255, 255)).apply {
                setPadding(0, dp(4), 0, 0)
            })
        }
        return box
    }

    /** Seite mit Kopf und scrollbarem Inhalt */
    private fun page(head: View, build: (LinearLayout) -> Unit): View {
        val content = vbox().apply { setPadding(0, 0, 0, dp(24)) }
        content.addView(head)
        content.addView(View(this), LinearLayout.LayoutParams(1, dp(12)))
        build(content)
        val sv = ScrollView(this).apply {
            setBackgroundColor(C.BG)
            isFillViewport = true
            addView(content)
        }
        currentScroll = sv
        return sv
    }

    // ------------------------------------------------------------------
    // Startseite
    // ------------------------------------------------------------------

    private fun homeView(): View = page(
        header("GTA 6 Wiki", "Dein Leonida-Nachschlagewerk · Stand ${data.updated}", false)
    ) { content ->
        val search = editText("🔍  Alles durchsuchen …", homeQuery)
        content.addV(search)
        content.addV(button("🗺  Übersichtskarte von Leonida", C.PINK_DARK) { openMap() }, 4, 4)
        content.addV(button("🎮  Steuerung & Tastenbelegung", C.PINK_DARK) { openControls() }, 0, 4)
        val body = vbox()
        content.addV(body, 4, 0, 0)

        fun fill() {
            body.removeAllViews()
            val q = homeQuery.trim().lowercase()
            if (q.length >= 2) fillResults(body, q) else fillCategories(body)
        }
        search.addTextChangedListener(watcher { homeQuery = it; fill() })
        fill()

        content.addV(View(this), 8, 0)
        content.addV(button("⟳  Inhalte aus dem Netz aktualisieren") { runUpdate(silent = false) })
        content.addV(
            button(if (store.showSpoilers) "👁  Spoiler: immer anzeigen" else "🙈  Spoiler: verdeckt") {
                store.showSpoilers = !store.showSpoilers
                refresh()
            }
        )
        content.addV(button("↺  Fortschritt zurücksetzen") { confirmReset() })
        content.addV(
            tv(
                "Inoffizielles Fan-Projekt, nicht mit Rockstar Games verbunden. " +
                    "Infos aus Spiele-Guides, in eigenen Worten zusammengefasst – " +
                    "kurz nach Release kann sich noch einiges ändern.\n\n© marween",
                12f, C.DIM
            ).apply { gravity = Gravity.CENTER },
            12, 0
        )
    }

    private fun fillCategories(body: LinearLayout) {
        for (c in data.categories) {
            val es = entriesOf(c.id)
            val tracked = es.filter { it.trackable }
            val done = tracked.count { store.isDone(it) }

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(14), dp(14), dp(14))
                background = clickableBg(C.CARD)
                setOnClickListener { openCategory(c) }
            }
            row.addView(tv(c.icon, 26f).apply { setPadding(0, 0, dp(14), 0) })
            val col = vbox()
            col.addView(tv(c.title, 17f, C.TEXT, true))
            col.addView(tv(c.description, 12.5f, C.DIM).apply { maxLines = 2 })
            if (tracked.isNotEmpty()) {
                col.addView(tv("$done / ${tracked.size} erledigt", 12f, C.TEAL).apply {
                    setPadding(0, dp(6), 0, dp(4))
                })
                col.addView(progressBar(done, tracked.size))
            }
            row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(tv("›", 26f, C.PINK).apply { setPadding(dp(10), 0, 0, 0) })
            body.addV(row, 0, 8)
        }
    }

    private fun fillResults(body: LinearLayout, q: String) {
        val next = nextVisibleIds()
        val hits = allEntries().filter { matches(it, q, isHidden(it, next)) }
        if (hits.isEmpty()) {
            body.addV(tv("Nichts gefunden für „$q“.", 14f, C.DIM), 8)
            return
        }
        body.addV(tv("${hits.size} Treffer", 13f, C.DIM), 4, 6)
        for (e in hits.take(150)) {
            body.addV(entryRow(e, isHidden(e, next), showCat = true), 0, 6)
        }
    }

    // ------------------------------------------------------------------
    // Kategorie-Liste
    // ------------------------------------------------------------------

    private fun categoryView(cat: Category): View = page(
        header("${cat.icon}  ${cat.title}", cat.description, true)
    ) { content ->
        val entries = entriesOf(cat.id)
        val tracked = entries.count { it.trackable }

        val progressBox = vbox()
        fun fillProgress() {
            progressBox.removeAllViews()
            if (tracked == 0) return
            val done = entries.count { it.trackable && store.isDone(it) }
            val pct = if (tracked > 0) done * 100 / tracked else 0
            progressBox.addView(tv("$done von $tracked erledigt · $pct %", 14f, C.TEAL, true).apply {
                setPadding(0, 0, 0, dp(6))
            })
            progressBox.addView(progressBar(done, tracked))
        }
        fillProgress()
        content.addV(progressBox, 0, 12)

        if (cat.id == "regionen") {
            content.addV(tv("Region antippen:", 13f, C.DIM), 0, 4)
            content.addV(mapWidget(), 0, 8)
        }
        if (cat.id in MAP_CATS) {
            content.addV(button("🌐  Interaktive Karte mit allen Fundorten (GTABase)") { openUrl(MAP_URL) })
        }

        val filter = editText("In „${cat.title}“ suchen …", catFilter[cat.id] ?: "")
        content.addV(filter)

        if (tracked > 0) {
            content.addV(
                button(if (onlyOpen) "☑  Nur offene anzeigen: AN" else "☐  Nur offene anzeigen: AUS") {
                    onlyOpen = !onlyOpen
                    refresh()
                }
            )
        }

        val list = vbox()
        content.addV(list, 4, 0, 0)

        fun fill() {
            list.removeAllViews()
            val q = (catFilter[cat.id] ?: "").trim().lowercase()
            val next = nextVisibleIds()
            var shown = 0
            for (e in entries) {
                if (onlyOpen && e.trackable && store.isDone(e)) continue
                val hidden = isHidden(e, next)
                if (q.isNotEmpty() && !matches(e, q, hidden)) continue
                list.addV(entryRow(e, hidden, showCat = false) { fillProgress(); fill() }, 0, 6)
                shown++
            }
            if (shown == 0) list.addV(tv("Keine Einträge.", 14f, C.DIM), 8)
        }
        filter.addTextChangedListener(watcher { catFilter[cat.id] = it; fill() })
        fill()

        content.addV(View(this), 6, 0)
        content.addV(button("＋  Eigenen Eintrag hinzufügen", C.PINK_DARK) { addOwnDialog(cat) })
    }

    /** Eine Zeile in einer Liste */
    private fun entryRow(e: Entry, hidden: Boolean, showCat: Boolean, onChange: (() -> Unit)? = null): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(10), dp(12), dp(10))
            background = clickableBg(if (e.own) C.CARD2 else C.CARD)
        }

        if (e.total > 0) {
            val n = store.count(e.id)
            val done = n >= e.total
            row.addView(tv("$n/${e.total}", 12f, if (done) C.GREEN else C.ORANGE, true).apply {
                gravity = Gravity.CENTER
                minWidth = dp(54)
                setPadding(dp(2), dp(4), dp(8), dp(4))
            })
        } else if (e.checkable) {
            val cb = CheckBox(this).apply {
                isChecked = store.isChecked(e.id)
                buttonTintList = ColorStateList.valueOf(C.PINK)
                setOnCheckedChangeListener { _, v ->
                    store.setChecked(e.id, v)
                    onChange?.invoke()
                }
            }
            row.addView(cb)
        } else {
            row.addView(tv("ℹ", 18f, C.TEAL).apply {
                gravity = Gravity.CENTER
                minWidth = dp(40)
            })
        }

        val col = vbox()
        if (hidden) {
            col.addView(tv("🔒  Spoiler – antippen zum Aufdecken", 15f, C.DIM, true))
        } else {
            col.addView(tv(e.title, 15.5f, if (store.isDone(e)) C.DIM else C.TEXT, true))
        }
        val subParts = ArrayList<String>()
        if (showCat) categoryOf(e)?.let { subParts.add("${it.icon} ${it.title}") }
        if (e.subtitle.isNotBlank()) subParts.add(e.subtitle)
        if (store.note(e.id).isNotBlank()) subParts.add("📝")
        Shots.count(this, e.id).let { if (it > 0) subParts.add("📷 $it") }
        if (subParts.isNotEmpty()) col.addView(tv(subParts.joinToString(" · "), 12.5f, C.DIM))
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(tv("›", 22f, C.PINK).apply { setPadding(dp(8), 0, 0, 0) })

        row.setOnClickListener {
            if (hidden) {
                AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                    .setTitle("Spoiler aufdecken?")
                    .setMessage("Der Titel verrät etwas über die Story. Trotzdem anzeigen?")
                    .setPositiveButton("Anzeigen") { _, _ ->
                        store.setRevealed(e.id)
                        openEntry(e)
                    }
                    .setNegativeButton("Lieber nicht", null)
                    .show()
            } else {
                openEntry(e)
            }
        }
        if (e.own) {
            row.setOnLongClickListener { confirmDeleteOwn(e); true }
        }
        return row
    }

    // ------------------------------------------------------------------
    // Detailseite
    // ------------------------------------------------------------------

    private fun entryView(e: Entry): View {
        val cat = categoryOf(e)
        val sub = listOfNotNull(
            cat?.let { "${it.icon} ${it.title}" },
            e.subtitle.ifBlank { null }
        ).joinToString(" · ")

        return page(header(e.title, sub, true)) { content ->
            if (e.tags.isNotEmpty()) {
                content.addV(tv(e.tags.joinToString("   ") { "#$it" }, 13f, C.TEAL), 0, 8)
            }

            // Fortschritt
            if (e.total > 0) {
                val box = card()
                box.addView(tv("Fortschritt", 13f, C.DIM, true))
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(8), 0, dp(4))
                }
                val value = tv("", 22f, C.TEXT, true).apply {
                    gravity = Gravity.CENTER
                    background = clickableBg(C.CARD2, 10)
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                }
                val status = tv("", 13f, C.GREEN)
                fun update() {
                    val n = store.count(e.id)
                    value.text = "$n / ${e.total}"
                    value.setTextColor(if (n >= e.total) C.GREEN else C.TEXT)
                    status.text = if (n >= e.total) "✓ Ziel erreicht" else "noch ${e.total - n}"
                    status.setTextColor(if (n >= e.total) C.GREEN else C.DIM)
                }
                val minus = button("−", C.CARD2) {
                    store.setCount(e.id, store.count(e.id) - 1); update()
                }
                val plus = button("+", C.PINK_DARK) {
                    store.setCount(e.id, (store.count(e.id) + 1).coerceAtMost(e.total)); update()
                }
                value.setOnClickListener { numberDialog(e) { update() } }
                row.addView(minus, LinearLayout.LayoutParams(dp(64), dp(52)))
                row.addView(value, LinearLayout.LayoutParams(0, dp(52), 1f).apply {
                    setMargins(dp(10), 0, dp(10), 0)
                })
                row.addView(plus, LinearLayout.LayoutParams(dp(64), dp(52)))
                box.addView(row)
                box.addView(status)
                box.addView(tv("Tipp: Zahl antippen zum direkten Eintippen.", 11.5f, C.DIM))
                update()
                content.addV(box)
            } else if (e.checkable) {
                val box = card()
                box.addView(CheckBox(this).apply {
                    text = "Erledigt"
                    textSize = 16f
                    setTextColor(C.TEXT)
                    buttonTintList = ColorStateList.valueOf(C.PINK)
                    isChecked = store.isChecked(e.id)
                    setOnCheckedChangeListener { _, v -> store.setChecked(e.id, v) }
                })
                content.addV(box)
            }

            // Text
            if (e.text.isNotBlank()) {
                val box = card()
                box.addView(tv(e.text, 15.5f))
                content.addV(box)
            }

            // Spoiler
            if (e.spoiler.isNotBlank()) {
                val box = card().apply { background = rounded(Color.parseColor("#2E1A1A")) }
                if (store.showSpoilers || store.isRevealed("sp_" + e.id)) {
                    box.addView(tv("⚠  Spoiler", 13f, C.ORANGE, true).apply { setPadding(0, 0, 0, dp(4)) })
                    box.addView(tv(e.spoiler, 15.5f))
                } else {
                    box.addView(tv("Hier steht etwas, das die Story verrät.", 13.5f, C.DIM))
                    box.addView(button("⚠  Spoiler anzeigen", C.CARD2) {
                        store.setRevealed("sp_" + e.id)
                        refresh()
                    }.apply { }, LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(8) })
                }
                content.addV(box)
            }

            // Bilder im Netz / Karte
            val hiddenNow = isHidden(e, nextVisibleIds())
            if (!e.own && !hiddenNow && e.cat in IMAGE_CATS) {
                content.addV(button("🖼  Bilder im Netz ansehen") { openImageSearch("GTA 6 " + e.title) })
            }
            if (e.cat in MAP_CATS) {
                content.addV(button("🌐  Auf der interaktiven Karte suchen (GTABase)") { openUrl(MAP_URL) })
            }

            // eigene Screenshots
            shotsSection(content, e.id)

            // Notizen
            content.addV(tv("📝  Meine Notizen", 14f, C.PINK, true), 8, 6)
            val notes = editText("Eigene Notizen, Fundorte, Tipps …", store.note(e.id), multi = true)
            notes.addTextChangedListener(watcher { store.setNote(e.id, it) })
            content.addV(notes)

            if (e.own) {
                content.addV(View(this), 8, 0)
                content.addV(button("🗑  Eintrag löschen", C.PINK_DARK) { confirmDeleteOwn(e) })
            }
        }
    }

    // ------------------------------------------------------------------
    // Übersichtskarte
    // ------------------------------------------------------------------

    /** Eigene Karte (falls gewählt), sonst die gezeichnete Übersicht */
    private fun mapWidget(): View {
        val f = Shots.list(this, MAP_IMG).lastOrNull()
        val bmp = f?.let { Shots.thumb(it, 3200) }
        val v: View = if (bmp != null) ZoomMapView(this, bmp) { openById(it) } else LeonidaMap(this) { openById(it) }
        v.background = rounded(C.CARD)
        v.clipToOutline = true
        return v
    }

    private fun mapImageButtons(content: LinearLayout) {
        val has = Shots.count(this, MAP_IMG) > 0
        content.addV(button(if (has) "🗺  Andere Karte aus der Galerie wählen" else "🗺  Eigene Karte aus der Galerie verwenden") {
            pickShot(MAP_IMG)
        })
        if (has) content.addV(button("✖  Eigene Karte entfernen (Zeichnung der App nutzen)") {
            Shots.deleteAll(this, MAP_IMG); refresh()
        })
    }

    private fun mapView(): View = page(
        header("🗺  Leonida", "Schematische Übersicht – Region antippen für Details", true)
    ) { content ->
        val hasMap = Shots.count(this, MAP_IMG) > 0
        content.addV(mapWidget())
        content.addV(
            tv(if (hasMap) "Zwei Finger = zoomen · ein Finger = verschieben · Doppeltippen = zurück · rosa Punkt antippen = Region öffnen"
               else "Eigene, vereinfachte Zeichnung zur Orientierung – nicht maßstabsgetreu. " +
                "Für genaue Positionen eine eigene Karte aus der Galerie laden oder die interaktive Karte nutzen.",
                12.5f, C.DIM), 0, 10
        )
        mapImageButtons(content)
        content.addV(button("🌐  Interaktive Karte mit allen Fundorten (GTABase)") { openUrl(MAP_URL) })
        content.addV(button("🖼  Bilder der Spielkarte im Netz ansehen") { openImageSearch("GTA 6 Leonida map") })
        shotsSection(content, "karte", "📷  Meine Karten-Screenshots")
    }

    // ------------------------------------------------------------------
    // Steuerung
    // ------------------------------------------------------------------

    /** Kleiner Umschalter mit mehreren Optionen */
    private fun segmented(options: List<String>, sel: Int, onPick: (Int) -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(C.CARD, 12)
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }
        options.forEachIndexed { i, label ->
            val b = tv(label, 14f, if (i == sel) Color.WHITE else C.DIM, i == sel).apply {
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(9), dp(6), dp(9))
                background = if (i == sel) clickableBg(C.PINK_DARK, 10) else clickableBg(C.CARD, 10)
                setOnClickListener { onPick(i) }
            }
            row.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        return row
    }

    private fun controlsView(): View = page(
        header("🎮  Steuerung", "PS5-Tastenbelegung je Modus – Taste antippen zum Hervorheben", true)
    ) { content ->
        val xbox = false
        val classic = store.padClassic
        val mode = Controls.modes.firstOrNull { it.id == store.padMode } ?: Controls.modes[0]

        content.addV(segmented(listOf("Standard", "Klassisch"), if (classic) 1 else 0) {
            store.padClassic = it == 1; refresh()
        })

        // Modus-Auswahl als waagerechte Leiste
        val modeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (m in Controls.modes) {
            val on = m.id == mode.id
            val chip = tv("${m.icon}  ${m.title}", 14f, if (on) Color.WHITE else C.TEXT, on).apply {
                setPadding(dp(14), dp(9), dp(14), dp(9))
                background = clickableBg(if (on) C.PINK else C.CARD2, 20)
                setOnClickListener { store.padMode = m.id; refresh() }
            }
            modeRow.addView(chip, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = dp(8) })
        }
        val hs = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(dp(12), 0, dp(12), 0)
            clipToPadding = false
            addView(modeRow)
        }
        content.addView(hs, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(10) })

        content.addV(tv("${mode.icon}  ${mode.title}" + if (classic) " · Klassisch" else "", 18f, C.PINK, true), 0, 6)

        val acts = Controls.actions(mode, classic)
        val detail = tv("Tippe auf eine Taste oder Beschriftung.", 14.5f, C.DIM)
        val rows = HashMap<Key, View>()

        val pad = ControllerView(this) { k ->
            val a = acts[k]
            detail.text = Controls.keyName(k, xbox) + ":  " + (if (a.isNullOrBlank()) "in diesem Modus nicht belegt" else a.replace("\n", " · "))
            detail.setTextColor(C.TEXT)
            for ((rk, v) in rows) v.background = rounded(if (rk == k) C.PINK_DARK else C.CARD, 10)
        }.apply {
            this.xbox = xbox
            this.actions = acts
            this.image = Shots.list(this@MainActivity, PAD_IMG).lastOrNull()?.let { Shots.thumb(it, 1200) }
            setPadding(dp(4), dp(8), dp(4), dp(8))
            background = rounded(C.BG)
        }
        val padCard = card().apply { setPadding(dp(4), dp(10), dp(4), dp(10)) }
        padCard.addView(pad)
        content.addV(padCard, 0, 8, 6)

        val hasImg = Shots.count(this, PAD_IMG) > 0
        run {
            content.addV(button(if (hasImg) "🖼  Andere Controller-Grafik wählen" else "🖼  Eigene Controller-Grafik aus der Galerie") {
                pickShot(PAD_IMG)
            })
            if (hasImg) content.addV(button("✖  Eigene Grafik entfernen (Zeichnung der App nutzen)") {
                Shots.deleteAll(this, PAD_IMG); refresh()
            })
        }

        val detailCard = card()
        detailCard.addView(detail)
        content.addV(detailCard)

        if (mode.note.isNotBlank()) {
            val n = card().apply { background = rounded(C.CARD2) }
            n.addView(tv("💡  " + mode.note, 14f))
            content.addV(n)
        }

        // Liste aller Belegungen
        content.addV(tv("Alle Tasten in diesem Modus", 14f, C.PINK, true), 8, 6)
        for (k in Key.values()) {
            val a = acts[k] ?: continue
            if (a.isBlank()) continue
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(12), dp(9), dp(12), dp(9))
                background = rounded(C.CARD, 10)
                setOnClickListener {
                    pad.selected = k
                    detail.text = Controls.keyName(k, xbox) + ":  " + a.replace("\n", " · ")
                    detail.setTextColor(C.TEXT)
                    for ((rk, v) in rows) v.background = rounded(if (rk == k) C.PINK_DARK else C.CARD, 10)
                }
            }
            row.addView(tv(Controls.keyName(k, xbox), 13.5f, C.ORANGE, true), LinearLayout.LayoutParams(dp(130), ViewGroup.LayoutParams.WRAP_CONTENT))
            row.addView(tv(a.replace("\n", "\n"), 14f), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            rows[k] = row
            content.addV(row, 0, 4)
        }

        content.addV(tv(
            "Belegung laut Guides zum Release (Standard- und Klassisch-Schema). Im Spiel gibt es zusätzlich ein Linkshänder-Schema. " +
                "Unter Einstellungen › Steuerung kannst du alles selbst ändern – dann gilt deine eigene Belegung.\n" +
                "Die Controller-Zeichnung ist eine eigene, vereinfachte Darstellung.",
            12f, C.DIM), 10, 0)
    }

    // ------------------------------------------------------------------
    // Screenshots
    // ------------------------------------------------------------------

    private fun shotsSection(content: LinearLayout, id: String, title: String = "📷  Meine Screenshots") {
        content.addV(tv(title, 14f, C.PINK, true), 8, 6)
        val files = Shots.list(this, id)
        if (files.isNotEmpty()) {
            val strip = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (f in files) {
                val iv = ImageView(this).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setImageBitmap(Shots.thumb(f, 400))
                    background = rounded(C.CARD2, 10)
                    clipToOutline = true
                    setOnClickListener { showImage(f) }
                    setOnLongClickListener { confirmDeleteShot(f); true }
                }
                strip.addView(iv, LinearLayout.LayoutParams(dp(150), dp(100)).apply { rightMargin = dp(8) })
            }
            val hs = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                addView(strip)
            }
            content.addV(hs, 0, 4)
            content.addV(tv("Antippen = groß ansehen · lange drücken = löschen", 11.5f, C.DIM), 0, 6)
        }
        content.addV(button("＋  Screenshot aus der Galerie hinzufügen") { pickShot(id) })
    }

    private fun pickShot(id: String) {
        pendingShotId = id
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(i, REQ_SHOT)
        } catch (_: Exception) {
            Toast.makeText(this, "Keine Galerie-App gefunden", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, result: Intent?) {
        super.onActivityResult(requestCode, resultCode, result)
        val id = pendingShotId
        pendingShotId = null
        if (requestCode != REQ_SHOT || resultCode != RESULT_OK || result == null || id == null) return
        val uris = ArrayList<Uri>()
        val clip = result.clipData
        if (clip != null) {
            for (k in 0 until clip.itemCount) uris.add(clip.getItemAt(k).uri)
        } else {
            result.data?.let { uris.add(it) }
        }
        if (id == PAD_IMG || id == MAP_IMG) {
            Shots.deleteAll(this, id)
            while (uris.size > 1) uris.removeAt(uris.size - 1)
        }
        Toast.makeText(this, "Speichere ${uris.size} Bild(er) …", Toast.LENGTH_SHORT).show()
        Thread {
            var ok = 0
            for (u in uris) {
                try { if (Shots.import(applicationContext, id, u, if (id == MAP_IMG) 3200 else 1920)) ok++ } catch (_: Exception) { }
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                Toast.makeText(this, "$ok Screenshot(s) gespeichert", Toast.LENGTH_SHORT).show()
                if (stack.isNotEmpty()) refresh()
            }
        }.start()
    }

    private fun showImage(f: File) {
        val iv = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            setBackgroundColor(Color.BLACK)
            setImageBitmap(Shots.thumb(f, 1920))
        }
        val dlg = AlertDialog.Builder(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
            .setView(iv)
            .create()
        iv.setOnClickListener { dlg.dismiss() }
        dlg.show()
    }

    private fun confirmDeleteShot(f: File) {
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Screenshot löschen?")
            .setPositiveButton("Löschen") { _, _ -> f.delete(); refresh() }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    // ------------------------------------------------------------------
    // Dialoge
    // ------------------------------------------------------------------

    private fun numberDialog(e: Entry, done: () -> Unit) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(store.count(e.id).toString())
            setSelectAllOnFocus(true)
        }
        val wrap = vbox().apply { setPadding(dp(20), dp(8), dp(20), 0); addView(input) }
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("${e.title}: wie viele? (max. ${e.total})")
            .setView(wrap)
            .setPositiveButton("OK") { _, _ ->
                val n = input.text.toString().toIntOrNull() ?: 0
                store.setCount(e.id, n.coerceIn(0, e.total))
                done()
            }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    private fun addOwnDialog(cat: Category) {
        val title = EditText(this).apply { hint = "Titel (z. B. Fundort, Mission, Tipp)" }
        val text = EditText(this).apply {
            hint = "Beschreibung"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 3
        }
        val wrap = vbox().apply {
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(title)
            addView(text)
        }
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Eigener Eintrag in „${cat.title}“")
            .setView(wrap)
            .setPositiveButton("Speichern") { _, _ ->
                val t = title.text.toString().trim()
                if (t.isEmpty()) {
                    Toast.makeText(this, "Bitte einen Titel eingeben", Toast.LENGTH_SHORT).show()
                } else {
                    store.addOwn(cat.id, t, text.text.toString().trim())
                    refresh()
                }
            }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    private fun confirmDeleteOwn(e: Entry) {
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("„${e.title}“ löschen?")
            .setMessage("Der eigene Eintrag und seine Notizen werden entfernt.")
            .setPositiveButton("Löschen") { _, _ ->
                store.deleteOwn(e.id)
                Shots.deleteAll(this, e.id)
                if (stack.last().key == "entry_${e.id}") onBackPressed() else refresh()
            }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    private fun confirmReset() {
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Fortschritt zurücksetzen?")
            .setMessage("Alle Haken, Zähler und aufgedeckten Spoiler werden gelöscht. Notizen und eigene Einträge bleiben erhalten.")
            .setPositiveButton("Zurücksetzen") { _, _ ->
                store.resetProgress()
                refresh()
            }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    // ------------------------------------------------------------------
    // Online-Update
    // ------------------------------------------------------------------

    private fun runUpdate(silent: Boolean) {
        if (!silent) Toast.makeText(this, "Suche nach neuen Inhalten …", Toast.LENGTH_SHORT).show()
        Thread {
            val result = try {
                Repo.update(applicationContext)
            } catch (ex: Exception) {
                Pair(false, "Keine Verbindung zum Update-Server")
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (!result.second.startsWith("Keine Verbindung")) {
                    store.lastUpdateCheck = System.currentTimeMillis()
                }
                if (result.first) {
                    data = Repo.load(this)
                    // Bildschirme mit alten Einträgen verwerfen, Startseite neu zeigen
                    while (stack.size > 1) stack.removeAt(stack.size - 1)
                    scrollPos.clear()
                    show()
                }
                if (!silent || result.first) {
                    Toast.makeText(this, result.second, Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }
}
