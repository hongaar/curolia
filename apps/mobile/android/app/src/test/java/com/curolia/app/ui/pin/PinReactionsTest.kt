package com.curolia.app.ui.pin

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PinReactionsTest {
    private val rows = """[
        {"id":"a","user_id":"me","emoji":"🔥"},
        {"id":"b","user_id":"anna","emoji":"👍"},
        {"id":"c","user_id":null,"emoji":"👍"},
        {"id":"d","user_id":"ben","emoji":"\u2764"}
    ]"""

    @Test
    fun countsByEmojiWithTheMostChosenFirst() {
        assertEquals(
            listOf(Reaction("👍", 2), Reaction("🔥", 1, mine = true, id = "a"), Reaction("❤️", 1)),
            groupReactions(rows, "me"),
        )
    }

    @Test
    fun nobodyIsMineWhenSignedOut() {
        assertEquals(listOf(false, false, false), groupReactions(rows, null).map { it.mine })
    }

    @Test
    fun aBareHeartIsStoredAsAnEmoji() {
        assertEquals("\u2764\uFE0F", reactionEmoji(" \u2764 "))
        assertEquals("❤️", reactionEmoji("❤️"))
        assertEquals("🎉", reactionEmoji("🎉🔥"))
        assertEquals("", reactionEmoji("  "))
    }

    @Test
    fun offersTheEmojiNobodyChoseOnlyToThoseWhoMayReact() {
        val shown = groupReactions(rows, "me")
        assertEquals(listOf("😊", "🎉", "👏", "✨", "🙌"), PinReactions(shown, canReact = true).offered)
        assertEquals(emptyList<String>(), PinReactions(shown, canReact = false).offered)
    }

    @Test
    fun aTapAddsTheReactionOrTakesItBack() {
        val reactions = PinReactions(groupReactions(rows, "me"), canReact = true)
        assertEquals(listOf(Reaction("👍", 2), Reaction("❤️", 1)), reactions.toggled("🔥").shown)
        assertEquals(
            listOf(Reaction("👍", 3, mine = true), Reaction("🔥", 1, mine = true, id = "a"), Reaction("❤️", 1)),
            reactions.toggled("👍").shown,
        )
        assertEquals("🎉", reactions.toggled("🎉").shown.last().emoji)
        assertEquals(reactions.shown.map { it.emoji to it.count }, reactions.toggled("👍").toggled("👍").shown.map { it.emoji to it.count })
    }
}
