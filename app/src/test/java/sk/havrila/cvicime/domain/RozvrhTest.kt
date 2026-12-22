package sk.havrila.cvicime.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.havrila.cvicime.data.katalog.CvikEntity
import sk.havrila.cvicime.data.model.Blok

/** Odhad času série: jednostranné cviky, tempo z katalógu a otázka po sérii. */
class RozvrhTest {

    private fun cvik(
        meranie: String = "opakovania",
        jednostranny: Boolean = false,
        sekundyOpakovania: Int? = null,
    ) = CvikEntity(
        id = "x-1", rebrikId = "x", uroven = 1, nazov = "x", meranie = meranie,
        cielMin = 8, cielMax = 12, naradie = "ziadne", partie = "", cue = "", chyby = "",
        jednostranny = jednostranny, sekundyOpakovania = sekundyOpakovania,
    )

    private fun polozka(c: CvikEntity, ciel: Int, serie: Int = 1, naCasS: Int? = null) =
        PlanPolozka(c, "x", "x", serie, ciel, 60, 1, naCasS = naCasS)

    @Test
    fun `jednostranny cvik trva dvakrat dlhsie`() {
        assertEquals(35, Rozvrh.sekundPrace(polozka(cvik(), 10)))
        assertEquals(70, Rozvrh.sekundPrace(polozka(cvik(jednostranny = true), 10)))
        assertEquals(60, Rozvrh.sekundPrace(polozka(cvik(meranie = "vydrz", jednostranny = true), 30)))
        // na čas sa strany vystriedajú v polovici toho istého odpočtu
        assertEquals(40, Rozvrh.sekundPrace(polozka(cvik(jednostranny = true), 10, naCasS = 40)))
        assertEquals(60, polozka(cvik(meranie = "vydrz", jednostranny = true), 30).sekundOdpoctu())
        assertTrue(polozka(cvik(jednostranny = true), 10, naCasS = 40).meniStranu())
    }

    @Test
    fun `tempo z katalogu sa pouzije namiesto 3_5 s`() {
        // panvové dno: 10 × (10 s výdrž + 10 s povolenie)
        assertEquals(200, Rozvrh.sekundPrace(polozka(cvik(sekundyOpakovania = 20), 10)))
        // spodná hranica 20 s platí aj s tempom
        assertEquals(20, Rozvrh.sekundPrace(polozka(cvik(sekundyOpakovania = 2), 5)))
    }

    @Test
    fun `na cas sa appka nepyta`() {
        val naPocet = polozka(cvik(), 10)
        val vydrz = polozka(cvik(meranie = "vydrz"), 30)
        assertTrue(Rozvrh.pytaSaPoSerii(Blok.SILA, naPocet))
        assertTrue(Rozvrh.pytaSaPoSerii(Blok.SILA, vydrz))
        assertFalse(Rozvrh.pytaSaPoSerii(Blok.SILA, polozka(cvik(), 10, naCasS = 40)))
        assertFalse(Rozvrh.pytaSaPoSerii(Blok.SKILL, vydrz.copy(bezOtazky = true)))
        // séria na počet sa pýta aj vtedy, keď je zapnuté všetko na čas (vlastný tréning na počet)
        assertTrue(Rozvrh.pytaSaPoSerii(Blok.SILA, naPocet.copy(bezOtazky = true)))
    }

    @Test
    fun `otazka po serii sa pripocita len v blokoch ktore sa pytaju`() {
        val p = polozka(cvik(meranie = "vydrz"), 60, serie = 1)
        val sila = Rozvrh.kroky(PlanBloku(Blok.SILA, listOf(p)))
        val mobilita = Rozvrh.kroky(PlanBloku(Blok.MOBILITA, listOf(p)))
        // 60 s práce: mobilita presne 1 min, sila s otázkou už cez minútu
        assertEquals(1, Rozvrh.odhadMinut(mobilita))
        assertEquals(2, Rozvrh.odhadMinut(sila))
        assertTrue(Rozvrh.SEKUND_NA_OTAZKU > 0)
    }
}
