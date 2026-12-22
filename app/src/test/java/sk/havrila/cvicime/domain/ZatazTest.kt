package sk.havrila.cvicime.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import sk.havrila.cvicime.data.denik.SeriaEntity
import sk.havrila.cvicime.data.katalog.CvikEntity
import sk.havrila.cvicime.ui.komponenty.formatujHodnotu
import sk.havrila.cvicime.ui.komponenty.formatujKilogramy

class ZatazTest {
    private val j = Jednorucky(maxKg = 20.0, krokKg = 1.25)
    private val cvik = CvikEntity(
        id = "veslovanie-3", rebrikId = "veslovanie", uroven = 3, nazov = "Veslovanie", meranie = "opakovania",
        cielMin = 8, cielMax = 12, naradie = "jednorucky", partie = "chrbat:1.0", cue = "", chyby = "",
    )

    private fun seria(hodnota: Int, rir: Int?, kg: Double? = 10.0, meranie: String = "opakovania", priznak: Boolean = false) = SeriaEntity(
        treningId = 1, epochDen = 20000, blok = "sila", poradie = 1, cvikId = cvik.id, rebrikId = cvik.rebrikId,
        uroven = 3, meranie = meranie, partie = cvik.partie, planHodnota = 10, skutocnaHodnota = hodnota, rir = rir,
        zatazKg = kg, priznak = priznak,
    )

    private fun nabuduce(vararg s: SeriaEntity) = Zataz.nabuduce(s.toList(), cvik, j)

    @Test
    fun `horny ciel s rezervou prida krok a velka rezerva dva`() {
        assertEquals(11.25, nabuduce(seria(12, 1), seria(12, 1), seria(10, 0))!!, 0.001)
        assertEquals(12.5, nabuduce(seria(12, 3), seria(12, 3))!!, 0.001)
        assertEquals(10.0, nabuduce(seria(12, 0), seria(11, 1))!!, 0.001)
    }

    @Test
    fun `prilis tazke uberie a hranice sa neprekrocia`() {
        assertEquals(8.75, nabuduce(seria(6, 0), seria(5, 0))!!, 0.001)
        assertEquals(20.0, nabuduce(seria(12, 3, 20.0), seria(12, 3, 20.0))!!, 0.001)
        assertEquals(1.25, nabuduce(seria(3, 0, 1.25), seria(3, 0, 1.25))!!, 0.001)
    }

    @Test
    fun `na cas s priznakom ani bez vahy sa nic nemeni`() {
        assertEquals(10.0, nabuduce(seria(40, null, meranie = "cas"), seria(40, null, meranie = "cas"))!!, 0.001)
        assertEquals(10.0, nabuduce(seria(12, 3), seria(12, 3, priznak = true))!!, 0.001)
        assertNull(nabuduce(seria(12, 1, null)))
    }

    @Test
    fun `plati vaha s ktorou sa skoncilo`() {
        // prvá séria bola priľahká, zvyšok s 12,5 kg bez horného cieľa
        assertEquals(12.5, nabuduce(seria(12, 3, 10.0), seria(9, 1, 12.5), seria(9, 1, 12.5))!!, 0.001)
    }

    @Test
    fun `vaha sa pise po slovensky`() {
        assertEquals("8,75 kg", formatujKilogramy(8.75))
        assertEquals("10 kg", formatujKilogramy(10.0))
        assertEquals("2,5 kg", formatujKilogramy(2.5))
        assertEquals("11,25 kg", formatujHodnotu(1125, "kg"))
    }
}
