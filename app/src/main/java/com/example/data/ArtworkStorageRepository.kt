package com.example.data

import android.content.Context
import android.os.Build
import android.util.JsonReader
import android.util.JsonToken
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Immutable
import com.example.coloring.BrushStroke
import com.example.coloring.NormalizedPoint
import com.example.coloring.PaintOperation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.EOFException
import java.io.File
import java.io.Reader
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

sealed interface ArtworkSyncEvent {
    val illustrationId: String
    val sequence: Long

    data class Saved(
        override val illustrationId: String,
        override val sequence: Long,
        val summary: ArtworkProgressSummary
    ) : ArtworkSyncEvent

    data class Deleted(
        override val illustrationId: String,
        override val sequence: Long
    ) : ArtworkSyncEvent
}

object ArtworkSyncBus {
    private val lock = Any()
    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    private val _latestSummary = MutableStateFlow<ArtworkProgressSummary?>(null)
    val latestSummary: StateFlow<ArtworkProgressSummary?> = _latestSummary.asStateFlow()

    private val _latestSummaries = MutableStateFlow<Map<String, ArtworkProgressSummary>>(emptyMap())
    val latestSummaries: StateFlow<Map<String, ArtworkProgressSummary>> = _latestSummaries.asStateFlow()

    private val _events = MutableSharedFlow<ArtworkSyncEvent>(
        replay = 0,
        extraBufferCapacity = 128,
        onBufferOverflow = BufferOverflow.SUSPEND
    )
    val events: SharedFlow<ArtworkSyncEvent> = _events.asSharedFlow()

    private val lastTimestampById = HashMap<String, Long>()
    private var lastEventSequence: Long = 0L

    fun notifySaved(summary: ArtworkProgressSummary): Boolean {
        val event: ArtworkSyncEvent.Saved = synchronized(lock) {
            val prevTs = lastTimestampById[summary.illustrationId]
            if (prevTs != null && summary.lastEditedTimestamp < prevTs) {
                return false
            }
            val nextSeq = ++lastEventSequence
            lastTimestampById[summary.illustrationId] = summary.lastEditedTimestamp
            val updatedMap = HashMap(_latestSummaries.value)
            updatedMap[summary.illustrationId] = summary
            _latestSummaries.value = updatedMap
            _latestSummary.value = summary
            _revision.value = nextSeq
            ArtworkSyncEvent.Saved(
                illustrationId = summary.illustrationId,
                sequence = nextSeq,
                summary = summary
            )
        }
        _events.tryEmit(event)
        return true
    }

    fun notifyDeleted(illustrationId: String) {
        val event: ArtworkSyncEvent.Deleted = synchronized(lock) {
            val nextSeq = ++lastEventSequence
            lastTimestampById.remove(illustrationId)
            if (_latestSummaries.value.containsKey(illustrationId)) {
                val updatedMap = HashMap(_latestSummaries.value)
                updatedMap.remove(illustrationId)
                _latestSummaries.value = updatedMap
            }
            if (_latestSummary.value?.illustrationId == illustrationId) {
                _latestSummary.value = null
            }
            _revision.value = nextSeq
            ArtworkSyncEvent.Deleted(
                illustrationId = illustrationId,
                sequence = nextSeq
            )
        }
        _events.tryEmit(event)
    }

    /**
     * Atomically returns the current sync revision alongside a snapshot of all live summaries.
     */
    fun snapshot(): Pair<Long, Map<String, ArtworkProgressSummary>> = synchronized(lock) {
        _revision.value to _latestSummaries.value
    }
}

data class SavedArtwork(
    val illustrationId: String,
    val regionColors: Map<String, Int>,
    val strokes: List<BrushStroke>,
    val filledRegionIds: Set<String>,
    val isCompleted: Boolean,
    val lastEditedTimestamp: Long,
    val paintOperations: List<PaintOperation> = emptyList()
)

@Immutable
data class ArtworkProgressSummary(
    val illustrationId: String,
    val filledCount: Int,
    val strokeCount: Int,
    val isCompleted: Boolean,
    val lastEditedTimestamp: Long
) {
    val hasWork: Boolean
        get() = filledCount > 0 || strokeCount > 0
}

class ArtworkStorageRepository internal constructor(
    private val artworkDir: File,
    private val ioDispatcher: CoroutineDispatcher,
    private val writeInterceptor: ((targetFile: File, tempFile: File, serialized: String) -> Boolean)?,
    private val readInterceptor: ((illustrationId: String, file: File) -> Unit)?
) {
    constructor(context: Context) : this(
        artworkDir = File(context.applicationContext.filesDir, ARTWORKS_DIR_NAME),
        ioDispatcher = Dispatchers.IO,
        writeInterceptor = null,
        readInterceptor = null
    )

    internal var summaryParseCount: Int = 0
        private set

    internal var summaryStreamParseCount: Int = 0
        private set

    internal var summaryFallbackParseCount: Int = 0
        private set

    private data class FileStamp(
        val lastModifiedMillis: Long,
        val length: Long,
        val modifiedNanos: Int? = null,
        val fileKey: Any? = null
    )

    private data class CachedSummary(
        val stamp: FileStamp,
        val summary: ArtworkProgressSummary
    )

    suspend fun saveArtwork(artwork: SavedArtwork): Boolean =
        withContext(NonCancellable + ioDispatcher) {
            val serialized = runCatching { toJson(artwork).toString() }.getOrNull()
                ?: return@withContext false
            val targetFile = fileForIllustration(artwork.illustrationId)
            val fileKey = targetFile.absolutePath
            val fileLock = fileLockFor(fileKey)
            val summary = ArtworkProgressSummary(
                illustrationId = artwork.illustrationId,
                filledCount = artwork.filledRegionIds.size,
                strokeCount = artwork.strokes.size,
                isCompleted = artwork.isCompleted,
                lastEditedTimestamp = artwork.lastEditedTimestamp
            )

            synchronized(fileLock) {
                val tempFile = File(
                    artworkDir,
                    "${sanitizeId(artwork.illustrationId)}.${tempFileSeq.incrementAndGet()}.tmp"
                )
                val wrote = runCatching {
                    if (!artworkDir.exists() && !artworkDir.mkdirs()) {
                        return@runCatching false
                    }
                    val interceptor = writeInterceptor
                    if (interceptor != null) {
                        interceptor(targetFile, tempFile, serialized)
                    } else {
                        tempFile.writeText(serialized, Charsets.UTF_8)
                        if (!tempFile.renameTo(targetFile)) {
                            // Some Android filesystems reject renameTo over an existing target;
                            // remove temp file cleanly after fallback write.
                            targetFile.writeText(serialized, Charsets.UTF_8)
                        }
                        true
                    }
                }.getOrDefault(false)
                runCatching { if (tempFile.exists()) tempFile.delete() }

                if (wrote) {
                    val stamp = readFileStamp(targetFile)
                    if (stamp != null) {
                        summaryCache[fileKey] = CachedSummary(
                            stamp = stamp,
                            summary = summary
                        )
                    } else {
                        summaryCache.remove(fileKey)
                    }
                    ArtworkSyncBus.notifySaved(summary)
                }
                wrote
            }
        }

    suspend fun loadArtwork(illustrationId: String): SavedArtwork? = withContext(ioDispatcher) {
        val file = fileForIllustration(illustrationId)
        val fileKey = file.absolutePath
        synchronized(fileLockFor(fileKey)) {
            readInterceptor?.invoke(illustrationId, file)
            runCatching {
                val stamp = readFileStamp(file)
                if (stamp == null) {
                    summaryCache.remove(fileKey)
                    return@runCatching null
                }
                val raw = file.readText(Charsets.UTF_8)
                if (raw.isBlank()) return@runCatching null
                val parsed = fromJson(JSONObject(raw))
                summaryCache[fileKey] = CachedSummary(
                    stamp = stamp,
                    summary = ArtworkProgressSummary(
                        illustrationId = parsed.illustrationId,
                        filledCount = parsed.filledRegionIds.size,
                        strokeCount = parsed.strokes.size,
                        isCompleted = parsed.isCompleted,
                        lastEditedTimestamp = parsed.lastEditedTimestamp
                    )
                )
                parsed
            }.getOrNull()
        }
    }

    suspend fun loadProgressSummary(illustrationId: String): ArtworkProgressSummary? =
        withContext(ioDispatcher) {
            val file = fileForIllustration(illustrationId)
            val fileKey = file.absolutePath
            synchronized(fileLockFor(fileKey)) {
                readInterceptor?.invoke(illustrationId, file)
                runCatching {
                    val stamp = readFileStamp(file)
                    if (stamp == null) {
                        summaryCache.remove(fileKey)
                        return@runCatching null
                    }
                    val cached = summaryCache[fileKey]
                    if (cached != null && cached.stamp == stamp) {
                        return@runCatching cached.summary
                    }
                    val summary = try {
                        file.bufferedReader(Charsets.UTF_8).use { reader ->
                            parseProgressSummaryStreaming(reader)
                        }?.also {
                            summaryParseCount++
                            summaryStreamParseCount++
                        } ?: return@runCatching null
                    } catch (_: Exception) {
                        val raw = file.readText(Charsets.UTF_8)
                        if (raw.isBlank()) return@runCatching null
                        summaryParseCount++
                        summaryFallbackParseCount++
                        val parsed = fromJson(JSONObject(raw))
                        ArtworkProgressSummary(
                            illustrationId = parsed.illustrationId,
                            filledCount = parsed.filledRegionIds.size,
                            strokeCount = parsed.strokes.size,
                            isCompleted = parsed.isCompleted,
                            lastEditedTimestamp = parsed.lastEditedTimestamp
                        )
                    }
                    summaryCache[fileKey] = CachedSummary(
                        stamp = stamp,
                        summary = summary
                    )
                    summary
                }.getOrNull()
            }
        }

    suspend fun deleteArtwork(illustrationId: String): Boolean =
        withContext(NonCancellable + ioDispatcher) {
            val file = fileForIllustration(illustrationId)
            val fileKey = file.absolutePath
            synchronized(fileLockFor(fileKey)) {
                val deleted = runCatching {
                    !file.exists() || file.delete()
                }.getOrDefault(false)
                if (deleted) {
                    summaryCache.remove(fileKey)
                    ArtworkSyncBus.notifyDeleted(illustrationId)
                }
                deleted
            }
        }

    private fun fileForIllustration(illustrationId: String): File {
        return File(artworkDir, "${sanitizeId(illustrationId)}.json")
    }

    private fun sanitizeId(id: String): String {
        return id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
    }

    companion object {
        private const val ARTWORKS_DIR_NAME = "artworks"
        private const val WHITE_ARGB = -1
        private val fileLocks = ConcurrentHashMap<String, Any>()
        private val summaryCache = ConcurrentHashMap<String, CachedSummary>()
        private val tempFileSeq = AtomicLong(0L)

        private fun fileLockFor(absolutePath: String): Any =
            fileLocks.getOrPut(absolutePath) { Any() }

        private class StreamFallbackException(message: String) : RuntimeException(message)

        @RequiresApi(Build.VERSION_CODES.O)
        private object Api26FileStampHelper {
            fun read(file: File): FileStamp? = try {
                val attrs = Files.readAttributes(file.toPath(), BasicFileAttributes::class.java)
                val lastModTime = attrs.lastModifiedTime()
                FileStamp(
                    lastModifiedMillis = lastModTime.toMillis(),
                    length = attrs.size(),
                    modifiedNanos = lastModTime.toInstant().nano,
                    fileKey = attrs.fileKey()
                )
            } catch (_: NoSuchFileException) {
                null
            } catch (_: Exception) {
                if (!file.exists()) {
                    null
                } else {
                    FileStamp(
                        lastModifiedMillis = file.lastModified(),
                        length = file.length()
                    )
                }
            }
        }

        private fun readFileStamp(file: File): FileStamp? {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Api26FileStampHelper.read(file)
            } else {
                if (!file.exists()) {
                    null
                } else {
                    FileStamp(
                        lastModifiedMillis = file.lastModified(),
                        length = file.length()
                    )
                }
            }
        }

        /**
         * Streaming summary extractor that reads only the summary fields from saved artwork JSON
         * and skips nested stroke point payloads (after finding the first finite point) and
         * `paintOperations`. Throws [StreamFallbackException] or IO/syntax exceptions for
         * non-standard or malformed content so callers fall back to full [fromJson] parsing.
         * Returns `null` for an empty/whitespace-only document.
         */
        internal fun parseProgressSummaryStreaming(input: Reader): ArtworkProgressSummary? {
            JsonReader(input).use { reader ->
                val firstToken = try {
                    reader.peek()
                } catch (_: EOFException) {
                    return null
                }
                if (firstToken == JsonToken.END_DOCUMENT) {
                    return null
                }
                if (firstToken != JsonToken.BEGIN_OBJECT) {
                    throw StreamFallbackException("Top-level token is not an object")
                }

                var illustrationId: String? = null
                var isCompleted = false
                var lastEditedTimestamp = 0L
                var hasFilledRegionIds = false
                val filledRegionIds = HashSet<String>()
                val fallbackRegionIds = HashSet<String>()
                var strokeCount = 0

                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "illustrationId" -> {
                            when (reader.peek()) {
                                JsonToken.STRING -> illustrationId = reader.nextString()
                                JsonToken.NULL -> {
                                    reader.nextNull()
                                    illustrationId = null
                                }
                                else -> throw StreamFallbackException("Non-string illustrationId")
                            }
                        }
                        "isCompleted" -> {
                            when (reader.peek()) {
                                JsonToken.BOOLEAN -> isCompleted = reader.nextBoolean()
                                JsonToken.NULL -> {
                                    reader.nextNull()
                                    isCompleted = false
                                }
                                else -> throw StreamFallbackException("Non-boolean isCompleted")
                            }
                        }
                        "lastEditedTimestamp" -> {
                            when (reader.peek()) {
                                JsonToken.NUMBER -> {
                                    val rawNum = reader.nextString()
                                    val parsedLong = rawNum.toLongOrNull()
                                        ?: throw StreamFallbackException("Non-integral lastEditedTimestamp")
                                    lastEditedTimestamp = parsedLong.coerceAtLeast(0L)
                                }
                                JsonToken.NULL -> {
                                    reader.nextNull()
                                    lastEditedTimestamp = 0L
                                }
                                else -> throw StreamFallbackException("Non-numeric lastEditedTimestamp")
                            }
                        }
                        "filledRegionIds" -> {
                            when (reader.peek()) {
                                JsonToken.BEGIN_ARRAY -> {
                                    hasFilledRegionIds = true
                                    filledRegionIds.clear()
                                    fallbackRegionIds.clear()
                                    reader.beginArray()
                                    while (reader.hasNext()) {
                                        when (reader.peek()) {
                                            JsonToken.STRING -> {
                                                val id = reader.nextString()
                                                if (id.isNotBlank()) filledRegionIds.add(id)
                                            }
                                            JsonToken.NULL -> throw StreamFallbackException("Null filledRegionId")
                                            else -> throw StreamFallbackException("Non-string filledRegionId")
                                        }
                                    }
                                    reader.endArray()
                                }
                                JsonToken.NULL -> reader.nextNull()
                                else -> throw StreamFallbackException("Non-array filledRegionIds")
                            }
                        }
                        "regionColors" -> {
                            if (hasFilledRegionIds || reader.peek() != JsonToken.BEGIN_OBJECT) {
                                reader.skipValue()
                            } else {
                                reader.beginObject()
                                while (reader.hasNext()) {
                                    val key = reader.nextName()
                                    if (reader.peek() == JsonToken.NUMBER) {
                                        val rawNum = reader.nextString()
                                        val colorVal = rawNum.toIntOrNull()
                                            ?: rawNum.toLongOrNull()?.toInt()
                                            ?: rawNum.toDoubleOrNull()?.toInt()
                                            ?: throw StreamFallbackException("Unparseable regionColors number")
                                        if (colorVal != WHITE_ARGB) {
                                            fallbackRegionIds.add(key)
                                        } else {
                                            fallbackRegionIds.remove(key)
                                        }
                                    } else {
                                        reader.skipValue()
                                    }
                                }
                                reader.endObject()
                            }
                        }
                        "strokes" -> {
                            when (reader.peek()) {
                                JsonToken.BEGIN_ARRAY -> {
                                    reader.beginArray()
                                    while (reader.hasNext()) {
                                        if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                                            if (streamStrokeHasValidPoint(reader)) {
                                                strokeCount++
                                            }
                                        } else {
                                            reader.skipValue()
                                        }
                                    }
                                    reader.endArray()
                                }
                                JsonToken.NULL -> reader.nextNull()
                                else -> reader.skipValue()
                            }
                        }
                        "paintOperations" -> reader.skipValue()
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()

                if (reader.peek() != JsonToken.END_DOCUMENT) {
                    throw StreamFallbackException("Trailing tokens after root object")
                }

                val finalId = illustrationId?.takeIf { it.isNotBlank() }
                    ?: throw StreamFallbackException("Missing illustrationId")

                val filledCount = if (hasFilledRegionIds) {
                    filledRegionIds.size
                } else {
                    fallbackRegionIds.size
                }

                return ArtworkProgressSummary(
                    illustrationId = finalId,
                    filledCount = filledCount,
                    strokeCount = strokeCount,
                    isCompleted = isCompleted,
                    lastEditedTimestamp = lastEditedTimestamp
                )
            }
        }

        private fun streamStrokeHasValidPoint(reader: JsonReader): Boolean {
            var hasValidPoint = false
            reader.beginObject()
            while (reader.hasNext()) {
                if (reader.nextName() == "points" && reader.peek() == JsonToken.BEGIN_ARRAY) {
                    reader.beginArray()
                    while (reader.hasNext()) {
                        if (hasValidPoint || reader.peek() != JsonToken.BEGIN_OBJECT) {
                            reader.skipValue()
                        } else if (streamPointIsFinite(reader)) {
                            hasValidPoint = true
                        }
                    }
                    reader.endArray()
                } else {
                    reader.skipValue()
                }
            }
            reader.endObject()
            return hasValidPoint
        }

        private fun streamPointIsFinite(reader: JsonReader): Boolean {
            var x = Float.NaN
            var y = Float.NaN
            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "x" -> {
                        when (reader.peek()) {
                            JsonToken.NUMBER -> {
                                x = reader.nextString().toDoubleOrNull()?.toFloat() ?: Float.NaN
                            }
                            JsonToken.NULL -> reader.nextNull()
                            JsonToken.STRING -> throw StreamFallbackException("String point coordinate")
                            else -> reader.skipValue()
                        }
                    }
                    "y" -> {
                        when (reader.peek()) {
                            JsonToken.NUMBER -> {
                                y = reader.nextString().toDoubleOrNull()?.toFloat() ?: Float.NaN
                            }
                            JsonToken.NULL -> reader.nextNull()
                            JsonToken.STRING -> throw StreamFallbackException("String point coordinate")
                            else -> reader.skipValue()
                        }
                    }
                    else -> reader.skipValue()
                }
            }
            reader.endObject()
            return x.isFinite() && y.isFinite()
        }

        fun toJson(artwork: SavedArtwork): JSONObject {
            val regionObj = JSONObject()
            artwork.regionColors.forEach { (id, color) ->
                regionObj.put(id, color)
            }

            val filledArr = JSONArray()
            artwork.filledRegionIds.sorted().forEach { filledArr.put(it) }

            val strokesArr = JSONArray()
            artwork.strokes.forEach { stroke ->
                val validPoints = stroke.points.filter { it.x.isFinite() && it.y.isFinite() }
                if (validPoints.isEmpty()) return@forEach
                val safeRadius = if (stroke.normalizedRadius.isFinite()) {
                    stroke.normalizedRadius.coerceIn(0.001f, 0.25f)
                } else {
                    0.026f
                }
                val ptsArr = JSONArray()
                validPoints.forEach { pt ->
                    ptsArr.put(
                        JSONObject().apply {
                            put("x", pt.x.coerceIn(0f, 1f).toDouble())
                            put("y", pt.y.coerceIn(0f, 1f).toDouble())
                        }
                    )
                }
                strokesArr.put(
                    JSONObject().apply {
                        put("id", stroke.id)
                        put("color", stroke.colorArgb)
                        put("radius", safeRadius.toDouble())
                        put("eraser", stroke.isEraser)
                        if (!stroke.targetRegionId.isNullOrBlank()) {
                            put("regionId", stroke.targetRegionId)
                        }
                        put("points", ptsArr)
                    }
                )
            }

            val opsArr = JSONArray()
            if (artwork.paintOperations.isNotEmpty()) {
                val serializedStrokeIds = HashSet<Long>(artwork.strokes.size)
                artwork.strokes.forEach { stroke ->
                    if (stroke.points.any { it.x.isFinite() && it.y.isFinite() }) {
                        serializedStrokeIds.add(stroke.id)
                    }
                }
                artwork.paintOperations.forEach { op ->
                    when (op) {
                        is PaintOperation.Fill -> {
                            opsArr.put(
                                JSONObject().apply {
                                    put("type", "fill")
                                    put("opId", op.opId)
                                    put("regionId", op.regionId)
                                    put("color", op.colorArgb)
                                }
                            )
                        }
                        is PaintOperation.Stroke -> {
                            if (op.stroke.id in serializedStrokeIds) {
                                opsArr.put(
                                    JSONObject().apply {
                                        put("type", "stroke")
                                        put("opId", op.opId)
                                        put("strokeId", op.stroke.id)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            return JSONObject().apply {
                put("version", 1)
                put("illustrationId", artwork.illustrationId)
                put("regionColors", regionObj)
                put("filledRegionIds", filledArr)
                put("strokes", strokesArr)
                if (opsArr.length() > 0) {
                    put("paintOperations", opsArr)
                }
                put("isCompleted", artwork.isCompleted)
                put("lastEditedTimestamp", artwork.lastEditedTimestamp)
            }
        }

        fun fromJson(json: JSONObject): SavedArtwork {
            val illustrationId = json.optString("illustrationId").takeIf { it.isNotBlank() }
                ?: throw IllegalArgumentException("Missing illustrationId")

            val regionColors = mutableMapOf<String, Int>()
            val regionObj = json.optJSONObject("regionColors")
            if (regionObj != null) {
                val keys = regionObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val rawVal = regionObj.opt(key)
                    if (rawVal is Number) {
                        regionColors[key] = rawVal.toInt()
                    }
                }
            }

            val filledRegionIds = mutableSetOf<String>()
            val filledArr = json.optJSONArray("filledRegionIds")
            if (filledArr != null) {
                for (i in 0 until filledArr.length()) {
                    val regionId = filledArr.optString(i)
                    if (regionId.isNotBlank()) {
                        filledRegionIds.add(regionId)
                    }
                }
            } else {
                for ((regionId, colorArgb) in regionColors) {
                    if (colorArgb != WHITE_ARGB) {
                        filledRegionIds.add(regionId)
                    }
                }
            }

            val strokes = mutableListOf<BrushStroke>()
            val strokesArr = json.optJSONArray("strokes")
            if (strokesArr != null) {
                for (i in 0 until strokesArr.length()) {
                    val sObj = strokesArr.optJSONObject(i) ?: continue
                    val ptsArr = sObj.optJSONArray("points") ?: continue
                    val points = ArrayList<NormalizedPoint>(ptsArr.length())
                    for (j in 0 until ptsArr.length()) {
                        val pt = ptsArr.optJSONObject(j) ?: continue
                        val x = pt.optDouble("x", Double.NaN).toFloat()
                        val y = pt.optDouble("y", Double.NaN).toFloat()
                        if (x.isFinite() && y.isFinite()) {
                            points.add(
                                NormalizedPoint(
                                    x = x.coerceIn(0f, 1f),
                                    y = y.coerceIn(0f, 1f)
                                )
                            )
                        }
                    }
                    if (points.isEmpty()) continue
                    val rawRadius = sObj.optDouble("radius", 0.026).toFloat()
                    val safeRadius = if (rawRadius.isFinite() && rawRadius > 0f) {
                        rawRadius.coerceIn(0.001f, 0.25f)
                    } else {
                        0.026f
                    }
                    val strokeId = sObj.optLong("id", (i + 1).toLong())
                    val colorArgb = sObj.optInt("color", 0)
                    val targetRegionId = sObj.optString("regionId").takeIf { it.isNotBlank() }
                    strokes.add(
                        BrushStroke(
                            id = strokeId,
                            points = points,
                            colorArgb = colorArgb,
                            normalizedRadius = safeRadius,
                            isEraser = sObj.optBoolean("eraser", false),
                            targetRegionId = targetRegionId
                        )
                    )
                }
            }

            val paintOperations = mutableListOf<PaintOperation>()
            val opsArr = json.optJSONArray("paintOperations")
            if (opsArr != null) {
                val strokesById = HashMap<Long, BrushStroke>(strokes.size)
                for (stroke in strokes) {
                    strokesById[stroke.id] = stroke
                }
                for (i in 0 until opsArr.length()) {
                    val opObj = opsArr.optJSONObject(i) ?: continue
                    val opId = opObj.optLong("opId", (i + 1).toLong())
                    when (opObj.optString("type")) {
                        "fill" -> {
                            val regionId = opObj.optString("regionId")
                            val rawColor = opObj.opt("color")
                            if (regionId.isNotBlank() && rawColor is Number) {
                                paintOperations.add(
                                    PaintOperation.Fill(
                                        opId = opId,
                                        regionId = regionId,
                                        colorArgb = rawColor.toInt()
                                    )
                                )
                            }
                        }
                        "stroke" -> {
                            val strokeId = opObj.optLong("strokeId", Long.MIN_VALUE)
                            val matchingStroke = strokesById[strokeId]
                            if (matchingStroke != null) {
                                paintOperations.add(
                                    PaintOperation.Stroke(
                                        opId = opId,
                                        stroke = matchingStroke
                                    )
                                )
                            }
                        }
                    }
                }
            }

            return SavedArtwork(
                illustrationId = illustrationId,
                regionColors = regionColors,
                strokes = strokes,
                filledRegionIds = filledRegionIds,
                isCompleted = json.optBoolean("isCompleted", false),
                lastEditedTimestamp = json.optLong("lastEditedTimestamp", 0L).coerceAtLeast(0L),
                paintOperations = paintOperations
            )
        }
    }
}
