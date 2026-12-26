package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.CoquetteArt
import com.pixelpals.app.core.visuals.GingerCoquette
import com.pixelpals.app.core.visuals.LumiAstral
import com.pixelpals.app.database.HomeDecorationEntity
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Test

class HomeArtworkMemoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun motionBanksSharePreviewsAndStayWithinBudget() {
        for (stage in PetStage.entries) {
            val ginger = requireNotNull(GingerCoquette.load(context.assets, stage))
            val lumi = requireNotNull(LumiAstral.load(context.assets, stage))
            check(ginger.motion.size == 24 && lumi.motion.size == 43)
            check(ginger.motion.distinct().size == if (stage == PetStage.BABY) 21 else 24)
            check(lumi.motion.distinct().size == 40)
            check((ginger.motion + lumi.motion).all { it.width == 192 && it.height == 192 })
            check(CoquetteArt.FLOOR == 184 && com.pixelpals.app.core.visuals.AstralArt.FLOOR == 184)
            val kitten = requireNotNull(GingerCoquette.preview(context.assets, stage))
            val fox = requireNotNull(LumiAstral.preview(context.assets, stage))
            check(kitten == GingerCoquette.previewFrames.map(ginger.motion::get))
            check(fox == LumiAstral.previewFrames.map(lumi.motion::get))
        }
    }

    @Test fun decorChangesReuseExistingBitmapsAndReleaseUnusedObjects(): Unit = runBlocking {
        val art = Home3dArtwork.load(context, PetType.GINGER, setOf("fern"))
        val tree = requireNotNull(art.catTree)
        check(tree.allocationByteCount < 1024 * 1024)
        check(art.decorSpriteCount == 4 && art.starterSpriteCount == 3)
        check(art.decorationBitmap("yarn") != null && art.decorationBitmap("oak_shelf") == null)
        val plant = requireNotNull(art.decorationBitmap("fern"))
        art.updateDecor(context, setOf("fern", "oak_shelf"))
        check(art.decorationBitmap("fern") === plant && art.decorationBitmap("oak_shelf") != null)
        art.updateDecor(context, emptySet())
        check(art.decorationBitmap("fern") == null && !plant.isRecycled)
        check(art.decorationBitmap("ball") != null && art.decorSpriteCount == 3)
    }

    @Test fun changingTheLayoutDuringAnEditDoesNotResurrectOldSprites(): Unit = runBlocking {
        withContext(Dispatchers.Main) {
            val scene = HomeSceneView(context)
            val field = scene.javaClass.getDeclaredField("art3d").apply { isAccessible = true }
            try {
                scene.loadPet(PetType.LUMI, PetStage.ADULT)
                val art = field.get(scene) as Home3dArtwork
                scene.beginPlacement("fern")
                scene.clearEditSelection()
                scene.placements = listOf(HomeDecorationEntity("lumi", "oak_shelf", 2, 1))
                withTimeout(3000) { while (art.decorationBitmap("oak_shelf") == null) delay(20) }
                check(art.decorationBitmap("fern") == null)
                scene.placements = emptyList()
                withTimeout(3000) { while (art.decorationBitmap("oak_shelf") != null) delay(20) }
            } finally { scene.releasePet() }
            check(field.get(scene) == null)
        }
    }

    @Test fun evictionKeepsBorrowedImagesAndDreamsUsable() {
        Other3dArtwork.trimMemory()
        val dream = requireNotNull(Other3dArtwork.loadNow(context, Other3dArtwork.dreamPath(0)))
        val first = requireNotNull(Other3dArtwork.portrait(context, PetType.GINGER))
        PetType.entries.filter { it != PetType.GINGER }.forEach { Other3dArtwork.portrait(context, it) }
        val again = requireNotNull(Other3dArtwork.portrait(context, PetType.GINGER))
        check(first !== again && first.sameAs(again))
        Other3dArtwork.trimMemory()
        check(again !== Other3dArtwork.portrait(context, PetType.GINGER))
        check(!first.isRecycled && !again.isRecycled && dream === Other3dArtwork.dreamCloud(0))
        val ready = CountDownLatch(12)
        val images = java.util.Collections.synchronizedList(mutableListOf<Bitmap>())
        repeat(12) {
            Other3dArtwork.load(context, "memories/forest.webp") { bitmap ->
                if (bitmap != null) images.add(bitmap)
                ready.countDown()
            }
        }
        check(ready.await(5, TimeUnit.SECONDS) && images.size == 12 && images.distinct().size == 1)
    }
}
