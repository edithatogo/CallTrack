// SPDX-License-Identifier: Apache-2.0
package com.markobl.calllogsync.slice

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.Operation
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.android.EntryPointAccessors
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Work inputs contain only opaque identity and generation; due times remain in authored storage.
 */
class CallbackReminderWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result =
        try {
            val coordinator =
                EntryPointAccessors.fromApplication(
                        applicationContext,
                        CallbackEntryPoint::class.java,
                    )
                    .coordinator()
            if (inputData.getBoolean(CallbackWork.RECOVERY, false)) {
                coordinator.reconcile()
                Result.success()
            } else {
                val id = inputData.getString(CallbackWork.ID)
                val generation = inputData.getLong(CallbackWork.GENERATION, -1)
                if (id == null || !CallbackPolicy.validId(id) || generation < 1) {
                    Result.failure()
                } else {
                    val running = currentCoroutineContext()
                    when (
                        coordinator.deliver(id, generation) {
                            running.ensureActive()
                            if (isStopped) throw CancellationException("Reminder stopped")
                        }
                    ) {
                        CallbackDelivery.EARLY,
                        CallbackDelivery.RECOVERY_REQUIRED -> Result.retry()

                        else -> Result.success()
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        }

    private companion object {
        const val MAX_RETRIES = 5
    }
}

internal class AndroidCallbackScheduler(context: Context) : CallbackScheduler {
    private val manager = WorkManager.getInstance(context.applicationContext)

    override suspend fun schedule(record: CallbackRecord) {
        val request =
            OneTimeWorkRequest.Builder(CallbackReminderWorker::class.java)
                .setInputData(
                    Data.Builder()
                        .putString(CallbackWork.ID, record.id)
                        .putLong(CallbackWork.GENERATION, record.generation)
                        .build(),
                )
                .setInitialDelay(
                    (record.dueAtMilliseconds - System.currentTimeMillis()).coerceAtLeast(0),
                    TimeUnit.MILLISECONDS,
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
                .addTag(CallbackWork.tag(record.id))
                .build()
        committed(
            manager.enqueueUniqueWork(CallbackWork.name(record), ExistingWorkPolicy.KEEP, request),
        )
    }

    override suspend fun cancel(id: String) {
        committed(manager.cancelAllWorkByTag(CallbackWork.tag(id)))
    }

    override suspend fun ensureRecovery() {
        val request =
            PeriodicWorkRequest.Builder(CallbackReminderWorker::class.java, 15, TimeUnit.MINUTES)
                .setInputData(Data.Builder().putBoolean(CallbackWork.RECOVERY, true).build())
                .build()
        committed(
            manager.enqueueUniquePeriodicWork(
                CallbackWork.RECOVERY_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            ),
        )
    }

    override suspend fun cancelRecovery() {
        committed(manager.cancelUniqueWork(CallbackWork.RECOVERY_NAME))
    }

    private suspend fun committed(operation: Operation) =
        withContext(Dispatchers.IO) {
            try {
                operation.result.get(CallbackWork.COMMIT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                ensureActive()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (interrupted: InterruptedException) {
                Thread.currentThread().interrupt()
                throw CancellationException("Scheduling interrupted", interrupted)
            } catch (failure: ExecutionException) {
                throw IllegalStateException("Reminder scheduling is unconfirmed", failure)
            } catch (failure: TimeoutException) {
                throw IllegalStateException("Reminder scheduling is unconfirmed", failure)
            }
        }
}

internal object CallbackWork {
    const val COMMIT_TIMEOUT_SECONDS = 10L
    const val ID = "callbackId"
    const val GENERATION = "generation"
    const val RECOVERY = "recovery"
    const val RECOVERY_NAME = "calltrack.callbacks.recovery"

    fun tag(id: String): String = "calltrack.callback.$id"

    fun name(record: CallbackRecord): String = "${tag(record.id)}.${record.generation}"
}
