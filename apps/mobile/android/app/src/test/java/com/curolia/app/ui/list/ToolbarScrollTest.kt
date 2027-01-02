package com.curolia.app.ui.list

import org.junit.Assert.assertEquals
import org.junit.Test

/** The same cases as `apps/web/src/lib/toolbar-scroll-state.test.tsx`. */
class ToolbarScrollTest {
    @Test
    fun `collapses on scroll, opens on demand and collapses again`() {
        val toolbar = ToolbarScroll(density = 1f)
        toolbar.open()
        assertEquals(ToolbarState.Top, toolbar.state)

        toolbar.scrolledTo(300f)
        assertEquals(ToolbarState.Collapsed, toolbar.state)

        toolbar.open()
        assertEquals(ToolbarState.Open, toolbar.state)
        toolbar.scrolledTo(320f)
        assertEquals(ToolbarState.Open, toolbar.state)
        toolbar.scrolledTo(400f)
        assertEquals(ToolbarState.Collapsed, toolbar.state)

        toolbar.scrolledTo(0f)
        assertEquals(ToolbarState.Top, toolbar.state)
    }
}
