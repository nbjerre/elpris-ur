package dk.kartoffel.elpris

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Vækker appen lige efter hver hele time, så boksen viser den nye times pris.
 * Mange urskiver (fx OnePlus) bruger ikke "tidsplanen" fra boksen, så vi beder selv urskiven om at opdatere.
 * Henter intet fra nettet – læser kun de gemte priser.
 */
class TimeSkifter : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        PrisArbejder.opdaterUrskive(c)
        planlaeg(c)
        // Er priserne ved at slippe op (under 6 timer tilbage), så bed om en hentning.
        if (Priser.kommende(c).size < 6) PrisArbejder.hentNu(c)
    }

    companion object {
        fun planlaeg(c: Context) {
            val am = c.getSystemService(AlarmManager::class.java)
            val pi = PendingIntent.getBroadcast(c, 1, Intent(c, TimeSkifter::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val nu = System.currentTimeMillis()
            val naesteTime = (nu / 3_600_000 + 1) * 3_600_000 + 5_000 // 5 sek. efter hel time
            if (am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, naesteTime, pi)
            } else {
                am.setWindow(AlarmManager.RTC_WAKEUP, naesteTime, 60_000, pi)
            }
        }
    }
}
