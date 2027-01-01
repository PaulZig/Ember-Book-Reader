package com.ember.reader.core.model

/**
 * Returns these preferences with every app-wide setting taken from [source]: the page theme,
 * the font and its size, the Reading group (page mode, volume keys, progress percentage,
 * orientation, brightness and its swipe) and the tap zones. These are the same in every book;
 * a book's own settings keep only the rest (spacing, margins, layout, PDF fit).
 */
fun ReaderPreferences.withAppWideFrom(source: ReaderPreferences): ReaderPreferences =
    copy(
        theme = source.theme,
        fontFamily = source.fontFamily,
        customFont = source.customFont,
        fontSize = source.fontSize,
        isPaginated = source.isPaginated,
        volumePageTurn = source.volumePageTurn,
        showProgressIndicator = source.showProgressIndicator,
        orientationLock = source.orientationLock,
        useSystemBrightness = source.useSystemBrightness,
        brightness = source.brightness,
        warmDimming = source.warmDimming,
        edgeBrightnessSwipe = source.edgeBrightnessSwipe,
        brightnessSwipeSide = source.brightnessSwipeSide,
        brightnessSwipeWidth = source.brightnessSwipeWidth,
        topTapZone = source.topTapZone,
        leftTapZone = source.leftTapZone,
        centerTapZone = source.centerTapZone,
        rightTapZone = source.rightTapZone,
        topZoneHeight = source.topZoneHeight,
        leftZoneWidth = source.leftZoneWidth,
        rightZoneWidth = source.rightZoneWidth,
    )
