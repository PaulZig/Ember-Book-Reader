package com.ember.reader.ui.reader.common

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ember.reader.core.model.KeepScreenOn
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

/**
 * Holds the screen on while the reader is on screen, as [mode] asks: always, never, or until
 * the reader has gone untouched for a while. [forceOn] holds it regardless, for a page that
 * moves or is read out by itself and so gets no touches.
 */
@Composable
fun ReaderKeepScreenOn(mode: KeepScreenOn, forceOn: Boolean) {
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state by lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    val resumed = state.isAtLeast(Lifecycle.State.RESUMED)

    LaunchedEffect(mode, forceOn, resumed) {
        val idleMinutes = mode.idleMinutes
        when {
            !resumed -> view.keepScreenOn = false
            forceOn || mode == KeepScreenOn.ALWAYS -> view.keepScreenOn = true
            idleMinutes == null -> view.keepScreenOn = false
            else -> {
                // Opening the reader, or coming back to it, counts as reading.
                UserActivity.record()
                holdScreenWhileActive(
                    lastActivity = UserActivity.lastInteraction,
                    timeoutMillis = idleMinutes * 60_000L,
                    now = SystemClock::elapsedRealtime,
                    setKeepOn = { view.keepScreenOn = it },
                )
            }
        }
    }
    DisposableEffect(view) {
        onDispose { view.keepScreenOn = false }
    }
}

/**
 * Keeps the screen on until [timeoutMillis] after the latest of [lastActivity], then lets it go;
 * new activity takes it again. One wait at a time, restarted by each activity, however many
 * come. Runs until cancelled.
 */
internal suspend fun holdScreenWhileActive(
    lastActivity: Flow<Long>,
    timeoutMillis: Long,
    now: () -> Long,
    setKeepOn: (Boolean) -> Unit,
) {
    lastActivity.collectLatest { last ->
        val remaining = timeoutMillis - (now() - last)
        if (remaining > 0) {
            setKeepOn(true)
            delay(remaining)
        }
        setKeepOn(false)
    }
}
