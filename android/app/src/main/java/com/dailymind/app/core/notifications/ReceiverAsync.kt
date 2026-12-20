package com.dailymind.app.core.notifications

import android.content.BroadcastReceiver
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/**
 * Runs [block] off the main thread while keeping the receiver alive. Android allows about
 * 10 seconds, so work is cut off after 8. Callers write to the local database first, so only
 * the network push can be cut short, and the sync job retries it.
 */
internal fun BroadcastReceiver.goAsyncWithTimeout(block: suspend CoroutineScope.() -> Unit) {
    val pending = goAsync()
    receiverScope.launch {
        try {
            withTimeoutOrNull(8_000L) { block() }
        } catch (t: Throwable) {
            Log.w("DailyMindReceiver", "Receiver work failed", t)
        } finally {
            pending.finish()
        }
    }
}
