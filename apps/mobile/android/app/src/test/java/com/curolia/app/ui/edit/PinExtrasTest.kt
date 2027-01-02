package com.curolia.app.ui.edit

import com.curolia.app.nav.pathInMap
import com.curolia.app.nav.pictureType
import com.curolia.app.ui.pin.parsePlaceFacts
import java.time.Instant
import java.time.LocalDate
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The rules the pin form shares with the web's form and its plugins. */
@RunWith(RobolectricTestRunner::class)
class PinExtrasTest {
    private fun value(key: String, first: String, second: String = "") = factValue(FactDraft(key, first, second))?.toString()

    @Test
    fun aWebsiteGetsHttpsWhenItHasNone() {
        assertEquals("https://example.com", websiteAddress(" example.com "))
        assertEquals("https://example.com/menu", websiteAddress("//example.com/menu"))
        assertEquals("http://example.com", websiteAddress("http://example.com"))
        assertEquals("https://localhost", websiteAddress("localhost"))
        assertNull(websiteAddress(""))
        assertNull(websiteAddress("not a site"))
        assertNull(websiteAddress("example"))
        assertNull(websiteAddress("ftp://example.com"))
    }

    @Test
    fun whatIsTypedBecomesTheWebsValues() {
        assertEquals("""{"label":"Café"}""", value("place_type", " Café "))
        assertEquals("""{"labels":["Vegan","Gluten-free"]}""", value("dietary_options", "Vegan, , Gluten-free"))
        assertEquals("""{"level":"leashed"}""", value("dog_policy", "leashed"))
        assertNull(value("wheelchair_access", "maybe"))
        assertEquals(
            JSONObject().put("raw", "Mo-Fr 09:00-17:00; Sa 10:00-14:00").put("display", "Mo-Fr 09:00-17:00\nSa 10:00-14:00").toString(),
            value("opening_hours", "Mo-Fr 09:00-17:00\n Sa 10:00-14:00 ;"),
        )
        assertEquals("""{"tel":"+31201234567","display":"+31 20 123 4567"}""", value("phone", "+31 20 123 4567"))
        assertNull(value("phone", "+"))
        assertEquals(JSONObject().put("url", "https://example.com").put("label", "Menu").toString(), value("website", "example.com", " Menu "))
        assertEquals(JSONObject().put("url", "https://example.com").toString(), value("website", "example.com"))
        assertEquals("""{"email":"hello@example.com"}""", value("email", "hello@example.com"))
        assertNull(value("email", "hello@example"))
        assertNull(value("cuisine", "  "))
    }

    @Test
    fun saysWhatIsWrongOnlyWithWhatIsTyped() {
        assertNull(factProblem(FactDraft("website")))
        assertEquals("Enter a valid URL, e.g. https://example.com", factProblem(FactDraft("website", "not a site")))
        assertEquals("Enter a valid email address.", factProblem(FactDraft("email", "hello")))
        assertEquals("Enter a valid phone number.", factProblem(FactDraft("phone", "call us")))
        assertNull(factProblem(FactDraft("phone", "020 123")))
    }

    @Test
    fun aStoredFactComesBackAsItWasTyped() {
        for ((key, first, second) in listOf(
            Triple("dietary_options", "Vegan, Gluten-free", ""),
            Triple("opening_hours", "Mo-Fr 09:00-17:00\nSa 10:00-14:00", ""),
            Triple("phone", "+31 20 123 4567", ""),
            Triple("website", "https://example.com", "Menu"),
            Triple("wheelchair_access", "limited", ""),
        )) {
            val draft = factDraft(key, factValue(FactDraft(key, first, second))!!)
            assertEquals(FactDraft(key, first, second, isNew = false), draft)
        }
        assertEquals("yes", newFactDraft("dog_policy").first)
        assertEquals("", newFactDraft("phone").first)
    }

    @Test
    fun summarizesAFactInOneLine() {
        assertEquals("Vegan · Gluten-free", factSummary("dietary_options", JSONObject("""{"labels":["Vegan","Gluten-free"]}""")))
        assertEquals("Dogs on a leash", factSummary("dog_policy", JSONObject("""{"level":"leashed"}""")))
        assertEquals("Menu", factSummary("website", JSONObject("""{"url":"https://example.com/menu","label":"Menu"}""")))
        assertEquals("+31 20 123 4567", factSummary("phone", JSONObject("""{"tel":"+31201234567","display":"+31 20 123 4567"}""")))
    }

    @Test
    fun offersOnlyTheFactsThatAreNotThere() {
        val facts = FactsState(
            parsePlaceFacts(
                """[{"field_key":"phone","source_plugin_id":"manual","value":{"tel":"+31","display":"+31"},"updated_at":"2026-03-04T10:00:00+00:00"},
                {"field_key":"place_type","source_plugin_id":"poi","value":{"label":"Restaurant"},"updated_at":"2026-03-04T10:00:00+00:00"},
                {"field_key":"cuisine","source_plugin_id":"poi","value":{"label":"Italian"},"updated_at":"2026-03-04T10:00:00+00:00"},
                {"field_key":"dietary_options","source_plugin_id":"poi","value":{"labels":["Vegan"]},"updated_at":"2026-03-04T10:00:00+00:00"}]""",
            ),
        )
        assertEquals(listOf("place_type", "cuisine", "dietary_options", "phone"), facts.shown.map { it.key })
        assertEquals(
            listOf("Accessibility" to listOf("wheelchair_access", "dog_policy"), "Contact" to listOf("opening_hours", "website", "email")),
            factsToAdd(facts),
        )
    }

    @Test
    fun readsWhatASpotifySearchFound() {
        val found = parseMusicResults(
            """{"library":[{"kind":"playlist","spotifyId":"p1","title":"Rome","subtitle":"Anna","openUrl":"https://open.spotify.com/playlist/p1","imageUrl":null,"libraryScope":"playlist"},
            {"kind":"track","spotifyId":"t1","title":"Volare","subtitle":"Domenico Modugno","openUrl":"https://open.spotify.com/track/t1","imageUrl":"https://i.example/1.jpg","libraryScope":"saved"},
            {"kind":"album","spotifyId":"a1","title":"No","openUrl":"https://open.spotify.com/album/a1"}],
            "catalog":[{"kind":"track","spotifyId":"t2","title":"Azzurro","subtitle":"","openUrl":"https://open.spotify.com/track/t2","imageUrl":null}]}""",
        )!!
        assertEquals(listOf("Your playlist · Playlist · Anna", "Saved track · Track · Domenico Modugno"), found.library.map { it.about })
        assertEquals(listOf("Track"), found.catalog.map { it.about })
        assertFalse(found.linkNeeded)
        assertTrue(parseMusicResults("""{"library":[],"catalog":[],"libraryUnavailable":"spotify_link_required"}""")!!.linkNeeded)
        assertNull(parseMusicResults("""{"error":"spotify_failed"}"""))
    }

    @Test
    fun storesMusicAsTheWebDoes() {
        val hit = MusicHit(false, "t1", "Volare", null, "https://open.spotify.com/track/t1", "https://i.example/1.jpg", "saved")
        val stored = musicToStore(hit, Instant.parse("2026-03-04T10:00:00Z"))
        assertEquals(2, stored.getInt("schemaVersion"))
        val item = stored.getJSONArray("items").getJSONObject(0)
        assertEquals("track", item.getString("kind"))
        assertTrue(item.isNull("subtitle"))
        assertEquals("2026-03-04T10:00:00Z", item.getString("addedAt"))
        // What the pin's page reads back.
        assertEquals("Volare", com.curolia.app.ui.pin.parseMusic(stored)?.title)
    }

    @Test
    fun readsThePhotosNearAPin() {
        val found = parseCommonsPhotos(
            """{"candidates":[{"fileTitle":"File:Trevi.jpg","thumbUrl":"https://upload.example/trevi.jpg","title":"Trevi","distanceM":84.4,"license":"CC BY-SA 4.0"},
            {"fileTitle":"File:NoThumb.jpg"}]}""",
        )!!
        assertEquals(listOf("File:Trevi.jpg"), found.map { it.id })
        // The function gets its own row back, with what this app does not read.
        assertEquals("CC BY-SA 4.0", JSONObject(found[0].raw).getString("license"))
        assertNull(parseCommonsPhotos("""{"error":"failed"}"""))
        assertEquals("84 m", commonsDistance(84.4))
        assertEquals("1.3 km", commonsDistance(1260.0))
    }

    @Test
    fun saysWhatAnImportCameTo() {
        assertEquals("Added 1 Commons photo.", commonsResult(1, 0))
        assertEquals("Added 3 Commons photos. 1 photo was already on this pin.", commonsResult(3, 1))
        assertEquals("2 photos were already on this pin.", commonsResult(0, 2))
        assertEquals("No photos added.", commonsResult(0, 0))
        assertEquals("Imported 1 photo.", GoogleImport(1).words)
        assertEquals("Imported 2 photos. That photo is already on this pin. Google denied download for 2 photos.", GoogleImport(2, 1, 2).words)
        assertEquals("Nothing imported.", GoogleImport().words)
        val one = parseGoogleImport("""{"importedIds":["a","b"],"skippedAlreadyOnPin":["c"],"downloadFailed":[],"storageFailed":[]}""")
        assertEquals(GoogleImport(3, 1), one + GoogleImport(1))
    }

    @Test
    fun writesThePinsDaysForGooglePhotosSearch() {
        val today = LocalDate.parse("2026-05-01")
        assertEquals("March 4, 2026", googlePhotosSearchLine("2026-03-04", null, today))
        assertEquals("March 4, 2026 - March 6, 2026", googlePhotosSearchLine("2026-03-04", "2026-03-06", today))
        assertEquals("March 6, 2026", googlePhotosSearchLine(null, "2026-03-06", today))
        assertEquals("March 4, 2026", googlePhotosSearchLine("2026-03-04", "2026-03-01", today))
        assertEquals("May 1, 2026", googlePhotosSearchLine(null, "", today))
    }

    @Test
    fun followsGooglesPicker() {
        assertEquals("https://photos.google.com/picker/1/autoclose", googlePickerAddress("https://photos.google.com/picker/1"))
        assertEquals("https://photos.google.com/picker/1/autoclose", googlePickerAddress("https://photos.google.com/picker/1/"))
        assertEquals(5000, googlePollMillis("5s"))
        assertEquals(500, googlePollMillis("0.1s"))
        assertEquals(2000, googlePollMillis(null))
        assertEquals(2000, googlePollMillis("soon"))
        val waiting = parseGooglePickerNow("""{"mediaItemsSet":false,"expireTime":"2026-03-04T10:30:00Z","pollingConfig":{"pollInterval":"3s"}}""")
        assertEquals(GooglePickerNow(false, Instant.parse("2026-03-04T10:30:00Z"), 3000), waiting)
        assertTrue(parseGooglePickerNow("""{"media_items_set":true}""").chosen)
    }

    @Test
    fun aPhotoMovesUnderItsNewMap() {
        assertEquals("map2/pin1/a.jpg", pathInMap("map1/pin1/a.jpg", "map2", "pin1"))
        assertEquals("map2/pin1/sub/a.jpg", pathInMap(" map1/old/sub/a.jpg ", "map2", "pin1"))
        assertNull(pathInMap("map2/pin1/a.jpg", "map2", "pin1"))
        assertNull(pathInMap("a.jpg", "map2", "pin1"))
        assertEquals("image/png", pictureType("m/p/a.PNG"))
        assertEquals("image/jpeg", pictureType("m/p/a"))
    }

    @Test
    fun readsWhatTheRouterPasses() {
        assertEquals(listOf(MapChoice("m2", "Lisbon", "🚋"), MapChoice("m3", "Work", null)), parseMapChoices("""[{"id":"m2","name":"Lisbon","icon":"🚋"},{"id":"m3","name":"Work","icon":null}]"""))
        assertEquals(setOf("spotify", "commons"), parsePluginIds("""["spotify","commons"]"""))
        assertEquals(mapOf("poi" to "Points of interest"), parsePluginNames("""{"poi":"Points of interest"}"""))
        assertTrue(parseMapChoices(null).isEmpty())
    }
}
