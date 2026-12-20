package com.example.data

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.BerryCoral
import com.example.ui.theme.ForestLeafGreen
import com.example.ui.theme.ForestLeafLight
import com.example.ui.theme.ForestLeafShadow
import com.example.ui.theme.LavenderDream
import com.example.ui.theme.LavenderDreamLight
import com.example.ui.theme.LavenderDreamShadow
import com.example.ui.theme.LeoOrange
import com.example.ui.theme.LeoOrangeLight
import com.example.ui.theme.LeoOrangeShadow
import com.example.ui.theme.MintMeadow
import com.example.ui.theme.MintMeadowLight
import com.example.ui.theme.MintMeadowShadow
import com.example.ui.theme.SkyLagoon
import com.example.ui.theme.SkyLagoonDeep
import com.example.ui.theme.SkyLagoonLight
import com.example.ui.theme.SkyLagoonShadow

enum class WorldCategory(
    val id: String,
    val titleRes: Int,
    val subtitle: String,
    val badgeTag: String,
    @DrawableRes val illustrationRes: Int,
    val cardTopColor: Color,
    val cardBottomColor: Color,
    val lipShadowColor: Color,
    val accentBadgeColor: Color,
    val badgeContainerColor: Color,
    val screenBackdropTint: Color
) {
    ANIMALS(
        id = "animals",
        titleRes = R.string.category_animals,
        subtitle = "Cuddly forest & savanna friends",
        badgeTag = "5 Pages",
        illustrationRes = R.drawable.img_cat_animals,
        cardTopColor = Color(0xFFFFE7C7),
        cardBottomColor = Color(0xFFFFCFA0),
        lipShadowColor = LeoOrangeShadow,
        accentBadgeColor = LeoOrange,
        badgeContainerColor = LeoOrangeShadow,
        screenBackdropTint = LeoOrangeLight
    ),
    DINOSAURS(
        id = "dinosaurs",
        titleRes = R.string.category_dinosaurs,
        subtitle = "Playful prehistoric valley pals",
        badgeTag = "5 Pages",
        illustrationRes = R.drawable.img_cat_dinosaurs,
        cardTopColor = MintMeadowLight,
        cardBottomColor = Color(0xFFAAF0C4),
        lipShadowColor = ForestLeafShadow,
        accentBadgeColor = ForestLeafGreen,
        badgeContainerColor = ForestLeafShadow,
        screenBackdropTint = ForestLeafLight
    ),
    OCEAN(
        id = "ocean",
        titleRes = R.string.category_ocean,
        subtitle = "Sparkling coral reef wonders",
        badgeTag = "4 Pages",
        illustrationRes = R.drawable.img_cat_ocean,
        cardTopColor = SkyLagoonLight,
        cardBottomColor = Color(0xFF93DCFC),
        lipShadowColor = SkyLagoonShadow,
        accentBadgeColor = SkyLagoon,
        badgeContainerColor = SkyLagoonDeep,
        screenBackdropTint = SkyLagoonLight
    ),
    FANTASY(
        id = "fantasy",
        titleRes = R.string.category_fantasy,
        subtitle = "Unicorns, dragons & sky castles",
        badgeTag = "4 Pages",
        illustrationRes = R.drawable.img_cat_fantasy,
        cardTopColor = LavenderDreamLight,
        cardBottomColor = Color(0xFFD6B9FE),
        lipShadowColor = LavenderDreamShadow,
        accentBadgeColor = LavenderDream,
        badgeContainerColor = LavenderDreamShadow,
        screenBackdropTint = LavenderDreamLight
    );

    companion object {
        fun fromId(id: String?): WorldCategory {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ANIMALS
        }
    }
}

enum class PageMotif {
    LION_CUB,
    BABY_PANDA,
    ELEPHANT,
    SLEEPY_KOALA,
    FOREST_FOX,
    BABY_DINOSAUR,
    TRICERATOPS,
    BABY_TREX,
    STEGOSAURUS,
    PTERODACTYL,
    SMILING_WHALE,
    SEA_TURTLE,
    STARFISH_CORAL,
    OCTOPUS,
    UNICORN,
    CLOUD_CASTLE,
    BABY_DRAGON,
    FAIRY_MUSHROOM
}

@Immutable
data class ColoringPagePreview(
    val id: String,
    val world: WorldCategory,
    val title: String,
    val difficulty: String,
    val starsEarned: Int,
    val motif: PageMotif,
    val accentColor: Color,
    val totalRegions: Int = 0
)

@Immutable
data class GameSettings(
    val isMusicEnabled: Boolean = true,
    val isSoundEnabled: Boolean = true,
    val musicVolume: Float = 0.65f,
    val soundVolume: Float = 0.85f,
    val hapticsEnabled: Boolean = true,
    val showGuidesEnabled: Boolean = true
)
