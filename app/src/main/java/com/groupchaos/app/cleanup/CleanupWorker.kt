package com.groupchaos.app.cleanup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.groupchaos.app.GroupChaosApp

class CleanupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        return runCatching {
            val repository = (applicationContext as GroupChaosApp).repository
            repository.deleteExpiredMessages()
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}
