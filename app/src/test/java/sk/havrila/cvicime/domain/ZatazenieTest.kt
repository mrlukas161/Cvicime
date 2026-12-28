package sk.havrila.cvicime.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.havrila.cvicime.data.model.Partia

class ZatazenieTest {

    @Test
    fun `serie sa scitaju podla vahy partie`() {
        val z = Zatazenie.zoSerii(listOf("hrudnik:1.0,triceps:0.5" to 3, "triceps:1.0" to 2, "neznama:1.0" to 5, "" to 1))
        assertEquals(mapOf(Partia.HRUDNIK to 3.0, Partia.TRICEPS to 3.5), z)
        assertEquals(listOf(Partia.TRICEPS, Partia.HRUDNIK), Zatazenie.hlavne(z))
    }

    @Test
    fun `aj malo zatazena partia je na mape vidno`() {
        val i = Zatazenie.intenzity(mapOf(Partia.CHRBAT to 10.0, Partia.BICEPS to 0.5, Partia.LYTKA to 0.0))
        assertEquals(1f, i[Partia.CHRBAT]!!, 0.001f)
        assertTrue(i[Partia.BICEPS]!! > 0.3f)
        assertTrue(Partia.LYTKA !in i)
        assertTrue(Zatazenie.intenzity(emptyMap()).isEmpty())
    }

    @Test
    fun `cerstvost klesne na nulu po troch dnoch`() {
        val c = Zatazenie.cerstvost(mapOf(Partia.CHRBAT to 100L, Partia.ZADOK to 99L, Partia.LYTKA to 97L), dnes = 100L)
        assertEquals(1f, c[Partia.CHRBAT]!!, 0.001f)
        assertEquals(0.667f, c[Partia.ZADOK]!!, 0.01f)
        assertTrue(Partia.LYTKA !in c)
    }
}
