package sk.havrila.cvicime.ui.obrazovky

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import sk.havrila.cvicime.data.katalog.rozparsujPartie
import sk.havrila.cvicime.data.model.Blok
import sk.havrila.cvicime.data.model.Partia
import sk.havrila.cvicime.domain.Nahrada
import sk.havrila.cvicime.ui.komponenty.NadpisSekcie
import sk.havrila.cvicime.ui.komponenty.Postavicka
import sk.havrila.cvicime.ui.komponenty.PostavickaNehybna
import sk.havrila.cvicime.ui.komponenty.TonovanaKarta
import sk.havrila.cvicime.ui.komponenty.rememberHaptika
import sk.havrila.cvicime.ui.komponenty.sklonuj
import sk.havrila.cvicime.ui.theme.FarbyBlokov

/** Jeden cvik tréningu so všetkými jeho sériami (v kruhu a pároch sú série rozhodené medzi ostatné). */
internal data class CvikTreningu(
    val krok: KrokTreningu,
    val serii: Int,
    /** série, ktoré sú už za nami (aj vynechané) */
    val zaNami: Int,
    val prave: Boolean,
) {
    val hotovy get() = zaNami >= serii
}

/** [prvyPredNami] = index prvej ešte neodcvičenej série, [index] = krok na obrazovke. */
internal fun cvikyTreningu(kroky: List<KrokTreningu>, index: Int, prvyPredNami: Int): List<CvikTreningu> {
    fun kluc(k: KrokTreningu) = Triple(k.blok, k.miesto, k.polozka.cvik.id)
    val prave = kroky.getOrNull(index)?.let { kluc(it) }
    return kroky.withIndex().groupBy { kluc(it.value) }.map { (kl, serie) ->
        CvikTreningu(serie.first().value, serie.size, serie.count { it.index < prvyPredNami }, kl == prave)
    }
}

/** Dlaždica s postavičkou vo farbe bloku; hotový cvik je stlmený s fajkou. */
@Composable
private fun DlazdicaCviku(c: CvikTreningu, velkost: Dp) {
    val farba = FarbyBlokov.pre(c.krok.blok)
    val tvar = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .size(velkost)
            .clip(tvar)
            .background(farba.copy(alpha = if (c.prave) 0.30f else 0.13f))
            .then(if (c.prave) Modifier.border(2.dp, farba, tvar) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        PostavickaNehybna(
            rebrikId = c.krok.polozka.rebrikId,
            pohyb = c.krok.polozka.cvik.pohyb,
            modifier = Modifier.size(velkost * 0.8f),
            farba = MaterialTheme.colorScheme.onSurface.copy(alpha = if (c.hotovy) 0.35f else 1f),
            farbaAkcent = farba,
        )
        if (c.hotovy) {
            Box(
                Modifier.align(Alignment.BottomEnd).padding(4.dp).size(20.dp).clip(CircleShape).background(farba),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp)) }
        }
    }
}

/** Pás všetkých cvikov tréningu: čo je za nami, čo beží a čo príde. Ťuknutie otvorí prehľad. */
@Composable
internal fun PasCvikov(cviky: List<CvikTreningu>, modifier: Modifier = Modifier, naPrehlad: () -> Unit) {
    val prave = cviky.indexOfFirst { it.prave }
    val stav = rememberLazyListState(initialFirstVisibleItemIndex = (prave - 1).coerceAtLeast(0))
    LaunchedEffect(prave) { if (prave >= 0) stav.animateScrollToItem((prave - 1).coerceAtLeast(0)) }
    LazyRow(
        state = stav,
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = "Pás cvikov, cvik ${prave + 1} z ${cviky.size}" },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(cviky) { _, c ->
            Box(Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = naPrehlad)) { DlazdicaCviku(c, 56.dp) }
        }
    }
}

/** Celý tréning v jednom zozname s možnosťou vymeniť cvik, ktorý ešte len príde. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PrehladTreningu(
    cviky: List<CvikTreningu>,
    vymena: PonukaVymeny?,
    /** otvorené priamo cez „Iný cvik" - šípka späť na zoznam sa neukazuje */
    lenVymena: Boolean,
    naVymenu: (KrokTreningu) -> Unit,
    naVyber: (Nahrada) -> Unit,
    naSpat: () -> Unit,
    naZavri: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = naZavri, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        if (vymena != null || lenVymena) {
            if (vymena != null) VyberNahrady(vymena, if (lenVymena) null else naSpat, naVyber)
        } else {
            ZoznamCvikov(cviky, naVymenu)
        }
    }
}

@Composable
internal fun ZoznamCvikov(cviky: List<CvikTreningu>, naVymenu: (KrokTreningu) -> Unit) {
    val haptika = rememberHaptika()
    val prave = cviky.indexOfFirst { it.prave }
    LazyColumn(
        state = rememberLazyListState(initialFirstVisibleItemIndex = prave.coerceAtLeast(0)),
        contentPadding = PaddingValues(start = 20.dp, end = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(cviky) { i, c ->
            Column {
                if (i == 0 || cviky[i - 1].krok.blok != c.krok.blok) {
                    NadpisSekcie(c.krok.blok.nazov, Modifier.padding(bottom = 8.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DlazdicaCviku(c, 64.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            c.krok.polozka.cvik.nazov,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (c.hotovy) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val slovo = if (c.krok.blok == Blok.KRUH) sklonuj(c.serii, "kolo", "kolá", "kôl") else sklonuj(c.serii, "séria", "série", "sérií")
                        Text(
                            "${c.serii} $slovo · ${napisDavku(c.krok.polozka)}" + when {
                                c.hotovy -> " · hotové"
                                c.zaNami > 0 -> " · ostáva ${c.serii - c.zaNami}"
                                c.prave -> " · na rade"
                                else -> ""
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            // Farba bloku (napr. jantárová) by sa na svetlom pozadí nedala prečítať.
                            color = if (c.prave) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!c.hotovy) {
                        IconButton(onClick = { haptika.klik(); naVymenu(c.krok) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = "Vymeniť cvik ${c.krok.polozka.cvik.nazov}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun VyberNahrady(v: PonukaVymeny, naSpat: (() -> Unit)?, naVyber: (Nahrada) -> Unit) {
    val moznosti = v.moznosti
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (naSpat != null) {
                    IconButton(onClick = naSpat, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Späť na prehľad")
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text("Iný cvik", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Namiesto: ${v.stary.cvik.nazov}. Odcvičené série ostanú zapísané.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        when {
            moznosti == null -> item {
                Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            moznosti.isEmpty() -> item {
                Text(
                    if (v.stary.rebrikId == sk.havrila.cvicime.data.REBRIK_VLASTNE) {
                        "Pri vlastnom cviku neviem, ktoré svaly zaťažuje, preto k nemu nemám náhradu. Dá sa vynechať."
                    } else {
                        "S náradím a obmedzeniami, ktoré máš nastavené, nemám čo ponúknuť. Cvik sa dá vynechať."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                )
            }
            else -> itemsIndexed(moznosti) { _, n -> KartaNahrady(v.blok, n, naVyber) }
        }
    }
}

@Composable
private fun KartaNahrady(blok: Blok, n: Nahrada, naVyber: (Nahrada) -> Unit) {
    val farba = FarbyBlokov.pre(blok)
    val cvik = n.polozka.cvik
    val svaly = remember(cvik.partie) {
        rozparsujPartie(cvik.partie).sortedByDescending { it.second }.mapNotNull { Partia.z(it.first)?.nazov }.take(3).joinToString(", ")
    }
    TonovanaKarta(farba = farba, vnutorneOdsadenie = 14.dp, onClick = { naVyber(n) }) {
        Row(Modifier.heightIn(min = 72.dp), verticalAlignment = Alignment.CenterVertically) {
            Postavicka(
                rebrikId = n.polozka.rebrikId,
                pohyb = cvik.pohyb,
                modifier = Modifier.size(72.dp),
                farba = MaterialTheme.colorScheme.onSurface,
                farbaAkcent = farba,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                val druh = when (n.druh) {
                    Nahrada.Druh.POVODNY -> "Späť na pôvodný"
                    Nahrada.Druh.LAHSI -> "Ľahšia verzia"
                    Nahrada.Druh.INY -> svaly
                }
                if (druh.isNotEmpty()) {
                    Text(druh, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(cvik.nazov, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(napisDavku(n.polozka), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
