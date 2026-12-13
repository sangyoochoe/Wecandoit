package ai.storyteller.craftanything

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpriteStackGeometryTest {
    @Test fun solidCubeProducesFullVolume() {
        val result = SpriteStackGeometry.buildVisualHull(
            3, 2, 4,
            BooleanArray(6) { true },
            BooleanArray(8) { true },
            BooleanArray(12) { true },
            BooleanArray(12)
        )
        assertEquals(24, result.count { it })
        assertTrue(result.all { it })
    }

    @Test fun topAndSideBothConstrainEachVoxel() {
        val result = SpriteStackGeometry.buildVisualHull(
            2, 2, 1,
            booleanArrayOf(true, false, true, true),
            booleanArrayOf(true, true),
            BooleanArray(2) { true },
            BooleanArray(2)
        )
        assertEquals(listOf(true, false, true, true), result.toList())
    }

    @Test fun frontOrBackMaySupplyTheWidthSilhouette() {
        assertTrue(SpriteStackGeometry.includeVoxel(true, true, false, true))
        assertFalse(SpriteStackGeometry.includeVoxel(true, true, false, false))
    }

    @Test fun emptyProjectionIntersectionProducesNoVoxels() {
        val result = SpriteStackGeometry.buildVisualHull(
            2, 1, 1,
            booleanArrayOf(true, true),
            booleanArrayOf(false),
            booleanArrayOf(true, true),
            booleanArrayOf(false, false)
        )
        assertFalse(result.any { it })
    }

    @Test fun foregroundRejectsTransparentAndNearWhitePixels() {
        assertFalse(SpriteStackGeometry.isForeground(0x00000000))
        assertFalse(SpriteStackGeometry.isForeground(0xffffffff.toInt()))
        assertTrue(SpriteStackGeometry.isForeground(0xff000000.toInt()))
        assertTrue(SpriteStackGeometry.isForeground(0xffeeffff.toInt()))
    }

    @Test fun nearestNeighborSamplingStaysInBounds() {
        assertEquals(0, SpriteStackGeometry.sampleIndex(0, 3, 7))
        assertEquals(1, SpriteStackGeometry.sampleIndex(3, 3, 7))
        assertEquals(2, SpriteStackGeometry.sampleIndex(6, 3, 7))
    }
}
