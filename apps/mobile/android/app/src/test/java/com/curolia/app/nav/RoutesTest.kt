package com.curolia.app.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutesTest {
    @Test
    fun pagesOfTheApp() {
        assertEquals(Route.Root, routeOf("/"))
        assertEquals(Route.SignIn(signUp = false), routeOf("/login"))
        assertEquals(Route.SignIn(signUp = true), routeOf("/login?tab=signup"))
        assertEquals(Route.SignIn(signUp = true), routeOf("/signup"))
        assertEquals(Route.ForgotPassword, routeOf("/forgot-password"))
        assertEquals(Route.Settings, routeOf("/settings/"))
        assertEquals(Route.DeleteAccount, routeOf("/settings/delete-account"))
        assertEquals(Route.Text("delete-account"), routeOf("/delete-account"))
        assertEquals(Route.Plugins, routeOf("/settings/plugins"))
        assertEquals(Route.ApiKeys, routeOf("/developers/keys"))
        assertEquals(Route.Developers, routeOf("/developers"))
        assertEquals(Route.Text("open-source"), routeOf("/open-source"))
        assertEquals(Route.Invitation("abc"), routeOf("/invitations?token=abc"))
        assertEquals(Route.Invitation(null), routeOf("/invitations"))
        assertEquals(Route.WhatsNew, routeOf("/whats-new"))
    }

    @Test
    fun mapsPinsAndPeople() {
        assertEquals(Route.PublicProfile("anna"), routeOf("/anna"))
        assertEquals(Route.MapHome("anna", "rome"), routeOf("/anna/rome"))
        assertEquals(Route.MapView("anna", "rome", MapLook.Blog), routeOf("/anna/rome/blog?tags=food"))
        assertEquals(Route.MapView("anna", "rome", MapLook.Map), routeOf("/anna/rome/map#pin"))
        assertEquals(Route.MapSettings("anna", "rome"), routeOf("/anna/rome/settings"))
        assertEquals(Route.Pin("anna", "rome", "the tram"), routeOf("/anna/rome/pin/the%20tram"))
        assertEquals(Route.PinEdit("anna", "rome", "tram"), routeOf("/anna/rome/pin/tram/edit"))
    }

    @Test
    fun addressesWithoutAScreenOpenOutside() {
        assertEquals(Route.Outside("/reset-password?code=1"), routeOf("/reset-password?code=1"))
        assertEquals(Route.Outside("/confirm-email"), routeOf("/confirm-email"))
        assertEquals(Route.Outside("/plugins-overview"), routeOf("/plugins-overview"))
        assertEquals(Route.Outside("/stories/rome"), routeOf("/stories/rome"))
        assertEquals(Route.Outside("/anna/rome/other"), routeOf("/anna/rome/other"))
    }

    @Test
    fun linksToTheSiteThatBelongInTheBrowser() {
        listOf(
            "/reset-password#token=1", "/confirm-email#token=1", "/plugins-overview", "/reports", "/for/travel", "/stories/rome",
            "/admin", "/admin/index.html", "/api/pin-story?url=x", "/cms-preview/index.html", "/licenses.txt",
            "/.well-known/assetlinks.json", "/plugins?plugin_oauth=success",
        ).forEach { assertTrue(it, opensOnWebsite(it)) }
        listOf("/", "/anna", "/administrator", "/anna/rome", "/anna/rome/map?pin=tram&bbox=1.5,2,3,4", "/anna/rome/pin/tram", "/invitations?token=a.b", "/plugins", "/privacy")
            .forEach { assertFalse(it, opensOnWebsite(it)) }
    }

    /** The manifest and [opensOnWebsite] must leave the same pages to the browser. */
    @Test
    fun theManifestLeavesTheSamePagesToTheBrowser() {
        val left = Regex("allow=\"false\"[^>]*>\\s*<data android:path(Prefix)?=\"([^\"]+)\"").findAll(java.io.File("src/main/AndroidManifest.xml").readText())
            .map { it.groupValues[2] + if (it.groupValues[1].isEmpty()) "" else "x" }.toList()
        assertEquals(10, left.size)
        left.forEach { assertTrue(it, opensOnWebsite(it)) }
    }

    @Test
    fun backStackIsAHistory() {
        val stack = BackStack("/")
        stack.go("/anna/rome/map")
        stack.go("/anna/rome/pin/tram")
        stack.go("/anna/rome/pin/tram")
        assertEquals(listOf("/", "/anna/rome/map", "/anna/rome/pin/tram"), stack.all)
        stack.go("/anna/rome/pin/bus", replace = true)
        assertEquals("/anna/rome/pin/bus", stack.current)
        assertTrue(stack.back())
        assertTrue(stack.back())
        assertFalse(stack.back())
        stack.restart("/login")
        assertEquals(listOf("/login"), stack.all)
    }

    /** So that back from a pin that was swiped to leads to the blog or gallery, not through every pin. */
    @Test
    fun pinsOfAMapAreOnePlace() {
        assertTrue(besideEachOther(routeOf("/anna/rome/pin/tram"), routeOf("/Anna/rome/pin/bus")))
        assertFalse(besideEachOther(routeOf("/anna/rome/pin/tram"), routeOf("/anna/paris/pin/bus")))
        assertFalse(besideEachOther(routeOf("/anna/rome/pin/tram"), routeOf("/anna/rome/pin/tram/edit")))
        assertFalse(besideEachOther(routeOf("/anna/rome/gallery"), routeOf("/anna/rome/pin/tram")))
    }

    @Test
    fun backFromALinkedAddressLeadsSomewhere() {
        assertEquals("/anna/rome/map", parentOf("/anna/rome/pin/tram"))
        assertEquals("/anna/rome/pin/tram", parentOf("/anna/rome/pin/tram/edit"))
        assertEquals("/anna/rome", parentOf("/anna/rome/settings"))
        assertEquals("/login", parentOf("/forgot-password"))
        assertEquals("/", parentOf("/settings"))
        assertEquals("/", parentOf("/anna"))
        assertEquals(null, parentOf("/anna/rome/blog"))
        assertEquals(null, parentOf("/"))
        assertTrue(routeOf("/anna/rome").isBase())
        assertFalse(routeOf("/anna/rome/pin/tram").isBase())
    }
}
