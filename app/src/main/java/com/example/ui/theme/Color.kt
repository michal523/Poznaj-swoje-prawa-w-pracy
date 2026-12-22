package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Minimalist Light Editorial Palette
val AtlasPaper = Color(0xFFFAF9F6)
val AtlasCardSurface = Color(0xFFFFFFFF)
val AtlasSurfaceVariant = Color(0xFFF2EFE9)
val AtlasSurfaceDim = Color(0xFFEBE7DF)
val AtlasOutline = Color(0xFFE3DFD6)
val AtlasOutlineStrong = Color(0xFFC9C4B8)

val AtlasIndigo = Color(0xFF274060)
val AtlasIndigoLight = Color(0xFF3E5C82)
val AtlasIndigoContainer = Color(0xFFE1E9F4)
val AtlasOnIndigoContainer = Color(0xFF13243B)

val AtlasBrass = Color(0xFF8C6D32)
val AtlasBrassContainer = Color(0xFFF6EEDF)
val AtlasOnBrassContainer = Color(0xFF3B2B0D)

val AtlasSage = Color(0xFF2E6B56)
val AtlasSageContainer = Color(0xFFDEF0E8)
val AtlasOnSageContainer = Color(0xFF0E382A)

val AtlasCoralError = Color(0xFFB34039)
val AtlasCoralErrorContainer = Color(0xFFFCE6E4)
val AtlasOnCoralErrorContainer = Color(0xFF4A120F)

val AtlasInk = Color(0xFF1B1F24)
val AtlasInkMuted = Color(0xFF5A626D)

// Dark Mode Editorial Equivalents
val AtlasDarkBackground = Color(0xFF13161B)
val AtlasDarkSurface = Color(0xFF1C2027)
val AtlasDarkSurfaceVariant = Color(0xFF262B34)
val AtlasDarkOutline = Color(0xFF353B46)
val AtlasDarkIndigo = Color(0xFFA9C5EB)
val AtlasDarkIndigoContainer = Color(0xFF243A57)
val AtlasDarkBrass = Color(0xFFE5C483)
val AtlasDarkBrassContainer = Color(0xFF473717)
val AtlasDarkSage = Color(0xFF97D6BE)
val AtlasDarkSageContainer = Color(0xFF184737)
val AtlasDarkInk = Color(0xFFF1EFEA)
val AtlasDarkInkMuted = Color(0xFFB3B8C2)

data class CategoryPastelStyle(
    val container: Color,
    val onContainer: Color,
    val border: Color,
    val accent: Color
)

private val CategoryPastelsLight = listOf(
    // 1: Przepisy ogólne — Soft Periwinkle
    CategoryPastelStyle(Color(0xFFE6ECFA), Color(0xFF1F3054), Color(0xFFCBD7F2), Color(0xFF4A66A0)),
    // 2: Stosunek pracy — Sage Mint
    CategoryPastelStyle(Color(0xFFE2F2EA), Color(0xFF183D2D), Color(0xFFC5E3D4), Color(0xFF3A7B5E)),
    // 3: Wynagrodzenia — Warm Buttercup
    CategoryPastelStyle(Color(0xFFFBF1D8), Color(0xFF47360E), Color(0xFFF0DFB3), Color(0xFF9E7B27)),
    // 4: Czas pracy — Sky Mist
    CategoryPastelStyle(Color(0xFFE0F1FA), Color(0xFF14384B), Color(0xFFBEE1F3), Color(0xFF357699)),
    // 5: Uprawnienia rodzicielskie — Blush Rose
    CategoryPastelStyle(Color(0xFFFAE6EA), Color(0xFF4D1E28), Color(0xFFF1C9D1), Color(0xFFA84B5F)),
    // 6: Urlopy pracownicze — Soft Peach
    CategoryPastelStyle(Color(0xFFFCEADF), Color(0xFF4E2A15), Color(0xFFF4D1BA), Color(0xFFB36339)),
    // 7: Młodociani — Pastel Lilac
    CategoryPastelStyle(Color(0xFFEEE7FA), Color(0xFF332152), Color(0xFFD9CAF2), Color(0xFF6B4EA1)),
    // 8: Niepełnosprawni — Seafoam Teal
    CategoryPastelStyle(Color(0xFFDDF3F0), Color(0xFF123E38), Color(0xFFBAE3DD), Color(0xFF2D7E73)),
    // 9: Legalność zatrudnienia obywateli PL — Warm Sand
    CategoryPastelStyle(Color(0xFFF4EDE3), Color(0xFF403121), Color(0xFFE5D7C4), Color(0xFF8A6B4A)),
    // 10: Legalność zatrudnienia cudzoziemców — Powder Slate
    CategoryPastelStyle(Color(0xFFE7EEF2), Color(0xFF21343E), Color(0xFFCCDADF), Color(0xFF4D6E7D)),
    // 11: Praca tymczasowa — Soft Apricot
    CategoryPastelStyle(Color(0xFFFDF0DF), Color(0xFF4C3112), Color(0xFFF4DBBA), Color(0xFFA87032)),
    // 12: Agencje zatrudnienia — Dusty Lavender
    CategoryPastelStyle(Color(0xFFF0EAF6), Color(0xFF37274A), Color(0xFFDCD0EA), Color(0xFF725596)),
    // 13: Delegowanie — Pale Moss
    CategoryPastelStyle(Color(0xFFECF3E0), Color(0xFF2C3E16), Color(0xFFD6E4BF), Color(0xFF618235)),
    // 14: Kary — Muted Terracotta Mist
    CategoryPastelStyle(Color(0xFFF9E7E3), Color(0xFF4C221A), Color(0xFFF0C9C1), Color(0xFFA85242)),
    // 15: Wykroczenia — Dusty Coral
    CategoryPastelStyle(Color(0xFFFBE5E9), Color(0xFF4F1B26), Color(0xFFF2C6CE), Color(0xFFA94458)),
    // 16: Bezpieczeństwo i higiena pracy — Fresh Pistachio
    CategoryPastelStyle(Color(0xFFE5F4E8), Color(0xFF194123), Color(0xFFC8E7CE), Color(0xFF3B854B)),
    // 17: Wiedza ogólna (Poza bazą 407) — Soft Iris
    CategoryPastelStyle(Color(0xFFEAE7F7), Color(0xFF2B2445), Color(0xFFD2CBEA), Color(0xFF5E4EA1))
)

private val CategoryPastelsDark = listOf(
    CategoryPastelStyle(Color(0xFF242F47), Color(0xFFD5E1FA), Color(0xFF39486B), Color(0xFF8FAEEB)),
    CategoryPastelStyle(Color(0xFF1D362B), Color(0xFFCDEEE0), Color(0xFF2F5444), Color(0xFF7AC9A6)),
    CategoryPastelStyle(Color(0xFF3C3016), Color(0xFFF7E5B7), Color(0xFF5C4A22), Color(0xFFDDBA63)),
    CategoryPastelStyle(Color(0xFF1A3342), Color(0xFFCDE9F7), Color(0xFF2B4F66), Color(0xFF74BAE0)),
    CategoryPastelStyle(Color(0xFF402028), Color(0xFFFAD8DF), Color(0xFF61313D), Color(0xFFE0899B)),
    CategoryPastelStyle(Color(0xFF402617), Color(0xFFFCE0CE), Color(0xFF613B24), Color(0xFFE39E74)),
    CategoryPastelStyle(Color(0xFF2F2245), Color(0xFFE6DAF7), Color(0xFF49356B), Color(0xFFB295E6)),
    CategoryPastelStyle(Color(0xFF183834), Color(0xFFC9EFEA), Color(0xFF275751), Color(0xFF6EC9BD)),
    CategoryPastelStyle(Color(0xFF362C20), Color(0xFFF0E4D5), Color(0xFF524332), Color(0xFFC7AD8D)),
    CategoryPastelStyle(Color(0xFF233038), Color(0xFFD8E6EE), Color(0xFF364954), Color(0xFF8FB0C2)),
    CategoryPastelStyle(Color(0xFF3D2A15), Color(0xFFFBE5CA), Color(0xFF5E4121), Color(0xFFDFAC70)),
    CategoryPastelStyle(Color(0xFF322540), Color(0xFFE9DEF4), Color(0xFF4D3961), Color(0xFFB596D9)),
    CategoryPastelStyle(Color(0xFF2B381B), Color(0xFFE3EFCF), Color(0xFF42572A), Color(0xFF9EC76B)),
    CategoryPastelStyle(Color(0xFF40221C), Color(0xFFF7DAD4), Color(0xFF61342C), Color(0xFFE08E7E)),
    CategoryPastelStyle(Color(0xFF421E26), Color(0xFFFAD5DC), Color(0xFF632E3A), Color(0xFFE38699)),
    CategoryPastelStyle(Color(0xFF1E3824), Color(0xFFD4F0D9), Color(0xFF2E5738), Color(0xFF7CCB8C)),
    // 17: Wiedza ogólna (Poza bazą 407)
    CategoryPastelStyle(Color(0xFF2B2445), Color(0xFFEAE7F7), Color(0xFF463B6E), Color(0xFFA99AE8))
)

fun pastelForCategory(categoryId: Int, isDark: Boolean): CategoryPastelStyle {
    val index = (categoryId - 1).coerceIn(0, 16)
    return if (isDark) CategoryPastelsDark[index] else CategoryPastelsLight[index]
}
