package sk.havrila.cvicime.trening

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import sk.havrila.cvicime.data.Repozitar
import sk.havrila.cvicime.data.model.Blok
import sk.havrila.cvicime.data.model.Rir
import sk.havrila.cvicime.domain.PlanBloku
import sk.havrila.cvicime.domain.PlanPolozka
import sk.havrila.cvicime.domain.StylTreningu
import sk.havrila.cvicime.ui.obrazovky.KrokTreningu
import sk.havrila.cvicime.ui.obrazovky.OtazkaPriznaku
import sk.havrila.cvicime.ui.obrazovky.PartnerKrok
import sk.havrila.cvicime.ui.obrazovky.PartnerStopa
import sk.havrila.cvicime.ui.obrazovky.PartnerZapis
import sk.havrila.cvicime.ui.obrazovky.StavPrehravaca
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Kde sa tréning práve nachádza - toľko, aby sa po zabití appky dalo pokračovať presne tam.
 * Odcvičené série tu NIE SÚ, tie sú v denníku; tu je len plán a miesto v ňom.
 */
data class RozrobenyTrening(
    val treningId: Long,
    val ulozeneMs: Long,
    val stav: StavPrehravaca,
    val index: Int,
    val kroky: List<KrokTreningu>,
    val bloky: List<PlanBloku>,
    val hlavnyId: Long,
    val minuty: Int,
    val styl: StylTreningu,
    val jeSablona: Boolean,
    val poradieSerie: Int,
    val partner: PartnerStopa? = null,
    /** séria druhého dospelého, ktorá ešte nebola zapísaná do denníka */
    val partnerZapis: PartnerZapis? = null,
    /** otázka na telo k poslednej sérii hlavného (séria je zapísaná, odpoveď sa k nej dopisuje) */
    val otazkaPriznaku: OtazkaPriznaku? = null,
    val deti: List<Long> = emptyList(),
    val labky: Int = 0,
    val detiSpravili: List<String> = emptyList(),
    val zvieraDnes: Boolean = false,
    val popisane: Set<String> = emptySet(),
    /** cviky vymenené počas tréningu: miesto v pláne -> čo tam bolo pôvodne */
    val povodne: Map<Pair<Blok, Int>, PlanPolozka> = emptyMap(),
)

/**
 * Jeden súbor vo vnútornom úložisku. Zapisuje sa pri každej zmene kroku - vždy celý nanovo
 * a výmenou, aby po zabití uprostred zápisu ostal predošlý, nie polovičný. */
object RozrobenyUlozisko {

    private const val TAG = "RozrobenyTrening"
    private const val SUBOR = "rozrobeny_trening.json"

    /** Po dlhšom čase už nejde o ten istý tréning - ostane len ponuka uzavrieť ho. */
    const val PLATI_MS = 3 * 60 * 60 * 1000L

    private fun subor(repo: Repozitar) = File(repo.priecinok, SUBOR)

    suspend fun uloz(repo: Repozitar, r: RozrobenyTrening): Unit = withContext(Dispatchers.IO) {
        val f = subor(repo)
        runCatching {
            f.parentFile?.mkdirs()
            val novy = File(f.path + ".novy")
            novy.writeText(naJson(r).toString())
            Files.move(novy.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }.onFailure { Log.w(TAG, "Uloženie zlyhalo: ${it.message}") }
    }

    suspend fun zmaz(repo: Repozitar) { withContext(Dispatchers.IO) { subor(repo).delete() } }

    /** Dá sa v tomto tréningu ešte pokračovať? */
    suspend fun daSaPokracovat(repo: Repozitar, teraz: Long = System.currentTimeMillis()): Boolean =
        nacitaj(repo, teraz) != null

    /**
     * null = nie je v čom pokračovať: súbor chýba alebo je poškodený, tréning je už uzavretý,
     * ubehli viac než 3 hodiny alebo niektorý cvik medzičasom zmizol z katalógu.
     */
    suspend fun nacitaj(
        repo: Repozitar,
        teraz: Long = System.currentTimeMillis(),
        /** true = na uzavretie tréningu stačí aj starý súbor (dopíše sa z neho, čo v denníku chýba) */
        ajStary: Boolean = false,
    ): RozrobenyTrening? =
        withContext(Dispatchers.IO) {
            try {
                val json = JSONObject(subor(repo).readText())
                if (!ajStary && teraz - json.getLong("ulozene") !in 0..PLATI_MS) return@withContext null
                val t = repo.denik.trening(json.getLong("trening")) ?: return@withContext null
                if (t.dokonceny) null else zosulad(zJson(json, repo), repo)
            } catch (_: java.io.FileNotFoundException) {
                null
            } catch (t: Exception) {
                Log.w(TAG, "Načítanie zlyhalo: ${t.message}")
                null
            }
        }

    /**
     * Denník sa zapisuje pred súborom, takže po zabití medzi nimi môže mať o sériu viac. Tá sa už
     * nesmie ponúknuť znova (vznikla by dvakrát) - miesto v pláne sa posunie za ňu.
     */
    private suspend fun zosulad(r: RozrobenyTrening, repo: Repozitar): RozrobenyTrening {
        val navyse = repo.denik.serieTreningu(r.treningId).filter { it.poradie > r.poradieSerie }
        if (navyse.isEmpty()) return r
        val hlavneho = navyse.count { it.ucastnikId == r.hlavnyId }
        val koniec = r.index + hlavneho > r.kroky.lastIndex
        return r.copy(
            poradieSerie = navyse.maxOf { it.poradie },
            index = (r.index + hlavneho).coerceAtMost(r.kroky.lastIndex),
            stav = if (hlavneho == 0) r.stav else if (koniec) StavPrehravaca.PRIDAT else StavPrehravaca.PAUZA,
            partnerZapis = r.partnerZapis?.takeIf { navyse.none { s -> s.ucastnikId != r.hlavnyId } },
        )
    }

    // ---------------------------------------------------------------- JSON

    private fun naJson(r: RozrobenyTrening) = JSONObject().apply {
        put("trening", r.treningId); put("ulozene", r.ulozeneMs); put("stav", r.stav.name); put("index", r.index)
        put("hlavny", r.hlavnyId); put("minuty", r.minuty); put("styl", r.styl.kluc); put("sablona", r.jeSablona)
        put("poradie", r.poradieSerie)
        put("kroky", JSONArray().apply { r.kroky.forEach { put(krok(it)) } })
        put("bloky", JSONArray().apply {
            r.bloky.forEach { b ->
                put(JSONObject().put("blok", b.blok.kluc).put("polozky", JSONArray().apply { b.polozky.forEach { put(polozka(it)) } }))
            }
        })
        r.partner?.let { p ->
            put("partner", JSONObject().put("id", p.ucastnikId).put("meno", p.meno).put("farba", p.farba).putOpt("otazka", p.otazka))
        }
        r.partnerZapis?.let { z ->
            put("partner_zapis", JSONObject().apply {
                put("krok", partnerKrok(z.krok)); put("blok", z.blok.kluc); put("hodnota", z.hodnota)
                putOpt("rir", z.rir?.hodnota); put("priznak", z.priznak)
                put("pyta_rezervu", z.pytaRezervu); put("pyta_pocet", z.pytaPocet); putOpt("kg", z.zatazKg)
            })
        }
        r.otazkaPriznaku?.let { o ->
            put("otazka_tela", JSONObject().put("cvik", o.nazovCviku).put("otazka", o.otazka).put("priznak", o.priznak))
        }
        put("deti", JSONArray(r.deti)); put("labky", r.labky); put("deti_spravili", JSONArray(r.detiSpravili))
        put("zviera_dnes", r.zvieraDnes); put("popisane", JSONArray(r.popisane.toList()))
        put("povodne", JSONArray().apply {
            r.povodne.forEach { (kde, p) -> put(JSONObject().put("blok", kde.first.kluc).put("miesto", kde.second).put("polozka", polozka(p))) }
        })
    }

    private fun krok(k: KrokTreningu) = JSONObject().apply {
        put("blok", k.blok.kluc); put("polozka", polozka(k.polozka)); put("seria", k.cisloSerie); put("z", k.zoSerii)
        k.partner?.let { put("partner", partnerKrok(it)) }
        put("pauza", k.pauzaPoS); put("miesto", k.miesto)
    }

    private fun partnerKrok(p: PartnerKrok) =
        JSONObject().put("polozka", polozka(p.polozka)).put("seria", p.cisloSerie).put("z", p.zoSerii)

    private fun polozka(p: PlanPolozka) = JSONObject().apply {
        put("cvik", p.cvik.id); put("rebrik", p.rebrikId); put("rebrik_nazov", p.rebrikNazov)
        put("serie", p.serie); put("ciel", p.ciel); put("pauza", p.pauzaS); put("rir", p.cielRir)
        putOpt("na_cas", p.naCasS); put("naposledy", JSONArray(p.naposledy)); putOpt("par", p.par)
        put("prechod", p.prechodS); put("bez_otazky", p.bezOtazky); putOpt("kg", p.zatazKg)
    }

    private suspend fun zJson(j: JSONObject, repo: Repozitar): RozrobenyTrening {
        val cviky = mutableMapOf<String, sk.havrila.cvicime.data.katalog.CvikEntity>()

        suspend fun polozka(o: JSONObject): PlanPolozka {
            val id = o.getString("cvik")
            val cvik = cviky[id] ?: (repo.cvikPreVlastny(id) ?: error("cvik $id už neexistuje")).also { cviky[id] = it }
            return PlanPolozka(
                cvik = cvik,
                rebrikId = o.getString("rebrik"),
                rebrikNazov = o.getString("rebrik_nazov"),
                serie = o.getInt("serie"),
                ciel = o.getInt("ciel"),
                pauzaS = o.getInt("pauza"),
                cielRir = o.getInt("rir"),
                naCasS = o.cislo("na_cas"),
                naposledy = o.getJSONArray("naposledy").let { a -> (0 until a.length()).map { a.getInt(it) } },
                par = o.cislo("par"),
                prechodS = o.getInt("prechod"),
                bezOtazky = o.getBoolean("bez_otazky"),
                zatazKg = o.desatinne("kg"),
            )
        }

        suspend fun partnerKrok(o: JSONObject) = PartnerKrok(polozka(o.getJSONObject("polozka")), o.getInt("seria"), o.getInt("z"))

        val kroky = j.getJSONArray("kroky").objekty().map { o ->
            KrokTreningu(
                blok = Blok.z(o.getString("blok")),
                polozka = polozka(o.getJSONObject("polozka")),
                cisloSerie = o.getInt("seria"),
                zoSerii = o.getInt("z"),
                partner = o.optJSONObject("partner")?.let { partnerKrok(it) },
                pauzaPoS = o.getInt("pauza"),
                miesto = o.getInt("miesto"),
            )
        }
        val index = j.getInt("index")
        require(index in kroky.indices) { "krok $index mimo plánu" }
        return RozrobenyTrening(
            treningId = j.getLong("trening"),
            ulozeneMs = j.getLong("ulozene"),
            stav = StavPrehravaca.valueOf(j.getString("stav")),
            index = index,
            kroky = kroky,
            bloky = j.getJSONArray("bloky").objekty().map { b ->
                PlanBloku(Blok.z(b.getString("blok")), b.getJSONArray("polozky").objekty().map { polozka(it) })
            },
            hlavnyId = j.getLong("hlavny"),
            minuty = j.getInt("minuty"),
            styl = StylTreningu.z(j.getString("styl")),
            jeSablona = j.getBoolean("sablona"),
            poradieSerie = j.getInt("poradie"),
            partner = j.optJSONObject("partner")?.let {
                PartnerStopa(it.getLong("id"), it.getString("meno"), it.getInt("farba"), if (it.has("otazka")) it.getString("otazka") else null)
            },
            partnerZapis = j.optJSONObject("partner_zapis")?.let { z ->
                PartnerZapis(
                    krok = partnerKrok(z.getJSONObject("krok")),
                    blok = Blok.z(z.getString("blok")),
                    hodnota = z.getInt("hodnota"),
                    rir = z.cislo("rir")?.let { Rir.z(it) },
                    priznak = z.getBoolean("priznak"),
                    pytaRezervu = z.getBoolean("pyta_rezervu"),
                    pytaPocet = z.getBoolean("pyta_pocet"),
                    zatazKg = z.desatinne("kg"),
                )
            },
            otazkaPriznaku = j.optJSONObject("otazka_tela")?.let {
                OtazkaPriznaku(it.getString("cvik"), it.getString("otazka"), it.getBoolean("priznak"))
            },
            deti = j.getJSONArray("deti").let { a -> (0 until a.length()).map { a.getLong(it) } },
            labky = j.getInt("labky"),
            detiSpravili = j.getJSONArray("deti_spravili").texty(),
            zvieraDnes = j.getBoolean("zviera_dnes"),
            popisane = j.getJSONArray("popisane").texty().toSet(),
            // Súbor z 0.12.1 to ešte nemá.
            povodne = j.optJSONArray("povodne")?.objekty()?.associate {
                (Blok.z(it.getString("blok")) to it.getInt("miesto")) to polozka(it.getJSONObject("polozka"))
            }.orEmpty(),
        )
    }

    private fun JSONArray.objekty() = (0 until length()).map { getJSONObject(it) }
    private fun JSONArray.texty() = (0 until length()).map { getString(it) }
    private fun JSONObject.cislo(k: String): Int? = if (has(k) && !isNull(k)) getInt(k) else null
    private fun JSONObject.desatinne(k: String): Double? = if (has(k) && !isNull(k)) getDouble(k) else null
}
