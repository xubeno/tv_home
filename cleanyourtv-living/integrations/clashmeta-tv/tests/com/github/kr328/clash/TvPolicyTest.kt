package com.github.kr328.clash

import org.junit.Assert.*
import org.junit.Test

class TvPolicyTest {
    @Test fun latencyBoundariesAndUnknownStatesAreDistinct() {
        assertEquals(TvPolicy.Latency.Unknown, TvPolicy.latency(0))
        assertEquals(TvPolicy.Latency.Unknown, TvPolicy.latency(65535))
        assertEquals(TvPolicy.Latency.Fast, TvPolicy.latency(100))
        assertEquals(TvPolicy.Latency.Medium, TvPolicy.latency(101))
        assertEquals(TvPolicy.Latency.Medium, TvPolicy.latency(200))
        assertEquals(TvPolicy.Latency.Slow, TvPolicy.latency(201))
        assertEquals("未测速", TvPolicy.latencyText(0))
        assertEquals("超时", TvPolicy.latencyText(65535))
    }
    @Test fun nestedGroupsResolveToTheActualNodeAndRejectCycles() {
        assertEquals("Node A", TvPolicy.resolvedLeaf("Main", mapOf("Main" to "Auto", "Auto" to "Node A")))
        assertNull(TvPolicy.resolvedLeaf("Main", mapOf("Main" to "Auto", "Auto" to "Main")))
        assertNull(TvPolicy.resolvedLeaf("Main", mapOf("Main" to "")))
    }
    @Test fun wakingCannotStartANewBootOrAnUnrequestedSession() {
        assertTrue(TvPolicy.mayResume(true, true, 5, 5, 100, 90))
        assertFalse(TvPolicy.mayResume(true, true, 5, 6, 100, 90))
        assertFalse(TvPolicy.mayResume(false, true, 5, 5, 100, 90))
        assertFalse(TvPolicy.mayResume(true, false, 5, 5, 100, 90))
        assertFalse(TvPolicy.mayResume(true, true, -1, -1, 100, 90))
        assertFalse(TvPolicy.mayResume(true, true, 5, 5, 100, 100))
    }
    @Test fun subscriptionInputRequiresAnHttpUrlRatherThanANodeOrLocalFile() {
        assertTrue(TvPolicy.validSubscription("https://example.test/subscription?token=private"))
        assertFalse(TvPolicy.validSubscription("vless://example.test"))
        assertFalse(TvPolicy.validSubscription("file:///private/config.yaml"))
        assertFalse(TvPolicy.validSubscription("https://"))
    }
    @Test fun automaticAndFallbackGroupsAreNotPresentedAsManualSelectors() {
        assertTrue(TvPolicy.selectable("Selector"))
        assertFalse(TvPolicy.selectable("URLTest"))
        assertFalse(TvPolicy.selectable("Fallback"))
    }
}
