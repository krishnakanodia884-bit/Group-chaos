package com.groupchaos.app.health

enum class ListenerStatus {
    ACTIVE,
    DISCONNECTED,
    PERMISSION_OFF
}

/**
 * Pure Kotlin state resolution keeping permission grant and live listener binding distinct.
 */
object CaptureHealthLogic {
    fun resolveStatus(
        isPermissionGranted: Boolean,
        isListenerConnected: Boolean
    ): ListenerStatus {
        return when {
            !isPermissionGranted -> ListenerStatus.PERMISSION_OFF
            isListenerConnected -> ListenerStatus.ACTIVE
            else -> ListenerStatus.DISCONNECTED
        }
    }
}
