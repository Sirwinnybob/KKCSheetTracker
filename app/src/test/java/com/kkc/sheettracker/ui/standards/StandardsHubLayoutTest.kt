package com.kkc.sheettracker.ui.standards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StandardsHubLayoutTest {

    @Test
    fun `unbuilt sections collapse into one coming soon line`() {
        assertEquals("Coming soon: Door Profiles · KKC Standards", standardsComingSoonLine())
    }

    @Test
    fun `no line once every section is live`() {
        assertNull(standardsComingSoonLine(listOf(StandardsTile.MOLDING, StandardsTile.SAFETY)))
    }

    @Test
    fun `every live section has a description for its row`() {
        assertTrue(StandardsTile.entries.filter { it.enabled }.all { it.description.isNotBlank() })
    }
}
