package com.example.coloring

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.data.PageMotif
import com.example.data.WorldCategory
import com.example.ui.theme.BerryCoral
import com.example.ui.theme.ForestLeafGreen
import com.example.ui.theme.LavenderDream
import com.example.ui.theme.LeoOrange
import com.example.ui.theme.MintMeadow
import com.example.ui.theme.SkyLagoon
import com.example.ui.theme.SunbeamGold

data class IllustrationCatalogEntry(
    val id: String,
    val displayName: String,
    val world: WorldCategory,
    val difficulty: String,
    val motif: PageMotif,
    val accentColor: Color,
    val previewColors: Map<String, Int>,
    val illustration: ColoringIllustration,
    val hasCharacter: Boolean = true
) {
    val totalFillableRegions: Int
        get() = illustration.fillableRegions.size
}

/**
 * Central scalable catalog of all playable Coloring Studio illustrations.
 * New pages register here and automatically integrate with RegionMask, ColoringStudio,
 * ArtworkStorageRepository, and CategoryGallery progress tracking.
 */
object IllustrationCatalog {

    val entries: List<IllustrationCatalogEntry> = listOf(
        IllustrationCatalogEntry(
            id = BabyLionIllustration.ILLUSTRATION_ID,
            displayName = BabyLionIllustration.illustration.title,
            world = WorldCategory.ANIMALS,
            difficulty = "Easy",
            motif = PageMotif.LION_CUB,
            accentColor = LeoOrange,
            previewColors = mapOf(
                "tail" to Color(0xFFFFB74D).toArgb(),
                "tail_tuft" to Color(0xFFE65100).toArgb(),
                "body" to Color(0xFFFFCA3A).toArgb(),
                "belly" to Color(0xFFFFF3C4).toArgb(),
                "ear_left" to Color(0xFFFFCA3A).toArgb(),
                "ear_right" to Color(0xFFFFCA3A).toArgb(),
                "mane" to Color(0xFFFF7A2F).toArgb(),
                "face" to Color(0xFFFFD54F).toArgb(),
                "eye_left" to Color.White.toArgb(),
                "eye_right" to Color.White.toArgb(),
                "muzzle" to Color(0xFFFFF3C4).toArgb(),
                "nose" to Color(0xFFFF6B6B).toArgb(),
                "paw_left" to Color(0xFFFFD54F).toArgb(),
                "paw_right" to Color(0xFFFFD54F).toArgb()
            ),
            illustration = BabyLionIllustration.illustration
        ),
        IllustrationCatalogEntry(
            id = BabyPandaIllustration.ILLUSTRATION_ID,
            displayName = BabyPandaIllustration.illustration.title,
            world = WorldCategory.ANIMALS,
            difficulty = "Easy",
            motif = PageMotif.BABY_PANDA,
            accentColor = MintMeadow,
            previewColors = mapOf(
                "ear_left" to Color(0xFF4E403B).toArgb(),
                "ear_right" to Color(0xFF4E403B).toArgb(),
                "body" to Color(0xFF4E403B).toArgb(),
                "belly" to Color(0xFFFFFBF2).toArgb(),
                "arm_left" to Color(0xFF4E403B).toArgb(),
                "arm_right" to Color(0xFF4E403B).toArgb(),
                "leg_left" to Color(0xFF4E403B).toArgb(),
                "leg_right" to Color(0xFF4E403B).toArgb(),
                "face" to Color(0xFFFFFBF2).toArgb(),
                "eye_patch_left" to Color(0xFF4E403B).toArgb(),
                "eye_patch_right" to Color(0xFF4E403B).toArgb(),
                "eye_left" to Color.White.toArgb(),
                "eye_right" to Color.White.toArgb(),
                "nose" to Color(0xFFFF8A80).toArgb()
            ),
            illustration = BabyPandaIllustration.illustration
        ),
        IllustrationCatalogEntry(
            id = BabyElephantIllustration.ILLUSTRATION_ID,
            displayName = BabyElephantIllustration.illustration.title,
            world = WorldCategory.ANIMALS,
            difficulty = "Easy",
            motif = PageMotif.ELEPHANT,
            accentColor = SkyLagoon,
            previewColors = mapOf(
                "tail" to Color(0xFF81D4FA).toArgb(),
                "tail_tuft" to Color(0xFF4FC3F7).toArgb(),
                "ear_left" to Color(0xFF81D4FA).toArgb(),
                "inner_ear_left" to Color(0xFFFFCDD2).toArgb(),
                "ear_right" to Color(0xFF81D4FA).toArgb(),
                "inner_ear_right" to Color(0xFFFFCDD2).toArgb(),
                "body" to Color(0xFF90CAF9).toArgb(),
                "leg_left" to Color(0xFF81D4FA).toArgb(),
                "leg_right" to Color(0xFF81D4FA).toArgb(),
                "head" to Color(0xFFB3E5FC).toArgb(),
                "eye_left" to Color.White.toArgb(),
                "eye_right" to Color.White.toArgb(),
                "trunk" to Color(0xFF81D4FA).toArgb()
            ),
            illustration = BabyElephantIllustration.illustration
        ),
        IllustrationCatalogEntry(
            id = SleepyKoalaIllustration.ILLUSTRATION_ID,
            displayName = SleepyKoalaIllustration.illustration.title,
            world = WorldCategory.ANIMALS,
            difficulty = "Medium",
            motif = PageMotif.SLEEPY_KOALA,
            accentColor = ForestLeafGreen,
            previewColors = mapOf(
                "branch" to Color(0xFFA1887F).toArgb(),
                "leaf_left" to Color(0xFF81C784).toArgb(),
                "leaf_right" to Color(0xFF66BB6A).toArgb(),
                "ear_left" to Color(0xFFB0BEC5).toArgb(),
                "inner_ear_left" to Color(0xFFFFF8E1).toArgb(),
                "ear_right" to Color(0xFFB0BEC5).toArgb(),
                "inner_ear_right" to Color(0xFFFFF8E1).toArgb(),
                "body" to Color(0xFFB0BEC5).toArgb(),
                "belly" to Color(0xFFFFF8E1).toArgb(),
                "paw_left" to Color(0xFF90A4AE).toArgb(),
                "paw_right" to Color(0xFF90A4AE).toArgb(),
                "head" to Color(0xFFCFD8DC).toArgb(),
                "eye_left" to Color.White.toArgb(),
                "eye_right" to Color.White.toArgb(),
                "nose" to Color(0xFF5D4037).toArgb()
            ),
            illustration = SleepyKoalaIllustration.illustration
        ),
        IllustrationCatalogEntry(
            id = SunnyFoxIllustration.ILLUSTRATION_ID,
            displayName = SunnyFoxIllustration.illustration.title,
            world = WorldCategory.ANIMALS,
            difficulty = "Medium",
            motif = PageMotif.FOREST_FOX,
            accentColor = SunbeamGold,
            previewColors = mapOf(
                "tail" to Color(0xFFFF8A3D).toArgb(),
                "tail_tip" to Color(0xFFFFF8E1).toArgb(),
                "ear_left" to Color(0xFFFF8A3D).toArgb(),
                "inner_ear_left" to Color(0xFFFFE0B2).toArgb(),
                "ear_right" to Color(0xFFFF8A3D).toArgb(),
                "inner_ear_right" to Color(0xFFFFE0B2).toArgb(),
                "body" to Color(0xFFFF9843).toArgb(),
                "chest" to Color(0xFFFFF8E1).toArgb(),
                "paw_left" to Color(0xFF5D4037).toArgb(),
                "paw_right" to Color(0xFF5D4037).toArgb(),
                "head" to Color(0xFFFFA74F).toArgb(),
                "cheek_left" to Color(0xFFFFF8E1).toArgb(),
                "cheek_right" to Color(0xFFFFF8E1).toArgb(),
                "eye_left" to Color.White.toArgb(),
                "eye_right" to Color.White.toArgb(),
                "nose" to Color(0xFF4E342E).toArgb()
            ),
            illustration = SunnyFoxIllustration.illustration
        ),
        IllustrationCatalogEntry(
            id = BabyDinosaurIllustration.ILLUSTRATION_ID,
            displayName = BabyDinosaurIllustration.illustration.title,
            world = WorldCategory.DINOSAURS,
            difficulty = "Easy",
            motif = PageMotif.BABY_DINOSAUR,
            accentColor = ForestLeafGreen,
            previewColors = mapOf(
                "spike_1" to Color(0xFFFFCA3A).toArgb(),
                "spike_2" to Color(0xFFFF9F43).toArgb(),
                "spike_3" to Color(0xFFFFCA3A).toArgb(),
                "spike_4" to Color(0xFFFF9F43).toArgb(),
                "tail" to Color(0xFF66BB6A).toArgb(),
                "arm_back" to Color(0xFF66BB6A).toArgb(),
                "leg_back" to Color(0xFF66BB6A).toArgb(),
                "body" to Color(0xFF81C784).toArgb(),
                "belly" to Color(0xFFFFF3C4).toArgb(),
                "head" to Color(0xFFA5D6A7).toArgb(),
                "arm_front" to Color(0xFF81C784).toArgb(),
                "leg_front" to Color(0xFF81C784).toArgb(),
                "eye_left" to Color.White.toArgb(),
                "eye_right" to Color.White.toArgb()
            ),
            illustration = BabyDinosaurIllustration.illustration
        ),
        IllustrationCatalogEntry(
            id = HappyTriceratopsIllustration.ILLUSTRATION_ID,
            displayName = HappyTriceratopsIllustration.illustration.title,
            world = WorldCategory.DINOSAURS,
            difficulty = "Easy",
            motif = PageMotif.TRICERATOPS,
            accentColor = ForestLeafGreen,
            previewColors = mapOf(
                "tail" to Color(0xFF66BB6A).toArgb(),
                "leg_back_left" to Color(0xFF66BB6A).toArgb(),
                "leg_back_right" to Color(0xFF66BB6A).toArgb(),
                "body" to Color(0xFF81C784).toArgb(),
                "belly" to Color(0xFFFFF3C4).toArgb(),
                "leg_front_left" to Color(0xFF81C784).toArgb(),
                "leg_front_right" to Color(0xFF81C784).toArgb(),
                "frill" to Color(0xFFFFB74D).toArgb(),
                "horn_top" to Color(0xFFFFF8E1).toArgb(),
                "horn_nose" to Color(0xFFFFF8E1).toArgb(),
                "head" to Color(0xFFA5D6A7).toArgb(),
                "eye_left" to Color.White.toArgb(),
                "eye_right" to Color.White.toArgb(),
                "spot_back" to Color(0xFF4CAF50).toArgb()
            ),
            illustration = HappyTriceratopsIllustration.illustration
        ),
        IllustrationCatalogEntry(
            id = TinyTRexIllustration.ILLUSTRATION_ID,
            displayName = TinyTRexIllustration.illustration.title,
            world = WorldCategory.DINOSAURS,
            difficulty = "Easy",
            motif = PageMotif.BABY_TREX,
            accentColor = MintMeadow,
            previewColors = mapOf(
                "tail" to Color(0xFF66BB6A).toArgb(),
                "leg_back" to Color(0xFF66BB6A).toArgb(),
                "arm_back" to Color(0xFF66BB6A).toArgb(),
                "body" to Color(0xFF81C784).toArgb(),
                "belly" to Color(0xFFFFF3C4).toArgb(),
                "spot_1" to Color(0xFFFFCA3A).toArgb(),
                "spot_2" to Color(0xFFFF9F43).toArgb(),
                "leg_front" to Color(0xFF81C784).toArgb(),
                "arm_front" to Color(0xFFA5D6A7).toArgb(),
                "head" to Color(0xFFA5D6A7).toArgb(),
                "eye_left" to Color.White.toArgb(),
                "eye_right" to Color.White.toArgb()
            ),
            illustration = TinyTRexIllustration.illustration
        ),
        IllustrationCatalogEntry(
            id = SpikyStegosaurusIllustration.ILLUSTRATION_ID,
            displayName = SpikyStegosaurusIllustration.illustration.title,
            world = WorldCategory.DINOSAURS,
            difficulty = "Medium",
            motif = PageMotif.STEGOSAURUS,
            accentColor = LeoOrange,
            previewColors = mapOf(
                "plate_1" to Color(0xFFFFCA3A).toArgb(),
                "plate_2" to Color(0xFFFF9F43).toArgb(),
                "plate_3" to Color(0xFFFFCA3A).toArgb(),
                "plate_4" to Color(0xFFFF9F43).toArgb(),
                "tail" to Color(0xFF4DB6AC).toArgb(),
                "leg_back_left" to Color(0xFF4DB6AC).toArgb(),
                "leg_back_right" to Color(0xFF4DB6AC).toArgb(),
                "body" to Color(0xFF80CBC4).toArgb(),
                "belly" to Color(0xFFFFF3C4).toArgb(),
                "leg_front_left" to Color(0xFF80CBC4).toArgb(),
                "leg_front_right" to Color(0xFF80CBC4).toArgb(),
                "head" to Color(0xFFB2DFDB).toArgb(),
                "eye_left" to Color.White.toArgb(),
                "eye_right" to Color.White.toArgb()
            ),
            illustration = SpikyStegosaurusIllustration.illustration
        ),
        IllustrationCatalogEntry(
            id = SkyPterodactylIllustration.ILLUSTRATION_ID,
            displayName = SkyPterodactylIllustration.illustration.title,
            world = WorldCategory.DINOSAURS,
            difficulty = "Medium",
            motif = PageMotif.PTERODACTYL,
            accentColor = SkyLagoon,
            previewColors = mapOf(
                "cloud_left" to Color(0xFFE1F5FE).toArgb(),
                "cloud_right" to Color(0xFFE1F5FE).toArgb(),
                "wing_left" to Color(0xFF64B5F6).toArgb(),
                "wing_right" to Color(0xFF64B5F6).toArgb(),
                "foot_left" to Color(0xFFFFB74D).toArgb(),
                "foot_right" to Color(0xFFFFB74D).toArgb(),
                "body" to Color(0xFFFFCC80).toArgb(),
                "crest" to Color(0xFFFF8A65).toArgb(),
                "head" to Color(0xFFFFE0B2).toArgb(),
                "eye_left" to Color.White.toArgb(),
                "eye_right" to Color.White.toArgb(),
                "beak" to Color(0xFFFFCA3A).toArgb()
            ),
            illustration = SkyPterodactylIllustration.illustration
        ),
        IllustrationCatalogEntry(
            id = BubblyWhaleIllustration.ILLUSTRATION_ID,
            displayName = BubblyWhaleIllustration.illustration.title,
            world = WorldCategory.OCEAN,
            difficulty = "Easy",
            motif = PageMotif.SMILING_WHALE,
            accentColor = SkyLagoon,
            previewColors = mapOf(
                "spout_left" to Color(0xFFB3E5FC).toArgb(),
                "spout_right" to Color(0xFFB3E5FC).toArgb(),
                "bubble_1" to Color(0xFFE1F5FE).toArgb(),
                "bubble_2" to Color(0xFFE1F5FE).toArgb(),
                "tail_fluke" to Color(0xFF4FC3F7).toArgb(),
                "body" to Color(0xFF64B5F6).toArgb(),
                "belly" to Color(0xFFE1F5FE).toArgb(),
                "fin_front" to Color(0xFF4FC3F7).toArgb(),
                "eye_left" to Color.White.toArgb(),
                "eye_right" to Color.White.toArgb()
            ),
            illustration = BubblyWhaleIllustration.illustration
        ),
        IllustrationCatalogEntry(
            id = ReefTurtleIllustration.ILLUSTRATION_ID,
            displayName = ReefTurtleIllustration.illustration.title,
            world = WorldCategory.OCEAN,
            difficulty = "Easy",
            motif = PageMotif.SEA_TURTLE,
            accentColor = MintMeadow,
            previewColors = mapOf(
                "flipper_top_left" to Color(0xFF80CBC4).toArgb(),
                "flipper_top_right" to Color(0xFF80CBC4).toArgb(),
                "flipper_bottom_left" to Color(0xFF80CBC4).toArgb(),
                "flipper_bottom_right" to Color(0xFF80CBC4).toArgb(),
                "tail" to Color(0xFF80CBC4).toArgb(),
                "head" to Color(0xFFA5D6A7).toArgb(),
                "shell" to Color(0xFF66BB6A).toArgb(),
                "shell_center" to Color(0xFFFFCA3A).toArgb(),
                "shell_top" to Color(0xFFFF9F43).toArgb(),
                "shell_bottom" to Color(0xFFFF9F43).toArgb(),
                "eye_left" to Color.White.toArgb(),
                "eye_right" to Color.White.toArgb()
            ),
            illustration = ReefTurtleIllustration.illustration
        ),
        IllustrationCatalogEntry(
            id = CoralStarfishIllustration.ILLUSTRATION_ID,
            displayName = CoralStarfishIllustration.illustration.title,
            world = WorldCategory.OCEAN,
            difficulty = "Easy",
            motif = PageMotif.STARFISH_CORAL,
            accentColor = BerryCoral,
            previewColors = mapOf(
                "bubble_1" to Color(0xFFB3E5FC).toArgb(),
                "bubble_2" to Color(0xFFB3E5FC).toArgb(),
                "bubble_3" to Color(0xFFB3E5FC).toArgb(),
                "star_body" to Color(0xFFFF8A80).toArgb(),
                "spot_left" to Color(0xFFFFCA3A).toArgb(),
                "spot_right" to Color(0xFFFFCA3A).toArgb(),
                "belly_patch" to Color(0xFFFFF3C4).toArgb(),
                "eye_left" to Color.White.toArgb(),
                "eye_right" to Color.White.toArgb()
            ),
            illustration = CoralStarfishIllustration.illustration
        ),
        IllustrationCatalogEntry(
            id = GigglingOctopusIllustration.ILLUSTRATION_ID,
            displayName = GigglingOctopusIllustration.illustration.title,
            world = WorldCategory.OCEAN,
            difficulty = "Medium",
            motif = PageMotif.OCTOPUS,
            accentColor = LavenderDream,
            previewColors = mapOf(
                "tentacle_1" to Color(0xFFCE93D8).toArgb(),
                "tentacle_2" to Color(0xFFBA68C8).toArgb(),
                "tentacle_3" to Color(0xFFCE93D8).toArgb(),
                "tentacle_4" to Color(0xFFBA68C8).toArgb(),
                "tentacle_5" to Color(0xFFCE93D8).toArgb(),
                "head" to Color(0xFFE1BEE7).toArgb(),
                "spot_left" to Color(0xFFFFCA3A).toArgb(),
                "spot_top" to Color(0xFFFF8A80).toArgb(),
                "spot_right" to Color(0xFFFFCA3A).toArgb(),
                "eye_left" to Color.White.toArgb(),
                "eye_right" to Color.White.toArgb()
            ),
            illustration = GigglingOctopusIllustration.illustration
        ),
        IllustrationCatalogEntry(
            id = StarlightUnicornIllustration.ILLUSTRATION_ID,
            displayName = StarlightUnicornIllustration.illustration.title,
            world = WorldCategory.FANTASY,
            difficulty = "Easy",
            motif = PageMotif.UNICORN,
            accentColor = LavenderDream,
            previewColors = mapOf(
                "tail" to Color(0xFFF48FB1).toArgb(),
                "ear_left" to Color(0xFFFCE4EC).toArgb(),
                "ear_right" to Color(0xFFFCE4EC).toArgb(),
                "horn" to Color(0xFFFFCA3A).toArgb(),
                "body" to Color(0xFFFFFBF7).toArgb(),
                "belly" to Color(0xFFF3E5F5).toArgb(),
                "hoof_left" to Color(0xFFCE93D8).toArgb(),
                "hoof_right" to Color(0xFFCE93D8).toArgb(),
                "head" to Color(0xFFFFFBF7).toArgb(),
                "mane_tuft" to Color(0xFFB39DDB).toArgb(),
                "muzzle" to Color(0xFFFFCDD2).toArgb(),
                "eye_left" to Color.White.toArgb(),
                "eye_right" to Color.White.toArgb()
            ),
            illustration = StarlightUnicornIllustration.illustration
        ),
        IllustrationCatalogEntry(
            id = RainbowCastleIllustration.ILLUSTRATION_ID,
            displayName = RainbowCastleIllustration.illustration.title,
            world = WorldCategory.FANTASY,
            difficulty = "Medium",
            motif = PageMotif.CLOUD_CASTLE,
            accentColor = BerryCoral,
            previewColors = mapOf(
                "rainbow_outer" to Color(0xFFFF8A80).toArgb(),
                "rainbow_inner" to Color(0xFFFFCA3A).toArgb(),
                "tower_left" to Color(0xFFF3E5F5).toArgb(),
                "tower_right" to Color(0xFFF3E5F5).toArgb(),
                "keep_center" to Color(0xFFFFF8E1).toArgb(),
                "roof_left" to Color(0xFFBA68C8).toArgb(),
                "roof_right" to Color(0xFFBA68C8).toArgb(),
                "roof_center" to Color(0xFFFF6B6B).toArgb(),
                "window_left" to Color(0xFF81D4FA).toArgb(),
                "window_right" to Color(0xFF81D4FA).toArgb(),
                "door" to Color(0xFFFFCA3A).toArgb(),
                "cloud_base" to Color(0xFFE1F5FE).toArgb()
            ),
            illustration = RainbowCastleIllustration.illustration,
            hasCharacter = false
        ),
        IllustrationCatalogEntry(
            id = SweetDragonIllustration.ILLUSTRATION_ID,
            displayName = SweetDragonIllustration.illustration.title,
            world = WorldCategory.FANTASY,
            difficulty = "Medium",
            motif = PageMotif.BABY_DRAGON,
            accentColor = ForestLeafGreen,
            previewColors = mapOf(
                "wing_left" to Color(0xFFCE93D8).toArgb(),
                "wing_right" to Color(0xFFCE93D8).toArgb(),
                "tail" to Color(0xFF66BB6A).toArgb(),
                "horn_left" to Color(0xFFFFCA3A).toArgb(),
                "horn_right" to Color(0xFFFFCA3A).toArgb(),
                "body" to Color(0xFF81C784).toArgb(),
                "belly" to Color(0xFFFFF3C4).toArgb(),
                "foot_left" to Color(0xFF66BB6A).toArgb(),
                "foot_right" to Color(0xFF66BB6A).toArgb(),
                "crest" to Color(0xFFFFCA3A).toArgb(),
                "head" to Color(0xFFA5D6A7).toArgb(),
                "snout" to Color(0xFFFFF3C4).toArgb(),
                "eye_left" to Color.White.toArgb(),
                "eye_right" to Color.White.toArgb()
            ),
            illustration = SweetDragonIllustration.illustration
        ),
        IllustrationCatalogEntry(
            id = FairyToadstoolIllustration.ILLUSTRATION_ID,
            displayName = FairyToadstoolIllustration.illustration.title,
            world = WorldCategory.FANTASY,
            difficulty = "Easy",
            motif = PageMotif.FAIRY_MUSHROOM,
            accentColor = SunbeamGold,
            previewColors = mapOf(
                "grass_left" to Color(0xFF81C784).toArgb(),
                "grass_right" to Color(0xFF81C784).toArgb(),
                "chimney" to Color(0xFFA1887F).toArgb(),
                "stem" to Color(0xFFFFF8E1).toArgb(),
                "door" to Color(0xFFFFCA3A).toArgb(),
                "window" to Color(0xFF81D4FA).toArgb(),
                "cap" to Color(0xFFFF6B6B).toArgb(),
                "spot_1" to Color(0xFFFFFBF2).toArgb(),
                "spot_2" to Color(0xFFFFFBF2).toArgb(),
                "spot_3" to Color(0xFFFFFBF2).toArgb()
            ),
            illustration = FairyToadstoolIllustration.illustration,
            hasCharacter = false
        )
    )

    private val entriesById: Map<String, IllustrationCatalogEntry> = entries.associateBy { it.id }
    private val entriesByMotif: Map<PageMotif, IllustrationCatalogEntry> = entries.associateBy { it.motif }

    val allIds: List<String> = entries.map { it.id }

    fun findEntryById(id: String?): IllustrationCatalogEntry? {
        if (id.isNullOrBlank()) return null
        return entriesById[id]
    }

    fun resolveCelebrationEntry(illustrationId: String?): IllustrationCatalogEntry {
        return findEntryById(illustrationId)
            ?: entriesById[BabyLionIllustration.ILLUSTRATION_ID]
            ?: entries.first()
    }

    fun findEntryByMotif(motif: PageMotif): IllustrationCatalogEntry? = entriesByMotif[motif]

    fun findById(id: String?): ColoringIllustration? {
        return findEntryById(id)?.illustration
    }

    fun hasCharacter(illustrationId: String?): Boolean {
        return findEntryById(illustrationId)?.hasCharacter ?: false
    }

    fun entriesForWorld(world: WorldCategory): List<IllustrationCatalogEntry> {
        return entries.filter { it.world == world }
    }
}
