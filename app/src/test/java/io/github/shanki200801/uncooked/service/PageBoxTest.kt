package io.github.shanki200801.uncooked.service

import io.github.shanki200801.uncooked.core.Box
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private val SCREEN = Box(0, 0, 1080, 2400)

class PageBoxTest {
    @Test
    fun aTopBarLeavesThePageBelowIt() {
        assertEquals(Box(0, 260, 1080, 2400), pageBox(Box(120, 140, 900, 260), SCREEN))
    }

    @Test
    fun aBottomBarLeavesThePageAboveIt() {
        assertEquals(Box(0, 0, 1080, 2150), pageBox(Box(120, 2150, 900, 2270), SCREEN))
    }

    @Test
    fun thePageStaysInsideTheBrowsersOwnWindow() {
        val bottomHalf = Box(0, 1210, 1080, 2400)
        assertEquals(Box(0, 1330, 1080, 2400), pageBox(Box(120, 1210, 900, 1330), SCREEN, bottomHalf))
        val rightHalf = Box(1210, 0, 2400, 1080)
        val landscape = Box(0, 0, 2400, 1080)
        assertEquals(Box(1210, 200, 2400, 1080), pageBox(Box(1300, 80, 2000, 200), landscape, rightHalf))
    }

    @Test
    fun aBarReachingTheEdgeLeavesNothing() {
        assertNull(pageBox(Box(0, 1000, 1080, 2400), SCREEN.copy(t = 1000)))
        assertNull(pageBox(SCREEN, SCREEN))
    }
}
