package de.endurofit.klaus

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import de.endurofit.data.Repo
import java.util.concurrent.TimeUnit

/** Alle paar Stunden nachsehen, auch wenn die App zu ist: Was unterwegs eingetragen wurde, geht zu Hause hinüber. */
class KlausWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        Repo.init(applicationContext)
        KlausSync.sync(applicationContext)
        return Result.success()
    }

    companion object {
        private const val NAME = "klaus"

        fun planen(ctx: Context) {
            val wm = WorkManager.getInstance(ctx)
            if (!KlausSync.gekoppelt.value) { wm.cancelUniqueWork(NAME); return }
            wm.enqueueUniquePeriodicWork(
                NAME, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequest.Builder(KlausWorker::class.java, 3, TimeUnit.HOURS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build()).build(),
            )
        }
    }
}
