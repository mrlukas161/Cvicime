package sk.havrila.cvicime.domain

import sk.havrila.cvicime.data.denik.SeriaEntity
import sk.havrila.cvicime.data.katalog.CvikEntity
import sk.havrila.cvicime.data.model.Meranie
import sk.havrila.cvicime.data.model.Naradie

/** Nakladacie jednoručky doma: [maxKg] = najviac na jednu jednoručku, [krokKg] = o koľko sa dá pridať. */
data class Jednorucky(val maxKg: Double = 20.0, val krokKg: Double = 1.25)

/**
 * Váha jednoručiek. Vždy ide o váhu JEDNEJ jednoručky, aj keď cvik používa dve.
 * Najprv rastú opakovania v pásme, potom váha o krok (a opakovania znova od spodku) - až keď
 * jednoručky nestačia, prichádza ťažší cvik rebríka.
 */
object Zataz {

    fun jeSoZatazou(cvik: CvikEntity): Boolean =
        cvik.naradie.split(",").any { it.trim() == Naradie.JEDNORUCKY.kluc }

    /**
     * Prvý návrh, kým cvik nemá históriu. Zámerne opatrný odhad z praxe, nie meranie -
     * po prvej sérii sa upraví podľa človeka.
     */
    private val ZACIATOK_KG = mapOf(
        "tlak-nad-hlavu" to 5.0, "upazovanie" to 2.5, "veslovanie" to 7.5, "zadne-delty" to 2.5,
        "biceps" to 5.0, "predlaktia" to 2.5, "drep" to 7.5, "vypady" to 5.0, "sldl" to 7.5,
        "most" to 10.0, "vypony" to 7.5, "dipy" to 2.5, "pritahy" to 2.5,
    )

    fun zaciatok(cvik: CvikEntity, j: Jednorucky): Double = zaokruhli(ZACIATOK_KG[cvik.rebrikId] ?: 5.0, j)

    /** Na násobok kroku, najmenej jeden krok, najviac [Jednorucky.maxKg]. */
    fun zaokruhli(kg: Double, j: Jednorucky): Double =
        (Math.round(kg / j.krokKg) * j.krokKg).coerceAtMost(j.maxKg).coerceAtLeast(minOf(j.krokKg, j.maxKg))

    fun posun(kg: Double, kroky: Int, j: Jednorucky): Double = zaokruhli(kg + kroky * j.krokKg, j)

    /**
     * Váha nabudúce podľa odcvičených sérií jedného cviku:
     *  - horný cieľ s rezervou v dvoch sériách → o krok viac (o dva, keď všade ostalo 3 a viac),
     *  - ani spodný cieľ a všetko na doraz → o krok menej,
     *  - inak, pri príznaku tela a pri sériách na čas bez počítania → rovnako.
     */
    fun nabuduce(serie: List<SeriaEntity>, cvik: CvikEntity, j: Jednorucky): Double? {
        val kg = serie.lastOrNull { it.zatazKg != null && !it.preskocena }?.zatazKg ?: return null
        val platne = serie.filter {
            it.zatazKg == kg && !it.preskocena && it.skutocnaHodnota != null && it.meranie != Meranie.CAS.kluc
        }
        if (platne.isEmpty() || serie.any { it.priznak }) return kg
        return when {
            Pravidla.maPostupitVyssie(platne, cvik) -> posun(kg, if (platne.all { (it.rir ?: 0) >= 3 }) 2 else 1, j)
            Pravidla.maKlesnutNizsie(platne, cvik) -> posun(kg, -1, j)
            else -> kg
        }
    }
}
