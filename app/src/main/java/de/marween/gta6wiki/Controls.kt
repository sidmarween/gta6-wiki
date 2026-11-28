package de.marween.gta6wiki

/** Tasten eines Controllers */
enum class Key { L2, L1, UP, LEFT, RIGHT, DOWN, LS, R2, R1, TRI, CIR, SQ, CRO, RS, TOUCH, MENU }

/** Tastenbelegung GTA 6 (Stand 28.11.2026, laut Guides zum Release) */
object Controls {

    class Mode(
        val id: String,
        val icon: String,
        val title: String,
        val default: Map<Key, String>,
        val classic: Map<Key, String> = emptyMap(),
        val note: String = ""
    )

    fun keyName(k: Key, xbox: Boolean): String = when (k) {
        Key.L2 -> if (xbox) "LT" else "L2"
        Key.L1 -> if (xbox) "LB" else "L1"
        Key.R2 -> if (xbox) "RT" else "R2"
        Key.R1 -> if (xbox) "RB" else "R1"
        Key.UP -> "↑ Steuerkreuz"
        Key.LEFT -> "← Steuerkreuz"
        Key.RIGHT -> "→ Steuerkreuz"
        Key.DOWN -> "↓ Steuerkreuz"
        Key.TRI -> if (xbox) "Y" else "△ Dreieck"
        Key.CIR -> if (xbox) "B" else "○ Kreis"
        Key.SQ -> if (xbox) "X" else "□ Quadrat"
        Key.CRO -> if (xbox) "A" else "✕ Kreuz"
        Key.LS -> if (xbox) "Linker Stick / LS-Klick" else "Linker Stick / L3"
        Key.RS -> if (xbox) "Rechter Stick / RS-Klick" else "Rechter Stick / R3"
        Key.TOUCH -> if (xbox) "Ansicht-Taste" else "Touchpad"
        Key.MENU -> if (xbox) "Menü-Taste" else "Options"
    }

    /** Kurzes Symbol für die Zeichnung */
    fun glyph(k: Key, xbox: Boolean): String = when (k) {
        Key.L2 -> if (xbox) "LT" else "L2"
        Key.L1 -> if (xbox) "LB" else "L1"
        Key.R2 -> if (xbox) "RT" else "R2"
        Key.R1 -> if (xbox) "RB" else "R1"
        Key.UP -> "▲"; Key.DOWN -> "▼"; Key.LEFT -> "◀"; Key.RIGHT -> "▶"
        Key.TRI -> if (xbox) "Y" else "△"
        Key.CIR -> if (xbox) "B" else "○"
        Key.SQ -> if (xbox) "X" else "□"
        Key.CRO -> if (xbox) "A" else "✕"
        Key.LS -> "L"; Key.RS -> "R"
        Key.TOUCH -> if (xbox) "⧉" else "▭"
        Key.MENU -> "≡"
    }

    val modes = listOf(
        Mode(
            "fuss", "🚶", "Zu Fuß", mapOf(
                Key.TOUCH to "Karte",
                Key.MENU to "Pause",
                Key.L1 to "Tippen: Waffe wegstecken\nHalten: Waffenauswahl",
                Key.L2 to "Zielen / Halten: Interagieren",
                Key.R1 to "Deckung",
                Key.R2 to "Schießen",
                Key.UP to "Tippen: Handy\nHalten: WAiNK-App",
                Key.LEFT to "Tippen: Radio\nHalten: Radio-Menü",
                Key.RIGHT to "Tippen: Sprengsatz zünden\nHalten: Partner-Menü",
                Key.DOWN to "Tippen: Ziel/Minikarte\nHalten: Schnellnavigation",
                Key.TRI to "Interagieren",
                Key.SQ to "Nahkampf",
                Key.CIR to "Tippen: Ducken\nHalten: Ausruhen",
                Key.CRO to "Springen / Klettern",
                Key.LS to "Bewegen\nKlick: Rennen",
                Key.RS to "Umsehen\nKlick halten: nach hinten sehen"
            ),
            classic = mapOf(
                Key.SQ to "Springen / Klettern",
                Key.CIR to "Nahkampf",
                Key.CRO to "Rennen",
                Key.LS to "Bewegen\nKlick: Ducken"
            ),
            note = "Neu gegenüber GTA 5: Rennen liegt beim Standard-Schema auf dem Klick des linken Sticks, nicht mehr auf ✕/A. Wer es wie früher will, nimmt das Schema „Klassisch“."
        ),
        Mode(
            "zielen", "🎯", "Zielen", mapOf(
                Key.L1 to "Tippen: Waffe wegstecken\nHalten: Waffenauswahl",
                Key.L2 to "Zielen (halten)",
                Key.R1 to "Tippen: Deckung\nHalten: Schnellwurf",
                Key.R2 to "Schießen",
                Key.UP to "Zielfernrohr ranzoomen",
                Key.LEFT to "Schulter wechseln",
                Key.RIGHT to "Sprengsatz zünden",
                Key.DOWN to "Zielfernrohr rauszoomen",
                Key.TRI to "Waffe schnell wechseln",
                Key.SQ to "Nahkampf",
                Key.CIR to "Ducken",
                Key.LS to "Bewegen\nKlick: Rennen",
                Key.RS to "Zielen/Umsehen\nKlick: Zoom / Wurfbahn"
            ),
            classic = mapOf(
                Key.SQ to "",
                Key.CIR to "Nahkampf",
                Key.CRO to "Rennen",
                Key.LS to "Bewegen\nKlick: Ducken"
            )
        ),
        Mode(
            "nahkampf", "👊", "Nahkampf", mapOf(
                Key.L2 to "Anvisieren / Seitwärts (halten)",
                Key.R2 to "Packen",
                Key.SQ to "Schlagen / Treten",
                Key.CRO to "Blocken / Ausweichen",
                Key.LS to "Bewegen",
                Key.RS to "Umsehen"
            ),
            classic = mapOf(
                Key.SQ to "Blocken / Ausweichen",
                Key.CIR to "Schlagen / Treten",
                Key.CRO to ""
            )
        ),
        Mode(
            "auto", "🚗", "Auto, Motorrad & Boot", mapOf(
                Key.TOUCH to "Karte",
                Key.MENU to "Pause",
                Key.L1 to "Tippen: Waffe wegstecken\nHalten: Waffenauswahl",
                Key.L2 to "Bremsen / Rückwärts",
                Key.R1 to "Schießen",
                Key.R2 to "Gas geben",
                Key.UP to "Tippen: Handy\nHalten: Interagieren",
                Key.LEFT to "Tippen: Blinker links\nHalten: Fahrzeug-Menü",
                Key.RIGHT to "Tippen: Blinker rechts\nHalten: Partner-Menü",
                Key.DOWN to "Tippen: Ziel/Minikarte\nHalten: Schnellnavigation",
                Key.TRI to "Aussteigen",
                Key.SQ to "Nahkampf",
                Key.CIR to "Tippen: Scheinwerfer\nHalten: Ducken",
                Key.CRO to "Handbremse",
                Key.LS to "Lenken\nKlick: Hupe / Nitro",
                Key.RS to "Umsehen\nKlick halten: nach hinten sehen"
            ),
            classic = mapOf(
                Key.SQ to "Tippen: Scheinwerfer\nHalten: Ducken",
                Key.CIR to "Nahkampf"
            ),
            note = "Radio im Fahrzeug: über das Fahrzeug-Menü (← halten)."
        ),
        Mode(
            "flug", "✈️", "Flugzeug & Heli", mapOf(
                Key.TOUCH to "Karte",
                Key.MENU to "Pause",
                Key.L1 to "Tippen: Waffe wegstecken\nHalten: Waffenauswahl",
                Key.L2 to "Schub runter",
                Key.R1 to "Schießen",
                Key.R2 to "Schub hoch",
                Key.UP to "Handy",
                Key.LEFT to "Tippen: Radio\nHalten: Fahrzeug-Menü",
                Key.RIGHT to "Halten: Partner-Menü",
                Key.DOWN to "Tippen: Ziel/Minikarte\nHalten: Schnellnavigation",
                Key.TRI to "Aussteigen",
                Key.SQ to "Gieren links (Seitenruder)",
                Key.CIR to "Gieren rechts (Seitenruder)",
                Key.LS to "Neigen / Rollen\nKlick: Fahrwerk",
                Key.RS to "Umsehen\nKlick halten: nach hinten sehen"
            ),
            note = "Beim Heli steuern R2/L2 Steigen und Sinken."
        ),
        Mode(
            "rad", "🚲", "Fahrrad", mapOf(
                Key.L2 to "Bremsen / Rückwärts",
                Key.R2 to "Treten",
                Key.TRI to "Absteigen",
                Key.CIR to "Bunnyhop",
                Key.CRO to "Sprinten",
                Key.LS to "Lenken\nKlick: Klingel",
                Key.RS to "Umsehen"
            ),
            classic = mapOf(
                Key.L2 to "Hinterradbremse / Rückwärts",
                Key.R2 to "Vorderradbremse",
                Key.CRO to "Treten / Sprinten",
                Key.SQ to "Bunnyhop",
                Key.CIR to "Nahkampf"
            )
        ),
        Mode(
            "schwimmen", "🏊", "Schwimmen", mapOf(
                Key.R1 to "Tauchen",
                Key.CRO to "Auftauchen",
                Key.LS to "Schwimmen\nKlick: schneller schwimmen",
                Key.RS to "Umsehen"
            ),
            classic = mapOf(
                Key.SQ to "Auftauchen",
                Key.CIR to "Nahkampf",
                Key.CRO to "Schneller schwimmen",
                Key.LS to "Schwimmen"
            )
        ),
        Mode(
            "fallschirm", "🪂", "Fallschirm", mapOf(
                Key.CRO to "Fallschirm öffnen",
                Key.TRI to "Fallschirm abwerfen",
                Key.L2 to "Links bremsen",
                Key.R2 to "Rechts bremsen",
                Key.LS to "Steuern",
                Key.RS to "Umsehen"
            )
        ),
        Mode(
            "handy", "📱", "Handy & Cheats", mapOf(
                Key.UP to "Handy öffnen (Cheats, RydeMe, Apps)",
                Key.L1 to "Cheat: gedrückt halten",
                Key.R1 to "Cheat: drücken (während L1 gehalten)",
                Key.LEFT to "Cheat-Code: ←",
                Key.RIGHT to "Cheat-Code: →",
                Key.DOWN to "Cheat-Code: ↓",
                Key.LS to "Durch Apps blättern"
            ),
            note = "Cheat eingeben: ↑ (Handy auf), L1/LB halten, R1/RB drücken, dann den Code mit dem Steuerkreuz. Die Codes stehen im Bereich „Cheats“. Cheats gibt es erst nach der Story."
        ),
    )

    fun actions(m: Mode, classic: Boolean): Map<Key, String> {
        if (!classic) return m.default
        val out = HashMap(m.default)
        for ((k, v) in m.classic) if (v.isEmpty()) out.remove(k) else out[k] = v
        return out
    }
}
