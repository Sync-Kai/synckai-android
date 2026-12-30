package app.synckai.android.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionNumberTest {
    @Test fun aTagAndAVersionNameAreTheSameNumber() {
        assertEquals(89_001, versionNumber("v0.89.1"))
        assertEquals(versionNumber("v1.0.0"), versionNumber("1.0.0"))
    }

    @Test fun versionsAreComparedAsNumbers() {
        assertTrue(versionNumber("0.100.0")!! > versionNumber("0.99.12")!!)
        assertTrue(versionNumber("1.0.0")!! > versionNumber("0.999.999")!!)
    }

    @Test fun anythingElseIsNotAVersion() {
        listOf("0.89.1-debug", "latest", "", "v1.2", "1.2.3.4", "9999999999.0.0").forEach { assertNull(it, versionNumber(it)) }
    }
}
