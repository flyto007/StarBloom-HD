package com.starbloom.hd.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ResolutionPlannerTest {

    private fun options(w: Int, h: Int): Map<ResolutionTier, ResolutionPlan> =
        ResolutionPlanner.optionsFor(w, h).associateBy { it.tier }

    @Test
    fun commonTablet2560x1600_hasThreeExpectedTiers() {
        val plans = options(2560, 1600)
        assertEquals(3, plans.size)

        val balanced = plans.getValue(ResolutionTier.BALANCED)
        assertTrue(balanced.available)
        assertEquals(1920, balanced.width)
        assertEquals(1200, balanced.height)
        assertEquals(56, balanced.pixelFractionPercent)

        val native = plans.getValue(ResolutionTier.NATIVE)
        assertTrue(native.available)
        assertEquals(2560, native.width)
        assertEquals(1600, native.height)
        assertEquals(100, native.pixelFractionPercent)
        assertNull(native.unavailableReason)

        val ultra = plans.getValue(ResolutionTier.SUPERSAMPLE)
        assertTrue(ultra.available)
        assertEquals(3200, ultra.width)
        assertEquals(2000, ultra.height)
        assertEquals(156, ultra.pixelFractionPercent)
        assertEquals(6_400_000L, ultra.totalPixels)
    }

    @Test
    fun portraitPanelIsNormalisedToLandscape() {
        val portrait = ResolutionPlanner.optionsFor(1600, 2560)
        val landscape = ResolutionPlanner.optionsFor(2560, 1600)
        assertEquals(landscape.map { it.width to it.height }, portrait.map { it.width to it.height })
        assertEquals(landscape.map { it.available }, portrait.map { it.available })
        val native = portrait.first { it.tier == ResolutionTier.NATIVE }
        assertEquals(2560, native.nativeWidth)
        assertEquals(1600, native.nativeHeight)
        assertTrue(native.width >= native.height)
    }

    @Test
    fun large2880x1800Tablet_canStillUseSupersamplingWithinPixelBudget() {
        val ultra = options(2880, 1800).getValue(ResolutionTier.SUPERSAMPLE)
        assertTrue(ultra.available)
        assertEquals(3600, ultra.width)
        assertEquals(2250, ultra.height)
        assertEquals(8_100_000L, ultra.totalPixels)
        assertTrue(ultra.totalPixels <= ResolutionPlanner.MAX_PIXELS)
        assertTrue(ultra.width <= ResolutionPlanner.MAX_DIMENSION)
    }

    @Test
    fun huge3048x2032Tablet_blocksSupersamplingButKeepsNative() {
        val plans = options(3048, 2032)
        val native = plans.getValue(ResolutionTier.NATIVE)
        assertTrue(native.available)
        assertEquals(3048, native.width)
        assertEquals(2032, native.height)

        val ultra = plans.getValue(ResolutionTier.SUPERSAMPLE)
        assertFalse(ultra.available)
        assertNotNull(ultra.unavailableReason)
        assertTrue(ultra.unavailableReason!!.contains("4K"))
        // Even an unavailable option reports the reason instead of throwing or silently clamping.
        assertTrue(ultra.width > 0 && ultra.height > 0)
    }

    @Test
    fun nativeAbove4kBudgetIsProportionallyConverged() {
        val native = options(3840, 2400).getValue(ResolutionTier.NATIVE)
        assertTrue(native.available)
        assertTrue(native.totalPixels <= ResolutionPlanner.MAX_PIXELS)
        assertTrue(native.width <= ResolutionPlanner.MAX_DIMENSION)
        assertTrue(native.height <= ResolutionPlanner.MAX_DIMENSION)
        assertEquals(0, native.width % 2)
        assertEquals(0, native.height % 2)
        assertTrue(native.width < 3840)
        assertEquals(1600.0 / 1000.0, native.width.toDouble() / native.height, 0.004)
        assertNotNull(native.unavailableReason)
        assertTrue(native.unavailableReason!!.contains("4K"))
        assertTrue(native.pixelFractionPercent in 90..100)
        assertFalse(options(3840, 2400).getValue(ResolutionTier.SUPERSAMPLE).available)
    }

    @Test
    fun exact4kPanelStaysAtNativeAndBlocksUpscaling() {
        val plans = options(3840, 2160)
        val native = plans.getValue(ResolutionTier.NATIVE)
        assertTrue(native.available)
        assertEquals(3840, native.width)
        assertEquals(2160, native.height)
        assertEquals(ResolutionPlanner.MAX_PIXELS, native.totalPixels)
        assertEquals(100, native.pixelFractionPercent)
        assertNull(native.unavailableReason)
        assertFalse(plans.getValue(ResolutionTier.SUPERSAMPLE).available)
    }

    @Test
    fun commonTabletPanelsAlwaysRespectEvenSizesPixelBudgetAndAspectRatio() {
        val panels = listOf(
            800 to 1280, 1200 to 1920, 1280 to 800, 1600 to 2560, 1920 to 1200,
            2136 to 3200, 2560 to 1600, 2800 to 1752, 2800 to 1840, 2880 to 1800,
            3000 to 2000, 3048 to 2032, 3200 to 2136, 3840 to 2160, 3840 to 2400
        )
        for ((rawW, rawH) in panels) {
            val (w, h) = ResolutionPlanner.landscape(rawW, rawH)
            val plans = ResolutionPlanner.optionsFor(rawW, rawH)
            assertEquals("expected 3 tiers for ${rawW}x$rawH", 3, plans.size)
            for (plan in plans) {
                assertEquals("tier ${plan.tier} width parity for ${w}x$h", 0, plan.width % 2)
                assertEquals("tier ${plan.tier} height parity for ${w}x$h", 0, plan.height % 2)
                assertTrue("tier ${plan.tier} min side for ${w}x$h", plan.width >= ResolutionPlanner.MIN_SIDE && plan.height >= ResolutionPlanner.MIN_SIDE)
                if (plan.available) {
                    assertTrue("tier ${plan.tier} pixels for ${w}x$h", plan.totalPixels <= ResolutionPlanner.MAX_PIXELS)
                    assertTrue("tier ${plan.tier} width cap for ${w}x$h", plan.width <= ResolutionPlanner.MAX_DIMENSION)
                    assertTrue("tier ${plan.tier} height cap for ${w}x$h", plan.height <= ResolutionPlanner.MAX_DIMENSION)
                    val nativeRatio = w.toDouble() / h.toDouble()
                    val targetRatio = plan.width.toDouble() / plan.height.toDouble()
                    val relativeError = abs(targetRatio - nativeRatio) / nativeRatio
                    assertTrue("tier ${plan.tier} aspect drift $relativeError for ${w}x$h", relativeError < 0.012)
                    when (plan.tier) {
                        ResolutionTier.BALANCED -> assertTrue(plan.pixelFractionOfNative in 0.55..0.57)
                        ResolutionTier.NATIVE -> assertTrue(plan.pixelFractionOfNative <= 1.0001)
                        ResolutionTier.SUPERSAMPLE -> {
                            assertTrue(plan.pixelFractionOfNative > 1.5)
                            assertTrue(plan.pixelFractionOfNative < 1.57)
                        }
                    }
                } else {
                    assertNotNull("unavailable tier must explain why", plan.unavailableReason)
                }
            }
            val native = plans.first { it.tier == ResolutionTier.NATIVE }
            assertTrue("native must always be usable for ${w}x$h", native.available)
        }
    }

    @Test
    fun invalidPanelSizesReturnNoOptions() {
        assertTrue(ResolutionPlanner.optionsFor(0, 1600).isEmpty())
        assertTrue(ResolutionPlanner.optionsFor(2560, -1).isEmpty())
        assertEquals(2560 to 1600, ResolutionPlanner.landscape(1600, 2560))
        assertEquals(2560 to 1600, ResolutionPlanner.landscape(2560, 1600))
        assertEquals(2560 to 2560, ResolutionPlanner.landscape(2560, 2560))
    }

    @Test
    fun scaleLabelAndPixelCountAreComputedFromActualEvenTargets() {
        val native = options(2560, 1600).getValue(ResolutionTier.NATIVE)
        assertEquals("1.00×", native.scaleLabel)
        assertEquals(4_096_000L, native.totalPixels)

        val ultra = options(2560, 1600).getValue(ResolutionTier.SUPERSAMPLE)
        assertEquals("1.25×", ultra.scaleLabel)
        assertEquals("1.25×", ultra.tier.ratioLabel)
        // 1.25x on each axis means 1.25^2 = 1.5625x the pixels (about 156% of panel pixels).
        assertEquals(1.5625, ultra.pixelFractionOfNative, 0.0001)
    }
}
