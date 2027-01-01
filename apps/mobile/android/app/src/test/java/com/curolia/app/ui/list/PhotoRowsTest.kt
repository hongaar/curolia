package com.curolia.app.ui.list

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class PhotoRowsTest {
    private val wide = 4.0 / 3
    private val tall = 3.0 / 4

    private fun rows(width: Double, vararg shapes: Double) =
        photoRows(shapes.toList(), width).joinToString(" ") { "${it.shapes.size}x${Math.round(it.height * 10) / 10.0}" }

    /** What the web's `computeRowsLayout` answers, with `balanceArea`, for the same photos. */
    @Test
    fun laysPhotosOutAsTheWebDoes() {
        assertEquals("1x134.4", rows(336.0, wide))
        assertEquals("1x179.2", rows(336.0, tall))
        assertEquals("2x121.5", rows(336.0, wide, wide))
        assertEquals("3x91.3", rows(336.0, tall, wide, wide))
        assertEquals("3x91.3 1x134.4", rows(336.0, wide, tall, wide, wide))
        assertEquals("3x138.7 2x121.5 2x138.5", rows(336.0, tall, tall, tall, wide, wide, 1.78, 0.56))
        assertEquals("2x120.8 2x180.5 2x180.5 2x93.9 3x118.1", rows(388.0, 1.78, wide, wide, tall, tall, wide, 2.67, wide, tall, 1.0, wide))
        assertEquals("2x100.5 2x128.6 1x140.0", rows(280.0, wide, wide, wide, tall, wide))
        assertEquals("3x194.0 3x227.1 4x176.3", rows(800.0, wide, wide, wide, wide, tall, wide, wide, tall, tall, 1.5))
    }

    @Test
    fun fillsTheWidthWithEveryRowButTheLast() {
        val random = Random(7)
        val shapes = listOf(0.67, 0.75, 1.0, 1.33, 1.78, 2.67, 3.5)
        repeat(1000) {
            val photos = List(2 + random.nextInt(14)) { shapes.random(random) }
            val width = 280.0 + random.nextInt(1000)
            val rows = photoRows(photos, width)
            assertEquals(photos, rows.flatMap { it.shapes })
            for (row in rows.dropLast(1)) assertEquals(width, row.width, 0.5)
        }
    }

    @Test
    fun givesUprightPhotosHigherRowsWithinLimits() {
        assertEquals(200.0, areaBalancedRowHeight(List(12) { wide }, 200.0), 0.001)
        assertEquals(300.0, areaBalancedRowHeight(List(12) { 0.1 }, 200.0), 0.001)
        assertEquals(160.0, areaBalancedRowHeight(List(12) { 10.0 }, 200.0), 0.001)
        assertEquals(200.0, areaBalancedRowHeight(emptyList(), 200.0), 0.001)
    }

    @Test
    fun usesHigherRowsOnPhones() = assertEquals(150.0, targetRowHeight(375.0), 0.001)
}
