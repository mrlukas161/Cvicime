package sk.havrila.cvicime.domain

import sk.havrila.cvicime.data.model.Blok
import sk.havrila.cvicime.data.model.Meranie

/**
 * Jedna séria v poradí, v akom sa reálne odcvičí, a koľko sa po nej oddychuje.
 * [kolo]/[kol] má zmysel pri pároch a v kruhu (kolo 2 z 3), inak je to číslo série.
 */
data class RozvrhKrok(
    val blok: Blok,
    val polozka: PlanPolozka,
    val cisloSerie: Int,
    val zoSerii: Int,
    val pauzaPoS: Int,
)

/** Séria ide na odpočet: výdrž, alebo cvik na opakovania cvičený na čas. */
fun PlanPolozka.jeNaCas(): Boolean = naCasS != null || Meranie.z(cvik.meranie) == Meranie.VYDRZ

/** Dĺžka odpočtu série. Jednostranná výdrž má cieľ na každú stranu, preto beží dvojnásobok. */
fun PlanPolozka.sekundOdpoctu(): Int = naCasS ?: if (cvik.jednostranny) ciel * 2 else ciel

/** Počas odpočtu treba v polovici vymeniť stranu. */
fun PlanPolozka.meniStranu(): Boolean = cvik.jednostranny && jeNaCas()

/**
 * Z plánu urobí poradie sérií. Tu sa rozhoduje o pároch a kruhu - prehrávač už len ide krok za krokom.
 *  - samostatný cvik: všetky jeho série za sebou, po každej [PlanPolozka.pauzaS],
 *  - pár (rovnaké [PlanPolozka.par]): A1 → krátky prechod → A2 → pauza → A1 …,
 *  - kruh: kolo = každý cvik raz s prechodom, po kole dlhšia pauza.
 */
object Rozvrh {

    fun kroky(plan: PlanTreningu): List<RozvrhKrok> = plan.bloky.flatMap { kroky(it) }

    fun kroky(blok: PlanBloku): List<RozvrhKrok> {
        if (blok.blok == Blok.KRUH) return kruh(blok)
        val vysledok = mutableListOf<RozvrhKrok>()
        val spracovane = mutableSetOf<Int>()
        blok.polozky.forEachIndexed { i, p ->
            if (i in spracovane) return@forEachIndexed
            val par = p.par
            if (par == null) {
                spracovane += i
                (1..p.serie).forEach { s -> vysledok += RozvrhKrok(blok.blok, p, s, p.serie, p.pauzaS) }
                return@forEachIndexed
            }
            val clenovia = blok.polozky.withIndex().filter { it.value.par == par }
            spracovane += clenovia.map { it.index }
            val kol = clenovia.maxOf { it.value.serie }
            for (s in 1..kol) {
                val vKole = clenovia.filter { s <= it.value.serie }
                vKole.forEachIndexed { j, c ->
                    val posledny = j == vKole.lastIndex
                    vysledok += RozvrhKrok(
                        blok = blok.blok,
                        polozka = c.value,
                        cisloSerie = s,
                        zoSerii = c.value.serie,
                        pauzaPoS = if (posledny) c.value.pauzaS else c.value.prechodS,
                    )
                }
            }
        }
        return vysledok
    }

    private fun kruh(blok: PlanBloku): List<RozvrhKrok> {
        val kol = blok.polozky.maxOfOrNull { it.serie } ?: return emptyList()
        return (1..kol).flatMap { k ->
            val vKole = blok.polozky.filter { k <= it.serie }
            vKole.mapIndexed { j, p ->
                RozvrhKrok(
                    blok = blok.blok,
                    polozka = p,
                    cisloSerie = k,
                    zoSerii = kol,
                    pauzaPoS = if (j == vKole.lastIndex) p.pauzaS else p.prechodS,
                )
            }
        }
    }

    /**
     * Sekundy práce jednej série - na čas podľa odpočtu, inak odhad z opakovaní.
     * Jednostranný cvik (cieľ platí na každú stranu) trvá dvakrát dlhšie; pri cviku na čas
     * sa strany vystriedajú v polovici toho istého odpočtu.
     */
    fun sekundPrace(p: PlanPolozka): Int {
        if (p.jeNaCas()) return p.sekundOdpoctu()
        val jednaStrana = when (Meranie.z(p.cvik.meranie)) {
            Meranie.VYDRZ, Meranie.CAS -> p.ciel
            Meranie.VZDIALENOST -> 30
            // ~3,5 s na opakovanie (alebo tempo z katalógu, napr. výdrž panvového dna + oddych);
            // kratšia séria než 20 s reálne netrvá
            Meranie.OPAKOVANIA -> (p.ciel * (p.cvik.sekundyOpakovania?.toDouble() ?: 3.5)).toInt().coerceAtLeast(20)
        }
        return if (p.cvik.jednostranny) jednaStrana * 2 else jednaStrana
    }

    /** Bloky, po ktorých sérii sa prehrávač pýta na počet a rezervu - odpoveď zaberie pár sekúnd. */
    private val BLOKY_S_OTAZKOU = setOf(Blok.SILA, Blok.SKILL, Blok.KONDICIA)

    /**
     * Pýta sa appka po tejto sérii na počet a rezervu? Séria opakovaní na čas sa nepýta nikdy
     * (ruky sú voľné, nikto nepočíta); výdrž sa pýta, len keď sa necvičí celé na čas.
     */
    fun pytaSaPoSerii(blok: Blok, p: PlanPolozka): Boolean =
        blok in BLOKY_S_OTAZKOU && p.naCasS == null && !(p.bezOtazky && p.jeNaCas())

    /** Odhad sekúnd na odpoveď po sérii (počet + rezerva). */
    const val SEKUND_NA_OTAZKU = 8

    /**
     * Poctivý odhad trvania: práca + pauzy po sériách (aj medzi cvikmi) + ~8 s na presun
     * k ďalšiemu cviku + ~8 s na otázku po sérii v blokoch, ktoré sa pýtajú.
     * Posledná pauza tréningu sa neráta.
     */
    fun odhadMinut(kroky: List<RozvrhKrok>): Int {
        if (kroky.isEmpty()) return 0
        var sekundy = 0
        kroky.forEachIndexed { i, k ->
            sekundy += sekundPrace(k.polozka)
            if (pytaSaPoSerii(k.blok, k.polozka)) sekundy += SEKUND_NA_OTAZKU
            if (i < kroky.lastIndex) {
                sekundy += k.pauzaPoS
                // Séria na čas sa po pauze rozbehne sama - presun sa musí stihnúť v nej.
                val dalsi = kroky[i + 1].polozka
                if (dalsi.cvik.id != k.polozka.cvik.id && !dalsi.jeNaCas()) sekundy += 8
            }
        }
        return ((sekundy + 59) / 60)
    }
}
