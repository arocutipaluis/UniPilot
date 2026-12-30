package com.unipilot.app.data

import com.unipilot.app.data.preferences.PinHasher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {

    @Test
    fun `sha256 salted hash validates matching pin and rejects wrong pin`() {
        val hash1 = PinHasher.hashPin("2486")
        val hash2 = PinHasher.hashPin("2486")

        // Random salt produces distinct stored hashes for same PIN
        assertNotEquals(hash1, hash2)
        assertTrue(PinHasher.verifyPin("2486", hash1))
        assertTrue(PinHasher.verifyPin("2486", hash2))
        assertFalse(PinHasher.verifyPin("2487", hash1))
        assertFalse(PinHasher.verifyPin("0000", hash1))
        assertFalse(PinHasher.isValidPinFormat("12a4"))
        assertFalse(PinHasher.isValidPinFormat("123"))
    }
}
