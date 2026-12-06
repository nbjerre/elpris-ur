package dk.kartoffel.elpris

import android.content.ComponentName
import android.content.Context
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Henter priser 4 gange i døgnet (kun når der er net). Det koster næsten ingen strøm. */
class PrisArbejder(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            Priser.hentOgGem(applicationContext)
            opdaterUrskive(applicationContext)
            Result.success()
        } catch (e: Exception) {
            android.util.Log.w("Elpris", "Hentning fejlede: $e", e)
            if (runAttemptCount < 5) Result.retry() else Result.failure()
        }
    }

    companion object {
        private val net = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun planlaeg(c: Context) {
            TimeSkifter.planlaeg(c)
            WorkManager.getInstance(c).enqueueUniquePeriodicWork("elpris", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<PrisArbejder>(6, TimeUnit.HOURS).setConstraints(net)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES).build())
        }

        fun hentNu(c: Context) {
            // KEEP: er en hentning allerede i gang, så lad den køre færdig i stedet for at starte forfra.
            WorkManager.getInstance(c).enqueueUniqueWork("elpris-nu", ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<PrisArbejder>().setConstraints(net).build())
        }

        fun opdaterUrskive(c: Context) {
            ComplicationDataSourceUpdateRequester.create(c, ComponentName(c, ElprisKomplikation::class.java))
                .requestUpdateAll()
        }
    }
}
