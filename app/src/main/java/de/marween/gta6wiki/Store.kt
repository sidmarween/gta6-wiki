package de.marween.gta6wiki

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Speichert alles, was der Nutzer selbst macht: Haken, Zähler, Notizen, eigene Einträge. */
class Store(ctx: Context) {
    private val p = ctx.getSharedPreferences("gta6wiki", Context.MODE_PRIVATE)

    fun isChecked(id: String) = p.getBoolean("c_$id", false)
    fun setChecked(id: String, v: Boolean) = p.edit().putBoolean("c_$id", v).apply()

    fun count(id: String) = p.getInt("n_$id", 0)
    fun setCount(id: String, v: Int) = p.edit().putInt("n_$id", v.coerceAtLeast(0)).apply()

    fun note(id: String): String = p.getString("t_$id", "") ?: ""
    fun setNote(id: String, s: String) = p.edit().putString("t_$id", s).apply()

    fun isRevealed(id: String) = p.getBoolean("r_$id", false)
    fun setRevealed(id: String) = p.edit().putBoolean("r_$id", true).apply()

    var showSpoilers: Boolean
        get() = p.getBoolean("showSpoilers", false)
        set(v) = p.edit().putBoolean("showSpoilers", v).apply()

    var padXbox: Boolean
        get() = p.getBoolean("padXbox", false)
        set(v) = p.edit().putBoolean("padXbox", v).apply()

    var padClassic: Boolean
        get() = p.getBoolean("padClassic", false)
        set(v) = p.edit().putBoolean("padClassic", v).apply()

    var padMode: String
        get() = p.getString("padMode", "fuss") ?: "fuss"
        set(v) = p.edit().putString("padMode", v).apply()

    var lastUpdateCheck: Long
        get() = p.getLong("lastUpdate", 0L)
        set(v) = p.edit().putLong("lastUpdate", v).apply()

    /** Erledigt = Haken gesetzt bzw. Zähler hat das Ziel erreicht. */
    fun isDone(e: Entry): Boolean =
        if (e.total > 0) count(e.id) >= e.total else isChecked(e.id)

    // ---- eigene Einträge ----

    fun ownEntries(): List<Entry> {
        val raw = p.getString("own", "[]") ?: "[]"
        val out = ArrayList<Entry>()
        try {
            val a = JSONArray(raw)
            for (i in 0 until a.length()) out.add(Repo.entryFrom(a.getJSONObject(i), true))
        } catch (_: Exception) {
        }
        return out
    }

    fun addOwn(cat: String, title: String, text: String): Entry {
        val a = try { JSONArray(p.getString("own", "[]")) } catch (_: Exception) { JSONArray() }
        val o = JSONObject()
        o.put("id", "own_" + System.currentTimeMillis())
        o.put("cat", cat)
        o.put("title", title)
        o.put("subtitle", "Eigener Eintrag")
        o.put("text", text)
        o.put("checkable", true)
        a.put(o)
        p.edit().putString("own", a.toString()).apply()
        return Repo.entryFrom(o, true)
    }

    fun deleteOwn(id: String) {
        val a = try { JSONArray(p.getString("own", "[]")) } catch (_: Exception) { JSONArray() }
        val b = JSONArray()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            if (o.optString("id") != id) b.put(o)
        }
        p.edit().putString("own", b.toString())
            .remove("c_$id").remove("t_$id").apply()
    }

    /** Setzt Haken, Zähler und aufgedeckte Spoiler zurück (Notizen und eigene Einträge bleiben). */
    fun resetProgress() {
        val e = p.edit()
        for (k in p.all.keys) {
            if (k.startsWith("c_") || k.startsWith("n_") || k.startsWith("r_")) e.remove(k)
        }
        e.apply()
    }
}
