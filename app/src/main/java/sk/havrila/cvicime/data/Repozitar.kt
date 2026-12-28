package sk.havrila.cvicime.data

import sk.havrila.cvicime.domain.Zataz
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import sk.havrila.cvicime.trening.RozrobenyUlozisko
import android.content.Context
import sk.havrila.cvicime.data.denik.CielEntity
import sk.havrila.cvicime.data.denik.DenikDatabase
import sk.havrila.cvicime.data.denik.DietaEntity
import sk.havrila.cvicime.data.denik.ProfilEntity
import sk.havrila.cvicime.data.denik.SeriaEntity
import sk.havrila.cvicime.data.denik.SeriaPartiaEntity
import sk.havrila.cvicime.data.denik.TestEntity
import sk.havrila.cvicime.data.denik.TreningEntity
import sk.havrila.cvicime.data.denik.UcastnikEntity
import sk.havrila.cvicime.data.denik.UrovenRebrikaEntity
import sk.havrila.cvicime.data.denik.UrovenUcastnikaEntity
import sk.havrila.cvicime.data.denik.VlastnyCvikEntity
import sk.havrila.cvicime.data.denik.VlastnyTreningEntity
import sk.havrila.cvicime.data.denik.ZvieraEntity
import sk.havrila.cvicime.data.katalog.CvikEntity
import sk.havrila.cvicime.data.katalog.KatalogDatabase
import sk.havrila.cvicime.data.katalog.RebrikEntity
import sk.havrila.cvicime.data.katalog.rozparsujPartie
import sk.havrila.cvicime.data.model.DruhCiela
import sk.havrila.cvicime.data.model.Naradie
import sk.havrila.cvicime.data.model.Meranie
import sk.havrila.cvicime.data.model.Obmedzenie
import sk.havrila.cvicime.data.model.Partia
import sk.havrila.cvicime.domain.Generator
import sk.havrila.cvicime.data.model.Blok
import sk.havrila.cvicime.domain.PlanBloku
import sk.havrila.cvicime.domain.PlanPartnera
import sk.havrila.cvicime.domain.PlanPolozka
import sk.havrila.cvicime.domain.PlanTreningu
import sk.havrila.cvicime.domain.Pravidla
import sk.havrila.cvicime.domain.StylTreningu
import sk.havrila.cvicime.domain.VlastnaPolozka
import sk.havrila.cvicime.domain.VstupGeneratora
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Jediné miesto, cez ktoré appka pracuje s dátami.
 * Drží dohromady katalóg (knižnica cvikov) a denník (história používateľa).
 */
class Repozitar(context: Context) {

    private val app = context.applicationContext
    val katalog = KatalogDatabase.ziskaj(app).dao()
    private val denikDb = DenikDatabase.ziskaj(app)
    val denik = denikDb.dao()
    val prefs = Prefs(app)

    /** Vnútorný priečinok appky (miesto rozrobeného tréningu). */
    val priecinok: java.io.File get() = app.filesDir

    // ---------------------------------------------------------------- profil a ciele

    suspend fun profil(): ProfilEntity = denik.profil() ?: ProfilEntity().also { denik.ulozProfil(it) }

    fun profilTok() = denik.profilTok()

    suspend fun ulozProfil(profil: ProfilEntity) = denik.ulozProfil(profil)

    suspend fun naradie(): Set<Naradie> =
        profil().naradie.split(",").mapNotNull { Naradie.z(it.trim()) }.toSet() + Naradie.ZIADNE

    fun cieleTok() = denik.aktivneCieleTok()

    suspend fun ulozCiel(ciel: CielEntity) = denik.ulozCiel(ciel)

    suspend fun zmazCiel(kluc: String) = denik.zmazCiel(kluc)

    /** Odporúčaný denný príjem bielkovín. 1,8 g/kg je stred pásma 1,6–2,2 z meta-analýzy. */
    fun odporucaneBielkoviny(vahaKg: Double): Int = Math.round(vahaKg * 1.8).toInt()

    // ---------------------------------------------------------------- katalóg

    fun rebrikyTok() = katalog.rebrikyTok()

    suspend fun rebriky() = katalog.rebriky()

    suspend fun cvikyRebrika(rebrikId: String) = katalog.cvikyRebrika(rebrikId)

    suspend fun cvik(id: String) = katalog.cvik(id)

    /** Úroveň v rebríku. [ucastnikId] 0 = hlavný používateľ (tabuľka uroven_rebrika), inak ďalší dospelý. */
    suspend fun urovenVRebriku(rebrikId: String, ucastnikId: Long = 0): Int =
        if (ucastnikId == 0L) denik.uroven(rebrikId)?.uroven ?: 1
        else denik.urovneUcastnika(ucastnikId).firstOrNull { it.rebrikId == rebrikId }?.uroven ?: 1

    suspend fun nastavUroven(rebrikId: String, uroven: Int, ucastnikId: Long = 0) {
        if (ucastnikId == 0L) {
            denik.ulozUroven(UrovenRebrikaEntity(rebrikId = rebrikId, uroven = uroven, zmeneneEpochDen = dnes()))
        } else {
            denik.ulozUrovenUcastnika(
                UrovenUcastnikaEntity(ucastnikId = ucastnikId, rebrikId = rebrikId, uroven = uroven, zmeneneEpochDen = dnes())
            )
        }
    }

    suspend fun urovne(ucastnikId: Long): Map<String, Int> =
        if (ucastnikId == 0L) denik.urovne().associate { it.rebrikId to it.uroven }
        else denik.urovneUcastnika(ucastnikId).associate { it.rebrikId to it.uroven }

    // ---------------------------------------------------------------- ďalší dospelí cvičiaci (0.7)

    fun ucastniciTok() = denik.ucastniciTok()

    fun vsetciUcastniciTok() = denik.vsetciUcastniciTok()

    suspend fun ucastnici() = denik.ucastnici()

    suspend fun ucastnik(id: Long) = denik.ucastnik(id)

    /**
     * Uloží cvičiaceho. Pri obmedzení "šetriť panvové dno" mu zároveň zapne cieľ
     * rebríka Panvové dno - bez neho by režim len zakazoval a nič nepridával.
     */
    suspend fun ulozUcastnika(ucastnik: UcastnikEntity): Long {
        val id = denik.ulozUcastnika(
            if (ucastnik.zaciatokEpochDen == 0L) ucastnik.copy(zaciatokEpochDen = dnes()) else ucastnik
        )
        val ulozenyId = if (ucastnik.id != 0L) ucastnik.id else id
        zladPanvoveDno(ulozenyId, Obmedzenie.PANVOVE_DNO in Obmedzenie.zCsv(ucastnik.obmedzenia))
        return ulozenyId
    }

    /** Obmedzenia hlavného používateľa - s tým istým dôsledkom na cieľ Panvové dno ako u ostatných. */
    suspend fun ulozMojeObmedzenia(obmedzenia: Set<Obmedzenie>) {
        prefs.mojeObmedzenia = obmedzenia.joinToString(",") { it.kluc }
        zladPanvoveDno(0L, Obmedzenie.PANVOVE_DNO in obmedzenia)
    }

    /** Cieľ Panvové dno prichádza a odchádza spolu s obmedzením; stupeň ostáva uložený. */
    private suspend fun zladPanvoveDno(ucastnikId: Long, zapnute: Boolean) {
        val ma = denik.aktivneCiele(ucastnikId).any { it.kluc == REBRIK_PANVOVE_DNO }
        if (zapnute && !ma) {
            denik.ulozCiel(
                CielEntity(
                    ucastnikId = ucastnikId, druh = DruhCiela.ZRUCNOST.kluc,
                    kluc = REBRIK_PANVOVE_DNO, nazov = "Panvové dno", priorita = 1,
                )
            )
        } else if (!zapnute && ma) {
            denik.zmazCiel(REBRIK_PANVOVE_DNO, ucastnikId)
        }
    }

    /** Názov cviku podľa id - aj vlastného („vlastny-3"), aby sa v histórii neukazovalo id. */
    suspend fun nazovCviku(cvikId: String): String = cvikPreVlastny(cvikId)?.nazov ?: "zmazaný cvik"

    fun cieleTok(ucastnikId: Long) = denik.aktivneCieleTok(ucastnikId)

    /** Obmedzenia cvičiaceho; hlavný používateľ ich má v Nastaveniach (napr. šetriť rameno). */
    suspend fun obmedzenia(ucastnikId: Long): Set<Obmedzenie> =
        if (ucastnikId == 0L) Obmedzenie.zCsv(prefs.mojeObmedzenia)
        else Obmedzenie.zCsv(denik.ucastnik(ucastnikId)?.obmedzenia.orEmpty())

    // ---------------------------------------------------------------- generovanie tréningu

    /**
     * Plán na dnes pre daného cvičiaceho. Náradie je spoločné pre domácnosť, všetko ostatné
     * (úrovne, ciele, objem, deload, obmedzenia) je jeho vlastné.
     */
    suspend fun zostavPlan(dostupneMinuty: Int, ucastnikId: Long = 0): PlanTreningu =
        Generator.zostav(vstupGeneratora(dostupneMinuty, ucastnikId, popri = false))

    /**
     * Plán druhého dospelého ZLADENÝ s hlavným: kde môže, cvičí ten istý rebrík (na svojom
     * stupni), kde nie (obmedzenie, náradie), šetrnú náhradu na tie isté partie. Cvičí sa tak
     * čo najviac spolu - rovnaký blok, rovnaký rytmus, často aj rovnaký cvik.
     */
    suspend fun zostavPlanPartnera(dostupneMinuty: Int, ucastnikId: Long, hlavny: PlanTreningu): PlanPartnera =
        Generator.zladPartnera(hlavny, vstupGeneratora(dostupneMinuty, ucastnikId, popri = true))

    /** „Pridať ešte" na konci tréningu - jeden blok navyše pre hlavného cvičiaceho. */
    suspend fun doplnok(ucastnikId: Long, blok: Blok, pouzite: Set<String>): PlanBloku? =
        Generator.doplnok(vstupGeneratora(30, ucastnikId, popri = false), blok, pouzite)

    /** Ten istý doplnok zladený pre druhého dospelého (na každú položku jeho položka alebo null). */
    suspend fun doplnokPartnera(ucastnikId: Long, doplnok: PlanBloku): List<PlanPolozka?> {
        val hlavny = PlanTreningu(listOf(doplnok), 0, emptyList(), false)
        return Generator.zladPartnera(hlavny, vstupGeneratora(30, ucastnikId, popri = true)).bloky[doplnok.blok].orEmpty()
    }

    /** Náhrady za cvik uprostred tréningu („Iný cvik"); prázdne = niet čo ponúknuť. */
    suspend fun nahrady(ucastnikId: Long, blok: Blok, polozka: PlanPolozka, pouzite: Set<String>): List<sk.havrila.cvicime.domain.Nahrada> =
        Generator.nahrady(vstupGeneratora(30, ucastnikId, popri = false), blok, polozka, pouzite)

    /** Vstup generátora pre cvičiaceho; [popri] = cvičí popri hlavnom (vlastná voľba „na čas"). */
    private suspend fun vstupGeneratora(dostupneMinuty: Int, ucastnikId: Long, popri: Boolean): VstupGeneratora {
        val profil = profil()
        val rebriky = katalog.rebriky()
        val cvikyPodlaRebrika = rebriky.associate { it.id to katalog.cvikyRebrika(it.id) }
        val urovne = urovne(ucastnikId)
        val ciele = denik.aktivneCiele(ucastnikId)
        val obmedzenia = obmedzenia(ucastnikId)
        val zaciatok = if (ucastnikId == 0L) profil.zaciatokEpochDen
        else denik.ucastnik(ucastnikId)?.zaciatokEpochDen ?: 0L

        val cieleZrucnosti = ciele.filter { DruhCiela.z(it.druh) == DruhCiela.ZRUCNOST }
            .sortedBy { it.priorita }
            .map { it.kluc }
        val prioritnePartie = ciele.filter { DruhCiela.z(it.druh) == DruhCiela.PARTIA }
            .mapNotNull { Partia.z(it.kluc) }
            .toSet()

        val dnesDen = dnes()
        val zaciatokTyzdna = zaciatokTyzdna(dnesDen)
        val objem = denik.objemPodlaPartii(zaciatokTyzdna, dnesDen, ucastnikId)
            .mapNotNull { o -> Partia.z(o.partia)?.let { it to o.serie } }
            .toMap()
        val poslednaZataz = denik.poslednaZatazPartii(ucastnikId)
            .mapNotNull { z -> Partia.z(z.partia)?.let { it to z.den } }
            .toMap()

        val tyzdnov = if (zaciatok > 0) {
            ((dnesDen - zaciatok) / 7).toInt().coerceAtLeast(0)
        } else {
            0
        }

        // Pre každý cvik série z JEHO posledného tréningu (nie zo všetkých) - z nich sa ráta dnešná dávka.
        // Odľahčený tréning sa vynechá: inak by jedna ľahšia dávka zhodila cvik na začiatok pásma.
        val odlahcene = denik.posledneTreningy(60).filter { it.poznamka == POZNAMKA_DELOAD }.map { it.id }.toSet()
        val poslednyVykon = denik.posledneSerieSily(ucastnikId)
            .filter { it.treningId !in odlahcene }
            .groupBy { it.cvikId }
            .mapValues { (_, serie) -> serie.filter { it.treningId == serie.first().treningId }.sortedBy { it.poradie } }
        // Rebríky silového bloku z posledných dvoch tréningov tohto cvičiaceho - striedanie cvikov.
        val nedavne = denik.posledneTreningy(10)
            .map { t -> denik.serieTreningu(t.id).filter { it.ucastnikId == ucastnikId && it.blok == "sila" } }
            .filter { it.isNotEmpty() }
            .take(2)
            .flatMap { serie -> serie.map { it.rebrikId } }
            .toSet()
        val spolocne = prefs.nastavenieTreningu
        val zataze = zataze(cvikyPodlaRebrika.values.flatten(), ucastnikId)
        return VstupGeneratora(
                dostupneMinuty = dostupneMinuty,
                naradie = naradie(),
                urovne = urovne,
                cieleZrucnosti = cieleZrucnosti,
                prioritnePartie = prioritnePartie,
                objemTyzdna = objem,
                poslednaZataz = poslednaZataz,
                dnesEpochDen = dnesDen,
                tyzdnovOdZaciatku = tyzdnov,
                deload = potrebujeDeload(ucastnikId),
                rebriky = rebriky,
                cvikyPodlaRebrika = cvikyPodlaRebrika,
                vylucitZnacky = obmedzenia.flatMap { it.vylucujeZnacky }.toSet(),
                poslednyVykon = poslednyVykon,
                nedavneRebriky = nedavne,
                zatazCviku = { zataze[it.id] },
                // „Ako dnes" je spoločné pre všetkých, čo dnes cvičia - rovnaký štýl, každý svoj plán.
                // Kto cvičí popri, má vlastnú voľbu „všetko na čas" (ty na počet, ona na čas).
                nastavenie = if (popri) {
                    spolocne.copy(vsetkoNaCas = prefs.naCasUcastnika(ucastnikId) ?: spolocne.vsetkoNaCas)
                } else {
                    spolocne
                },
            )
    }

    /**
     * Váha jednoručky na dnes pre cviky, ktoré ju používajú: z posledného vyhodnotenia, inak
     * z poslednej série, inak opatrný začiatok (ďalší dospelý polovica). Po dvoch týždňoch bez
     * tréningu o krok menej - návrat má byť ľahší (prax, nie štúdia).
     */
    private suspend fun zataze(cviky: List<CvikEntity>, ucastnikId: Long): Map<String, Double> {
        val j = prefs.jednorucky
        val poPauze = (dniOdTreningu() ?: 0) >= 14
        return cviky.filter { Zataz.jeSoZatazou(it) }.associate { cvik ->
            val znama = prefs.zataz(ucastnikId, cvik.id) ?: denik.poslednaVaha(cvik.id, ucastnikId)
            cvik.id to when {
                znama != null -> if (poPauze) Zataz.posun(znama, -1, j) else Zataz.zaokruhli(znama, j)
                ucastnikId == 0L -> Zataz.zaciatok(cvik, j)
                else -> Zataz.zaokruhli(Zataz.zaciatok(cvik, j) / 2, j)
            }
        }
    }

    /**
     * Deload je heuristika, nie pravidlo - publikované číselné kritériá neexistujú.
     * Preto je zámerne konzervatívny: musia byť DVA dokončené tréningy po sebe,
     * v ktorých väčšina silových sérií skončila na doraz.
     */
    private suspend fun potrebujeDeload(ucastnikId: Long = 0): Boolean {
        // Posledné dva tréningy, na ktorých tento cvičiaci naozaj cvičil.
        val serie = denik.posledneTreningy(20)
            .map { t -> denik.serieTreningu(t.id).filter { it.ucastnikId == ucastnikId } }
            .filter { it.isNotEmpty() }
            .take(2)
        if (serie.size < 2) return false
        return Pravidla.potrebujeDeload(serie)
    }

    // ---------------------------------------------------------------- priebeh tréningu

    suspend fun zacniTrening(planovaneMinuty: Int, rodinny: Boolean, deload: Boolean = false): Long {
        // Predošlý tréning ostal otvorený (systém zabil appku a prehrávač sa obnovil): uzavrieť ho,
        // inak by zmizol z histórie, hoci jeho série sa do objemu rátajú.
        prefs.beziaciTreningId.takeIf { it > 0 }?.let { uzavriPreruseny(it) }
        val teraz = LocalDateTime.now()
        val id = denik.vlozTrening(
            TreningEntity(
                zaciatok = System.currentTimeMillis(),
                epochDen = teraz.toLocalDate().toEpochDay(),
                minutyDna = teraz.toLocalTime().toSecondOfDay() / 60,
                planovaneMinuty = planovaneMinuty,
                rodinny = rodinny,
                poznamka = if (deload) POZNAMKA_DELOAD else "",
            )
        )
        prefs.beziaciTreningId = id
        prefs.poslednaSeriaMs = 0L
        return id
    }

    /**
     * Uzavrie tréning, ktorý prerušil systém. Najprv dopíše, čo mal prehrávač rozpísané a v denníku
     * ešte nie je: sériu druhého dospelého a účasť detí - inak by sa pri uzavretí stratili.
     */
    suspend fun uzavriPreruseny(treningId: Long): List<Postup> {
        val r = RozrobenyUlozisko.nacitaj(this, ajStary = true)?.takeIf { it.treningId == treningId }
        val p = r?.partner
        r?.partnerZapis?.let { z -> if (p != null) zapisPartnerovu(treningId, r.poradieSerie + 1, z, p.ucastnikId) }
        if (r != null && r.labky > 0) r.deti.forEach {
            denik.ulozUcast(sk.havrila.cvicime.data.denik.UcastEntity(treningId = treningId, dietaId = it, splneneKroky = r.labky))
        }
        return ukonciTrening(
            treningId, pocitPo = null, zachovajPrazdny = r != null && r.labky > 0,
            nehodnotit = r?.let { sk.havrila.cvicime.ui.obrazovky.nedocvicene(it.kroky, it.hlavnyId) }.orEmpty(),
        )
            .also { RozrobenyUlozisko.zmaz(this@Repozitar) }
    }

    /** Séria druhého dospelého z jeho rozpísaného zápisu. */
    suspend fun zapisPartnerovu(
        treningId: Long,
        poradie: Int,
        z: sk.havrila.cvicime.ui.obrazovky.PartnerZapis,
        ucastnikId: Long,
        preskocena: Boolean = false,
    ): Long = zapisSeriu(
        treningId = treningId,
        blok = z.blok.kluc,
        poradie = poradie,
        cvik = z.krok.polozka.cvik,
        planHodnota = z.krok.polozka.ciel,
        skutocnaHodnota = if (preskocena) null else z.hodnota,
        rir = z.rir?.hodnota,
        preskocena = preskocena,
        ucastnikId = ucastnikId,
        priznak = z.priznak,
        naCasS = z.krok.polozka.naCasS,
        zatazKg = z.zatazKg,
    )

    /** Čas, keď bola appka zabitá, nie je cvičenie - o tú medzeru sa posunie začiatok. */
    suspend fun vynechajMedzeru(treningId: Long, medzeraMs: Long) {
        val t = denik.trening(treningId) ?: return
        denik.aktualizujTrening(t.copy(zaciatok = t.zaciatok + medzeraMs.coerceAtLeast(0L)))
    }

    /** Tréning sa stal rodinným (dieťa sa pridalo uprostred). */
    suspend fun oznacRodinny(treningId: Long) {
        val t = denik.trening(treningId) ?: return
        if (!t.rodinny) denik.aktualizujTrening(t.copy(rodinny = true))
    }

    suspend fun zapisSeriu(
        treningId: Long,
        blok: String,
        poradie: Int,
        cvik: CvikEntity,
        planHodnota: Int,
        skutocnaHodnota: Int?,
        rir: Int?,
        preskocena: Boolean = false,
        ucastnikId: Long = 0,
        priznak: Boolean = false,
        /** séria odcvičená na odpočet bez počítania (sekundy); null = [skutocnaHodnota] je naozaj zistená */
        naCasS: Int? = null,
        zatazKg: Double? = null,
    ): Long {
        val den = dnes()
        // Bez počtu sa nesmie zapísať plán ako výkon - vznikol by falošný rekord aj falošná dávka.
        val vydrz = cvik.meranie == Meranie.VYDRZ.kluc
        val sekundy = naCasS?.let { if (vydrz && cvik.jednostranny) it / 2 else it }
        val seriaId = denik.vlozSeriu(
            SeriaEntity(
                treningId = treningId,
                epochDen = den,
                blok = blok,
                poradie = poradie,
                cvikId = cvik.id,
                rebrikId = cvik.rebrikId,
                uroven = cvik.uroven,
                meranie = if (sekundy != null && !vydrz) Meranie.CAS.kluc else cvik.meranie,
                partie = cvik.partie,
                planHodnota = sekundy ?: planHodnota,
                skutocnaHodnota = if (skutocnaHodnota != null) sekundy ?: skutocnaHodnota else null,
                rir = rir,
                zatazKg = zatazKg,
                preskocena = preskocena,
                ucastnikId = ucastnikId,
                priznak = priznak,
            )
        )
        val rozpad = rozparsujPartie(cvik.partie).map { (kluc, vaha) ->
            SeriaPartiaEntity(seriaId = seriaId, partia = kluc, vaha = vaha)
        }
        if (rozpad.isNotEmpty()) denik.vlozSeriaPartie(rozpad)
        prefs.poslednaSeriaMs = System.currentTimeMillis()
        return seriaId
    }

    /** Dodatočne označí už zapísanú sériu príznakom tela (otázka prišla až po zápise). */
    suspend fun nastavPriznak(seriaId: Long, priznak: Boolean) = denik.nastavPriznak(seriaId, priznak)

    /**
     * Uzavrie tréning a JEDINÝ raz vyhodnotí postupy všetkých dospelých, ktorí cvičili.
     * Volajúci si výsledok berie odtiaľto - druhé volanie vyhodnotPostupy by posunulo
     * stupeň ešte raz (chyba z 0.4.0, opravená v 0.7: po tréningu skok o 2 stupne).
     */
    suspend fun ukonciTrening(
        treningId: Long,
        pocitPo: Int?,
        zachovajPrazdny: Boolean = false,
        /** (kto, cvik), ktoré sa uprostred vymenili - z pár sérií sa o stupni ani váhe nerozhoduje */
        nehodnotit: Set<Pair<Long, String>> = emptySet(),
    ): List<Postup> {
        val t = denik.trening(treningId) ?: return emptyList()
        if (t.dokonceny) return emptyList() // druhé uzavretie (napr. po otočení obrazovky) nič neposúva
        // Tréning ukončený skôr, než sa odcvičila prvá séria, nemá v histórii ani štatistikách čo robiť.
        val serie = denik.serieTreningu(treningId)
        if (!zachovajPrazdny && serie.none { !it.preskocena && it.skutocnaHodnota != null }) {
            denik.zmazTrening(treningId)
            prefs.beziaciTreningId = -1
            return emptyList()
        }
        // Koniec je najneskôr chvíľu po poslednej sérii - tréning uzavretý až ráno nemá 12 hodín.
        val poslednaSeria = prefs.poslednaSeriaMs.takeIf { it >= t.zaciatok }
            ?: (t.zaciatok + t.planovaneMinuty * 60_000L)
        val koniec = minOf(System.currentTimeMillis(), poslednaSeria + 5 * 60_000L)
        denik.aktualizujTrening(
            t.copy(koniec = koniec, pocitPo = pocitPo, dokonceny = true)
        )
        prefs.beziaciTreningId = -1
        return vyhodnotPostupyVsetkych(treningId, nehodnotit)
    }

    /**
     * Po tréningu prehodnotí, či sa v niektorom rebríku posunúť o stupeň.
     * Progresia pri vlastnej váhe je ťažšia variácia, nie viac opakovaní donekonečna.
     */
    suspend fun vyhodnotPostupy(treningId: Long): List<Pair<String, Int>> =
        vyhodnotPostupyVsetkych(treningId).filter { it.ucastnikId == 0L }.map { it.rebrikId to it.uroven }

    /** Postupy všetkých dospelých, ktorí na tréningu cvičili - každý podľa vlastných sérií. */
    suspend fun vyhodnotPostupyVsetkych(treningId: Long, nehodnotit: Set<Pair<Long, String>> = emptySet()): List<Postup> {
        val zmeny = mutableListOf<Postup>()
        val serie = denik.serieTreningu(treningId)
            .filter { (it.blok == "sila" || it.blok == "skill") && it.meranie != Meranie.CAS.kluc }
            .filter { (it.ucastnikId to it.cvikId) !in nehodnotit }
        val sTouIstouVahou = posunVahy(treningId, nehodnotit)
        for ((kluc, vsetkyStupne) in serie.groupBy { it.ucastnikId to it.rebrikId }) {
            val (ucastnikId, rebrikId) = kluc
            // Len série na jeho aktuálnom stupni: výmena za ľahšiu verziu dá do jedného rebríka dva
            // stupne a ľahšie série by sa merali cieľom ťažšieho cviku.
            val stupen = urovenVRebriku(rebrikId, ucastnikId)
            val serieRebrika = vsetkyStupne.filter { it.uroven == stupen }.ifEmpty { continue }
            val cvik = katalog.cvik(serieRebrika.first().cvikId) ?: continue
            // Pri jednoručkách najprv rastie (alebo klesá) váha, stupeň až keď sa s ňou nedá pohnúť.
            if (serieRebrika.any { it.zatazKg != null } && (ucastnikId to cvik.id) !in sTouIstouVahou) continue
            val max = katalog.maxUroven(rebrikId) ?: continue
            val aktualna = urovenVRebriku(rebrikId, ucastnikId)
            // Cvičil sa nižší stupeň (ústup pre náradie alebo obmedzenie)? Potom nič neposúvať -
            // inak by stupeň rástol, hoci človek robí stále to isté (revízia 0.11).
            if (cvik.uroven != aktualna) continue
            // Panvové dno sa neposúva automaticky - len ručne, keď je bez príznakov.
            if (rebrikId == REBRIK_PANVOVE_DNO) continue
            when {
                Pravidla.maPostupitVyssie(serieRebrika, cvik) && aktualna < max -> {
                    nastavUroven(rebrikId, aktualna + 1, ucastnikId)
                    zmeny += Postup(ucastnikId, rebrikId, aktualna + 1)
                }
                Pravidla.maKlesnutNizsie(serieRebrika, cvik) && aktualna > 1 -> {
                    nastavUroven(rebrikId, aktualna - 1, ucastnikId)
                    zmeny += Postup(ucastnikId, rebrikId, aktualna - 1)
                }
            }
        }
        return zmeny
    }

    /**
     * Určí váhu jednoručiek na nabudúce a zapamätá ju. Vráti cviky (kto, cvik), pri ktorých sa
     * váha nemení - len tam má zmysel uvažovať o zmene stupňa.
     */
    private suspend fun posunVahy(treningId: Long, nehodnotit: Set<Pair<Long, String>>): Set<Pair<Long, String>> {
        val j = prefs.jednorucky
        return denik.serieTreningu(treningId)
            .filter { (it.blok == "sila" || it.blok == "skill") && it.zatazKg != null && !it.preskocena }
            .filter { (it.ucastnikId to it.cvikId) !in nehodnotit }
            .groupBy { it.ucastnikId to it.cvikId }
            .filter { (kluc, serie) ->
                val (ucastnikId, cvikId) = kluc
                val cvik = katalog.cvik(cvikId) ?: return@filter true
                val nova = Zataz.nabuduce(serie, cvik, j) ?: return@filter true
                prefs.ulozZataz(ucastnikId, cvikId, nova)
                nova == serie.last { it.zatazKg != null }.zatazKg
            }.keys
    }

    // ---------------------------------------------------------------- vlastné tréningy a cviky

    fun vlastneTreningyTok() = denik.vlastneTreningyTok()

    suspend fun vlastnyTrening(id: Long) = denik.vlastnyTrening(id)

    suspend fun zmazVlastnyTrening(id: Long) = denik.zmazVlastnyTrening(id)

    suspend fun ulozVlastnyTrening(id: Long, nazov: String, styl: StylTreningu, polozky: List<VlastnaPolozka>): Long =
        denik.ulozVlastnyTrening(
            VlastnyTreningEntity(
                id = id,
                nazov = nazov,
                styl = styl.kluc,
                polozky = polozkyNaJson(polozky),
                vytvoreneEpochDen = dnes(),
            )
        )

    suspend fun ulozVlastnyCvik(c: VlastnyCvikEntity): Long = denik.ulozVlastnyCvik(c)

    suspend fun vlastneCviky() = denik.vlastneCviky()

    /**
     * Cvik podľa id - z knižnice, alebo vlastný („vlastny-<id>"). Vlastný sa tvári ako cvik
     * bez rebríka (rebrik „vlastne"): dá sa cvičiť a zapisovať, do postupov sa neráta.
     */
    suspend fun cvikPreVlastny(id: String): CvikEntity? {
        if (!id.startsWith(PREFIX_VLASTNY)) return katalog.cvik(id)
        val v = denik.vlastnyCvik(id.removePrefix(PREFIX_VLASTNY).toLongOrNull() ?: return null) ?: return null
        return CvikEntity(
            id = id,
            rebrikId = REBRIK_VLASTNE,
            uroven = 1,
            nazov = v.nazov,
            meranie = v.meranie,
            cielMin = 1,
            cielMax = 999,
            naradie = "ziadne",
            partie = "",
            cue = v.popis.lines().filter { it.isNotBlank() }.joinToString("|"),
            chyby = "",
            pohyb = v.pohyb,
        )
    }

    /** Plán z uloženého vlastného tréningu; null = šablóna neexistuje alebo nemá cviky. */
    suspend fun vlastnyPlan(id: Long, ucastnikId: Long = 0): PlanTreningu? {
        val t = denik.vlastnyTrening(id) ?: return null
        val polozky = jsonNaPolozky(t.polozky).mapNotNull { vp -> cvikPreVlastny(vp.cvikId)?.let { it to vp } }
        if (polozky.isEmpty()) return null
        val zataze = zataze(polozky.map { it.first }, ucastnikId)
        return Generator.zVlastneho(StylTreningu.z(t.styl), polozky, prefs.nastavenieTreningu) { zataze[it.id] }
    }

    fun polozkyVlastneho(t: VlastnyTreningEntity): List<VlastnaPolozka> = jsonNaPolozky(t.polozky)

    private fun polozkyNaJson(polozky: List<VlastnaPolozka>): String = org.json.JSONArray().apply {
        polozky.forEach { p ->
            put(org.json.JSONObject().apply {
                put("cvik", p.cvikId); put("serie", p.serie); put("ciel", p.ciel); put("pauza", p.pauzaS)
                p.naCasS?.let { put("naCas", it) }
            })
        }
    }.toString()

    private fun jsonNaPolozky(json: String): List<VlastnaPolozka> = runCatching {
        val pole = org.json.JSONArray(json)
        (0 until pole.length()).map { i ->
            val o = pole.getJSONObject(i)
            VlastnaPolozka(
                cvikId = o.getString("cvik"),
                serie = o.optInt("serie", 3),
                ciel = o.optInt("ciel", 10),
                naCasS = if (o.has("naCas")) o.getInt("naCas") else null,
                pauzaS = o.optInt("pauza", Pravidla.PAUZA_SILA_S),
            )
        }
    }.getOrDefault(emptyList())

    // ---------------------------------------------------------------- testy

    suspend fun zapisTest(cvik: CvikEntity, hodnota: Int, jeVstupny: Boolean) {
        val teraz = LocalDateTime.now()
        denik.vlozTest(
            TestEntity(
                epochDen = teraz.toLocalDate().toEpochDay(),
                minutyDna = teraz.toLocalTime().toSecondOfDay() / 60,
                rebrikId = cvik.rebrikId,
                cvikId = cvik.id,
                uroven = cvik.uroven,
                meranie = cvik.meranie,
                hodnota = hodnota,
                jeVstupny = jeVstupny,
            )
        )
    }

    /**
     * Sila kolíše počas dňa. Ak sa retest robí v inú dennú dobu ako pôvodný test,
     * čísla sa nedajú poctivo porovnať - appka to musí povedať, nie to zamlčať.
     */
    suspend fun upozornenieNaDennuDobu(): String? {
        val prvy = denik.prvyVstupnyTest() ?: return null
        val teraz = LocalTime.now().toSecondOfDay() / 60
        val rozdiel = kotlin.math.abs(teraz - prvy.minutyDna)
        if (rozdiel <= Pravidla.TOLERANCIA_DENNEJ_DOBY_MINUT) return null
        val h = prvy.minutyDna / 60
        val m = prvy.minutyDna % 60
        return "Pôvodný test si robil o %02d:%02d. Zmeraj sa v podobný čas — sila cez deň kolíše " .format(h, m) +
            "a inak by graf ukázal progres, ktorý žiadny nie je."
    }

    suspend fun jeCasNaRetest(): Boolean {
        val posledny = denik.poslednyTestDen() ?: return false
        return dnes() - posledny >= Pravidla.RETEST_PO_DNOCH
    }

    // ---------------------------------------------------------------- deti

    fun detiTok() = denik.detiTok()

    suspend fun ulozDieta(dieta: DietaEntity) = denik.ulozDieta(dieta)

    suspend fun odomkniZviera(dietaId: Long, zvieraKluc: String) {
        denik.odomkniZviera(
            ZvieraEntity(dietaId = dietaId, zvieraKluc = zvieraKluc, odomknuteEpochDen = dnes())
        )
    }

    fun zvierataTok() = denik.vsetkyZvierataTok()

    // ---------------------------------------------------------------- denný záznam a miery

    suspend fun prepniBielkoviny(): Boolean {
        val den = dnes()
        val z = denik.dennyZaznam(den) ?: sk.havrila.cvicime.data.denik.DennyZaznamEntity(epochDen = den)
        val novy = z.copy(bielkovinySplnene = !z.bielkovinySplnene)
        denik.ulozDennyZaznam(novy)
        return novy.bielkovinySplnene
    }

    suspend fun bielkovinyDnes(): Boolean = denik.dennyZaznam(dnes())?.bielkovinySplnene == true

    suspend fun zapisPrekazku(druh: String) {
        denik.vlozPrekazku(sk.havrila.cvicime.data.denik.PrekazkaEntity(epochDen = dnes(), druh = druh))
    }

    /** Koľko dní uplynulo od posledného dokončeného tréningu; null = ešte žiadny nebol. */
    suspend fun dniOdTreningu(): Long? {
        val posledny = denik.poslednyTrening() ?: return null
        return dnes() - posledny.epochDen
    }

    // ---------------------------------------------------------------- kotva pripomienky

    /** Kotva sa ukladá do profilu (zdroj pravdy) aj do SharedPreferences (číta ich BootReceiver). */
    suspend fun ulozKotvu(context: android.content.Context, text: String, minuty: Int) {
        ulozProfil(profil().copy(kotvaText = text, kotvaMinuty = minuty))
        context.getSharedPreferences("cvicime", android.content.Context.MODE_PRIVATE)
            .edit().putInt("kotva_minuty", minuty).apply()
        sk.havrila.cvicime.pripomienky.Pripomienky.naplanujDennu(context, minuty)
    }

    // ---------------------------------------------------------------- export

    /**
     * Záloha denníka ako JSON: čitateľný prehľad a k nemu úplná kópia ([Zaloha]), z ktorej sa dá
     * všetko obnoviť. Katalóg sa nezálohuje - je v APK. Zápis do súboru rieši UI cez MediaStore.
     */
    suspend fun exportujJson(): String {
        val koren = org.json.JSONObject()
        koren.put("appka", "Cvičíme")
        koren.put("exportovane_epoch_den", dnes())
        koren.put("profil", org.json.JSONObject().apply {
            val p = profil()
            put("vaha_kg", p.vahaKg); put("vyska_cm", p.vyskaCm); put("naradie", p.naradie)
            put("bielkoviny_ciel_g", p.bielkovinyCielG); put("zaciatok_epoch_den", p.zaciatokEpochDen)
        })
        koren.put("ciele", org.json.JSONArray().apply {
            denik.aktivneCiele().forEach { c ->
                put(org.json.JSONObject().apply { put("druh", c.druh); put("kluc", c.kluc); put("nazov", c.nazov) })
            }
        })
        koren.put("urovne", org.json.JSONArray().apply {
            denik.urovne().forEach { u ->
                put(org.json.JSONObject().apply { put("rebrik", u.rebrikId); put("uroven", u.uroven) })
            }
        })
        koren.put("treningy", org.json.JSONArray().apply {
            denik.posledneTreningy(10_000).forEach { t ->
                put(org.json.JSONObject().apply {
                    put("id", t.id); put("epoch_den", t.epochDen); put("minuty_dna", t.minutyDna)
                    put("rodinny", t.rodinny)
                    put("serie", org.json.JSONArray().apply {
                        denik.serieTreningu(t.id).forEach { s ->
                            put(org.json.JSONObject().apply {
                                put("cvik", s.cvikId); put("blok", s.blok); put("plan", s.planHodnota); put("meranie", s.meranie)
                                put("zataz_kg", s.zatazKg ?: org.json.JSONObject.NULL)
                                put("skutocne", s.skutocnaHodnota ?: org.json.JSONObject.NULL)
                                put("rir", s.rir ?: org.json.JSONObject.NULL); put("preskocena", s.preskocena)
                                put("ucastnik", s.ucastnikId); put("priznak", s.priznak)
                            })
                        }
                    })
                })
            }
        })
        koren.put("testy", org.json.JSONArray().apply {
            denik.vsetkyTesty().forEach { t ->
                put(org.json.JSONObject().apply {
                    put("epoch_den", t.epochDen); put("minuty_dna", t.minutyDna)
                    put("rebrik", t.rebrikId); put("uroven", t.uroven); put("hodnota", t.hodnota)
                })
            }
        })
        koren.put("dospeli", org.json.JSONArray().apply {
            denik.vsetciUcastniciTok().first().forEach { u ->
                put(org.json.JSONObject().apply {
                    put("id", u.id); put("meno", u.meno); put("obmedzenia", u.obmedzenia); put("aktivny", u.aktivny)
                    put("ciele", org.json.JSONArray(denik.aktivneCiele(u.id).map { it.kluc }))
                    put("urovne", org.json.JSONObject().apply { urovne(u.id).forEach { (r, st) -> put(r, st) } })
                })
            }
        })
        koren.put("vlastne_treningy", org.json.JSONArray().apply {
            denik.vlastneTreningyTok().first().forEach { t ->
                put(org.json.JSONObject().apply { put("nazov", t.nazov); put("styl", t.styl); put("polozky", org.json.JSONArray(t.polozky)) })
            }
        })
        koren.put("vlastne_cviky", org.json.JSONArray().apply {
            denik.vlastneCviky().forEach { c ->
                put(org.json.JSONObject().apply { put("id", c.id); put("nazov", c.nazov); put("meranie", c.meranie); put("popis", c.popis) })
            }
        })
        koren.put("miery", org.json.JSONArray().apply {
            denik.vsetkyMiery().forEach { m ->
                put(org.json.JSONObject().apply { put("epoch_den", m.epochDen); put("typ", m.typ); put("hodnota", m.hodnota) })
            }
        })
        koren.put("deti", org.json.JSONArray().apply {
            denik.deti().forEach { d ->
                put(org.json.JSONObject().apply {
                    put("meno", d.meno); put("vek", d.vek)
                    put("zvierata", org.json.JSONArray(denik.zvierataDietata(d.id).map { it.zvieraKluc }))
                })
            }
        })
        withContext(Dispatchers.IO) { koren.put(Zaloha.KLUC, Zaloha.vytvor(denikDb.openHelper.writableDatabase, prefs.vsetko)) }
        return koren.toString(2)
    }

    /** Čo je v zálohe - vyhodí [ChybnaZaloha] s vysvetlením, keď sa načítať nedá. Nič nemení. */
    suspend fun pozriZalohu(json: String): ObsahZalohy = withContext(Dispatchers.IO) {
        Zaloha.obsah(rozparsujZalohu(json), denikDb.openHelper.writableDatabase.version)
    }

    /**
     * Nahradí celý denník aj nastavenia obsahom zálohy. Všetko alebo nič: pri chybe uprostred
     * sa transakcia vráti a ostane pôvodný stav.
     */
    suspend fun obnovZoZalohy(json: String): ObsahZalohy = withContext(Dispatchers.IO) {
        val koren = rozparsujZalohu(json)
        val db = denikDb.openHelper.writableDatabase
        val obsah = Zaloha.obsah(koren, db.version)
        denikDb.runInTransaction {
            Zaloha.obnovTabulky(db, koren)
            Zaloha.obnovNastavenia(prefs.vsetko, koren) // chybné nastavenia vrátia aj denník
        }
        // Miesto v tréningu z doby pred obnovou už neplatí; tréning nedokončený v zálohe ponúkne Domov.
        RozrobenyUlozisko.zmaz(this@Repozitar)
        prefs.beziaciTreningId = denik.nedokoncenyTrening()?.id ?: -1L
        prefs.poslednaSeriaMs = 0L
        sk.havrila.cvicime.pripomienky.Pripomienky.naplanujDennu(app, prefs.vsetko.getInt("kotva_minuty", -1))
        obsah
    }

    private fun rozparsujZalohu(json: String): org.json.JSONObject =
        runCatching { org.json.JSONObject(json) }.getOrNull() ?: throw ChybnaZaloha("Súbor sa nedá prečítať ako záloha.")

    // ---------------------------------------------------------------- štatistiky a rekordy (0.6)

    fun dniTreningovTok(odDna: Long) = denik.dniTreningovTok(odDna)

    fun suhrnTreningovTok(odDna: Long = 0) = denik.suhrnTreningovTok(odDna)

    fun pocetSeriiTok() = denik.pocetSeriiTok()

    /**
     * Osobné rekordy dosiahnuté v danom tréningu - séria, ktorá prekonala doterajšie maximum
     * na TOM ISTOM cviku. Prvé vyskúšanie cviku rekord nie je (nebolo s čím porovnať).
     * Na jeden cvik sa vráti najviac jeden rekord (najlepšia séria tréningu).
     */
    suspend fun rekordyTreningu(treningId: Long, ucastnikId: Long = 0): List<Rekord> {
        // S inou váhou sa opakovania porovnať nedajú - rekord je len voči rovnakej.
        val predtym = denik.maximaCvikov(treningId, ucastnikId).associate { (it.cvikId to it.zatazKg) to it.hodnota }
        return denik.serieTreningu(treningId)
            .filter { !it.preskocena && it.skutocnaHodnota != null && it.ucastnikId == ucastnikId }
            // Rozohriatie a mobilita zapisujú plán ako skutočnosť - "rekord" by tam bol len vyšší plán.
            .filter { it.blok in BLOKY_S_REKORDOM && it.meranie != Meranie.CAS.kluc }
            .groupBy { it.cvikId to it.zatazKg }
            .mapNotNull { (kluc, serie) ->
                val cvikId = kluc.first
                val najlepsia = serie.maxBy { it.skutocnaHodnota!! }
                val stare = predtym[kluc] ?: return@mapNotNull null
                if (najlepsia.skutocnaHodnota!! <= stare) return@mapNotNull null
                Rekord(
                    cvikId = cvikId,
                    nazov = nazovCviku(cvikId),
                    rebrikId = najlepsia.rebrikId,
                    meranie = najlepsia.meranie,
                    hodnota = najlepsia.skutocnaHodnota,
                    predtym = stare,
                    epochDen = najlepsia.epochDen,
                    zatazKg = kluc.second,
                )
            }
    }

    /** Posledné osobné rekordy naprieč históriou (najnovšie prvé). */
    suspend fun posledneRekordy(limit: Int = 8, ucastnikId: Long = 0): List<Rekord> {
        val maxima = mutableMapOf<Pair<String, Double?>, Int>()
        val rekordy = mutableListOf<Rekord>()
        // Za jeden deň sa na cvik ráta len najlepšia séria - inak by každá séria bola "rekord".
        for ((_, dennySet) in denik.vsetkyOdcviceneSerie(ucastnikId).filter { it.blok in BLOKY_S_REKORDOM && it.meranie != Meranie.CAS.kluc }.groupBy { Triple(it.epochDen, it.cvikId, it.zatazKg) }) {
            val najlepsia = dennySet.maxBy { it.skutocnaHodnota!! }
            val hodnota = najlepsia.skutocnaHodnota!!
            val kluc = najlepsia.cvikId to najlepsia.zatazKg
            val stare = maxima[kluc]
            if (stare != null && hodnota > stare) {
                rekordy += Rekord(
                    cvikId = najlepsia.cvikId,
                    nazov = nazovCviku(najlepsia.cvikId),
                    rebrikId = najlepsia.rebrikId,
                    meranie = najlepsia.meranie,
                    hodnota = hodnota,
                    predtym = stare,
                    epochDen = najlepsia.epochDen,
                    zatazKg = kluc.second,
                )
            }
            if (stare == null || hodnota > stare) maxima[kluc] = hodnota
        }
        return rekordy.sortedByDescending { it.epochDen }.take(limit)
    }

    // ---------------------------------------------------------------- pomocné

    /** Dnešok; testy ho posúvajú, lebo výber cvikov závisí od dňa. */
    internal var hodiny: () -> LocalDate = { LocalDate.now() }

    fun dnes(): Long = hodiny().toEpochDay()

    fun zaciatokTyzdna(den: Long): Long {
        val d = LocalDate.ofEpochDay(den)
        return d.minusDays((d.dayOfWeek.value - 1).toLong()).toEpochDay()
    }

    companion object {
        @Volatile
        private var instancia: Repozitar? = null

        fun ziskaj(context: Context): Repozitar =
            instancia ?: synchronized(this) {
                instancia ?: Repozitar(context).also { instancia = it }
            }
    }
}

/** Osobný rekord - [hodnota] sú opakovania alebo sekundy podľa [meranie]. */
data class Rekord(
    val cvikId: String,
    val nazov: String,
    val rebrikId: String,
    val meranie: String,
    val hodnota: Int,
    val predtym: Int,
    val epochDen: Long,
    /** váha jednoručky, pri ktorej rekord platí (inú váhu nemožno porovnať) */
    val zatazKg: Double? = null,
)

private val BLOKY_S_REKORDOM = setOf("sila", "skill", "kondicia")

/** Vlastné cviky majú id „vlastny-<id>" a falošný rebrík - do postupov sa nerátajú. */
const val PREFIX_VLASTNY = "vlastny-"
const val REBRIK_VLASTNE = "vlastne"

/** Značka odľahčeného tréningu v poznámke - jeho dávky sa neberú ako východisko ďalších. */
private const val POZNAMKA_DELOAD = "deload"

/** Rebrík nácviku panvového dna (katalóg v3, obsah z rešerše 19.10.2026). */
const val REBRIK_PANVOVE_DNO = "panvove-dno"

/** Zmena stupňa v rebríku po tréningu. */
data class Postup(val ucastnikId: Long, val rebrikId: String, val uroven: Int)
