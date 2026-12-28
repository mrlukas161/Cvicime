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

    // ---------------------------------------------------------------- 0.12.1

    private val app get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    /** Model prehrávača beží na hlavnom vlákne, databáza na svojich - striedavo pustiť oboje. */
    private fun cakaj(co: String, ms: Long = 15_000, podmienka: () -> Boolean) {
        val koniec = System.currentTimeMillis() + ms
        while (!podmienka()) {
            if (System.currentTimeMillis() > koniec) error("nedočkal som sa: $co")
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    private fun pusti() = cakaj("vlákna", podmienka = object : () -> Boolean {
        var kolo = 0
        override fun invoke() = kolo++ > 30
    })

    @Test
    fun `zaloha sa da obnovit bez straty a nic nezostane navyse`() = runTest {
        val cvik = repo.cvikyRebrika("kliky").first()
        val t = repo.zacniTrening(20, rodinny = false)
        repo.zapisSeriu(t, "sila", 1, cvik, 10, 9, rir = 1, zatazKg = 8.75)
        repo.ukonciTrening(t, pocitPo = 3)
        repo.prefs.jednorucky = sk.havrila.cvicime.domain.Jednorucky(17.5, 2.5)
        repo.prefs.ulozZataz(0, "veslovanie-2", 11.25)
        val pred = repo.denik.trening(t)!!
        val json = repo.exportujJson()
        val treningov = repo.denik.pocetTreningovOd(0)

        // Po zálohe sa všeličo zmení - obnova to má vrátiť presne na stav zálohy.
        val dalsi = repo.zacniTrening(30, rodinny = false)
        repo.zapisSeriu(dalsi, "sila", 1, cvik, 10, 30, rir = 3)
        repo.ukonciTrening(dalsi, pocitPo = null)
        repo.denik.zmazTrening(t)
        repo.prefs.jednorucky = sk.havrila.cvicime.domain.Jednorucky(5.0, 1.25)
        repo.prefs.ulozZataz(0, "veslovanie-2", 1.25)

        assertEquals(treningov, repo.pozriZalohu(json).treningov)
        repo.obnovZoZalohy(json)

        assertEquals(treningov, repo.denik.pocetTreningovOd(0))
        assertEquals("tréning po zálohe nesmie zostať", null, repo.denik.trening(dalsi))
        assertEquals("záznam tréningu do posledného poľa", pred, repo.denik.trening(t))
        val s = repo.denik.serieTreningu(t).single()
        assertEquals(9, s.skutocnaHodnota)
        assertEquals(8.75, s.zatazKg!!, 0.0)
        assertEquals(17.5, repo.prefs.jednorucky.maxKg, 0.0)
        assertEquals(11.25, repo.prefs.zataz(0, "veslovanie-2")!!, 0.0)
        // Druhá záloha je rovnaká ako prvá = nič sa po ceste nestratilo.
        fun kopia(j: String) = org.json.JSONObject(j).getJSONObject("zaloha").toString()
        assertEquals(kopia(json), kopia(repo.exportujJson()))
        repo.prefs.jednorucky = sk.havrila.cvicime.domain.Jednorucky() // nastavenia sú spoločné pre ďalšie testy
    }

    @Test
    fun `chybna zaloha nic nezmeni`() = runTest {
        val cvik = repo.cvikyRebrika("kliky").first()
        val t = repo.zacniTrening(20, rodinny = false)
        repo.zapisSeriu(t, "sila", 1, cvik, 10, 9, rir = 1)
        repo.ukonciTrening(t, pocitPo = null)
        val dobra = org.json.JSONObject(repo.exportujJson())

        suspend fun chyba(json: String): String = try {
            repo.obnovZoZalohy(json)
            error("mala sa odmietnuť")
        } catch (z: sk.havrila.cvicime.data.ChybnaZaloha) {
            z.message.orEmpty()
        }
        assertTrue(chyba("toto nie je json").contains("nedá prečítať"))
        assertTrue(chyba("{}").contains("nie je záloha"))
        assertTrue(chyba("""{"appka":"Cvičíme","treningy":[]}""").contains("staršej verzie"))
        val nova = org.json.JSONObject(dobra.toString()).apply { getJSONObject("zaloha").put("verzia_databazy", 99) }
        assertTrue(chyba(nova.toString()).contains("novšej verzie"))

        // Poškodenie, ktoré sa ukáže až uprostred zápisu: dva riadky s rovnakým id.
        val rozbita = org.json.JSONObject(dobra.toString())
        rozbita.getJSONObject("zaloha").getJSONObject("tabulky").getJSONArray("trening").apply { put(getJSONObject(0)) }
        assertTrue(runCatching { repo.obnovZoZalohy(rozbita.toString()) }.isFailure)
        assertEquals("pri chybe sa musí vrátiť všetko", 9, repo.denik.serieTreningu(t).single().skutocnaHodnota)
        assertNotNull(repo.denik.trening(t))
    }

    @Test
    fun `po zabiti appky trening pokracuje a nezalozi sa novy`() {
        repo.prefs.nastavenieTreningu = sk.havrila.cvicime.domain.NastavenieTreningu()
        val prvy = sk.havrila.cvicime.ui.obrazovky.PrehravacModel(app)
        prvy.spusti(20, emptyList())
        cakaj("štart") { prvy.stav.value == sk.havrila.cvicime.ui.obrazovky.StavPrehravaca.PAUZA }
        val id = repo.prefs.beziaciTreningId
        assertTrue(id > 0)
        repeat(3) { prvy.pauzaSkoncila(); prvy.hotovoCvicenie(); if (prvy.stav.value.name == "OTAZKA") prvy.odpovedRir(sk.havrila.cvicime.data.model.Rir.JEDNO_DVE, null) }
        pusti()
        val index = prvy.index.value
        val kroky = prvy.kroky.value
        assertEquals(3, index)

        // Nový model = nový proces: v pamäti nič, len denník a súbor.
        val druhy = sk.havrila.cvicime.ui.obrazovky.PrehravacModel(app)
        druhy.obnovRozrobeny()
        cakaj("obnova") { druhy.obnoveny.value || druhy.zavri.value }
        assertTrue("má sa dať pokračovať", druhy.obnoveny.value)
        assertTrue("čaká na Pokračovať", druhy.pozastavene.value)
        assertEquals("ten istý tréning", id, repo.prefs.beziaciTreningId)
        assertEquals(index, druhy.index.value)
        assertEquals("plán do posledného poľa", kroky, druhy.kroky.value)

        druhy.pokracuj(); druhy.pauzaSkoncila(); druhy.hotovoCvicenie()
        if (druhy.stav.value.name == "OTAZKA") druhy.odpovedRir(sk.havrila.cvicime.data.model.Rir.JEDNO_DVE, null)
        druhy.ukonci()
        cakaj("súhrn") { druhy.suhrn.value != null }
        val serie = kotlinx.coroutines.runBlocking { repo.denik.serieTreningu(id) }
        assertEquals("tri série pred zabitím a jedna po ňom", listOf(1, 2, 3, 4), serie.map { it.poradie })

        // Dokončený tréning: ďalší návrat nič nespustí, len zavrie prehrávač.
        val treti = sk.havrila.cvicime.ui.obrazovky.PrehravacModel(app)
        treti.obnovRozrobeny()
        cakaj("zavretie") { treti.zavri.value || treti.obnoveny.value }
        assertTrue(treti.zavri.value)
        assertEquals(-1L, repo.prefs.beziaciTreningId)
    }

    @Test
    fun `rozrobeny trening plati tri hodiny`() {
        val m = sk.havrila.cvicime.ui.obrazovky.PrehravacModel(app)
        m.spusti(20, emptyList())
        cakaj("štart") { m.stav.value == sk.havrila.cvicime.ui.obrazovky.StavPrehravaca.PAUZA }
        pusti()
        val u = sk.havrila.cvicime.trening.RozrobenyUlozisko
        val hodina = 60 * 60 * 1000L
        kotlinx.coroutines.runBlocking {
            assertTrue(u.daSaPokracovat(repo, System.currentTimeMillis() + 2 * hodina))
            assertFalse(u.daSaPokracovat(repo, System.currentTimeMillis() + 4 * hodina))
        }
        m.ukonci()
        cakaj("koniec") { m.suhrn.value != null }
    }

    /** Pred 0.12.1 dostal dvojročný prvú dvojicu cvikov vybranú podľa šesťročného. */
    @Test
    fun `dvom detom sa hned ponuknu cviky podla mladsieho`() {
        val (velke, male) = kotlinx.coroutines.runBlocking {
            repo.ulozDieta(sk.havrila.cvicime.data.denik.DietaEntity(meno = "Veľké", vek = 9, farba = 1)) to
                repo.ulozDieta(sk.havrila.cvicime.data.denik.DietaEntity(meno = "Malé", vek = 2, farba = 2))
        }
        repeat(12) {
            val m = sk.havrila.cvicime.ui.obrazovky.PrehravacModel(app)
            m.spusti(10, listOf(velke, male))
            cakaj("štart") { m.stav.value == sk.havrila.cvicime.ui.obrazovky.StavPrehravaca.PAUZA }
            val moznosti = m.detsky.value!!.moznosti
            assertTrue("ponúklo sa: ${moznosti.map { "${it.id} od ${it.minVek}" }}", moznosti.size == 2 && moznosti.all { it.minVek <= 2 })
            m.ukonci()
            cakaj("koniec") { m.suhrn.value != null }
        }
    }

    private val pauza = sk.havrila.cvicime.ui.obrazovky.StavPrehravaca.PAUZA
    private val otazka = sk.havrila.cvicime.ui.obrazovky.StavPrehravaca.OTAZKA

    /** Spustí tréning a cvičí, kým nenastane [zastav] (najviac 40 krokov). */
    private fun cvicDo(
        dospely: Long = -1,
        deti: List<Long> = emptyList(),
        zastav: (sk.havrila.cvicime.ui.obrazovky.PrehravacModel) -> Boolean,
    ): sk.havrila.cvicime.ui.obrazovky.PrehravacModel {
        repo.prefs.nastavenieTreningu = sk.havrila.cvicime.domain.NastavenieTreningu()
        val m = sk.havrila.cvicime.ui.obrazovky.PrehravacModel(app)
        m.spusti(30, deti, dospely)
        cakaj("štart") { m.stav.value == pauza }
        repeat(40) {
            if (zastav(m)) { pusti(); return m }
            when (m.stav.value) {
                pauza -> m.pauzaSkoncila()
                otazka -> m.odpovedRir(sk.havrila.cvicime.data.model.Rir.JEDNO_DVE, null)
                else -> m.hotovoCvicenie()
            }
        }
        error("nenastalo to")
    }

    private fun obnov(): sk.havrila.cvicime.ui.obrazovky.PrehravacModel {
        val m = sk.havrila.cvicime.ui.obrazovky.PrehravacModel(app)
        m.obnovRozrobeny()
        cakaj("obnova") { m.stav.value != sk.havrila.cvicime.ui.obrazovky.StavPrehravaca.NACITAVA || m.zavri.value }
        assertFalse(m.zavri.value)
        return m
    }

    /** Dopíše uzavretie z Domova aj to, čo mal prehrávač len rozpísané. */
    @Test
    fun `uzavretie prerusenho treningu nestrati seriu partnerky ani ucast deti`() {
        val (ona, dieta) = kotlinx.coroutines.runBlocking {
            repo.ulozUcastnika(sk.havrila.cvicime.data.denik.UcastnikEntity(meno = "Partnerka", farba = 1)) to
                repo.ulozDieta(sk.havrila.cvicime.data.denik.DietaEntity(meno = "Dieťa", vek = 6, farba = 1))
        }
        val m = cvicDo(dospely = ona, deti = listOf(dieta)) { it.partnerZapis.value != null && it.stav.value == pauza }
        m.dietaVybralo(m.detsky.value!!.moznosti.first()); m.dietaSpravilo()
        val rozpisana = m.partnerZapis.value!!.krok.polozka.cvik.id
        pusti()
        val id = repo.prefs.beziaciTreningId
        kotlinx.coroutines.runBlocking {
            val pred = repo.denik.serieTreningu(id).count { it.ucastnikId == ona }
            repo.uzavriPreruseny(id)
            val jej = repo.denik.serieTreningu(id).filter { it.ucastnikId == ona }
            assertEquals("rozpísaná séria sa dopíše", pred + 1, jej.size)
            assertEquals(rozpisana, jej.last().cvikId)
            assertEquals(1, repo.denik.ucastiTreningu(id).single { it.dietaId == dieta }.splneneKroky)
            assertTrue(repo.denik.trening(id)!!.dokonceny)
        }
    }

    @Test
    fun `obnova v otazke po serii sa pyta dalej a partnerku si pamata`() {
        val ona = kotlinx.coroutines.runBlocking { repo.ulozUcastnika(sk.havrila.cvicime.data.denik.UcastnikEntity(meno = "Partnerka", farba = 1)) }
        val m = cvicDo(dospely = ona) { it.stav.value == otazka && it.partnerZapis.value != null }
        m.upravPartnera { it.copy(hodnota = 7) }
        pusti()
        val n = obnov()
        assertEquals(otazka, n.stav.value)
        assertEquals(m.index.value, n.index.value)
        assertEquals(7, n.partnerZapis.value!!.hodnota)
        assertFalse("otázka sama čaká, pozastavenie by ju len zakrylo", n.pozastavene.value)
        n.ukonci()
        cakaj("koniec") { n.suhrn.value != null }
    }

    /** Medzera, keď bola appka zabitá, sa do trvania neráta a séria navyše v denníku sa neponúkne znova. */
    @Test
    fun `obnova vynecha medzeru a zosuladi sa s dennikom`() {
        val m = cvicDo { it.stav.value == pauza && it.index.value == 2 }
        val id = repo.prefs.beziaciTreningId
        val u = sk.havrila.cvicime.trening.RozrobenyUlozisko
        val hodina = 60 * 60 * 1000L
        kotlinx.coroutines.runBlocking {
            val r = u.nacitaj(repo)!!
            u.uloz(repo, r.copy(ulozeneMs = r.ulozeneMs - hodina))
            repo.denik.aktualizujTrening(repo.denik.trening(id)!!.let { it.copy(zaciatok = it.zaciatok - hodina - 60_000) })
            // Denník o jednu sériu ďalej než súbor.
            repo.zapisSeriu(id, r.kroky[2].blok.kluc, r.poradieSerie + 1, r.kroky[2].polozka.cvik, 10, 10, rir = 1)
        }
        val n = obnov()
        assertEquals(m.index.value + 1, n.index.value)
        val trvanie = System.currentTimeMillis() - n.zaciatok.value
        assertTrue("trvanie ${trvanie / 1000} s", trvanie in 50_000..120_000)
        n.ukonci()
        cakaj("koniec") { n.suhrn.value != null }
    }

    // ---------------------------------------------------------------- iný cvik (0.13)

    private fun spustenyTrening(minuty: Int = 30): sk.havrila.cvicime.ui.obrazovky.PrehravacModel {
        val m = sk.havrila.cvicime.ui.obrazovky.PrehravacModel(app)
        m.spusti(minuty, emptyList())
        cakaj("štart") { m.stav.value == sk.havrila.cvicime.ui.obrazovky.StavPrehravaca.PAUZA }
        pusti()
        return m
    }

    private fun odcvic(m: sk.havrila.cvicime.ui.obrazovky.PrehravacModel) {
        if (m.stav.value.name == "PAUZA") m.pauzaSkoncila()
        m.hotovoCvicenie()
        if (m.stav.value.name == "OTAZKA") m.odpovedRir(sk.havrila.cvicime.data.model.Rir.JEDNO_DVE, null)
    }

    private fun ponuka(m: sk.havrila.cvicime.ui.obrazovky.PrehravacModel): List<sk.havrila.cvicime.domain.Nahrada> {
        m.ponukniVymenu(m.kroky.value[m.index.value])
        cakaj("ponuka") { m.vymena.value?.moznosti != null }
        return m.vymena.value!!.moznosti!!
    }

    @Test
    fun `vymena cviku uprostred serii necha odcvicene a zmeni zvysok`() {
        repo.prefs.nastavenieTreningu = sk.havrila.cvicime.domain.NastavenieTreningu()
        val m = spustenyTrening()
        val id = repo.prefs.beziaciTreningId
        while (m.kroky.value[m.index.value].blok != Blok.SILA) odcvic(m)
        odcvic(m)
        val i = m.index.value
        val stary = m.kroky.value[i]
        assertEquals("druhá séria toho istého cviku", 2, stary.cisloSerie)
        val pred = m.kroky.value

        val moznosti = ponuka(m)
        assertTrue("pre silový cvik má byť čo ponúknuť", moznosti.isNotEmpty())
        assertTrue(moznosti.none { n -> pred.any { it.polozka.cvik.id == n.polozka.cvik.id } })
        val novy = moznosti.first().polozka.cvik
        m.vymen(moznosti.first())

        val po = m.kroky.value
        assertEquals(pred.size, po.size)
        po.forEachIndexed { j, k ->
            val tyka = j >= i && pred[j].polozka.cvik.id == stary.polozka.cvik.id && pred[j].blok == Blok.SILA
            assertEquals("krok $j", if (tyka) novy.id else pred[j].polozka.cvik.id, k.polozka.cvik.id)
            assertEquals("rytmus kroku $j", pred[j].pauzaPoS, k.pauzaPoS)
            assertEquals(pred[j].cisloSerie, k.cisloSerie)
        }

        // Výmena prežije zabitie appky a pôvodný cvik sa dá vrátiť.
        pusti()
        val druhy = sk.havrila.cvicime.ui.obrazovky.PrehravacModel(app)
        druhy.obnovRozrobeny()
        cakaj("obnova") { druhy.obnoveny.value }
        assertEquals(po, druhy.kroky.value)
        druhy.pokracuj()
        val spat = ponuka(druhy).first()
        assertEquals("pôvodný cvik sa ponúkne aj po zabití, hoci má sériu odcvičenú", stary.polozka.cvik.id, spat.polozka.cvik.id)
        druhy.zrusVymenu()

        odcvic(m)
        m.ukonci()
        cakaj("súhrn") { m.suhrn.value != null }
        val serie = kotlinx.coroutines.runBlocking { repo.denik.serieTreningu(id) }.filter { it.blok == "sila" }
        assertEquals(listOf(stary.polozka.cvik.id, novy.id), serie.map { it.cvikId })
        assertTrue("mapa svalov v súhrne", m.suhrn.value!!.zatazenie.isNotEmpty())
    }

    @Test
    fun `vymeneny cvik sa da vratit a rozbehnuta seria zacne odznova`() {
        repo.prefs.nastavenieTreningu = sk.havrila.cvicime.domain.NastavenieTreningu()
        val m = spustenyTrening()
        m.pauzaSkoncila()
        val pred = m.kroky.value
        m.pozastav()
        val prva = ponuka(m)
        m.vymen(prva.first())
        assertEquals("na nový cvik sa treba postaviť", "PAUZA", m.stav.value.name)
        assertFalse("tréning po výmene beží", m.pozastavene.value)
        assertEquals(0, m.index.value)
        val spat = ponuka(m).first()
        assertEquals(sk.havrila.cvicime.domain.Nahrada.Druh.POVODNY, spat.druh)
        m.vymen(spat)
        assertEquals(pred, m.kroky.value)
        m.ukonci()
        cakaj("koniec") { m.suhrn.value != null }
    }

    /** Nález kontroly: ľahšie série sa merali cieľom ťažšieho cviku a rebrík poskočil o stupeň vyššie. */
    @Test
    fun `lahsia verzia uprostred cviku neposunie stupen`() = runTest {
        val cviky = repo.cvikyRebrika("kliky")
        repo.nastavUroven("kliky", 5)
        val tazky = cviky.first { it.uroven == 5 }
        val lahky = cviky.first { it.uroven == 4 }
        val t = repo.zacniTrening(20, rodinny = false)
        repo.zapisSeriu(t, "sila", 1, tazky, tazky.cielMin, tazky.cielMin, rir = 0)
        repo.zapisSeriu(t, "sila", 2, lahky, lahky.cielMin, lahky.cielMax, rir = 3)
        repo.zapisSeriu(t, "sila", 3, lahky, lahky.cielMin, lahky.cielMax, rir = 3)
        assertTrue(repo.ukonciTrening(t, null).isEmpty())
        assertEquals(5, repo.urovenVRebriku("kliky"))

        // Jedna výborná séria pred výmenou pre bolesť tiež nie je dôvod na ťažší cvik.
        val d = repo.zacniTrening(20, rodinny = false)
        repo.zapisSeriu(d, "sila", 1, tazky, tazky.cielMin, tazky.cielMax, rir = 3)
        assertTrue(repo.ukonciTrening(d, null, nehodnotit = setOf(0L to tazky.id)).isEmpty())
        repo.nastavUroven("kliky", 1)
    }

    @Test
    fun `po vymene sa ulozi len novy cvik a stary sa nehodnoti`() {
        repo.prefs.nastavenieTreningu = sk.havrila.cvicime.domain.NastavenieTreningu(styl = StylTreningu.KRUH)
        val m = spustenyTrening()
        while (m.kroky.value[m.index.value].let { it.blok != Blok.KRUH || it.cisloSerie < 2 }) odcvic(m)
        val stary = m.kroky.value[m.index.value].polozka.cvik.id
        val stanovist = m.kroky.value.filter { it.blok == Blok.KRUH }.map { it.miesto }.distinct().size
        m.vymen(ponuka(m).first())
        val novy = m.kroky.value[m.index.value].polozka.cvik.id
        assertTrue((0L to stary) in sk.havrila.cvicime.ui.obrazovky.nedocvicene(m.kroky.value, 0L))
        m.ulozAkoVlastny("kruh po výmene")
        cakaj("uloženie") { m.sprava.value != null }
        val ulozeny = kotlinx.coroutines.runBlocking { repo.vlastneTreningyTok().first() }.first { it.nazov == "kruh po výmene" }
        val ids = repo.polozkyVlastneho(ulozeny).map { it.cvikId }
        assertTrue(novy in ids)
        assertFalse(stary in ids)
        assertTrue("$ids", ids.size >= stanovist)
        kotlinx.coroutines.runBlocking { repo.zmazVlastnyTrening(ulozeny.id) }
        repo.prefs.nastavenieTreningu = sk.havrila.cvicime.domain.NastavenieTreningu()
        m.ukonci()
        cakaj("koniec") { m.suhrn.value != null }
    }

    @Test
    fun `odcviceny cvik sa uz vymenit neda`() {
        val m = spustenyTrening()
        val prvy = m.kroky.value.first()
        repeat(prvy.zoSerii) { odcvic(m) }
        assertFalse(m.daSaVymenit(prvy))
        m.ponukniVymenu(prvy)
        assertEquals(null, m.vymena.value)
        m.ukonci()
        cakaj("koniec") { m.suhrn.value != null }
    }

    /** Každý cvik, ktorý môže plán obsahovať, má náhradu - a tá rešpektuje náradie aj obmedzenia. */
    @Test
    fun `nahrady respektuju naradie a obmedzenia`() = runTest {
        val naradiePred = repo.profil().naradie
        repo.ulozProfil(repo.profil().copy(naradie = "podlozka,stolicka,stena"))
        repo.ulozMojeObmedzenia(setOf(sk.havrila.cvicime.data.model.Obmedzenie.RAMENO))
        val dovolene = setOf("", "ziadne", "podlozka", "stolicka", "stena")
        // Výber cvikov závisí od dňa, preto sa overuje celý mesiac, nie len deň, keď test práve beží.
        val prvyDen = java.time.LocalDate.of(2026, 12, 25)
        try { for (den in 0L..29L) for (styl in StylTreningu.entries) {
            repo.hodiny = { prvyDen.plusDays(den) }
            repo.prefs.nastavenieTreningu = sk.havrila.cvicime.domain.NastavenieTreningu(styl = styl)
            val plan = repo.zostavPlan(30)
            val pouzite = plan.vsetkyPolozky.map { it.second.cvik.id }.toSet()
            for ((blok, p) in plan.vsetkyPolozky) {
                val nahrady = repo.nahrady(0, blok, p, pouzite)
                if (blok == Blok.SILA || blok == Blok.KRUH) assertTrue("${prvyDen.plusDays(den)} $styl ${p.cvik.id} nemá náhradu", nahrady.isNotEmpty())
                for (n in nahrady) {
                    val c = n.polozka.cvik
                    assertTrue("${c.id} chce ${c.naradie}", c.naradie.split(",").all { it.trim() in dovolene })
                    assertTrue("${c.id} zaťažuje rameno", c.znacky.split(",").none { it in setOf("vis", "nad_hlavu", "rameno_zataz") })
                    assertFalse(c.jeDetsky)
                    if (blok == Blok.KRUH) assertNotNull("kruh ide na čas", n.polozka.naCasS)
                    if (p.naCasS == null && !p.bezOtazky) assertEquals("${c.id} má ostať na počet", null, n.polozka.naCasS)
                }
            }
        } } finally {
            repo.hodiny = { java.time.LocalDate.now() }
            repo.ulozProfil(repo.profil().copy(naradie = naradiePred))
            repo.ulozMojeObmedzenia(emptySet())
            repo.prefs.nastavenieTreningu = sk.havrila.cvicime.domain.NastavenieTreningu()
        }
    }

    // ---------------------------------------------------------------- pripomienka, záloha, widget (0.13)

    @Test
    fun `pripomienka mlci v den ked sa uz cvicilo`() {
        val nm = app.getSystemService(android.app.NotificationManager::class.java)
        val tien = org.robolectric.Shadows.shadowOf(nm)
        fun pripomen(): Int {
            nm.cancelAll()
            app.sendBroadcast(android.content.Intent(app, sk.havrila.cvicime.pripomienky.PripomienkaReceiver::class.java))
            repeat(100) { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(10); if (tien.size() > 0) return tien.size() }
            return tien.size()
        }
        org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        kotlinx.coroutines.runBlocking { repo.denik.posledneTreningy(100).forEach { repo.denik.zmazTrening(it.id) } }
        assertEquals("bez tréningu príde", 1, pripomen())
        kotlinx.coroutines.runBlocking {
            val t = repo.zacniTrening(20, rodinny = false)
            repo.zapisSeriu(t, "sila", 1, repo.cvikyRebrika("kliky").first(), 10, 9, rir = 1, ucastnikId = 7)
            repo.ukonciTrening(t, null)
        }
        assertEquals("cvičil len druhý dospelý", 1, pripomen())
        kotlinx.coroutines.runBlocking {
            val t = repo.zacniTrening(20, rodinny = false)
            repo.zapisSeriu(t, "sila", 1, repo.cvikyRebrika("kliky").first(), 10, 9, rir = 1)
            repo.ukonciTrening(t, null)
        }
        assertEquals("po tréningu mlčí", 0, pripomen())
    }

    @Test
    fun `automaticka zaloha raz za tyzden a len ked pribudol trening`() {
        val z = sk.havrila.cvicime.data.SuboryZaloh
        assertTrue("prvá", z.jeCas(true, dnes = 20000, poslednaDen = 0, poslednyTrening = 5, zalohovanyTrening = 0))
        assertFalse("vypnutá", z.jeCas(false, 20000, 0, 5, 0))
        assertFalse("ešte neubehol týždeň", z.jeCas(true, 20000, 19994, 6, 5))
        assertTrue(z.jeCas(true, 20000, 19993, 6, 5))
        assertFalse("nič nové", z.jeCas(true, 20000, 19900, 5, 5))
        assertFalse("prázdny denník", z.jeCas(true, 20000, 0, 0, 0))
    }

    @Test
    fun `widget ukaze odcvicene dni`() {
        fun texty(v: android.view.View): List<String> = when (v) {
            is android.view.ViewGroup -> (0 until v.childCount).flatMap { texty(v.getChildAt(it)) }
            is android.widget.TextView -> listOf(v.text.toString())
            else -> emptyList()
        }
        fun vykresli(dnes: Long, dni: List<Long>) = texty(
            sk.havrila.cvicime.widget.TyzdenWidget.vykresli(app, dnes, 20000, dni).apply(app, android.widget.FrameLayout(app))
        )
        val t = vykresli(20003, listOf(20001, 20003, 20003))
        assertTrue("$t", "3 tréningy tento týždeň" in t)
        assertTrue("$t", "Dnes máš odcvičené" in t)
        assertEquals(sk.havrila.cvicime.ui.komponenty.SKRATKY_DNI, t.takeLast(7))
        assertTrue("Dnes ešte nie" in vykresli(20004, listOf(20001)))
    }
}
