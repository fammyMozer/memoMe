package com.memome.app.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.memome.app.alarm.AlarmScheduler
import com.memome.app.model.Memo
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * Runs about every 15 minutes, even when the app is closed, so reminders that
 * family members shared or changed get scheduled on this phone.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val user = FirebaseAuth.getInstance().currentUser ?: return Result.success()
        val email = user.email ?: return Result.success()
        return try {
            val snapshot = FirebaseFirestore.getInstance()
                .collection("memos")
                .whereArrayContains("members", email)
                .get()
                .await()
            val memos = snapshot.documents.map { Memo.fromSnapshot(it) }
            AlarmScheduler.sync(applicationContext, memos, email, user.uid)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val NAME = "memome-sync"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build(),
                )
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
