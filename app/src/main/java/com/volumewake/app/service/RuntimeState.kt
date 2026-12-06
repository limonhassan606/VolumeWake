package com.volumewake.app.service

import com.volumewake.app.core.Gesture
import com.volumewake.app.core.InputSource
import kotlinx.coroutines.flow.MutableStateFlow

/** Problems the UI can show. Each maps to a translatable string in the UI layer. */
enum class RuntimeError {
    ACCESSIBILITY_NOT_CONNECTED,
    AUDIO_FAILED,
    MEDIA_SESSION_FAILED,
    ACTION_FAILED,
    SERVICE_BLOCKED,
    OVERLAY_FAILED,
}

/** One recognised gesture, for the "try your gestures" panel and diagnostics. */
data class GestureEvent(
    val gesture: Gesture,
    val source: InputSource,
    val atMs: Long,
    /** True if the bound action was actually executed. */
    val executed: Boolean,
)

/** Live, in-memory status shared between the service, the accessibility service and the UI. */
class RuntimeState {
    val serviceRunning = MutableStateFlow(false)
    val accessibilityConnected = MutableStateFlow(false)
    val keepAliveActive = MutableStateFlow(false)
    val lastGesture = MutableStateFlow<GestureEvent?>(null)
    val lastError = MutableStateFlow<RuntimeError?>(null)

    /**
     * While true (a test panel is visible) gestures are detected and shown but their actions are
     * not executed - otherwise testing a "lock screen" gesture would lock the phone.
     */
    val testMode = MutableStateFlow(false)
}
