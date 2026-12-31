package com.pixelpals.app.feature.home

import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Ground coordinates are anchors for the walking actor, never the projected sprite rect. */
internal data class ToyPoint(val x: Float, val y: Float) {
    fun distance(to: ToyPoint): Float = hypot(x - to.x, y - to.y)
    val reachable get() = x in 140f..860f && y in 430f..680f
}

/** Intersect the complete movement segment, including diagonals between samples. */
internal class ToyBarrier(val x: Float, val y: Float, val halfWidth: Float, val halfDepth: Float) {
    fun contains(point: ToyPoint) = abs(point.x - x) <= halfWidth && abs(point.y - y) <= halfDepth

    fun crosses(from: ToyPoint, to: ToyPoint): Boolean {
        var enter = 0f
        var leave = 1f
        val dx = to.x - from.x
        val dy = to.y - from.y
        if (dx == 0f) {
            if (abs(from.x - x) > halfWidth) return false
        } else {
            val a = (x - halfWidth - from.x) / dx
            val b = (x + halfWidth - from.x) / dx
            enter = max(enter, min(a, b))
            leave = min(leave, max(a, b))
        }
        if (dy == 0f) {
            if (abs(from.y - y) > halfDepth) return false
        } else {
            val a = (y - halfDepth - from.y) / dy
            val b = (y + halfDepth - from.y) / dy
            enter = max(enter, min(a, b))
            leave = min(leave, max(a, b))
        }
        return enter <= leave
    }
}

internal data class ToyRoute(
    val steps: List<ToyPoint>,
    val contact: ToyPoint,
    val end: ToyPoint,
    val facesLeft: Boolean,
    val length: Float,
) {
    val stand get() = steps.last()

    companion object {
        /** The muzzle was measured on the standing LOOK frame, at Home's regular camera scale. */
        fun forCorgi(
            toy: BalanceToy,
            item: HomeDecorationEntity,
            placements: List<HomeDecorationEntity>,
            stage: PetStage,
            start: ToyPoint,
            fixture: SignatureSpot,
        ): ToyRoute? {
            if (item !in placements || !HomeGrid.isValid(item.column, item.row) || !start.reachable) return null
            val baby = stage == PetStage.BABY
            val reach = if (baby) 61f else 92f
            val muzzle = if (baby) 83f else 130.5f
            val lastStep = if (baby) 13f else 24f
            val door = reach + toy.radius
            val x = HomeGrid.centerX(item.column)
            val pivot = HomeGrid.centerY(item.row) + BalanceToy.FLOOR
            val blockers = obstacles(item, placements, stage, fixture)
            if (blockers.any { it.contains(start) }) return null
            // Only the final push can enter the toy's footprint.
            val pathBlocks = blockers + ToyBarrier(x, pivot, door + lastStep - 2f, if (baby) 45f else 65f)
            if (pathBlocks.last().contains(start)) return null
            fun option(direction: Float): ToyRoute? {
                val adjacent = item.column - direction.toInt()
                if (adjacent !in 0 until HomeGrid.COLUMNS ||
                    placements.any { it.petId == item.petId && it.row == item.row && it.column == adjacent }) return null
                val contact = ToyPoint(x - direction * door, pivot + muzzle - toy.hitHeight)
                val stand = ToyPoint(contact.x - direction * lastStep, contact.y.coerceIn(430f, 680f))
                if (!stand.reachable) return null
                val end = ToyPoint((contact.x - direction * toy.retreat).coerceIn(140f, 860f), stand.y)
                if (blockers.any { it.crosses(stand, contact) || it.crosses(contact, end) }) return null
                val steps = route(start, stand, pathBlocks) ?: return null
                var at = start
                var distance = 0f
                for (step in steps) {
                    distance += at.distance(step)
                    at = step
                }
                return ToyRoute(steps, contact, end, direction < 0f, distance)
            }
            val left = option(1f)
            val right = option(-1f)
            return if (left != null && (right == null || left.length <= right.length)) left else right
        }

        /** Object supports inflated by the walking footprint. Overlap in different depth planes is intentional. */
        internal fun obstacles(
            item: HomeDecorationEntity, placements: List<HomeDecorationEntity>, stage: PetStage, fixture: SignatureSpot,
        ): List<ToyBarrier> = buildList {
            val body = if (stage == PetStage.BABY) 50f else 79f
            for (p in placements) {
                if (p == item || p.petId != item.petId) continue
                val bed = DecorationCatalog.find(p.decorationId)?.kind == DecorationKind.BED
                add(ToyBarrier(HomeGrid.centerX(p.column), HomeGrid.centerY(p.row) + 52f,
                    body + if (bed) 76f else 58f, if (bed) 54f else 40f))
            }
            add(ToyBarrier(fixture.x, fixture.floor, body + fixture.width * .46f, 49f))
        }

        /** Visibility graph built once per tap. At most four corners per object and two endpoints. */
        private fun route(start: ToyPoint, goal: ToyPoint, blocks: List<ToyBarrier>): List<ToyPoint>? {
            fun free(a: ToyPoint, b: ToyPoint) = blocks.none { it.crosses(a, b) }
            if (free(start, goal)) return listOf(goal)
            val nodes = mutableListOf(start, goal)
            for (barrier in blocks) {
                for (dx in -1..1 step 2) for (dy in -1..1 step 2) {
                    val point = ToyPoint(barrier.x + dx * (barrier.halfWidth + 3f),
                        barrier.y + dy * (barrier.halfDepth + 3f))
                    if (point.reachable && blocks.none { it.contains(point) }) nodes.add(point)
                }
            }
            val previous = IntArray(nodes.size) { -1 }
            val cost = FloatArray(nodes.size) { Float.POSITIVE_INFINITY }
            val visited = BooleanArray(nodes.size)
            cost[0] = 0f
            while (true) {
                var best = -1
                for (i in nodes.indices) if (!visited[i] && cost[i].isFinite() &&
                    (best < 0 || cost[i] < cost[best])) best = i
                if (best < 0) return null
                if (best == 1) break
                visited[best] = true
                for (i in nodes.indices) {
                    if (visited[i]) continue
                    val distance = cost[best] + nodes[best].distance(nodes[i])
                    if (distance < cost[i] && free(nodes[best], nodes[i])) {
                        cost[i] = distance
                        previous[i] = best
                    }
                }
            }
            val reversed = mutableListOf<ToyPoint>()
            var cursor = 1
            while (cursor != 0) {
                reversed.add(nodes[cursor])
                cursor = previous[cursor]
            }
            return reversed.asReversed()
        }
    }
}

