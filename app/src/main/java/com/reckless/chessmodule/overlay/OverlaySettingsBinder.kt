package com.reckless.chessmodule.overlay

import com.reckless.chessmodule.Config

/**
 * Pushes the display-only settings onto a renderer. Kept in one place so both hosts
 * (Chess.com and Checkmate) apply identical overlay behaviour.
 */
fun BoardCanvasRenderer.applyDisplaySettings(settings: Config.Settings) {
    setShowArrow(settings.showArrow)
    setShowEval(settings.showEval)
    // Humanize forces a second engine line, so its alternatives are worth drawing.
    setSecondaryArrows(settings.multiPv > 1 || settings.humanize)
    setShowBadgeDetail(settings.showDetail)
    setShowEvalBar(settings.showEvalBar)
    setEvalBadgeCorner(badgeCornerOf(settings.badgeCorner))
    setTextSizeSp(textSizeSpOf(settings.textSize))
    setArrowOpacity(settings.arrowOpacity / 100f)
}

/**
 * Same display settings for the view wrapper used by the Chess.com host.
 */
fun BoardOverlayView.applyDisplaySettings(settings: Config.Settings) {
    setShowArrow(settings.showArrow)
    setShowEval(settings.showEval)
    setSecondaryArrows(settings.multiPv > 1 || settings.humanize)
    setShowBadgeDetail(settings.showDetail)
    setShowEvalBar(settings.showEvalBar)
    setEvalBadgeCorner(badgeCornerOf(settings.badgeCorner))
    setTextSizeSp(textSizeSpOf(settings.textSize))
    setArrowOpacity(settings.arrowOpacity / 100f)
}

/** 0 = top left, 1 = top right, 2 = bottom left, 3 = bottom right. */
fun badgeCornerOf(index: Int): BadgeCorner = when (index) {
    0 -> BadgeCorner.TOP_LEFT
    2 -> BadgeCorner.BOTTOM_LEFT
    3 -> BadgeCorner.BOTTOM_RIGHT
    else -> BadgeCorner.TOP_RIGHT
}

/** 0 = small, 1 = default, 2 = large; values match the eval badge text size in sp. */
fun textSizeSpOf(index: Int): Float = when (index) {
    0 -> 12f
    2 -> 20f
    else -> 15f
}
