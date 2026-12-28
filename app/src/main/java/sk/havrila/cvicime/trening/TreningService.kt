package sk.havrila.cvicime.trening

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import sk.havrila.cvicime.CvicimeApp
import sk.havrila.cvicime.MainActivity
import sk.havrila.cvicime.R

/**
 * Drží tréning nažive, kým je používateľ v prehrávači. Spúšťa a zastavuje ju ViewModel
 * prehrávača (nie obrazovka) - otočenie displeja ju teda nepreruší.
 *
 * Nepočíta odpočet - ten beží v prehrávači a je viazaný na [android.os.SystemClock.elapsedRealtime],
 * takže neuteká. Úlohou služby je len zabrániť tomu, aby systém appku uspal alebo zabil
 * uprostred série, keď si používateľ zhasne obrazovku alebo prepne na inú appku.
 *
 * Typ specialUse je zámerný - dataSync má na Androide 15 časový limit a health by
 * vyžadoval runtime oprávnenie na rozpoznávanie aktivity, ktoré nepotrebujeme.
 */
class TreningService : Service() {

    /** Čo sa ukazuje v oznámení; [koniec] = koniec odpočtu (elapsedRealtime) alebo null. */
    data class Obsah(val titulok: String, val text: String, val koniec: Long? = null)

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            AKCIA_STOP -> {
                // Len toto konkrétne spustenie - ak medzitým prišiel nový štart, služba žije ďalej.
                zastav(startId)
                return START_NOT_STICKY
            }
            AKCIA_UKONCIT -> {
                // Ukončiť z notifikácie = to isté ako v prehrávači: uzavrie tréning aj so súhrnom.
                val ukonci = naUkoncenie
                if (ukonci != null) ukonci() else zastav(startId)
                return START_NOT_STICKY
            }
        }

        spustiVPopredi()
        drzBdely()
        // Bez prehrávača nemá služba čo strážiť - po zabití procesu sa nemá sama obnoviť.
        return START_NOT_STICKY
    }

    private fun spustiVPopredi() {
        val oznamenie = postavOznamenie(this, obsah)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(ID_OZNAMENIA, oznamenie, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ID_OZNAMENIA, oznamenie)
        }
    }

    @Suppress("WakelockTimeout")
    private fun drzBdely() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "cvicime:trening").apply {
            setReferenceCounted(false)
            // Poistka: aj keby sa služba nezastavila korektne, wake lock po 3 h padne sám.
            acquire(3 * 60 * 60 * 1000L)
        }
    }

    private fun zastav(startId: Int) {
        // stopSelfResult vráti false, keď po STOP prišiel ešte nový štart - vtedy sa nič neruší.
        if (!stopSelfResult(startId)) return
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent): IBinder? = null

    companion object {
        private const val ID_OZNAMENIA = 1001
        private const val AKCIA_STOP = "sk.havrila.cvicime.STOP_TRENING"
        private const val AKCIA_UKONCIT = "sk.havrila.cvicime.UKONCIT_TRENING"

        /** Naposledy ukázaný obsah - služba sa spúšťa asynchrónne a nesmie ho prepísať všeobecným textom. */
        @Volatile
        private var obsah = Obsah("Cvičíme", "Prebieha tréning")

        /** Nastavuje model prehrávača, kým tréning beží. */
        @Volatile
        var naUkoncenie: (() -> Unit)? = null

        fun spusti(context: Context, popis: String) {
            obsah = Obsah(context.getString(R.string.app_name), popis)
            context.startForegroundService(Intent(context, TreningService::class.java))
        }

        /** Prepíše text oznámenia; volať len kým služba beží (inak by oznámenie ostalo visieť). */
        fun aktualizuj(context: Context, novy: Obsah) {
            if (novy == obsah) return
            obsah = novy
            // Bez povolenia na oznámenia systém volanie ticho zahodí.
            context.getSystemService(NotificationManager::class.java)?.notify(ID_OZNAMENIA, postavOznamenie(context, novy))
        }

        private fun postavOznamenie(context: Context, o: Obsah): Notification {
            val otvor = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_IMMUTABLE,
            )
            val stop = PendingIntent.getService(
                context,
                1,
                Intent(context, TreningService::class.java).setAction(AKCIA_UKONCIT),
                PendingIntent.FLAG_IMMUTABLE,
            )
            val zostava = o.koniec?.let { it - SystemClock.elapsedRealtime() }?.takeIf { it > 0 }
            return NotificationCompat.Builder(context, CvicimeApp.KANAL_TRENING)
                .setContentTitle(o.titulok)
                .setContentText(o.text)
                .setSmallIcon(R.drawable.ic_notifikacia)
                .setOngoing(true)
                .setSilent(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(otvor)
                .apply {
                    // Odpočet kreslí systém sám - appka nemusí oznámenie každú sekundu prepisovať.
                    setShowWhen(zostava != null)
                    if (zostava != null) {
                        setWhen(System.currentTimeMillis() + zostava)
                        setUsesChronometer(true)
                        setChronometerCountDown(true)
                    }
                }
                .addAction(0, "Ukončiť", stop)
                .build()
        }

        fun zastav(context: Context) {
            context.startService(Intent(context, TreningService::class.java).setAction(AKCIA_STOP))
        }
    }
}
