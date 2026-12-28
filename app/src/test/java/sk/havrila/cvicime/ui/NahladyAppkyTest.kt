package sk.havrila.cvicime.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import sk.havrila.cvicime.data.Repozitar
import sk.havrila.cvicime.data.denik.CielEntity
import sk.havrila.cvicime.data.denik.TreningEntity
import sk.havrila.cvicime.data.katalog.KatalogLoader
import sk.havrila.cvicime.data.model.Blok
import sk.havrila.cvicime.data.model.DruhCiela
import sk.havrila.cvicime.ui.obrazovky.DomovObrazovka
import sk.havrila.cvicime.ui.obrazovky.KrokTreningu
import sk.havrila.cvicime.ui.obrazovky.PonukaVymeny
import sk.havrila.cvicime.ui.obrazovky.PrehravacModel
import sk.havrila.cvicime.ui.obrazovky.PrehravacSuhrn
import sk.havrila.cvicime.ui.obrazovky.SuhrnTreningu
import sk.havrila.cvicime.ui.obrazovky.VyberNahrady
import sk.havrila.cvicime.ui.obrazovky.ZoznamCvikov
import sk.havrila.cvicime.ui.obrazovky.cvikyTreningu
import sk.havrila.cvicime.data.model.Partia
import sk.havrila.cvicime.widget.TyzdenWidget
import sk.havrila.cvicime.ui.obrazovky.PrehravacObrazovka
import sk.havrila.cvicime.ui.obrazovky.ProgresObrazovka
import sk.havrila.cvicime.ui.obrazovky.StavPrehravaca
import sk.havrila.cvicime.ui.theme.CvicimeTheme
import java.io.File

/**
 * Náhľady hlavných obrazoviek s vymyslenou históriou (Robolectric, skutočné vykreslenie) do
 * app/build/nahlady/. Zlyhá len pri páde; vzhľad posudzuje človek z obrázkov.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class NahladyAppkyTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app: Application get() = ApplicationProvider.getApplicationContext()

    private fun historia(): Repozitar = runBlocking {
        KatalogLoader.nacitajAkTreba(app)
        val repo = Repozitar.ziskaj(app)
        val dnes = repo.dnes()
        repo.ulozProfil(
            repo.profil().copy(
                onboardingHotovy = true, vstupnyTestHotovy = true, zaciatokEpochDen = dnes - 60,
                naradie = "podlozka,stolicka,stena,jednorucky",
            )
        )
        repo.ulozCiel(CielEntity(druh = DruhCiela.ZRUCNOST.kluc, kluc = "stojka", nazov = "Stojka", priorita = 1))
        repo.ulozCiel(CielEntity(druh = DruhCiela.PARTIA.kluc, kluc = "hrudnik", nazov = "Hrudník", priorita = 1))
        if (repo.denik.pocetTreningovOd(0) == 0) {
            listOf(20L, 13L, 6L, 2L, 1L).forEachIndexed { i, pred ->
                val zaciatok = System.currentTimeMillis() - pred * 86_400_000L
                val t = repo.denik.vlozTrening(
                    TreningEntity(
                        zaciatok = zaciatok, epochDen = dnes - pred, minutyDna = 1100, planovaneMinuty = 30,
                        rodinny = false, koniec = zaciatok + 28 * 60_000L, dokonceny = true,
                    )
                )
                listOf("kliky-3", "drep-2", "plank-2").forEach { id ->
                    val cvik = repo.cvik(id) ?: return@forEach
                    repeat(3) { s ->
                        val serieId = repo.zapisSeriu(t, "sila", s + 1, cvik, 10, 8 + i, rir = 1)
                        repo.denik.nastavPriznak(serieId, false)
                    }
                }
            }
        }
        repo
    }

    private fun odfot(nazov: String, kol: Int = 30, obsah: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CvicimeTheme { Surface(color = MaterialTheme.colorScheme.background) { obsah() } }
        }
        repeat(kol) {
            compose.mainClock.advanceTimeBy(200)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(40)
        }
        val okno = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(okno.width, okno.height, Bitmap.Config.ARGB_8888)
        okno.draw(Canvas(bmp))
        val f = File("build/nahlady/appka-$nazov.png")
        f.parentFile?.mkdirs()
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test @Config(qualifiers = "w393dp-h2000dp-port-night-xhdpi")
    fun domov() {
        historia()
        odfot("domov", 200) { DomovObrazovka({}, {}, { _, _, _, _ -> }) }
    }

    @Test @Config(qualifiers = "w393dp-h2000dp-port-notnight-xhdpi")
    fun domovSvetly() {
        historia()
        odfot("domov-svetly", 200) { DomovObrazovka({}, {}, { _, _, _, _ -> }) }
    }

    @Test @Config(qualifiers = "w393dp-h2600dp-port-night-xhdpi")
    fun pokrok() {
        historia()
        odfot("pokrok") { ProgresObrazovka(naTest = {}) }
    }

    private fun kroky(repo: Repozitar): List<KrokTreningu> = runBlocking {
        val plan = repo.zostavPlan(30)
        plan.bloky.flatMap { b ->
            sk.havrila.cvicime.domain.Rozvrh.kroky(b).map { k ->
                KrokTreningu(k.blok, k.polozka, k.cisloSerie, k.zoSerii, pauzaPoS = k.pauzaPoS, miesto = b.polozky.indexOfFirst { it === k.polozka })
            }
        }
    }

    private fun prehravac(nazov: String, stav: StavPrehravaca, odpocet: Long = 0L) {
        val repo = historia()
        val model = PrehravacModel(app)
        val kroky = kroky(repo)
        model.nastavNahlad(kroky, kroky.indexOfFirst { it.blok == Blok.SILA && it.cisloSerie == 2 }, stav, odpocetMs = odpocet)
        odfot(nazov) { PrehravacObrazovka(minuty = 30, dietaId = -1, hotovo = {}, model = model) }
    }

    @Test @Config(qualifiers = "w393dp-h852dp-port-night-xxhdpi")
    fun cvicenie() = prehravac("cvicenie", StavPrehravaca.CVICENIE)

    /** Xiaomi 15 a podobné: 1200 x 2670 pri 480 dpi. */
    @Test @Config(qualifiers = "w400dp-h890dp-port-night-xxhdpi")
    fun cvicenieVacsi() = prehravac("cvicenie-400x890", StavPrehravaca.CVICENIE)

    @Test @Config(qualifiers = "w393dp-h852dp-port-night-xxhdpi")
    fun pauza() = prehravac("pauza", StavPrehravaca.PAUZA, 90_000)

    @Test @Config(qualifiers = "w393dp-h852dp-port-night-xxhdpi")
    fun cvicenieNaCas() {
        val repo = historia()
        val model = PrehravacModel(app)
        val kroky = kroky(repo).map { it.copy(polozka = it.polozka.copy(naCasS = 40)) }
        model.nastavNahlad(kroky, 9, StavPrehravaca.CVICENIE, odpocetMs = 40_000)
        odfot("na-cas") { PrehravacObrazovka(minuty = 30, dietaId = -1, hotovo = {}, model = model) }
    }

    @Test @Config(qualifiers = "w393dp-h852dp-port-night-xxhdpi")
    fun prehlad() {
        val kroky = kroky(historia())
        odfot("prehlad") { ZoznamCvikov(cvikyTreningu(kroky, 9, 9)) {} }
    }

    @Test @Config(qualifiers = "w393dp-h852dp-port-night-xxhdpi")
    fun inyCvik() {
        val repo = historia()
        val kroky = kroky(repo)
        val k = kroky.last { it.blok == Blok.SILA }
        val moznosti = runBlocking { repo.nahrady(0, k.blok, k.polozka, kroky.map { it.polozka.cvik.id }.toSet()) }
        odfot("iny-cvik") { VyberNahrady(PonukaVymeny(k.blok, k.miesto, k.polozka, moznosti), naSpat = {}) {} }
    }

    @Test @Config(qualifiers = "w393dp-h852dp-port-night-xxhdpi")
    fun suhrn() {
        val s = PrehravacSuhrn(
            trvanieMs = 28 * 60_000L, serie = 14, opakovania = 126, sekundyVydrzi = 90, rekordy = emptyList(), postupy = emptyList(),
            zatazenie = mapOf(Partia.CHRBAT to 5.0, Partia.BICEPS to 2.5, Partia.HRUDNIK to 3.0, Partia.TRICEPS to 1.5, Partia.STEHNA to 3.0, Partia.ZADOK to 1.5),
        )
        odfot("suhrn", 60) { SuhrnTreningu(s) {} }
    }

    private fun widget(nazov: String) {
        val v = android.widget.FrameLayout(app)
        val w = TyzdenWidget.vykresli(app, 20003, 20000, listOf(20000, 20002)).apply(app, v)
        v.addView(w)
        val m = app.resources.displayMetrics.density
        val sirka = (330 * m).toInt()
        val vyska = (120 * m).toInt()
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(sirka, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(vyska, android.view.View.MeasureSpec.EXACTLY))
        v.layout(0, 0, sirka, vyska)
        val bmp = Bitmap.createBitmap(sirka, vyska, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("build/nahlady/appka-$nazov.png").apply { parentFile?.mkdirs() }.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test @Config(qualifiers = "w393dp-h852dp-port-night-xxhdpi")
    fun widgetTmavy() = widget("widget-tmavy")

    @Test @Config(qualifiers = "w393dp-h852dp-port-notnight-xxhdpi")
    fun widgetSvetly() = widget("widget-svetly")
}
