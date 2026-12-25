package sk.havrila.cvicime.aktualizacia

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import sk.havrila.cvicime.BuildConfig
import sk.havrila.cvicime.data.Prefs
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Aktualizácia priamo z GitHub Releases.
 *
 * Verzia sa NEČÍTA z názvu tagu, ale z názvu APK súboru (`cvicime-<versionCode>.apk`).
 * Dôvod: versionCode je jediné, čo Android pri inštalácii naozaj porovnáva,
 * a názov tagu sa dá ľahko preklepnúť.
 *
 * Inštaluje sa klasickým ACTION_VIEW intentom. PackageInstaller session cesta je
 * zámerne nepoužitá - v predošlom projekte ju HyperOS obmedzoval, prvá inštalácia
 * vždy padla a nič to nešetrilo, lebo Mi kontrola pred inštaláciou sa ukáže tak či tak.
 */
object AppUpdater {

    private const val TAG = "AppUpdater"
    private const val API = "https://api.github.com/repos/mrlukas161/Cvicime/releases/latest"
    private val NAZOV_APK = Regex("""cvicime-(\d+)\.apk""")
    private const val DEN_MS = 24 * 60 * 60 * 1000L

    data class NovaVerzia(
        val nazovVerzie: String,
        val versionCode: Int,
        val urlApk: String,
        val poznamky: String,
    )

    /** Výsledok kontroly - „nie je novšia" sa líši od „kontrola zlyhala" (bez internetu). */
    sealed interface Vysledok {
        data object Najnovsia : Vysledok
        data class Nova(val verzia: NovaVerzia) : Vysledok
        data object Zlyhalo : Vysledok
        /** Ladiaci build alebo kontrola už dnes prebehla. */
        data object Preskocene : Vysledok
    }

    /** Tá istá kontrola bez rozlíšenia chyby - pre volajúcich, ktorým stačí „je nová, alebo nie". */
    suspend fun zisti(context: Context, nasilu: Boolean): NovaVerzia? =
        (skontroluj(context, nasilu) as? Vysledok.Nova)?.verzia

    // Stav, ktorý prežije otočenie obrazovky (Activity sa vtedy znovu vytvorí, composable stav nie).
    private val appRozsah = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _ponuka = MutableStateFlow<NovaVerzia?>(null)
    /** Nájdená verzia, ktorú dialóg v MainActivity ponúka. */
    val ponuka: StateFlow<NovaVerzia?> = _ponuka.asStateFlow()
    private val _stahuje = MutableStateFlow(false)
    val stahuje: StateFlow<Boolean> = _stahuje.asStateFlow()
    private val _percenta = MutableStateFlow(0)
    val percenta: StateFlow<Int> = _percenta.asStateFlow()
    private val _chybaStiahnutia = MutableStateFlow<String?>(null)
    val chybaStiahnutia: StateFlow<String?> = _chybaStiahnutia.asStateFlow()
    @Volatile private var beziaceStiahnutie: Deferred<String?>? = null

    fun ponukni(verzia: NovaVerzia) { _ponuka.value = verzia }
    fun odlozPonuku() { _ponuka.value = null; _chybaStiahnutia.value = null }

    /**
     * Skontroluje novú verziu. `nasilu = false` kontroluje najviac raz denne.
     * Čas poslednej kontroly sa zapíše až po úspešnej odpovedi - zlyhaná kontrola nesmie
     * zablokovať ďalší pokus na celý deň.
     */
    suspend fun skontroluj(context: Context, nasilu: Boolean): Vysledok = withContext(Dispatchers.IO) {
        if (BuildConfig.DEBUG) return@withContext Vysledok.Preskocene // ladiaci build má iný podpis, nedá sa cezeň inštalovať

        val prefs = Prefs(context)
        val teraz = System.currentTimeMillis()
        if (!nasilu && teraz - prefs.poslednaKontrolaAktualizacie < DEN_MS) return@withContext Vysledok.Preskocene

        try {
            val spojenie = (URL(API).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Cvicime")
            }
            val kod = spojenie.responseCode
            if (kod != 200) {
                Log.i(TAG, "GitHub vrátil $kod")
                // 404 (súkromný repozitár / žiadne vydanie) je normálny stav = nič novšie; ostatné je chyba.
                if (kod == 404) {
                    prefs.poslednaKontrolaAktualizacie = teraz
                    return@withContext Vysledok.Najnovsia
                }
                return@withContext Vysledok.Zlyhalo
            }
            val telo = spojenie.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(telo)
            prefs.poslednaKontrolaAktualizacie = teraz // odpoveď prišla - kontrola sa počíta
            val prilohy = json.optJSONArray("assets") ?: return@withContext Vysledok.Najnovsia

            for (i in 0 until prilohy.length()) {
                val p = prilohy.getJSONObject(i)
                val zhoda = NAZOV_APK.find(p.optString("name")) ?: continue
                val kodVerzie = zhoda.groupValues[1].toIntOrNull() ?: continue
                if (kodVerzie <= BuildConfig.VERSION_CODE) return@withContext Vysledok.Najnovsia
                return@withContext Vysledok.Nova(
                    NovaVerzia(
                        nazovVerzie = json.optString("tag_name").removePrefix("v").substringBefore("-build"),
                        versionCode = kodVerzie,
                        urlApk = p.optString("browser_download_url"),
                        poznamky = json.optString("body").take(400),
                    )
                )
            }
            Vysledok.Najnovsia
        } catch (t: Throwable) {
            Log.i(TAG, "Kontrola aktualizácie zlyhala: ${t.message}")
            Vysledok.Zlyhalo
        }
    }

    /**
     * Android pustí inštaláciu z appky len s povolením „inštalovať neznáme aplikácie".
     * Kontroluje sa PRED sťahovaním - inak by sa zbytočne stiahlo 12 MB a používateľ
     * by narazil na stenu až na konci.
     */
    fun smieInstalovat(context: Context): Boolean =
        android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    /** Otvorí systémovú obrazovku, kde sa to povolenie zapína. */
    fun otvorPovolenie(context: Context) {
        val intent = Intent(
            android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            android.net.Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    /**
     * Stiahne APK do cache a otvorí systémový inštalátor. Beží v rozsahu appky, nie volajúceho:
     * otočenie obrazovky zruší composable, ale nie sťahovanie. Druhé volanie počas sťahovania
     * počká na to rozbehnuté. Priebeh je v [percenta].
     */
    suspend fun stiahniANainstaluj(
        context: Context,
        verzia: NovaVerzia,
        priebeh: (Int) -> Unit = {},
    ): String? {
        val app = context.applicationContext
        val beh = beziaceStiahnutie ?: appRozsah.async(start = CoroutineStart.LAZY) { stiahni(app, verzia, priebeh) }
            .also { beziaceStiahnutie = it; it.start() } // LAZY: aby sa dokončenie nepredbehlo so zápisom
        return beh.await()
    }

    /** To isté bez čakania na výsledok - výsledok sa ukáže cez [stahuje], [percenta] a [chybaStiahnutia]. */
    fun stiahniANainstalujVPozadi(context: Context, verzia: NovaVerzia) {
        val app = context.applicationContext
        if (beziaceStiahnutie != null) return
        val d = appRozsah.async(start = CoroutineStart.LAZY) { stiahni(app, verzia) {} }
        beziaceStiahnutie = d
        d.start()
    }

    private suspend fun stiahni(
        context: Context,
        verzia: NovaVerzia,
        priebeh: (Int) -> Unit,
    ): String? = withContext(Dispatchers.IO) {
        _stahuje.value = true
        _percenta.value = 0
        _chybaStiahnutia.value = null
        try {
            val priecinok = File(context.cacheDir, "aktualizacie").apply { mkdirs() }
            val subor = File(priecinok, "cvicime-${verzia.versionCode}.apk")

            val spojenie = (URL(verzia.urlApk).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 60_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Cvicime")
            }
            if (spojenie.responseCode !in 200..299) {
                val text = "Sťahovanie zlyhalo (${spojenie.responseCode}). Skús to neskôr."
                _chybaStiahnutia.value = text // inak by dialóg po ťuknutí neukázal nič
                return@withContext text
            }

            val celkom = spojenie.contentLength.toLong()
            var stiahnute = 0L
            spojenie.inputStream.use { vstup ->
                subor.outputStream().use { vystup ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = vstup.read(buffer)
                        if (n <= 0) break
                        vystup.write(buffer, 0, n)
                        stiahnute += n
                        if (celkom > 0) {
                            val p = ((stiahnute * 100) / celkom).toInt()
                            _percenta.value = p
                            priebeh(p)
                        }
                    }
                }
            }

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", subor)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) { context.startActivity(intent) }
            _ponuka.value = null
            null
        } catch (t: Throwable) {
            Log.e(TAG, "Inštalácia zlyhala: ${t.message}", t)
            val text = "Nepodarilo sa: ${t.message}"
            _chybaStiahnutia.value = text
            text
        } finally {
            _stahuje.value = false
            beziaceStiahnutie = null
        }
    }
}
