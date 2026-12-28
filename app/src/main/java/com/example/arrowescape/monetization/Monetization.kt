package com.example.arrowescape.monetization

import androidx.compose.ui.graphics.Color

/**
 * Arrow rendering style selectable in the Monochrome Studio shop.
 */
enum class ArrowSkinStyle {
    NEON_TUBE,     // Solid sculpted monochrome bar with crisp highlight
    HOLO_WIRE,     // Architectural hollow dual-rail outline
    PLASMA_BLADE,  // Sharp brutalist razor-edge beam
    CYBER_PULSE    // Heavy ink bar with dashed core stitching
}

/**
 * Monochrome arrow shade palette (7 pure grayscale editions — zero hue).
 */
data class ArrowThemeSpec(
    val id: String,
    val nameEn: String,
    val nameFa: String,
    val nameAr: String,
    val costCoins: Int,
    val colors: List<Color>,
    val glowAlpha: Float = 0.22f,
    val skinStyle: ArrowSkinStyle = ArrowSkinStyle.NEON_TUBE
) {
    fun localizedName(lang: String): String = when (lang) {
        "fa" -> nameFa
        "ar" -> nameAr
        else -> nameEn
    }
}

/**
 * Monochrome board environment design (7 pure black/white/gray editions).
 */
data class BoardThemeSpec(
    val id: String,
    val nameEn: String,
    val nameFa: String,
    val nameAr: String,
    val costCoins: Int,
    val bgTop: Color,
    val bgBottom: Color,
    val ambientAccent: Color,
    val darkSurface: Color,
    val darkGridDot: Color,
    val darkBorder: Color,
    val lightSurface: Color,
    val lightGridDot: Color,
    val lightBorder: Color,
    val defaultArrowThemeId: String = "obsidian_ink"
) {
    fun localizedName(lang: String): String = when (lang) {
        "fa" -> nameFa
        "ar" -> nameAr
        else -> nameEn
    }
}

data class ArrowSkinSpec(
    val id: String,
    val style: ArrowSkinStyle,
    val nameEn: String,
    val nameFa: String,
    val nameAr: String,
    val costCoins: Int
) {
    fun localizedName(lang: String): String = when (lang) {
        "fa" -> nameFa
        "ar" -> nameAr
        else -> nameEn
    }
}

object CosmeticsCatalog {
    val arrowThemes: List<ArrowThemeSpec> = listOf(
        ArrowThemeSpec(
            id = "obsidian_ink",
            nameEn = "Pure Chalk", nameFa = "گچ خالص", nameAr = "الطباشير النقي",
            costCoins = 0,
            colors = listOf(
                Color(0xFFFFFFFF),
                Color(0xFFE6E6E6),
                Color(0xFFCCCCCC),
                Color(0xFFB3B3B3),
                Color(0xFFF5F5F5)
            ),
            glowAlpha = 0.24f
        ),
        ArrowThemeSpec(
            id = "silver_wire",
            nameEn = "Brushed Silver", nameFa = "نقره‌ای مات", nameAr = "الفضة المصقولة",
            costCoins = 120,
            colors = listOf(
                Color(0xFFF0F0F0),
                Color(0xFFD6D6D6),
                Color(0xFFBDBDBD),
                Color(0xFFA3A3A3),
                Color(0xFFE3E3E3)
            ),
            glowAlpha = 0.20f
        ),
        ArrowThemeSpec(
            id = "graphite_cut",
            nameEn = "Graphite", nameFa = "گرافیت", nameAr = "الغرافيت",
            costCoins = 160,
            colors = listOf(
                Color(0xFFE0E0E0),
                Color(0xFFC2C2C2),
                Color(0xFFA6A6A6),
                Color(0xFF8A8A8A),
                Color(0xFFD1D1D1)
            ),
            glowAlpha = 0.16f
        ),
        ArrowThemeSpec(
            id = "ivory_press",
            nameEn = "Ivory Press", nameFa = "عاجی", nameAr = "العاج",
            costCoins = 200,
            colors = listOf(
                Color(0xFFFAFAFA),
                Color(0xFFE8E8E8),
                Color(0xFFD4D4D4),
                Color(0xFFFCFCFC),
                Color(0xFFBFBFBF)
            ),
            glowAlpha = 0.28f
        ),
        ArrowThemeSpec(
            id = "ash_architect",
            nameEn = "Concrete Ash", nameFa = "خاکستر بتنی", nameAr = "رماد الخرسانة",
            costCoins = 240,
            colors = listOf(
                Color(0xFFD9D9D9),
                Color(0xFFB8B8B8),
                Color(0xFF999999),
                Color(0xFFF2F2F2),
                Color(0xFFC7C7C7)
            ),
            glowAlpha = 0.18f
        ),
        ArrowThemeSpec(
            id = "high_contrast",
            nameEn = "Noir Contrast", nameFa = "کنتراست نوآر", nameAr = "تباين نوار",
            costCoins = 260,
            colors = listOf(
                Color(0xFFFFFFFF),
                Color(0xFFFFFFFF),
                Color(0xFFE0E0E0),
                Color(0xFFFFFFFF),
                Color(0xFFD1D1D1)
            ),
            glowAlpha = 0.30f
        ),
        ArrowThemeSpec(
            id = "vapor_mono",
            nameEn = "Monolith", nameFa = "مونولیت", nameAr = "مونوليث",
            costCoins = 300,
            colors = listOf(
                Color(0xFFF5F5F5),
                Color(0xFFB5B5B5),
                Color(0xFFE0E0E0),
                Color(0xFF8C8C8C),
                Color(0xFFFFFFFF)
            ),
            glowAlpha = 0.26f
        )
    )

    val boardThemes: List<BoardThemeSpec> = listOf(
        BoardThemeSpec(
            id = "obsidian_slate",
            nameEn = "Obsidian", nameFa = "آبسیدین", nameAr = "أوبسيديان",
            costCoins = 0,
            bgTop = Color(0xFF000000),
            bgBottom = Color(0xFF0D0D0D),
            ambientAccent = Color(0xFFFFFFFF),
            darkSurface = Color(0xFF0E0E0E),
            darkGridDot = Color(0xFF3A3A3A),
            darkBorder = Color(0xFF474747),
            lightSurface = Color(0xFFFFFFFF),
            lightGridDot = Color(0xFFC7C7C7),
            lightBorder = Color(0xFF262626),
            defaultArrowThemeId = "obsidian_ink"
        ),
        BoardThemeSpec(
            id = "graphite_matte",
            nameEn = "Matte Carbon", nameFa = "کربن مات", nameAr = "كربون مطفي",
            costCoins = 140,
            bgTop = Color(0xFF0A0A0A),
            bgBottom = Color(0xFF171717),
            ambientAccent = Color(0xFFD9D9D9),
            darkSurface = Color(0xFF141414),
            darkGridDot = Color(0xFF444444),
            darkBorder = Color(0xFF5A5A5A),
            lightSurface = Color(0xFFF7F7F7),
            lightGridDot = Color(0xFFBBBBBB),
            lightBorder = Color(0xFF404040),
            defaultArrowThemeId = "silver_wire"
        ),
        BoardThemeSpec(
            id = "charcoal_gallery",
            nameEn = "Gallery Dark", nameFa = "گالری تاریک", nameAr = "معرض داكن",
            costCoins = 180,
            bgTop = Color(0xFF111111),
            bgBottom = Color(0xFF1C1C1C),
            ambientAccent = Color(0xFFE5E5E5),
            darkSurface = Color(0xFF191919),
            darkGridDot = Color(0xFF4A4A4A),
            darkBorder = Color(0xFF6B6B6B),
            lightSurface = Color(0xFFF2F2F2),
            lightGridDot = Color(0xFFB3B3B3),
            lightBorder = Color(0xFF525252),
            defaultArrowThemeId = "graphite_cut"
        ),
        BoardThemeSpec(
            id = "noir_grid",
            nameEn = "Noir Blueprint", nameFa = "نقشه نوآر", nameAr = "مخطط نوار",
            costCoins = 220,
            bgTop = Color(0xFF050505),
            bgBottom = Color(0xFF050505),
            ambientAccent = Color(0xFFFFFFFF),
            darkSurface = Color(0xFF080808),
            darkGridDot = Color(0xFF5E5E5E),
            darkBorder = Color(0xFF8C8C8C),
            lightSurface = Color(0xFFFFFFFF),
            lightGridDot = Color(0xFF9E9E9E),
            lightBorder = Color(0xFF111111),
            defaultArrowThemeId = "high_contrast"
        ),
        BoardThemeSpec(
            id = "concrete_studio",
            nameEn = "Brutalist Concrete", nameFa = "بتن خام", nameAr = "خرسانة صافية",
            costCoins = 260,
            bgTop = Color(0xFF171717),
            bgBottom = Color(0xFF242424),
            ambientAccent = Color(0xFFCCCCCC),
            darkSurface = Color(0xFF1E1E1E),
            darkGridDot = Color(0xFF555555),
            darkBorder = Color(0xFF7A7A7A),
            lightSurface = Color(0xFFEBEBEB),
            lightGridDot = Color(0xFFA8A8A8),
            lightBorder = Color(0xFF4A4A4A),
            defaultArrowThemeId = "ash_architect"
        ),
        BoardThemeSpec(
            id = "pitch_zero",
            nameEn = "Zero Pitch", nameFa = "تاریکی مطلق", nameAr = "سواد مطلق",
            costCoins = 280,
            bgTop = Color(0xFF000000),
            bgBottom = Color(0xFF000000),
            ambientAccent = Color(0xFFF5F5F5),
            darkSurface = Color(0xFF030303),
            darkGridDot = Color(0xFF2B2B2B),
            darkBorder = Color(0xFF333333),
            lightSurface = Color(0xFFFFFFFF),
            lightGridDot = Color(0xFFD6D6D6),
            lightBorder = Color(0xFF1F1F1F),
            defaultArrowThemeId = "ivory_press"
        ),
        BoardThemeSpec(
            id = "monolith_archive",
            nameEn = "Monolith", nameFa = "مونولیت", nameAr = "مونوليث",
            costCoins = 320,
            bgTop = Color(0xFF0C0C0C),
            bgBottom = Color(0xFF1A1A1A),
            ambientAccent = Color(0xFFFFFFFF),
            darkSurface = Color(0xFF121212),
            darkGridDot = Color(0xFF666666),
            darkBorder = Color(0xFFB3B3B3),
            lightSurface = Color(0xFFFAFAFA),
            lightGridDot = Color(0xFFB5B5B5),
            lightBorder = Color(0xFF171717),
            defaultArrowThemeId = "vapor_mono"
        )
    )

    val arrowSkins: List<ArrowSkinSpec> = listOf(
        ArrowSkinSpec("tube", ArrowSkinStyle.NEON_TUBE, "Solid Ink", "جوهر یکدست", "حبر مصمت", 0),
        ArrowSkinSpec("holo", ArrowSkinStyle.HOLO_WIRE, "Double Rail", "دوقلو توخالی", "مسار مزدوج", 150),
        ArrowSkinSpec("blade", ArrowSkinStyle.PLASMA_BLADE, "Razor Edge", "تیغه تیز", "حافة حادة", 220),
        ArrowSkinSpec("pulse", ArrowSkinStyle.CYBER_PULSE, "Stitched Line", "خط‌چین", "خط متقطع", 280)
    )

    // Seamless backward-compatible ID migration from v1 & v2 color IDs
    private fun normalizeArrowId(id: String): String = when (id) {
        "neon_default", "neon_void" -> "obsidian_ink"
        "aurora_silk", "frozen_galaxy" -> "silver_wire"
        "cyber_tokyo" -> "high_contrast"
        "toxic_reactor" -> "graphite_cut"
        "solar_amber", "solar_flare" -> "ivory_press"
        "frost_prism", "deep_ocean" -> "ash_architect"
        "digital_matrix" -> "vapor_mono"
        else -> id
    }

    private fun normalizeBoardId(id: String): String = when (id) {
        "midnight_navy", "neon_void" -> "obsidian_slate"
        "deep_indigo", "cyber_tokyo" -> "graphite_matte"
        "frozen_galaxy" -> "charcoal_gallery"
        "nordic_pine", "toxic_reactor" -> "noir_grid"
        "solar_flare" -> "concrete_studio"
        "deep_ocean" -> "pitch_zero"
        "digital_matrix" -> "monolith_archive"
        else -> id
    }

    fun arrowTheme(id: String): ArrowThemeSpec {
        val norm = normalizeArrowId(id)
        return arrowThemes.find { it.id == norm } ?: arrowThemes.first()
    }

    fun boardTheme(id: String): BoardThemeSpec {
        val norm = normalizeBoardId(id)
        return boardThemes.find { it.id == norm } ?: boardThemes.first()
    }

    fun arrowSkin(id: String): ArrowSkinSpec =
        arrowSkins.find { it.id == id } ?: arrowSkins.first()
}

interface AdController {
    val isConfigured: Boolean
    fun showRewardedAd(onRewarded: () -> Unit, onUnavailable: () -> Unit)
    fun maybeShowInterstitialAfterLevel(completedLevel: Int, onDone: () -> Unit)
}

class OfflineNoOpAdController : AdController {
    override val isConfigured: Boolean = false
    override fun showRewardedAd(onRewarded: () -> Unit, onUnavailable: () -> Unit) {
        onUnavailable()
    }
    override fun maybeShowInterstitialAfterLevel(completedLevel: Int, onDone: () -> Unit) {
        onDone()
    }
}
