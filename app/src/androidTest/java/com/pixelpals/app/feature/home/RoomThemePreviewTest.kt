package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.feature.store.StorePortraits
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Test

/** Sample the same renderer, fixture and portrait paths as the theme shelf. */
class RoomThemePreviewTest : DisposableRoomTest("roomStudy") {
    @Test fun roomMatrix(): Unit = runBlocking {
        val root = File(context.filesDir, "room-trials").apply { mkdirs() }
        val record = File(root, "visits.tsv")
        record.writeText("pet\tstage\tlook\thour\tpositions\tactor\twall\n")
        val item = requireNotNull(RoomThemes.find("room_conservatory"))
        val wall = requireNotNull(item.open())
        val tile = Bitmap.createBitmap(400, 304, Bitmap.Config.ARGB_8888)
        val frame = Canvas(tile)
        val sheet = Bitmap.createBitmap(1600, 1360, Bitmap.Config.ARGB_8888)
        val page = Canvas(sheet)
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 19f; color = 0xfff9f3dd.toInt() }
        val initial = IntArray(400 * 304)
        val empty = IntArray(initial.size)
        val sample = IntArray(initial.size)
        val balance = wallet.getCoinBalance(null)
        withContext(Dispatchers.Main) {
            val portraits = StorePortraits(context, this)
            val resources = StoreRoomResources(context, this)
            val preview = RoomThemePreview(context)
            preview.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(304, View.MeasureSpec.EXACTLY))
            preview.layout(0, 0, 400, 304)
            for (pet in PetType.entries) {
                val look = requireNotNull(PetLook.forPet(pet))
                val placed = HomeGrid.starters(pet.name.lowercase()).sortedBy { it.row }
                val pieces = placed.map { it to requireNotNull(resources.sprite(pet, it.decorationId)) }
                val fixtures = Home3dArtwork.storeFixtures(context, pet)
                check(fixtures.signature != null && (pet != PetType.GINGER || fixtures.catTree != null))
                sheet.eraseColor(0xff202936.toInt())
                for (stage in PetStage.entries) for (dressed in listOf(false, true)) {
                    val y = 340f * (stage.ordinal * 2 + if (dressed) 1 else 0)
                    val bitmap = requireNotNull(portraits.load(pet, stage, look.takeIf { dressed }))
                    val scene = StoreRoomArt(pet, stage, HomeEnvironment.GARDEN, portrait = bitmap)
                    val label = "$pet · " + (if (stage == PetStage.BABY) "Bebé" else "Adulto") +
                        if (dressed) " · Con look" else " · Original"
                    fun render(theme: RoomWall?, at: Int, visible: Boolean, buffer: IntArray) {
                        preview.bind(if (visible) scene else scene.copy(portrait = null), theme, at, pieces, fixtures)
                        tile.eraseColor(0)
                        preview.draw(frame)
                        tile.getPixels(buffer, 0, 400, 0, 0, 400, 304)
                        check(preview.comparing == (theme == null) && preview.hour == at)
                    }
                    render(null, 9, true, initial)
                    page.drawText(label, 10f, y + 24f, ink)
                    page.drawBitmap(tile, 0f, y + 35f, null)
                    var previous = 0
                    for ((column, time) in listOf(9, 18, 22).withIndex()) {
                        render(wall, time, false, empty)
                        render(wall, time, true, sample)
                        val actor = sample.indices.count { sample[it] != empty[it] }
                        for (piece in placed) {
                            val x = (HomeGrid.centerX(piece.column) * .4f).roundToInt()
                            val cy = (HomeGrid.centerY(piece.row) * .4f).roundToInt()
                            for (r in cy - 24..cy + 24) for (c in x - 24..x + 24) {
                                check(sample[r * 400 + c] == empty[r * 400 + c]) {
                                    "$label $time obscures ${piece.decorationId} at $c, $r"
                                }
                            }
                        }
                        val wallPixels = (0 until 400 * 120).count { sample[it] != initial[it] }
                        check(actor > 200 && wallPixels > 20000) { "$label $time $actor $wallPixels" }
                        val top = java.util.Arrays.hashCode(sample.copyOfRange(0, 400 * 120))
                        check(top != previous)
                        previous = top
                        val x = (1 + column) * 400f
                        page.drawText(listOf("Mañana", "Tarde", "Noche")[column], x + 12f, y + 24f, ink)
                        page.drawBitmap(tile, x, y + 35f, null)
                        record.appendText("$pet\t$stage\t$dressed\t$time\t${placed.size}\t$actor\t$wallPixels\n")
                    }
                    render(null, 9, true, sample)
                    check(sample.contentEquals(initial))
                }
                withContext(Dispatchers.IO) {
                    File(root, "$pet.png").outputStream().use {
                        check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                }
            }
        }
        check(wallet.getCoinBalance(null) == balance && wallet.roomThemes().owned().isEmpty())
        tile.recycle()
        sheet.recycle()
    }
}
