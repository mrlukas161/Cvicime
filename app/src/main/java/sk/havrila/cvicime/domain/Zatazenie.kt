package sk.havrila.cvicime.domain

import sk.havrila.cvicime.data.katalog.rozparsujPartie
import sk.havrila.cvicime.data.model.Blok
import sk.havrila.cvicime.data.model.Partia

/** Koľko práce dostala ktorá partia - podklad pre mapu svalov. */
object Zatazenie {

    /** Bloky, ktoré svaly naozaj zaťažia (tie isté, čo sa rátajú do týždenného objemu). */
    private val ZATAZUJU = setOf(Blok.SKILL, Blok.SILA, Blok.KONDICIA, Blok.KRUH)

    /** [serie] = partie cviku („hrudnik:1.0,triceps:0.5") a počet sérií. */
    fun zoSerii(serie: List<Pair<String, Int>>): Map<Partia, Double> {
        val spolu = mutableMapOf<Partia, Double>()
        for ((partie, pocet) in serie) for ((kluc, vaha) in rozparsujPartie(partie)) {
            val p = Partia.z(kluc) ?: continue
            spolu[p] = (spolu[p] ?: 0.0) + vaha * pocet
        }
        return spolu
    }

    fun zPlanu(plan: PlanTreningu): Map<Partia, Double> = zoSerii(
        plan.vsetkyPolozky.filter { it.first in ZATAZUJU }.map { (_, p) -> p.cvik.partie to p.serie }
    )

    /** Sýtosť farby 0..1 voči najviac zaťaženej partii; aj málo zaťažená musí byť na mape vidno. */
    fun intenzity(zatazenie: Map<Partia, Double>): Map<Partia, Float> {
        val max = zatazenie.values.maxOrNull()?.takeIf { it > 0 } ?: return emptyMap()
        return zatazenie.filterValues { it > 0 }.mapValues { (_, x) -> (0.3 + 0.7 * x / max).toFloat() }
    }

    /** Najviac zaťažené partie slovom, napr. „Hrudník, Triceps". */
    fun hlavne(zatazenie: Map<Partia, Double>, kolko: Int = 3): List<Partia> =
        zatazenie.entries.filter { it.value > 0 }.sortedByDescending { it.value }.take(kolko).map { it.key }

    /** Ako čerstvo je partia po záťaži: dnes 1, pred tromi dňami a viac 0. */
    fun cerstvost(poslednaZataz: Map<Partia, Long>, dnes: Long): Map<Partia, Float> =
        poslednaZataz.mapValues { (_, den) -> (1f - (dnes - den).coerceAtLeast(0) / 3f).coerceIn(0f, 1f) }.filterValues { it > 0f }
}
