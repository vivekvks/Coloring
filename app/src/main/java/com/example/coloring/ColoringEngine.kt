package com.example.coloring

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.util.IdentityHashMap

enum class ColoringTool {
    BRUSH,
    BUCKET,
    ERASER
}

enum class BrushSizePreset(
    val shortLabel: String,
    val normalizedRadius: Float,
    val previewDotDp: Int
) {
    SMALL("S", 0.013f, 10),
    MEDIUM("M", 0.026f, 16),
    LARGE("L", 0.044f, 22)
}

@Immutable
data class NormalizedPoint(
    val x: Float,
    val y: Float
)

data class BrushStroke(
    val id: Long,
    val points: List<NormalizedPoint>,
    val colorArgb: Int,
    val normalizedRadius: Float,
    val isEraser: Boolean,
    val targetRegionId: String? = null
)

sealed interface PaintOperation {
    val opId: Long

    data class Fill(
        override val opId: Long,
        val regionId: String,
        val colorArgb: Int
    ) : PaintOperation

    data class Stroke(
        override val opId: Long,
        val stroke: BrushStroke
    ) : PaintOperation
}

/**
 * Lightweight command pattern for deterministic undo/redo without storing bitmap copies.
 */
sealed interface ColoringCommand {
    data class FillRegionCommand(
        val regionId: String,
        val previousColorArgb: Int?,
        val newColorArgb: Int?,
        val opId: Long = 0L
    ) : ColoringCommand

    data class AddStrokeCommand(
        val stroke: BrushStroke,
        val opId: Long = 0L
    ) : ColoringCommand

    data class ClearCanvasCommand(
        val previousRegionColors: Map<String, Int>,
        val previousStrokes: List<BrushStroke> = emptyList(),
        val previousPaintOperations: List<PaintOperation> = emptyList()
    ) : ColoringCommand {
        /**
         * Returns strokes to restore on undo. Derives them from [previousPaintOperations]
         * when [previousStrokes] was omitted to avoid retaining a duplicate list wrapper.
         */
        fun restoredStrokes(): List<BrushStroke> {
            if (previousStrokes.isNotEmpty() || previousPaintOperations.isEmpty()) {
                return previousStrokes
            }
            return previousPaintOperations.mapNotNull { (it as? PaintOperation.Stroke)?.stroke }
        }
    }
}

data class ColoringDocumentState(
    val illustrationId: String,
    val regionColors: Map<String, Int> = emptyMap(),
    val strokes: List<BrushStroke> = emptyList(),
    val paintOperations: List<PaintOperation> = emptyList(),
    val undoStack: List<ColoringCommand> = emptyList(),
    val redoStack: List<ColoringCommand> = emptyList(),
    val lastEditedTimestamp: Long = 0L
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun effectivePaintOperations(): List<PaintOperation> {
        if (paintOperations.isNotEmpty() || (regionColors.isEmpty() && strokes.isEmpty())) {
            return paintOperations
        }
        var nextId = 1L
        val ops = ArrayList<PaintOperation>(regionColors.size + strokes.size)
        for ((regionId, colorArgb) in regionColors) {
            ops.add(PaintOperation.Fill(opId = nextId++, regionId = regionId, colorArgb = colorArgb))
        }
        for (stroke in strokes) {
            ops.add(PaintOperation.Stroke(opId = nextId++, stroke = stroke))
        }
        return ops
    }

    fun hasModifierAfterLastFill(regionId: String): Boolean {
        val ops = effectivePaintOperations()
        val lastFillIdx = ops.indexOfLast { it is PaintOperation.Fill && it.regionId == regionId }
        val startIdx = if (lastFillIdx >= 0) lastFillIdx + 1 else 0
        for (i in startIdx until ops.size) {
            val op = ops[i]
            if (op is PaintOperation.Stroke) {
                val target = op.stroke.targetRegionId
                if (op.stroke.isEraser || target == null || target == regionId) {
                    return true
                }
            }
        }
        return false
    }

    fun filledRegionIds(): Set<String> = regionColors.keys

    fun coloredRegionIds(
        illustration: ColoringIllustration,
        brushCoveredRegionIds: Set<String> = emptySet()
    ): Set<String> {
        val validIds = illustration.fillableRegions.map { it.id }.toSet()
        val whiteArgb = Color.White.toArgb()
        val completed = mutableSetOf<String>()
        for ((id, colorArgb) in regionColors) {
            if (id in validIds && colorArgb != whiteArgb) {
                completed.add(id)
            }
        }
        for (id in brushCoveredRegionIds) {
            if (id in validIds) {
                completed.add(id)
            }
        }
        return completed
    }

    fun filledRegionCount(
        illustration: ColoringIllustration,
        brushCoveredRegionIds: Set<String> = emptySet()
    ): Int = coloredRegionIds(illustration, brushCoveredRegionIds).size

    fun isCompleted(
        illustration: ColoringIllustration,
        brushCoveredRegionIds: Set<String> = emptySet()
    ): Boolean {
        val fillable = illustration.fillableRegions
        if (fillable.isEmpty()) return false
        return filledRegionCount(illustration, brushCoveredRegionIds) >= fillable.size
    }
}

object ColoringPalette {
    val colors: List<Pair<String, Color>> = listOf(
        "Sunny Gold" to Color(0xFFFFCA3A),
        "Leo Orange" to Color(0xFFFF7A2F),
        "Warm Honey" to Color(0xFFFFA55C),
        "Cream Puff" to Color(0xFFFFE4A0),
        "Berry Pink" to Color(0xFFFF5C8A),
        "Blush Coral" to Color(0xFFFF8FAB),
        "Ruby Red" to Color(0xFFEF476F),
        "Leaf Green" to Color(0xFF2FA85C),
        "Mint Meadow" to Color(0xFF4ADE80),
        "Sky Lagoon" to Color(0xFF38BDF8),
        "Ocean Blue" to Color(0xFF2563EB),
        "Lavender" to Color(0xFFA78BFA),
        "Grape Berry" to Color(0xFF8B5CF6),
        "Cinnamon" to Color(0xFFB45309),
        "Cocoa Brown" to Color(0xFF78350F),
        "Soft Gray" to Color(0xFF94A3B8)
    )
}

object ColoringEngine {

    const val MAX_HISTORY_STEPS = 100

    /**
     * Maximum number of ClearCanvasCommand snapshots retained across undo + redo history.
     * Keeps recent clears undoable while preventing repeated clear cycles from pinning old drawings.
     */
    const val MAX_CLEAR_HISTORY_SNAPSHOTS = 3

    /**
     * Weighted retention budget across ClearCanvasCommand snapshots in undo + redo history.
     * Weight counts region fills (1 each), unique BrushStroke overhead (4 each), and unique
     * NormalizedPoint instances (1 each) via object identity.
     * 50,000 units ≈ 20 max-length 2,500-point strokes (~1.6–2.0 MB on 64-bit ART), generous for
     * multi-clear kids' sessions while bounding worst-case retention. The single most recent
     * ClearCanvasCommand is always preserved so immediate undo after clear never fails.
     */
    const val MAX_CLEAR_SNAPSHOT_WEIGHT = 50_000
    internal const val STROKE_BASE_WEIGHT = 4

    private fun nextOpId(ops: List<PaintOperation>): Long {
        return (ops.maxOfOrNull { it.opId } ?: 0L) + 1L
    }

    private fun paintOpsMatchStrokes(
        ops: List<PaintOperation>,
        strokes: List<BrushStroke>
    ): Boolean {
        var strokeIdx = 0
        for (op in ops) {
            if (op is PaintOperation.Stroke) {
                if (strokeIdx >= strokes.size || op.stroke !== strokes[strokeIdx]) {
                    return false
                }
                strokeIdx++
            }
        }
        return strokeIdx == strokes.size
    }

    internal fun retainedClearSnapshotCount(
        undoStack: List<ColoringCommand>,
        redoStack: List<ColoringCommand>
    ): Int {
        var count = 0
        for (cmd in undoStack) if (cmd is ColoringCommand.ClearCanvasCommand) count++
        for (cmd in redoStack) if (cmd is ColoringCommand.ClearCanvasCommand) count++
        return count
    }

    internal fun retainedClearSnapshotWeight(
        undoStack: List<ColoringCommand>,
        redoStack: List<ColoringCommand>
    ): Int {
        val seenStrokes = IdentityHashMap<BrushStroke, Boolean>()
        var weight = 0
        for (cmd in undoStack) {
            if (cmd is ColoringCommand.ClearCanvasCommand) {
                weight += clearSnapshotWeight(cmd, seenStrokes)
            }
        }
        for (cmd in redoStack) {
            if (cmd is ColoringCommand.ClearCanvasCommand) {
                weight += clearSnapshotWeight(cmd, seenStrokes)
            }
        }
        return weight
    }

    private fun clearSnapshotWeight(
        command: ColoringCommand.ClearCanvasCommand,
        seenStrokes: IdentityHashMap<BrushStroke, Boolean>
    ): Int {
        var weight = command.previousRegionColors.size
        for (op in command.previousPaintOperations) {
            when (op) {
                is PaintOperation.Fill -> weight += 1
                is PaintOperation.Stroke -> {
                    if (seenStrokes.put(op.stroke, true) == null) {
                        weight += STROKE_BASE_WEIGHT + op.stroke.points.size
                    }
                }
            }
        }
        for (stroke in command.previousStrokes) {
            if (seenStrokes.put(stroke, true) == null) {
                weight += STROKE_BASE_WEIGHT + stroke.points.size
            }
        }
        return weight
    }

    /**
     * Trims undo and redo stacks purely by removing oldest prefixes (front of undoStack,
     * furthest-future front of redoStack) and copying into fresh lists so no subList retains
     * evicted arrays. Preserves chronological validity and always keeps the single most recent
     * ClearCanvasCommand available.
     */
    private fun trimHistory(
        undoStack: List<ColoringCommand>,
        redoStack: List<ColoringCommand>
    ): Pair<List<ColoringCommand>, List<ColoringCommand>> {
        var trimmedUndo = if (undoStack.size > MAX_HISTORY_STEPS) {
            ArrayList(undoStack.subList(undoStack.size - MAX_HISTORY_STEPS, undoStack.size))
        } else {
            undoStack
        }
        var trimmedRedo = if (redoStack.size > MAX_HISTORY_STEPS) {
            ArrayList(redoStack.subList(redoStack.size - MAX_HISTORY_STEPS, redoStack.size))
        } else {
            redoStack
        }

        while (
            retainedClearSnapshotCount(trimmedUndo, trimmedRedo) > MAX_CLEAR_HISTORY_SNAPSHOTS ||
            retainedClearSnapshotWeight(trimmedUndo, trimmedRedo) > MAX_CLEAR_SNAPSHOT_WEIGHT
        ) {
            val totalClears = retainedClearSnapshotCount(trimmedUndo, trimmedRedo)
            if (totalClears <= 1) break

            val undoClearCount = trimmedUndo.count { it is ColoringCommand.ClearCanvasCommand }
            val oldestUndoClearIdx = trimmedUndo.indexOfFirst { it is ColoringCommand.ClearCanvasCommand }
            if (oldestUndoClearIdx >= 0 && undoClearCount > 1) {
                trimmedUndo = ArrayList(trimmedUndo.subList(oldestUndoClearIdx + 1, trimmedUndo.size))
                continue
            }

            val furthestRedoClearIdx = trimmedRedo.indexOfFirst { it is ColoringCommand.ClearCanvasCommand }
            if (furthestRedoClearIdx >= 0) {
                trimmedRedo = ArrayList(trimmedRedo.subList(furthestRedoClearIdx + 1, trimmedRedo.size))
                continue
            }

            if (oldestUndoClearIdx >= 0) {
                trimmedUndo = ArrayList(trimmedUndo.subList(oldestUndoClearIdx + 1, trimmedUndo.size))
                continue
            }
            break
        }
        return trimmedUndo to trimmedRedo
    }

    fun applyBucketFill(
        state: ColoringDocumentState,
        regionId: String,
        colorArgb: Int,
        timestamp: Long = System.currentTimeMillis()
    ): ColoringDocumentState {
        val whiteArgb = Color.White.toArgb()
        val targetValue: Int? = if (colorArgb == whiteArgb) null else colorArgb
        val previousValue = state.regionColors[regionId]
        val hasInterveningStroke = state.hasModifierAfterLastFill(regionId)
        if (previousValue == targetValue && !hasInterveningStroke) return state

        val updatedColors = state.regionColors.toMutableMap()
        if (targetValue == null) {
            updatedColors.remove(regionId)
        } else {
            updatedColors[regionId] = targetValue
        }

        val baseOps = state.effectivePaintOperations()
        val opId = nextOpId(baseOps)
        val fillOp = PaintOperation.Fill(
            opId = opId,
            regionId = regionId,
            colorArgb = targetValue ?: whiteArgb
        )
        val command = ColoringCommand.FillRegionCommand(
            regionId = regionId,
            previousColorArgb = previousValue,
            newColorArgb = targetValue,
            opId = opId
        )
        val (nextUndo, nextRedo) = trimHistory(state.undoStack + command, emptyList())
        return state.copy(
            regionColors = updatedColors,
            paintOperations = baseOps + fillOp,
            undoStack = nextUndo,
            redoStack = nextRedo,
            lastEditedTimestamp = timestamp
        )
    }

    fun applyStroke(
        state: ColoringDocumentState,
        stroke: BrushStroke,
        timestamp: Long = System.currentTimeMillis()
    ): ColoringDocumentState {
        if (stroke.points.isEmpty()) return state
        val baseOps = state.effectivePaintOperations()
        val opId = nextOpId(baseOps)
        val strokeOp = PaintOperation.Stroke(opId = opId, stroke = stroke)
        val command = ColoringCommand.AddStrokeCommand(stroke = stroke, opId = opId)
        val (nextUndo, nextRedo) = trimHistory(state.undoStack + command, emptyList())
        return state.copy(
            strokes = state.strokes + stroke,
            paintOperations = baseOps + strokeOp,
            undoStack = nextUndo,
            redoStack = nextRedo,
            lastEditedTimestamp = timestamp
        )
    }

    fun clearCanvas(
        state: ColoringDocumentState,
        timestamp: Long = System.currentTimeMillis()
    ): ColoringDocumentState {
        val baseOps = state.effectivePaintOperations()
        if (state.regionColors.isEmpty() && state.strokes.isEmpty() && baseOps.isEmpty()) return state
        val redundantStrokes = paintOpsMatchStrokes(baseOps, state.strokes)
        val command = ColoringCommand.ClearCanvasCommand(
            previousRegionColors = state.regionColors,
            previousStrokes = if (redundantStrokes) emptyList() else state.strokes,
            previousPaintOperations = baseOps
        )
        val (nextUndo, nextRedo) = trimHistory(state.undoStack + command, emptyList())
        return state.copy(
            regionColors = emptyMap(),
            strokes = emptyList(),
            paintOperations = emptyList(),
            undoStack = nextUndo,
            redoStack = nextRedo,
            lastEditedTimestamp = timestamp
        )
    }

    fun undo(
        state: ColoringDocumentState,
        timestamp: Long = System.currentTimeMillis()
    ): ColoringDocumentState {
        val last = state.undoStack.lastOrNull() ?: return state
        val remainingUndo = state.undoStack.dropLast(1)
        val baseOps = state.effectivePaintOperations()

        return when (last) {
            is ColoringCommand.FillRegionCommand -> {
                val updatedColors = state.regionColors.toMutableMap()
                if (last.previousColorArgb == null) {
                    updatedColors.remove(last.regionId)
                } else {
                    updatedColors[last.regionId] = last.previousColorArgb
                }
                val updatedOps = if (last.opId > 0L) {
                    baseOps.filterNot { it.opId == last.opId }
                } else {
                    val idx = baseOps.indexOfLast { it is PaintOperation.Fill && it.regionId == last.regionId }
                    if (idx >= 0) baseOps.toMutableList().apply { removeAt(idx) } else baseOps
                }
                val (nextUndo, nextRedo) = trimHistory(remainingUndo, state.redoStack + last)
                state.copy(
                    regionColors = updatedColors,
                    paintOperations = updatedOps,
                    undoStack = nextUndo,
                    redoStack = nextRedo,
                    lastEditedTimestamp = timestamp
                )
            }
            is ColoringCommand.AddStrokeCommand -> {
                val updatedOps = if (last.opId > 0L) {
                    baseOps.filterNot { it.opId == last.opId }
                } else {
                    baseOps.filterNot { it is PaintOperation.Stroke && it.stroke.id == last.stroke.id }
                }
                val (nextUndo, nextRedo) = trimHistory(remainingUndo, state.redoStack + last)
                state.copy(
                    strokes = state.strokes.filterNot { it.id == last.stroke.id },
                    paintOperations = updatedOps,
                    undoStack = nextUndo,
                    redoStack = nextRedo,
                    lastEditedTimestamp = timestamp
                )
            }
            is ColoringCommand.ClearCanvasCommand -> {
                val restoredStrokes = last.restoredStrokes()
                val restoredOps = if (last.previousPaintOperations.isNotEmpty() ||
                    (last.previousRegionColors.isEmpty() && restoredStrokes.isEmpty())
                ) {
                    last.previousPaintOperations
                } else {
                    ColoringDocumentState(
                        illustrationId = state.illustrationId,
                        regionColors = last.previousRegionColors,
                        strokes = restoredStrokes
                    ).effectivePaintOperations()
                }
                val (nextUndo, nextRedo) = trimHistory(remainingUndo, state.redoStack + last)
                state.copy(
                    regionColors = last.previousRegionColors,
                    strokes = restoredStrokes,
                    paintOperations = restoredOps,
                    undoStack = nextUndo,
                    redoStack = nextRedo,
                    lastEditedTimestamp = timestamp
                )
            }
        }
    }

    fun redo(
        state: ColoringDocumentState,
        timestamp: Long = System.currentTimeMillis()
    ): ColoringDocumentState {
        val next = state.redoStack.lastOrNull() ?: return state
        val remainingRedo = state.redoStack.dropLast(1)
        val baseOps = state.effectivePaintOperations()
        val whiteArgb = Color.White.toArgb()

        return when (next) {
            is ColoringCommand.FillRegionCommand -> {
                val updatedColors = state.regionColors.toMutableMap()
                if (next.newColorArgb == null) {
                    updatedColors.remove(next.regionId)
                } else {
                    updatedColors[next.regionId] = next.newColorArgb
                }
                val opId = if (next.opId > 0L) next.opId else nextOpId(baseOps)
                val fillOp = PaintOperation.Fill(
                    opId = opId,
                    regionId = next.regionId,
                    colorArgb = next.newColorArgb ?: whiteArgb
                )
                val (nextUndo, nextRedo) = trimHistory(state.undoStack + next.copy(opId = opId), remainingRedo)
                state.copy(
                    regionColors = updatedColors,
                    paintOperations = baseOps + fillOp,
                    undoStack = nextUndo,
                    redoStack = nextRedo,
                    lastEditedTimestamp = timestamp
                )
            }
            is ColoringCommand.AddStrokeCommand -> {
                val opId = if (next.opId > 0L) next.opId else nextOpId(baseOps)
                val strokeOp = PaintOperation.Stroke(opId = opId, stroke = next.stroke)
                val (nextUndo, nextRedo) = trimHistory(state.undoStack + next.copy(opId = opId), remainingRedo)
                state.copy(
                    strokes = state.strokes + next.stroke,
                    paintOperations = baseOps + strokeOp,
                    undoStack = nextUndo,
                    redoStack = nextRedo,
                    lastEditedTimestamp = timestamp
                )
            }
            is ColoringCommand.ClearCanvasCommand -> {
                val (nextUndo, nextRedo) = trimHistory(state.undoStack + next, remainingRedo)
                state.copy(
                    regionColors = emptyMap(),
                    strokes = emptyList(),
                    paintOperations = emptyList(),
                    undoStack = nextUndo,
                    redoStack = nextRedo,
                    lastEditedTimestamp = timestamp
                )
            }
        }
    }

    data class RestoredDocumentResult(
        val document: ColoringDocumentState,
        val nextStrokeId: Long,
        val hasWorkOnDisk: Boolean
    )

    /**
     * Pure restoration helper shared by [ColoringStudioViewModel] and JVM tests.
     * - Filters out unknown region IDs and white-cleared entries from [regionColors].
     * - Infers missing [BrushStroke.targetRegionId] for legacy non-eraser strokes via [mask].
     * - Preserves chronological [paintOperations], falling back to fills-then-strokes for legacy saves.
     * - Recovers any valid fill or stroke omitted from a partially corrupted [paintOperations] list
     *   without reordering existing operations.
     */
    fun restoreDocument(
        illustration: ColoringIllustration,
        mask: RegionMask,
        regionColors: Map<String, Int>,
        strokes: List<BrushStroke>,
        paintOperations: List<PaintOperation>,
        lastEditedTimestamp: Long
    ): RestoredDocumentResult {
        val validRegionIds = illustration.fillableRegions.map { it.id }.toSet()
        val whiteArgb = Color.White.toArgb()

        val cleanRegions = regionColors.filter { (id, color) ->
            id in validRegionIds && color != whiteArgb
        }
        val cleanStrokes = strokes
            .filter { it.points.isNotEmpty() }
            .map { stroke ->
                if (!stroke.isEraser && stroke.targetRegionId == null) {
                    val anchor = stroke.points.firstOrNull { p ->
                        mask.lookupRegionId(p.x, p.y) != null
                    }
                    val inferred = anchor?.let { mask.lookupRegionId(it.x, it.y) }
                    if (inferred != null) stroke.copy(targetRegionId = inferred) else stroke
                } else {
                    stroke
                }
            }
        val cleanStrokesById = cleanStrokes.associateBy { it.id }

        val cleanOps = if (paintOperations.isNotEmpty()) {
            val mapped = paintOperations.mapNotNull { op ->
                when (op) {
                    is PaintOperation.Fill -> if (op.regionId in validRegionIds) op else null
                    is PaintOperation.Stroke -> cleanStrokesById[op.stroke.id]?.let { clean ->
                        op.copy(stroke = clean)
                    }
                }
            }
            val filledIdsInOps = HashSet<String>(mapped.size)
            val strokeIdsInOps = HashSet<Long>(mapped.size)
            var nextId = (mapped.maxOfOrNull { it.opId } ?: 0L) + 1L
            for (op in mapped) {
                when (op) {
                    is PaintOperation.Fill -> filledIdsInOps.add(op.regionId)
                    is PaintOperation.Stroke -> strokeIdsInOps.add(op.stroke.id)
                }
            }
            val recoveredPrefix = ArrayList<PaintOperation>()
            for ((regionId, colorArgb) in cleanRegions) {
                if (regionId !in filledIdsInOps) {
                    recoveredPrefix.add(
                        PaintOperation.Fill(
                            opId = nextId++,
                            regionId = regionId,
                            colorArgb = colorArgb
                        )
                    )
                }
            }
            val recoveredSuffix = ArrayList<PaintOperation>()
            for (stroke in cleanStrokes) {
                if (stroke.id !in strokeIdsInOps) {
                    recoveredSuffix.add(
                        PaintOperation.Stroke(
                            opId = nextId++,
                            stroke = stroke
                        )
                    )
                }
            }
            if (recoveredPrefix.isEmpty() && recoveredSuffix.isEmpty()) {
                mapped
            } else {
                recoveredPrefix + mapped + recoveredSuffix
            }
        } else {
            ColoringDocumentState(
                illustrationId = illustration.id,
                regionColors = cleanRegions,
                strokes = cleanStrokes
            ).effectivePaintOperations()
        }

        val maxSavedId = cleanStrokes.maxOfOrNull { it.id } ?: 0L
        val document = ColoringDocumentState(
            illustrationId = illustration.id,
            regionColors = cleanRegions,
            strokes = cleanStrokes,
            paintOperations = cleanOps,
            lastEditedTimestamp = lastEditedTimestamp
        )
        val hasWork = document.regionColors.isNotEmpty() ||
            document.strokes.isNotEmpty() ||
            document.paintOperations.isNotEmpty()
        return RestoredDocumentResult(
            document = document,
            nextStrokeId = (maxSavedId + 1L).coerceAtLeast(1L),
            hasWorkOnDisk = hasWork
        )
    }
}
