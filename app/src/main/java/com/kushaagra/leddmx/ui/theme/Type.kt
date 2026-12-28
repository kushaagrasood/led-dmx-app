package com.kushaagra.leddmx.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kushaagra.leddmx.R

/**
 * Bundled variable font families (`res/font/roboto_flex.ttf`, `roboto_mono.ttf`, `roboto_serif.ttf`)
 * configured with explicit Material 3 Expressive variation coordinates.
 *
 * CRITICAL: Every `Font(...)` and `TextStyle(...)` passes `FontWeight.Normal` so API 28+
 * `Typeface.create(base, weight, italic)` never strips custom variable font variation settings.
 */
@OptIn(ExperimentalTextApi::class)
private fun robotoFlexFamily(
    weight: Int,
    width: Float,
    opsz: Float,
    grade: Float? = null,
): FontFamily {
    val settings = buildList {
        add(FontVariation.weight(weight))
        add(FontVariation.width(width))
        add(FontVariation.Setting("opsz", opsz))
        if (grade != null) {
            add(FontVariation.Setting("GRAD", grade))
        }
    }.toTypedArray()
    return FontFamily(
        Font(
            resId = R.font.roboto_flex,
            weight = FontWeight.Normal,
            variationSettings = FontVariation.Settings(*settings),
        ),
    )
}

@OptIn(ExperimentalTextApi::class)
private fun robotoSerifFamily(weight: Int, opsz: Float): FontFamily = FontFamily(
    Font(
        resId = R.font.roboto_serif,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(weight),
            FontVariation.Setting("opsz", opsz),
        ),
    ),
)

@OptIn(ExperimentalTextApi::class)
private fun robotoMonoFamily(weight: Int): FontFamily = FontFamily(
    Font(
        resId = R.font.roboto_mono,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(weight),
        ),
    ),
)

private val DisplayWideFamily = robotoFlexFamily(weight = 850, width = 151f, opsz = 144f, grade = 50f)
private val HeadlineSemiWideFamily = robotoFlexFamily(weight = 750, width = 128f, opsz = 72f)
private val TitleExpressiveFamily = robotoFlexFamily(weight = 650, width = 108f, opsz = 24f)
private val TitleBoldExpressiveFamily = robotoFlexFamily(weight = 750, width = 110f, opsz = 24f)
private val BodyExpressiveFamily = robotoFlexFamily(weight = 400, width = 100f, opsz = 14f)
private val LabelExpressiveFamily = robotoFlexFamily(weight = 600, width = 102f, opsz = 14f)
private val CondensedBadgeFamily = robotoFlexFamily(weight = 650, width = 85f, opsz = 12f)
private val EditorialSerifFamily = robotoSerifFamily(weight = 450, opsz = 16f)
private val RobotoMonoMediumFamily = robotoMonoFamily(weight = 550)
private val RobotoMonoBoldFamily = robotoMonoFamily(weight = 700)

object LedExpressiveStyles {
    val cardTitleBold = TextStyle(
        fontFamily = TitleBoldExpressiveFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    )

    val badgeCondensed = TextStyle(
        fontFamily = CondensedBadgeFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp,
    )

    val editorialSubtitle = TextStyle(
        fontFamily = EditorialSerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    )

    val editorialBody = TextStyle(
        fontFamily = EditorialSerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.1.sp,
    )
}

object LedMonoStyles {
    val monoMd = TextStyle(
        fontFamily = RobotoMonoMediumFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum",
    )

    val monoSm = TextStyle(
        fontFamily = RobotoMonoMediumFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum",
    )

    val monoHeadline = TextStyle(
        fontFamily = RobotoMonoBoldFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.15).sp,
        fontFeatureSettings = "tnum",
    )

    val monoWheelDigit = TextStyle(
        fontFamily = RobotoMonoBoldFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.25).sp,
        fontFeatureSettings = "tnum",
    )
}

val LedDmxTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = DisplayWideFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = DisplayWideFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = HeadlineSemiWideFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = HeadlineSemiWideFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.15).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = TitleExpressiveFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = TitleExpressiveFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = BodyExpressiveFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyExpressiveFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = BodyExpressiveFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = LabelExpressiveFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = LabelExpressiveFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = CondensedBadgeFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
    ),
)
