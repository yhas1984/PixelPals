package com.pixelpals.app.core.overlay

import org.junit.Assert.assertEquals
import org.junit.Test

class OverlayPermissionIntentTest {
    @Test
    fun `package uri targets this app`() {
        assertEquals("package:com.pixelpals.app", OverlayPermissionIntent.packageUri("com.pixelpals.app"))
    }
}
