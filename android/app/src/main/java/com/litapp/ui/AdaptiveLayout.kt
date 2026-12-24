package com.litapp.ui

enum class NavigationLayout { BottomBar, NavigationRail }

internal fun navigationLayoutForWidth(widthDp: Float): NavigationLayout =
    if (widthDp >= 600f) NavigationLayout.NavigationRail else NavigationLayout.BottomBar

internal fun contentMaxWidthDp(layout: NavigationLayout): Int? = when (layout) {
    NavigationLayout.NavigationRail -> 640
    NavigationLayout.BottomBar -> null
}

internal fun readerProseMaxWidthDp(layout: NavigationLayout): Int? = when (layout) {
    NavigationLayout.NavigationRail -> 560
    NavigationLayout.BottomBar -> null
}
