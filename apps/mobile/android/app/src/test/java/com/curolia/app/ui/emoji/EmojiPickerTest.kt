package com.curolia.app.ui.emoji

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EmojiPickerTest {
    private val json = """{"groups":[
        {"name":"Smileys & emotion","emoji":[["😀","grinning face","cheerful happy smile"],["😢","crying face","sad tear"]]},
        {"name":"Food & drink","emoji":[["🍕","pizza","cheese slice"],["🫠","melting face","hot"]]},
        {"name":"Flags","emoji":[["🏴‍☠️","pirate flag","jolly roger"]]}
    ]}"""
    private val groups = parseEmoji(json)

    @Test
    fun readsTheGroupsInTheirOrder() {
        assertEquals(listOf("Smileys & emotion", "Food & drink", "Flags"), groups.map { it.name })
        assertEquals(Emoji("🍕", "pizza", "cheese slice"), groups[1].emoji.first())
    }

    @Test
    fun leavesOutWhatThePhoneCannotDraw() {
        val old = parseEmoji(json) { it != "🫠" && it != "🏴‍☠️" }
        assertEquals(listOf("Smileys & emotion", "Food & drink"), old.map { it.name })
        assertEquals(listOf("🍕"), old[1].emoji.map { it.sign })
    }

    @Test
    fun findsByNameAndBySearchWords() {
        assertEquals(groups, findEmoji(groups, "  "))
        assertEquals(listOf("😀", "😢", "🫠"), findEmoji(groups, "face").single().emoji.map { it.sign })
        assertEquals(listOf("😢"), findEmoji(groups, "Sad FACE").single().emoji.map { it.sign })
        assertEquals(listOf("🍕"), findEmoji(groups, "slice").single().emoji.map { it.sign })
        assertEquals(emptyList<EmojiGroup>(), findEmoji(groups, "submarine"))
    }
}
