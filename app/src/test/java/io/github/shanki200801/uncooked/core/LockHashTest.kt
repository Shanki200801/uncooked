package io.github.shanki200801.uncooked.core

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LockHashTest {
    @Test
    fun twoHashesOfOnePasswordDifferAndBothVerify() {
        val first = LockHash.create("hunter2")
        val second = LockHash.create("hunter2")

        assertNotEquals(first, second)
        assertTrue(LockHash.verify("hunter2", first))
        assertTrue(LockHash.verify("hunter2", second))
    }

    @Test
    fun wrongPasswordFails() {
        assertFalse(LockHash.verify("hunter3", LockHash.create("hunter2")))
    }

    @Test
    fun storedFormIsSaltColonHashInBase64() {
        val (salt, hash) = LockHash.create("hunter2").split(":")

        assertEquals(16, Base64.getDecoder().decode(salt).size)
        assertEquals(32, Base64.getDecoder().decode(hash).size)
    }

    @Test
    fun malformedStoredValueFails() {
        for (bad in listOf("", "abc", "a:b:c", "!!:??", ":")) {
            assertFalse(bad, LockHash.verify("hunter2", bad))
        }
    }
}
