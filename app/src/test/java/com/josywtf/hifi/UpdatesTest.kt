package com.josywtf.hifi

import org.junit.Assert.*
import org.junit.Test

class UpdatesTest {
    @Test fun comparesNumericVersions() {
        assertTrue(isNewerVersion("v1.10.0", "1.9.9"))
        assertTrue(isNewerVersion("2.0.0", "1.99.99"))
        assertFalse(isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(isNewerVersion("v1.0.0", "1.0.1"))
        assertFalse(isNewerVersion("v2.0.0-beta", "1.0.0"))
        assertFalse(isNewerVersion("999999999999.0.0", "1.0.0"))
    }
}
