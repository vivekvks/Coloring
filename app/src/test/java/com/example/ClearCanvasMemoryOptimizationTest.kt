package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.coloring.BrushStroke
import com.example.coloring.ColoringCommand
import com.example.coloring.ColoringDocumentState
import com.example.coloring.ColoringEngine
import com.example.coloring.NormalizedPoint
import com.example.coloring.PaintOperation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClearCanvasMemoryOptimizationTest {

    private fun makeStroke(
        id: Long,
        pointCount: Int = 5,
        colorArgb: Int = 0xFFFF7A2F.toInt(),
        isEraser: Boolean = false,
        targetRegionId: String? = "mane"
    ): BrushStroke {
        val points = List(pointCount) { i ->
            val t = i.toFloat() / pointCount.coerceAtLeast(1)
            NormalizedPoint(0.2f + 0.6f * t, 0.2f + 0.6f * t)
        }
        return BrushStroke(
            id = id,
            points = points,
            colorArgb = colorArgb,
            normalizedRadius = 0.026f,
            isEraser = isEraser,
            targetRegionId = targetRegionId
        )
    }

    @Test
    fun clearThenUndo_restoresExactStateAndOmitsRedundantPreviousStrokes() {
        val orange = 0xFFFF7A2F.toInt()
        val blue = 0xFF2563EB.toInt()
        val stroke1 = makeStroke(id = 1L, pointCount = 12, colorArgb = orange, targetRegionId = "mane")
        val eraser = makeStroke(id = 2L, pointCount = 8, colorArgb = Color.White.toArgb(), isEraser = true, targetRegionId = null)

        var doc = ColoringDocumentState("animals_leo")
        doc = ColoringEngine.applyBucketFill(doc, "mane", orange, timestamp = 1L)
        doc = ColoringEngine.applyStroke(doc, stroke1, timestamp = 2L)
        doc = ColoringEngine.applyBucketFill(doc, "body", blue, timestamp = 3L)
        doc = ColoringEngine.applyStroke(doc, eraser, timestamp = 4L)

        val beforeClear = doc
        val cleared = ColoringEngine.clearCanvas(doc, timestamp = 5L)

        assertTrue(cleared.regionColors.isEmpty())
        assertTrue(cleared.strokes.isEmpty())
        assertTrue(cleared.paintOperations.isEmpty())

        val clearCmd = cleared.undoStack.last() as ColoringCommand.ClearCanvasCommand
        assertTrue(
            "Redundant previousStrokes should be omitted when matching previousPaintOperations",
            clearCmd.previousStrokes.isEmpty()
        )
        assertEquals(beforeClear.strokes, clearCmd.restoredStrokes())

        val undone = ColoringEngine.undo(cleared, timestamp = 6L)
        assertEquals(beforeClear.regionColors, undone.regionColors)
        assertEquals(beforeClear.strokes, undone.strokes)
        assertEquals(beforeClear.paintOperations, undone.paintOperations)
        assertEquals(1, undone.redoStack.size)
        assertTrue(undone.redoStack.last() is ColoringCommand.ClearCanvasCommand)
    }

    @Test
    fun clearUndoRedo_clearsAgainAndPreservesExactStateAcrossCycle() {
        val gold = 0xFFFFCA3A.toInt()
        val stroke = makeStroke(id = 10L, pointCount = 20, colorArgb = gold)

        var doc = ColoringDocumentState("animals_leo")
        doc = ColoringEngine.applyBucketFill(doc, "face", gold, timestamp = 1L)
        doc = ColoringEngine.applyStroke(doc, stroke, timestamp = 2L)
        val beforeClear = doc

        val cleared = ColoringEngine.clearCanvas(doc, timestamp = 3L)
        val undone = ColoringEngine.undo(cleared, timestamp = 4L)
        assertEquals(beforeClear.regionColors, undone.regionColors)
        assertEquals(beforeClear.strokes, undone.strokes)
        assertEquals(beforeClear.paintOperations, undone.paintOperations)

        val redone = ColoringEngine.redo(undone, timestamp = 5L)
        assertTrue(redone.regionColors.isEmpty())
        assertTrue(redone.strokes.isEmpty())
        assertTrue(redone.paintOperations.isEmpty())
        assertTrue(redone.undoStack.last() is ColoringCommand.ClearCanvasCommand)

        val undoneAgain = ColoringEngine.undo(redone, timestamp = 6L)
        assertEquals(beforeClear.regionColors, undoneAgain.regionColors)
        assertEquals(beforeClear.strokes, undoneAgain.strokes)
        assertEquals(beforeClear.paintOperations, undoneAgain.paintOperations)
    }

    @Test
    fun multipleClearsWithinCountLimit_retainExactChronologicalUndoRedo() {
        val c1 = 0xFFFF7A2F.toInt()
        val c2 = 0xFF2FA85C.toInt()
        val c3 = 0xFF2563EB.toInt()

        var doc = ColoringDocumentState("animals_leo")
        doc = ColoringEngine.applyBucketFill(doc, "mane", c1, timestamp = 1L)
        val state1 = doc
        doc = ColoringEngine.clearCanvas(doc, timestamp = 2L)

        doc = ColoringEngine.applyBucketFill(doc, "body", c2, timestamp = 3L)
        doc = ColoringEngine.applyStroke(doc, makeStroke(1L, pointCount = 6, colorArgb = c2), timestamp = 4L)
        val state2 = doc
        doc = ColoringEngine.clearCanvas(doc, timestamp = 5L)

        doc = ColoringEngine.applyBucketFill(doc, "face", c3, timestamp = 6L)
        val state3 = doc
        doc = ColoringEngine.clearCanvas(doc, timestamp = 7L)

        assertEquals(
            ColoringEngine.MAX_CLEAR_HISTORY_SNAPSHOTS,
            ColoringEngine.retainedClearSnapshotCount(doc.undoStack, doc.redoStack)
        )

        // Undo Clear 3 -> state3
        val u1 = ColoringEngine.undo(doc, timestamp = 8L)
        assertEquals(state3.regionColors, u1.regionColors)
        assertEquals(state3.strokes, u1.strokes)
        assertEquals(state3.paintOperations, u1.paintOperations)

        // Undo Fill 3 -> empty -> Undo Clear 2 -> state2
        val u2 = ColoringEngine.undo(u1, timestamp = 9L)
        assertTrue(u2.regionColors.isEmpty())
        val u3 = ColoringEngine.undo(u2, timestamp = 10L)
        assertEquals(state2.regionColors, u3.regionColors)
        assertEquals(state2.strokes, u3.strokes)
        assertEquals(state2.paintOperations, u3.paintOperations)

        // Undo Stroke + Fill 2 -> empty -> Undo Clear 1 -> state1
        val u4 = ColoringEngine.undo(u3, timestamp = 11L)
        val u5 = ColoringEngine.undo(u4, timestamp = 12L)
        assertTrue(u5.regionColors.isEmpty())
        val u6 = ColoringEngine.undo(u5, timestamp = 13L)
        assertEquals(state1.regionColors, u6.regionColors)
        assertEquals(state1.strokes, u6.strokes)

        // Redo all the way back to cleared state after Clear 3
        var r = u6
        while (r.canRedo) {
            r = ColoringEngine.redo(r, timestamp = 20L)
        }
        assertTrue(r.regionColors.isEmpty())
        assertTrue(r.strokes.isEmpty())
        assertTrue(r.paintOperations.isEmpty())
    }

    @Test
    fun exceedingClearSnapshotCount_evictsOldestClearPrefixesWithoutCorruptingChronology() {
        val colors = listOf(
            0xFFFF7A2F.toInt(),
            0xFF2FA85C.toInt(),
            0xFF2563EB.toInt(),
            0xFFA78BFA.toInt(),
            0xFFEF476F.toInt()
        )
        val savedStates = mutableListOf<ColoringDocumentState>()
        var doc = ColoringDocumentState("animals_leo")
        var strokeId = 1L

        colors.forEachIndexed { idx, color ->
            doc = ColoringEngine.applyBucketFill(doc, "r$idx", color, timestamp = idx * 10L + 1L)
            doc = ColoringEngine.applyStroke(doc, makeStroke(strokeId++, pointCount = 4, colorArgb = color), timestamp = idx * 10L + 2L)
            savedStates.add(doc)
            doc = ColoringEngine.clearCanvas(doc, timestamp = idx * 10L + 3L)
        }

        assertEquals(
            ColoringEngine.MAX_CLEAR_HISTORY_SNAPSHOTS,
            ColoringEngine.retainedClearSnapshotCount(doc.undoStack, doc.redoStack)
        )

        // The 3 most recent clears (indices 4, 3, 2) must undo cleanly in reverse chronological order
        var current = doc
        for (expectedIdx in listOf(4, 3, 2)) {
            current = ColoringEngine.undo(current, timestamp = 100L)
            assertEquals(savedStates[expectedIdx].regionColors, current.regionColors)
            assertEquals(savedStates[expectedIdx].strokes, current.strokes)
            assertEquals(savedStates[expectedIdx].paintOperations, current.paintOperations)
            // Undo stroke and fill leading to that clear
            current = ColoringEngine.undo(current, timestamp = 101L)
            current = ColoringEngine.undo(current, timestamp = 102L)
            assertTrue(current.regionColors.isEmpty())
            assertTrue(current.strokes.isEmpty())
        }

        // Oldest clears (indices 0 and 1) must have been evicted completely with no dangling commands
        assertFalse(current.canUndo)
        assertTrue(current.undoStack.isEmpty())
    }

    @Test
    fun largeStrokeHistories_stayWithinWeightBudgetWhenMultipleClearsExist() {
        var doc = ColoringDocumentState("animals_leo")
        var nextId = 1L
        val maxPointsPerStroke = 2_500

        // Cycle 1: 12 strokes × 2,500 pts ≈ 30,048 weight
        repeat(12) {
            doc = ColoringEngine.applyStroke(doc, makeStroke(nextId++, pointCount = maxPointsPerStroke))
        }
        doc = ColoringEngine.clearCanvas(doc)
        assertEquals(1, ColoringEngine.retainedClearSnapshotCount(doc.undoStack, doc.redoStack))
        assertTrue(ColoringEngine.retainedClearSnapshotWeight(doc.undoStack, doc.redoStack) <= ColoringEngine.MAX_CLEAR_SNAPSHOT_WEIGHT)

        // Cycle 2: 12 more distinct strokes × 2,500 pts ≈ 30,048 weight (combined > 50,000)
        repeat(12) {
            doc = ColoringEngine.applyStroke(doc, makeStroke(nextId++, pointCount = maxPointsPerStroke))
        }
        val expectedCycle2 = doc
        doc = ColoringEngine.clearCanvas(doc)

        assertEquals(1, ColoringEngine.retainedClearSnapshotCount(doc.undoStack, doc.redoStack))
        assertTrue(
            "Expected combined weight <= ${ColoringEngine.MAX_CLEAR_SNAPSHOT_WEIGHT}",
            ColoringEngine.retainedClearSnapshotWeight(doc.undoStack, doc.redoStack) <= ColoringEngine.MAX_CLEAR_SNAPSHOT_WEIGHT
        )

        val restored = ColoringEngine.undo(doc)
        assertEquals(expectedCycle2.strokes, restored.strokes)
        assertEquals(expectedCycle2.paintOperations, restored.paintOperations)
        assertFalse(restored.undoStack.any { it is ColoringCommand.ClearCanvasCommand })
    }

    @Test
    fun singleOversizedClear_isPreservedForImmediateUndoEvenAfterFollowUpWork() {
        var doc = ColoringDocumentState("animals_leo")
        var nextId = 1L
        // 24 strokes × 2,500 pts ≈ 60,096 weight (> 50,000 budget)
        repeat(24) {
            doc = ColoringEngine.applyStroke(doc, makeStroke(nextId++, pointCount = 2_500))
        }
        val oversizedState = doc
        val cleared = ColoringEngine.clearCanvas(doc)

        assertEquals(1, ColoringEngine.retainedClearSnapshotCount(cleared.undoStack, cleared.redoStack))
        assertTrue(
            ColoringEngine.retainedClearSnapshotWeight(cleared.undoStack, cleared.redoStack) >
                ColoringEngine.MAX_CLEAR_SNAPSHOT_WEIGHT
        )

        // Follow-up paint operation after the oversized clear must NOT drop the single clear snapshot
        val withNewStroke = ColoringEngine.applyStroke(cleared, makeStroke(nextId++, pointCount = 5))
        assertEquals(1, ColoringEngine.retainedClearSnapshotCount(withNewStroke.undoStack, withNewStroke.redoStack))

        val backToCleared = ColoringEngine.undo(withNewStroke)
        val restored = ColoringEngine.undo(backToCleared)
        assertEquals(oversizedState.strokes, restored.strokes)
        assertEquals(oversizedState.paintOperations, restored.paintOperations)
    }

    @Test
    fun redoStackTrimming_evictsFurthestFutureClearsAndRespectsMaxHistorySteps() {
        val heavyStrokes1 = List(12) { idx -> makeStroke(id = 100L + idx, pointCount = 2_500) }
        val heavyStrokes2 = List(12) { idx -> makeStroke(id = 200L + idx, pointCount = 2_500) }
        val heavyClear1 = ColoringCommand.ClearCanvasCommand(
            previousRegionColors = mapOf("mane" to 0xFFFF7A2F.toInt()),
            previousPaintOperations = heavyStrokes1.mapIndexed { i, s -> PaintOperation.Stroke(i + 1L, s) }
        )
        val heavyClear2 = ColoringCommand.ClearCanvasCommand(
            previousRegionColors = mapOf("body" to 0xFF2563EB.toInt()),
            previousPaintOperations = heavyStrokes2.mapIndexed { i, s -> PaintOperation.Stroke(i + 1L, s) }
        )

        // Build a synthetic redoStack with heavyClear1 at front (furthest future) and heavyClear2 near tail (immediate redo)
        val followUpFill = ColoringCommand.FillRegionCommand("face", null, 0xFFFFCA3A.toInt(), opId = 1L)
        val docWithBloatedRedo = ColoringDocumentState(
            illustrationId = "animals_leo",
            undoStack = emptyList(),
            redoStack = listOf(heavyClear1, followUpFill, heavyClear2)
        )

        // Trigger trimHistory via redo of heavyClear2 -> heavyClear2 stays in undoStack, furthest-future heavyClear1 prefix is trimmed
        val afterRedo = ColoringEngine.redo(docWithBloatedRedo)
        assertEquals(1, ColoringEngine.retainedClearSnapshotCount(afterRedo.undoStack, afterRedo.redoStack))
        assertEquals(listOf(heavyClear2), afterRedo.undoStack)
        assertEquals(listOf(followUpFill), afterRedo.redoStack)

        // Verify MAX_HISTORY_STEPS applies to redoStack when bloated beyond 100 entries
        val hugeRedo = List(120) { i ->
            ColoringCommand.FillRegionCommand("r$i", null, 0xFFFFCA3A.toInt(), opId = i + 1L)
        }
        val docWithHugeRedo = ColoringDocumentState(
            illustrationId = "animals_leo",
            undoStack = emptyList(),
            redoStack = hugeRedo
        )
        val afterOneRedo = ColoringEngine.redo(docWithHugeRedo)
        assertEquals(ColoringEngine.MAX_HISTORY_STEPS, afterOneRedo.redoStack.size)
        assertEquals(hugeRedo.last().regionId, (afterOneRedo.undoStack.last() as ColoringCommand.FillRegionCommand).regionId)
    }

    @Test
    fun legacyAndMismatchedClearSnapshots_remainFullyCompatible() {
        val orange = 0xFFFF7A2F.toInt()
        val blue = 0xFF2563EB.toInt()
        val strokeA = makeStroke(id = 1L, pointCount = 4, colorArgb = orange)
        val strokeB = makeStroke(id = 2L, pointCount = 6, colorArgb = blue)

        // 1. Legacy snapshot: previousStrokes populated, previousPaintOperations empty
        val legacyCmd = ColoringCommand.ClearCanvasCommand(
            previousRegionColors = mapOf("mane" to orange),
            previousStrokes = listOf(strokeA)
        )
        val legacyDoc = ColoringDocumentState(
            illustrationId = "animals_leo",
            undoStack = listOf(legacyCmd)
        )
        val restoredLegacy = ColoringEngine.undo(legacyDoc)
        assertEquals(mapOf("mane" to orange), restoredLegacy.regionColors)
        assertEquals(listOf(strokeA), restoredLegacy.strokes)
        assertEquals(2, restoredLegacy.paintOperations.size)
        assertTrue(restoredLegacy.paintOperations.any { it is PaintOperation.Fill && it.regionId == "mane" })
        assertTrue(restoredLegacy.paintOperations.any { it is PaintOperation.Stroke && it.stroke == strokeA })

        // 2. Omitted previousStrokes constructor form derives strokes from previousPaintOperations
        val opsOnlyCmd = ColoringCommand.ClearCanvasCommand(
            previousRegionColors = mapOf("body" to blue),
            previousPaintOperations = listOf(
                PaintOperation.Fill(opId = 1L, regionId = "body", colorArgb = blue),
                PaintOperation.Stroke(opId = 2L, stroke = strokeB)
            )
        )
        assertEquals(listOf(strokeB), opsOnlyCmd.restoredStrokes())

        // 3. Mismatched previousStrokes vs previousPaintOperations preserves previousStrokes losslessly
        val mismatchedState = ColoringDocumentState(
            illustrationId = "animals_leo",
            regionColors = mapOf("mane" to orange),
            strokes = listOf(strokeA, strokeB),
            paintOperations = listOf(
                PaintOperation.Fill(opId = 1L, regionId = "mane", colorArgb = orange),
                PaintOperation.Stroke(opId = 2L, stroke = strokeA)
            )
        )
        val clearedMismatched = ColoringEngine.clearCanvas(mismatchedState)
        val clearCmd = clearedMismatched.undoStack.last() as ColoringCommand.ClearCanvasCommand
        assertEquals(listOf(strokeA, strokeB), clearCmd.previousStrokes)
        val undoneMismatched = ColoringEngine.undo(clearedMismatched)
        assertEquals(listOf(strokeA, strokeB), undoneMismatched.strokes)
    }

    @Test
    fun ordinaryPaintUndoRedo_remainsUnchangedAndRespectsHistoryCap() {
        var doc = ColoringDocumentState("animals_leo")
        val color = 0xFF2FA85C.toInt()
        val white = Color.White.toArgb()

        // Fill -> re-fill with white -> stroke -> undo all
        doc = ColoringEngine.applyBucketFill(doc, "mane", color, timestamp = 1L)
        doc = ColoringEngine.applyBucketFill(doc, "mane", white, timestamp = 2L)
        assertTrue(doc.regionColors.isEmpty())
        val stroke = makeStroke(id = 1L, pointCount = 10, colorArgb = color)
        doc = ColoringEngine.applyStroke(doc, stroke, timestamp = 3L)

        doc = ColoringEngine.undo(doc, timestamp = 4L)
        assertTrue(doc.strokes.isEmpty())
        doc = ColoringEngine.undo(doc, timestamp = 5L)
        assertEquals(color, doc.regionColors["mane"])
        doc = ColoringEngine.undo(doc, timestamp = 6L)
        assertTrue(doc.regionColors.isEmpty())

        // Push more than MAX_HISTORY_STEPS ordinary strokes and confirm cap stays 100
        var capped = ColoringDocumentState("animals_leo")
        repeat(120) { idx ->
            capped = ColoringEngine.applyStroke(capped, makeStroke(id = idx + 1L, pointCount = 2))
        }
        assertEquals(ColoringEngine.MAX_HISTORY_STEPS, capped.undoStack.size)
        assertEquals(100, ColoringEngine.MAX_HISTORY_STEPS)
    }
}
