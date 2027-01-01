package com.curolia.app.ui.profile

import com.curolia.app.ui.edit.MAX_PICTURE_BYTES
import com.curolia.app.ui.edit.PickedPhoto
import com.curolia.app.ui.edit.fitsAsPicture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProfileTest {
    @Test
    fun readsTheProfile() {
        val json = """[{"display_name":"Anna","bio":"Walks a lot.","slug":"anna","avatar_url":"https://x/a.jpg","visibility":"unlisted"}]"""
        val profile = parseOwnProfile(json)!!
        assertEquals(ProfileDraft("Anna", "Walks a lot.", "anna"), profile.draft)
        assertEquals("anna", profile.savedSlug)
        assertEquals("https://x/a.jpg", profile.avatarUrl)
        assertEquals(ProfileVisibility.Unlisted, profile.visibility)
    }

    @Test
    fun emptyFieldsAreEmptyText() {
        val profile = parseOwnProfile("""[{"display_name":null,"bio":null,"slug":"u1","avatar_url":null,"visibility":"private"}]""")!!
        assertEquals(ProfileDraft("", "", "u1"), profile.draft)
        assertNull(profile.avatarUrl)
    }

    @Test
    fun noRowIsNoProfile() {
        assertNull(parseOwnProfile("[]"))
    }

    @Test
    fun aPhotoIsKeptUnderThePersonsId() {
        assertEquals("u1/avatar.jpg", avatarPath("u1", "image/jpeg"))
        assertEquals("u1/avatar.webp", avatarPath("u1", "image/webp"))
        assertNull(avatarPath("u1", "image/heic"))
    }

    @Test
    fun findsThePathBehindAPhotosAddress() {
        assertEquals("u1/avatar.png", avatarStoredPath("https://p.supabase.co/storage/v1/object/public/avatars/u1/avatar.png?v=2"))
        assertNull(avatarStoredPath("https://example.com/me.png"))
    }

    @Test
    fun bigAndUnusualPicturesAreMadeSmallerFirst() {
        fun photo(type: String, size: Int) = PickedPhoto("a", type, ByteArray(size), null, null)
        assertTrue(fitsAsPicture(photo("image/png", 10)))
        assertFalse(fitsAsPicture(photo("image/heic", 10)))
        assertFalse(fitsAsPicture(photo("image/jpeg", MAX_PICTURE_BYTES + 1)))
    }
}
