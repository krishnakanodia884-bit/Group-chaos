package com.groupchaos.app.health

import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureHealthLogicTest {

    @Test
    fun returnsActiveWhenPermissionGrantedAndListenerBound() {
        assertEquals(
            ListenerStatus.ACTIVE,
            CaptureHealthLogic.resolveStatus(isPermissionGranted = true, isListenerConnected = true)
        )
    }

    @Test
    fun returnsDisconnectedWhenPermissionGrantedAndListenerUnbound() {
        assertEquals(
            ListenerStatus.DISCONNECTED,
            CaptureHealthLogic.resolveStatus(isPermissionGranted = true, isListenerConnected = false)
        )
    }

    @Test
    fun returnsPermissionOffEvenIfStaleConnectedFlagIsTrue() {
        assertEquals(
            ListenerStatus.PERMISSION_OFF,
            CaptureHealthLogic.resolveStatus(isPermissionGranted = false, isListenerConnected = true)
        )
        assertEquals(
            ListenerStatus.PERMISSION_OFF,
            CaptureHealthLogic.resolveStatus(isPermissionGranted = false, isListenerConnected = false)
        )
    }
}
