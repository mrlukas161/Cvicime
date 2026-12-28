package sk.havrila.cvicime.data

import android.content.ContentValues
import android.content.SharedPreferences
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject

/** Čo je v súbore zálohy - ukáže sa pred obnovou, aby bolo jasné, čo sa načíta. */
data class ObsahZalohy(val epochDen: Long, val treningov: Int, val serii: Int)

/** Zrozumiteľný dôvod, prečo sa záloha nedá načítať (ukáže sa používateľovi). */
class ChybnaZaloha(sprava: String) : Exception(sprava)

/**
 * Úplná záloha: všetky riadky denníka po tabuľkách a nastavenia. Na rozdiel od čitateľnej časti
 * exportu sa z nej dá všetko obnoviť bez straty. Ide všeobecne po stĺpcoch databázy, takže nová
 * tabuľka alebo stĺpec sa zálohuje sám a nedá sa naň zabudnúť.
 */
internal object Zaloha {

    const val KLUC = "zaloha"
    private const val FORMAT = 1

    /** Dočasný stav prehrávača a kontroly aktualizácií - do zálohy nepatrí. */
    private val DOCASNE = setOf("beziaci_trening_id", "posledna_seria_ms", "posledna_kontrola_aktualizacie", "auto_zaloha_den", "auto_zaloha_trening")

    fun vytvor(db: SupportSQLiteDatabase, prefs: SharedPreferences) = JSONObject().apply {
        put("format", FORMAT)
        put("verzia_databazy", db.version)
        put("tabulky", JSONObject().apply { tabulky(db).forEach { put(it, riadky(db, it)) } })
        put("nastavenia", nastavenia(prefs))
    }

    fun obsah(koren: JSONObject, verziaDatabazy: Int): ObsahZalohy {
        if (koren.optString("appka") != "Cvičíme") throw ChybnaZaloha("Toto nie je záloha z appky Cvičíme.")
        val z = koren.optJSONObject(KLUC)
            ?: throw ChybnaZaloha("Táto záloha je zo staršej verzie appky a dá sa len čítať. Obnoviť sa dajú zálohy od verzie 0.12.1.")
        if (z.optInt("format") > FORMAT || z.optInt("verzia_databazy", Int.MAX_VALUE) > verziaDatabazy) {
            throw ChybnaZaloha("Záloha je z novšej verzie appky. Najprv appku aktualizuj.")
        }
        val t = z.optJSONObject("tabulky") ?: throw ChybnaZaloha("Záloha je poškodená.")
        if (POVINNE.any { t.optJSONArray(it) == null }) throw ChybnaZaloha("Záloha je poškodená - chýba v nej časť denníka.")
        return ObsahZalohy(
            epochDen = koren.optLong("exportovane_epoch_den"),
            treningov = t.getJSONArray("trening").let { a -> (0 until a.length()).count { a.getJSONObject(it).optInt("dokonceny") == 1 } },
            serii = t.getJSONArray("seria").length(),
        )
    }

    /** Nahradí obsah denníka. Volať v transakcii - pri akejkoľvek chybe ostane pôvodný stav. */
    fun obnovTabulky(db: SupportSQLiteDatabase, koren: JSONObject) {
        val tabulky = koren.getJSONObject(KLUC).getJSONObject("tabulky")
        for (nazov in tabulky(db)) {
            db.execSQL("DELETE FROM `$nazov`")
            val riadky = tabulky.optJSONArray(nazov) ?: continue
            val stlpce = stlpce(db, nazov)
            for (i in 0 until riadky.length()) {
                val r = riadky.getJSONObject(i)
                val hodnoty = ContentValues()
                for (s in stlpce) {
                    when (val h = r.opt(s.nazov)) {
                        // Stĺpec, ktorý v staršej zálohe ešte nebol: predvolená hodnota databázy, inak prázdna.
                        null -> if (s.povinny && !s.maPredvolenu) {
                            if (s.typ == "TEXT") hodnoty.put(s.nazov, "") else hodnoty.put(s.nazov, 0)
                        }
                        JSONObject.NULL -> hodnoty.putNull(s.nazov)
                        is Int -> hodnoty.put(s.nazov, h)
                        is Long -> hodnoty.put(s.nazov, h)
                        is Number -> hodnoty.put(s.nazov, h.toDouble())
                        else -> hodnoty.put(s.nazov, h.toString())
                    }
                }
                db.insert(nazov, SQLiteDatabase.CONFLICT_ABORT, hodnoty)
            }
        }
    }

    fun obnovNastavenia(prefs: SharedPreferences, koren: JSONObject) {
        val n = koren.getJSONObject(KLUC).optJSONObject("nastavenia") ?: return
        prefs.edit().apply {
            prefs.all.keys.filter { it !in DOCASNE }.forEach { remove(it) }
            n.keys().forEach { k ->
                val o = n.getJSONObject(k)
                when (o.getString("t")) {
                    "b" -> putBoolean(k, o.getBoolean("h"))
                    "i" -> putInt(k, o.getInt("h"))
                    "l" -> putLong(k, o.getLong("h"))
                    "f" -> putFloat(k, o.getDouble("h").toFloat())
                    "s" -> putString(k, o.getString("h"))
                }
            }
        }.apply()
    }

    private val POVINNE = listOf("profil", "trening", "seria", "seria_partia", "uroven_rebrika")

    private fun nastavenia(prefs: SharedPreferences) = JSONObject().apply {
        prefs.all.filterKeys { it !in DOCASNE }.forEach { (k, h) ->
            val typ = when (h) {
                is Boolean -> "b"
                is Int -> "i"
                is Long -> "l"
                is Float -> "f"
                is String -> "s"
                else -> return@forEach
            }
            put(k, JSONObject().put("t", typ).put("h", if (h is Float) h.toDouble() else h))
        }
    }

    private fun tabulky(db: SupportSQLiteDatabase): List<String> = db.query(
        "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' " +
            "AND name NOT LIKE 'room_%' AND name != 'android_metadata' ORDER BY name"
    ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }

    private data class Stlpec(val nazov: String, val typ: String, val povinny: Boolean, val maPredvolenu: Boolean)

    private fun stlpce(db: SupportSQLiteDatabase, tabulka: String): List<Stlpec> =
        db.query("PRAGMA table_info(`$tabulka`)").use { c ->
            buildList { while (c.moveToNext()) add(Stlpec(c.getString(1), c.getString(2), c.getInt(3) == 1, !c.isNull(4))) }
        }

    private fun riadky(db: SupportSQLiteDatabase, tabulka: String) = JSONArray().apply {
        db.query("SELECT * FROM `$tabulka`").use { c ->
            while (c.moveToNext()) {
                put(JSONObject().apply {
                    for (i in 0 until c.columnCount) {
                        put(
                            c.getColumnName(i),
                            when (c.getType(i)) {
                                Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                                Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                                Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                                else -> c.getString(i)
                            },
                        )
                    }
                })
            }
        }
    }
}
