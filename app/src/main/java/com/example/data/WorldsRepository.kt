package com.example.data

import com.example.coloring.IllustrationCatalog
import com.example.ui.theme.BerryCoral
import com.example.ui.theme.ForestLeafGreen
import com.example.ui.theme.LavenderDream
import com.example.ui.theme.LeoOrange
import com.example.ui.theme.MintMeadow
import com.example.ui.theme.SkyLagoon
import com.example.ui.theme.SunbeamGold

object WorldsRepository {

    val allWorlds: List<WorldCategory> = WorldCategory.entries

    fun pagesForWorld(world: WorldCategory): List<ColoringPagePreview> {
        return when (world) {
            WorldCategory.ANIMALS -> listOf(
                ColoringPagePreview(
                    id = "animals_leo",
                    world = WorldCategory.ANIMALS,
                    title = "Leo the Lion Cub",
                    difficulty = "Easy",
                    starsEarned = 0,
                    motif = PageMotif.LION_CUB,
                    accentColor = LeoOrange,
                    totalRegions = IllustrationCatalog.findEntryById("animals_leo")?.totalFillableRegions ?: 0
                ),
                ColoringPagePreview(
                    id = "animals_panda",
                    world = WorldCategory.ANIMALS,
                    title = "Baby Panda",
                    difficulty = "Easy",
                    starsEarned = 0,
                    motif = PageMotif.BABY_PANDA,
                    accentColor = MintMeadow,
                    totalRegions = IllustrationCatalog.findEntryById("animals_panda")?.totalFillableRegions ?: 0
                ),
                ColoringPagePreview(
                    id = "animals_elephant",
                    world = WorldCategory.ANIMALS,
                    title = "Baby Elephant",
                    difficulty = "Easy",
                    starsEarned = 0,
                    motif = PageMotif.ELEPHANT,
                    accentColor = SkyLagoon,
                    totalRegions = IllustrationCatalog.findEntryById("animals_elephant")?.totalFillableRegions ?: 0
                ),
                ColoringPagePreview(
                    id = "animals_koala",
                    world = WorldCategory.ANIMALS,
                    title = "Sleepy Koala",
                    difficulty = "Medium",
                    starsEarned = 0,
                    motif = PageMotif.SLEEPY_KOALA,
                    accentColor = ForestLeafGreen,
                    totalRegions = IllustrationCatalog.findEntryById("animals_koala")?.totalFillableRegions ?: 0
                ),
                ColoringPagePreview(
                    id = "animals_fox",
                    world = WorldCategory.ANIMALS,
                    title = "Sunny Forest Fox",
                    difficulty = "Medium",
                    starsEarned = 0,
                    motif = PageMotif.FOREST_FOX,
                    accentColor = SunbeamGold,
                    totalRegions = IllustrationCatalog.findEntryById("animals_fox")?.totalFillableRegions ?: 0
                )
            )
            WorldCategory.DINOSAURS -> listOf(
                ColoringPagePreview(
                    id = "dino_baby",
                    world = WorldCategory.DINOSAURS,
                    title = "Baby Dinosaur",
                    difficulty = "Easy",
                    starsEarned = 0,
                    motif = PageMotif.BABY_DINOSAUR,
                    accentColor = ForestLeafGreen,
                    totalRegions = IllustrationCatalog.findEntryById("dino_baby")?.totalFillableRegions ?: 0
                ),
                ColoringPagePreview(
                    id = "dino_trike",
                    world = WorldCategory.DINOSAURS,
                    title = "Happy Triceratops",
                    difficulty = "Easy",
                    starsEarned = 0,
                    motif = PageMotif.TRICERATOPS,
                    accentColor = ForestLeafGreen,
                    totalRegions = IllustrationCatalog.findEntryById("dino_trike")?.totalFillableRegions ?: 0
                ),
                ColoringPagePreview(
                    id = "dino_trex",
                    world = WorldCategory.DINOSAURS,
                    title = "Tiny T-Rex Pal",
                    difficulty = "Easy",
                    starsEarned = 0,
                    motif = PageMotif.BABY_TREX,
                    accentColor = MintMeadow,
                    totalRegions = IllustrationCatalog.findEntryById("dino_trex")?.totalFillableRegions ?: 0
                ),
                ColoringPagePreview(
                    id = "dino_stego",
                    world = WorldCategory.DINOSAURS,
                    title = "Spiky Stegosaurus",
                    difficulty = "Medium",
                    starsEarned = 0,
                    motif = PageMotif.STEGOSAURUS,
                    accentColor = LeoOrange,
                    totalRegions = IllustrationCatalog.findEntryById("dino_stego")?.totalFillableRegions ?: 0
                ),
                ColoringPagePreview(
                    id = "dino_ptero",
                    world = WorldCategory.DINOSAURS,
                    title = "Sky Pterodactyl",
                    difficulty = "Medium",
                    starsEarned = 0,
                    motif = PageMotif.PTERODACTYL,
                    accentColor = SkyLagoon,
                    totalRegions = IllustrationCatalog.findEntryById("dino_ptero")?.totalFillableRegions ?: 0
                )
            )
            WorldCategory.OCEAN -> listOf(
                ColoringPagePreview(
                    id = "ocean_whale",
                    world = WorldCategory.OCEAN,
                    title = "Bubbly Baby Whale",
                    difficulty = "Easy",
                    starsEarned = 0,
                    motif = PageMotif.SMILING_WHALE,
                    accentColor = SkyLagoon,
                    totalRegions = IllustrationCatalog.findEntryById("ocean_whale")?.totalFillableRegions ?: 0
                ),
                ColoringPagePreview(
                    id = "ocean_turtle",
                    world = WorldCategory.OCEAN,
                    title = "Reef Sea Turtle",
                    difficulty = "Easy",
                    starsEarned = 0,
                    motif = PageMotif.SEA_TURTLE,
                    accentColor = MintMeadow,
                    totalRegions = IllustrationCatalog.findEntryById("ocean_turtle")?.totalFillableRegions ?: 0
                ),
                ColoringPagePreview(
                    id = "ocean_starfish",
                    world = WorldCategory.OCEAN,
                    title = "Coral Starfish",
                    difficulty = "Easy",
                    starsEarned = 0,
                    motif = PageMotif.STARFISH_CORAL,
                    accentColor = BerryCoral,
                    totalRegions = IllustrationCatalog.findEntryById("ocean_starfish")?.totalFillableRegions ?: 0
                ),
                ColoringPagePreview(
                    id = "ocean_octopus",
                    world = WorldCategory.OCEAN,
                    title = "Giggling Octopus",
                    difficulty = "Medium",
                    starsEarned = 0,
                    motif = PageMotif.OCTOPUS,
                    accentColor = LavenderDream,
                    totalRegions = IllustrationCatalog.findEntryById("ocean_octopus")?.totalFillableRegions ?: 0
                )
            )
            WorldCategory.FANTASY -> listOf(
                ColoringPagePreview(
                    id = "fantasy_unicorn",
                    world = WorldCategory.FANTASY,
                    title = "Starlight Unicorn",
                    difficulty = "Easy",
                    starsEarned = 0,
                    motif = PageMotif.UNICORN,
                    accentColor = LavenderDream,
                    totalRegions = IllustrationCatalog.findEntryById("fantasy_unicorn")?.totalFillableRegions ?: 0
                ),
                ColoringPagePreview(
                    id = "fantasy_castle",
                    world = WorldCategory.FANTASY,
                    title = "Rainbow Cloud Castle",
                    difficulty = "Medium",
                    starsEarned = 0,
                    motif = PageMotif.CLOUD_CASTLE,
                    accentColor = BerryCoral,
                    totalRegions = IllustrationCatalog.findEntryById("fantasy_castle")?.totalFillableRegions ?: 0
                ),
                ColoringPagePreview(
                    id = "fantasy_dragon",
                    world = WorldCategory.FANTASY,
                    title = "Sweet Baby Dragon",
                    difficulty = "Medium",
                    starsEarned = 0,
                    motif = PageMotif.BABY_DRAGON,
                    accentColor = ForestLeafGreen,
                    totalRegions = IllustrationCatalog.findEntryById("fantasy_dragon")?.totalFillableRegions ?: 0
                ),
                ColoringPagePreview(
                    id = "fantasy_mushroom",
                    world = WorldCategory.FANTASY,
                    title = "Fairy Toadstool",
                    difficulty = "Easy",
                    starsEarned = 0,
                    motif = PageMotif.FAIRY_MUSHROOM,
                    accentColor = SunbeamGold,
                    totalRegions = IllustrationCatalog.findEntryById("fantasy_mushroom")?.totalFillableRegions ?: 0
                )
            )
        }
    }

    fun computeEarnedStars(
        page: ColoringPagePreview,
        progressSummary: ArtworkProgressSummary?
    ): Int {
        return when {
            progressSummary?.isCompleted == true -> 3
            progressSummary != null && page.totalRegions > 0 &&
                progressSummary.filledCount >= (page.totalRegions / 2).coerceAtLeast(1) -> 2
            progressSummary != null && progressSummary.filledCount >= 5 -> 2
            progressSummary != null && progressSummary.hasWork -> 1
            else -> page.starsEarned
        }
    }
}
