package com.yourname.medreminder.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.unit.sp

private val base = Typography()

/** Larger than the Material defaults, for older eyes. Still scales with system font size. */
val LargeTypography = Typography(
    headlineSmall = base.headlineSmall.copy(fontSize = 28.sp, lineHeight = 36.sp),
    titleLarge = base.titleLarge.copy(fontSize = 26.sp, lineHeight = 34.sp),
    titleMedium = base.titleMedium.copy(fontSize = 21.sp, lineHeight = 28.sp),
    bodyLarge = base.bodyLarge.copy(fontSize = 20.sp, lineHeight = 28.sp),
    bodyMedium = base.bodyMedium.copy(fontSize = 18.sp, lineHeight = 26.sp),
    bodySmall = base.bodySmall.copy(fontSize = 16.sp, lineHeight = 22.sp),
    labelLarge = base.labelLarge.copy(fontSize = 18.sp, lineHeight = 24.sp),
)
