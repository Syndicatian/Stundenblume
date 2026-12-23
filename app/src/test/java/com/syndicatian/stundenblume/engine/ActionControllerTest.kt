package com.syndicatian.stundenblume.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionControllerTest {

    @Test
    fun suppressesRapidDuplicateActionsWithinCooldown() {
        var now = 1_000L
        var count = 0
        val controller = ActionController { now }

        assertTrue(controller.tryTriggerAction(650L) { count++; true })
        assertEquals(1, count)

        now += 200L
        assertFalse(controller.tryTriggerAction(650L) { count++; true })
        assertEquals(1, count)

        now = 1_650L
        assertTrue(controller.tryTriggerAction(650L) { count++; true })
        assertEquals(2, count)
    }
}
