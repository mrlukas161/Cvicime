package sk.havrila.cvicime.domain

/**
 * Ako sa má dnešný tréning cvičiť - volí sa na Domove pred štartom („Ako dnes")
 * a pamätá sa. Predvolené hodnoty sú tie, ktoré odporúča rešerš 0.8 (docs/specs/2026-10-26-0.8-navrh.md).
 */
data class NastavenieTreningu(
    val styl: StylTreningu = StylTreningu.KLASIKA,
    /** true = aj cviky na opakovania sa cvičia na odpočet [pracaS]; po sérii sa appka na nič nepýta */
    val vsetkoNaCas: Boolean = false,
    val pracaS: Int = 40,
    val pauzy: DlzkaPauz = DlzkaPauz.AUTOMATICKY,
    /** presné dĺžky pri [DlzkaPauz.VLASTNE] - pamätajú sa, aj keď je zvolené iné */
    val vlastnePauzy: VlastnePauzy = VlastnePauzy(),
    val zrucnosti: PocetZrucnosti = PocetZrucnosti.DVE,
) {
    /**
     * Celý tréning ide na odpočet a telefón sa medzi sériami nemusí chytiť do ruky: žiadna otázka
     * na počet ani rezervu. Kto chce, aby sa dávky a stupne hýbali samy, cvičí na počet.
     */
    val celeNaCas: Boolean get() = vsetkoNaCas || styl == StylTreningu.KRUH
}

/** Pauzy nastavené používateľom, v sekundách. */
data class VlastnePauzy(
    /** medzi sériami (sila, zručnosť) a po celom páre */
    val serieS: Int = 60,
    /** medzi dvoma cvikmi páru */
    val parS: Int = 15,
    /** medzi cvikmi intenzívneho kruhu */
    val kruhS: Int = 5,
    /** po celom kole kruhu */
    val koloS: Int = 45,
)

/** Koľko zručností (L-sit, stojka…) v jednom tréningu. */
enum class PocetZrucnosti(val kluc: String, val nazov: String) {
    JEDNA("jedna", "Jedna"),
    DVE("dve", "Dve"),
    /** jedna za tréning, každý deň iná - keď je cieľov viac a času málo */
    STRIEDAT("striedat", "Striedať");

    companion object {
        fun z(kluc: String?): PocetZrucnosti = entries.firstOrNull { it.kluc == kluc } ?: DVE
    }
}

enum class StylTreningu(val kluc: String, val nazov: String, val popis: String) {
    KLASIKA(
        "klasika", "Klasika",
        "Série jedného cviku za sebou, medzi nimi pauza. Najlepšie na silu.",
    ),
    PARY(
        "pary", "Páry",
        "Dva cviky na iné svaly (napr. dipy + príťahy) striedavo - kratšie, rovnaký výsledok.",
    ),
    KRUH(
        "kruh", "Intenzívny kruh",
        "Cviky na čas dokola, skoro bez prestávky: každý ďalší zaťaží inú partiu, takže jedna " +
            "oddychuje, kým druhá pracuje. Na maximálnu silu je lepšia Klasika alebo Páry. Najviac 2–3× do týždňa.",
    );

    companion object {
        fun z(kluc: String?): StylTreningu = entries.firstOrNull { it.kluc == kluc } ?: KLASIKA
    }
}

enum class DlzkaPauz(val kluc: String, val nazov: String, val nasobok: Double) {
    KRATSIE("kratsie", "Kratšie", 0.67),
    AUTOMATICKY("auto", "Automaticky", 1.0),
    DLHSIE("dlhsie", "Dlhšie", 1.33),
    /** presné sekundy z [VlastnePauzy] */
    VLASTNE("vlastne", "Vlastné", 1.0);

    companion object {
        fun z(kluc: String?): DlzkaPauz = entries.firstOrNull { it.kluc == kluc } ?: AUTOMATICKY
    }
}

/** Ponúkané dĺžky práce pri „všetko na čas" a v kruhu. */
val PONUKA_PRACE_S = listOf(30, 40, 45, 60)
