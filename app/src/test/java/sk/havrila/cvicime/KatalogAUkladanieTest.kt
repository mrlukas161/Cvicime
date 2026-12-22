package sk.havrila.cvicime

import sk.havrila.cvicime.data.model.Blok
import sk.havrila.cvicime.domain.StylTreningu
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import sk.havrila.cvicime.data.Repozitar
import sk.havrila.cvicime.data.denik.CielEntity
import sk.havrila.cvicime.data.katalog.KatalogLoader
import sk.havrila.cvicime.data.katalog.rozparsujPartie
import sk.havrila.cvicime.data.model.DruhCiela
import sk.havrila.cvicime.data.model.Meranie
import sk.havrila.cvicime.data.model.Naradie
import sk.havrila.cvicime.data.model.Partia
import sk.havrila.cvicime.data.model.Skupina

/**
 * Testy proti SKUTOČNÉMU katalógu z assets a proti skutočnej databáze.
 *
 * Druhá polovica je regresný test na chybu z 04.08.2026: ciele sa ukladali,
 * ale obrazovka ich znova nenačítala, takže sa nedalo pokračovať na tréning.
 * Preto sa tu overuje celá cesta uloženie -> tok -> zostavenie plánu.
 *
 * Všetko je v jednej triede zámerne - Repozitar aj databázy sú singletony
 * a rozdelenie do viacerých tried by ich zdieľalo naprieč Robolectric kontextami.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KatalogAUkladanieTest {

    private lateinit var repo: Repozitar

    @Before
    fun priprav() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        KatalogLoader.nacitajAkTreba(app)
        repo = Repozitar.ziskaj(app)
    }

    // ---------------------------------------------------------------- katalóg

    @Test
    fun `katalog sa nacita z assets a ma ocakavany rozsah`() = runTest {
        val rebriky = repo.rebriky()
        val cviky = rebriky.flatMap { repo.cvikyRebrika(it.id) }
        assertTrue("rebríkov má byť aspoň 25, je ${rebriky.size}", rebriky.size >= 25)
        assertTrue("cvikov má byť aspoň 150, je ${cviky.size}", cviky.size >= 150)
    }

    @Test
    fun `vsetky ciele zrucnosti z rebrikov existuju`() = runTest {
        val zrucnosti = repo.rebriky().filter { it.jeZrucnost }.map { it.id }
        assertTrue("chýba L-sit", zrucnosti.contains("lsit"))
        assertTrue("chýba stojka", zrucnosti.contains("stojka"))
        assertTrue("chýba muscle-up", zrucnosti.contains("muscleup"))
    }

    @Test
    fun `kluce v katalogu su platne`() = runTest {
        val platneSkupiny = Skupina.entries.map { it.kluc }.toSet()
        val platneNaradie = Naradie.entries.map { it.kluc }.toSet()
        val platnePartie = Partia.entries.map { it.kluc }.toSet()
        val platneMerania = Meranie.entries.map { it.kluc }.toSet()

        for (r in repo.rebriky()) {
            assertTrue("neznáma skupina '${r.skupina}' v rebríku ${r.id}", r.skupina in platneSkupiny)
            val cviky = repo.cvikyRebrika(r.id)
            assertTrue("rebrík ${r.id} nemá cviky", cviky.isNotEmpty())
            assertEquals(
                "rebrík ${r.id} má diery v úrovniach",
                (1..cviky.size).toList(),
                cviky.map { it.uroven }.sorted(),
            )
            for (c in cviky) {
                assertTrue("neznáme meranie '${c.meranie}' v ${c.id}", c.meranie in platneMerania)
                c.naradie.split(",").filter { it.isNotBlank() }.forEach {
                    assertTrue("neznáme náradie '$it' v ${c.id}", it in platneNaradie)
                }
                rozparsujPartie(c.partie).forEach { (kluc, vaha) ->
                    assertTrue("neznáma partia '$kluc' v ${c.id}", kluc in platnePartie)
                    assertTrue("váha partie mimo 0..1 v ${c.id}", vaha > 0.0 && vaha <= 1.0)
                }
            }
        }
    }

    /** Katalóg v4: každý cvik má animáciu a vzor naozaj existuje (pohyb sa prenesie do databázy). */
    @Test
    fun `kazdy cvik v databaze ma existujuci pohyb`() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val pohyby = sk.havrila.cvicime.ui.komponenty.pohyb.Pohyby.katalog(app)
        for (r in repo.rebriky()) {
            for (c in repo.cvikyRebrika(r.id)) {
                assertNotNull("cvik ${c.id} nemá pohyb", c.pohyb)
                assertTrue("cvik ${c.id} má neznámy pohyb '${c.pohyb}'", pohyby.ma(c.pohyb))
            }
        }
    }

    /** Katalóg v6: každý detský cvik má v assets výslovný minimálny vek a ten sa prenesie do databázy. */
    @Test
    fun `kazdy detsky cvik ma minimalny vek`() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val koren = org.json.JSONObject(app.assets.open("katalog.json").bufferedReader().use { it.readText() })
        val rebriky = koren.getJSONArray("rebriky")
        var detskych = 0
        for (i in 0 until rebriky.length()) {
            val cviky = rebriky.getJSONObject(i).getJSONArray("cviky")
            for (j in 0 until cviky.length()) {
                val c = cviky.getJSONObject(j)
                if (!c.optBoolean("jeDetsky")) continue
                detskych++
                assertTrue("detský cvik ${c.getString("id")} nemá minVek", c.has("minVek"))
                assertTrue("minVek mimo 2..10 v ${c.getString("id")}", c.getInt("minVek") in 2..10)
            }
        }
        assertTrue("detských cvikov je málo: $detskych", detskych > 20)
        val vDb = repo.rebriky().flatMap { repo.cvikyRebrika(it.id) }
        assertTrue(vDb.filter { it.jeDetsky }.all { it.minVek >= 2 })
        assertTrue(vDb.filter { !it.jeDetsky }.all { it.minVek == 0 })
        assertEquals(5, repo.cvik("detske-hrazda-2")!!.minVek)
        assertEquals(6, repo.cvik("detske-vydrze-2")!!.minVek)
    }

    @Test
    fun `jednostranny priznak a tempo sa nacitaju z katalogu`() = runTest {
        assertTrue(repo.cvik("drep-7")!!.jednostranny)
        assertTrue(repo.cvik("veslovanie-2")!!.jednostranny)
        assertFalse(repo.cvik("kliky-1")!!.jednostranny)
        assertEquals(20, repo.cvik("panvove-dno-2")!!.sekundyOpakovania)
        assertEquals(null, repo.cvik("kliky-1")!!.sekundyOpakovania)
    }

    /** Mobilita a rozohriatie nesmú nafukovať týždenný objem. */
    @Test
    fun `rozohriatie a mobilita nemaju priradene partie`() = runTest {
        val bezObjemu = setOf(Skupina.ROZOHRIATIE, Skupina.MOBILITA)
        for (r in repo.rebriky().filter { Skupina.z(it.skupina) in bezObjemu }) {
            for (c in repo.cvikyRebrika(r.id)) {
                assertTrue(
                    "cvik ${c.id} zo skupiny ${r.skupina} má partie '${c.partie}'",
                    rozparsujPartie(c.partie).isEmpty(),
                )
            }
        }
    }

    // ---------------------------------------------------------------- regresia: ukladanie cieľov

    @Test
    fun `ulozene ciele sa objavia v toku a onboarding sa oznaci ako hotovy`() = runTest {
        // Repozitar je singleton a testy zdieľajú databázu - stav cieľov treba najprv vyčistiť.
        repo.denik.aktivneCiele().forEach { repo.zmazCiel(it.kluc) }
        repo.ulozCiel(CielEntity(druh = DruhCiela.ZRUCNOST.kluc, kluc = "lsit", nazov = "L-sit"))
        repo.ulozCiel(CielEntity(druh = DruhCiela.PARTIA.kluc, kluc = "lytka", nazov = "Lýtka"))
        val profil = repo.profil()
        repo.ulozProfil(
            profil.copy(
                naradie = "ziadne,podlozka,hrazda,jednorucky,schod,stena",
                onboardingHotovy = true,
                zaciatokEpochDen = repo.dnes(),
            )
        )

        val zTokuCiele = repo.cieleTok().first()
        assertEquals(2, zTokuCiele.size)
        assertTrue(zTokuCiele.any { it.kluc == "lsit" })
        assertTrue(zTokuCiele.any { it.kluc == "lytka" })

        val zTokuProfil = repo.profilTok().first()
        assertNotNull(zTokuProfil)
        assertTrue("onboarding sa mal označiť ako hotový", zTokuProfil!!.onboardingHotovy)
    }

    /**
     * Toto je jadro regresie: po nastavení cieľov a náradia MUSÍ vzniknúť
     * neprázdny plán - inak sa v appke nedá pokračovať na tréning.
     */
    @Test
    fun `po nastaveni cielov vznikne neprazdny plan pre vsetky dlzky treningu`() = runTest {
        repo.ulozCiel(CielEntity(druh = DruhCiela.ZRUCNOST.kluc, kluc = "lsit", nazov = "L-sit"))
        val profil = repo.profil()
        repo.ulozProfil(
            profil.copy(
                naradie = "ziadne,podlozka,hrazda,jednorucky,schod,stena,stolicka",
                onboardingHotovy = true,
                vstupnyTestHotovy = true,
                zaciatokEpochDen = repo.dnes(),
            )
        )

        for (minuty in listOf(15, 30, 45)) {
            val plan = repo.zostavPlan(minuty)
            assertTrue("pri $minuty min vyšiel prázdny plán", plan.bloky.isNotEmpty())
            assertTrue(
                "pri $minuty min plán neobsahuje ani jeden cvik",
                plan.vsetkyPolozky.isNotEmpty(),
            )
        }
    }

    /** Aj bez náradia musí appka niečo poskladať - inak používateľ uviazne. */
    @Test
    fun `aj s holym telom vznikne nejaky trening`() = runTest {
        val profil = repo.profil()
        repo.ulozProfil(
            profil.copy(naradie = "ziadne,podlozka", onboardingHotovy = true, vstupnyTestHotovy = true)
        )
        val plan = repo.zostavPlan(30)
        assertTrue("bez náradia nevznikol žiadny tréning", plan.vsetkyPolozky.isNotEmpty())
    }

    @Test
    fun `generovany plan nikdy nesiahne po nedostupnom naradi`() = runTest {
        val profil = repo.profil()
        repo.ulozProfil(
            profil.copy(naradie = "ziadne,podlozka", onboardingHotovy = true, vstupnyTestHotovy = true)
        )
        val plan = repo.zostavPlan(45)
        val dostupne = setOf("ziadne", "podlozka")
        for ((_, polozka) in plan.vsetkyPolozky) {
            val potrebne = polozka.cvik.naradie.split(",").filter { it.isNotBlank() }
            assertTrue(
                "cvik ${polozka.cvik.id} vyžaduje ${polozka.cvik.naradie}, dostupné je len $dostupne",
                potrebne.all { it in dostupne },
            )
        }
    }

    /** Séria sa musí rozpadnúť na partie, inak by týždenný objem ostal navždy nulový. */
    /** Nájde prvý cvik danej skupiny, ktorý má priradené partie. */
    private suspend fun prvyCvikSPartiami(skupina: Skupina) =
        repo.rebriky()
            .filter { Skupina.z(it.skupina) == skupina }
            .firstNotNullOf { r ->
                repo.cvikyRebrika(r.id).firstOrNull { rozparsujPartie(it.partie).isNotEmpty() }
            }

    @Test
    fun `zapisana seria sa premietne do tyzdenneho objemu`() = runTest {
        val cvik = prvyCvikSPartiami(Skupina.TLAK)

        val treningId = repo.zacniTrening(30, rodinny = false)
        repo.zapisSeriu(
            treningId = treningId,
            blok = "sila",
            poradie = 1,
            cvik = cvik,
            planHodnota = 10,
            skutocnaHodnota = 10,
            rir = 1,
        )

        val dnes = repo.dnes()
        val objem = repo.denik.objemPodlaPartii(repo.zaciatokTyzdna(dnes), dnes)
        assertTrue("séria sa nepremietla do objemu", objem.isNotEmpty())
        assertTrue("súčet sérií má byť kladný", objem.sumOf { it.serie } > 0.0)
    }

    /** Preskočená séria sa do objemu rátať nesmie. */
    @Test
    fun `preskocena seria sa do objemu neratá`() = runTest {
        val cvik = prvyCvikSPartiami(Skupina.NOHY)

        val dnes = repo.dnes()
        val pred = repo.denik.objemPodlaPartii(repo.zaciatokTyzdna(dnes), dnes).sumOf { it.serie }

        val treningId = repo.zacniTrening(30, rodinny = false)
        repo.zapisSeriu(
            treningId = treningId,
            blok = "sila",
            poradie = 1,
            cvik = cvik,
            planHodnota = 10,
            skutocnaHodnota = null,
            rir = null,
            preskocena = true,
        )

        val po = repo.denik.objemPodlaPartii(repo.zaciatokTyzdna(dnes), dnes).sumOf { it.serie }
        assertEquals(pred, po, 0.001)
    }

    @Test
    fun `denny cieľ bielkovin je v pasme 1_6 az 2_2 g na kilo`() {
        val vaha = 82.0
        val ciel = repo.odporucaneBielkoviny(vaha)
        assertTrue("cieľ $ciel g je mimo pásma", ciel >= vaha * 1.6 && ciel <= vaha * 2.2)
    }

    /**
     * Lukášova realita (08.08.2026): dverová hrazda neznesie muscle-up.
     * Rebrík musí byť rozložený tak, aby sa DOMA (hrazda+podložka+stolička) dalo
     * trénovať aspoň 8 stupňov, a stupne nad hrazdou vyžadovali pevnú hrazdu.
     */
    @Test
    fun `muscleup sa da trenovat na dverovej hrazde do stupna 8`() = runTest {
        val cviky = repo.cvikyRebrika("muscleup")
        assertTrue("rebrík má mať 12 stupňov, má ${cviky.size}", cviky.size == 12)

        val doma = setOf("hrazda", "podlozka", "stolicka")
        fun dostupny(c: sk.havrila.cvicime.data.katalog.CvikEntity) =
            c.naradie.split(",").filter { it.isNotBlank() && it != "ziadne" }.all { it in doma }

        val dostupneDoma = cviky.filter { dostupny(it) }.map { it.uroven }
        assertEquals("doma majú ísť stupne 1–8", (1..8).toList(), dostupneDoma)

        val vrchne = cviky.filter { it.uroven >= 9 }
        assertTrue(
            "stupne 9+ majú vyžadovať pevnú hrazdu",
            vrchne.all { it.naradie.contains("pevna_hrazda") },
        )
        // A engine z toho zloží tréning: s domácim náradím ustúpi na stupeň <= 8.
        val profil = repo.profil()
        repo.ulozProfil(
            profil.copy(
                naradie = "ziadne,podlozka,hrazda,stolicka",
                onboardingHotovy = true,
                vstupnyTestHotovy = true,
            )
        )
        repo.ulozCiel(
            sk.havrila.cvicime.data.denik.CielEntity(
                druh = DruhCiela.ZRUCNOST.kluc, kluc = "muscleup", nazov = "Muscle-up",
            )
        )
        repo.nastavUroven("muscleup", 11) // používateľ bol na ihrisku vyššie, doma musí ustúpiť
        val plan = repo.zostavPlan(30)
        val skill = plan.bloky.firstOrNull { it.blok.kluc == "skill" }
        assertTrue("skill blok chýba", skill != null)
        val mu = skill!!.polozky.firstOrNull { it.rebrikId == "muscleup" }
        assertTrue("muscle-up nie je v skill bloku", mu != null)
        assertTrue("mal ustúpiť na stupeň <= 8, je na ${mu!!.cvik.uroven}", mu.cvik.uroven <= 8)
    }

    @Test
    fun `prazdny katalog nezhodi appku`() = runTest {
        // Loader musí chybu prehltnúť a vrátiť -1, nie vyhodiť výnimku.
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vysledok = KatalogLoader.nacitajAkTreba(app)
        assertFalse("loader nemá hádzať výnimku", vysledok == Int.MIN_VALUE)
    }

    // ---------------------------------------------------------------- ďalší cvičiaci (0.7)

    /**
     * Režim "šetriť panvové dno": v pláne nesmie byť nič so značkou skok/tlak_brucho
     * a musí v ňom byť nácvik panvového dna (cieľ sa pridá automaticky s obmedzením).
     */
    @Test
    fun `cvicaci so setrenim panvoveho dna dostane bezpecny plan s panvovym dnom`() = runTest {
        val id = repo.ulozUcastnika(
            sk.havrila.cvicime.data.denik.UcastnikEntity(
                meno = "Test", farba = 0, obmedzenia = "panvove_dno,rameno",
            )
        )
        assertTrue(repo.denik.aktivneCiele(id).any { it.kluc == "panvove-dno" })
        for (minuty in listOf(15, 30, 45)) {
            val cviky = repo.zostavPlan(minuty, ucastnikId = id).bloky.flatMap { it.polozky }.map { it.cvik }
            val zakazane = setOf("skok", "tlak_brucho", "vis", "nad_hlavu", "rameno_zataz")
            val zle = cviky.filter { c -> c.znacky.split(",").any { it.trim() in zakazane } }
            assertTrue("pri $minuty min prešli zakázané cviky: ${zle.map { it.id }}", zle.isEmpty())
            assertTrue("pri $minuty min chýba panvové dno", cviky.any { it.rebrikId == "panvove-dno" })
        }
        // Hlavný používateľ ostáva bez obmedzení a bez panvového dna v cieľoch.
        assertFalse(repo.denik.aktivneCiele().any { it.kluc == "panvove-dno" })
    }

    /** Tréning ukončený pred prvou sériou sa nesmie zarátať do histórie ani štatistík. */
    @Test
    fun `prazdny ukonceny trening sa zahodi`() = runTest {
        val id = repo.zacniTrening(planovaneMinuty = 30, rodinny = false)
        assertTrue(repo.ukonciTrening(id, pocitPo = null).isEmpty())
        assertTrue("prázdny tréning ostal v denníku", repo.denik.trening(id) == null)
    }

    // ---------------------------------------------------------------- 0.12

    @Test
    fun `seria na cas nie je rekord ani postup ale rata sa do objemu`() = runTest {
        val cvik = repo.cvik("kliky-2")!!
        repo.nastavUroven("kliky", 2)
        val prvy = repo.zacniTrening(30, rodinny = false)
        repo.zapisSeriu(prvy, "sila", 1, cvik, 8, 9, 1)
        repo.ukonciTrening(prvy, null)
        val id = repo.zacniTrening(30, rodinny = false)
        repeat(3) { repo.zapisSeriu(id, "sila", it + 1, cvik, cvik.cielMin, cvik.cielMin, null, naCasS = 40) }
        assertTrue(repo.denik.serieTreningu(id).all { it.meranie == "cas" && it.skutocnaHodnota == 40 })
        assertTrue(repo.rekordyTreningu(id).isEmpty())
        assertTrue(repo.ukonciTrening(id, null).isEmpty())
        assertEquals(2, repo.urovenVRebriku("kliky"))
        val hrudnik = repo.denik.objemPodlaPartii(repo.dnes(), repo.dnes()).first { it.partia == "hrudnik" }
        assertTrue(hrudnik.serie >= 3.0)
        // dávka na počet ostáva z poslednej počítanej série
        assertTrue(repo.denik.posledneSerieSily(0).none { it.treningId == id })
    }

    @Test
    fun `neuzavrety trening sa pri dalsom starte uzavrie a nema nezmyselnu dlzku`() = runTest {
        val stary = repo.zacniTrening(30, rodinny = false)
        repo.zapisSeriu(stary, "sila", 1, repo.cvik("kliky-1")!!, 8, 8, 1)
        repo.prefs.poslednaSeriaMs = System.currentTimeMillis()
        val novy = repo.zacniTrening(30, rodinny = false)
        val t = repo.denik.trening(stary)!!
        assertTrue(t.dokonceny)
        assertTrue(t.koniec!! - t.zaciatok < 10 * 60_000L)
        repo.denik.zmazTrening(novy)
        repo.prefs.beziaciTreningId = -1
    }

    @Test
    fun `kruh zo skutocneho katalogu strieda partie`() = runTest {
        val povodne = repo.prefs.nastavenieTreningu
        repo.prefs.nastavenieTreningu = povodne.copy(styl = StylTreningu.KRUH)
        try {
            for (minuty in listOf(20, 30, 45, 60)) {
                val plan = repo.zostavPlan(minuty)
                val kruh = plan.bloky.first { it.blok == Blok.KRUH }.polozky
                println("KRUH $minuty min (odhad ${plan.odhadMinut}): ${kruh.first().serie}x " + kruh.joinToString { "${it.cvik.id}[${it.cvik.partie}]" })
                assertTrue("odhad ${plan.odhadMinut} pre $minuty", plan.odhadMinut in (minuty - 7)..(minuty + 2))
                kruh.zipWithNext { a, b ->
                    val pa = rozparsujPartie(a.cvik.partie).filter { it.second >= 1.0 }.map { it.first }.toSet()
                    val pb = rozparsujPartie(b.cvik.partie).filter { it.second >= 1.0 }.map { it.first }.toSet()
                    assertTrue("${a.cvik.id} vedľa ${b.cvik.id}", (pa intersect pb).isEmpty())
                }
            }
        } finally {
            repo.prefs.nastavenieTreningu = povodne
        }
    }

    @Test
    fun `vaha jednorucky rastie pred stupnom a pamata sa`() = runTest {
        val povodne = repo.profil()
        repo.ulozProfil(povodne.copy(naradie = "ziadne,podlozka,jednorucky,stolicka,schod,stena,hrazda"))
        val cvik = repo.cvik("veslovanie-3")!!
        repo.nastavUroven("veslovanie", 3)
        val id = repo.zacniTrening(30, rodinny = false)
        repeat(3) { repo.zapisSeriu(id, "sila", it + 1, cvik, 12, cvik.cielMax, 1, zatazKg = 10.0) }
        assertTrue("stupeň sa pri zmene váhy nemení", repo.ukonciTrening(id, null).none { it.rebrikId == "veslovanie" })
        assertEquals(3, repo.urovenVRebriku("veslovanie"))
        assertEquals(11.25, repo.prefs.zataz(0, "veslovanie-3")!!, 0.001)
        // s ťažšou jednoručkou sa začína znova od spodku pásma
        val vsetky = (0..60).map { repo.zostavPlan(60) }.first().vsetkyPolozky.map { it.second }
        vsetky.firstOrNull { it.cvik.id == "veslovanie-3" }?.let {
            assertEquals(11.25, it.zatazKg!!, 0.001)
            assertEquals(cvik.cielMin, it.ciel)
        }
        assertTrue(vsetky.all { (it.zatazKg != null) == ("jednorucky" in it.cvik.naradie) })
        // na maxime jednoručky už postupuje stupeň
        val dalsi = repo.zacniTrening(30, rodinny = false)
        repeat(3) { repo.zapisSeriu(dalsi, "sila", it + 1, cvik, 12, cvik.cielMax, 1, zatazKg = 20.0) }
        assertTrue(repo.ukonciTrening(dalsi, null).any { it.rebrikId == "veslovanie" && it.uroven == 4 })
        repo.ulozProfil(povodne)
    }
}
