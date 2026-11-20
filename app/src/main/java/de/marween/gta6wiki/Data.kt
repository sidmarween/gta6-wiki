package de.marween.gta6wiki

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class Category(
    val id: String,
    val title: String,
    val icon: String,
    val description: String
)

data class Entry(
    val id: String,
    val cat: String,
    val title: String,
    val subtitle: String,
    val text: String,
    val spoiler: String,
    val hideTitle: Boolean,
    val checkable: Boolean,
    val total: Int,
    val tags: List<String>,
    val own: Boolean = false
) {
    /** Hat einen Fortschritt (Haken oder Zähler)? */
    val trackable: Boolean get() = checkable || total > 0
}

class WikiData(
    val version: Int,
    val updated: String,
    val categories: List<Category>,
    val entries: List<Entry>
)

/** Lädt die Wiki-Daten: eingebaute Datei oder neuere Version aus dem Netz. */
object Repo {
    /** Hier liegt die jeweils aktuelle Datenversion (im GitHub-Repo, Ordner data/). */
    const val UPDATE_URL =
        "https://raw.githubusercontent.com/sidmarween/gta6-wiki/main/data/gta6.json"

    private const val LOCAL_FILE = "gta6.json"
    private var cached: WikiData? = null

    fun load(ctx: Context): WikiData {
        cached?.let { return it }
        val bundled = parse(ctx.assets.open(LOCAL_FILE).bufferedReader().use { it.readText() })
        var best = bundled
        val f = File(ctx.filesDir, LOCAL_FILE)
        if (f.exists()) {
            try {
                val d = parse(f.readText())
                if (d.version > bundled.version) best = d
            } catch (_: Exception) {
                // kaputte Datei ignorieren
            }
        }
        cached = best
        return best
    }

    fun parse(s: String): WikiData {
        val o = JSONObject(s)
        val cats = ArrayList<Category>()
        val ca = o.getJSONArray("categories")
        for (i in 0 until ca.length()) {
            val c = ca.getJSONObject(i)
            cats.add(
                Category(
                    c.getString("id"), c.getString("title"),
                    c.optString("icon", "•"), c.optString("description", "")
                )
            )
        }
        val list = ArrayList<Entry>()
        val ea = o.getJSONArray("entries")
        for (i in 0 until ea.length()) list.add(entryFrom(ea.getJSONObject(i), false))
        return WikiData(o.optInt("version", 0), o.optString("updated", ""), cats, list)
    }

    fun entryFrom(e: JSONObject, own: Boolean): Entry {
        val tags = ArrayList<String>()
        val ta: JSONArray? = e.optJSONArray("tags")
        if (ta != null) for (j in 0 until ta.length()) tags.add(ta.getString(j))
        return Entry(
            id = e.getString("id"),
            cat = e.getString("cat"),
            title = e.optString("title", ""),
            subtitle = e.optString("subtitle", ""),
            text = e.optString("text", ""),
            spoiler = e.optString("spoiler", ""),
            hideTitle = e.optBoolean("hideTitle", false),
            checkable = e.optBoolean("checkable", false),
            total = e.optInt("total", 0),
            tags = tags,
            own = own
        )
    }

    /**
     * Holt die neueste Datenversion aus dem Netz.
     * Läuft im Hintergrund-Thread. Gibt eine Meldung für den Nutzer zurück
     * und true, wenn sich etwas geändert hat.
     */
    fun update(ctx: Context): Pair<Boolean, String> {
        val conn = URL(UPDATE_URL + "?t=" + System.currentTimeMillis())
            .openConnection() as HttpURLConnection
        conn.connectTimeout = 10000
        conn.readTimeout = 20000
        conn.setRequestProperty("Cache-Control", "no-cache")
        try {
            val code = conn.responseCode
            if (code != 200) return Pair(false, "Update-Server antwortet mit Fehler $code")
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val fresh = parse(text)
            val current = load(ctx)
            if (fresh.version <= current.version) {
                return Pair(false, "Alles aktuell (Stand ${current.updated})")
            }
            File(ctx.filesDir, LOCAL_FILE).writeText(text)
            cached = null
            return Pair(true, "Neue Inhalte geladen (Stand ${fresh.updated})")
        } finally {
            conn.disconnect()
        }
    }
}
