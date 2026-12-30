package com.nxtspot.app

import java.util.Base64
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    private fun token(exp: Long) =
        "a." + Base64.getUrlEncoder().withoutPadding().encodeToString("""{"exp":$exp}""".toByteArray()) + ".c"

    @Test
    fun categoriesIgnoreAccentsAndPlurals() {
        assertTrue(sameCategory("Cafe", "Cafés"))
        assertTrue(sameCategory(" mall", "Malls"))
        assertFalse(sameCategory("Parks", "Malls"))
    }

    @Test
    fun distanceIsSensible() {
        assertTrue(distanceKm(28.6, 77.2, 28.6, 77.2) < 0.001)
        assertTrue(distanceKm(28.0, 77.2, 29.0, 77.2) in 110.0..112.5)
    }

    @Test
    fun recentKeepsNewestFirstWithoutRepeats() {
        assertTrue(addRecent("a,b", "b") == "b,a")
        assertTrue(addRecent("", "a") == "a")
    }

    @Test
    fun tokenRenewsOnlyNearExpiry() {
        assertFalse(expiresSoon(token(1000), 100))
        assertTrue(expiresSoon(token(1000), 970))
        assertTrue(expiresSoon("", 0))
        assertTrue(expiresSoon("not-a-token", 0))
    }
}
