package com.starbloom.hd.core

import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Rendering tiers offered by the native-resolution engine. */
enum class ResolutionTier(
    val id: String,
    val title: String,
    val ratioLabel: String,
    val tagline: String,
    val description: String
) {
    BALANCED(
        id = "balanced",
        title = "均衡",
        ratioLabel = "0.75×",
        tagline = "约 56% 面板像素 · 更稳帧",
        description = "适合中端芯片或长时间游玩。仍高于多数游戏的默认渲染档，同时给 GPU 留出余量。"
    ),
    NATIVE(
        id = "native",
        title = "原生",
        ratioLabel = "1.0×",
        tagline = "对齐平板面板 · 推荐",
        description = "让星布谷地按平板屏幕的原生像素量渲染，减少低分辨率放大带来的发虚与锯齿。"
    ),
    SUPERSAMPLE(
        id = "supersample",
        title = "超采样",
        ratioLabel = "1.25×",
        tagline = "旗舰尝鲜 · 约 156% 像素",
        description = "先用高于面板的像素渲染再缩回屏幕，边缘更细腻；GPU、发热与耗电压力也最大。"
    );

    companion object {
        fun fromId(id: String?): ResolutionTier? = entries.firstOrNull { it.id == id }
    }
}

/**
 * A computed target for the game's landscape framebuffer. Dimensions are always
 * even because GPU render targets work best with even sizes.
 */
data class ResolutionPlan(
    val tier: ResolutionTier,
    val width: Int,
    val height: Int,
    val available: Boolean,
    val unavailableReason: String? = null,
    val nativeWidth: Int = 0,
    val nativeHeight: Int = 0
) {
    val totalPixels: Long get() = width.toLong() * height.toLong()
    val nativePixels: Long get() = nativeWidth.toLong() * nativeHeight
    /** Target pixels as a fraction of panel-native pixels (1.0 = same). */
    val pixelFractionOfNative: Double
        get() = if (nativePixels > 0) totalPixels.toDouble() / nativePixels.toDouble() else 0.0
    val pixelFractionPercent: Int get() = (pixelFractionOfNative * 100).roundToInt()
    /** Width ratio against native, rounded for display. */
    val scaleLabel: String
        get() = if (nativeWidth > 0) String.format(java.util.Locale.US, "%.2f×", width.toDouble() / nativeWidth.toDouble()) else ""
}

/**
 * Computes tablet-friendly render targets from the panel's native resolution.
 * Targets never exceed the 4K pixel budget (8,294,400 pixels) and are capped at
 * 4096 px per dimension to limit heat and driver/driver-memory pressure.
 */
object ResolutionPlanner {
    const val MAX_DIMENSION = 4096
    const val MAX_PIXELS = 8_294_400L // 3840 x 2160
    const val MIN_SIDE = 480

    /** Returns landscape (width >= height) panel dimensions. */
    fun landscape(width: Int, height: Int): Pair<Int, Int> =
        if (width >= height) width to height else height to width

    fun optionsFor(panelWidth: Int, panelHeight: Int): List<ResolutionPlan> {
        val (w, h) = landscape(panelWidth, panelHeight)
        if (w <= 0 || h <= 0) return emptyList()
        val nativePixels = w.toLong() * h.toLong()
        return listOf(
            planBalanced(w, h),
            planNative(w, h, nativePixels),
            planSupersample(w, h, nativePixels)
        )
    }

    private fun planBalanced(w: Int, h: Int): ResolutionPlan {
        val targetW = evenFloor(w * 0.75)
        val targetH = evenFloor(h * 0.75)
        val available = targetW >= MIN_SIDE && targetH >= MIN_SIDE &&
            targetW <= MAX_DIMENSION && targetH <= MAX_DIMENSION &&
            targetW.toLong() * targetH <= MAX_PIXELS
        return ResolutionPlan(
            tier = ResolutionTier.BALANCED,
            width = targetW,
            height = targetH,
            available = available,
            unavailableReason = if (available) null else "面板分辨率过小，无法计算均衡档",
            nativeWidth = w,
            nativeHeight = h
        )
    }

    private fun planNative(w: Int, h: Int, nativePixels: Long): ResolutionPlan {
        val fits = w <= MAX_DIMENSION && h <= MAX_DIMENSION &&
            nativePixels <= MAX_PIXELS && w >= MIN_SIDE && h >= MIN_SIDE
        if (fits) {
            return ResolutionPlan(
                tier = ResolutionTier.NATIVE,
                width = evenFloor(w.toDouble()),
                height = evenFloor(h.toDouble()),
                available = true,
                nativeWidth = w,
                nativeHeight = h
            )
        }
        val reason = if (nativePixels > MAX_PIXELS) {
            "面板超过 4K 像素预算，已按预算等比例收敛"
        } else if (w > MAX_DIMENSION || h > MAX_DIMENSION) {
            "面板边长超过 4096 px 安全线，已等比例收敛"
        } else {
            "面板分辨率低于软件支持的最小尺寸"
        }
        val scaleByPixels = sqrt(MAX_PIXELS.toDouble() / nativePixels.toDouble())
        val scaleByDim = min(MAX_DIMENSION.toDouble() / w.toDouble(), MAX_DIMENSION.toDouble() / h.toDouble())
        val scale = min(1.0, min(scaleByPixels, scaleByDim))
        val fitted = fitWithinBudget(w, h, scale)
        val available = fitted.first >= MIN_SIDE && fitted.second >= MIN_SIDE
        return ResolutionPlan(
            tier = ResolutionTier.NATIVE,
            width = fitted.first,
            height = fitted.second,
            available = available,
            unavailableReason = if (available) reason else "面板分辨率低于软件支持的最小尺寸",
            nativeWidth = w,
            nativeHeight = h
        )
    }

    private fun planSupersample(w: Int, h: Int, nativePixels: Long): ResolutionPlan {
        val rawW = w * 1.25
        val rawH = h * 1.25
        val targetW = evenFloor(rawW)
        val targetH = evenFloor(rawH)
        val pixels = targetW.toLong() * targetH
        val available = targetW <= MAX_DIMENSION && targetH <= MAX_DIMENSION &&
            pixels <= MAX_PIXELS && targetW >= MIN_SIDE && targetH >= MIN_SIDE &&
            pixels >= nativePixels
        val reason = when {
            targetW > MAX_DIMENSION || targetH > MAX_DIMENSION ->
                "1.25× 目标超过 4096 px 边长上限"
            pixels > MAX_PIXELS ->
                "1.25× 目标约 ${targetW * targetH / 1_000_000.0} 百万像素，超过 4K 像素预算"
            else -> "当前面板不支持超采样档"
        }
        return ResolutionPlan(
            tier = ResolutionTier.SUPERSAMPLE,
            width = targetW,
            height = targetH,
            available = available,
            unavailableReason = if (available) null else reason,
            nativeWidth = w,
            nativeHeight = h
        )
    }

    private fun fitWithinBudget(w: Int, h: Int, rawScale: Double): Pair<Int, Int> {
        var tw = evenFloor(w * rawScale).coerceAtLeast(2)
        var th = evenFloor(h * rawScale).coerceAtLeast(2)
        while (tw.toLong() * th > MAX_PIXELS || tw > MAX_DIMENSION || th > MAX_DIMENSION) {
            if (tw >= th) tw -= 2 else th -= 2
            if (tw < 2 || th < 2) break
        }
        return tw.coerceAtMost(MAX_DIMENSION) to th.coerceAtMost(MAX_DIMENSION)
    }

    private fun evenFloor(value: Double): Int {
        val v = floor(value).toInt()
        return if (v % 2 == 0) v else v - 1
    }
}
