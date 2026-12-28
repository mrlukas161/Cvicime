package sk.havrila.cvicime.ui.obrazovky

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import sk.havrila.cvicime.data.REBRIK_PANVOVE_DNO
import sk.havrila.cvicime.domain.meniStranu
import sk.havrila.cvicime.domain.sekundOdpoctu
import sk.havrila.cvicime.domain.jeNaCas
import androidx.compose.material3.FilterChip
import android.app.Application
import android.os.SystemClock
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.annotation.VisibleForTesting
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.ScreenLockLandscape
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import sk.havrila.cvicime.data.Rekord
import sk.havrila.cvicime.CvicimeApp
import sk.havrila.cvicime.data.Repozitar
import sk.havrila.cvicime.data.SuboryZaloh
import sk.havrila.cvicime.widget.TyzdenWidget
import sk.havrila.cvicime.data.denik.UcastEntity
import sk.havrila.cvicime.data.katalog.CvikEntity
import sk.havrila.cvicime.data.model.Blok
import sk.havrila.cvicime.data.model.Meranie
import sk.havrila.cvicime.data.model.Partia
import sk.havrila.cvicime.data.model.Rir
import sk.havrila.cvicime.deti.Zviera
import sk.havrila.cvicime.deti.Zvierata
import sk.havrila.cvicime.domain.Nahrada
import sk.havrila.cvicime.domain.PlanBloku
import sk.havrila.cvicime.domain.PlanPolozka
import sk.havrila.cvicime.domain.PlanTreningu
import sk.havrila.cvicime.domain.Pravidla
import sk.havrila.cvicime.domain.Rozvrh
import sk.havrila.cvicime.domain.StylTreningu
import sk.havrila.cvicime.domain.VlastnaPolozka
import sk.havrila.cvicime.domain.Zataz
import sk.havrila.cvicime.domain.Zatazenie
import sk.havrila.cvicime.ui.komponenty.MapaTela
import sk.havrila.cvicime.ui.komponenty.formatujKilogramy
import sk.havrila.cvicime.trening.Povel
import sk.havrila.cvicime.trening.Povely
import sk.havrila.cvicime.trening.RezimZvuku
import sk.havrila.cvicime.trening.RozrobenyTrening
import sk.havrila.cvicime.trening.RozrobenyUlozisko
import sk.havrila.cvicime.trening.Ucho
import sk.havrila.cvicime.trening.Hlas
import sk.havrila.cvicime.trening.TreningService
import sk.havrila.cvicime.ui.komponenty.AnimovaneCislo
import sk.havrila.cvicime.ui.komponenty.Kapsula
import sk.havrila.cvicime.ui.komponenty.Konfety
import sk.havrila.cvicime.ui.komponenty.Inicialka
import sk.havrila.cvicime.ui.komponenty.KruhPostupu
import sk.havrila.cvicime.ui.komponenty.NadpisSekcie
import sk.havrila.cvicime.ui.komponenty.Postavicka
import sk.havrila.cvicime.ui.komponenty.PrazdnyStav
import sk.havrila.cvicime.ui.komponenty.SegmentovyPruh
import sk.havrila.cvicime.ui.komponenty.StatDlazdica
import sk.havrila.cvicime.ui.komponenty.TonovanaKarta
import sk.havrila.cvicime.ui.komponenty.VelkeTlacidlo
import sk.havrila.cvicime.ui.komponenty.formatujHodnotu
import sk.havrila.cvicime.ui.komponenty.formatujTrvanie
import sk.havrila.cvicime.ui.komponenty.pruzneStlacenie
import sk.havrila.cvicime.ui.komponenty.rememberHaptika
import sk.havrila.cvicime.ui.komponenty.sklonuj
import sk.havrila.cvicime.ui.theme.FarbyBlokov
import sk.havrila.cvicime.ui.theme.Grotesk
import sk.havrila.cvicime.ui.theme.StylVelkeCislo
import kotlin.math.roundToInt

/** Jedna séria v poradí, ako sa reálne odcvičí. */
data class KrokTreningu(
    val blok: Blok,
    val polozka: PlanPolozka,
    val cisloSerie: Int,
    val zoSerii: Int,
    /** čo v tej istej chvíli cvičí druhý dospelý (null = v tomto kroku nič) */
    val partner: PartnerKrok? = null,
    /** oddych po tejto sérii - pri pároch a v kruhu krátky prechod, inak pauza položky */
    val pauzaPoS: Int = polozka.pauzaS,
    /** poloha položky v bloku plánu - podľa nej sa dá neskôr pridať zladený druhý dospelý */
    val miesto: Int = 0,
)

/** Séria ide na odpočet: výdrž, alebo cvik na opakovania cvičený na čas. */
fun KrokTreningu.jeNaCas(): Boolean = polozka.jeNaCas()

/** Dĺžka odpočtu série v sekundách. */
fun KrokTreningu.sekundOdpoctu(): Int = polozka.sekundOdpoctu()

/**
 * Po sérii sa pýta na počet a rezervu: sila, kondícia aj zručnosť. Bez odpovede pri zručnosti
 * by rebrík nikdy nepostúpil (revízia 0.10: zapisoval sa len plán bez rezervy).
 * Na čas sa nepýta - pravidlo je v [Rozvrh.pytaSaPoSerii], aby sedel aj odhad trvania.
 */
fun KrokTreningu.pytaSaPoSerii(): Boolean = Rozvrh.pytaSaPoSerii(blok, polozka)

/** Séria druhého dospelého - z jeho vlastného plánu, spárovaná s krokom hlavného cvičiaceho. */
data class PartnerKrok(
    val polozka: PlanPolozka,
    val cisloSerie: Int,
    val zoSerii: Int,
)

fun PartnerKrok.jeNaCas(): Boolean = polozka.jeNaCas()
fun PartnerKrok.sekundOdpoctu(): Int = polozka.sekundOdpoctu()

/** Detský cvik na chvíľu na odpočet („Skúsiš to, kým zapípa?"). */
const val DETSKY_ODPOCET_S = 20

/** Druhý dospelý v tréningu. [otazka] = otázka po sérii z jeho obmedzení (napr. panvové dno). */
data class PartnerStopa(
    val ucastnikId: Long,
    val meno: String,
    val farba: Int,
    val otazka: String?,
)

/**
 * Zápis série druhého dospelého. Kým nezačne ďalšia séria, dá sa upraviť (hodnota, rezerva,
 * príznak) - do denníka ide až potom. Predvolene plán: kto nič nemení, nič nemusí ťukať.
 */
data class PartnerZapis(
    val krok: PartnerKrok,
    val blok: Blok,
    val hodnota: Int,
    /** null = nezadané (nikto neťukol) - vtedy sa nepostupuje, appka nesmie hádať za človeka */
    val rir: Rir?,
    val priznak: Boolean = false,
    /** či sa pri tomto bloku pýta rezerva (sila, kondícia, zručnosť) */
    val pytaRezervu: Boolean = rir != null,
    /** false = séria na čas: počet sa nepýta, ostáva len prípadná otázka na telo */
    val pytaPocet: Boolean = true,
    /** váha jednoručky, s ktorou sériu odcvičil */
    val zatazKg: Double? = krok.polozka.zatazKg,
)

/** Otázka na príznak tela po sérii hlavného cvičiaceho (séria je už zapísaná, príznak sa dopíše). */
data class OtazkaPriznaku(
    val nazovCviku: String,
    val otazka: String,
    val priznak: Boolean = false,
)

/**
 * DOPLNENIE = posledná séria je odcvičená, ale ešte treba dopísať druhého dospelého
 * alebo odpovedať na otázku príznaku - až potom súhrn.
 */
enum class StavPrehravaca { NACITAVA, CVICENIE, OTAZKA, PAUZA, DOPLNENIE, PRIDAT, HOTOVO, PRAZDNY }

/** Stavy, v ktorých tréning beží a dá sa v ňom po zabití appky pokračovať. */
private val STAVY_TRENINGU = setOf(
    StavPrehravaca.CVICENIE, StavPrehravaca.OTAZKA, StavPrehravaca.PAUZA, StavPrehravaca.DOPLNENIE, StavPrehravaca.PRIDAT,
)

/** Bloky, v ktorých sa zapisuje skutočný výkon (inde sa plán zapíše ako skutočnosť). */
private val BLOKY_S_VYKONOM = setOf(Blok.SKILL, Blok.SILA, Blok.KONDICIA)

/** Bloky, v ktorých sa po sérii pýta na rezervu (RIR). */
private val BLOKY_S_REZERVOU = setOf(Blok.SILA, Blok.KONDICIA, Blok.SKILL)

/** Detská vrstva rodinného režimu. */
enum class DetskyKrok { VYBER, CVICI, ODHALENIE, HOTOVO }

data class DetskyStav(
    /** prvé dieťa kola (kvôli spätnej kompatibilite); všetky deti sú v [deti] */
    val dietaId: Long,
    /** mená detí spolu, napr. „Ema a Tomi" - kolo je spoločné, deti cvičia naraz */
    val meno: String,
    /** všetky deti v kole (id) - labka a zviera platia pre každé */
    val deti: List<Long> = listOf(dietaId),
    val krok: DetskyKrok = DetskyKrok.VYBER,
    /** dve možnosti na výber - voľba je podľa rešerše bezpečný motivátor */
    val moznosti: List<CvikEntity> = emptyList(),
    val aktualny: CvikEntity? = null,
    /** naplnené labky 0..3 */
    val labky: Int = 0,
    /** zviera na odhalenie - identita sa NIKDY neukazuje vopred */
    val odhalene: Zviera? = null,
    val spravene: List<String> = emptyList(),
    /** zviera sa dnes už odhalilo - ďalšie cvičenie („Ešte!") je bez ďalšej odmeny */
    val zvieraDnes: Boolean = false,
    /** vek dieťaťa - podľa neho dĺžka odpočtu (2-ročný 15 s, 6-ročný 30 s) */
    val vek: Int = 4,
    /** „3, 2, 1" pred cvikom: 3..1, 0 = už cvičí */
    val priprava: Int = 0,
    /** koniec detského odpočtu (elapsedRealtime), 0 = nebeží */
    val koniecMs: Long = 0L,
    val celkomMs: Long = 0L,
)

/**
 * Ako dlho cvičí dieťa jeden cvik. Malé deti sa hýbu v krátkych dávkach (3-15 s, Bailey 1995),
 * preto je to hra na chvíľu, nie séria.
 */
fun DetskyStav.sekundCviku(): Int = when {
    vek <= 3 -> 15
    vek <= 5 -> 20
    else -> 30
}

/** Ponuka „Iný cvik": čo sa vymieňa a za čo sa dá; [moznosti] null = ešte sa hľadá. */
data class PonukaVymeny(
    val blok: Blok,
    val miesto: Int,
    val stary: PlanPolozka,
    val moznosti: List<Nahrada>? = null,
)

/**
 * Cviky, z ktorých sa po výmene nedá súdiť o stupni: vymenený (odišlo sa od neho pre bolesť alebo náradie)
 * a nový, na ktorý ostala jediná séria. Odcvičené kroky si držia svoj cvik, preto to vidno z rozvrhu.
 */
internal fun nedocvicene(kroky: List<KrokTreningu>, hlavnyId: Long): Set<Pair<Long, String>> =
    kroky.groupBy { it.blok to it.miesto }.values.flatMap { serie ->
        val podlaCviku = serie.groupBy { it.polozka.cvik.id }
        if (podlaCviku.size < 2) return@flatMap emptyList()
        val posledny = serie.last().polozka.cvik.id
        podlaCviku.filter { (id, s) -> id != posledny || s.size < 2 }.keys.map { hlavnyId to it }
    }.toSet()

/** Kto sa dá pridať do bežiaceho tréningu (id 0 + dieta=false = „Ja", keď vedie dospelý). */
data class Pridatelny(val id: Long, val meno: String, val farba: Int, val dieta: Boolean)

/** Zmena stupňa v rebríku po tréningu; [vyssie] = postup na ťažší stupeň (dôvod na oslavu). */
data class PrehravacPostup(val text: String, val vyssie: Boolean)

/** Súhrn dokončeného tréningu. Čísla sú z denníka (DB), nie z pamäte prehrávača. */
data class PrehravacSuhrn(
    val trvanieMs: Long,
    val serie: Int,
    val opakovania: Int,
    val sekundyVydrzi: Int,
    val rekordy: List<Rekord>,
    val postupy: List<PrehravacPostup>,
    val partner: SuhrnPartnera? = null,
    /** „Kliky 11 · 11 · 10, rezerva 1–2 → nabudúce 12" - prečo sa dávka hýbe */
    val nabuduce: List<String> = emptyList(),
    /** rebríky cvičené na čas - stupeň sa im sám neposunie, dá sa posunúť ťuknutím */
    val naCas: List<RebrikNaCas> = emptyList(),
    /** sekundy sérií na čas - pri nich sa opakovania nepočítajú */
    val sekundyNaCas: Int = 0,
    /** partie zaťažené dnes (z odcvičených sérií) - pre mapu svalov */
    val zatazenie: Map<Partia, Double> = emptyMap(),
)

/** Rebrík z tréningu na čas: [posunute] = používateľ povedal „bolo ľahké" a stupeň je o jeden vyšší. */
data class RebrikNaCas(
    val rebrikId: String,
    val nazov: String,
    val uroven: Int,
    val posunute: Boolean = false,
    /** pri jednoručkách sa namiesto stupňa pridáva váha */
    val cvikId: String? = null,
    val kg: Double? = null,
    val kgViac: Double? = null,
)

/** Súhrn druhého dospelého - jeho série, rekordy a posuny v rebríkoch. */
data class SuhrnPartnera(
    val meno: String,
    val farba: Int,
    val serie: Int,
    val rekordy: List<Rekord>,
    val postupy: List<PrehravacPostup>,
)

class PrehravacModel(private val app: Application) : AndroidViewModel(app) {

    private val repo = Repozitar.ziskaj(app)

    private val _kroky = MutableStateFlow<List<KrokTreningu>>(emptyList())
    val kroky = _kroky.asStateFlow()

    private val _index = MutableStateFlow(0)
    val index = _index.asStateFlow()

    private val _stav = MutableStateFlow(StavPrehravaca.NACITAVA)
    val stav = _stav.asStateFlow()

    private val _koniecOdpoctu = MutableStateFlow(0L)
    val koniecOdpoctu = _koniecOdpoctu.asStateFlow()

    /** Celková dĺžka bežiaceho odpočtu v ms - menovateľ kruhu (pauza sa dá predĺžiť aj skrátiť). */
    private val _celkomOdpoctu = MutableStateFlow(0L)
    val celkomOdpoctu = _celkomOdpoctu.asStateFlow()

    /** Tréning pozastavený používateľom - odpočet aj hlas stoja. */
    private val _pozastavene = MutableStateFlow(false)
    val pozastavene = _pozastavene.asStateFlow()

    /** Koľko ms odpočtu ostávalo v chvíli pozastavenia (0 = žiadny odpočet nebežal). */
    private val _zostatokPozastaveny = MutableStateFlow(0L)
    val zostatokPozastaveny = _zostatokPozastaveny.asStateFlow()

    /** Začiatok tréningu (System.currentTimeMillis) pre hodiny v hlavičke; 0 = ešte nezačal. */
    private val _zaciatok = MutableStateFlow(0L)
    val zaciatok = _zaciatok.asStateFlow()

    private val _detsky = MutableStateFlow<DetskyStav?>(null)
    val detsky = _detsky.asStateFlow()

    private val _suhrn = MutableStateFlow<PrehravacSuhrn?>(null)
    val suhrn = _suhrn.asStateFlow()

    private val _partner = MutableStateFlow<PartnerStopa?>(null)
    val partner = _partner.asStateFlow()

    /** Rozpracovaný zápis druhého dospelého po sérii (null = nič nečaká). */
    private val _partnerZapis = MutableStateFlow<PartnerZapis?>(null)
    val partnerZapis = _partnerZapis.asStateFlow()

    /**
     * Odpočet druhého dospelého, keď jeho cvik ide na čas (napr. ona 40 s, ty na počet).
     * Beží od začiatku série nezávisle od tvojho; 0 = nebeží.
     */
    private val _partnerKoniec = MutableStateFlow(0L)
    val partnerKoniec = _partnerKoniec.asStateFlow()
    private val _partnerCelkom = MutableStateFlow(0L)
    val partnerCelkom = _partnerCelkom.asStateFlow()
    private var partnerZostatokPozastaveny = 0L

    /** Cviky, ktoré už hlas popísal - popis zaznie raz (v pauze alebo pri štarte), nie pri každej sérii. */
    val popisane = mutableSetOf<String>()
    val hlasPopis get() = repo.prefs.hlasPopis

    private val _popis = MutableStateFlow(repo.prefs.hlasPopis)
    val popis = _popis.asStateFlow()

    fun prepniPopis() {
        _popis.value = !_popis.value
        repo.prefs.hlasPopis = _popis.value
    }

    /** Otázka na príznak po sérii hlavného cvičiaceho (len pri obmedzení, ktoré sa pýta). */
    private val _otazkaPriznaku = MutableStateFlow<OtazkaPriznaku?>(null)
    val otazkaPriznaku = _otazkaPriznaku.asStateFlow()

    val vibracieZapnute get() = repo.prefs.vibracieZapnute
    val obrazovkaStaleZapnuta get() = repo.prefs.obrazovkaStaleZapnuta

    /**
     * Hlas patrí modelu, nie obrazovke: otočenie displeja ho nezruší (inak by sa stratila
     * prvá veta po otočení, kým sa nový TTS rozbehne).
     */
    val hlas = Hlas(app)

    /** Hlasové povely: krátke okná počúvania po otázke appky (zapína sa v Nastaveniach). */
    private val ucho = Ucho(app)
    private val povelyZapnute get() = repo.prefs.hlasovePovely && ucho.dostupne &&
        androidx.core.content.ContextCompat.checkSelfPermission(app, android.Manifest.permission.RECORD_AUDIO) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED

    /** Appka práve počúva (v hlavičke sa ukáže mikrofón). */
    private val _pocuva = MutableStateFlow(false)
    val pocuva = _pocuva.asStateFlow()

    /** Krátka správa o počúvaní („Nič som nezachytil", „Zapísané hlasom") - zmizne sama. */
    private val _stavUcha = MutableStateFlow<String?>(null)
    val stavUcha = _stavUcha.asStateFlow()

    /** Hlasom zadaná odpoveď čaká 2 s na „Späť" - deti a hudba vedia spôsobiť falošný zápis. */
    private val _hlasovyZapis = MutableStateFlow<Pair<Rir, Int>?>(null)
    val hlasovyZapis = _hlasovyZapis.asStateFlow()

    fun zrusHlasovyZapis() {
        pocuvanie?.cancel()
        _hlasovyZapis.value = null
        _stavUcha.value = "Zrušené - zadaj ťuknutím."
    }

    private fun ukazStavUcha(text: String?) {
        _stavUcha.value = text
        if (text != null) viewModelScope.launch {
            delay(3000)
            if (_stavUcha.value == text) _stavUcha.value = null
        }
    }

    /** Počet povedaný hlasom - otázka po sérii si ho prevezme do stepperu. */
    private val _hlasomPocet = MutableStateFlow<Int?>(null)
    val hlasomPocet = _hlasomPocet.asStateFlow()

    private var pocuvanie: Job? = null

    private suspend fun pocuvaj(ms: Long = 4000): List<String> {
        _pocuva.value = true
        hlas.pipni(pipanieZapnute)
        return try {
            ucho.pocuvaj(ms).also { if (it.isEmpty()) ukazStavUcha(ucho.poslednaChyba ?: "Nič som nezachytil.") }
        } finally {
            _pocuva.value = false
        }
    }

    /**
     * Po sérii: appka sa opýta nahlas a chvíľu počúva - „desať", potom „nič / dve / päť".
     * Odpoveď vyplní to isté, čo by sa ťukalo. Kto medzitým ťukne, má prednosť (počúvanie sa zruší).
     */
    private fun spytajSaHlasomPoSerii(krok: KrokTreningu) {
        if (!povelyZapnute) return
        pocuvanie?.cancel()
        val idx = _index.value
        pocuvanie = viewModelScope.launch {
            fun stale() = _stav.value != StavPrehravaca.OTAZKA || _index.value != idx || _pozastavene.value
            _hlasomPocet.value = null
            hlas.povedzAPockaj(if (krok.jeVydrz()) "Koľko sekúnd?" else "Koľko si spravil?", hlasZapnuty)
            if (stale()) return@launch
            val pocet = pocuvaj().firstNotNullOfOrNull { Povely.cislo(it) }
            if (stale()) return@launch
            if (pocet != null) _hlasomPocet.value = pocet
            hlas.povedzAPockaj(
                (if (pocet != null) "$pocet. " else "") + "Koľko si mal ešte v sebe?",
                hlasZapnuty,
            )
            if (stale()) return@launch
            val rezerva = pocuvaj().firstNotNullOfOrNull { Povely.rezerva(it) }
            if (stale() || rezerva == null) return@launch
            hlas.zavibruj(vibracieZapnute)
            // 2 s na „Späť" - potom sa zapíše, ako keby sa ťuklo.
            val pocetZapisu = _hlasomPocet.value ?: krok.polozka.ciel
            _hlasovyZapis.value = Rir.z(rezerva) to pocetZapisu
            delay(2000)
            if (stale() || _hlasovyZapis.value == null) return@launch
            _hlasovyZapis.value = null
            odpovedRir(Rir.z(rezerva), pocetZapisu)
        }
    }

    /** Na začiatku pauzy krátke okno: „preskoč / ďalej" = koniec pauzy, „pridaj" = +15 s, „pauza" = pozastaviť. */
    private fun pocuvajVPauze() {
        if (!povelyZapnute) return
        pocuvanie?.cancel()
        val idx = _index.value
        pocuvanie = viewModelScope.launch {
            delay(1500) // „Pauza." dohovorí
            if (_stav.value != StavPrehravaca.PAUZA || _index.value != idx) return@launch
            when (pocuvaj(3500).firstNotNullOfOrNull { Povely.rozpoznaj(it) }) {
                Povel.Preskoc, Povel.Dalej, Povel.Pokracuj -> if (_stav.value == StavPrehravaca.PAUZA && _index.value == idx) pauzaSkoncila()
                Povel.Pridaj -> upravPauzu(15)
                Povel.Pozastav -> pozastav()
                else -> {}
            }
        }
    }

    private val _zvuk = MutableStateFlow(repo.prefs.rezimZvuku)
    val zvuk = _zvuk.asStateFlow()
    val hlasZapnuty get() = _zvuk.value.hlas
    val pipanieZapnute get() = _zvuk.value.pipanie

    private val _tvRezim = MutableStateFlow(repo.prefs.tvRezim)
    val tvRezim = _tvRezim.asStateFlow()

    private val _zamokLezato = MutableStateFlow(repo.prefs.zamknutNaLezato)
    val zamokLezato = _zamokLezato.asStateFlow()

    fun prepniZvuk() {
        val novy = _zvuk.value.dalsi()
        _zvuk.value = novy
        repo.prefs.rezimZvuku = novy
        if (!novy.hlas) hlas.stichni()
    }

    fun prepniTv() {
        _tvRezim.value = !_tvRezim.value
        repo.prefs.tvRezim = _tvRezim.value
    }

    fun prepniZamok() {
        _zamokLezato.value = !_zamokLezato.value
        repo.prefs.zamknutNaLezato = _zamokLezato.value
    }

    private var sluzbaBezi = false

    private fun spustiSluzbu() {
        if (sluzbaBezi) return
        sluzbaBezi = true
        TreningService.naUkoncenie = { ukonci() }
        TreningService.spusti(getApplication(), "Prebieha tréning")
    }

    private fun zastavSluzbu() {
        if (!sluzbaBezi) return
        sluzbaBezi = false
        TreningService.naUkoncenie = null
        TreningService.zastav(getApplication())
    }

    override fun onCleared() {
        pocuvanie?.cancel()
        ucho.zavri()
        zastavSluzbu()
        hlas.zavri()
        super.onCleared()
    }

    private var treningId: Long = -1
    private var spusteny = false
    private var poradieSerie = 0
    private var detskeCviky: List<CvikEntity> = emptyList()

    /** Kto je hlavný cvičiaci tréningu: 0 = ty, inak id dospelého (keď ty dnes necvičíš). */
    private var hlavnyId: Long = 0
    private var minutyTreningu: Int = 30

    /** Štýl tohto tréningu - pri šablóne jej vlastný, nie ten z „Ako dnes". */
    private var styl: StylTreningu = StylTreningu.KLASIKA

    /** Vlastný tréning má dávky pevné - nesmie sľubovať, čo bude nabudúce. */
    private var jeSablona = false

    /** Celý tréning beží na odpočet (bez ťukania) - po dokončení sa aj sám uzavrie. */
    var celeNaCas = false
        private set

    private var pridavam = false
    private var poslednePreskocenie = 0L

    /** Plán hlavného (aj s doplnkami) - podľa neho sa zladí dospelý pridaný uprostred tréningu. */
    private var bloky: List<PlanBloku> = emptyList()

    /** Kto sa ešte dá pridať uprostred tréningu (aktívni dospelí a deti, čo práve necvičia). */
    private val _naPridanie = MutableStateFlow<List<Pridatelny>>(emptyList())
    val naPridanie = _naPridanie.asStateFlow()

    private val _sprava = MutableStateFlow<String?>(null)
    /** Krátka správa pre používateľa (napr. „Zručnosť nemáš v cieľoch"). */
    val sprava = _sprava.asStateFlow()

    fun spravaVidena() {
        _sprava.value = null
    }
    private var otazkaHlavneho: String? = null

    /** Zápis poslednej série hlavného cvičiaceho - id série pre dodatočný príznak. */
    private var poslednyZapisHlavneho: Deferred<Long>? = null

    /** Rozbehnuté zápisy sérií - pred ukončením sa na ne počká, aby vyhodnotenie videlo každú sériu. */
    private val zapisy = mutableListOf<Job>()

    /**
     * [dospelyId] = druhý dospelý, ktorý cvičí popri hlavnom (-1 = nikto).
     * [hlavny] = čí plán vedie tréning: 0 = tvoj, inak dospelého (keď ty dnes necvičíš).
     */
    /**
     * Len pre náhľadové testy obrazoviek (rôzne telefóny): nastaví stav prehrávača priamo,
     * bez založenia tréningu, služby a databázy. [spusti] potom už nič nerobí.
     */
    @VisibleForTesting
    internal fun nastavNahlad(
        kroky: List<KrokTreningu>,
        index: Int,
        stav: StavPrehravaca,
        odpocetMs: Long = 0L,
        detsky: DetskyStav? = null,
        partner: PartnerStopa? = null,
        partnerZapis: PartnerZapis? = null,
    ) {
        spusteny = true
        _kroky.value = kroky
        _index.value = index
        _stav.value = stav
        _celkomOdpoctu.value = odpocetMs
        _koniecOdpoctu.value = if (odpocetMs > 0L) SystemClock.elapsedRealtime() + odpocetMs * 2 / 3 else 0L
        _detsky.value = detsky
        _partner.value = partner
        _partnerZapis.value = partnerZapis
        val p = kroky.getOrNull(index)?.partner
        val msP = p?.let { if (it.jeNaCas()) it.sekundOdpoctu() * 1000L else 0L } ?: 0L
        _partnerCelkom.value = msP
        _partnerKoniec.value = if (msP > 0L) SystemClock.elapsedRealtime() + msP / 2 else 0L
        _zaciatok.value = System.currentTimeMillis() - 7 * 60_000L
    }

    /** Prehrávač už v tomto modeli beží (alebo dobehol); false = čerstvý model, aj po zabití procesu. */
    val bezi get() = spusteny

    /** Nie je v čom pokračovať - obrazovka sa má zavrieť (a NEzakladať nový tréning). */
    private val _zavri = MutableStateFlow(false)
    val zavri = _zavri.asStateFlow()

    /** Tréning obnovený po zabití appky; kým používateľ neťukne Pokračovať, stojí pozastavený. */
    private val _obnoveny = MutableStateFlow(false)
    val obnoveny = _obnoveny.asStateFlow()

    /**
     * Pokračuje v tréningu, ktorý prerušil systém (zabitá appka): ten istý záznam v denníku, ten istý
     * plán, od prvej neodcvičenej série. Začne pozastavený - človek pri návrate ešte nestojí na podložke.
     */
    fun obnovRozrobeny() {
        if (spusteny || treningId > 0) return
        spusteny = true
        spustiMotor()
        viewModelScope.launch {
            val r = RozrobenyUlozisko.nacitaj(repo) ?: run {
                _zavri.value = true
                return@launch
            }
            hlavnyId = r.hlavnyId
            minutyTreningu = r.minuty
            otazkaHlavneho = repo.obmedzenia(hlavnyId).firstNotNullOfOrNull { it.otazkaPoSerii }
            jeSablona = r.jeSablona
            styl = r.styl
            bloky = r.bloky
            poradieSerie = r.poradieSerie
            popisane += r.popisane
            povodne += r.povodne
            _partner.value = r.partner
            _partnerZapis.value = r.partnerZapis
            _kroky.value = r.kroky
            celeNaCas = jeCeleNaCas(r.kroky)
            r.deti.forEach { zapojDieta(it) }
            _detsky.value = _detsky.value?.let {
                it.copy(labky = r.labky, spravene = r.detiSpravili, zvieraDnes = r.zvieraDnes, moznosti = vyberDvoch(r.detiSpravili))
            }
            repo.vynechajMedzeru(r.treningId, System.currentTimeMillis() - r.ulozeneMs)
            val serie = repo.denik.serieTreningu(r.treningId)
            _zaciatok.value = repo.denik.trening(r.treningId)?.zaciatok ?: System.currentTimeMillis()
            treningId = r.treningId
            // Nezodpovedaná otázka na telo patrí k poslednej zapísanej sérii hlavného.
            val posledna = serie.lastOrNull { it.ucastnikId == hlavnyId && !it.preskocena }
            if (r.otazkaPriznaku != null && posledna != null) {
                poslednyZapisHlavneho = CompletableDeferred(posledna.id)
                _otazkaPriznaku.value = r.otazkaPriznaku
            }
            repo.prefs.beziaciTreningId = r.treningId
            obnovNaPridanie()
            spustiSluzbu()
            if (r.stav == StavPrehravaca.OTAZKA || r.stav == StavPrehravaca.DOPLNENIE || r.stav == StavPrehravaca.PRIDAT) {
                // Tieto obrazovky samy čakajú na odpoveď - ukážu sa hneď, nič na nich neubieha.
                _index.value = r.index
                val nicNaDoplnenie = _partnerZapis.value == null && _otazkaPriznaku.value == null
                _stav.value = if (r.stav == StavPrehravaca.DOPLNENIE && nicNaDoplnenie) StavPrehravaca.PRIDAT else r.stav
            } else {
                zacniPauzu(r.index, Pravidla.PRIPRAV_SA_S)
                _obnoveny.value = true
                pozastav()
            }
        }
    }

    private fun jeCeleNaCas(kroky: List<KrokTreningu>) =
        kroky.all { it.blok !in BLOKY_S_VYKONOM + Blok.KRUH || it.jeNaCas() }

    /** Kde tréning práve je - pre pokračovanie po zabití appky. null = nič nebeží. */
    private fun rozrobeny(): RozrobenyTrening? {
        val stav = _stav.value
        if (treningId <= 0 || _kroky.value.isEmpty() || stav !in STAVY_TRENINGU) return null
        val d = _detsky.value
        return RozrobenyTrening(
            treningId = treningId,
            ulozeneMs = System.currentTimeMillis(),
            stav = stav,
            index = _index.value.coerceIn(_kroky.value.indices),
            kroky = _kroky.value,
            bloky = bloky,
            hlavnyId = hlavnyId,
            minuty = minutyTreningu,
            styl = styl,
            jeSablona = jeSablona,
            poradieSerie = poradieSerie,
            partner = _partner.value,
            partnerZapis = _partnerZapis.value,
            otazkaPriznaku = _otazkaPriznaku.value,
            deti = d?.deti.orEmpty(),
            labky = d?.labky ?: 0,
            detiSpravili = d?.spravene.orEmpty(),
            zvieraDnes = d?.zvieraDnes ?: false,
            popisane = popisane.toSet(),
            povodne = povodne.toMap(),
        )
    }

    fun spusti(minuty: Int, dietaId: Long, dospelyId: Long = -1, hlavny: Long = 0, vlastnyId: Long = -1) =
        spusti(minuty, listOf(dietaId).filter { it > 0 }, dospelyId, hlavny, vlastnyId)

    /** [detiIds] = deti, ktoré cvičia spolu (spoločné detské kolo); prázdne = bez detí. */
    fun spusti(minuty: Int, detiIds: List<Long>, dospelyId: Long = -1, hlavny: Long = 0, vlastnyId: Long = -1) {
        // Poistka: po otočení obrazovky sa LaunchedEffect spustí znova. Tréning sa nesmie založiť
        // druhýkrát - ani počas načítania, ani na súhrne (vtedy je treningId už -1).
        if (spusteny || treningId > 0) return
        spusteny = true
        spustiMotor()
        viewModelScope.launch {
            // Neexistujúci (medzičasom zmazaný) dospelý nesmie viesť tréning - vtedy vedieš ty.
            hlavnyId = if (hlavny > 0 && repo.ucastnik(hlavny) != null) hlavny else 0L
            minutyTreningu = minuty
            otazkaHlavneho = repo.obmedzenia(hlavnyId).firstNotNullOfOrNull { it.otazkaPoSerii }
            // Vlastný tréning (šablóna) má presne svoje cviky; inak plán zostaví engine.
            val sablona = if (vlastnyId > 0) repo.vlastnyPlan(vlastnyId, hlavnyId) else null
            jeSablona = sablona != null
            val plan = sablona ?: repo.zostavPlan(minuty, hlavnyId)
            bloky = plan.bloky
            styl = if (sablona != null) StylTreningu.z(repo.vlastnyTrening(vlastnyId)?.styl) else repo.prefs.nastavenieTreningu.styl

            // Druhý dospelý: plán ZLADENÝ s hlavným (ten istý rebrík na jeho stupni, inak šetrná
            // náhrada) - položka na tom istom mieste bloku. Chýbajúca = v tom kroku nič.
            val druhy = repo.ucastnik(dospelyId)?.takeIf { dospelyId > 0 && dospelyId != hlavnyId }
            val partnerovePodlaBloku: Map<Blok, List<PlanPolozka?>> = if (druhy != null) {
                _partner.value = PartnerStopa(
                    ucastnikId = druhy.id,
                    meno = druhy.meno,
                    farba = druhy.farba,
                    otazka = repo.obmedzenia(druhy.id).firstNotNullOfOrNull { it.otazkaPoSerii },
                )
                repo.zostavPlanPartnera(minuty, druhy.id, plan).bloky
            } else {
                emptyMap()
            }

            // Poradie sérií (páry, kruh) určuje Rozvrh - ten istý, z ktorého ráta odhad času Domov.
            val zoznam = plan.bloky.flatMap { blok ->
                val partnerove = partnerovePodlaBloku[blok.blok].orEmpty()
                Rozvrh.kroky(blok).map { k ->
                    // Rozvrh berie položky plánu priamo - poloha v bloku = poloha jeho položky.
                    val miesto = blok.polozky.indexOfFirst { it === k.polozka }
                    val jeho = partnerove.getOrNull(miesto)
                    KrokTreningu(
                        blok = k.blok,
                        polozka = k.polozka,
                        cisloSerie = k.cisloSerie,
                        zoSerii = k.zoSerii,
                        partner = jeho?.let { PartnerKrok(it, minOf(k.cisloSerie, it.serie), it.serie) },
                        pauzaPoS = k.pauzaPoS,
                        miesto = miesto,
                    )
                }
            }
            _kroky.value = zoznam
            if (zoznam.isEmpty()) {
                _stav.value = StavPrehravaca.PRAZDNY
                return@launch
            }

            val rodinny = detiIds.isNotEmpty()
            detiIds.forEach { zapojDieta(it) }
            _zaciatok.value = System.currentTimeMillis()
            celeNaCas = jeCeleNaCas(zoznam)
            treningId = repo.zacniTrening(minuty, rodinny = rodinny, deload = plan.deload)
            obnovNaPridanie()
            spustiSluzbu()
            // Krátke „priprav sa" pred prvým cvikom - stihne sa predstaviť a človek sa postaví.
            zacniPauzu(0, Pravidla.PRIPRAV_SA_S)
        }
    }

    private fun zacniPauzu(dalsiIndex: Int, sekundy: Int) {
        _stav.value = StavPrehravaca.PAUZA
        _celkomOdpoctu.value = sekundy * 1000L
        _koniecOdpoctu.value = SystemClock.elapsedRealtime() + sekundy * 1000L
        _index.value = dalsiIndex
        // Len pri skutočnej pauze - krátky prechod (kruh, „priprav sa") je na povel prikrátky.
        if (sekundy >= 30) pocuvajVPauze()
    }

    // ------------------------------------------------------------ hlas a odpočet

    /** Čo práve beží - číta sa naraz, aby sa nikdy nespojil nový stav so starým krokom. */
    private data class Beh(val stav: StavPrehravaca, val index: Int, val koniec: Long = 0L, val pozastavene: Boolean = false)

    /**
     * Odpočet a hlásenia bežia v modeli, nie na obrazovke: obrazovka na pozadí (zhasnutý displej,
     * iná appka) stav nesleduje a ďalší odpočet by sa nespustil - pri tréningu na čas by všetko
     * stíchlo po prvej sérii. Dispatchers.Main (nie immediate) zaručí, že sa zmena stavu, kroku
     * a konca odpočtu spracuje až celá.
     */
    private fun spustiMotor() {
        viewModelScope.launch(Dispatchers.Main) {
            merge(_stav, _index).map { Beh(_stav.value, _index.value) }
                .distinctUntilChanged()
                .collectLatest { ohlas(it.stav, it.index) }
        }
        viewModelScope.launch(Dispatchers.Main) {
            merge(_stav, _index, _koniecOdpoctu, _pozastavene)
                .map { Beh(_stav.value, _index.value, _koniecOdpoctu.value, _pozastavene.value) }
                .distinctUntilChanged()
                .collectLatest { odpocitavaj(it) }
        }
        viewModelScope.launch(Dispatchers.Main) {
            merge(_partnerKoniec, _pozastavene).map { _partnerKoniec.value to _pozastavene.value }
                .distinctUntilChanged()
                .collectLatest { (koniec, stoji) -> odpocitavajPartnera(koniec, stoji) }
        }
        viewModelScope.launch(Dispatchers.Main) {
            // Po každom kroku sa zapíše, kde tréning je - keby systém appku zabil, dá sa pokračovať.
            merge(_stav, _index, _kroky, _partner, _partnerZapis, _detsky, _otazkaPriznaku, _pozastavene)
                .conflate()
                .collect {
                    // Najprv denník, až potom súbor - ten nesmie tvrdiť viac, než je naozaj zapísané.
                    while (zapisy.any { it.isActive }) zapisy.toList().joinAll()
                    rozrobeny()?.let { RozrobenyUlozisko.uloz(repo, it) }
                }
        }
        viewModelScope.launch(Dispatchers.Main) {
            // Oznámenie ukazuje, čo práve beží aj s odpočtom - pauzu vidno aj na zamknutej obrazovke.
            merge(_stav, _index, _kroky, _koniecOdpoctu, _pozastavene).conflate().collect {
                if (sluzbaBezi) oznamenie()?.let { TreningService.aktualizuj(app, it) }
            }
        }
        viewModelScope.launch(Dispatchers.Main) {
            // Zvoní telefón: tréning počká, inak by série dobehli bez teba a zapísali sa ako hotové.
            while (true) {
                delay(1000)
                if (!_pozastavene.value && hlas.prebiehaHovor) pozastav()
            }
        }
    }

    private fun oznamenie(): TreningService.Obsah? {
        val k = _kroky.value.getOrNull(_index.value) ?: return null
        val seria = if (k.zoSerii > 1) " · ${if (k.blok == Blok.KRUH) "kolo" else "séria"} ${k.cisloSerie} z ${k.zoSerii}" else ""
        val koniec = _koniecOdpoctu.value.takeIf { it > SystemClock.elapsedRealtime() }
        return when {
            _pozastavene.value -> TreningService.Obsah("Pozastavené", k.polozka.cvik.nazov + seria)
            _stav.value == StavPrehravaca.PAUZA -> TreningService.Obsah("Pauza", "Ďalej: ${k.polozka.cvik.nazov}$seria", koniec)
            _stav.value == StavPrehravaca.CVICENIE -> TreningService.Obsah(k.polozka.cvik.nazov, napisDavku(k.polozka) + seria, koniec)
            _stav.value == StavPrehravaca.OTAZKA -> TreningService.Obsah(k.polozka.cvik.nazov, "Koľko si mal ešte v sebe?")
            _stav.value == StavPrehravaca.PRIDAT || _stav.value == StavPrehravaca.DOPLNENIE ->
                TreningService.Obsah("Plán je hotový", "Otvor appku a ukonči tréning.")
            else -> null
        }
    }

    /** Hlas pri zmene cviku - názov + dávka. Bez pozerania na displej. */
    private suspend fun ohlas(stav: StavPrehravaca, index: Int) {
        val k = _kroky.value.getOrNull(index) ?: return
        when (stav) {
            StavPrehravaca.CVICENIE -> {
                val seria = if (k.zoSerii > 1) {
                    if (k.blok == Blok.KRUH) "Kolo ${k.cisloSerie} z ${k.zoSerii}. " else "Séria ${k.cisloSerie} z ${k.zoSerii}. "
                } else {
                    ""
                }
                // Krátky popis, ako sa cvik robí - raz na cvik (nie pri každej sérii), dá sa vypnúť.
                val popis = popisCviku(this, k.polozka.cvik)
                // Druhý dospelý počuje svoj cvik a dávku hneď za tvojím.
                val druhy = _partner.value?.let { p ->
                    k.partner?.let { pk ->
                        if (pk.polozka.cvik.id == k.polozka.cvik.id) {
                            " ${p.meno} tiež, ${povedzDavku(pk.polozka)}."
                        } else {
                            " ${p.meno}: ${pk.polozka.cvik.nazov}, ${povedzDavku(pk.polozka)}. ${popisCviku(this, pk.polozka.cvik)}"
                        }
                    }
                }.orEmpty()
                hlas.povedz("$seria${k.polozka.cvik.nazov}. ${povedzDavku(k.polozka)}. $popis$druhy", hlasZapnuty)
            }
            StavPrehravaca.PAUZA -> {
                if (_pozastavene.value) return // obnovený tréning: hlas mlčí, kým sa nepokračuje
                // Krátka pauza (priprav sa, prechod v kruhu): ďalší cvik hneď. Dlhá: najprv oddych,
                // ďalší cvik sa predstaví v polovici (odpočet nižšie), aby nerušil hneď po sérii.
                val kratka = _celkomOdpoctu.value < POLOVICA_PAUZY_OD_MS
                hlas.povedz(if (kratka) "Priprav sa: ${k.polozka.cvik.nazov}." else "Pauza.", hlasZapnuty)
            }
            StavPrehravaca.PRIDAT -> {
                hlas.povedz("Plán je hotový. Ak máš ešte čas, pridaj si niečo.", hlasZapnuty)
                // Tréning na čas sa má dať dokončiť bez jediného ťuknutia.
                if (celeNaCas) {
                    delay(SEKUND_DO_SUHRNU * 1000L)
                    skoncitPoPlane()
                }
            }
            StavPrehravaca.HOTOVO -> {
                hlas.povedz("Hotovo. Dobrá práca.", hlasZapnuty)
                hlas.zavibruj(vibracieZapnute, dlho = true)
            }
            else -> {}
        }
    }

    /**
     * Odpočet výdrže aj pauzy (pípanie 3-2-1, záverečný tón, vibrácia, posun ďalej). Je viazaný
     * na elapsedRealtime (neuteká); pri pozastavení stojí.
     */
    private suspend fun odpocitavaj(beh: Beh) {
        if (beh.pozastavene || beh.koniec <= 0L) return
        val k = _kroky.value.getOrNull(beh.index) ?: return
        val praca = beh.stav == StavPrehravaca.CVICENIE && k.jeNaCas()
        if (!praca && beh.stav != StavPrehravaca.PAUZA) return
        var poslednePipnutie = -1
        val celkomMs = _celkomOdpoctu.value
        val meniStranu = praca && k.polozka.meniStranu()
        // Po pozastavení sa už povedané vety nezopakujú: platí, len ak je ešte pred nimi.
        var polovicaPovedana = beh.koniec - SystemClock.elapsedRealtime() <= celkomMs / 2
        var piatPovedane = beh.koniec - SystemClock.elapsedRealtime() <= 5_500
        while (true) {
            val ms = beh.koniec - SystemClock.elapsedRealtime()
            val s = ((ms + 999) / 1000).toInt().coerceAtLeast(0)
            if (s in 1..3 && s != poslednePipnutie) {
                poslednePipnutie = s
                hlas.pipni(pipanieZapnute)
            }
            if (!polovicaPovedana && ms <= celkomMs / 2 && (celkomMs >= POLOVICA_PAUZY_OD_MS || meniStranu)) {
                polovicaPovedana = true
                if (praca) {
                    // Pri jednostrannom cviku je polovica dôležitá aj bez hlasu - pípne a zavibruje.
                    if (meniStranu) {
                        hlas.pipniKoniec(pipanieZapnute)
                        hlas.zavibruj(vibracieZapnute)
                    }
                    hlas.povedz(if (meniStranu) "Vymeň stranu." else "Polovica.", hlasZapnuty)
                } else {
                    // Predstavenie ďalšieho cviku v polovici pauzy: názov + krátky popis (ak je zapnutý).
                    // Číta sa až teraz - v pauze sa cvik mohol vymeniť.
                    val k = _kroky.value.getOrNull(beh.index) ?: k
                    val druhy = _partner.value?.let { p ->
                        k.partner?.polozka?.cvik?.takeIf { it.id != k.polozka.cvik.id }
                            ?.let { " ${p.meno}: ${it.nazov}. ${popisCviku(this, it)}" }
                    }.orEmpty()
                    hlas.povedz("Ďalej ${k.polozka.cvik.nazov}. ${popisCviku(this, k.polozka.cvik)}$druhy", hlasZapnuty)
                }
            }
            if (praca && !piatPovedane && ms <= 5_500 && celkomMs >= 15_000) {
                piatPovedane = true
                hlas.povedz("Ešte päť.", hlasZapnuty)
            }
            if (ms <= 0) break
            delay(50)
        }
        hlas.pipniKoniec(pipanieZapnute)
        hlas.zavibruj(vibracieZapnute)
        if (praca) hotovoCvicenie() else pauzaSkoncila()
    }

    /** Odpočet druhého dospelého (jeho cvik na čas, tvoj môže byť na počet) - pípne a povie meno. */
    private suspend fun odpocitavajPartnera(koniec: Long, stoji: Boolean) {
        if (stoji || koniec <= 0L) return
        delay((koniec - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
        // Keď ideš na čas aj ty, koniec série už oznámil tvoj odpočet - druhé hlásenie by len rušilo.
        if (_koniecOdpoctu.value <= 0L || _koniecOdpoctu.value - koniec > 1500L) {
            hlas.pipniKoniec(pipanieZapnute)
            _partner.value?.let { hlas.povedzPotom("${it.meno}, hotovo.", hlasZapnuty) }
        }
        partnerDobehol()
    }

    // ------------------------------------------------------------ dospelá vetva

    private fun pripravKrok(i: Int) {
        // Nová séria začína - čo druhý dospelý zapísal k predošlej, je už definitívne.
        potvrdZapisPartnera()
        _otazkaPriznaku.value = null
        poslednyZapisHlavneho = null
        _index.value = i
        val krok = _kroky.value.getOrNull(i) ?: run {
            _stav.value = StavPrehravaca.HOTOVO
            return
        }
        _stav.value = StavPrehravaca.CVICENIE
        val naCas = krok.jeNaCas()
        val ms = krok.sekundOdpoctu() * 1000L
        _celkomOdpoctu.value = if (naCas) ms else 0L
        _koniecOdpoctu.value = if (naCas) SystemClock.elapsedRealtime() + ms else 0L
        val p = krok.partner
        val msP = p?.let { if (it.jeNaCas()) it.sekundOdpoctu() * 1000L else 0L } ?: 0L
        _partnerCelkom.value = msP
        _partnerKoniec.value = if (msP > 0L) SystemClock.elapsedRealtime() + msP else 0L
    }

    /** Odpočet druhého dospelého dobehol (pípne a ohlási obrazovka). */
    fun partnerDobehol() {
        _partnerKoniec.value = 0L
    }

    fun hotovoCvicenie() {
        val krok = _kroky.value.getOrNull(_index.value) ?: return
        _koniecOdpoctu.value = 0L
        _hlasomPocet.value = null
        zacniZapisPartnera(krok)
        if (krok.pytaSaPoSerii()) {
            _stav.value = StavPrehravaca.OTAZKA
            spytajSaHlasomPoSerii(krok)
        } else {
            zapis(krok, krok.polozka.ciel, null)
            dalej()
        }
    }

    fun odpovedRir(rir: Rir, skutocnaHodnota: Int?) {
        pocuvanie?.cancel()
        _hlasovyZapis.value = null
        _hlasomPocet.value = null
        val krok = _kroky.value.getOrNull(_index.value) ?: return
        zapis(krok, skutocnaHodnota ?: krok.polozka.ciel, rir.hodnota)
        dalej()
    }

    /** Počet nastavený ťuknutím - platí aj vtedy, keď sa rezerva povie hlasom. */
    fun nastavPocet(pocet: Int) {
        _hlasomPocet.value = pocet
    }

    /**
     * Iná váha jednoručky od aktuálnej série ďalej (v pauze od tej nasledujúcej). V kruhu sa mení
     * naraz všetkým cvikom - medzi stanovišťami nie je čas prekladať kotúče.
     */
    fun upravZataz(smer: Int) {
        val i = _index.value
        val k = _kroky.value.getOrNull(i) ?: return
        val kg = k.polozka.zatazKg ?: return
        val nova = Zataz.posun(kg, smer, repo.prefs.jednorucky)
        _kroky.value = _kroky.value.mapIndexed { j, x ->
            val tyka = j >= i && x.polozka.zatazKg != null &&
                (x.polozka.cvik.id == k.polozka.cvik.id || (k.blok == Blok.KRUH && x.blok == Blok.KRUH))
            if (tyka) x.copy(polozka = x.polozka.copy(zatazKg = nova)) else x
        }
    }

    /** Váha druhého dospelého: práve dopisovaná séria aj všetky ďalšie toho istého cviku. */
    fun upravZatazPartnera(smer: Int) {
        val z = _partnerZapis.value ?: return
        val kg = z.zatazKg ?: return
        val nova = Zataz.posun(kg, smer, repo.prefs.jednorucky)
        _partnerZapis.value = z.copy(zatazKg = nova)
        _kroky.value = _kroky.value.mapIndexed { j, x ->
            val p = x.partner
            if (j >= _index.value && p != null && p.polozka.cvik.id == z.krok.polozka.cvik.id) {
                x.copy(partner = p.copy(polozka = p.polozka.copy(zatazKg = nova)))
            } else {
                x
            }
        }
    }

    /** Vynechá sériu. V pauze ide o tú nasledujúcu - pauza pri tom beží ďalej. */
    fun preskoc() {
        // Dvojité ťuknutie nesmie vynechať dve série.
        val teraz = SystemClock.elapsedRealtime()
        if (teraz - poslednePreskocenie < 700) return
        poslednePreskocenie = teraz
        val krok = _kroky.value.getOrNull(_index.value) ?: return
        pocuvanie?.cancel()
        val vPauze = _stav.value == StavPrehravaca.PAUZA
        zapis(krok, null, null, preskocena = true)
        // Vynechaná séria sa vynechá obom - druhý dospelý v nej tiež nič nezapisuje.
        krok.partner?.let { p -> zapisPartnera(PartnerZapis(p, krok.blok, p.polozka.ciel, null), preskocena = true) }
        if (vPauze && _index.value < _kroky.value.lastIndex) _index.value += 1 else dalej()
    }

    private fun zapis(krok: KrokTreningu, hodnota: Int?, rir: Int?, preskocena: Boolean = false) {
        val id = treningId
        if (id <= 0) return
        poradieSerie += 1
        val poradie = poradieSerie
        val ucastnik = hlavnyId
        val zapis = viewModelScope.async {
            repo.zapisSeriu(
                treningId = id,
                blok = krok.blok.kluc,
                poradie = poradie,
                cvik = krok.polozka.cvik,
                planHodnota = krok.polozka.ciel,
                skutocnaHodnota = hodnota,
                rir = rir,
                preskocena = preskocena,
                ucastnikId = ucastnik,
                naCasS = krok.polozka.naCasS,
                zatazKg = krok.polozka.zatazKg,
            )
        }
        zapisy += zapis
        val otazka = otazkaHlavneho
        if (!preskocena && otazka != null && krok.blok in BLOKY_S_VYKONOM) {
            poslednyZapisHlavneho = zapis
            _otazkaPriznaku.value = OtazkaPriznaku(nazovCviku = krok.polozka.cvik.nazov, otazka = otazka)
        }
    }

    /** Odpoveď hlavného cvičiaceho na otázku príznaku - dopíše sa k už zapísanej sérii. */
    fun odpovedPriznak(priznak: Boolean) {
        val o = _otazkaPriznaku.value ?: return
        if (o.priznak == priznak) return
        _otazkaPriznaku.value = o.copy(priznak = priznak)
        val zapis = poslednyZapisHlavneho ?: return
        zapisy += viewModelScope.launch { repo.nastavPriznak(zapis.await(), priznak) }
    }

    // ------------------------------------------------------------ druhý dospelý

    /** Po sérii hlavného: rozpracuje zápis druhého dospelého. Rozohriatie a mobilita sa zapíšu hneď podľa plánu. */
    private fun zacniZapisPartnera(krok: KrokTreningu) {
        val p = krok.partner ?: return
        if (_partner.value == null) return
        potvrdZapisPartnera()
        val zapis = PartnerZapis(
            krok = p,
            blok = krok.blok,
            hodnota = p.polozka.ciel,
            // Rezerva sa NEpredvypĺňa: predvolené „1–2" posúvalo partnera v rebríkoch bez jediného
            // ťuknutia, aj v režime panvového dna (revízia 0.11).
            rir = null,
            pytaRezervu = krok.blok in BLOKY_S_REZERVOU && Rozvrh.pytaSaPoSerii(krok.blok, p.polozka),
            pytaPocet = Rozvrh.pytaSaPoSerii(krok.blok, p.polozka),
        )
        // Na čas nie je čo dopisovať - karta ostane len kvôli otázke na telo (panvové dno).
        val maCoPovedat = zapis.pytaPocet || _partner.value?.otazka != null
        if (krok.blok in BLOKY_S_VYKONOM && maCoPovedat) _partnerZapis.value = zapis else zapisPartnera(zapis)
    }

    fun upravPartnera(zmena: (PartnerZapis) -> PartnerZapis) {
        val z = _partnerZapis.value ?: return
        _partnerZapis.value = zmena(z)
    }

    private fun potvrdZapisPartnera() {
        val z = _partnerZapis.value ?: return
        _partnerZapis.value = null
        zapisPartnera(z)
    }

    private fun zapisPartnera(z: PartnerZapis, preskocena: Boolean = false) {
        val p = _partner.value ?: return
        val id = treningId
        if (id <= 0) return
        poradieSerie += 1
        val poradie = poradieSerie
        zapisy += viewModelScope.launch {
            repo.zapisPartnerovu(id, poradie, z, p.ucastnikId, preskocena)
        }
    }

    /** Doplnenie po poslednej sérii je hotové - až teraz súhrn. */
    fun doplnenieHotove() {
        if (_stav.value != StavPrehravaca.DOPLNENIE) return
        potvrdZapisPartnera()
        _otazkaPriznaku.value = null
        _stav.value = StavPrehravaca.PRIDAT
    }

    // ------------------------------------------------------------ „Iný cvik"

    private val _vymena = MutableStateFlow<PonukaVymeny?>(null)
    val vymena = _vymena.asStateFlow()

    /** Čo bolo na mieste pôvodne - k vymenenému cviku sa dá vrátiť. */
    private val povodne = mutableMapOf<Pair<Blok, Int>, PlanPolozka>()

    /** Prvý krok, ktorý ešte nie je odcvičený (po sérii sa čaká len na odpoveď). */
    fun prvyNeodcviceny(): Int = when (_stav.value) {
        StavPrehravaca.OTAZKA, StavPrehravaca.DOPLNENIE, StavPrehravaca.PRIDAT, StavPrehravaca.HOTOVO -> _index.value + 1
        else -> _index.value
    }

    private fun patri(k: KrokTreningu, blok: Blok, miesto: Int, cvikId: String) =
        k.blok == blok && k.miesto == miesto && k.polozka.cvik.id == cvikId

    /** Dá sa tento cvik ešte vymeniť? (aspoň jedna jeho séria je pred nami) */
    fun daSaVymenit(k: KrokTreningu): Boolean =
        _kroky.value.drop(prvyNeodcviceny()).any { patri(it, k.blok, k.miesto, k.polozka.cvik.id) }

    fun ponukniVymenu(k: KrokTreningu) {
        if (!daSaVymenit(k)) return
        val ponuka = PonukaVymeny(k.blok, k.miesto, k.polozka)
        _vymena.value = ponuka
        viewModelScope.launch {
            val pouzite = _kroky.value.map { it.polozka.cvik.id }.toSet()
            // Pôvodný cvik mohol mať pár sérií odcvičených - vrátiť sa k nemu dá, kým nie je na rade inde.
            val predNami = _kroky.value.drop(prvyNeodcviceny()).map { it.polozka.cvik.id }.toSet()
            val povodny = povodne[k.blok to k.miesto]?.takeIf { it.cvik.id !in predNami }
            val nahrady = runCatching { repo.nahrady(hlavnyId, k.blok, k.polozka, pouzite) }.getOrDefault(emptyList())
                .filter { it.polozka.cvik.id != povodny?.cvik?.id }
            // Medzitým sa ponuka mohla zavrieť alebo otvoriť pre iný cvik.
            if (_vymena.value === ponuka) {
                _vymena.value = ponuka.copy(moznosti = listOfNotNull(povodny?.let { Nahrada(it, Nahrada.Druh.POVODNY) }) + nahrady)
            }
        }
    }

    fun zrusVymenu() {
        _vymena.value = null
    }

    /**
     * Vymení cvik vo všetkých sériách, ktoré ešte len prídu; odcvičené ostávajú v denníku pod pôvodným.
     * Rozbehnutá séria sa začne odznova po krátkom „priprav sa" - na nový cvik sa treba postaviť.
     * Druhý dospelý ostáva pri svojom.
     */
    fun vymen(n: Nahrada) {
        val v = _vymena.value ?: return
        _vymena.value = null
        val od = prvyNeodcviceny()
        val stary = v.stary.cvik.id
        fun tyka(j: Int, k: KrokTreningu) = j >= od && patri(k, v.blok, v.miesto, stary)
        if (_kroky.value.withIndex().none { (j, k) -> tyka(j, k) }) return
        val prave = _kroky.value.getOrNull(_index.value)?.let { tyka(_index.value, it) } == true
        povodne.getOrPut(v.blok to v.miesto) { v.stary }
        // V kruhu majú všetky cviky s jednoručkami rovnakú váhu - nie je čas ju prekladať.
        val vahaKruhu = if (v.blok == Blok.KRUH) {
            _kroky.value.filter { it.blok == Blok.KRUH && it.polozka.cvik.id != stary }.mapNotNull { it.polozka.zatazKg }.minOrNull()
        } else {
            null
        }
        val nova = n.polozka.copy(zatazKg = n.polozka.zatazKg?.let { vahaKruhu ?: it })
        fun namiesto(p: PlanPolozka) =
            nova.copy(serie = p.serie, pauzaS = p.pauzaS, par = p.par, prechodS = p.prechodS)
        _kroky.value = _kroky.value.mapIndexed { j, k -> if (tyka(j, k)) k.copy(polozka = namiesto(k.polozka)) else k }
        // Aj v pláne - podľa neho sa zladí dospelý, ktorý sa pridá neskôr.
        bloky = bloky.map { b ->
            if (b.blok != v.blok || b.polozky.getOrNull(v.miesto)?.cvik?.id != stary) b
            else b.copy(polozky = b.polozky.mapIndexed { i, p -> if (i == v.miesto) namiesto(p) else p })
        }
        if (_pozastavene.value) pokracuj()
        when {
            !prave -> hlas.povedz("Vymenené: ${nova.cvik.nazov}.", hlasZapnuty)
            _stav.value == StavPrehravaca.CVICENIE -> {
                _partnerKoniec.value = 0L
                zacniPauzu(_index.value, Pravidla.PRIPRAV_SA_S)
            }
            else -> hlas.povedz("Ďalej ${nova.cvik.nazov}.", hlasZapnuty)
        }
    }

    // ------------------------------------------------------------ „Pridať ešte" a pridanie cvičiaceho

    /**
     * Plán je odcvičený, ale ešte je čas: jeden blok navyše (sila, zručnosť, mobilita) do toho
     * istého tréningu - bez zakladania nového. Druhý dospelý dostane zladený doplnok.
     */
    fun pridajEste(blok: Blok) {
        if (_stav.value != StavPrehravaca.PRIDAT || pridavam) return
        pridavam = true
        viewModelScope.launch {
            // Aj cviky, ktoré si dnes vymenil - bolesť ani chýbajúce náradie sa ku koncu tréningu nezmenili.
            val pouzite = (_kroky.value.map { it.polozka } + povodne.values).flatMap { listOf(it.rebrikId, it.cvik.id) }.toSet()
            val doplnok = repo.doplnok(hlavnyId, blok, pouzite)
            val p = _partner.value
            val jeho = if (doplnok != null && p != null) repo.doplnokPartnera(p.ucastnikId, doplnok) else emptyList()
            pridavam = false
            // Kým sa blok skladal, tréning sa mohol ukončiť - potom sa už nič nepridáva.
            if (_stav.value != StavPrehravaca.PRIDAT) return@launch
            if (doplnok == null) {
                _sprava.value = if (blok == Blok.SKILL) {
                    "Nemáš zvolenú žiadnu zručnosť ako cieľ — pridáš ju v Nastaveniach → Ciele."
                } else {
                    "Teraz neviem nič vhodné pridať."
                }
                return@launch
            }
            // Doplnok sa pripojí k bloku, ktorý v tréningu už je: miesto v bloku tak ostane jednoznačné
            // (výmena cviku aj neskôr pridaný dospelý sa ním riadia).
            val posun = bloky.firstOrNull { it.blok == blok }?.polozky?.size ?: 0
            bloky = if (posun == 0) bloky + doplnok
            else bloky.map { if (it.blok == blok) it.copy(polozky = it.polozky + doplnok.polozky) else it }
            val nove = Rozvrh.kroky(doplnok).map { k ->
                val miesto = doplnok.polozky.indexOfFirst { it === k.polozka }
                KrokTreningu(
                    blok = k.blok,
                    polozka = k.polozka,
                    cisloSerie = k.cisloSerie,
                    zoSerii = k.zoSerii,
                    partner = jeho.getOrNull(miesto)?.let { PartnerKrok(it, minOf(k.cisloSerie, it.serie), it.serie) },
                    pauzaPoS = k.pauzaPoS,
                    miesto = posun + miesto,
                )
            }
            val prvy = _kroky.value.size
            _kroky.value = _kroky.value + nove
            zacniPauzu(prvy, Pravidla.PRIPRAV_SA_S)
        }
    }

    /**
     * Dnešný tréning ako vlastný (šablóna): cviky hlavného v poradí, koľko sérií sa naplánovalo
     * a s akou dávkou. Štýl podľa „Ako dnes" (kruh ostane kruhom).
     */
    fun ulozAkoVlastny(nazov: String) {
        val kroky = _kroky.value.filter { it.blok != Blok.ROZOHRIATIE && it.blok != Blok.MOBILITA }
        if (kroky.isEmpty() || nazov.isBlank()) return
        // Podľa miesta v pláne: pri výmene uprostred sa uloží nový cvik s celým počtom sérií, nie oba.
        val polozky = kroky.groupBy { it.blok to it.miesto }.values.map { serie ->
            val p = serie.last().polozka
            VlastnaPolozka(cvikId = p.cvik.id, serie = serie.size, ciel = p.ciel, naCasS = p.naCasS, pauzaS = p.pauzaS)
        }
        val ulozenyStyl = if (kroky.any { it.blok == Blok.KRUH }) StylTreningu.KRUH else styl
            .takeIf { it != StylTreningu.KRUH } ?: StylTreningu.KLASIKA
        viewModelScope.launch {
            repo.ulozVlastnyTrening(0, nazov.trim(), ulozenyStyl, polozky)
            _sprava.value = "Uložené ako „${nazov.trim()}“ - nájdeš ho na Domove v Moje tréningy."
        }
    }

    /** Ponuka „pridať ešte" odmietnutá - súhrn. */
    fun skoncitPoPlane() {
        if (_stav.value == StavPrehravaca.PRIDAT) ukonci()
    }

    private suspend fun obnovNaPridanie() {
        val p = _partner.value
        val d = _detsky.value
        val dospeli = repo.ucastnici()
            .filter { it.aktivny && it.id != hlavnyId && p == null }
            .map { Pridatelny(it.id, it.meno, it.farba, dieta = false) }
        val deti = repo.denik.deti().filter { d == null || it.id !in d.deti }.map { Pridatelny(it.id, it.meno, it.farba, dieta = true) }
        // Keď vedie dospelý (ty dnes necvičíš), dá sa pridať aj „Ja".
        val ja = if (hlavnyId != 0L && p == null) listOf(Pridatelny(0L, "Ja", 0, dieta = false)) else emptyList()
        _naPridanie.value = ja + dospeli + deti
    }

    /**
     * Pridanie cvičiaceho uprostred tréningu: dospelý dostane plán zladený s tvojím
     * od aktuálneho kroku ďalej, dieťa svoj detský pruh. Už odcvičené sa nemení.
     */
    fun pridaj(kto: Pridatelny) {
        viewModelScope.launch {
            if (kto.dieta) {
                zapojDieta(kto.id)
            } else if (_partner.value == null) {
                val u = if (kto.id == 0L) null else repo.ucastnik(kto.id)
                if (kto.id != 0L && u == null) return@launch
                _partner.value = PartnerStopa(
                    ucastnikId = kto.id,
                    meno = u?.meno ?: "Ja",
                    farba = u?.farba ?: 0xFF2E7D6E.toInt(),
                    otazka = repo.obmedzenia(kto.id).firstNotNullOfOrNull { it.otazkaPoSerii },
                )
                val plan = PlanTreningu(bloky, 0, emptyList(), false)
                val jeho = repo.zostavPlanPartnera(minutyTreningu, kto.id, plan).bloky
                // Od aktuálneho kroku (v pauze je to ten nasledujúci) - odcvičené sa nemení.
                val odKroku = _index.value
                _kroky.value = _kroky.value.mapIndexed { i, k ->
                    if (i < odKroku) {
                        k
                    } else {
                        val p = jeho[k.blok]?.getOrNull(k.miesto)
                        k.copy(partner = p?.let { PartnerKrok(it, minOf(k.cisloSerie, it.serie), it.serie) })
                    }
                }
                hlas.povedzPotom("${_partner.value?.meno} sa pridáva.", hlasZapnuty)
            }
            obnovNaPridanie()
        }
    }

    /**
     * Zapojí dieťa do detského kola. Ďalšie dieťa sa pridá k tým, čo už cvičia - kolo je
     * spoločné (rovnaký výber, odpočet a labka), aby sa deti nestriedali o displej.
     */
    private suspend fun zapojDieta(dietaId: Long) {
        val dieta = repo.denik.deti().firstOrNull { it.id == dietaId } ?: return
        if (detskeCviky.isEmpty()) detskeCviky = repo.katalog.detskeCviky()
        naradieDomu = repo.naradie().map { it.kluc }.toSet()
        val d = _detsky.value
        if (d != null) {
            if (dietaId in d.deti) return
            _detsky.value = d.copy(
                deti = d.deti + dieta.id,
                meno = "${d.meno} a ${dieta.meno}".replace(" a ", ", ").replaceLast(", ", " a "),
                // Odpočet podľa najmladšieho - aby to zvládol aj on.
                vek = minOf(d.vek, dieta.vek),
            )
            // Aj ponúknuté cviky: prvá dvojica bola vybraná ešte podľa staršieho dieťaťa.
            if (d.krok == DetskyKrok.VYBER && dieta.vek < d.vek) {
                _detsky.value = _detsky.value?.copy(moznosti = vyberDvoch(d.spravene))
            }
            if (treningId > 0) repo.oznacRodinny(treningId)
            return
        }
        _detsky.value = DetskyStav(
            dietaId = dieta.id,
            meno = dieta.meno,
            deti = listOf(dieta.id),
            vek = dieta.vek,
        )
        _detsky.value = _detsky.value?.copy(moznosti = vyberDvoch(emptyList()))
        // Dieťa pridané uprostred tréningu: tréning je odteraz rodinný (štatistiky, história).
        if (treningId > 0) repo.oznacRodinny(treningId)
    }

    private fun dalej() {
        val dalsiIndex = _index.value + 1
        val krok = _kroky.value.getOrNull(_index.value)
        val dalsi = _kroky.value.getOrNull(dalsiIndex)
        if (dalsi == null) {
            // Posledná séria: ak ešte niečo čaká na doplnenie, súhrn počká.
            _koniecOdpoctu.value = 0L
            // Posledná séria: ak ešte niečo čaká na doplnenie, ponuka „pridať ešte" a súhrn počkajú.
            _stav.value = if (_partnerZapis.value != null || _otazkaPriznaku.value != null) {
                StavPrehravaca.DOPLNENIE
            } else {
                StavPrehravaca.PRIDAT
            }
            return
        }
        val pauza = krok?.pauzaPoS ?: 0
        if (pauza > 0) zacniPauzu(dalsiIndex, pauza) else pripravKrok(dalsiIndex)
    }

    fun pauzaSkoncila() {
        _koniecOdpoctu.value = 0L
        pripravKrok(_index.value)
    }

    /**
     * −15 s / +15 s v pauze medzi sériami. Skrátenie pod nulu pauzu ukončí - odpočet to zistí sám,
     * zapípa a pokračuje ako pri bežnom konci pauzy.
     */
    fun upravPauzu(deltaS: Int) {
        if (_stav.value != StavPrehravaca.PAUZA || _pozastavene.value) return
        val koniec = _koniecOdpoctu.value
        if (koniec <= 0L) return
        val teraz = SystemClock.elapsedRealtime()
        val novyKoniec = (koniec + deltaS * 1000L).coerceAtLeast(teraz)
        _celkomOdpoctu.value = (_celkomOdpoctu.value + deltaS * 1000L)
            .coerceAtLeast(novyKoniec - teraz)
            .coerceAtLeast(1L)
        _koniecOdpoctu.value = novyKoniec
    }

    /** Pozastaví tréning: odpočet zamrzne na zostávajúcom čase, nič neubúda. */
    fun pozastav() {
        if (_pozastavene.value) return
        val s = _stav.value
        if (s != StavPrehravaca.CVICENIE && s != StavPrehravaca.OTAZKA && s != StavPrehravaca.PAUZA &&
            s != StavPrehravaca.DOPLNENIE
        ) return
        val koniec = _koniecOdpoctu.value
        _zostatokPozastaveny.value = if (koniec > 0L) {
            (koniec - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        } else {
            0L
        }
        val koniecP = _partnerKoniec.value
        partnerZostatokPozastaveny = if (koniecP > 0L) (koniecP - SystemClock.elapsedRealtime()).coerceAtLeast(1L) else 0L
        _pozastavene.value = true
    }

    /** Pokračovanie po pozastavení - odpočet beží od zamrznutého zostatku. */
    fun pokracuj() {
        if (!_pozastavene.value) return
        if (_koniecOdpoctu.value > 0L) {
            _koniecOdpoctu.value = SystemClock.elapsedRealtime() + _zostatokPozastaveny.value
        }
        if (_partnerKoniec.value > 0L && partnerZostatokPozastaveny > 0L) {
            _partnerKoniec.value = SystemClock.elapsedRealtime() + partnerZostatokPozastaveny
        }
        partnerZostatokPozastaveny = 0L
        _zostatokPozastaveny.value = 0L
        _pozastavene.value = false
        _obnoveny.value = false
    }

    /**
     * „Nevládzem": z každého cviku, ktorý ešte len príde, ostane jedna séria. Rozbehnutá séria
     * ani pauza sa nemenia. Ten istý cvik v inom bloku (napr. rozohriatie) sa nepočíta ako opakovanie.
     */
    fun skrat() {
        val i = _index.value
        val hotove = if (_stav.value == StavPrehravaca.PAUZA) _kroky.value.take(i) else _kroky.value.take(i + 1)
        val videne = mutableSetOf<Pair<Blok, String>>()
        if (_stav.value != StavPrehravaca.PAUZA) hotove.lastOrNull()?.let { videne += it.blok to it.polozka.cvik.id }
        _kroky.value = hotove + _kroky.value.drop(hotove.size).filter { videne.add(it.blok to it.polozka.cvik.id) }
    }

    fun ukonci() {
        detskyOdpocet?.cancel()
        val id = treningId
        // Rozpracovaný zápis druhého dospelého sa pri ukončení neztratí.
        potvrdZapisPartnera()
        _otazkaPriznaku.value = null
        zastavSluzbu()
        _pozastavene.value = false
        _zostatokPozastaveny.value = 0L
        _stav.value = StavPrehravaca.HOTOVO
        if (id <= 0) return
        val d = _detsky.value
        val druhy = _partner.value
        val hlavny = hlavnyId
        val cakajuceZapisy = zapisy.toList()
        viewModelScope.launch {
            // Posledná séria sa mohla ešte zapisovať - vyhodnotenie postupov ju musí vidieť.
            cakajuceZapisy.joinAll()
            // Len čítanie: stupne PRED vyhodnotením, aby súhrn vedel povedať smer (vyššie / nižšie).
            val urovnePred = repo.urovne(hlavny)
            val urovnePredPartnera = druhy?.let { repo.urovne(it.ucastnikId) }.orEmpty()
            // Postupy sa vyhodnotia JEDINÝ raz, v ukonciTrening (druhé volanie posúvalo o ďalší stupeň).
            val vsetkyPostupy = repo.ukonciTrening(
                id, pocitPo = null, zachovajPrazdny = d != null && d.labky > 0, nehodnotit = nedocvicene(_kroky.value, hlavny),
            )
            if (d != null) {
                d.deti.forEach { dieta ->
                    repo.denik.ulozUcast(UcastEntity(treningId = id, dietaId = dieta, splneneKroky = d.labky))
                }
            }
            suspend fun popisPostupov(ucastnikId: Long, pred: Map<String, Int>, tykanie: Boolean) =
                vsetkyPostupy.filter { it.ucastnikId == ucastnikId }.mapNotNull { p ->
                    val rebrikId = p.rebrikId
                    val uroven = p.uroven
                    val r = repo.katalog.rebrik(rebrikId) ?: return@mapNotNull null
                    val cvik = repo.katalog.cvik(rebrikId, uroven)
                    val vyssie = uroven > (pred[rebrikId] ?: 1)
                    val veta = when {
                        tykanie && vyssie -> "postupuješ na stupeň $uroven"
                        tykanie -> "vraciaš sa na stupeň $uroven"
                        vyssie -> "postup na stupeň $uroven"
                        else -> "návrat na stupeň $uroven"
                    }
                    PrehravacPostup(
                        text = "${r.nazov}: $veta" + (cvik?.let { " — ${it.nazov}" } ?: ""),
                        vyssie = vyssie,
                    )
                }
            val postupy = popisPostupov(hlavny, urovnePred, tykanie = true)
            // Pre každý silový cvik a zručnosť: čo si spravil a koľko bude nabudúce (dvojitá progresia).
            val nabuduce = if (jeSablona) emptyList() else repo.denik.serieTreningu(id)
                .filter { it.ucastnikId == hlavny && (it.blok == "sila" || it.blok == "skill") && !it.preskocena && it.skutocnaHodnota != null }
                // Na čas sa počet nezisťoval - o ďalšej dávke niet čo povedať.
                .filter { it.rir != null }
                .groupBy { it.cvikId }
                .mapNotNull { (cvikId, serie) ->
                    val cvik = repo.katalog.cvik(cvikId) ?: return@mapNotNull null
                    // Postúpil v rebríku - nabudúce iný cvik, to povie karta „Rebríky".
                    if (vsetkyPostupy.any { it.ucastnikId == hlavny && it.rebrikId == cvik.rebrikId }) return@mapNotNull null
                    val dalsi = Pravidla.dalsiCiel(cvik, serie, serie.maxOf { it.planHodnota })
                    val j = if (cvik.meranie == "vydrz") " s" else ""
                    val rezerva = serie.mapNotNull { it.rir }.maxOrNull()?.let { r -> Rir.z(r).popis.lowercase() }
                    val kg = serie.lastOrNull { it.zatazKg != null }?.zatazKg
                    val kgDalej = kg?.let { repo.prefs.zataz(hlavny, cvikId) }
                    val nabuduceText = when {
                        kg == null || kgDalej == null -> "$dalsi$j"
                        kgDalej > kg -> "${formatujKilogramy(kgDalej)}, od ${cvik.cielMin}$j"
                        else -> "${formatujKilogramy(kgDalej)}, $dalsi$j"
                    }
                    "${cvik.nazov}: ${serie.joinToString(" · ") { "${it.skutocnaHodnota}" }}$j" +
                        (kg?.let { " (${formatujKilogramy(it)})" } ?: "") +
                        (rezerva?.let { ", $it" } ?: "") + " → nabudúce $nabuduceText"
                }

            // Série hlavného cvičiaceho - rovnako ako postupy a rekordy.
            val vsetkySerie = repo.denik.serieTreningu(id)
            val odcvicene = vsetkySerie
                .filter { !it.preskocena && it.skutocnaHodnota != null && it.ucastnikId == hlavny }
            val trening = repo.denik.trening(id)
            val trvanie = trening?.let { (it.koniec ?: System.currentTimeMillis()) - it.zaciatok } ?: 0L
            // Rekordy sú len ozdoba súhrnu - chyba pri ich výpočte nesmie zhodiť koniec tréningu.
            val rekordy = runCatching { repo.rekordyTreningu(id, hlavny) }.getOrDefault(emptyList())
            val suhrnPartnera = druhy?.let { p ->
                SuhrnPartnera(
                    meno = p.meno,
                    farba = p.farba,
                    serie = vsetkySerie.count { !it.preskocena && it.skutocnaHodnota != null && it.ucastnikId == p.ucastnikId },
                    rekordy = runCatching { repo.rekordyTreningu(id, p.ucastnikId) }.getOrDefault(emptyList()),
                    postupy = popisPostupov(p.ucastnikId, urovnePredPartnera, tykanie = false),
                )
            }
            _suhrn.value = PrehravacSuhrn(
                trvanieMs = trvanie.coerceAtLeast(0L),
                serie = odcvicene.size,
                opakovania = odcvicene
                    .filter { Meranie.z(it.meranie) == Meranie.OPAKOVANIA }
                    .sumOf { it.skutocnaHodnota ?: 0 },
                sekundyVydrzi = odcvicene
                    .filter { Meranie.z(it.meranie) == Meranie.VYDRZ }
                    .sumOf { it.skutocnaHodnota ?: 0 },
                sekundyNaCas = odcvicene.filter { Meranie.z(it.meranie) == Meranie.CAS }.sumOf { it.skutocnaHodnota ?: 0 },
                zatazenie = Zatazenie.zoSerii(
                    odcvicene.filter { it.blok != Blok.ROZOHRIATIE.kluc && it.blok != Blok.MOBILITA.kluc }.map { it.partie to 1 }
                ),
                rekordy = rekordy,
                postupy = postupy,
                nabuduce = nabuduce,
                naCas = rebrikyNaCas(hlavny, odcvicene.map { it.rebrikId }.toSet()),
                partner = suhrnPartnera?.takeIf { it.serie > 0 || it.postupy.isNotEmpty() },
            )
            RozrobenyUlozisko.zmaz(repo)
            (app as? CvicimeApp)?.naPozadi {
                TyzdenWidget.obnov(app)
                SuboryZaloh.autoAkTreba(app, repo)
            }
        }
        treningId = -1
    }

    /**
     * Rebríky, ktoré sa dnes cvičili na čas a dajú sa posunúť. Bez otázok appka nevie, či bol cvik
     * ľahký - v súhrne sa to dá povedať jedným ťuknutím, ale nemusí.
     */
    private suspend fun rebrikyNaCas(hlavny: Long, odcvicene: Set<String>): List<RebrikNaCas> {
        val urovne = repo.urovne(hlavny)
        return _kroky.value
            .filter { it.polozka.rebrikId in odcvicene }
            .filter { it.jeNaCas() && !it.pytaSaPoSerii() && it.blok in BLOKY_S_VYKONOM + Blok.KRUH }
            .map { it.polozka.rebrikId }
            .distinct()
            .mapNotNull { id ->
                if (id == REBRIK_PANVOVE_DNO) return@mapNotNull null
                val r = repo.katalog.rebrik(id) ?: return@mapNotNull null
                if (r.skupina == "rozohriatie") return@mapNotNull null
                val max = repo.katalog.maxUroven(id) ?: return@mapNotNull null
                val uroven = urovne[id] ?: 1
                // Mimo kruhu (tam je váha spoločná a zámerne nízka) sa pri jednoručkách pridáva váha.
                val p = _kroky.value.firstOrNull { it.polozka.rebrikId == id && it.blok != Blok.KRUH }?.polozka
                val kg = p?.zatazKg
                val viac = kg?.let { Zataz.posun(it, 1, repo.prefs.jednorucky) }
                if (kg != null && viac != null && viac > kg) {
                    return@mapNotNull RebrikNaCas(id, r.nazov, uroven, cvikId = p.cvik.id, kg = kg, kgViac = viac)
                }
                RebrikNaCas(id, r.nazov, uroven).takeIf { uroven < max }
            }
    }

    /** „Bolo ľahké" v súhrne: o stupeň vyššie, druhé ťuknutie to vráti. */
    fun prepniLahke(rebrikId: String) {
        val s = _suhrn.value ?: return
        val r = s.naCas.firstOrNull { it.rebrikId == rebrikId } ?: return
        val nove = r.copy(posunute = !r.posunute)
        _suhrn.value = s.copy(naCas = s.naCas.map { if (it.rebrikId == rebrikId) nove else it })
        val kto = hlavnyId
        val kg = if (nove.posunute) r.kgViac else r.kg
        if (r.cvikId != null && kg != null) {
            repo.prefs.ulozZataz(kto, r.cvikId, kg)
        } else {
            viewModelScope.launch { repo.nastavUroven(rebrikId, r.uroven + if (nove.posunute) 1 else 0, kto) }
        }
    }

    // ------------------------------------------------------------ detská vetva

    /** Náradie domácnosti - detské cviky na hrazde sa bez hrazdy neponúkajú. */
    private var naradieDomu: Set<String> = emptySet()

    /**
     * Dve možnosti pre dieťa: len cviky primerané veku najmladšieho v kole (minVek z katalógu)
     * a s náradím, ktoré doma je. Dvojročnému sa neponúkne plameniak so zavretými očami.
     */
    private fun vyberDvoch(uzSpravene: List<String>): List<CvikEntity> {
        val vek = _detsky.value?.vek ?: 99
        val vhodne = detskeCviky.filter { c ->
            c.minVek <= vek && c.naradie.split(",").map { it.trim() }.filter { it.isNotBlank() && it != "ziadne" }
                .all { it in naradieDomu }
        }.ifEmpty { detskeCviky }
        val kandidati = vhodne.filter { it.id !in uzSpravene }
        return (kandidati.ifEmpty { vhodne }).shuffled().take(2)
    }

    private var detskyOdpocet: Job? = null

    /**
     * Dieťa si vybralo - appka ráta za neho: „3, 2, 1" nahlas, potom odpočet podľa veku
     * a na konci sama pripíše labku. Nikto dospelý nemusí nič ťukať (spätná väzba z tréningu).
     * „Spravené" ostáva na skoršie ukončenie.
     */
    fun dietaVybralo(cvik: CvikEntity) {
        val d = _detsky.value ?: return
        _detsky.value = d.copy(krok = DetskyKrok.CVICI, aktualny = cvik, priprava = 3, koniecMs = 0L, celkomMs = 0L)
        detskyOdpocet?.cancel()
        detskyOdpocet = viewModelScope.launch {
            // Najprv celý pokyn, až potom odpočet - inak by dieťa počulo „3" pred názvom cviku.
            val pokyn = cvik.cue.split("|").firstOrNull { it.isNotBlank() }?.trim().orEmpty()
            hlas.povedzAPockaj("${cvik.nazov}. $pokyn", hlasZapnuty, prerus = false)
            for (i in 3 downTo 1) {
                cakajNaPokracovanie()
                _detsky.value = _detsky.value?.copy(priprava = i)
                hlas.povedzPotom("$i", hlasZapnuty)
                hlas.pipni(pipanieZapnute)
                delay(1000)
            }
            val ms = (_detsky.value ?: return@launch).sekundCviku() * 1000L
            var zostava = ms
            _detsky.value = _detsky.value?.copy(priprava = 0, koniecMs = SystemClock.elapsedRealtime() + ms, celkomMs = ms)
            hlas.povedzPotom("Štart!", hlasZapnuty)
            while (zostava > 0) {
                if (_pozastavene.value) {
                    // Pozastavený tréning = aj detský odpočet stojí.
                    cakajNaPokracovanie()
                    _detsky.value = _detsky.value?.copy(koniecMs = SystemClock.elapsedRealtime() + zostava)
                }
                delay(100)
                val koniec = _detsky.value?.koniecMs ?: return@launch
                zostava = koniec - SystemClock.elapsedRealtime()
            }
            hlas.pipniKoniec(pipanieZapnute)
            zapisLabku()
        }
    }

    private suspend fun cakajNaPokracovanie() {
        while (_pozastavene.value) delay(100)
    }

    /**
     * Dieťa cvik spravilo - labka pribúda za POKUS, nie za výkon.
     * Po tretej labke sa odomkne zviera JEDNÉHO z cvikov, ktoré dieťa reálne robilo -
     * náhodné a vopred neprezradené (Lepperov efekt: očakávaná odmena škodí, nečakaná nie).
     */
    /** Ťuk „Spravené" - aj počas odpočtu (ten sa zruší, aby nepripísal druhú labku). */
    fun dietaSpravilo() {
        detskyOdpocet?.cancel()
        detskyOdpocet = null
        zapisLabku()
    }

    /** Kým sa losuje zviera (číta sa databáza), druhé ťuknutie nesmie pripísať ďalšiu labku a zviera. */
    private var losujeZviera = false

    private fun zapisLabku() {
        if (losujeZviera) return
        val d = _detsky.value ?: return
        val cvik = d.aktualny ?: return
        val spravene = d.spravene + cvik.id
        // Labky sa počítajú aj po treťej („Ešte!"), zviera je však len jedno na tréning.
        val labky = d.labky + 1

        if (labky >= 3 && !d.zvieraDnes) {
            losujeZviera = true
            viewModelScope.launch {
                // Zviera, ktoré ešte nemá aspoň jedno z detí kola - odomkne sa každému, kto ho nemá.
                val majuVsetky = d.deti.map { dieta -> repo.denik.zvierataDietata(dieta).map { it.zvieraKluc }.toSet() }
                val kandidati = spravene
                    .mapNotNull { id -> detskeCviky.firstOrNull { it.id == id }?.zviera }
                    .filter { z -> majuVsetky.any { z !in it } }
                    .distinct()
                val zviera = kandidati.shuffled().firstOrNull()?.let { Zvierata.podla(it) }
                if (zviera != null) {
                    d.deti.forEachIndexed { i, dieta -> if (zviera.kluc !in majuVsetky[i]) repo.odomkniZviera(dieta, zviera.kluc) }
                }
                losujeZviera = false
                // Z aktuálneho stavu - medzitým sa mohlo pridať ďalšie dieťa.
                _detsky.value = (_detsky.value ?: d).copy(
                    krok = if (zviera != null) DetskyKrok.ODHALENIE else DetskyKrok.HOTOVO,
                    labky = labky,
                    spravene = spravene,
                    odhalene = zviera,
                    aktualny = null,
                    zvieraDnes = true,
                )
            }
        } else {
            _detsky.value = d.copy(
                krok = DetskyKrok.VYBER,
                labky = labky,
                spravene = spravene,
                moznosti = vyberDvoch(spravene),
                aktualny = null,
                priprava = 0,
                koniecMs = 0L,
            )
        }
    }

    fun odhalenieVidene() {
        _detsky.value = _detsky.value?.copy(krok = DetskyKrok.HOTOVO, odhalene = null)
    }

    /** „Ešte!" - dieťa chce cvičiť ďalej. Labky pribúdajú, ďalšie zviera dnes už nie. */
    fun dietaPokracuje() {
        val d = _detsky.value ?: return
        _detsky.value = d.copy(krok = DetskyKrok.VYBER, moznosti = vyberDvoch(d.spravene), aktualny = null)
    }
}

// ================================================================ obrazovka

/** Čo obrazovka práve ukazuje - kľúč prechodu (iný kľúč = iný krok = animovaný prechod). */
private data class PrehravacKluc(
    val stav: StavPrehravaca,
    val index: Int,
    val cvikId: String?,
    val seria: Int,
)

/** Všetky premenlivé údaje kroku naraz - odchádzajúci krok si ich počas animácie drží zmrazené. */
private data class PrehravacObraz(
    val stav: StavPrehravaca,
    val index: Int,
    val krok: KrokTreningu?,
    val koniec: Long,
    val celkom: Long,
    val pozastavene: Boolean,
    val zostatokPozastaveny: Long,
    val detsky: DetskyStav?,
    val suhrn: PrehravacSuhrn?,
    val partner: PartnerStopa?,
    val partnerZapis: PartnerZapis?,
    val otazkaPriznaku: OtazkaPriznaku?,
    val partnerKoniec: Long = 0L,
    val partnerCelkom: Long = 0L,
)

private class PrehravacDrzak<T>(var hodnota: T)

private fun KrokTreningu.jeVydrz() = Meranie.z(polozka.cvik.meranie) == Meranie.VYDRZ

/** Dávka nahlas: „40 sekúnd, v polovici vymeň stranu", „3 opakovania na každú stranu". */
private fun povedzDavku(p: PlanPolozka): String = when {
    p.jeNaCas() -> {
        val s = p.sekundOdpoctu()
        "$s ${sklonuj(s, "sekunda", "sekundy", "sekúnd")}" + if (p.meniStranu()) ", v polovici vymeň stranu" else ""
    }
    Meranie.z(p.cvik.meranie) == Meranie.VZDIALENOST -> "${p.ciel} ${sklonuj(p.ciel, "meter", "metre", "metrov")}"
    else -> "${p.ciel} ${sklonuj(p.ciel, "opakovanie", "opakovania", "opakovaní")}"
} + (if (p.cvik.jednostranny && !p.jeNaCas()) " na každú stranu" else "") + (p.zatazKg?.let { ", jednoručka ${povedzKg(it)}" } ?: "")

/** „7,5 kilogramu", „10 kilogramov" - skratku kg by hlas mohol prečítať po písmenách. */
private fun povedzKg(kg: Double): String {
    val cislo = formatujKilogramy(kg).removeSuffix(" kg")
    return if (cislo.contains(',')) "$cislo kilogramu" else "$cislo ${sklonuj(cislo.toInt(), "kilogram", "kilogramy", "kilogramov")}"
}

/** Dávka na displeji: „40 s", „8× na každú stranu". */
internal fun napisDavku(p: PlanPolozka): String = when {
    p.meniStranu() -> "${p.sekundOdpoctu()} s, v polovici vymeň stranu"
    p.jeNaCas() -> "${p.sekundOdpoctu()} s"
    p.cvik.jednostranny -> "${formatujHodnotu(p.ciel, p.cvik.meranie)} na každú stranu"
    else -> formatujHodnotu(p.ciel, p.cvik.meranie)
} + (p.zatazKg?.let { " · ${formatujKilogramy(it)}" } ?: "")

/**
 * Krátky hlasový popis cviku: prvé dva pokyny z katalógu. Zaznie raz na cvik a tréning
 * (v polovici pauzy alebo pri štarte, podľa toho, čo príde skôr); vypína sa v menu prehrávača.
 */
private fun popisCviku(model: PrehravacModel, cvik: CvikEntity): String {
    if (!model.popis.value || !model.popisane.add(cvik.id)) return ""
    return cvik.cue.split("|").map { it.trim() }.filter { it.isNotBlank() }.take(2).joinToString(" ")
}

/** Na ležato (zrkadlenie na TV) sa obrazovky prehrávača skladajú do dvoch stĺpcov. */
private val LocalNaLezato = compositionLocalOf { false }

/** Málo výšky (menší telefón, ležato, väčšie písmo): menší nadpis, menej pokynov, nižšie tlačidlá. */
private val LocalKompaktne = compositionLocalOf { false }

/** Od akej dĺžky sa v pauze/výdrži hovorí „polovica" a predstavuje ďalší cvik (kratšie = hneď). */
private const val POLOVICA_PAUZY_OD_MS = 16_000L

/** Po koľkých sekundách sa tréning na čas uzavrie sám, keď si nikto nepridá ďalší blok. */
private const val SEKUND_DO_SUHRNU = 60

/**
 * Akcia z obsahu, ktorý práve odchádza (beží animácia prechodu), sa ignoruje - inak by dvojité
 * ťuknutie na „Hotovo" zapísalo sériu dvakrát alebo preskočilo nasledujúci krok.
 */
private fun PrehravacModel.akAktualny(k: PrehravacKluc, akcia: () -> Unit) {
    if (stav.value == k.stav && index.value == k.index) akcia()
}

@Composable
fun PrehravacObrazovka(
    minuty: Int,
    dietaId: Long,
    /** viac detí naraz (spoločné kolo); ak je prázdne, platí [dietaId] */
    detiIds: List<Long> = emptyList(),
    hotovo: () -> Unit,
    dospelyId: Long = -1,
    hlavnyId: Long = 0,
    vlastnyId: Long = -1,
    /** pokračovať v tréningu, ktorý prerušil systém (karta na Domove) */
    obnova: Boolean = false,
    model: PrehravacModel = viewModel(),
) {
    val kontext = LocalContext.current
    val pohlad = LocalView.current
    val haptika = rememberHaptika()
    val stav by model.stav.collectAsStateWithLifecycle()
    val kroky by model.kroky.collectAsStateWithLifecycle()
    val index by model.index.collectAsStateWithLifecycle()
    val koniec by model.koniecOdpoctu.collectAsStateWithLifecycle()
    val celkom by model.celkomOdpoctu.collectAsStateWithLifecycle()
    val pozastavene by model.pozastavene.collectAsStateWithLifecycle()
    val zostatokPozastaveny by model.zostatokPozastaveny.collectAsStateWithLifecycle()
    val zaciatok by model.zaciatok.collectAsStateWithLifecycle()
    val detsky by model.detsky.collectAsStateWithLifecycle()
    val suhrn by model.suhrn.collectAsStateWithLifecycle()
    val partner by model.partner.collectAsStateWithLifecycle()
    val partnerZapis by model.partnerZapis.collectAsStateWithLifecycle()
    val otazkaPriznaku by model.otazkaPriznaku.collectAsStateWithLifecycle()
    val partnerKoniec by model.partnerKoniec.collectAsStateWithLifecycle()
    val partnerCelkom by model.partnerCelkom.collectAsStateWithLifecycle()
    val popisZapnuty by model.popis.collectAsStateWithLifecycle()
    val hlasomPocet by model.hlasomPocet.collectAsStateWithLifecycle()
    val sprava by model.sprava.collectAsStateWithLifecycle()
    val hlasovyZapis by model.hlasovyZapis.collectAsStateWithLifecycle()
    val stavUcha by model.stavUcha.collectAsStateWithLifecycle()
    val naPridanie by model.naPridanie.collectAsStateWithLifecycle()
    val pocuva by model.pocuva.collectAsStateWithLifecycle()

    val zvuk by model.zvuk.collectAsStateWithLifecycle()
    val tvRezim by model.tvRezim.collectAsStateWithLifecycle()
    val zamokLezato by model.zamokLezato.collectAsStateWithLifecycle()

    // Hlas aj služba patria modelu - otočenie displeja ich nesmie zastaviť (pád 0.7 po otočení).
    val hlas = model.hlas

    var uzBezala by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(minuty, dietaId, dospelyId, hlavnyId, vlastnyId) {
        val deti = detiIds.ifEmpty { listOf(dietaId) }.filter { it > 0 }
        // Obrazovka už raz bežala, ale model je nový = appku medzitým zabil systém. Vtedy sa nesmie
        // založiť nový tréning (pri cvičení na čas by sa sám „odcvičil"): pokračuje sa v prerušenom,
        // a keď bol dokončený, prehrávač sa zavrie.
        val poZabiti = uzBezala && !model.bezi
        uzBezala = true
        if (obnova || poZabiti) model.obnovRozrobeny() else model.spusti(minuty, deti, dospelyId, hlavnyId, vlastnyId)
    }
    val zavri by model.zavri.collectAsStateWithLifecycle()
    LaunchedEffect(zavri) { if (zavri) hotovo() }
    val obnoveny by model.obnoveny.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        if (model.obrazovkaStaleZapnuta) pohlad.keepScreenOn = true
        onDispose { pohlad.keepScreenOn = false }
    }

    // Zámok na ležato (zrkadlenie na TV, telefón leží) - len kým je otvorený prehrávač.
    val aktivita = LocalActivity.current
    DisposableEffect(zamokLezato, aktivita) {
        aktivita?.requestedOrientation = if (zamokLezato) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose { aktivita?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }

    val krok = kroky.getOrNull(index)
    val vTreningu = kroky.isNotEmpty() &&
        (stav == StavPrehravaca.CVICENIE || stav == StavPrehravaca.OTAZKA || stav == StavPrehravaca.PAUZA ||
            stav == StavPrehravaca.DOPLNENIE || stav == StavPrehravaca.PRIDAT)

    var potvrdenieKonca by rememberSaveable { mutableStateOf(false) }
    var potvrdenieSkratenia by rememberSaveable { mutableStateOf(false) }
    var pozastaveneUzPredDialogom by rememberSaveable { mutableStateOf(false) }

    val pozastav: () -> Unit = {
        model.pozastav()
        // QUEUE_FLUSH - utne rozhovorenú vetu, potom hlas mlčí, kým sa nepokračuje.
        hlas.povedz("Pozastavené.", model.hlasZapnuty)
    }
    val pokracuj: () -> Unit = {
        model.pokracuj()
        hlas.povedz("Pokračujeme.", model.hlasZapnuty)
    }
    val pytajSaNaKoniec: () -> Unit = {
        pozastaveneUzPredDialogom = model.pozastavene.value
        // Kým sa rozhoduje, nič neubieha - odpočet nesmie medzitým preskočiť na ďalší krok.
        model.pozastav()
        potvrdenieKonca = true
    }
    val pytajSaNaSkratenie: () -> Unit = {
        pozastaveneUzPredDialogom = model.pozastavene.value
        model.pozastav()
        potvrdenieSkratenia = true
    }
    val zavriSkratenie: () -> Unit = {
        potvrdenieSkratenia = false
        if (!pozastaveneUzPredDialogom) model.pokracuj()
    }
    val zavriPotvrdenie: () -> Unit = {
        potvrdenieKonca = false
        if (!pozastaveneUzPredDialogom) model.pokracuj()
    }

    // Deti nevedia čítať: appka im prečíta možnosti, zvolený cvik a pochvalu. Za tvojou vetou, nie cez ňu.
    val detskyKrok = detsky?.krok
    val detskyCvik = detsky?.aktualny?.id
    val detskeMoznosti = detsky?.moznosti?.map { it.id }
    LaunchedEffect(detskyKrok, detskyCvik, detskeMoznosti) {
        val d = model.detsky.value ?: return@LaunchedEffect
        val viac = d.deti.size > 1
        val veta = when (d.krok) {
            DetskyKrok.VYBER -> {
                val mena = d.moznosti.map { c -> c.zviera?.let { Zvierata.podla(it) }?.meno ?: c.nazov }
                // Po spravenom cviku najprv pochvala za labku, potom ďalší výber.
                val pochvala = if (d.spravene.isEmpty()) "" else if (viac) "Labka je vaša! " else "Labka je tvoja! "
                if (mena.size == 2) "$pochvala${d.meno}, ${if (viac) "vyberte si" else "vyber si"}: ${mena[0]}, alebo ${mena[1]}?" else null
            }
            // Pokyn a „3, 2, 1" hovorí model v poradí (dietaVybralo).
            DetskyKrok.CVICI -> null
            DetskyKrok.ODHALENIE -> d.odhalene?.let { "${if (viac) "Pozrite" else "Pozri"}, ${d.meno}! ${it.veta}" }
            DetskyKrok.HOTOVO -> if (d.labky > 0) "Super, ${d.meno}! ${if (viac) "Labka je vaša." else "Labka je tvoja."}" else null
        }
        if (veta != null) hlas.povedzPotom(veta, model.hlasZapnuty)
    }

    // Prehľad tréningu a výmena cviku. Kým je otvorený, tréning stojí - ako pri ostatných otázkach.
    val vymena by model.vymena.collectAsStateWithLifecycle()
    var prehlad by rememberSaveable { mutableStateOf(false) }
    var lenVymena by rememberSaveable { mutableStateOf(false) }
    var stalUzPredPrehladom by rememberSaveable { mutableStateOf(false) }
    // Po zabití appky ponuka v pamäti nie je - otvorený panel by ostal prázdny.
    val novyModel = remember { !model.bezi }
    LaunchedEffect(Unit) { if (novyModel) prehlad = false }
    val otvorPrehlad: () -> Unit = {
        // Po dokončenom pláne už niet čo meniť a tréning na čas sa má dať uzavrieť sám.
        if (model.stav.value != StavPrehravaca.PRIDAT && model.stav.value != StavPrehravaca.DOPLNENIE) {
            stalUzPredPrehladom = model.pozastavene.value
            model.pozastav()
            model.zrusVymenu()
            lenVymena = false
            prehlad = true
        }
    }
    val inyCvik: (KrokTreningu) -> Unit = { k ->
        if (model.daSaVymenit(k)) {
            otvorPrehlad()
            lenVymena = true
            model.ponukniVymenu(k)
        }
    }
    val zavriPrehlad: () -> Unit = {
        prehlad = false
        model.zrusVymenu()
        if (!stalUzPredPrehladom) model.pokracuj()
    }

    // Systémové „späť" počas tréningu neodíde potichu - spýta sa ako tlačidlo Ukončiť.
    BackHandler(enabled = vTreningu && !potvrdenieKonca) { pytajSaNaKoniec() }

    val obraz = PrehravacObraz(
        stav = stav,
        index = index,
        krok = krok,
        koniec = koniec,
        celkom = celkom,
        pozastavene = pozastavene,
        zostatokPozastaveny = zostatokPozastaveny,
        detsky = detsky,
        suhrn = suhrn,
        partner = partner,
        partnerZapis = partnerZapis,
        otazkaPriznaku = otazkaPriznaku,
        partnerKoniec = partnerKoniec,
        partnerCelkom = partnerCelkom,
    )
    val kluc = PrehravacKluc(stav, index, krok?.polozka?.cvik?.id, krok?.cisloSerie ?: 0)

    // TV režim: všetko o štvrtinu väčšie (čitateľné z gauča). Na ležato dva stĺpce.
    val hustota = LocalDensity.current
    val tvHustota = remember(hustota, tvRezim) {
        if (tvRezim) Density(hustota.density * 1.25f, hustota.fontScale) else hustota
    }
    val detskyPanel = detsky != null && vTreningu
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val naLezato = maxWidth > maxHeight
    // Výška v dp po zohľadnení TV režimu a veľkosti písma (väčšie písmo = „menej" miesta).
    val kompaktne = naLezato || maxHeight * (hustota.density / tvHustota.density) / tvHustota.fontScale < 760.dp
    CompositionLocalProvider(
        LocalDensity provides tvHustota,
        LocalNaLezato provides naLezato,
        LocalKompaktne provides kompaktne,
    ) {
    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (naLezato) 16.dp else 20.dp, vertical = if (naLezato) 8.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedVisibility(
                visible = vTreningu,
                enter = fadeIn(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Hlavicka(
                    kroky = kroky,
                    index = index,
                    obraz = obraz,
                    zaciatok = zaciatok,
                    naPozastavenie = pozastav,
                    zvuk = zvuk,
                    naZvuk = model::prepniZvuk,
                    tvRezim = tvRezim,
                    naTv = model::prepniTv,
                    zamokLezato = zamokLezato,
                    naZamok = model::prepniZamok,
                    popis = popisZapnuty,
                    naPopis = model::prepniPopis,
                    pocuva = pocuva,
                    stavUcha = stavUcha,
                    naPridanie = naPridanie,
                    naPridaj = model::pridaj,
                    naPrehlad = otvorPrehlad,
                    ovladanie = if (naLezato && (stav == StavPrehravaca.CVICENIE || stav == StavPrehravaca.PAUZA)) {
                        { SpodneOvladanie(model::preskoc, pytajSaNaSkratenie, pytajSaNaKoniec, vHlavicke = true) }
                    } else {
                        null
                    },
                )
            }

            // Pás cvikov len tam, kde je naň miesto - druhý dospelý a deti majú prednosť.
            if (vTreningu && !kompaktne && partner == null && detsky == null) {
                PasCvikov(cvikyTreningu(kroky, index, model.prvyNeodcviceny()), naPrehlad = otvorPrehlad)
                Spacer(Modifier.height(12.dp))
            }

            Row(Modifier.weight(1f).fillMaxWidth()) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                AnimatedContent(
                    targetState = kluc,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        if (targetState.stav == StavPrehravaca.HOTOVO) {
                            (fadeIn(tween(380)) + scaleIn(animationSpec = tween(380), initialScale = 0.94f)) togetherWith
                                fadeOut(tween(200))
                        } else {
                            (slideInHorizontally(tween(320)) { it / 3 } + fadeIn(tween(320))) togetherWith
                                (slideOutHorizontally(tween(260)) { -it / 3 } + fadeOut(tween(220)))
                        }
                    },
                    contentAlignment = Alignment.Center,
                    label = "krokPrehravaca",
                ) { k ->
                    val o = zmrazMimoAktualneho(k == kluc, obraz)
                    when (o.stav) {
                        StavPrehravaca.NACITAVA -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }

                        StavPrehravaca.PRAZDNY -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            PrazdnyStav(
                                titulok = "Dnes to nepôjde",
                                text = "Zatiaľ ti neviem poskladať tréning. Skontroluj ciele a náradie v nastaveniach.",
                                tlacidlo = "Späť",
                                akcia = hotovo,
                            )
                        }

                        StavPrehravaca.CVICENIE -> {
                            val kr = o.krok
                            if (kr != null) {
                                if (kr.jeNaCas()) {
                                    CvicenieVydrz(kr, o, naInyCvik = { inyCvik(kr) })
                                } else {
                                    CvicenieOpakovania(
                                        krok = kr,
                                        o = o,
                                        naInyCvik = { inyCvik(kr) },
                                        naHotovo = {
                                            model.akAktualny(k) {
                                                hlas.zavibruj(true)
                                                model.hotovoCvicenie()
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        StavPrehravaca.OTAZKA -> {
                            val kr = o.krok
                            if (kr != null) {
                                OtazkaRezervy(kr, hlasomPocet, hlasovyZapis, model::zrusHlasovyZapis, model::nastavPocet, model::upravZataz) { rir, hodnota ->
                                    model.akAktualny(k) { model.odpovedRir(rir, hodnota) }
                                }
                            }
                        }

                        StavPrehravaca.PAUZA -> Pauza(
                            o = o,
                            model = model,
                            naUpravu = { delta -> model.akAktualny(k) { model.upravPauzu(delta) } },
                            naPreskocenie = { model.akAktualny(k) { model.pauzaSkoncila() } },
                            naInyCvik = inyCvik,
                        )

                        StavPrehravaca.PRIDAT -> PridatEste(
                            sprava = sprava,
                            samoSkonci = model.celeNaCas,
                            naBlok = { b -> model.akAktualny(k) { model.spravaVidena(); model.pridajEste(b) } },
                            naKoniec = { model.akAktualny(k) { model.skoncitPoPlane() } },
                        )

                        StavPrehravaca.DOPLNENIE -> Doplnenie(
                            o = o,
                            model = model,
                            naHotovo = { model.akAktualny(k) { model.doplnenieHotove() } },
                        )

                        StavPrehravaca.HOTOVO -> Zaver(o.detsky, o.suhrn, hotovo, sprava = sprava, naUloz = model::ulozAkoVlastny, naLahke = model::prepniLahke)
                    }
                }
            }
            // Na ležato majú deti vlastný stĺpec vpravo - cvičia počas celého tréningu.
            val d = detsky
            if (detskyPanel && naLezato && d != null) {
                Spacer(Modifier.width(12.dp))
                Column(
                    Modifier
                        .width(250.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                ) { DetskyPruhKompaktny(d, model) }
            }
            }

            // Na výšku je detský pruh kompaktný pod obsahom - nezaberie tvoju sériu.
            val dPruh = detsky
            if (detskyPanel && !naLezato && dPruh != null) {
                Spacer(Modifier.height(8.dp))
                DetskyPruhKompaktny(dPruh, model)
            }

            AnimatedVisibility(
                visible = !naLezato && vTreningu && (stav == StavPrehravaca.CVICENIE || stav == StavPrehravaca.PAUZA),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                SpodneOvladanie(
                    naVynechanie = model::preskoc,
                    naSkratenie = pytajSaNaSkratenie,
                    naUkoncenie = pytajSaNaKoniec,
                )
            }
        }

        // Odhalené zviera - konfety cez celú obrazovku (v karte by ich orezal jej tvar).
        val odhalene = detsky?.odhalene
        Konfety(
            spustit = detsky?.krok == DetskyKrok.ODHALENIE && odhalene != null,
            modifier = Modifier.fillMaxSize(),
            kluc = odhalene?.kluc ?: Unit,
        )

        AnimatedVisibility(
            visible = pozastavene && vTreningu,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200)),
        ) {
            PozastaveneVrstva(
                zostatokMs = zostatokPozastaveny,
                vPauze = stav == StavPrehravaca.PAUZA,
                dalsi = krok?.takeIf { obnoveny },
                naPokracovanie = pokracuj,
                naUkoncenie = pytajSaNaKoniec,
            )
        }
    }
    }
    }

    if (prehlad && vTreningu) {
        PrehladTreningu(
            cviky = cvikyTreningu(kroky, index, model.prvyNeodcviceny()),
            vymena = vymena,
            lenVymena = lenVymena,
            naVymenu = model::ponukniVymenu,
            naVyber = { n ->
                haptika.potvrdenie()
                prehlad = false
                model.vymen(n)
            },
            naSpat = model::zrusVymenu,
            naZavri = zavriPrehlad,
        )
    }

    if (potvrdenieSkratenia) {
        AlertDialog(
            onDismissRequest = zavriSkratenie,
            title = { Text("Skrátiť zvyšok?") },
            text = { Text("Z každého ďalšieho cviku ostane len jedna séria. Späť sa to vrátiť nedá.") },
            confirmButton = {
                TextButton(onClick = { model.skrat(); zavriSkratenie() }) { Text("Skrátiť") }
            },
            dismissButton = { TextButton(onClick = zavriSkratenie) { Text("Pokračovať naplno") } },
        )
    }

    if (potvrdenieKonca) {
        AlertDialog(
            onDismissRequest = zavriPotvrdenie,
            icon = { Icon(Icons.Rounded.Flag, contentDescription = null) },
            title = { Text("Ukončiť tréning?") },
            text = {
                Text("Odcvičené série ostanú zapísané a ukážem ti súhrn. Zvyšok dnešného plánu sa vynechá.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        potvrdenieKonca = false
                        model.ukonci()
                    },
                ) { Text("Ukončiť", maxLines = 1, softWrap = false) }
            },
            dismissButton = {
                TextButton(onClick = zavriPotvrdenie) { Text("Pokračovať") }
            },
        )
    }
}

/** Kým je obsah aktuálny, vracia živú hodnotu; počas odchodu (animácia) poslednú živú - zmrazenú. */
@Composable
private fun <T> zmrazMimoAktualneho(aktualny: Boolean, hodnota: T): T {
    val drzak = remember { PrehravacDrzak(hodnota) }
    if (aktualny) drzak.hodnota = hodnota
    return drzak.hodnota
}

// ---------------------------------------------------------------- hlavička

@Composable
private fun Hlavicka(
    kroky: List<KrokTreningu>,
    index: Int,
    obraz: PrehravacObraz,
    zaciatok: Long,
    naPozastavenie: () -> Unit,
    zvuk: RezimZvuku,
    naZvuk: () -> Unit,
    tvRezim: Boolean,
    naTv: () -> Unit,
    zamokLezato: Boolean,
    naZamok: () -> Unit,
    popis: Boolean,
    naPopis: () -> Unit,
    pocuva: Boolean = false,
    stavUcha: String? = null,
    naPridanie: List<Pridatelny> = emptyList(),
    naPridaj: (Pridatelny) -> Unit = {},
    naPrehlad: () -> Unit = {},
    /** na ležato idú Vynechať / Nevládzem / Ukončiť do hlavičky - dole by zjedli výšku */
    ovladanie: (@Composable () -> Unit)? = null,
) {
    val krok = kroky.getOrNull(index)
    val farbaBloku = krok?.let { FarbyBlokov.pre(it.blok) } ?: MaterialTheme.colorScheme.primary
    val haptika = rememberHaptika()
    val naLezato = LocalNaLezato.current
    var menu by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = if (naLezato) 4.dp else 8.dp)
    ) {
        PruhTreningu(kroky, index, obraz)
        Spacer(Modifier.height(if (naLezato) 4.dp else 10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // Ťuknutie na krok otvorí prehľad celého tréningu.
            Row(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClickLabel = "Prehľad tréningu") {
                        haptika.klik()
                        naPrehlad()
                    }
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
            // Farebná bodka bloku - tréning sa dá čítať podľa farby aj z diaľky.
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(farbaBloku)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "${index + 1} / ${kroky.size}" + (krok?.let { " · ${it.blok.nazov}" } ?: ""),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            }
            ovladanie?.invoke()
            if (stavUcha != null && !pocuva) {
                // Čo sa s hlasovým povelom stalo (nezachytil, chýba internet…) - zmizne samo.
                Icon(
                    Icons.Rounded.MicOff,
                    contentDescription = stavUcha,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(4.dp))
            }
            if (pocuva) {
                // Appka počúva odpoveď - mikrofón v hlavičke, aby bolo jasné, že treba hovoriť.
                Icon(
                    Icons.Rounded.Mic,
                    contentDescription = "Počúvam",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            UplynulyCas(zaciatok)
            Spacer(Modifier.width(4.dp))
            // Reproduktor: hlas + pípanie → len pípanie → ticho (napr. keď hrá vlastná hudba).
            IconButton(
                onClick = {
                    haptika.klik()
                    naZvuk()
                },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    when (zvuk) {
                        RezimZvuku.HLAS -> Icons.AutoMirrored.Rounded.VolumeUp
                        RezimZvuku.PIPANIE -> Icons.Rounded.NotificationsActive
                        RezimZvuku.TICHO -> Icons.AutoMirrored.Rounded.VolumeOff
                    },
                    contentDescription = "Zvuk: ${zvuk.popis}. Ťuknutím prepneš.",
                )
            }
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Ďalšie možnosti")
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    // Kto sa pridáva uprostred tréningu (manželka, dieťa) - bez zakladania nového.
                    naPridanie.forEach { kto ->
                        DropdownMenuItem(
                            text = { Text("Pridať do tréningu: ${kto.meno}") },
                            leadingIcon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null) },
                            onClick = { menu = false; naPridaj(kto) },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Režim TV (väčšie písmo)") },
                        leadingIcon = { Icon(Icons.Rounded.Tv, contentDescription = null) },
                        trailingIcon = { if (tvRezim) Icon(Icons.Rounded.Check, contentDescription = "zapnuté") },
                        onClick = { menu = false; naTv() },
                    )
                    DropdownMenuItem(
                        text = { Text("Hlas popíše, ako sa cvik robí") },
                        leadingIcon = { Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null) },
                        trailingIcon = { if (popis) Icon(Icons.Rounded.Check, contentDescription = "zapnuté") },
                        onClick = { menu = false; naPopis() },
                    )
                    DropdownMenuItem(
                        text = { Text("Zamknúť na ležato") },
                        leadingIcon = { Icon(Icons.Rounded.ScreenLockLandscape, contentDescription = null) },
                        trailingIcon = { if (zamokLezato) Icon(Icons.Rounded.Check, contentDescription = "zapnuté") },
                        onClick = { menu = false; naZamok() },
                    )
                }
            }
            FilledTonalIconButton(
                onClick = {
                    haptika.klik()
                    naPozastavenie()
                },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(Icons.Rounded.Pause, contentDescription = "Pozastaviť tréning")
            }
        }
    }
}

/** Pruh celého tréningu; aktuálny segment sa pri výdrži plní plynulo s odpočtom. */
@Composable
private fun PruhTreningu(kroky: List<KrokTreningu>, index: Int, obraz: PrehravacObraz) {
    val farby = remember(kroky) { kroky.map { FarbyBlokov.pre(it.blok) } }
    val vydrz = obraz.stav == StavPrehravaca.CVICENIE && obraz.koniec > 0L && obraz.celkom > 0L
    val zostatok = rememberZostatokMs(
        koniec = if (vydrz) obraz.koniec else 0L,
        pozastavene = obraz.pozastavene,
        zostatokPozastaveny = if (vydrz) obraz.zostatokPozastaveny else 0L,
    )
    val postup = when {
        vydrz -> 1f - zostatok.toFloat() / obraz.celkom.toFloat()
        obraz.stav == StavPrehravaca.OTAZKA || obraz.stav == StavPrehravaca.DOPLNENIE -> 1f
        else -> 0f
    }
    SegmentovyPruh(
        farby = farby,
        aktualny = index,
        postupAktualneho = postup,
        vyska = 8.dp,
        medzera = if (kroky.size > 28) 2.dp else 3.dp,
    )
}

/** Uplynulý čas tréningu „12:34" - tiká po sekundách od začiatku tréningu. */
@Composable
private fun UplynulyCas(zaciatok: Long) {
    val teraz by produceState(System.currentTimeMillis(), zaciatok) {
        while (true) {
            value = System.currentTimeMillis()
            val uplynulo = if (zaciatok > 0L) value - zaciatok else value
            delay(1000L - (uplynulo % 1000L).coerceIn(0L, 999L))
        }
    }
    Text(
        formatujStopky(if (zaciatok > 0L) teraz - zaciatok else 0L),
        style = MaterialTheme.typography.titleMedium.copy(fontFamily = Grotesk, fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

// ---------------------------------------------------------------- odpočet

/**
 * Zostávajúce ms odpočtu, prepočítané na každej snímke - kruh tak tečie, neposkakuje po sekundách.
 * Len na zobrazenie: logika odpočtu (pípanie, posun) beží zvlášť a nezávisí od snímok.
 */
@Composable
private fun rememberZostatokMs(koniec: Long, pozastavene: Boolean, zostatokPozastaveny: Long): Long {
    val zostatok by produceState(
        vypocitajZostatok(koniec, pozastavene, zostatokPozastaveny),
        koniec,
        pozastavene,
        zostatokPozastaveny,
    ) {
        value = vypocitajZostatok(koniec, pozastavene, zostatokPozastaveny)
        if (pozastavene || koniec <= 0L) return@produceState
        while (value > 0L) {
            withFrameMillis { }
            value = vypocitajZostatok(koniec, false, 0L)
        }
    }
    return zostatok
}

private fun vypocitajZostatok(koniec: Long, pozastavene: Boolean, zostatokPozastaveny: Long): Long = when {
    pozastavene -> zostatokPozastaveny
    koniec <= 0L -> 0L
    else -> (koniec - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
}

/** Číslo v strede kruhu. Posledné 3 sekundy zmení farbu - signál „už len chvíľu". */
@Composable
private fun CisloOdpoctu(zostatokMs: Long, pauza: Boolean, kruh: Dp = 300.dp) {
    // Číslo rastie s kruhom - menší kruh nechá miesto deťom a druhému dospelému.
    val velkost = (kruh.value * 0.34f).coerceIn(34f, 96f).sp
    val sekundy = ((zostatokMs + 999L) / 1000L).toInt()
    val farbaCisla by animateColorAsState(
        targetValue = if (sekundy in 1..3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(200),
        label = "farbaOdpoctu",
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (sekundy >= 60) {
            Text(
                formatujStopky(sekundy * 1000L),
                style = StylVelkeCislo.copy(fontSize = velkost * 0.75f),
                color = farbaCisla,
            )
        } else {
            AnimovaneCislo(hodnota = sekundy, style = StylVelkeCislo.copy(fontSize = velkost), color = farbaCisla)
        }
        Text(
            when {
                pauza -> "pauza"
                sekundy >= 60 -> "výdrž"
                else -> sklonuj(sekundy, "sekunda", "sekundy", "sekúnd")
            },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------- cvičenie

/** Stred obrazovky: obsah zvisle vycentrovaný, a keď sa nezmestí (malý displej, veľké písmo), roluje. */
@Composable
private fun RolovatelnyStred(modifier: Modifier = Modifier, obsah: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(modifier) {
        val minVyska = if (constraints.hasBoundedHeight) maxHeight else 0.dp
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = minVyska),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            content = obsah,
        )
    }
}

/** Postavička v tónovanom kruhu vo farbe bloku - vizuálna kotva obrazovky. */
@Composable
private fun KruhPostavicky(rebrikId: String, farba: Color, velkost: Dp, pohyb: String? = null) {
    Box(
        modifier = Modifier
            .size(velkost)
            .clip(CircleShape)
            .background(farba.copy(alpha = 0.13f)),
        contentAlignment = Alignment.Center,
    ) {
        Postavicka(
            rebrikId = rebrikId,
            pohyb = pohyb,
            modifier = Modifier.size(velkost * 0.8f),
            farba = MaterialTheme.colorScheme.onSurface,
            farbaAkcent = farba,
        )
    }
}

/** „Iný cvik" - keď niečo bolí alebo chýba náradie. */
@Composable
private fun InyCvikTlacidlo(onClick: () -> Unit) {
    val haptika = rememberHaptika()
    TextButton(
        onClick = {
            haptika.klik()
            onClick()
        },
        modifier = Modifier.heightIn(min = 40.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) {
        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text("Iný cvik", maxLines = 1, softWrap = false)
    }
}

/** Kapsula série + názov cviku (vkladá sa do Column). */
@Composable
private fun HlavaCviku(krok: KrokTreningu, farba: Color, naInyCvik: () -> Unit) {
    val slovo = if (krok.blok == Blok.KRUH) "Kolo" else "Séria"
    val kompaktne = LocalKompaktne.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Kapsula(text = "$slovo ${krok.cisloSerie} / ${krok.zoSerii}", farba = farba)
        InyCvikTlacidlo(naInyCvik)
    }
    Spacer(Modifier.height(if (kompaktne) 4.dp else 10.dp))
    Text(
        krok.polozka.cvik.nazov,
        // Dlhý názov menším písmom - inak vytlačí pokyny z obrazovky.
        style = when {
            kompaktne -> MaterialTheme.typography.titleLarge
            krok.polozka.cvik.nazov.length > 28 -> MaterialTheme.typography.titleLarge.copy(fontSize = 23.sp, lineHeight = 29.sp)
            else -> MaterialTheme.typography.headlineMedium
        },
        textAlign = TextAlign.Center,
        maxLines = if (kompaktne) 2 else 3,
        overflow = TextOverflow.Ellipsis,
    )
    krok.polozka.zatazKg?.let {
        Text("jednoručka ${formatujKilogramy(it)}", style = MaterialTheme.typography.titleLarge, color = farba, maxLines = 1)
    }
}

/** Váha jednoručky s − a +; platí odteraz pre všetky ďalšie série cviku. */
@Composable
private fun ZatazRiadok(kg: Double, popis: String, naPosun: (Int) -> Unit) {
    val haptika = rememberHaptika()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(popis, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        FilledTonalIconButton(onClick = { haptika.tik(); naPosun(-1) }, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Remove, contentDescription = "Ľahšia jednoručka")
        }
        Text(
            formatujKilogramy(kg),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.width(104.dp),
        )
        FilledTonalIconButton(onClick = { haptika.tik(); naPosun(1) }, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Add, contentDescription = "Ťažšia jednoručka")
        }
    }
}

/** „pásmo 8–15 · naposledy 11, 11, 10" - aby bolo vidieť, kam sa dávka hýbe a prečo. */
@Composable
private fun PasmoANaposledy(krok: KrokTreningu) {
    val c = krok.polozka.cvik
    if (krok.blok != Blok.SILA && krok.blok != Blok.SKILL) return
    // Na čas sa nepočíta - pásmo opakovaní by len miatlo.
    if (krok.polozka.naCasS != null) return
    val jednotka = if (c.meranie == "vydrz") " s" else ""
    val casti = buildList {
        if (c.cielMax > c.cielMin) add("pásmo ${c.cielMin}–${c.cielMax}$jednotka")
        if (krok.polozka.naposledy.isNotEmpty()) add("naposledy ${krok.polozka.naposledy.joinToString(", ")}")
    }
    if (casti.isEmpty()) return
    Text(
        casti.joinToString(" · "),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun Pokyny(krok: KrokTreningu) {
    // Na menšom displeji len dva pokyny - zvyšok povie hlas (popis cviku).
    val kolko = if (LocalKompaktne.current) 2 else 3
    val pokyny = remember(krok.polozka.cvik.cue, kolko) {
        krok.polozka.cvik.cue.split("|").filter { it.isNotBlank() }.take(kolko)
    }
    if (pokyny.isEmpty()) return
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        pokyny.forEach {
            Text(
                "• ${it.trim()}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Dva stĺpce na ležato (vľavo obraz a čísla, vpravo text a ovládanie), na výšku pod sebou.
 * [spodok] je hlavná akcia - na výšku pod celým obsahom, na ležato pod pravým stĺpcom.
 */
@Composable
private fun Rozlozenie(
    lavy: @Composable ColumnScope.() -> Unit,
    pravy: @Composable ColumnScope.() -> Unit,
    spodok: (@Composable () -> Unit)? = null,
) {
    if (LocalNaLezato.current) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            RolovatelnyStred(Modifier.weight(1f).fillMaxHeight(), obsah = lavy)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                RolovatelnyStred(Modifier.weight(1f).fillMaxWidth(), obsah = pravy)
                if (spodok != null) {
                    Spacer(Modifier.height(8.dp))
                    spodok()
                }
            }
        }
    } else {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            RolovatelnyStred(Modifier.weight(1f).fillMaxWidth()) {
                lavy(this)
                pravy(this)
            }
            if (spodok != null) {
                Spacer(Modifier.height(16.dp))
                spodok()
            }
        }
    }
}

/** Ukážka pohybu cez veľkú časť obrazovky - len keď cvičíš sám a displej je dosť vysoký. */
@Composable
private fun velkaUkazka(krok: KrokTreningu, o: PrehravacObraz): Boolean =
    !LocalNaLezato.current && !LocalKompaktne.current && krok.partner == null && o.detsky == null

private fun jednotkaCiela(krok: KrokTreningu): String = krok.polozka.ciel.let { ciel ->
    if (Meranie.z(krok.polozka.cvik.meranie) == Meranie.VZDIALENOST) {
        sklonuj(ciel, "meter", "metre", "metrov")
    } else {
        sklonuj(ciel, "opakovanie", "opakovania", "opakovaní")
    }
}

/**
 * Opakovania: postavička a cieľ vedľa seba (nie pod sebou), aby sa na jednu obrazovku zmestil
 * aj druhý dospelý a detský pruh. Pod tým jedna veľká akcia „Hotovo".
 */
@Composable
private fun CvicenieOpakovania(krok: KrokTreningu, o: PrehravacObraz, naInyCvik: () -> Unit, naHotovo: () -> Unit) {
    val velka = velkaUkazka(krok, o)
    val farba = FarbyBlokov.pre(krok.blok)
    val ciel = krok.polozka.ciel
    val naLezato = LocalNaLezato.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
    // Podľa výšky displeja - pod ukážkou musia ostať celé pokyny.
    val ukazka = (maxHeight * 0.28f).coerceIn(120.dp, 200.dp)
    Rozlozenie(
        lavy = {
            if (velka) {
                KruhPostavicky(krok.polozka.rebrikId, farba, ukazka, pohyb = krok.polozka.cvik.pohyb)
                Spacer(Modifier.height(12.dp))
            }
            if (!naLezato) HlavaCviku(krok, farba, naInyCvik)
            Spacer(Modifier.height(8.dp))
            val cislo: @Composable () -> Unit = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "$ciel",
                        style = StylVelkeCislo.copy(fontSize = if (naLezato) 56.sp else 72.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        jednotkaCiela(krok),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    if (krok.polozka.cvik.jednostranny) {
                        Text(
                            "na každú stranu",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (naLezato) {
                // Úzky stĺpec: postavička a číslo pod sebou, inak by sa číslo lámalo po cifrách.
                KruhPostavicky(krok.polozka.rebrikId, farba, 120.dp, pohyb = krok.polozka.cvik.pohyb)
                cislo()
            } else if (velka) {
                // Číslo a jednotka v jednom riadku - ušetrená výška patrí pokynom.
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("$ciel", style = StylVelkeCislo.copy(fontSize = 72.sp, lineHeight = 74.sp), maxLines = 1, softWrap = false)
                    Text(
                        jednotkaCiela(krok) + if (krok.polozka.cvik.jednostranny) "\nna každú stranu" else "",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    KruhPostavicky(krok.polozka.rebrikId, farba, 120.dp, pohyb = krok.polozka.cvik.pohyb)
                    Spacer(Modifier.width(16.dp))
                    cislo()
                }
            }
            PasmoANaposledy(krok)
        },
        pravy = {
            if (naLezato) HlavaCviku(krok, farba, naInyCvik)
            // Druhý dospelý hneď pod tvojím cvikom - pokyny sú až potom (a povie ich aj hlas).
            KartaPartnera(krok, o)
            Spacer(Modifier.height(8.dp))
            Pokyny(krok)
        },
        spodok = { VelkeTlacidlo(text = "Hotovo", onClick = naHotovo, ikona = Icons.Rounded.Check) },
    )
    }
}

/**
 * Na čas (výdrž, alebo opakovania na odpočet): postavička a kruh odpočtu vedľa seba.
 * Kruh je zámerne menší - dôležité je vidieť naraz cvik, čas, druhého dospelého aj deti.
 */
@Composable
private fun CvicenieVydrz(krok: KrokTreningu, o: PrehravacObraz, naInyCvik: () -> Unit) {
    val velka = velkaUkazka(krok, o)
    val farba = FarbyBlokov.pre(krok.blok)
    val zostatok = rememberZostatokMs(o.koniec, o.pozastavene, o.zostatokPozastaveny)
    val celkom = (if (o.celkom > 0L) o.celkom else krok.sekundOdpoctu() * 1000L).coerceAtLeast(1L)
    val naLezato = LocalNaLezato.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val kruh = if (naLezato) {
            minOf(maxHeight * 0.62f, maxWidth * 0.26f).coerceIn(120.dp, 220.dp)
        } else {
            minOf(maxWidth * 0.46f, maxHeight * 0.3f).coerceIn(130.dp, 190.dp)
        }
        Rozlozenie(
            lavy = {
                if (velka) {
                    KruhPostavicky(krok.polozka.rebrikId, farba, 170.dp, pohyb = krok.polozka.cvik.pohyb)
                    Spacer(Modifier.height(12.dp))
                }
                if (!naLezato) HlavaCviku(krok, farba, naInyCvik)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    if (!velka) {
                        KruhPostavicky(krok.polozka.rebrikId, farba, kruh * 0.8f, pohyb = krok.polozka.cvik.pohyb)
                        Spacer(Modifier.width(12.dp))
                    }
                    KruhPostupu(
                        postup = 1f - zostatok.toFloat() / celkom.toFloat(),
                        modifier = Modifier.size(kruh),
                        farba = farba,
                        hrubka = 12.dp,
                    ) {
                        CisloOdpoctu(zostatok, pauza = false, kruh = kruh)
                    }
                }
            },
            pravy = {
                if (naLezato) HlavaCviku(krok, farba, naInyCvik)
                PasmoANaposledy(krok)
                KartaPartnera(krok, o)
                if (krok.polozka.meniStranu()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (zostatok * 2 > celkom) "prvá strana" else "druhá strana",
                        style = MaterialTheme.typography.titleLarge,
                        color = farba,
                        textAlign = TextAlign.Center,
                    )
                } else if (krok.polozka.naCasS != null && !krok.jeVydrz()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "vlastným tempom, kým nezapípa",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Pokyny(krok)
            },
        )
    }
}

// ---------------------------------------------------------------- otázka po sérii

@Composable
private fun OtazkaRezervy(
    krok: KrokTreningu,
    hlasomPocet: Int?,
    hlasovyZapis: Pair<Rir, Int>? = null,
    naSpat: () -> Unit = {},
    naPocet: (Int) -> Unit = {},
    naZataz: (Int) -> Unit = {},
    odpoved: (Rir, Int?) -> Unit,
) {
    val naCas = krok.jeVydrz()
    var hodnota by rememberSaveable(krok.polozka.cvik.id, krok.cisloSerie) {
        mutableIntStateOf(krok.polozka.ciel)
    }
    // Povedané hlasom sa prepíše do stepperu - dá sa ešte opraviť ťuknutím.
    LaunchedEffect(hlasomPocet) { if (hlasomPocet != null) hodnota = hlasomPocet }
    val krokZmeny = if (naCas) 5 else 1
    val farba = FarbyBlokov.pre(krok.blok)

    Rozlozenie(
        lavy = {
            Text(
                krok.polozka.cvik.nazov,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            val kompaktne = LocalKompaktne.current
            Spacer(Modifier.height(6.dp))
            Text(
                if (naCas) "Koľko sekúnd si vydržal?" else "Koľko si spravil?",
                style = if (kompaktne) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(if (kompaktne) 8.dp else 18.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TlacidloKroku(Icons.Rounded.Remove, "Menej", farba) {
                    val nova = (hodnota - krokZmeny).coerceAtLeast(0)
                    val zmena = nova != hodnota
                    hodnota = nova
                    naPocet(nova)
                    zmena
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    AnimovaneCislo(
                        hodnota = hodnota,
                        style = if (LocalKompaktne.current) StylVelkeCislo.copy(fontSize = 64.sp) else StylVelkeCislo,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                TlacidloKroku(Icons.Rounded.Add, "Viac", farba) {
                    hodnota += krokZmeny
                    naPocet(hodnota)
                    true
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "plán bol ${formatujHodnotu(krok.polozka.ciel, krok.polozka.cvik.meranie)}" +
                    if (krok.polozka.cvik.jednostranny) " na každú stranu" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            krok.polozka.zatazKg?.let { kg ->
                Spacer(Modifier.height(8.dp))
                ZatazRiadok(kg, "S akou váhou?", naZataz)
            }
        },
        pravy = {
            if (hlasovyZapis != null) {
                // Hlasom zadané - 2 s na opravu, potom sa zapíše samo.
                TonovanaKarta(farba = MaterialTheme.colorScheme.tertiary, vnutorneOdsadenie = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Počul som: ${hlasovyZapis.second}, ${hlasovyZapis.first.popis.lowercase()}",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = naSpat) { Text("Späť") }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Koľko si mal ešte v sebe?", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(10.dp))
            if (LocalKompaktne.current && !LocalNaLezato.current) {
                // Menší telefón: tri odpovede vedľa seba, aby pod nimi ostalo miesto pre deti.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(Rir.NIC to "Nič", Rir.JEDNO_DVE to "1–2", Rir.TRI_A_VIAC to "3+").forEach { (r, text) ->
                        Box(Modifier.weight(1f)) { VolbaRezervy(text, farba) { odpoved(r, hodnota) } }
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(Rir.NIC, Rir.JEDNO_DVE, Rir.TRI_A_VIAC).forEach { r ->
                        VolbaRezervy(r.popis, farba) { odpoved(r, hodnota) }
                    }
                }
            }
        },
    )
}

/**
 * Veľké okrúhle tlačidlo stepperu. Ťuk = jeden krok s tikom; podržanie po chvíli opakuje
 * a zrýchľuje (ako na posilňovacom stroji). [naKrok] vracia, či sa hodnota naozaj zmenila.
 */
@Composable
private fun TlacidloKroku(ikona: ImageVector, popis: String, farba: Color, naKrok: () -> Boolean) {
    val haptika = rememberHaptika()
    val interakcia = remember { MutableInteractionSource() }
    val stlacene by interakcia.collectIsPressedAsState()
    val aktualnyKrok by rememberUpdatedState(naKrok)
    val opakovalo = remember { PrehravacDrzak(false) }

    LaunchedEffect(stlacene) {
        if (!stlacene) {
            // Až po kliknutí (to príde skôr než prekreslenie) - aj pri zrušenom stlačení (posun prstom).
            opakovalo.hodnota = false
            return@LaunchedEffect
        }
        opakovalo.hodnota = false
        delay(420)
        var pauza = 170L
        while (true) {
            opakovalo.hodnota = true
            if (aktualnyKrok()) haptika.tik()
            delay(pauza)
            pauza = (pauza * 0.84f).toLong().coerceAtLeast(45L)
        }
    }

    Surface(
        onClick = {
            // Po podržaní už kroky pribudli - pustenie prsta nesmie pridať ešte jeden.
            if (opakovalo.hodnota) {
                opakovalo.hodnota = false
            } else if (aktualnyKrok()) {
                haptika.tik()
            }
        },
        modifier = Modifier
            .size(if (LocalKompaktne.current) 64.dp else 80.dp)
            .pruzneStlacenie(interakcia),
        shape = CircleShape,
        color = farba.copy(alpha = 0.16f).compositeOver(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentColor = MaterialTheme.colorScheme.onSurface,
        interactionSource = interakcia,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(ikona, contentDescription = popis, modifier = Modifier.size(36.dp))
        }
    }
}

/** Odpoveď na „Koľko si mal ešte v sebe?" - veľká plocha, ťuk = zapísané a ďalej. */
@Composable
private fun VolbaRezervy(text: String, farba: Color, onClick: () -> Unit) {
    val haptika = rememberHaptika()
    val interakcia = remember { MutableInteractionSource() }
    Surface(
        onClick = {
            haptika.potvrdenie()
            onClick()
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (LocalKompaktne.current) 52.dp else 60.dp)
            .pruzneStlacenie(interakcia),
        shape = RoundedCornerShape(20.dp),
        color = farba.copy(alpha = 0.16f).compositeOver(MaterialTheme.colorScheme.surfaceContainerLow),
        contentColor = MaterialTheme.colorScheme.onSurface,
        interactionSource = interakcia,
    ) {
        Box(Modifier.padding(vertical = if (LocalKompaktne.current) 8.dp else 14.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.titleLarge)
        }
    }
}

// ---------------------------------------------------------------- pauza

@Composable
private fun Pauza(
    o: PrehravacObraz,
    model: PrehravacModel,
    naUpravu: (Int) -> Unit,
    naPreskocenie: () -> Unit,
    naInyCvik: (KrokTreningu) -> Unit,
) {
    val dalsi = o.krok
    val farba = dalsi?.let { FarbyBlokov.pre(it.blok) } ?: MaterialTheme.colorScheme.secondary
    val zostatok = rememberZostatokMs(o.koniec, o.pozastavene, o.zostatokPozastaveny)
    val celkom = o.celkom.coerceAtLeast(1L)
    val sDoplnenim = o.partnerZapis != null || o.otazkaPriznaku != null
    val haptika = rememberHaptika()
    val naLezato = LocalNaLezato.current

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Malý kruh s tlačidlami vedľa neho - pod ním je miesto na predstavenie ďalšieho cviku a deti.
        val kruh = if (naLezato) {
            minOf(maxHeight * 0.5f, maxWidth * 0.24f).coerceIn(110.dp, 200.dp)
        } else {
            minOf(maxWidth * 0.42f, maxHeight * (if (sDoplnenim) 0.2f else 0.24f)).coerceIn(110.dp, 170.dp)
        }
        Rozlozenie(
            lavy = {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    // Kruh sa vyprázdňuje - oddych ubúda.
                    KruhPostupu(
                        postup = zostatok.toFloat() / celkom.toFloat(),
                        modifier = Modifier.size(kruh),
                        farba = farba,
                        hrubka = 12.dp,
                    ) {
                        CisloOdpoctu(zostatok, pauza = true, kruh = kruh)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    haptika.klik()
                                    naUpravu(-15)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp),
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp),
                            ) { Text("−15 s", style = MaterialTheme.typography.titleMedium, maxLines = 1) }
                            FilledTonalButton(
                                onClick = {
                                    haptika.klik()
                                    naUpravu(15)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp),
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp),
                            ) { Text("+15 s", style = MaterialTheme.typography.titleMedium, maxLines = 1) }
                        }
                        Button(
                            onClick = {
                                haptika.potvrdenie()
                                naPreskocenie()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) { Text("Začať", style = MaterialTheme.typography.titleMedium, maxLines = 1) }
                    }
                }
            },
            pravy = {
                // Kým oddychuješ, dopíše sa predošlá séria: príznak a zápis druhého dospelého.
                DoplnenieSerie(o, model)
                if (dalsi != null) {
                    Spacer(Modifier.height(14.dp))
                    PredstavenieCviku(dalsi, o.partner, model::upravZataz, naInyCvik = { naInyCvik(dalsi) })
                }
            },
        )
    }
}

/**
 * Predstavenie ďalšieho cviku v pauze: veľká postavička, názov, dávka, pokyny a najčastejšia chyba.
 * Pole `chyby` z katalógu sa inak v prehrávači nikde neukazuje.
 */
@Composable
private fun PredstavenieCviku(krok: KrokTreningu, partner: PartnerStopa?, naZataz: (Int) -> Unit, naInyCvik: () -> Unit) {
    val farba = FarbyBlokov.pre(krok.blok)
    val cvik = krok.polozka.cvik
    val pokyny = remember(cvik.cue) { cvik.cue.split("|").map { it.trim() }.filter { it.isNotBlank() }.take(3) }
    val chyba = remember(cvik.chyby) { cvik.chyby.split("|").map { it.trim() }.firstOrNull { it.isNotBlank() } }
    TonovanaKarta(farba = farba, vnutorneOdsadenie = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            KruhPostavicky(krok.polozka.rebrikId, farba, 96.dp, pohyb = krok.polozka.cvik.pohyb)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Ďalej · ${krok.blok.nazov}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    cvik.nazov,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                val davka = napisDavku(krok.polozka)
                val seria = if (krok.blok == Blok.KRUH) "kolo" else "séria"
                Text(
                    "$davka · $seria ${krok.cisloSerie} / ${krok.zoSerii}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(Modifier.offset(x = (-12).dp)) { InyCvikTlacidlo(naInyCvik) }
            }
        }
        krok.polozka.zatazKg?.let { kg ->
            Spacer(Modifier.height(4.dp))
            ZatazRiadok(kg, "Jednoručka", naZataz)
        }
        if (pokyny.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            pokyny.forEach {
                Text("• $it", style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (chyba != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Pozor: $chyba",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        val p = krok.partner
        if (partner != null && p != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                "${partner.meno}: ${p.polozka.cvik.nazov} · ${napisDavku(p.polozka)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---------------------------------------------------------------- druhý dospelý

/**
 * Čo v tomto kroku cvičí druhý dospelý: jeho postavička, cvik, dávka a - keď ide na čas -
 * jeho vlastný odpočet (ty môžeš ísť na počet, on na čas).
 */
@Composable
private fun KartaPartnera(krok: KrokTreningu, o: PrehravacObraz) {
    val p = krok.partner
    val partner = o.partner
    if (partner == null || p == null) return
    val farba = Color(partner.farba)
    val spolu = p.polozka.cvik.id == krok.polozka.cvik.id
    Spacer(Modifier.height(8.dp))
    TonovanaKarta(farba = farba, vnutorneOdsadenie = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val velkost = if (LocalKompaktne.current) 56.dp else 72.dp
            Box(
                Modifier
                    .size(velkost)
                    .clip(CircleShape)
                    .background(farba.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Postavicka(
                    rebrikId = p.polozka.rebrikId,
                    pohyb = p.polozka.cvik.pohyb,
                    modifier = Modifier.size(velkost * 0.8f),
                    farba = MaterialTheme.colorScheme.onSurface,
                    farbaAkcent = farba,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (spolu) "${partner.meno}: to isté" else "${partner.meno}: ${p.polozka.cvik.nazov}",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val davka = napisDavku(p.polozka)
                Text(
                    "$davka · ${if (krok.blok == Blok.KRUH) "kolo" else "séria"} ${p.cisloSerie} / ${p.zoSerii}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (p.jeNaCas() && o.partnerCelkom > 0L) {
                val zostatok = rememberZostatokMs(o.partnerKoniec, o.pozastavene, 0L)
                Spacer(Modifier.width(8.dp))
                KruhPostupu(
                    postup = if (o.partnerKoniec > 0L) 1f - zostatok.toFloat() / o.partnerCelkom.toFloat() else 1f,
                    modifier = Modifier.size(64.dp),
                    farba = farba,
                    hrubka = 6.dp,
                ) {
                    Text(
                        if (o.partnerKoniec > 0L) "${((zostatok + 999) / 1000)}" else "✓",
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = Grotesk, fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

/** Dopísanie predošlej série: otázka príznaku pre teba a kompaktný zápis druhého dospelého. */
@Composable
private fun DoplnenieSerie(o: PrehravacObraz, model: PrehravacModel) {
    val otazka = o.otazkaPriznaku
    if (otazka != null) {
        Spacer(Modifier.height(14.dp))
        TonovanaKarta(farba = MaterialTheme.colorScheme.tertiary, vnutorneOdsadenie = 14.dp) {
            Text(
                otazka.nazovCviku,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OtazkaTela(otazka.otazka, otazka.priznak, MaterialTheme.colorScheme.tertiary) { model.odpovedPriznak(it) }
        }
    }
    val zapis = o.partnerZapis
    val partner = o.partner
    if (zapis != null && partner != null) {
        Spacer(Modifier.height(14.dp))
        ZapisPartnera(zapis, partner, model::upravZatazPartnera) { zmena -> model.upravPartnera(zmena) }
    }
}

/** Kompaktný zápis série druhého dospelého: hodnota (predvolene plán) −/+, rezerva, príznak. */
@Composable
private fun ZapisPartnera(z: PartnerZapis, partner: PartnerStopa, naZataz: (Int) -> Unit, uprav: ((PartnerZapis) -> PartnerZapis) -> Unit) {
    val farba = Color(partner.farba)
    val cvik = z.krok.polozka.cvik
    val krokZmeny = if (Meranie.z(cvik.meranie) == Meranie.VYDRZ) 5 else 1
    val haptika = rememberHaptika()
    TonovanaKarta(farba = farba, vnutorneOdsadenie = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Inicialka(partner.meno, farba, 36.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(partner.meno, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(cvik.nazov, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (z.pytaPocet) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(
                    onClick = {
                        haptika.tik()
                        uprav { it.copy(hodnota = (it.hodnota - krokZmeny).coerceAtLeast(0)) }
                    },
                    modifier = Modifier.size(48.dp),
                ) { Icon(Icons.Rounded.Remove, contentDescription = "Menej") }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimovaneCislo(
                        hodnota = z.hodnota,
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = Grotesk, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "plán ${formatujHodnotu(z.krok.polozka.ciel, cvik.meranie)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalIconButton(
                    onClick = {
                        haptika.tik()
                        uprav { it.copy(hodnota = it.hodnota + krokZmeny) }
                    },
                    modifier = Modifier.size(48.dp),
                ) { Icon(Icons.Rounded.Add, contentDescription = "Viac") }
            }
        }
        val kg = z.zatazKg
        if (z.pytaPocet && kg != null) ZatazRiadok(kg, "Jednoručka", naZataz)
        val rir = z.rir
        if (z.pytaRezervu) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(Rir.NIC to "Už nič", Rir.JEDNO_DVE to "Ešte 1–2", Rir.TRI_A_VIAC to "Ešte 3+").forEach { (r, dlhy) ->
                    // V úzkom stĺpci (ležato) krátke popisy, inak sa orežú.
                    val text = if (LocalNaLezato.current) dlhy.removePrefix("Ešte ").removePrefix("Už ") else dlhy
                    MalaVolba(text, vybrana = rir == r, farba = farba, modifier = Modifier.weight(1f)) {
                        uprav { it.copy(rir = r) }
                    }
                }
            }
        }
        val otazka = partner.otazka
        if (otazka != null) {
            OtazkaTela(otazka, z.priznak, farba) { ano -> uprav { it.copy(priznak = ano) } }
        }
    }
}

/**
 * Otázka na príznak tela (napr. tlak, ťah, únik). „Áno" nie je zlyhanie - len zastaví postup
 * v tomto rebríku, kým telo nie je pripravené.
 */
@Composable
private fun OtazkaTela(otazka: String, priznak: Boolean, farba: Color, odpoved: (Boolean) -> Unit) {
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(otazka, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        MalaVolba("Nie", vybrana = !priznak, farba = farba) { odpoved(false) }
        Spacer(Modifier.width(6.dp))
        MalaVolba("Áno", vybrana = priznak, farba = farba) { odpoved(true) }
    }
    AnimatedVisibility(visible = priznak, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        Text(
            "Zapísané. V tomto rebríku sa zatiaľ nepostupuje — uber záťaž alebo sa vráť o stupeň nižšie.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** Malá voľba v kapsule (rezerva, áno/nie) - ťuk prepne, vybraná je plná. */
@Composable
private fun MalaVolba(text: String, vybrana: Boolean, farba: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val haptika = rememberHaptika()
    val pozadie by animateColorAsState(
        if (vybrana) farba.copy(alpha = 0.32f).compositeOver(MaterialTheme.colorScheme.surfaceContainerHigh)
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "malaVolba",
    )
    Surface(
        onClick = { haptika.klik(); onClick() },
        modifier = modifier.heightIn(min = 44.dp),
        shape = CircleShape,
        color = pozadie,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = if (vybrana) BorderStroke(1.5.dp, farba) else null,
    ) {
        Box(Modifier.padding(horizontal = 8.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false,
                fontWeight = if (vybrana) FontWeight.SemiBold else FontWeight.Medium,
            )
        }
    }
}

/**
 * Plán je odcvičený: ešte niečo pridať do toho istého tréningu (sila, zručnosť, mobilita),
 * alebo súhrn. Kondícia a strečing sa tu zámerne neponúkajú.
 */
@Composable
private fun PridatEste(sprava: String?, samoSkonci: Boolean = false, naBlok: (Blok) -> Unit, naKoniec: () -> Unit) {
    val haptika = rememberHaptika()
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        RolovatelnyStred(Modifier.weight(1f).fillMaxWidth()) {
            ZnakHotovo()
            Spacer(Modifier.height(12.dp))
            Text("Plán je hotový", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(
                "Ešte máš čas a chuť? Pridaj si blok do tohto tréningu." +
                    if (samoSkonci) " Inak sa o minútu uzavrie sám." else "",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            listOf(
                Triple(Blok.SILA, "Sila", "1 cvik × 3 série · ~6 min"),
                Triple(Blok.SKILL, "Zručnosť", "tvoja zručnosť · 3 série · ~5 min"),
                Triple(Blok.MOBILITA, "Mobilita", "2 cviky · ~3 min"),
            ).forEach { (blok, nazov, popis) ->
                val farba = FarbyBlokov.pre(blok)
                TonovanaKarta(
                    farba = farba,
                    vnutorneOdsadenie = 14.dp,
                    onClick = { haptika.potvrdenie(); naBlok(blok) },
                    modifier = Modifier.padding(vertical = 4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = farba, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Pridať: $nazov", style = MaterialTheme.typography.titleMedium)
                            Text(popis, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (sprava != null) {
                Spacer(Modifier.height(8.dp))
                Text(sprava, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.height(12.dp))
        VelkeTlacidlo(text = "Ukončiť a ukázať súhrn", onClick = naKoniec, ikona = Icons.Rounded.Flag)
    }
}

/** Po poslednej sérii: dopísať druhého dospelého (a príznak), až potom súhrn. */
@Composable
private fun Doplnenie(o: PrehravacObraz, model: PrehravacModel, naHotovo: () -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        RolovatelnyStred(
            Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Text("Posledná séria", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(
                "Ešte ju zapíš, potom ukážem súhrn.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            DoplnenieSerie(o, model)
        }
        Spacer(Modifier.height(16.dp))
        VelkeTlacidlo(text = "Dokončiť", onClick = naHotovo, ikona = Icons.Rounded.Check)
    }
}

// ---------------------------------------------------------------- detský pruh

/**
 * Detský pruh rodinného režimu. Zámerné rozhodnutia (rešerš motivácie detí):
 * - dieťa si VYBERÁ z dvoch možností (voľba motivuje bez rizika),
 * - labky pribúdajú za pokus, žiadne časovky ani počty,
 * - ukazovateľ = 3 konkrétne labky (2-ročný nechápe percentá),
 * - čo sa odomkne, sa neukazuje vopred.
 * Mechanika je nedotknuteľná; vylepšený je len vzhľad a pohyb.
 */
@Composable
private fun DetskyPruh(d: DetskyStav, model: PrehravacModel) {
    val farba = MaterialTheme.colorScheme.tertiary
    TonovanaKarta(farba = farba, vnutorneOdsadenie = 16.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                d.meno,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Labky(d.labky, farba)
        }
        Spacer(Modifier.height(12.dp))
        AnimatedContent(
            targetState = d,
            modifier = Modifier.fillMaxWidth(),
            transitionSpec = {
                (fadeIn(tween(260)) + scaleIn(animationSpec = tween(260), initialScale = 0.9f)) togetherWith
                    fadeOut(tween(160))
            },
            contentAlignment = Alignment.TopCenter,
            label = "detskyKrok",
        ) { s ->
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                when (s.krok) {
                    DetskyKrok.VYBER -> DetskyVyber(s, farba, model)
                    DetskyKrok.CVICI -> DetskeCvicenie(s, farba, model)
                    DetskyKrok.ODHALENIE -> DetskeOdhalenie(s, model)
                    DetskyKrok.HOTOVO -> EsteTlacidlo(farba, model)
                }
            }
        }
    }
}

/** 3 labky - konkrétne obrázky, ktoré sa dopĺňajú; po treťej („Ešte!") pribúda číslo. */
@Composable
private fun Labky(pocet: Int, farba: Color, velkost: Dp = 36.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i -> Labka(naplnena = i < pocet, farba = farba, velkost = velkost) }
        if (pocet > 3) {
            Text("+${pocet - 3}", style = MaterialTheme.typography.titleMedium, color = farba)
        }
    }
}

/** Po zvierati (alebo keď už nie je čo odomknúť) môže dieťa cvičiť ďalej - bez ďalšej odmeny. */
@Composable
private fun EsteTlacidlo(farba: Color, model: PrehravacModel) {
    val haptika = rememberHaptika()
    Button(
        onClick = {
            haptika.potvrdenie()
            model.dietaPokracuje()
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = farba, contentColor = MaterialTheme.colorScheme.onTertiary),
    ) { Text("Ešte! 🐾", style = MaterialTheme.typography.titleMedium) }
}

/**
 * Detský pruh na výšku: jeden riadok pod tvojím cvikom, aby nezabral sériu.
 * Rovnaká mechanika ako veľký panel (výber z dvoch, labka za pokus, neohlásené zviera).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetskyPruhKompaktny(d: DetskyStav, model: PrehravacModel) {
    val farba = MaterialTheme.colorScheme.tertiary
    val haptika = rememberHaptika()
    TonovanaKarta(farba = farba, vnutorneOdsadenie = 10.dp, modifier = Modifier.animateContentSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                d.meno,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Labky(d.labky, farba, velkost = 24.dp)
        }
        Spacer(Modifier.height(6.dp))
        when (d.krok) {
            DetskyKrok.VYBER -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                d.moznosti.forEach { cvik ->
                    val zviera = cvik.zviera?.let { Zvierata.podla(it) }
                    Surface(
                        onClick = { haptika.klik(); model.dietaVybralo(cvik) },
                        modifier = Modifier.weight(1f).heightIn(min = 72.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(2.dp, farba.copy(alpha = 0.45f)),
                    ) {
                        if (LocalNaLezato.current) {
                            // Úzky stĺpec: zviera a meno pod sebou.
                            Column(Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(zviera?.emoji ?: "⭐", fontSize = 36.sp)
                                Text(
                                    zviera?.meno ?: cvik.nazov,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(zviera?.emoji ?: "⭐", fontSize = 36.sp)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    zviera?.meno ?: cvik.nazov,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            DetskyKrok.CVICI -> {
                val cvik = d.aktualny
                // Deti musia cvik VIDIEŤ - postavička je tu najväčší prvok pruhu.
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (cvik != null) {
                        Box(
                            Modifier
                                .size(if (LocalNaLezato.current) 84.dp else 104.dp)
                                .clip(CircleShape)
                                .background(farba.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Postavicka(
                                rebrikId = cvik.rebrikId,
                                pohyb = cvik.pohyb,
                                modifier = Modifier.size(88.dp),
                                farba = MaterialTheme.colorScheme.onSurface,
                                farbaAkcent = farba,
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        val zviera = cvik?.zviera?.let { Zvierata.podla(it) }
                        Text(
                            "${zviera?.emoji ?: ""} ${cvik?.nazov.orEmpty()}".trim(),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(6.dp))
                        // V úzkom stĺpci (ležato) sa tlačidlá zalomia pod seba.
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            DetskyOdpocet(d, farba, model.pozastavene.collectAsStateWithLifecycle().value)
                            Button(
                                onClick = { haptika.potvrdenie(); model.dietaSpravilo() },
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = farba, contentColor = MaterialTheme.colorScheme.onTertiary),
                            ) { Text("Spravené", style = MaterialTheme.typography.labelLarge, maxLines = 1) }
                        }
                    }
                }
            }
            DetskyKrok.ODHALENIE -> DetskeOdhalenieMale(d, model)
            DetskyKrok.HOTOVO -> EsteTlacidlo(farba, model)
        }
    }
}

/**
 * Detský odpočet - ráta appka sama: „3, 2, 1" a potom kruh so zostávajúcimi sekundami.
 * Na konci pripíše labku bez ťukania (spätná väzba z tréningu). Labka je za pokus, nie za výkon.
 */
@Composable
private fun DetskyOdpocet(d: DetskyStav, farba: Color, pozastavene: Boolean, velkost: Dp = 56.dp) {
    Box(Modifier.size(velkost), contentAlignment = Alignment.Center) {
        if (d.priprava > 0) {
            Text(
                "${d.priprava}",
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = Grotesk, fontWeight = FontWeight.Bold),
                color = farba,
            )
        } else if (d.koniecMs > 0L) {
            val zostatok = rememberZostatokMs(d.koniecMs, pozastavene, 0L)
            KruhPostupu(
                postup = 1f - zostatok.toFloat() / d.celkomMs.coerceAtLeast(1L).toFloat(),
                modifier = Modifier.size(velkost),
                farba = farba,
                hrubka = 5.dp,
            ) {
                Text(
                    "${(zostatok + 999) / 1000}",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = Grotesk, fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

/** Odhalenie v kompaktnom pruhu - emoji a veta, po chvíli späť k pohybu. */
@Composable
private fun DetskeOdhalenieMale(s: DetskyStav, model: PrehravacModel) {
    val z = s.odhalene ?: return
    LaunchedEffect(z.kluc) {
        delay(3500)
        model.odhalenieVidene()
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(z.emoji, fontSize = 40.sp)
        Spacer(Modifier.width(8.dp))
        Text(z.veta, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Labka(naplnena: Boolean, farba: Color, velkost: Dp = 36.dp) {
    val mierka by animateFloatAsState(
        targetValue = if (naplnena) 1f else 0.5f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "labka",
    )
    Box(
        Modifier
            .size(velkost)
            .clip(CircleShape)
            .background(if (naplnena) farba.copy(alpha = 0.22f) else Color.Transparent)
            .border(2.dp, farba.copy(alpha = if (naplnena) 0f else 0.45f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (naplnena) {
            Text(
                "🐾",
                fontSize = (velkost.value * 0.55f).sp,
                modifier = Modifier.graphicsLayer {
                    scaleX = mierka
                    scaleY = mierka
                },
            )
        }
    }
}

@Composable
private fun DetskyVyber(s: DetskyStav, farba: Color, model: PrehravacModel) {
    Text("Čo ideme teraz?", style = MaterialTheme.typography.bodyLarge)
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        s.moznosti.forEach { cvik ->
            val zviera = cvik.zviera?.let { Zvierata.podla(it) }
            VolbaZvierata(
                emoji = zviera?.emoji ?: "⭐",
                popis = zviera?.meno ?: cvik.nazov,
                farba = farba,
                modifier = Modifier.weight(1f),
            ) { model.dietaVybralo(cvik) }
        }
    }
}

@Composable
private fun VolbaZvierata(
    emoji: String,
    popis: String,
    farba: Color,
    modifier: Modifier,
    naVyber: () -> Unit,
) {
    val haptika = rememberHaptika()
    val interakcia = remember { MutableInteractionSource() }
    Surface(
        onClick = {
            haptika.klik()
            naVyber()
        },
        modifier = modifier
            .heightIn(min = 120.dp)
            .pruzneStlacenie(interakcia),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(2.dp, farba.copy(alpha = 0.45f)),
        interactionSource = interakcia,
    ) {
        Column(
            Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(emoji, fontSize = 52.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                popis,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DetskeCvicenie(s: DetskyStav, farba: Color, model: PrehravacModel) {
    val cvik = s.aktualny
    val zviera = cvik?.zviera?.let { Zvierata.podla(it) }
    val haptika = rememberHaptika()
    val skakanie = rememberInfiniteTransition(label = "detskeSkakanie")
    val posun by skakanie.animateFloat(
        initialValue = 0f,
        targetValue = -10f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "detskyPosun",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            zviera?.emoji ?: "⭐",
            fontSize = 56.sp,
            modifier = Modifier.graphicsLayer { translationY = posun.dp.toPx() },
        )
        if (cvik != null) {
            Spacer(Modifier.width(8.dp))
            Postavicka(
                rebrikId = cvik.rebrikId,
                pohyb = cvik.pohyb,
                modifier = Modifier.size(120.dp),
                farba = MaterialTheme.colorScheme.onSurface,
                farbaAkcent = farba,
            )
        }
    }
    Text(
        cvik?.nazov ?: "",
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
    )
    cvik?.cue?.split("|")?.firstOrNull()?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
    Spacer(Modifier.height(10.dp))
    DetskyOdpocet(s, farba, model.pozastavene.collectAsStateWithLifecycle().value, velkost = 72.dp)
    Spacer(Modifier.height(10.dp))
    Button(
        onClick = {
            haptika.potvrdenie()
            model.dietaSpravilo()
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = farba,
            contentColor = MaterialTheme.colorScheme.onTertiary,
        ),
    ) { Text("Spravené 🐾", style = MaterialTheme.typography.titleMedium) }
}

@Composable
private fun DetskeOdhalenie(s: DetskyStav, model: PrehravacModel) {
    val z = s.odhalene ?: return
    val haptika = rememberHaptika()
    val mierka = remember(z.kluc) { Animatable(0f) }
    val otocenie = remember(z.kluc) { Animatable(-180f) }
    LaunchedEffect(z.kluc) {
        haptika.uspech()
        launch { mierka.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow)) }
        otocenie.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow))
    }
    // Krátko a späť k pohybu - odmena sa nesmie stať zábavou na obrazovke.
    LaunchedEffect(z.kluc) {
        delay(3500)
        model.odhalenieVidene()
    }
    Text(
        z.emoji,
        fontSize = 88.sp,
        modifier = Modifier.graphicsLayer {
            scaleX = mierka.value
            scaleY = mierka.value
            rotationZ = otocenie.value
        },
    )
    Spacer(Modifier.height(6.dp))
    Text(z.veta, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    Text(
        "${z.meno} je v tvojej zbierke.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

// ---------------------------------------------------------------- ovládanie a pozastavenie

@Composable
private fun SpodneOvladanie(
    naVynechanie: () -> Unit,
    naSkratenie: () -> Unit,
    naUkoncenie: () -> Unit,
    vHlavicke: Boolean = false,
) {
    val haptika = rememberHaptika()
    Row(
        if (vHlavicke) Modifier else Modifier.fillMaxWidth().padding(top = if (LocalKompaktne.current) 4.dp else 10.dp),
        horizontalArrangement = if (vHlavicke) Arrangement.spacedBy(2.dp) else Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = {
                haptika.klik()
                naVynechanie()
            },
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Vynechať", maxLines = 1, softWrap = false) }
        OutlinedButton(
            onClick = {
                haptika.klik()
                naSkratenie()
            },
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Nevládzem", maxLines = 1, softWrap = false) }
        TextButton(
            onClick = {
                haptika.klik()
                naUkoncenie()
            },
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Ukončiť", maxLines = 1, softWrap = false) }
    }
}

@Composable
private fun PozastaveneVrstva(
    zostatokMs: Long,
    vPauze: Boolean,
    /** krok, ktorým sa pokračuje po zabití appky; null = bežné pozastavenie */
    dalsi: KrokTreningu?,
    naPokracovanie: () -> Unit,
    naUkoncenie: () -> Unit,
) {
    // Surface pohltí dotyky - pod vrstvou sa nič nedá omylom stlačiť.
    val naLezato = LocalNaLezato.current
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        // Na ležato je výšky málo - obsah sa posúva, tlačidlá ostanú dosiahnuteľné.
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(if (naLezato) 16.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier
                    .size(if (naLezato) 72.dp else 120.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Pause,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(if (naLezato) 36.dp else 60.dp),
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(if (dalsi != null) "Pokračujeme?" else "Pozastavené", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(8.dp))
            val sekundy = ((zostatokMs + 999L) / 1000L).toInt()
            Text(
                if (dalsi != null) {
                    "Appku medzitým zavrel systém. Čo si odcvičil, je uložené. Na rade je ${dalsi.polozka.cvik.nazov}" +
                        (if (dalsi.zoSerii > 1) ", ${if (dalsi.blok == Blok.KRUH) "kolo" else "séria"} ${dalsi.cisloSerie} z ${dalsi.zoSerii}." else ".")
                } else if (sekundy > 0) {
                    "Odpočet stojí na ${formatujStopky(sekundy * 1000L)} (${if (vPauze) "pauza" else "výdrž"}). " +
                        "Hlas mlčí, kým nepokračuješ."
                } else {
                    "Tréning stojí a hlas mlčí, kým nepokračuješ."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            VelkeTlacidlo(text = "Pokračovať", onClick = naPokracovanie, ikona = Icons.Rounded.PlayArrow)
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = naUkoncenie,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                shape = RoundedCornerShape(20.dp),
            ) {
                Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Ukončiť tréning", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

// ---------------------------------------------------------------- záver

/** Celostránkový súhrn: čísla ako hrdinovia, rekordy a postupy, oslava len pri skutočnom úspechu. */
@Composable
private fun Zaver(
    detsky: DetskyStav?,
    suhrn: PrehravacSuhrn?,
    hotovo: () -> Unit,
    sprava: String? = null,
    naUloz: (String) -> Unit = {},
    naLahke: (String) -> Unit = {},
) {
    var dialogUlozit by rememberSaveable { mutableStateOf(false) }
    var ulozene by rememberSaveable { mutableStateOf(false) }
    val haptika = rememberHaptika()
    val oslava = suhrn != null && (suhrn.rekordy.isNotEmpty() || suhrn.postupy.any { it.vyssie })
    LaunchedEffect(oslava) {
        if (oslava) haptika.uspech()
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(16.dp))
                ZnakHotovo()
                Spacer(Modifier.height(16.dp))
                val prazdny = suhrn != null && suhrn.serie == 0
                Text(if (prazdny) "Ukončené." else "Hotovo.", style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (prazdny) "Nezapísala sa ani jedna séria, takže sa tento tréning do histórie neráta."
                    else "Zapísané. To je celé, čo dnes bolo treba.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                AnimatedVisibility(
                    visible = suhrn != null && !prazdny,
                    enter = fadeIn(tween(300)) + expandVertically(tween(300)),
                ) {
                    if (suhrn != null) SuhrnTreningu(suhrn, naLahke)
                }
                if (detsky != null && detsky.labky > 0) {
                    Spacer(Modifier.height(16.dp))
                    TonovanaKarta(farba = MaterialTheme.colorScheme.tertiary) {
                        Text(
                            "${detsky.meno}: ${"🐾".repeat(detsky.labky)} — cvičili ste spolu.",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            Spacer(Modifier.height(12.dp))
            if (suhrn != null && suhrn.serie > 0 && !ulozene) {
                // Obľúbený tréning (napr. kruh) sa dá uložiť a nabudúce spustiť presne takto.
                OutlinedButton(
                    onClick = { dialogUlozit = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(18.dp),
                ) { Text("Uložiť ako vlastný tréning") }
                Spacer(Modifier.height(8.dp))
            }
            if (sprava != null && ulozene) {
                Text(sprava, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
            }
            VelkeTlacidlo(text = "Zavrieť", onClick = hotovo)
        }
        Konfety(spustit = oslava, modifier = Modifier.fillMaxSize(), kluc = "zaver")
    }
    if (dialogUlozit) {
        var nazov by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { dialogUlozit = false },
            title = { Text("Uložiť ako vlastný tréning") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Uložia sa cviky, série a dávky z dnešného tréningu. Spustíš ho z Domova v Moje tréningy " +
                            "a upraviť ho môžeš kedykoľvek.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = nazov,
                        onValueChange = { nazov = it.take(40) },
                        label = { Text("Názov (napr. Môj kruh)") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = nazov.isNotBlank(), onClick = {
                    naUloz(nazov)
                    ulozene = true
                    dialogUlozit = false
                }) { Text("Uložiť") }
            },
            dismissButton = { TextButton(onClick = { dialogUlozit = false }) { Text("Zrušiť") } },
        )
    }
}

@Composable
private fun ZnakHotovo() {
    val mierka = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) {
        mierka.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    val farba = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(104.dp)
            .graphicsLayer {
                scaleX = mierka.value
                scaleY = mierka.value
            }
            .clip(CircleShape)
            .background(farba.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Check, contentDescription = null, tint = farba, modifier = Modifier.size(56.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SuhrnTreningu(s: PrehravacSuhrn, naLahke: (String) -> Unit) {
    val minuty = rememberPocitadlo((s.trvanieMs / 60_000L).toInt())
    val serie = rememberPocitadlo(s.serie)
    val opakovania = rememberPocitadlo(s.opakovania)
    val sekundy = rememberPocitadlo(s.sekundyVydrzi)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatDlazdica(
                hodnota = if (s.trvanieMs < 60_000L) "${s.trvanieMs / 1000L} s" else formatujTrvanie(minuty * 60_000L),
                popis = "trvanie",
                modifier = Modifier.weight(1f),
                ikona = Icons.Rounded.Timer,
            )
            StatDlazdica(
                hodnota = "$serie",
                popis = sklonuj(s.serie, "séria", "série", "sérií"),
                modifier = Modifier.weight(1f),
                ikona = Icons.Rounded.Repeat,
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Pri tréningu na čas nikto nepočíta - „0 opakovaní" by vyzeralo ako chyba.
            if (s.opakovania == 0 && s.sekundyNaCas > 0) StatDlazdica(
                hodnota = formatujHodnotu(s.sekundyNaCas, Meranie.CAS.kluc),
                popis = "práce na čas",
                modifier = Modifier.weight(1f),
                ikona = Icons.Rounded.FitnessCenter,
            ) else StatDlazdica(
                hodnota = "$opakovania",
                popis = sklonuj(s.opakovania, "opakovanie", "opakovania", "opakovaní") + " spolu",
                modifier = Modifier.weight(1f),
                ikona = Icons.Rounded.FitnessCenter,
            )
            StatDlazdica(
                hodnota = formatujHodnotu(sekundy, Meranie.VYDRZ.kluc),
                popis = "vo výdržiach",
                modifier = Modifier.weight(1f),
                ikona = Icons.Rounded.HourglassBottom,
            )
        }
        if (s.zatazenie.isNotEmpty()) KartaSvalov(s.zatazenie)
        if (s.rekordy.isNotEmpty()) {
            NadpisSekcie("Osobné rekordy")
            s.rekordy.forEach { KartaRekordu(it) }
        }
        if (s.postupy.isNotEmpty()) {
            NadpisSekcie("Rebríky")
            s.postupy.forEach { KartaPostupu(it) }
        }
        if (s.nabuduce.isNotEmpty()) {
            NadpisSekcie("Nabudúce")
            TonovanaKarta(vnutorneOdsadenie = 14.dp) {
                s.nabuduce.forEach { riadok ->
                    Text(riadok, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 3.dp))
                }
                Text(
                    "Dávka sa ráta z tvojich odpovedí: splnené s rezervou = o krok viac, na doraz = rovnako, " +
                        "nesplnené = toľko, koľko išlo. Horný cieľ s rezervou v dvoch sériách = ťažší stupeň.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        if (s.naCas.isNotEmpty()) {
            NadpisSekcie("Bolo niečo ľahké?")
            TonovanaKarta(vnutorneOdsadenie = 14.dp) {
                Text(
                    "Na čas sa nepýtam, koľko si mal ešte v sebe, preto sa stupne samy neposunú. " +
                        "Ťukni na to, čo bolo ľahké — nabudúce dostaneš ťažší cvik.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    s.naCas.forEach { r ->
                        FilterChip(
                            selected = r.posunute,
                            onClick = { naLahke(r.rebrikId) },
                            label = { Text(if (!r.posunute) r.nazov else "${r.nazov}: " + (r.kgViac?.let { formatujKilogramy(it) } ?: "stupeň ${r.uroven + 1}")) },
                        )
                    }
                }
            }
        }
        s.partner?.let { SuhrnDruheho(it) }
    }
}

/** Čo si dnes precvičil: mapa svalov a tri najviac zaťažené partie. */
@Composable
private fun KartaSvalov(zatazenie: Map<Partia, Double>) {
    TonovanaKarta(vnutorneOdsadenie = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MapaTela(Zatazenie.intenzity(zatazenie), Modifier.height(170.dp), popis = "Dnes precvičené")
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Dnes najviac", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Zatazenie.hlavne(zatazenie).forEach { p ->
                    Text(p.nazov, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}

@Composable
private fun SuhrnDruheho(p: SuhrnPartnera) {
    val farba = Color(p.farba)
    NadpisSekcie(p.meno)
    TonovanaKarta(farba = farba, vnutorneOdsadenie = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Inicialka(p.meno, farba, 44.dp)
            Spacer(Modifier.width(14.dp))
            Text(
                "${p.serie} ${sklonuj(p.serie, "séria", "série", "sérií")} zapísaných",
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
    p.rekordy.forEach { KartaRekordu(it) }
    p.postupy.forEach { KartaPostupu(it) }
}

/** Počítadlo, ktoré pri prvom zobrazení „nabehne" od nuly ku skutočnej hodnote. */
@Composable
private fun rememberPocitadlo(ciel: Int): Int {
    val hodnota = remember { Animatable(0f) }
    LaunchedEffect(ciel) {
        hodnota.animateTo(ciel.toFloat(), tween(900, easing = FastOutSlowInEasing))
    }
    return hodnota.value.roundToInt()
}

@Composable
private fun KartaRekordu(r: Rekord) {
    val farba = MaterialTheme.colorScheme.primary
    TonovanaKarta(farba = farba, vnutorneOdsadenie = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(farba.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = farba, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(14.dp))
            Text(
                r.nazov,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "${formatujHodnotu(r.predtym, r.meranie)} → ",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = Grotesk),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                formatujHodnotu(r.hodnota, r.meranie),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = farba,
            )
        }
    }
}

@Composable
private fun KartaPostupu(p: PrehravacPostup) {
    val farba = if (p.vyssie) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    TonovanaKarta(farba = if (p.vyssie) farba else null, vnutorneOdsadenie = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (p.vyssie) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown,
                contentDescription = null,
                tint = farba,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.width(14.dp))
            Text(p.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        }
    }
}

// ---------------------------------------------------------------- formátovanie

/** Stopky „4:05" alebo „1:02:03". */
private fun formatujStopky(ms: Long): String {
    val s = (ms / 1000L).coerceAtLeast(0L)
    val h = s / 3600L
    val m = (s % 3600L) / 60L
    val sek = s % 60L
    return if (h > 0L) "%d:%02d:%02d".format(h, m, sek) else "%d:%02d".format(m, sek)
}

private fun String.replaceLast(co: String, za: String): String {
    val i = lastIndexOf(co)
    return if (i < 0) this else substring(0, i) + za + substring(i + co.length)
}
