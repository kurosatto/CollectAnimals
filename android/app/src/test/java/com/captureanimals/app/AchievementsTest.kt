package com.captureanimals.app

import org.junit.Assert.assertEquals
import org.junit.Test

class AchievementsTest {
    /** Earned first, then the locked ones with the fewest left, like the website's own profile. */
    @Test
    fun earnedFirstThenClosest() {
        val list = listOf(
            Achievement("50 animals", "", false, 9, 50),
            Achievement("First capture", "", true, 1, 1),
            Achievement("10 animals", "", false, 9, 10),
            Achievement("Rare find", "", true, 1, 1),
        ).forProfile()
        assertEquals(listOf("First capture", "Rare find", "10 animals", "50 animals"), list.map { it.title })
    }
}
