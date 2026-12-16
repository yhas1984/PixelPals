package com.pixelpals.app.core.ads

import org.junit.Assert.assertEquals
import org.junit.Test

class ConsentStateListenersTest {
    @Test
    fun notifiesActiveListenersAndStopsAfterRemoval() {
        val listeners = ConsentStateListeners()
        val received = mutableListOf<Boolean>()
        val listener = ConsentStateListener { canLoadAds -> received += canLoadAds }
        listeners.add(listener)
        listeners.notifyListeners(true)
        listeners.notifyListeners(false)
        listeners.remove(listener)
        listeners.notifyListeners(true)
        assertEquals(listOf(true, false), received)
    }

    @Test
    fun ignoresDuplicateRegistrationAndToleratesRemovalDuringNotification() {
        val listeners = ConsentStateListeners()
        var firstCalls = 0
        var secondCalls = 0
        val second = ConsentStateListener { secondCalls += 1 }
        val first = ConsentStateListener {
            firstCalls += 1
            listeners.remove(second)
        }
        listeners.add(first)
        listeners.add(first)
        listeners.add(second)
        listeners.notifyListeners(true)
        listeners.notifyListeners(true)
        assertEquals(2, firstCalls)
        assertEquals(1, secondCalls)
    }
}
