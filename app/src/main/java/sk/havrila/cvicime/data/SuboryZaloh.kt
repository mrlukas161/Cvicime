package sk.havrila.cvicime.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Súbory záloh v spoločnom priečinku Downloads (cez MediaStore - bez povolení). */
object SuboryZaloh {

    private const val TAG = "SuboryZaloh"
    private const val PREDPONA_AUTO = "cvicime-auto"
    private const val PRIECINOK_AUTO = "Cvicime"
    private const val PONECHAT = 4
    private const val PO_DNOCH = 7L

    /** Automatická záloha potrebuje Android 10 - starší spoločný priečinok bez povolenia nedá. */
    val autoSaDa get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    private val zamok = Mutex()

    /** Vráti názov súboru; keď sa zapísať nepodarí, vyhodí výnimku (nikdy netvrdí úspech bez súboru). */
    suspend fun uloz(context: Context, repo: Repozitar, predpona: String, podpriecinok: String? = null): String {
        val json = repo.exportujJson()
        val cas = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss"))
        val nazov = "$predpona-$cas.json"
        return withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                // Android 8 a 9 spoločný priečinok bez povolenia nedá - súbor ide do priečinka appky.
                val priecinok = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: error("úložisko nie je dostupné")
                File(priecinok, nazov).writeText(json)
                return@withContext "$nazov (priečinok appky)"
            }
            val hodnoty = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, nazov)
                put(MediaStore.Downloads.MIME_TYPE, "application/json")
                if (podpriecinok != null) put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$podpriecinok")
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, hodnoty)
                ?: error("súbor sa nepodarilo vytvoriť")
            try {
                val von = context.contentResolver.openOutputStream(uri) ?: error("do súboru sa nedá zapisovať")
                von.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            } catch (t: Throwable) {
                // Polovičný súbor by neskôr vyzeral ako platná záloha.
                runCatching { context.contentResolver.delete(uri, null, null) }
                throw t
            }
            nazov
        }
    }

    /** Raz za 7 dní a len keď od poslednej zálohy pribudol tréning. */
    fun jeCas(zapnuta: Boolean, dnes: Long, poslednaDen: Long, poslednyTrening: Long, zalohovanyTrening: Long): Boolean =
        zapnuta && poslednyTrening > 0 && poslednyTrening != zalohovanyTrening && dnes - poslednaDen >= PO_DNOCH

    /**
     * Týždenná záloha do Downloads/Cvicime. Beží potichu; chyba nič nepokazí a skúsi sa znova pri
     * ďalšom otvorení. Staršie než posledné štyri sa zmažú - len tie, čo appka sama vytvorila.
     */
    suspend fun autoAkTreba(context: Context, repo: Repozitar) {
        if (!autoSaDa) return
        zamok.withLock {
            runCatching {
                val trening = repo.denik.poslednyTrening()?.id ?: return@runCatching
                val p = repo.prefs
                if (!jeCas(p.autoZaloha, repo.dnes(), p.autoZalohaDen, trening, p.autoZalohaTrening)) return@runCatching
                uloz(context, repo, PREDPONA_AUTO, PRIECINOK_AUTO)
                p.autoZalohaDen = repo.dnes()
                p.autoZalohaTrening = trening
                withContext(Dispatchers.IO) { upratajStare(context) }
            }.onFailure { Log.w(TAG, "Automatická záloha zlyhala: ${it.message}") }
        }
    }

    private fun upratajStare(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        // Bez povolenia vidí MediaStore len vlastné súbory appky, cudzie sa sem nedostanú.
        val stare = context.contentResolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Downloads._ID),
            "${MediaStore.Downloads.DISPLAY_NAME} LIKE ? AND ${MediaStore.Downloads.RELATIVE_PATH} = ? AND ${MediaStore.Downloads.OWNER_PACKAGE_NAME} = ?",
            arrayOf("$PREDPONA_AUTO-%", "${Environment.DIRECTORY_DOWNLOADS}/$PRIECINOK_AUTO/", context.packageName),
            "${MediaStore.Downloads.DISPLAY_NAME} DESC",
        )?.use { c -> buildList { while (c.moveToNext()) add(c.getLong(0)) } }.orEmpty().drop(PONECHAT)
        stare.forEach { id ->
            runCatching { context.contentResolver.delete(ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id), null, null) }
        }
    }
}
