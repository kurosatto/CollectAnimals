package com.captureanimals.app

import android.content.Context
import org.json.JSONObject

/**
 * Which minigames an animal can play ("Sky Glide, River Swim"), for the Field Guide's
 * Minigames line, as on the website. species/minigame_kinds.json is made by
 * tools/levelcheck/kinds.js from the real game code in minigames.js.
 */
object MinigameKinds {
    @Volatile private var all: Map<String, List<String>>? = null

    fun of(context: Context, slug: String): List<String> = load(context)[slug].orEmpty()

    /** slug -> game titles, in the games' own order. */
    fun parse(text: String): Map<String, List<String>> {
        val o = JSONObject(text)
        val games = o.getJSONObject("games")
        val kinds = o.getJSONObject("kinds")
        return kinds.keys().asSequence().associateWith { slug ->
            kinds.getJSONArray(slug).let { a -> List(a.length()) { a.getString(it) } }.mapNotNull { games.optString(it).ifEmpty { null } }
        }
    }

    private fun load(context: Context): Map<String, List<String>> = all ?: synchronized(this) {
        all ?: runCatching {
            parse(context.assets.open("minigame_kinds.json").bufferedReader().use { it.readText() })
        }.getOrDefault(emptyMap()).also { all = it }
    }
}
