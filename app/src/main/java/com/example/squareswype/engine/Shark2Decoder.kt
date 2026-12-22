package com.example.squareswype.engine

import com.example.squareswype.data.ClearFlowLayouts
import com.example.squareswype.data.KeyboardLanguage
import com.example.squareswype.data.ScriptNormalizer
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class TracePoint(val x: Float, val y: Float)

data class SwipeCandidate(
    val word: String,
    val score: Float
)

/**
 * 100% offline SHARK2 multi-channel gesture decoder (Kristensson & Zhai) enhanced with:
 * - Exact start-key & end-key hit precision (eliminates short-word neighbor errors like אז vs אח)
 * - Dynamic Hebrew אותיות קישור (משה וכלב: מ, ש, ה, ו, כ, ל, ב + compound prefixes) synthesis
 *   so every built-in and custom Hebrew word is immediately swipeable with linking prefixes!
 */
class Shark2Decoder(
    private val dictionary: OfflineDictionary
) {
    private data class WordTemplate(
        val entry: DictionaryEntry,
        val startChar: Char,
        val endChar: Char,
        val startPt: TracePoint,
        val endPt: TracePoint,
        val rawPoints: List<TracePoint>,
        val locPoints: Array<TracePoint>,
        val shapePoints: Array<TracePoint>,
        val idealLength: Float
    )

    private val templateCache = mutableMapOf<KeyboardLanguage, List<WordTemplate>>()
    private val templateCountSnapshot = mutableMapOf<KeyboardLanguage, Int>()

    fun invalidate(language: KeyboardLanguage? = null) {
        if (language == null) {
            templateCache.clear()
            templateCountSnapshot.clear()
        } else {
            templateCache.remove(language)
            templateCountSnapshot.remove(language)
        }
    }

    /**
     * Decodes a swipe stroke in normalized [0..1] x [0..1] keyboard coordinates.
     */
    fun decode(
        language: KeyboardLanguage,
        normalizedTrace: List<TracePoint>,
        customKeyCenters: Map<Char, Pair<Float, Float>>? = null,
        maxCandidates: Int = 3
    ): List<SwipeCandidate> {
        if (normalizedTrace.size < 2) return emptyList()

        val traceLen = pathLength(normalizedTrace)
        if (traceLen < 0.04f) return emptyList()

        val keyCenters = customKeyCenters ?: ClearFlowLayouts.normalizedKeyCenters(language)
        val templates = getOrBuildTemplates(language, customKeyCenters, keyCenters)
        if (templates.isEmpty()) return emptyList()

        val userLoc = resample(normalizedTrace, SAMPLE_COUNT)
        val userShape = normalizeShape(userLoc)
        val uStart = userLoc.first()
        val uEnd = userLoc.last()

        val nearestStartChar = findNearestKey(uStart, keyCenters)
        val nearestEndChar = findNearestKey(uEnd, keyCenters)

        val maxAnchorDist = when (language) {
            KeyboardLanguage.HEBREW -> 0.34f
            KeyboardLanguage.ARABIC, KeyboardLanguage.RUSSIAN -> 0.29f
            KeyboardLanguage.ENGLISH,
            KeyboardLanguage.GERMAN,
            KeyboardLanguage.FRENCH,
            KeyboardLanguage.SPANISH -> 0.31f
        }

        val scored = ArrayList<SwipeCandidate>(96)
        val directWordsSeen = HashSet<String>(128)

        // 1. Score direct dictionary templates
        for (tmpl in templates) {
            val startDist = dist(uStart, tmpl.startPt)
            if (startDist > maxAnchorDist) continue
            val endDist = dist(uEnd, tmpl.endPt)
            if (endDist > maxAnchorDist) continue

            val lenRatio = traceLen / max(tmpl.idealLength, 0.06f)
            if (lenRatio < 0.35f || lenRatio > 2.85f) continue

            val cost = scoreCandidate(
                userLoc = userLoc,
                userShape = userShape,
                tmplLoc = tmpl.locPoints,
                tmplShape = tmpl.shapePoints,
                startDist = startDist,
                endDist = endDist,
                startChar = tmpl.startChar,
                endChar = tmpl.endChar,
                nearestStartChar = nearestStartChar,
                nearestEndChar = nearestEndChar,
                keyLen = tmpl.entry.swipeKeys.length,
                logFreq = tmpl.entry.logFreq
            )
            scored.add(SwipeCandidate(tmpl.entry.displayWord, cost))
            directWordsSeen.add(tmpl.entry.displayWord)
        }

        // 2. Dynamic Hebrew אותיות קישור (משה וכלב) clitic synthesis
        // Enables swiping מ/ש/ה/ו/כ/ל/ב + compound prefixes onto ANY dictionary or custom Hebrew word!
        if (language == KeyboardLanguage.HEBREW) {
            scoreHebrewCliticCandidates(
                templates = templates,
                keyCenters = keyCenters,
                userLoc = userLoc,
                userShape = userShape,
                uStart = uStart,
                uEnd = uEnd,
                traceLen = traceLen,
                nearestStartChar = nearestStartChar,
                nearestEndChar = nearestEndChar,
                maxAnchorDist = maxAnchorDist,
                directWordsSeen = directWordsSeen,
                outScored = scored
            )
        }

        // 3. Relaxed fallback if finger landed outside normal anchor radius
        if (scored.isEmpty()) {
            for (tmpl in templates) {
                val startDist = dist(uStart, tmpl.startPt)
                val endDist = dist(uEnd, tmpl.endPt)
                if (startDist > 0.48f || endDist > 0.48f) continue
                val cost = scoreCandidate(
                    userLoc = userLoc,
                    userShape = userShape,
                    tmplLoc = tmpl.locPoints,
                    tmplShape = tmpl.shapePoints,
                    startDist = startDist,
                    endDist = endDist,
                    startChar = tmpl.startChar,
                    endChar = tmpl.endChar,
                    nearestStartChar = nearestStartChar,
                    nearestEndChar = nearestEndChar,
                    keyLen = tmpl.entry.swipeKeys.length,
                    logFreq = tmpl.entry.logFreq
                )
                scored.add(SwipeCandidate(tmpl.entry.displayWord, cost))
            }
        }

        scored.sortBy { it.score }
        val unique = ArrayList<SwipeCandidate>(maxCandidates)
        val seen = HashSet<String>(maxCandidates * 2)
        for (cand in scored) {
            if (seen.add(cand.word)) {
                unique.add(cand)
                if (unique.size >= maxCandidates) break
            }
        }
        return unique
    }

    private fun scoreCandidate(
        userLoc: Array<TracePoint>,
        userShape: Array<TracePoint>,
        tmplLoc: Array<TracePoint>,
        tmplShape: Array<TracePoint>,
        startDist: Float,
        endDist: Float,
        startChar: Char,
        endChar: Char,
        nearestStartChar: Char?,
        nearestEndChar: Char?,
        keyLen: Int,
        logFreq: Float
    ): Float {
        val locError = averagePointDistance(userLoc, tmplLoc)
        val shapeError = averagePointDistance(userShape, tmplShape)
        val anchorError = (startDist + endDist) * 0.5f

        // Short 2-3 letter swipes rely heavily on exact start/end key hits (e.g., א->ז = אז, not אח)
        val exactStartHit = startChar == nearestStartChar
        val exactEndHit = endChar == nearestEndChar
        val endpointBonus = when {
            keyLen == 2 && exactStartHit && exactEndHit -> -0.105f
            keyLen == 3 && exactStartHit && exactEndHit -> -0.075f
            exactStartHit && exactEndHit -> -0.050f
            exactStartHit || exactEndHit -> -0.020f
            else -> 0.025f
        }

        val freqWeight = if (keyLen <= 2) 0.0085f else 0.0110f
        val anchorWeight = if (keyLen <= 2) 0.30f else 0.22f
        val shapeWeight = if (keyLen <= 2) 0.16f else 0.22f
        val locWeight = 1f - anchorWeight - shapeWeight

        return locWeight * locError +
            shapeWeight * shapeError +
            anchorWeight * anchorError +
            endpointBonus -
            freqWeight * logFreq
    }

    /**
     * Dynamically scores Hebrew linking prefixes (אותיות משה וכלב: מ, ש, ה, ו, כ, ל, ב and
     * common 2-letter combinations like וה, וב, ול, ומ, וש, שה, שב, של, שמ, כש, בה, לה, מה)
     * prepended to any high-probability root word ending near uEnd.
     */
    private fun scoreHebrewCliticCandidates(
        templates: List<WordTemplate>,
        keyCenters: Map<Char, Pair<Float, Float>>,
        userLoc: Array<TracePoint>,
        userShape: Array<TracePoint>,
        uStart: TracePoint,
        uEnd: TracePoint,
        traceLen: Float,
        nearestStartChar: Char?,
        nearestEndChar: Char?,
        maxAnchorDist: Float,
        directWordsSeen: Set<String>,
        outScored: MutableList<SwipeCandidate>
    ) {
        // Find candidate linking prefixes whose first character is near uStart
        val activePrefixes = ArrayList<Pair<String, List<TracePoint>>>(12)
        for (prefix in HEBREW_SINGLE_CLITICS) {
            val xy = keyCenters[prefix[0]] ?: continue
            val pt = TracePoint(xy.first, xy.second)
            if (dist(uStart, pt) <= 0.24f) {
                activePrefixes.add(prefix to listOf(pt))
            }
        }
        // Only test 2-letter compound prefixes if the trace starts on prefix[0] AND passes near prefix[1] early on
        for (prefix in HEBREW_COMPOUND_CLITICS) {
            val xy0 = keyCenters[prefix[0]] ?: continue
            val xy1 = keyCenters[prefix[1]] ?: continue
            val pt0 = TracePoint(xy0.first, xy0.second)
            if (dist(uStart, pt0) > 0.22f) continue
            val pt1 = TracePoint(xy1.first, xy1.second)
            if (minDistInPrefixSlice(userLoc, pt1, maxIndex = 16) <= 0.20f) {
                activePrefixes.add(prefix to listOf(pt0, pt1))
            }
        }
        if (activePrefixes.isEmpty()) return

        // Pre-filter root templates strictly by end-point proximity (cuts 5,600+ words to ~150-250!)
        val endMatchingRoots = ArrayList<WordTemplate>(256)
        for (tmpl in templates) {
            if (tmpl.entry.displayWord.length > 10) continue
            if (dist(uEnd, tmpl.endPt) <= maxAnchorDist) {
                endMatchingRoots.add(tmpl)
            }
        }
        if (endMatchingRoots.isEmpty()) return

        for ((prefix, prefixPts) in activePrefixes) {
            val pStartPt = prefixPts.first()
            val startDist = dist(uStart, pStartPt)
            val prefixPenalty = if (prefix.length == 1) 0.024f else 0.042f

            for (root in endMatchingRoots) {
                val combinedWord = prefix + root.entry.displayWord
                if (combinedWord in directWordsSeen) continue

                // Avoid nonsensical double-prefix stacking like הה... or וו...
                val firstRootChar = root.entry.displayWord[0]
                if (prefix.last() == firstRootChar && (prefix.last() == 'ה' || prefix.last() == 'ו')) continue
                if (combinedWord.length > 13) continue

                // Ensure trace passes near the root's first letter somewhere in the first 70% of stroke
                val rootStartNear = minDistInPrefixSlice(userLoc, root.startPt, maxIndex = 24)
                if (rootStartNear > 0.28f) continue

                val combinedPts = ArrayList<TracePoint>(prefixPts.size + root.rawPoints.size)
                for (p in prefixPts) {
                    if (combinedPts.isEmpty() || combinedPts.last() != p) combinedPts.add(p)
                }
                for (p in root.rawPoints) {
                    if (combinedPts.isEmpty() || combinedPts.last() != p) combinedPts.add(p)
                }
                if (combinedPts.size < 2) continue

                val idealLen = pathLength(combinedPts)
                val lenRatio = traceLen / max(idealLen, 0.06f)
                if (lenRatio < 0.40f || lenRatio > 2.50f) continue

                val loc = resample(combinedPts, SAMPLE_COUNT)
                val shp = normalizeShape(loc)
                val endDist = dist(uEnd, root.endPt)

                val cost = scoreCandidate(
                    userLoc = userLoc,
                    userShape = userShape,
                    tmplLoc = loc,
                    tmplShape = shp,
                    startDist = startDist,
                    endDist = endDist,
                    startChar = prefix[0],
                    endChar = root.endChar,
                    nearestStartChar = nearestStartChar,
                    nearestEndChar = nearestEndChar,
                    keyLen = prefix.length + root.entry.swipeKeys.length,
                    logFreq = root.entry.logFreq
                ) + prefixPenalty

                outScored.add(SwipeCandidate(combinedWord, cost))
            }
        }
    }

    private fun minDistInPrefixSlice(trace: Array<TracePoint>, target: TracePoint, maxIndex: Int): Float {
        var best = Float.MAX_VALUE
        val limit = min(maxIndex, trace.size - 1)
        for (i in 1..limit) {
            val d = dist(trace[i], target)
            if (d < best) best = d
        }
        return best
    }

    private fun findNearestKey(pt: TracePoint, keyCenters: Map<Char, Pair<Float, Float>>): Char? {
        var bestChar: Char? = null
        var bestDist = Float.MAX_VALUE
        for ((ch, xy) in keyCenters) {
            val d = hypot(pt.x - xy.first, pt.y - xy.second)
            if (d < bestDist) {
                bestDist = d
                bestChar = ch
            }
        }
        return bestChar
    }

    private fun getOrBuildTemplates(
        language: KeyboardLanguage,
        customKeyCenters: Map<Char, Pair<Float, Float>>?,
        resolvedCenters: Map<Char, Pair<Float, Float>>
    ): List<WordTemplate> {
        val entries = dictionary.getEntries(language)
        if (customKeyCenters == null) {
            val cached = templateCache[language]
            if (cached != null && templateCountSnapshot[language] == entries.size) {
                return cached
            }
        }
        val built = ArrayList<WordTemplate>(entries.size)
        for (entry in entries) {
            val rawPts = ArrayList<TracePoint>(entry.swipeKeys.length)
            var allFound = true
            for (ch in entry.swipeKeys) {
                val xy = resolvedCenters[ch]
                if (xy == null) {
                    allFound = false
                    break
                }
                val pt = TracePoint(xy.first, xy.second)
                if (rawPts.isEmpty() || rawPts.last() != pt) {
                    rawPts.add(pt)
                }
            }
            if (!allFound || rawPts.size < 2) continue
            val loc = resample(rawPts, SAMPLE_COUNT)
            val shp = normalizeShape(loc)
            built.add(
                WordTemplate(
                    entry = entry,
                    startChar = entry.swipeKeys.first(),
                    endChar = entry.swipeKeys.last(),
                    startPt = rawPts.first(),
                    endPt = rawPts.last(),
                    rawPoints = rawPts,
                    locPoints = loc,
                    shapePoints = shp,
                    idealLength = pathLength(rawPts)
                )
            )
        }
        if (customKeyCenters == null) {
            templateCache[language] = built
            templateCountSnapshot[language] = entries.size
        }
        return built
    }

    companion object {
        const val SAMPLE_COUNT = 32

        // Hebrew linking/prepositional prefix letters: אותיות משה וכלב
        val HEBREW_SINGLE_CLITICS = listOf("ו", "ה", "ב", "ל", "מ", "ש", "כ")
        val HEBREW_COMPOUND_CLITICS = listOf(
            "וה", "וב", "ול", "ומ", "וש", "וכ",
            "שה", "שב", "של", "שמ", "כש",
            "מה", "בה", "לה"
        )

        fun pathLength(pts: List<TracePoint>): Float {
            var total = 0f
            for (i in 1 until pts.size) {
                total += dist(pts[i - 1], pts[i])
            }
            return total
        }

        fun resample(pts: List<TracePoint>, n: Int): Array<TracePoint> {
            if (pts.size == 1) return Array(n) { pts[0] }
            val cumDist = FloatArray(pts.size)
            for (i in 1 until pts.size) {
                cumDist[i] = cumDist[i - 1] + dist(pts[i - 1], pts[i])
            }
            val total = cumDist.last()
            if (total < 1e-6f) return Array(n) { pts[0] }

            val step = total / (n - 1)
            val out = Array(n) { pts[0] }
            var segIdx = 0
            for (k in 0 until n) {
                val target = k * step
                while (segIdx < pts.size - 2 && cumDist[segIdx + 1] < target) {
                    segIdx++
                }
                val segLen = cumDist[segIdx + 1] - cumDist[segIdx]
                val t = if (segLen < 1e-6f) 0f else ((target - cumDist[segIdx]) / segLen).coerceIn(0f, 1f)
                val p0 = pts[segIdx]
                val p1 = pts[segIdx + 1]
                out[k] = TracePoint(
                    x = p0.x + t * (p1.x - p0.x),
                    y = p0.y + t * (p1.y - p0.y)
                )
            }
            return out
        }

        fun normalizeShape(pts: Array<TracePoint>): Array<TracePoint> {
            var sumX = 0f
            var sumY = 0f
            var minX = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            for (p in pts) {
                sumX += p.x
                sumY += p.y
                minX = min(minX, p.x)
                maxX = max(maxX, p.x)
                minY = min(minY, p.y)
                maxY = max(maxY, p.y)
            }
            val cx = sumX / pts.size
            val cy = sumY / pts.size
            val span = max(max(maxX - minX, maxY - minY), 1e-5f)
            val invSpan = 1f / span
            return Array(pts.size) { i ->
                TracePoint((pts[i].x - cx) * invSpan, (pts[i].y - cy) * invSpan)
            }
        }

        private fun averagePointDistance(a: Array<TracePoint>, b: Array<TracePoint>): Float {
            var sum = 0f
            for (i in a.indices) {
                sum += dist(a[i], b[i])
            }
            return sum / a.size
        }

        private fun dist(a: TracePoint, b: TracePoint): Float {
            return hypot(a.x - b.x, a.y - b.y)
        }
    }
}
