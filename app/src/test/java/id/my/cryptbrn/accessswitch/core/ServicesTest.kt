package id.my.cryptbrn.accessswitch.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServicesTest {
    private val fluid = "com.fb.fluid/.MainAccessibilityService"
    private val kvaesitso = "de.mm20.launcher2.release/de.mm20.launcher2.globalactions.LauncherAccessibilityService"
    private val bitwarden = "com.x8bit.bitwarden/.Accessibility.AccessibilityService"
    private val on = setOf(fluid, kvaesitso)

    @Test
    fun readsTheListThePhoneStores() {
        assertEquals(on, parseServices("$fluid:$kvaesitso"))
        assertEquals(setOf(fluid), parseServices(":$fluid:"))
        assertEquals(emptySet<String>(), parseServices(""))
        assertEquals(emptySet<String>(), parseServices(null))
    }

    @Test
    fun turningOnAddsOnlyThePickedApps() {
        assertEquals(on + bitwarden, targetServices(on, setOf(bitwarden), on = true))
    }

    @Test
    fun turningOffRemovesOnlyThePickedApps() {
        val enabled = on + bitwarden

        assertEquals(setOf(kvaesitso), targetServices(enabled, setOf(fluid, bitwarden), on = false))
    }

    @Test
    fun nothingPickedChangesNothing() {
        assertEquals(on, targetServices(on, emptySet(), on = true))
        assertEquals(on, targetServices(on, emptySet(), on = false))
    }

    @Test
    fun theSwitchIsOnOnlyWhenEveryPickedAppIsOn() {
        assertFalse(isAllOn(emptySet(), on))
        assertFalse(isAllOn(on + bitwarden, on))
        assertTrue(isAllOn(setOf(fluid), on))

        assertTrue(isAnyOn(on + bitwarden, on))
        assertFalse(isAnyOn(setOf(bitwarden), on))
    }
}
