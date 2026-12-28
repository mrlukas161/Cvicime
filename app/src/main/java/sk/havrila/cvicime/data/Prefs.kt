package sk.havrila.cvicime.data

import sk.havrila.cvicime.domain.Jednorucky
import android.content.Context
import sk.havrila.cvicime.domain.DlzkaPauz
import sk.havrila.cvicime.domain.NastavenieTreningu
import sk.havrila.cvicime.domain.PocetZrucnosti
import sk.havrila.cvicime.domain.StylTreningu
import sk.havrila.cvicime.domain.VlastnePauzy
import sk.havrila.cvicime.trening.RezimZvuku

/** Drobné nastavenia, ktoré nemá zmysel držať v databáze. */
class Prefs(context: Context) {

    private val p = context.applicationContext.getSharedPreferences("cvicime", Context.MODE_PRIVATE)

    /** Celý súbor nastavení - len pre zálohu a obnovu. */
    internal val vsetko get() = p

    var poslednyPozdravDen: Long
        get() = p.getLong("posledny_pozdrav_den", 0)
        set(v) = p.edit().putLong("posledny_pozdrav_den", v).apply()

    /** Naposledy zvolený dostupný čas (minúty) - predvyplní sa nabudúce. */
    var poslednyCasMinut: Int
        get() = p.getInt("posledny_cas_minut", 30)
        set(v) = p.edit().putInt("posledny_cas_minut", v).apply()

    var hlasZapnuty: Boolean
        get() = p.getBoolean("hlas_zapnuty", true)
        set(v) = p.edit().putBoolean("hlas_zapnuty", v).apply()

    /** Zvuk prehrávača (tlačidlo reproduktora). Kým nie je zvolený, odvodí sa zo starého prepínača hlasu. */
    var rezimZvuku: RezimZvuku
        get() = RezimZvuku.z(p.getString("rezim_zvuku", null))
            ?: if (hlasZapnuty) RezimZvuku.HLAS else RezimZvuku.PIPANIE
        set(v) = p.edit().putString("rezim_zvuku", v.kluc).apply()

    /** Obmedzenia hlavného používateľa (kľúče [sk.havrila.cvicime.data.model.Obmedzenie] oddelené čiarkou). */
    var mojeObmedzenia: String
        get() = p.getString("moje_obmedzenia", "") ?: ""
        set(v) = p.edit().putString("moje_obmedzenia", v).apply()

    /** Hlasové povely (po sérii sa appka spýta a chvíľu počúva). Vyžaduje povolenie mikrofónu. */
    var hlasovePovely: Boolean
        get() = p.getBoolean("hlasove_povely", false)
        set(v) = p.edit().putBoolean("hlasove_povely", v).apply()

    /** Hlas pri cviku povie aj krátky popis, ako sa robí (prvé pokyny). */
    var hlasPopis: Boolean
        get() = p.getBoolean("hlas_popis", true)
        set(v) = p.edit().putBoolean("hlas_popis", v).apply()

    /** Druhý dospelý cvičí popri tebe všetko na čas? null = ako „Ako dnes". */
    fun naCasUcastnika(id: Long): Boolean? =
        if (p.contains("na_cas_$id")) p.getBoolean("na_cas_$id", false) else null

    fun nastavNaCasUcastnika(id: Long, naCas: Boolean) = p.edit().putBoolean("na_cas_$id", naCas).apply()

    /** Prehrávač s väčším písmom a číslami na zrkadlenie na TV. */
    var tvRezim: Boolean
        get() = p.getBoolean("tv_rezim", false)
        set(v) = p.edit().putBoolean("tv_rezim", v).apply()

    /** Počas tréningu držať obrazovku na ležato (telefón leží, obraz ide na TV). */
    var zamknutNaLezato: Boolean
        get() = p.getBoolean("zamknut_na_lezato", false)
        set(v) = p.edit().putBoolean("zamknut_na_lezato", v).apply()

    /** „Ako dnes" - pamätá sa posledná voľba. */
    var nastavenieTreningu: NastavenieTreningu
        get() = NastavenieTreningu(
            styl = StylTreningu.z(p.getString("styl_treningu", null)),
            vsetkoNaCas = p.getBoolean("vsetko_na_cas", false),
            pracaS = p.getInt("praca_s", 40),
            pauzy = DlzkaPauz.z(p.getString("dlzka_pauz", null)),
            vlastnePauzy = VlastnePauzy().let { v ->
                VlastnePauzy(
                    serieS = p.getInt("pauza_serie_s", v.serieS),
                    parS = p.getInt("pauza_par_s", v.parS),
                    kruhS = p.getInt("pauza_kruh_s", v.kruhS),
                    koloS = p.getInt("pauza_kolo_s", v.koloS),
                )
            },
            zrucnosti = PocetZrucnosti.z(p.getString("pocet_zrucnosti", null)),
        )
        set(v) = p.edit()
            .putString("styl_treningu", v.styl.kluc)
            .putBoolean("vsetko_na_cas", v.vsetkoNaCas)
            .putInt("praca_s", v.pracaS)
            .putString("dlzka_pauz", v.pauzy.kluc)
            .putString("pocet_zrucnosti", v.zrucnosti.kluc)
            .putInt("pauza_serie_s", v.vlastnePauzy.serieS)
            .putInt("pauza_par_s", v.vlastnePauzy.parS)
            .putInt("pauza_kruh_s", v.vlastnePauzy.kruhS)
            .putInt("pauza_kolo_s", v.vlastnePauzy.koloS)
            .apply()

    var vibracieZapnute: Boolean
        get() = p.getBoolean("vibracie_zapnute", true)
        set(v) = p.edit().putBoolean("vibracie_zapnute", v).apply()

    var obrazovkaStaleZapnuta: Boolean
        get() = p.getBoolean("obrazovka_stale_zapnuta", true)
        set(v) = p.edit().putBoolean("obrazovka_stale_zapnuta", v).apply()

    /** Bol už používateľovi vysvetlený prvý mesiac (neurálne adaptácie)? */
    var vysvetlenyPrvyMesiac: Boolean
        get() = p.getBoolean("vysvetleny_prvy_mesiac", false)
        set(v) = p.edit().putBoolean("vysvetleny_prvy_mesiac", v).apply()

    var poslednaKontrolaAktualizacie: Long
        get() = p.getLong("posledna_kontrola_aktualizacie", 0)
        set(v) = p.edit().putLong("posledna_kontrola_aktualizacie", v).apply()

    /** Id rozcvičeného tréningu, ktorý sa má po návrate do appky obnoviť. */
    var beziaciTreningId: Long
        get() = p.getLong("beziaci_trening_id", -1)
        set(v) = p.edit().putLong("beziaci_trening_id", v).apply()

    /** Jednoručky doma (váha jednej a krok). */
    var jednorucky: Jednorucky
        get() = Jednorucky().let { d ->
            Jednorucky(
                maxKg = p.getFloat("jednorucka_max_kg", d.maxKg.toFloat()).toDouble(),
                krokKg = p.getFloat("jednorucka_krok_kg", d.krokKg.toFloat()).toDouble(),
            )
        }
        set(v) = p.edit().putFloat("jednorucka_max_kg", v.maxKg.toFloat()).putFloat("jednorucka_krok_kg", v.krokKg.toFloat()).apply()

    /** Váha na najbližší tréning pre cvik a cvičiaceho; null = ešte sa neurčila. */
    fun zataz(ucastnikId: Long, cvikId: String): Double? =
        "zataz_${ucastnikId}_$cvikId".let { if (p.contains(it)) p.getFloat(it, 0f).toDouble() else null }

    fun ulozZataz(ucastnikId: Long, cvikId: String, kg: Double) =
        p.edit().putFloat("zataz_${ucastnikId}_$cvikId", kg.toFloat()).apply()

    /** Kedy sa zapísala posledná séria - podľa nej sa uzavrie tréning, ktorý niekto nechal otvorený. */
    var poslednaSeriaMs: Long
        get() = p.getLong("posledna_seria_ms", 0)
        set(v) = p.edit().putLong("posledna_seria_ms", v).apply()

    /** Raz za týždeň uložiť zálohu do Downloads/Cvicime. */
    var autoZaloha: Boolean
        get() = p.getBoolean("auto_zaloha", true)
        set(v) = p.edit().putBoolean("auto_zaloha", v).apply()

    /** Kedy (epochDay) sa naposledy uložila automatická záloha a po ktorom tréningu. */
    var autoZalohaDen: Long
        get() = p.getLong("auto_zaloha_den", 0)
        set(v) = p.edit().putLong("auto_zaloha_den", v).apply()

    var autoZalohaTrening: Long
        get() = p.getLong("auto_zaloha_trening", 0)
        set(v) = p.edit().putLong("auto_zaloha_trening", v).apply()

    /** Deň, kedy sa naposledy položila otázka na prekážku - aby sa nepýtala dvakrát. */
    var prekazkaDen: Long
        get() = p.getLong("prekazka_den", 0)
        set(v) = p.edit().putLong("prekazka_den", v).apply()
}
