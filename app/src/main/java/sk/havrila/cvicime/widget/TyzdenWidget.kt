package sk.havrila.cvicime.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import sk.havrila.cvicime.MainActivity
import sk.havrila.cvicime.R
import sk.havrila.cvicime.data.Repozitar
import sk.havrila.cvicime.ui.komponenty.SKRATKY_DNI
import sk.havrila.cvicime.ui.komponenty.sklonuj
import java.time.LocalDate
import java.time.ZoneId

/**
 * Widget na ploche: ktoré dni tohto týždňa sa cvičilo a tlačidlo do dnešného tréningu.
 * Zámerne bez počítadla súvislých dní - cvičí sa nepravidelne a prerušená séria by len trestala.
 */
class TyzdenWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val cakaj = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching { obnov(context.applicationContext) }
            } finally {
                cakaj.finish()
            }
        }
    }

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(polnoc(context))
    }

    companion object {
        private const val KOD_POLNOC = 3001

        /** Prekreslí všetky widgety na ploche; keď žiadny nie je, nerobí nič. */
        suspend fun obnov(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, TyzdenWidget::class.java))
            if (ids.isEmpty()) return
            val repo = Repozitar.ziskaj(context)
            val dnes = repo.dnes()
            val dni = repo.denik.dniTreningovOd(repo.zaciatokTyzdna(dnes))
            manager.updateAppWidget(ids, vykresli(context, dnes, repo.zaciatokTyzdna(dnes), dni))
            naplanujPolnoc(context, dnes)
        }

        /** [dni] = epochDay každého dokončeného tréningu týždňa (viac tréningov za deň = viackrát). */
        internal fun vykresli(context: Context, dnes: Long, pondelok: Long, dni: List<Long>): RemoteViews {
            val v = RemoteViews(context.packageName, R.layout.widget_tyzden)
            val pocet = dni.size
            v.setTextViewText(
                R.id.widget_titulok,
                if (pocet == 0) "Tento týždeň" else "$pocet ${sklonuj(pocet, "tréning", "tréningy", "tréningov")} tento týždeň",
            )
            v.setTextViewText(R.id.widget_popis, if (dnes in dni) "Dnes máš odcvičené" else "Dnes ešte nie")
            v.removeAllViews(R.id.widget_dni)
            for (i in 0 until 7) {
                val den = pondelok + i
                val d = RemoteViews(context.packageName, R.layout.widget_den)
                d.setTextViewText(R.id.widget_den, SKRATKY_DNI[i])
                d.setInt(
                    R.id.widget_den, "setBackgroundResource",
                    when {
                        den in dni -> R.drawable.widget_den_hotovy
                        den == dnes -> R.drawable.widget_den_dnes
                        else -> R.drawable.widget_den_prazdny
                    },
                )
                if (den in dni) d.setTextColor(R.id.widget_den, context.getColor(R.color.widget_na_akcente))
                v.addView(R.id.widget_dni, d)
            }
            val otvor = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE,
            )
            v.setOnClickPendingIntent(R.id.widget_koren, otvor)
            v.setOnClickPendingIntent(R.id.widget_cvicit, otvor)
            return v
        }

        private fun polnoc(context: Context) = PendingIntent.getBroadcast(
            context, KOD_POLNOC,
            Intent(context, TyzdenWidget::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_IDS,
                    AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, TyzdenWidget::class.java)),
                ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        /** Nový deň = iný krúžok. Bez budenia telefónu - prekreslí sa, keď sa displej najbližšie rozsvieti. */
        private fun naplanujPolnoc(context: Context, dnes: Long) {
            val kedy = LocalDate.ofEpochDay(dnes + 1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 60_000L
            context.getSystemService(AlarmManager::class.java)?.set(AlarmManager.RTC, kedy, polnoc(context))
        }
    }
}
