package com.ember.reader.ui.reader.common

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * When the user last touched the screen or pressed a key, by [SystemClock.elapsedRealtime].
 * Fed by MainActivity's onUserInteraction, which Android calls for every touch going down and
 * every key, volume buttons included; a drag or a scroll counts once, when it starts.
 */
object UserActivity {
    private val _lastInteraction = MutableStateFlow(SystemClock.elapsedRealtime())
    val lastInteraction: StateFlow<Long> = _lastInteraction.asStateFlow()

    fun record() {
        _lastInteraction.value = SystemClock.elapsedRealtime()
    }
}
