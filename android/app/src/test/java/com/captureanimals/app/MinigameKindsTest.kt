package com.captureanimals.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MinigameKindsTest {
    @Test
    fun titlesForEachAnimal() {
        val k = MinigameKinds.parse("""{"games": {"sky": "Sky Glide", "river": "River Swim"},
            "kinds": {"mallard": ["sky", "river"], "odd": ["gone"]}}""")
        assertEquals(listOf("Sky Glide", "River Swim"), k["mallard"])
        assertEquals(emptyList<String>(), k["odd"])
    }

    /** The bundled file covers the game's animals. */
    @Test
    fun bundledFileLoads() {
        val k = MinigameKinds.parse(File("../../species/minigame_kinds.json").readText())
        assertTrue(k.size > 1000)
        assertTrue("Sky Glide" in k.getValue("mallard"))
    }
}
