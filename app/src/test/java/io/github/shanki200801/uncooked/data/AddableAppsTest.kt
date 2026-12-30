package io.github.shanki200801.uncooked.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AddableAppsTest {
    private fun app(pkg: String, label: String = pkg) = InstalledApp(pkg, label)

    private fun addable(vararg apps: InstalledApp, listed: Set<String> = emptySet(), excluded: Set<String> = emptySet()) =
        addableApps(apps.toList(), listed, excluded).map { it.pkg }

    @Test fun appsAreSortedByNameWhateverTheCase() {
        assertEquals(listOf("b", "c", "a"), addable(app("a", "zoo"), app("b", "Alpha"), app("c", "beta")))
    }

    @Test fun appsOfTheSameNameKeepAStableOrder() {
        assertEquals(listOf("a", "b"), addable(app("b", "Same"), app("a", "Same")))
    }

    @Test fun excludedAndListedAppsAreLeftOut() {
        val result = addable(app("own"), app("dialer"), app("mine"), app("free"),
            listed = setOf("mine"), excluded = setOf("own", "dialer"))
        assertEquals(listOf("free"), result)
    }

    @Test fun anAppWithSeveralLauncherIconsIsOfferedOnce() {
        assertEquals(listOf("a"), addable(app("a", "One"), app("a", "Two")))
    }

    @Test fun homeScreensSettingsThePhoneAppAndWeAreExcluded() {
        assertEquals(
            setOf("home.one", "home.two", "us", "com.android.settings", "phone"),
            excludedApps(listOf("home.one", "home.two"), "us", "phone"),
        )
        assertEquals(setOf("us", "com.android.settings"), excludedApps(emptyList(), "us", null))
    }

    @Test
    fun thePhonesOwnDialerIsKeptOutAsWellAsTheChosenOne() {
        assertEquals(
            setOf("us", "com.android.settings", "chosen", "built.in"),
            excludedApps(emptyList(), "us", "chosen", "built.in"),
        )
    }
}
