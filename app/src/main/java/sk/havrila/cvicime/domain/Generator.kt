package sk.havrila.cvicime.domain

import sk.havrila.cvicime.data.denik.SeriaEntity
import sk.havrila.cvicime.data.katalog.CvikEntity
import sk.havrila.cvicime.data.katalog.RebrikEntity
import sk.havrila.cvicime.data.katalog.rozparsujPartie
import sk.havrila.cvicime.data.model.Blok
import sk.havrila.cvicime.data.model.Meranie
import sk.havrila.cvicime.data.model.Naradie
import sk.havrila.cvicime.data.model.Partia
import sk.havrila.cvicime.data.model.Skupina

/** Všetko, čo generátor potrebuje vedieť. Zámerne čistý vstup - dá sa testovať bez databázy. */
data class VstupGeneratora(
    val dostupneMinuty: Int,
    val naradie: Set<Naradie>,
    /** rebrikId -> aktuálna úroveň používateľa */
    val urovne: Map<String, Int>,
    /** rebrikId zručností, ktoré má používateľ ako cieľ */
    val cieleZrucnosti: List<String>,
    val prioritnePartie: Set<Partia>,
    /** partia -> koľko sérií už tento týždeň odcvičil */
    val objemTyzdna: Map<Partia, Double>,
    /** partia -> epochDay poslednej záťaže */
    val poslednaZataz: Map<Partia, Long>,
    val dnesEpochDen: Long,
    val tyzdnovOdZaciatku: Int,
    val deload: Boolean,
    val rebriky: List<RebrikEntity>,
    val cvikyPodlaRebrika: Map<String, List<CvikEntity>>,
    /** značky cvikov, ktoré cvičiaci robiť nesmie (z jeho obmedzení) - viď Obmedzenie */
    val vylucitZnacky: Set<String> = emptySet(),
    /** štýl, meranie a pauzy zvolené pred tréningom („Ako dnes") */
    val nastavenie: NastavenieTreningu = NastavenieTreningu(),
    /** cvikId -> série z posledného tréningu, kde ho cvičiaci robil (dvojitá progresia) */
    val poslednyVykon: Map<String, List<SeriaEntity>> = emptyMap(),
    /** rebríky silového bloku z posledných dvoch tréningov - aby sa cviky striedali */
    val nedavneRebriky: Set<String> = emptySet(),
    /** váha jednoručky na dnes; null = cvik je bez jednoručiek */
    val zatazCviku: (CvikEntity) -> Double? = { null },
)

data class PlanPolozka(
    val cvik: CvikEntity,
    val rebrikId: String,
    val rebrikNazov: String,
    val serie: Int,
    /** cieľová hodnota jednej série - opakovania alebo sekundy */
    val ciel: Int,
    val pauzaS: Int,
    val cielRir: Int,
    /** cvik na opakovania cvičený na odpočet („všetko na čas", kruh); null = podľa merania cviku */
    val naCasS: Int? = null,
    /** posledný výkon na tomto cviku (napr. 11, 11, 10) - ukazuje sa v prehrávači */
    val naposledy: List<Int> = emptyList(),
    /** pár (superset) - položky s rovnakým číslom sa striedajú, viď [Rozvrh] */
    val par: Int? = null,
    /** oddych po sérii, keď ďalej ide druhý cvik páru alebo ďalšie stanovište kruhu */
    val prechodS: Int = 0,
    /** celý tréning ide na čas - ani po výdrži sa appka nepýta (viď [Rozvrh.pytaSaPoSerii]) */
    val bezOtazky: Boolean = false,
    /** váha jednej jednoručky; null = bez záťaže */
    val zatazKg: Double? = null,
)

data class PlanBloku(val blok: Blok, val polozky: List<PlanPolozka>)

/** Položka vlastného tréningu: cvik (z knižnice alebo „vlastny-<id>"), série a dávka. */
data class VlastnaPolozka(
    val cvikId: String,
    val serie: Int,
    /** opakovania alebo sekundy výdrže */
    val ciel: Int,
    /** opakovania cvičené na čas; null = podľa merania cviku */
    val naCasS: Int? = null,
    val pauzaS: Int = Pravidla.PAUZA_SILA_S,
)

/**
 * Plán druhého dospelého zladený s hlavným: pre každú položku bloku hlavného plánu jeho položka
 * na tom istom mieste (null = v tom kroku nič). Série, pauzy a páry sú prevzaté, aby sa
 * cvičilo v jednom rytme.
 */
data class PlanPartnera(val bloky: Map<Blok, List<PlanPolozka?>>)

/** Cvik, ktorým sa dá počas tréningu nahradiť iný; dávka a pauzy sú už pripravené. */
data class Nahrada(val polozka: PlanPolozka, val druh: Druh) {
    enum class Druh { POVODNY, INY, LAHSI }
}

data class PlanTreningu(
    val bloky: List<PlanBloku>,
    val odhadMinut: Int,
    /** krátke vety, prečo je tréning zložený takto - appka ich vie ukázať */
    val zdovodnenie: List<String>,
    val deload: Boolean,
) {
    val vsetkyPolozky: List<Pair<Blok, PlanPolozka>>
        get() = bloky.flatMap { b -> b.polozky.map { b.blok to it } }
}

/**
 * Poskladá dnešný tréning.
 *
 * Poradie blokov je pevné a nie je kozmetické:
 * rozohriatie -> ZRUČNOSŤ (kým je človek čerstvý) -> SILA -> kondícia -> mobilita.
 * Zručnosť sa neškrtá nikdy, aj keď je času málo - stojí málo únavy a je to používateľov cieľ.
 */
object Generator {

    /** O koľko sa zvýhodní cvik zaťažujúci partiu, ktorú si používateľ zvolil ako cieľ. */
    private const val PRIORITNY_NASOBOK = 1.6

    fun zostav(v: VstupGeneratora): PlanTreningu {
        val zdovodnenie = mutableListOf<String>()
        val rozpocet = rozdelCas(v.dostupneMinuty)
        val styl = v.nastavenie.styl

        val mobilita = zostavMobilitu(v, rozpocet.mobilitaMin)
        if (styl == StylTreningu.KRUH) {
            return zostavKruhovy(v, rozpocet, zostavRozohriatie(v, rozpocet.rozohriatieMin, emptySet()), mobilita, zdovodnenie)
        }

        val skill = zostavSkill(v, rozpocet.skillMin, zdovodnenie)
        var sila = zostavSilu(v, rozpocet.silaMin, zdovodnenie)
        if (styl == StylTreningu.PARY) sila = sparuj(sila, zdovodnenie)
        // Rozcvička až podľa toho, čo príde: stojka a L-sit potrebujú pripravené zápästia (revízia 0.11).
        val rozohriatie = zostavRozohriatie(v, rozpocet.rozohriatieMin, (skill + sila).map { it.rebrikId }.toSet())
        val kondicia = if (rozpocet.kondiciaMin >= 4 && !v.deload) {
            zostavKondiciu(v, rozpocet.kondiciaMin)
        } else {
            emptyList()
        }

        if (v.deload) {
            zdovodnenie += "Objem je dnes znížený. Posledné dva tréningy si končil na doraz — to je znak, " +
                "že telo nestíha regenerovať, nie dôvod na výčitky."
        }
        if (v.dostupneMinuty <= 15) {
            zdovodnenie += "Málo času: vypadol kondičný blok a ubrali sa série. Zručnosť ostáva — je lacná na únavu."
        }
        zdovodnenie += nesplnitelneCiele(v)

        val bloky = listOfNotNull(
            rozohriatie.takeIf { it.isNotEmpty() }?.let { PlanBloku(Blok.ROZOHRIATIE, it) },
            skill.takeIf { it.isNotEmpty() }?.let { PlanBloku(Blok.SKILL, it) },
            sila.takeIf { it.isNotEmpty() }?.let { PlanBloku(Blok.SILA, it) },
            kondicia.takeIf { it.isNotEmpty() }?.let { PlanBloku(Blok.KONDICIA, it) },
            mobilita.takeIf { it.isNotEmpty() }?.let { PlanBloku(Blok.MOBILITA, it) },
        )
        return dokonci(v, bloky, zdovodnenie)
    }

    /**
     * Spoločný záver: „všetko na čas", dĺžka páuz podľa voľby a poctivý odhad z rozvrhu.
     * Pauzy sa násobia AŽ tu, aby každý blok mohol rátať s pravidlami z [Pravidla].
     */
    private fun dokonci(v: VstupGeneratora, bloky: List<PlanBloku>, zdovodnenie: List<String>): PlanTreningu {
        val upravene = upravPodlaNastavenia(v, bloky)
        val plan = vtesnajDoCasu(PlanTreningu(upravene, 0, zdovodnenie, v.deload), v.dostupneMinuty)
        return plan.copy(odhadMinut = Rozvrh.odhadMinut(Rozvrh.kroky(plan)))
    }

    private fun upravPodlaNastavenia(v: VstupGeneratora, bloky: List<PlanBloku>): List<PlanBloku> {
        val n = v.nastavenie
        return bloky.map { b ->
            b.copy(polozky = jednaVahaVKruhu(b.blok, b.polozky.map { it.copy(zatazKg = v.zatazCviku(it.cvik)) }).map { p ->
                val naCas = p.naCasS ?: if (n.celeNaCas && Meranie.z(p.cvik.meranie) != Meranie.VYDRZ) n.pracaS else null
                sPauzami(b.blok, p, n).copy(naCasS = naCas, bezOtazky = n.celeNaCas)
            })
        }
    }

    /**
     * V kruhu je medzi cvikmi pár sekúnd - na prekladanie kotúčov niet kedy. Preto majú všetky
     * jeho cviky s jednoručkami rovnakú váhu, tú najľahšiu z nich.
     */
    private fun <T : PlanPolozka?> jednaVahaVKruhu(blok: Blok, polozky: List<T>): List<T> {
        if (blok != Blok.KRUH) return polozky
        val najlahsia = polozky.mapNotNull { it?.zatazKg }.minOrNull() ?: return polozky
        @Suppress("UNCHECKED_CAST")
        return polozky.map { p -> if (p?.zatazKg != null) p.copy(zatazKg = najlahsia) as T else p }
    }

    /**
     * Pauzy podľa voľby v „Ako dnes". Vlastné dĺžky platia presne pre silu, zručnosť, páry a kruh;
     * krátke pauzy kondície sa nimi môžu len skrátiť a rozohriatie s mobilitou ostávajú, ako sú.
     */
    private fun sPauzami(blok: Blok, p: PlanPolozka, n: NastavenieTreningu): PlanPolozka {
        if (n.pauzy != DlzkaPauz.VLASTNE) {
            return p.copy(pauzaS = upravPauzu(p.pauzaS, n.pauzy), prechodS = upravPauzu(p.prechodS, n.pauzy))
        }
        val v = n.vlastnePauzy
        return when (blok) {
            Blok.SILA, Blok.SKILL -> p.copy(pauzaS = v.serieS, prechodS = if (p.par != null) v.parS else p.prechodS)
            Blok.KRUH -> p.copy(pauzaS = v.koloS, prechodS = v.kruhS)
            Blok.KONDICIA -> p.copy(pauzaS = minOf(p.pauzaS, v.serieS))
            Blok.ROZOHRIATIE, Blok.MOBILITA -> p
        }
    }

    // ---------------------------------------------------------------- vlastný tréning

    /**
     * Plán z vlastného tréningu (šablóny): presne tie cviky, série a dávky, ktoré si uložil.
     * Štýl rozhodne o poradí: kruh = kolá so stanovišťami, páry = striedanie, klasika = série za sebou.
     */
    fun zVlastneho(
        styl: StylTreningu,
        polozky: List<Pair<CvikEntity, VlastnaPolozka>>,
        nastavenie: NastavenieTreningu = NastavenieTreningu(),
        zatazCviku: (CvikEntity) -> Double? = { null },
    ): PlanTreningu {
        val plan = polozky.map { (cvik, vp) ->
            PlanPolozka(
                cvik = cvik,
                rebrikId = cvik.rebrikId,
                rebrikNazov = cvik.rebrikId,
                serie = vp.serie.coerceAtLeast(1),
                ciel = vp.ciel.coerceAtLeast(1),
                pauzaS = if (styl == StylTreningu.KRUH) Pravidla.PAUZA_KOLO_S else vp.pauzaS,
                cielRir = Pravidla.CIEL_RIR_SILA,
                naCasS = vp.naCasS,
                prechodS = if (styl == StylTreningu.KRUH) Pravidla.PRECHOD_KRUH_S else 0,
            )
        }
        val blok = when (styl) {
            StylTreningu.KRUH -> PlanBloku(Blok.KRUH, plan.map { it.copy(serie = plan.maxOf { p -> p.serie }) })
            StylTreningu.PARY -> PlanBloku(Blok.SILA, sparuj(plan, mutableListOf()))
            StylTreningu.KLASIKA -> PlanBloku(Blok.SILA, plan)
        }
        // Cviky, série a dávky sú presne tie uložené; pauzy sa riadia voľbou v „Ako dnes".
        // Pri klasike sa násobok nepoužije - uložená pauza už mohla byť raz skrátená.
        val sPauzou = blok.copy(
            polozky = jednaVahaVKruhu(blok.blok, blok.polozky.map { it.copy(zatazKg = zatazCviku(it.cvik)) }).map {
                val upravena = if (styl == StylTreningu.KLASIKA && nastavenie.pauzy != DlzkaPauz.VLASTNE) it else sPauzami(blok.blok, it, nastavenie)
                upravena.copy(bezOtazky = nastavenie.vsetkoNaCas)
            },
        )
        val p = PlanTreningu(listOfNotNull(sPauzou.takeIf { it.polozky.isNotEmpty() }), 0, emptyList(), false)
        return p.copy(odhadMinut = Rozvrh.odhadMinut(Rozvrh.kroky(p)))
    }

    // ---------------------------------------------------------------- „Pridať ešte"

    /**
     * Doplnok na konci tréningu, keď ešte je čas a chuť: jeden blok navyše (~5-8 min).
     * Len sila, zručnosť alebo mobilita - kondícia a strečing na koniec nie (zadanie).
     * [pouzite] = rebríky, ktoré už dnes boli - doplnok ich neopakuje, kým je z čoho vyberať.
     * Vracia null, keď niet čo pridať (napr. zručnosť bez cieľa).
     */
    fun doplnok(v: VstupGeneratora, blok: Blok, pouzite: Set<String>): PlanBloku? {
        val polozky = when (blok) {
            Blok.SILA -> {
                val vyber = zostavSilu(v.copy(dostupneMinuty = 30), 16, mutableListOf())
                    .sortedBy { if (it.rebrikId in pouzite) 1 else 0 }
                    .take(if (v.nastavenie.styl == StylTreningu.PARY) 2 else 1)
                    .map { it.copy(serie = 3) }
                if (v.nastavenie.styl == StylTreningu.PARY) sparuj(vyber, mutableListOf()) else vyber
            }
            Blok.SKILL -> {
                // Zručnosti z cieľov; najprv tá, ktorá dnes ešte nebola. Bez cieľa nič.
                val vsetky = v.cieleZrucnosti.mapNotNull { id -> v.rebriky.firstOrNull { it.id == id } }
                    .filter { jeDostupny(v, it) }
                    .sortedBy { if (it.id in pouzite) 1 else 0 }
                vsetky.firstOrNull()?.let { rebrik ->
                    aktualnyCvik(v, rebrik)?.let { cvik ->
                        listOf(
                            PlanPolozka(
                                cvik = cvik,
                                rebrikId = rebrik.id,
                                rebrikNazov = rebrik.nazov,
                                serie = 3,
                                ciel = cielPre(v, cvik, konzervativne = true),
                                naposledy = naposledy(v, cvik),
                                pauzaS = Pravidla.PAUZA_SKILL_S,
                                cielRir = Pravidla.CIEL_RIR_SKILL,
                            ),
                        )
                    }
                }.orEmpty()
            }
            Blok.MOBILITA -> zostavMobilitu(v.copy(dnesEpochDen = v.dnesEpochDen + 3), 4)
                .sortedBy { if (it.cvik.id in pouzite) 1 else 0 }
                .take(2)
            else -> emptyList()
        }
        if (polozky.isEmpty()) return null
        return upravPodlaNastavenia(v, listOf(PlanBloku(blok, polozky))).first()
    }

    /**
     * Zvolený čas je sľub. Kým poctivý odhad presahuje čas o viac než 2 minúty, uberá sa -
     * v poradí, ktoré najmenej bolí: kondícia, série sily (najviac na 2), mobilita, posledný
     * silový cvik (aspoň 2 ostávajú), série zručnosti (najviac na 2), stanovište kruhu.
     * Pauzy sa neskracujú - tie si volí používateľ.
     */
    private fun vtesnajDoCasu(plan: PlanTreningu, minuty: Int): PlanTreningu {
        var p = plan
        fun odhad(x: PlanTreningu) = Rozvrh.odhadMinut(Rozvrh.kroky(x))
        fun uprav(blok: Blok, zmena: (List<PlanPolozka>) -> List<PlanPolozka>?): PlanTreningu? {
            val b = p.bloky.firstOrNull { it.blok == blok } ?: return null
            val nove = zmena(b.polozky) ?: return null
            return p.copy(bloky = p.bloky.mapNotNull { if (it.blok == blok) b.copy(polozky = nove).takeIf { nove.isNotEmpty() } else it })
        }
        val kroky: List<() -> PlanTreningu?> = listOf(
            { uprav(Blok.KONDICIA) { emptyList() } },
            {
                uprav(Blok.SILA) { pol ->
                    val i = pol.indices.filter { pol[it].serie > 2 }.maxByOrNull { pol[it].serie } ?: return@uprav null
                    // pár uberá spolu, aby sa striedanie nerozbilo
                    val par = pol[i].par
                    pol.mapIndexed { j, x -> if (j == i || (par != null && x.par == par && x.serie > 2)) x.copy(serie = x.serie - 1) else x }
                }
            },
            { uprav(Blok.MOBILITA) { pol -> if (pol.size > 1) pol.dropLast(1) else null } },
            {
                uprav(Blok.SILA) { pol ->
                    if (pol.size <= 2) return@uprav null
                    val posledny = pol.last()
                    // druhý z páru ostane samostatný
                    pol.dropLast(1).map { if (posledny.par != null && it.par == posledny.par) it.copy(par = null, prechodS = 0, pauzaS = Pravidla.PAUZA_SILA_S) else it }
                }
            },
            { uprav(Blok.SKILL) { pol -> pol.indexOfFirst { it.serie > 2 }.takeIf { it >= 0 }?.let { i -> pol.mapIndexed { j, x -> if (j == i) x.copy(serie = x.serie - 1) else x } } } },
            { uprav(Blok.KRUH) { pol -> if (pol.size > 5) pol.dropLast(1) else null } },
            { uprav(Blok.KRUH) { pol -> if (pol.first().serie > 1) pol.map { it.copy(serie = it.serie - 1) } else null } },
        )
        var bezpecnost = 0
        while (odhad(p) > minuty + 2 && bezpecnost++ < 60) {
            p = kroky.firstNotNullOfOrNull { it() } ?: break
        }
        return p
    }

    /** Pauza podľa voľby, zaokrúhlená na 5 s. Nulová (rozohriatie) ostáva nulová. */
    private fun upravPauzu(s: Int, dlzka: DlzkaPauz): Int {
        if (s <= 0 || dlzka == DlzkaPauz.AUTOMATICKY) return s
        return (Math.round(s * dlzka.nasobok / 5.0) * 5).toInt().coerceAtLeast(5)
    }

    // ---------------------------------------------------------------- spoločný tréning

    /**
     * Zladí druhého dospelého s hlavným plánom. Pravidlá v poradí:
     *  1. ten istý rebrík na JEHO stupni, ak ho smie a má naň náradie (cvičíte to isté),
     *  2. inak šetrná náhrada z tej istej pohybovej skupiny s čo najväčším prekrytím partií
     *     (napr. namiesto L-situ mŕtvy chrobák, namiesto poskokov výpony),
     *  3. zručnosti sú jeho vlastné (napr. panvové dno) - na miestach tvojej zručnosti,
     *     a ak ty dnes zručnosť nemáš, na miestach mobility (pokojný koniec tréningu).
     * Série, pauzy, páry a kolá sa preberajú - rozdiel je len v cviku a dávke.
     */
    fun zladPartnera(hlavny: PlanTreningu, v: VstupGeneratora): PlanPartnera {
        // Panvové dno patrí na koniec tréningu (unavené dno pred drepmi je zlý nápad) - do miest
        // mobility, nie zručnosti. Ostatné zručnosti ostávajú na začiatku (revízia 0.11).
        val celySkill = zostavSkill(v, 8, mutableListOf())
        val panvove = celySkill.filter { it.rebrikId == "panvove-dno" }
        val vlastnySkill = celySkill - panvove.toSet()
        val bloky = hlavny.bloky.associate { b ->
            // Bez opakovania v rámci bloku; v inom bloku sa rebrík smie zopakovať (ako u hlavného).
            val pouzite = mutableSetOf<String>()
            b.blok to b.polozky.mapIndexed { i, p ->
                if (b.blok == Blok.SKILL) {
                    vlastnySkill.getOrNull(i)?.let { zarovnaj(v, b.blok, it.cvik, it.rebrikId, it.rebrikNazov, p) }
                } else {
                    najdiNahradu(v, b.blok, p, pouzite)?.let { (rebrik, cvik) ->
                        pouzite += rebrik.id
                        zarovnaj(v, b.blok, cvik, rebrik.id, rebrik.nazov, p)
                    }
                }
            }
        }.toMutableMap()
        // Na miesta mobility: panvové dno vždy; ostatné zručnosti len keď ty dnes zručnosť nemáš.
        val naKoniec = panvove + if (hlavny.bloky.none { it.blok == Blok.SKILL }) vlastnySkill else emptyList()
        if (naKoniec.isNotEmpty()) {
            val mobilita = hlavny.bloky.firstOrNull { it.blok == Blok.MOBILITA }
            if (mobilita != null) {
                bloky[Blok.MOBILITA] = mobilita.polozky.mapIndexed { i, p ->
                    naKoniec.getOrNull(i)?.let { zarovnaj(v, Blok.MOBILITA, it.cvik, it.rebrikId, it.rebrikNazov, p) }
                        ?: bloky[Blok.MOBILITA]?.getOrNull(i)
                }
            }
        }
        return PlanPartnera(bloky.mapValues { (blok, polozky) -> jednaVahaVKruhu(blok, polozky) })
    }

    private fun najdiNahradu(
        v: VstupGeneratora,
        blok: Blok,
        p: PlanPolozka,
        pouzite: Set<String>,
    ): Pair<RebrikEntity, CvikEntity>? {
        val rebrik = v.rebriky.firstOrNull { it.id == p.rebrikId } ?: return null
        val skupina = Skupina.z(rebrik.skupina)
        // Rozohriatie a mobilita sú zásobníky: najprv presne ten istý cvik, inak iný z toho istého zásobníka.
        if (skupina == Skupina.ROZOHRIATIE || skupina == Skupina.MOBILITA) {
            if (jePovoleny(v, p.cvik)) return rebrik to p.cvik
            return zasobnikCvikov(v, skupina)
                .filter { it.second.id != p.cvik.id }
                .maxByOrNull { (r, c) -> (if (r.id == rebrik.id) 10 else 0) + prekrytie(c, p.cvik) }
        }
        // Pri šetrení brucha má šetrný stred prednosť pred „povoleným" nižším stupňom hollow či dosky.
        if (skupina == Skupina.STRED && "tlak_brucho" in v.vylucitZnacky) {
            v.rebriky.firstOrNull { it.id == "stred-setrne" && it.id !in pouzite }
                ?.let { r -> aktualnyCvik(v, r)?.let { return r to it } }
        }
        if (rebrik.id !in pouzite && jeRebrikPreNeho(v, rebrik)) {
            aktualnyCvik(v, rebrik)?.let { return rebrik to it }
        }
        return dostupneCviky(v, null)
            .filter { (r, _) -> r.id !in pouzite && Skupina.z(r.skupina) == skupina }
            .filter { (r, _) -> blok != Blok.KRUH || r.id !in MIMO_KRUHU }
            .maxByOrNull { (r, c) -> prekrytie(c, p.cvik) + (if (r.id in LEN_PRI_OBMEDZENI) 0.5 else 0.0) }
    }

    /**
     * Čím sa dá cvik [p] nahradiť uprostred tréningu (bolí, chýba náradie, nesedí). Najprv INÉ cviky
     * na tie isté svaly, zoradené podľa prekrytia partií, na konci ľahší stupeň toho istého rebríka -
     * samé obmeny toho istého cviku nepomôžu tomu, koho bolí zápästie. Obmedzenia a náradie platia.
     * [pouzite] = cviky, ktoré v tréningu už sú. Vlastný cvik nemá partie, preto nemá ani náhrady.
     */
    fun nahrady(v: VstupGeneratora, blok: Blok, p: PlanPolozka, pouzite: Set<String>, najviac: Int = 4): List<Nahrada> {
        val rebrik = v.rebriky.firstOrNull { it.id == p.rebrikId } ?: return emptyList()
        val skupina = Skupina.z(rebrik.skupina)
        val zasobnik = skupina == Skupina.ROZOHRIATIE || skupina == Skupina.MOBILITA
        val vUnave = blok == Blok.KRUH || blok == Blok.KONDICIA
        val volneZoZasobnika = if (zasobnik) zasobnikCvikov(v, skupina).filter { (_, c) -> c.id != p.cvik.id && c.id !in pouzite } else emptyList()
        val vhodne = when {
            // Kardio v kruhu je z rozcvičky; keď sú už všetky jej cviky v tréningu, ponúkne sa iné stanovište.
            zasobnik && (blok != Blok.KRUH || volneZoZasobnika.isNotEmpty()) -> volneZoZasobnika
            rebrik.jeZrucnost -> v.cieleZrucnosti.filter { it != rebrik.id }
                .mapNotNull { id -> v.rebriky.firstOrNull { it.id == id } }
                .mapNotNull { r -> aktualnyCvik(v, r)?.let { r to it } }
            else -> dostupneCviky(v, null)
                .filter { (r, _) -> r.id != rebrik.id }
                .filter { (r, _) -> Skupina.z(r.skupina) != Skupina.ROZOHRIATIE && Skupina.z(r.skupina) != Skupina.MOBILITA }
                .filter { (r, _) -> !vUnave || r.id !in MIMO_KRUHU }
                // v kruhu a kondícii ide každý cvik o dva stupne ľahšie, náhrada tiež
                .mapNotNull { (r, c) -> if (vUnave) lahsiCvik(v, r)?.let { r to it } else r to c }
        }.filter { (_, c) -> c.id != p.cvik.id && c.id !in pouzite }
            .sortedByDescending { (r, c) -> prekrytie(c, p.cvik) + if (Skupina.z(r.skupina) == skupina) 0.25 else 0.0 }
        // Na tie isté svaly nič nie je (málo náradia, šetrené rameno): radšej iný sval než žiadna ponuka.
        val ine = if (zasobnik || rebrik.jeZrucnost) vhodne
        else vhodne.filter { (_, c) -> prekrytie(c, p.cvik) > 0.0 }.ifEmpty { vhodne.take(2) }
        val lahsi = if (zasobnik) null else v.cvikyPodlaRebrika[rebrik.id].orEmpty()
            .filter { !it.jeDetsky && jePovoleny(v, it) && it.uroven < p.cvik.uroven && it.id !in pouzite }
            .maxByOrNull { it.uroven }
        return ine.take(najviac - if (lahsi != null) 1 else 0).map { (r, c) -> Nahrada(namiesto(v, blok, r, c, p), Nahrada.Druh.INY) } +
            listOfNotNull(lahsi?.let { Nahrada(namiesto(v, blok, rebrik, it, p), Nahrada.Druh.LAHSI) })
    }

    /** Náhrada ide v tom istom rytme: čo bolo na čas, ostane na čas, čo na počet, ostane na počet. */
    private fun namiesto(v: VstupGeneratora, blok: Blok, r: RebrikEntity, c: CvikEntity, p: PlanPolozka): PlanPolozka {
        val vydrz = Meranie.z(c.meranie) == Meranie.VYDRZ
        val praca = p.naCasS ?: v.nastavenie.pracaS
        val z = zarovnaj(v, blok, c, r.id, r.nazov, p)
        return z.copy(
            ciel = if (blok == Blok.KRUH && vydrz) praca else z.ciel,
            naCasS = when {
                blok == Blok.KRUH -> praca
                vydrz -> null
                p.naCasS != null || p.bezOtazky -> praca
                else -> null
            },
            bezOtazky = p.bezOtazky,
        )
    }

    /** Súčet spoločných váh partií - čím vyššie, tým lepšie náhrada zaťaží to isté. */
    private fun prekrytie(a: CvikEntity, b: CvikEntity): Double {
        val pb = rozparsujPartie(b.partie).toMap()
        return rozparsujPartie(a.partie).sumOf { (k, w) -> minOf(w, pb[k] ?: 0.0) }
    }

    private fun zarovnaj(
        v: VstupGeneratora,
        blok: Blok,
        cvik: CvikEntity,
        rebrikId: String,
        rebrikNazov: String,
        hlavna: PlanPolozka,
    ): PlanPolozka {
        val vydrz = Meranie.z(cvik.meranie) == Meranie.VYDRZ
        val praca = v.nastavenie.pracaS
        val ciel = when (blok) {
            Blok.SKILL -> cielPre(v, cvik, konzervativne = true)
            Blok.SILA -> cielPre(v, cvik, konzervativne = v.deload)
            Blok.KRUH -> if (vydrz) praca else cvik.cielMin
            Blok.MOBILITA -> if (vydrz) 40 else cvik.cielMin
            else -> if (vydrz) 30 else cvik.cielMin
        }
        val naCas = when {
            blok == Blok.KRUH -> praca
            vydrz -> null
            v.nastavenie.celeNaCas -> praca
            else -> null
        }
        return hlavna.copy(
            cvik = cvik,
            rebrikId = rebrikId,
            rebrikNazov = rebrikNazov,
            ciel = ciel,
            naCasS = naCas,
            cielRir = if (blok == Blok.SKILL) Pravidla.CIEL_RIR_SKILL else hlavna.cielRir,
            naposledy = naposledy(v, cvik),
            zatazKg = v.zatazCviku(cvik),
            bezOtazky = v.nastavenie.celeNaCas,
        )
    }

    // ---------------------------------------------------------------- páry a kruh

    /**
     * Páry (supersety): cviky BEZ spoločnej hlavnej partie sa striedajú - kým jeden sval
     * oddychuje, druhý pracuje. Prednosť má tlak + ťah. Dva cviky na ten istý sval sa nepárujú:
     * to by objem znižovalo (Zhang 2025). Kto nemá dvojicu, ide samostatne s bežnou pauzou.
     */
    internal fun sparuj(sila: List<PlanPolozka>, zdovodnenie: MutableList<String>): List<PlanPolozka> {
        val volne = sila.indices.toMutableList()
        val dvojice = mutableListOf<Pair<Int, Int>>()
        while (volne.size >= 2) {
            val a = volne.removeAt(0)
            val ha = hlavnePartie(sila[a])
            val kandidati = volne.filter { b -> hlavnePartie(sila[b]).none { it in ha } }
            // tlak ↔ ťah je najlepší pár (ramená sa navzájom vyvažujú), potom čokoľvek bez prekrytia
            val b = kandidati.firstOrNull { jeTlakTah(sila[a], sila[it]) }
                ?: kandidati.firstOrNull()
                ?: continue
            volne.remove(b)
            dvojice += a to b
        }
        if (dvojice.isEmpty()) return sila
        zdovodnenie.removeAll { it.startsWith("Pauzy") }
        zdovodnenie += "Páry: dva cviky na iné svaly sa striedajú, pauza až po oboch. " +
            "Tréning je kratší a podľa meta-analýzy (Zhang 2025) dáva rovnakú silu aj svaly."
        val vysledok = mutableListOf<PlanPolozka>()
        val pouzite = mutableSetOf<Int>()
        dvojice.forEachIndexed { cislo, (a, b) ->
            listOf(a, b).forEach { i ->
                vysledok += sila[i].copy(par = cislo + 1, prechodS = Pravidla.PRECHOD_PAR_S, pauzaS = Pravidla.PAUZA_PAR_S)
                pouzite += i
            }
        }
        sila.indices.filter { it !in pouzite }.forEach { vysledok += sila[it] }
        return vysledok
    }

    private fun hlavnePartie(p: PlanPolozka): Set<String> =
        rozparsujPartie(p.cvik.partie).filter { it.second >= 1.0 }.map { it.first }.toSet()

    private fun jeTlakTah(a: PlanPolozka, b: PlanPolozka): Boolean {
        val tlak = setOf("hrudnik", "triceps", "ramena")
        val tah = setOf("chrbat", "biceps")
        val ha = hlavnePartie(a)
        val hb = hlavnePartie(b)
        return (ha.any { it in tlak } && hb.any { it in tah }) || (ha.any { it in tah } && hb.any { it in tlak })
    }

    /**
     * Šetrné rebríky sú náhrada, nie bežný tréning: ponúkajú sa len tomu, koho obmedzenie
     * vylučuje ich „plnohodnotnú" verziu (stred-setrne pri tlaku do brucha).
     */
    private val LEN_PRI_OBMEDZENI = mapOf("stred-setrne" to "tlak_brucho")

    private fun jeRebrikPreNeho(v: VstupGeneratora, rebrik: RebrikEntity): Boolean =
        LEN_PRI_OBMEDZENI[rebrik.id]?.let { it in v.vylucitZnacky } ?: true

    /** Rebríky, ktoré do kruhu nepatria: technika alebo úchop sa v únave kazí (vis, predlaktia, kliky do stojky). */
    private val MIMO_KRUHU = setOf("vis", "predlaktia", "kliky-do-stojky", "panvove-dno", "poskoky")

    /**
     * Cvik o [o] stupňov ľahší než aktuálny - kruh a kondícia idú v únave, technika nesmie padnúť.
     * Ťažké stupne (horný cieľ do 8 opakovaní) sa do kruhu nedávajú vôbec.
     */
    private fun lahsiCvik(v: VstupGeneratora, rebrik: RebrikEntity, o: Int = 2): CvikEntity? {
        val aktualny = aktualnyCvik(v, rebrik) ?: return null
        return v.cvikyPodlaRebrika[rebrik.id].orEmpty()
            .filter { !it.jeDetsky && jePovoleny(v, it) && it.uroven <= aktualny.uroven - o }
            .filter { it.meranie == "vydrz" || it.cielMax > 8 }
            .maxByOrNull { it.uroven }
            ?: aktualny.takeIf { (it.meranie == "vydrz" || it.cielMax > 8) && it.uroven <= 2 }
    }

    /**
     * Intenzívny kruh: 6-10 jednoduchých stanovíšť na čas, 2-3 kolá. Zručnosti nikdy v kruhu -
     * únava zhoršuje učenie pohybu (Branscheidt 2019); ak má človek cieľ zručnosti a čas,
     * dostane krátky skill blok pred kruhom. Do postupov v rebríkoch sa kruh neráta.
     */
    private fun zostavKruhovy(
        v: VstupGeneratora,
        rozpocet: Rozpocet,
        rozohriatie: List<PlanPolozka>,
        mobilita: List<PlanPolozka>,
        zdovodnenie: MutableList<String>,
    ): PlanTreningu {
        val skill = if (v.dostupneMinuty >= 20) zostavSkill(v, minOf(rozpocet.skillMin, 5), zdovodnenie)
            .take(1).map { it.copy(serie = 3) } else emptyList()
        val praca = v.nastavenie.pracaS
        val naKruhMin = (v.dostupneMinuty - rozpocet.rozohriatieMin - rozpocet.mobilitaMin -
            (if (skill.isNotEmpty()) 5 else 0)).coerceAtLeast(5)
        // Skutočné pauzy (aj vlastné) - podľa nich sa počíta, koľko sa zmestí.
        val vzor = sPauzami(Blok.KRUH, VZOR_KRUHU, v.nastavenie)
        val nahoda = kotlin.random.Random(v.dnesEpochDen)
        val podlaSkupiny = dostupneCviky(v, null)
            .filter { (r, _) -> r.id !in MIMO_KRUHU }
            // v kruhu o dva stupne ľahšie - únava kazí techniku
            .mapNotNull { (r, _) -> lahsiCvik(v, r)?.let { r to it } }
            .filter { (r, _) -> Skupina.z(r.skupina) in setOf(Skupina.TLAK, Skupina.TAH, Skupina.NOHY, Skupina.STRED) }
            .shuffled(nahoda)
            .groupBy { Skupina.z(it.first.skupina) }
        val kandidatovNaKardio = zasobnikCvikov(v, Skupina.ROZOHRIATIE)
            .filter { Meranie.z(it.second.meranie) == Meranie.VYDRZ }
            .shuffled(nahoda)
        val (pocet, kola) = rozmerKruhu(
            sekund = naKruhMin * 60,
            praca = praca,
            prechod = vzor.prechodS,
            pauzaKola = vzor.pauzaS,
            kDispozicii = podlaSkupiny.values.sumOf { it.size } + minOf(2, kandidatovNaKardio.size),
        )
        // na tep: 1-2 kardio cviky z rozohriatia (vysoké kolená a pod.), len tie na výdrž
        val kardio = kandidatovNaKardio.take(if (pocet >= 8) 2 else 1)
        // Výber: z každej skupiny postupne, aby v kruhu boli zastúpené všetky.
        val poradie = listOf(Skupina.NOHY, Skupina.TLAK, Skupina.STRED, Skupina.TAH)
        val vybrane = mutableListOf<Pair<RebrikEntity, CvikEntity>>()
        val fronty = poradie.associateWith { (podlaSkupiny[it] ?: emptyList()).toMutableList() }
        var kardioIdx = 0
        while (vybrane.size < pocet) {
            var pridane = false
            for (sk in poradie) {
                if (vybrane.size >= pocet) break
                val f = fronty[sk] ?: continue
                if (f.isNotEmpty()) { vybrane += f.removeAt(0); pridane = true }
            }
            if (kardioIdx < kardio.size && vybrane.size < pocet) { vybrane += kardio[kardioIdx++]; pridane = true }
            if (!pridane) break
        }
        // Poradie: susedné stanovištia na iné partie - vtedy kruh ide skoro bez prestávky.
        val zoradene = zoradStriedavo(vybrane) { it.second }
        val kruh = zoradene.map { (rebrik, cvik) ->
            PlanPolozka(
                cvik = cvik,
                rebrikId = rebrik.id,
                rebrikNazov = rebrik.nazov,
                serie = kola,
                ciel = if (Meranie.z(cvik.meranie) == Meranie.VYDRZ) praca else cvik.cielMin,
                pauzaS = Pravidla.PAUZA_KOLO_S,
                cielRir = 2,
                // Aj výdrž beží presne [praca] sekúnd (jednostranná s výmenou strán v polovici).
                naCasS = praca,
                prechodS = Pravidla.PRECHOD_KRUH_S,
            )
        }
        zdovodnenie += "Intenzívny kruh: $kola × ${kruh.size} cvikov, $praca s práca a ${vzor.prechodS} s prechod. " +
            "Po sebe idú cviky na iné partie, preto stačí krátky prechod. Zdvihne tep (meta-analýzy: VO₂max +6 %), " +
            "na maximálnu silu a zručnosti je lepšia Klasika či Páry."
        if (v.vylucitZnacky.isNotEmpty()) zdovodnenie += "Cviky, ktoré tvoje obmedzenia vylučujú, sa do kruhu nedostali."
        val bloky = listOfNotNull(
            rozohriatie.takeIf { it.isNotEmpty() }?.let { PlanBloku(Blok.ROZOHRIATIE, it) },
            skill.takeIf { it.isNotEmpty() }?.let { PlanBloku(Blok.SKILL, it) },
            kruh.takeIf { it.isNotEmpty() }?.let { PlanBloku(Blok.KRUH, it) },
            mobilita.takeIf { it.isNotEmpty() }?.let { PlanBloku(Blok.MOBILITA, it) },
        )
        return dokonci(v, bloky, zdovodnenie)
    }

    /** Položka len na zistenie pauz kruhu podľa nastavenia. */
    private val VZOR_KRUHU = PlanPolozka(
        cvik = CvikEntity(
            id = "", rebrikId = "", uroven = 1, nazov = "", meranie = "opakovania", cielMin = 1, cielMax = 1,
            naradie = "", partie = "", cue = "", chyby = "",
        ),
        rebrikId = "", rebrikNazov = "", serie = 1, ciel = 1,
        pauzaS = Pravidla.PAUZA_KOLO_S, cielRir = 2, prechodS = Pravidla.PRECHOD_KRUH_S,
    )

    /**
     * Koľko stanovíšť a kôl vyplní daný čas čo najlepšie (stanovištia, kolá). Prednosť má kruh
     * okolo ôsmich stanovíšť; kolá 2-4, jedno len keď sa dve nezmestia.
     */
    internal fun rozmerKruhu(sekund: Int, praca: Int, prechod: Int, pauzaKola: Int, kDispozicii: Int): Pair<Int, Int> {
        val najviac = kDispozicii.coerceIn(1, 10)
        fun trvanie(n: Int, k: Int) = k * (n * praca + (n - 1) * prechod) + (k - 1) * pauzaKola
        val moznosti = (minOf(5, najviac)..najviac).flatMap { n -> (1..4).map { k -> n to k } }
            .filter { (n, k) -> trvanie(n, k) <= sekund }
        val vhodne = moznosti.filter { it.second >= 2 }.ifEmpty { moznosti }
        // Nevyužitý čas sa hodnotí po minútach, aby o tvare kruhu nerozhodlo pár sekúnd.
        return vhodne.minWithOrNull(
            compareBy({ (n, k) -> (sekund - trvanie(n, k)) / 60 }, { (n, _) -> kotlin.math.abs(n - 8) }, { it.second }),
        ) ?: (minOf(5, najviac) to 1)
    }

    /**
     * Zoradí cviky kruhu tak, aby susedné (aj posledný s prvým, lebo kolo ide dokola) mali čo
     * najmenej spoločných partií: najprv vždy najmenej podobný ďalší, potom výmeny dvojíc, kým
     * pomáhajú. Prekrytie sa umocňuje - jedno veľké je horšie než dve malé. Deterministické.
     */
    fun <T> zoradStriedavo(polozky: List<T>, cvik: (T) -> CvikEntity): List<T> {
        if (polozky.size < 3) return polozky
        val n = polozky.size
        val cena = Array(n) { i -> DoubleArray(n) { j -> prekrytie(cvik(polozky[i]), cvik(polozky[j])).let { it * it } } }
        fun spolu(rad: List<Int>) = rad.indices.sumOf { cena[rad[it]][rad[(it + 1) % n]] }
        val zvysok = polozky.indices.toMutableList()
        var rad = mutableListOf(zvysok.removeAt(0))
        while (zvysok.isNotEmpty()) rad += zvysok.removeAt(zvysok.indices.minByOrNull { cena[rad.last()][zvysok[it]] }!!)
        var najlepsia = spolu(rad)
        var zlepsilo = true
        while (zlepsilo) {
            zlepsilo = false
            for (i in 0 until n) for (j in i + 1 until n) {
                val skuska = rad.toMutableList().also { it[i] = rad[j]; it[j] = rad[i] }
                val c = spolu(skuska)
                if (c < najlepsia - 1e-9) { rad = skuska; najlepsia = c; zlepsilo = true }
            }
        }
        return rad.map { polozky[it] }
    }

    // ---------------------------------------------------------------- rozpočet času

    private data class Rozpocet(
        val rozohriatieMin: Int,
        val skillMin: Int,
        val silaMin: Int,
        val kondiciaMin: Int,
        val mobilitaMin: Int,
    )

    private fun rozdelCas(minuty: Int): Rozpocet = when {
        minuty <= 10 -> Rozpocet(2, 3, 4, 0, 1)
        minuty <= 15 -> Rozpocet(3, 4, 7, 0, 1)
        minuty <= 20 -> Rozpocet(3, 5, 10, 0, 2)
        minuty <= 30 -> Rozpocet(4, 6, 16, 0, 4)
        minuty <= 45 -> Rozpocet(5, 7, 24, 5, 4)
        else -> Rozpocet(6, 8, 30, 10, 6)
    }

    // ---------------------------------------------------------------- bloky

    /** Rebríky, ktoré idú na zápästia v opore - pred nimi patrí príprava zápästí. */
    private val NA_ZAPASTIA = setOf("stojka", "lsit", "kliky-do-stojky", "kliky", "dipy")

    /** Rebríky vo vise - pred nimi aktivácia lopatiek (škapulárne príťahy). */
    private val VO_VISE = setOf("pritahy", "muscleup", "vis", "nohy-k-hrazde")

    private fun zostavRozohriatie(v: VstupGeneratora, minuty: Int, dnes: Set<String>): List<PlanPolozka> {
        if (minuty <= 0) return emptyList()
        val pocet = when {
            minuty <= 3 -> 3
            minuty <= 5 -> 4
            else -> 5
        }
        // Cielená príprava: zápästia pred oporou na rukách, lopatky pred visom.
        val cielene = buildList {
            if (dnes.any { it in NA_ZAPASTIA }) {
                v.rebriky.firstOrNull { it.id == "mobilita-zapastia" }?.let { r ->
                    v.cvikyPodlaRebrika[r.id].orEmpty().filter { it.uroven <= 3 && jePovoleny(v, it) }
                        .take(2).forEach { add(r to it) }
                }
            }
            if (dnes.any { it in VO_VISE }) {
                v.rebriky.firstOrNull { it.id == "pritahy" }?.let { r ->
                    v.cvikyPodlaRebrika[r.id].orEmpty().firstOrNull { it.uroven == 1 && jePovoleny(v, it) }?.let { add(r to it) }
                }
            }
        }
        // Každý deň iný výrez zásobníka - inak by to boli navždy prvé cviky katalógu.
        val vseobecne = rotuj(zasobnikCvikov(v, Skupina.ROZOHRIATIE), v.dnesEpochDen)
            .take((pocet - cielene.size).coerceAtLeast(2))
        return (vseobecne + cielene)
            .map { (rebrik, cvik) ->
                PlanPolozka(
                    cvik = cvik,
                    rebrikId = rebrik.id,
                    rebrikNazov = rebrik.nazov,
                    serie = 1,
                    ciel = if (Meranie.z(cvik.meranie) == Meranie.VYDRZ) 30 else cvik.cielMin,
                    // krátke „priprav sa" - prehrávač počas neho predstaví ďalší cvik
                    pauzaS = Pravidla.PRIPRAV_SA_S,
                    cielRir = 5,
                )
            }
    }

    private fun zostavSkill(
        v: VstupGeneratora,
        minuty: Int,
        zdovodnenie: MutableList<String>,
    ): List<PlanPolozka> {
        if (minuty <= 0) return emptyList()

        val dostupne = v.cieleZrucnosti
            .mapNotNull { id -> v.rebriky.firstOrNull { it.id == id } }
            .filter { jeDostupny(v, it) }
        // Voľba v „Ako dnes": jedna (podľa priority), dve, alebo striedať (každý deň iná).
        val zrucnosti = when (v.nastavenie.zrucnosti) {
            PocetZrucnosti.JEDNA -> dostupne.take(1)
            PocetZrucnosti.STRIEDAT -> rotuj(dostupne, v.dnesEpochDen).take(1)
            // Pri viac než dvoch cieľoch sa striedajú, inak by tretí nikdy neprišiel na rad.
            PocetZrucnosti.DVE -> (if (dostupne.size > 2) rotuj(dostupne, v.dnesEpochDen) else dostupne)
                .take(if (minuty >= 4) 2 else 1)
        }

        if (zrucnosti.isEmpty()) return emptyList()

        // Dve zručnosti v krátkom tréningu: po 2 sériách, aby nezjedli silu.
        val serieNaZrucnost = when {
            zrucnosti.size == 1 -> 4
            minuty < 6 -> 2
            else -> 3
        }
        if (zdovodnenie.none { it.startsWith("Zručnosť") }) {
            zdovodnenie += "Zručnosť je hneď na začiatku zámerne — pohyb sa učí, kým si čerstvý, " +
                "a nikdy sa netrénuje do zlyhania."
        }

        return zrucnosti.mapNotNull { rebrik ->
            val cvik = aktualnyCvik(v, rebrik) ?: return@mapNotNull null
            PlanPolozka(
                cvik = cvik,
                rebrikId = rebrik.id,
                rebrikNazov = rebrik.nazov,
                serie = serieNaZrucnost,
                ciel = cielPre(v, cvik, konzervativne = true),
                naposledy = naposledy(v, cvik),
                // Silové kroky zručnosti (výbušné príťahy 3-5) potrebujú dlhú pauzu ako sila.
                pauzaS = if (cvik.cielMax <= 6 && cvik.meranie != "vydrz") Pravidla.PAUZA_SILA_TAZKA_S else Pravidla.PAUZA_SKILL_S,
                cielRir = Pravidla.CIEL_RIR_SKILL,
            )
        }
    }

    private fun zostavSilu(
        v: VstupGeneratora,
        minuty: Int,
        zdovodnenie: MutableList<String>,
    ): List<PlanPolozka> {
        if (minuty <= 0) return emptyList()

        val deficity = deficityPartii(v)
        // Páry ušetria približne tretinu času - do toho istého rozpočtu sa zmestí cvik navyše.
        val navyse = if (v.nastavenie.styl == StylTreningu.PARY && minuty > 8) 1 else 0
        val pocetCvikov = when {
            minuty <= 8 -> 2
            minuty <= 16 -> 3
            minuty <= 24 -> 4
            else -> 5
        } + navyse
        val serie = when {
            minuty <= 8 -> 2
            minuty <= 24 -> 3
            else -> 4
        }

        val kandidati = dostupneCviky(v, null)
            .filter { (rebrik, _) ->
                Skupina.z(rebrik.skupina) in setOf(Skupina.TLAK, Skupina.TAH, Skupina.NOHY, Skupina.STRED)
            }

        // Skóre cviku = koľko deficitu pokryje, s penalizáciou za nedávnu záťaž tých istých partií.
        val zoradene = kandidati
            .map { (rebrik, cvik) -> Triple(rebrik, cvik, skoreCviku(cvik, deficity, v)) }
            .filter { it.third > 0.0 }
            .sortedByDescending { it.third }

        val vybrane = mutableListOf<PlanPolozka>()
        val pouziteRebriky = mutableSetOf<String>()
        val pokryteSkupiny = mutableSetOf<Skupina>()

        fun pridaj(rebrik: RebrikEntity, cvik: CvikEntity) {
            vybrane += PlanPolozka(
                cvik = cvik,
                rebrikId = rebrik.id,
                rebrikNazov = rebrik.nazov,
                serie = if (v.deload) maxOf(1, serie - 1) else serie,
                ciel = cielPre(v, cvik, konzervativne = v.deload),
                naposledy = naposledy(v, cvik),
                pauzaS = pauzaSily(rebrik, cvik),
                cielRir = if (v.deload) 3 else Pravidla.CIEL_RIR_SILA,
            )
            pouziteRebriky += rebrik.id
            pokryteSkupiny += Skupina.z(rebrik.skupina)
        }

        // PRVÝ PRIECHOD: z každej pohybovej skupiny najlepší cvik.
        // Bez tohto by sa do tréningu dostali dva tlaky a žiadny ťah - a práve
        // nerovnováha medzi tlakom a ťahom je najčastejší zdroj problémov s ramenami.
        // Doplnkové rebríky (lýtka, predlaktia, vis…) nesmú zabrať jediné miesto skupiny.
        for ((rebrik, cvik, _) in zoradene) {
            if (vybrane.size >= pocetCvikov) break
            if (rebrik.id in pouziteRebriky || rebrik.id in DOPLNKOVE) continue
            if (Skupina.z(rebrik.skupina) in pokryteSkupiny) continue
            pridaj(rebrik, cvik)
        }

        // DRUHÝ PRIECHOD: zvyšné miesta doplní najvyššie skórujúci cvik bez ohľadu na skupinu.
        for ((rebrik, cvik, _) in zoradene) {
            if (vybrane.size >= pocetCvikov) break
            if (rebrik.id in pouziteRebriky) continue
            pridaj(rebrik, cvik)
        }

        val najvacsiDeficit = deficity.maxByOrNull { it.value }
        if (najvacsiDeficit != null && najvacsiDeficit.value > 0.5) {
            zdovodnenie += "Dnes je dôraz na partiu „${najvacsiDeficit.key.nazov}\" — " +
                "tento týždeň jej chýba najviac sérií do cieľa."
        }
        zdovodnenie += "Pauzy podľa cviku: 60 s pri doplnkoch (lýtka, stred), 90 s bežne, 2–2,5 min pri " +
            "najťažších stupňoch. Vlastné si nastavíš v „Ako dnes“ → Pauzy."

        return vybrane
    }

    private fun zostavKondiciu(v: VstupGeneratora, minuty: Int): List<PlanPolozka> {
        val pocet = if (minuty >= 8) 4 else 3
        return dostupneCviky(v, null)
            .filter { (rebrik, _) -> Skupina.z(rebrik.skupina) in setOf(Skupina.NOHY, Skupina.STRED) }
            .filter { (rebrik, _) -> rebrik.id !in MIMO_KRUHU }
            .mapNotNull { (r, _) -> lahsiCvik(v, r)?.let { r to it } }
            // deterministicky podľa dňa - plán na Domove a v prehrávači musí byť ten istý
            .shuffled(kotlin.random.Random(v.dnesEpochDen))
            .distinctBy { it.first.id }
            .take(pocet)
            .map { (rebrik, cvik) ->
                PlanPolozka(
                    cvik = cvik,
                    rebrikId = rebrik.id,
                    rebrikNazov = rebrik.nazov,
                    serie = 2,
                    ciel = if (Meranie.z(cvik.meranie) == Meranie.VYDRZ) 30 else cvik.cielMin,
                    pauzaS = Pravidla.PAUZA_KONDICIA_S,
                    cielRir = Pravidla.CIEL_RIR_KONDICIA,
                )
            }
    }

    private fun zostavMobilitu(v: VstupGeneratora, minuty: Int): List<PlanPolozka> {
        if (minuty <= 0) return emptyList()
        val pocet = if (minuty >= 4) 3 else 2
        // Rebríky mobility sa striedajú po dňoch; z každého jeden cvik (rotácia aj v rámci rebríka).
        val podlaRebrika = zasobnikCvikov(v, Skupina.MOBILITA).groupBy { it.first.id }.values.toList()
        if (podlaRebrika.isEmpty()) return emptyList()
        return rotuj(podlaRebrika, v.dnesEpochDen)
            .map { cviky -> cviky[Math.floorMod(v.dnesEpochDen / 7, cviky.size.toLong()).toInt()] }
            .take(pocet)
            .map { (rebrik, cvik) ->
                PlanPolozka(
                    cvik = cvik,
                    rebrikId = rebrik.id,
                    rebrikNazov = rebrik.nazov,
                    serie = 1,
                    ciel = if (Meranie.z(cvik.meranie) == Meranie.VYDRZ) 40 else cvik.cielMin,
                    pauzaS = Pravidla.PAUZA_MOBILITA_S,
                    cielRir = 5,
                )
            }
    }

    // ---------------------------------------------------------------- pomocné

    /** Dvojice (rebrík, cvik na aktuálnej úrovni) pre cviky, ktoré sa dajú spraviť s dostupným náradím. */
    private fun dostupneCviky(
        v: VstupGeneratora,
        skupina: Skupina?,
    ): List<Pair<RebrikEntity, CvikEntity>> =
        v.rebriky
            .asSequence()
            .filter { skupina == null || Skupina.z(it.skupina) == skupina }
            .filter { jeRebrikPreNeho(v, it) }
            .filter { Skupina.z(it.skupina) != Skupina.DETSKY }
            .filter { skupina != null || !it.jeZrucnost } // zručnosti rieši skill blok
            .mapNotNull { rebrik -> aktualnyCvik(v, rebrik)?.let { rebrik to it } }
            .toList()

    /**
     * Rozohriatie a mobilita NIE SÚ progresné rebríky - je to zásobník cvikov.
     * Brať z nich len "aktuálny stupeň" by dalo jediný cvik na celú rozcvičku.
     */
    private fun zasobnikCvikov(
        v: VstupGeneratora,
        skupina: Skupina,
    ): List<Pair<RebrikEntity, CvikEntity>> =
        v.rebriky
            .filter { Skupina.z(it.skupina) == skupina }
            .flatMap { rebrik ->
                (v.cvikyPodlaRebrika[rebrik.id] ?: emptyList())
                    .filter { !it.jeDetsky && jePovoleny(v, it) }
                    .map { rebrik to it }
            }

    private fun jeDostupny(v: VstupGeneratora, rebrik: RebrikEntity): Boolean =
        aktualnyCvik(v, rebrik) != null

    /**
     * Cvik, ktorý má používateľ v danom rebríku robiť.
     *
     * Kľúčové: vyberá sa LEN z cvikov, ktoré sa dajú spraviť s dostupným náradím.
     * Ak presne ten stupeň náradie nemá (napr. L-sit na vyvýšených rukách potrebuje schod),
     * ustúpi sa na najbližší nižší dostupný - nikdy sa celý rebrík ticho nezahodí.
     */
    private fun aktualnyCvik(v: VstupGeneratora, rebrik: RebrikEntity): CvikEntity? {
        val cviky = v.cvikyPodlaRebrika[rebrik.id]?.filter { !it.jeDetsky } ?: return null
        val dostupne = cviky.filter { jePovoleny(v, it) }
        if (dostupne.isEmpty()) return null
        val uroven = v.urovne[rebrik.id] ?: 1
        dostupne.firstOrNull { it.uroven == uroven }?.let { return it }
        return dostupne.filter { it.uroven < uroven }.maxByOrNull { it.uroven }
            ?: dostupne.minByOrNull { it.uroven }
    }

    /**
     * Ciele, ktoré sa do tréningu nedostali, lebo na ne nie je náradie.
     * Appka to musí povedať nahlas - ticho zahodený cieľ je horší než žiadny.
     */
    private fun nesplnitelneCiele(v: VstupGeneratora): List<String> {
        val chyba = mutableListOf<String>()

        for (id in v.cieleZrucnosti) {
            val rebrik = v.rebriky.firstOrNull { it.id == id } ?: continue
            if (aktualnyCvik(v, rebrik) == null) {
                chyba += "„${rebrik.nazov}\" sa dnes nedá trénovať — žiadny jeho stupeň " +
                    "sa nezaobíde bez náradia, ktoré nemáš zapnuté."
            }
        }

        for (partia in v.prioritnePartie) {
            val jePreNu = dostupneCviky(v, null).any { (_, cvik) ->
                rozparsujPartie(cvik.partie).any { (kluc, vaha) -> kluc == partia.kluc && vaha >= 1.0 }
            }
            if (!jePreNu) {
                chyba += "Na partiu „${partia.nazov}\" nemáš zapnuté potrebné náradie, " +
                    "takže sa do tréningu nedostane."
            }
        }
        return chyba
    }

    /** Cvik sa dá zaradiť: je naň náradie a nemá značku, ktorú cvičiaci robiť nesmie. */
    private fun jePovoleny(v: VstupGeneratora, cvik: CvikEntity): Boolean {
        if (!maNaradie(v.naradie, cvik)) return false
        if (v.vylucitZnacky.isEmpty() || cvik.znacky.isBlank()) return true
        return cvik.znacky.split(",").none { it.trim() in v.vylucitZnacky }
    }

    private fun maNaradie(dostupne: Set<Naradie>, cvik: CvikEntity): Boolean {
        val potrebne = cvik.naradie
            .split(",")
            .mapNotNull { Naradie.z(it.trim()) }
            .filter { it != Naradie.ZIADNE }
        return potrebne.all { it in dostupne }
    }

    private fun deficityPartii(v: VstupGeneratora): Map<Partia, Double> =
        Partia.entries.associateWith { partia ->
            val ciel = Objem.cielSerii(
                partia = partia,
                prioritna = partia in v.prioritnePartie,
                tyzdnovOdZaciatku = v.tyzdnovOdZaciatku,
                deload = v.deload,
            )
            Objem.deficit(ciel, v.objemTyzdna[partia] ?: 0.0)
        }

    /**
     * Skóre cviku = najväčší príspevok jednej partie + 0,3 × ostatné. Prostý súčet uprednostňoval
     * cviky s tromi partiami (dipy, kliky do stojky) a kliky či drep sa nedostali na rad nikdy
     * (simulácia v revízii 0.11). Rebrík z posledných dvoch tréningov má nižšie skóre - striedanie.
     */
    private fun skoreCviku(
        cvik: CvikEntity,
        deficity: Map<Partia, Double>,
        v: VstupGeneratora,
    ): Double {
        val prispevky = mutableListOf<Double>()
        for ((kluc, vaha) in rozparsujPartie(cvik.partie)) {
            val partia = Partia.z(kluc) ?: continue
            val deficit = deficity[partia] ?: 0.0
            var prispevok = deficit * vaha
            // Bez tohto izolovaná partia (lýtka, predlaktia) nikdy nevyhrá nad viackĺbovým
            // cvikom, ktorý sčíta príspevky z dvoch partií - a zvolený cieľ by sa
            // do tréningu nedostal, hoci naň náradie je.
            if (partia in v.prioritnePartie) prispevok *= PRIORITNY_NASOBOK
            // Partia zaťažená včera alebo dnes sa penalizuje - potrebuje regeneráciu.
            val posledna = v.poslednaZataz[partia]
            if (posledna != null) {
                val dni = v.dnesEpochDen - posledna
                if (dni <= 0L) prispevok *= 0.2
                else if (dni == 1L) prispevok *= 0.6
            }
            prispevky += prispevok
        }
        if (prispevky.isEmpty()) return 0.0
        val najvacsi = prispevky.max()
        var skore = najvacsi + 0.3 * (prispevky.sum() - najvacsi)
        if (cvik.rebrikId in v.nedavneRebriky) skore *= 0.6
        return skore
    }

    /**
     * Pauza silového cviku podľa toho, čo to je: doplnky (lýtka, predlaktia, stred) 60 s,
     * ťažké stupne do 5 opakovaní 150 s, do 8 opakovaní 120 s, inak 90 s.
     */
    private fun pauzaSily(rebrik: RebrikEntity, cvik: CvikEntity): Int = when {
        rebrik.id in DOPLNKOVE || Skupina.z(rebrik.skupina) == Skupina.STRED -> Pravidla.PAUZA_DOPLNOK_S
        cvik.meranie != "vydrz" && cvik.cielMax <= 5 -> Pravidla.PAUZA_SILA_TAZKA_S
        cvik.meranie != "vydrz" && cvik.cielMax <= 8 -> Pravidla.PAUZA_SILA_STREDNA_S
        else -> Pravidla.PAUZA_SILA_S
    }

    /** Doplnkové rebríky - do silového bloku až po hlavných pohyboch. */
    private val DOPLNKOVE = setOf("vis", "predlaktia", "zadne-delty", "vypony", "poskoky")

    /**
     * Dávka na dnes: z posledného výkonu (dvojitá progresia, [Pravidla.dalsiCiel]), bez histórie
     * stred pásma (zručnosť spodok). Pri deloade nikdy viac než základ.
     */
    private fun cielPre(v: VstupGeneratora, cvik: CvikEntity, konzervativne: Boolean): Int {
        val zaklad = cielProCvik(cvik, konzervativne)
        val posledne = v.poslednyVykon[cvik.id].orEmpty()
        // Ťažšia jednoručka než naposledy = znova od spodku pásma (dvojitá progresia).
        val vaha = v.zatazCviku(cvik)
        val poslednaVaha = posledne.lastOrNull()?.zatazKg
        val ciel = if (vaha != null && poslednaVaha != null && vaha > poslednaVaha) zaklad else Pravidla.dalsiCiel(cvik, posledne, zaklad)
        return if (v.deload) minOf(ciel, zaklad) else ciel
    }

    private fun naposledy(v: VstupGeneratora, cvik: CvikEntity): List<Int> =
        v.poslednyVykon[cvik.id].orEmpty().mapNotNull { it.skutocnaHodnota }

    /**
     * Dávka bez histórie (nový stupeň): spodok pásma. Ďalej ju posúva dvojitá progresia -
     * štart v strede pásma bol pri novom, ťažšom cviku zbytočne ambiciózny (revízia 0.11).
     */
    @Suppress("UNUSED_PARAMETER")
    private fun cielProCvik(cvik: CvikEntity, konzervativne: Boolean): Int = cvik.cielMin.coerceAtLeast(1)

    /** Zoznam od posunu podľa dňa (deterministicky) - rozohriatie a mobilita sa tak striedajú. */
    private fun <T> rotuj(zoznam: List<T>, den: Long): List<T> {
        if (zoznam.isEmpty()) return zoznam
        val posun = Math.floorMod(den, zoznam.size.toLong()).toInt()
        return zoznam.drop(posun) + zoznam.take(posun)
    }
}
