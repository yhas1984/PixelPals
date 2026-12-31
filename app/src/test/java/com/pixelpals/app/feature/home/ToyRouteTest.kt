package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BodyMotion
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class ToyRouteTest {
    private fun piece(id: String, x: Int, y: Int) = HomeDecorationEntity("corgi", id, x, y)
    private val seat = piece("study", 4, 1)
    private val bed = piece("linen_bed", 1, 1)
    private val start = ToyPoint(142f, 561.5f)
    private val layers = listOf(seat, bed)

    private fun route(kind: BalanceToy, age: PetStage, item: HomeDecorationEntity = seat,
                      world: List<HomeDecorationEntity> = layers, from: ToyPoint = start) =
        ToyRoute.forCorgi(kind, item, world, age, from, SignatureSpot.find(world))

    @Test fun diagonalBarrierCatchesObstaclesBetweenSamples() {
        val box = ToyBarrier(500f, 560f, 30f, 22f)
        assertTrue(box.crosses(ToyPoint(150f, 435f), ToyPoint(850f, 675f)))
        assertTrue(box.crosses(ToyPoint(150f, 538f), ToyPoint(850f, 538f)))
        assertFalse(box.crosses(ToyPoint(461f, 440f), ToyPoint(461f, 680f)))
        assertFalse(box.crosses(ToyPoint(551f, 570f), ToyPoint(590f, 610f)))
        assertTrue(box.crosses(ToyPoint(480f, 555f), ToyPoint(480f, 555f)))
    }

    @Test fun walkAroundTheBedInBothAgesAndFinishWithNoJump() {
        for (age in PetStage.entries) for (kind in BalanceToy.entries) {
            val path = requireNotNull(route(kind, age))
            assertTrue(path.steps.size > 1)
            assertFalse(path.facesLeft)
            val barriers = ToyRoute.obstacles(seat, layers, age, SignatureSpot.find(layers))
            assertTrue(barriers.any { it.crosses(start, path.stand) })
            val points = listOf(start) + path.steps + path.contact + path.end
            for ((a,b) in points.zipWithNext()) assertFalse(barriers.any { it.crosses(a,b) })
            for (dt in listOf(.016f, .04f, .097f)) {
                val motion = CompanionMotion()
                motion.finishExcursion(false, start.x, start.y)
                val play = BalancePlay(kind, path, false)
                play.begin(motion)
                var last = start
                var observed = 0
                var n = 0
                while (!play.done && n++ < 2500) {
                    if (!play.contacted) assertEquals(0f, play.spin, 0f)
                    play.advance(dt, motion, 1f)
                    val point = if (play.done) ToyPoint(motion.x, motion.y)
                        else ToyPoint(motion.x + play.dx, motion.y + play.dy)
                    assertFalse(barriers.any { it.crosses(last, point) })
                    if (play.time == 0f) {
                        observed++
                        assertEquals(path.contact.x, point.x, .01f)
                        assertEquals(path.contact.y, point.y, .01f)
                    }
                    if (play.done) assertTrue(last.distance(point) < .05f)
                    last = point
                }
                assertEquals(1, observed)
                assertTrue(play.done)
                assertEquals(path.end, last)
                assertEquals(0f, play.tilt, 0f)
                assertEquals(0f, play.spin, 0f)
            }
        }
    }

    @Test fun chooseReachableSideAndRejectEveryBlockedCell() {
        val target = piece("study", 2, 1)
        val before = listOf(target, bed)
        for (age in PetStage.entries) for (kind in BalanceToy.entries) {
            val alternate = route(kind, age, target, before, ToyPoint(158f, 668f))
            assertTrue(requireNotNull(alternate).facesLeft)
            assertNull(route(kind, age, target, before + piece("oak_shelf", 3, 1), ToyPoint(158f, 668f)))
            for (row in 0..2) for (column in 0..4) {
                val item = piece("study", column, row)
                val full = listOf(item) + (0..4).filter { it != column }.map { piece("prop$it", it, row) }
                assertNull(route(kind, age, item, full, ToyPoint(500f, 650f)))
                val open = listOf(item)
                val from = ToyPoint(if (column <= 2) 800f else 185f, 655f)
                val result = checkNotNull(route(kind, age, item, open, from)) { "$kind $age $row/$column" }
                assertTrue(result.stand.reachable && result.end.reachable)
                assertTrue(result.contact.y < 730f)
            }
        }
    }

    @Test fun trackingStartsAfterRecoilAndMirrorsWithTheRig() {
        for (age in PetStage.entries) for (toy in BalanceToy.entries) {
            val target = piece("study", 2, 1)
            val a = requireNotNull(route(toy, age))
            val b = requireNotNull(route(toy, age, target, listOf(target, bed), ToyPoint(158f, 668f)))
            assertNotEquals(a.facesLeft, b.facesLeft)
            val rig = BodyMotion(PetType.CORGI, age)
            fun follow(path: ToyRoute): List<Float> {
                val play = BalancePlay(toy, path, path.facesLeft)
                val motion = CompanionMotion()
                motion.finishExcursion(false, path.stand.x, path.stand.y)
                play.begin(motion)
                val dips = mutableListOf<Float>()
                for (tick in 0..800) {
                    if (play.time <= .4f || play.done) assertEquals(0f, play.attention, 0f)
                    if (play.contacted) {
                        rig.sample(0, play.time, 80, 65, "followToy", play.attention)
                        assertTrue(rig.nod.isFinite() && rig.dip.isFinite())
                        assertEquals(0f, rig.pawLift, 0f)
                        dips.add(rig.dip)
                    }
                    if (play.done) return dips
                    play.advance(.04f, motion, 1f)
                }
                error("No contact")
            }
            val angles = follow(a)
            assertTrue(angles.max() > 2f)
            assertEquals(angles, follow(b))
        }
    }

    @Test fun visitorStaysInsideTheInspectionAndHasNoResidualSpin() {
        for (toy in BalanceToy.entries) {
            var peak = 0f
            for (tick in 0..264) {
                val phase = toy.visitProgress(tick / 100f)
                assertTrue(phase in 0f..1f)
                val tilt = toy.tilt(phase, 1f)
                val spin = toy.spin(phase, 1f)
                assertEquals(tilt, -toy.tilt(phase, -1f), .00001f)
                assertEquals(spin, -toy.spin(phase, -1f), .00001f)
                if (tick <= 35 || tick >= 234) {
                    assertEquals(0f, spin, 0f)
                    assertEquals(0f, tilt, 0f)
                }
                if (toy == BalanceToy.ACORN) assertEquals(0f, spin, 0f)
                peak = maxOf(peak, abs(tilt))
            }
            assertTrue(peak > 8f)
        }
    }

    @Test fun sidesBlockedPlayInPlaceAndKeepTheSavedCell() {
        val actor = CompanionMotion()
        for (kind in BalanceToy.entries) {
            val visit = BalancePlay(kind, null, false)
            assertFalse(visit.joint)
            var peak = 0f
            while (!visit.done) {
                visit.advance(.04f, actor, 1f)
                peak = maxOf(peak, abs(visit.tilt))
                assertEquals(500f, actor.x, 0f)
                assertEquals(650f, actor.y, 0f)
            }
            assertTrue(peak > 8f)
            assertEquals(0f, visit.tilt, 0f)
        }
    }
}
