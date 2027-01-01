package com.curolia.app.ui.mapsettings

import com.curolia.app.data.parseRefusal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MapSharingTest {
    @Test
    fun `members get the names of their profiles, and only the person their own address`() {
        val members = """[{"user_id":"a","role":"owner"},{"user_id":"b","role":"editor"},{"user_id":"c","role":"viewer"}]"""
        val profiles = """[{"id":"b","display_name":"Ben","avatar_url":"photo"},{"id":"a","display_name":" ","avatar_url":null}]"""
        assertEquals(
            listOf(
                MapMember("a", "You", MapRole.Owner, self = true, email = "anna@example.com"),
                MapMember("b", "Ben", MapRole.Contributor, avatarUrl = "photo"),
                // A profile the person may not see.
                MapMember("c", "Member", MapRole.Viewer),
            ),
            mapMembers(members, profiles, self = "a", selfEmail = "anna@example.com"),
        )
    }

    @Test
    fun `invitations are read with their role`() {
        assertEquals(
            listOf(PendingInvitation("1", "ben@example.com", MapRole.Contributor)),
            parseInvitations("""[{"id":"1","invitee_email":"ben@example.com","invited_role":"editor"}]"""),
        )
    }

    @Test
    fun `only words the database wrote for people are shown`() {
        assertEquals("You cannot delete your only map", parseRefusal("""{"code":"P0001","message":"You cannot delete your only map"}"""))
        assertNull(parseRefusal("""{"code":"42501","message":"permission denied for table maps"}"""))
        assertNull(parseRefusal("<html>"))
        assertNull(parseRefusal(null))
    }

    @Test
    fun `a cover is kept per map and found again by its address`() {
        assertEquals("m/cover.jpg", coverPath("m", "image/jpeg"))
        assertNull(coverPath("m", "image/heic"))
        assertEquals("m/cover.jpg", coverStoredPath("https://x.supabase.co/storage/v1/object/public/map-covers/m/cover.jpg?v=12"))
        assertNull(coverStoredPath("https://example.com/cover.jpg"))
        assertEquals("image/jpeg", pictureTypeOf("m/p/1-IMG.JPEG"))
        assertEquals("", pictureTypeOf("m/p/photo"))
    }

    @Test
    fun `photos that are only linked to are not offered as a cover`() {
        val rows = """[{"id":"1","storage_path":"m/p/1.jpg"},{"id":"2","storage_path":null},{"id":"3","storage_path":" "}]"""
        assertEquals(listOf(CoverPhoto("1", "m/p/1.jpg")), parseCoverPhotos(rows))
        assertEquals(MapCover("https://a/b.jpg", null), parseMapCover("""[{"cover_url":"https://a/b.jpg","cover_photo_id":null}]"""))
        assertEquals(MapCover(), parseMapCover("""[{"cover_url":null,"cover_photo_id":null}]"""))
    }
}
