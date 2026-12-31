package com.pixelpals.app.feature.store

import android.content.res.Configuration
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.view.descendants
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.R
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.catalog.CoinProduct
import com.pixelpals.app.databinding.ActivityStoreBinding
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class StoreScaleTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val balances = listOf(0, 1, 194, 199, 200, 204, 2625, 123456)

    @Test fun pilotButtonsReadThePriceAndScopeAtLargeType() {
        for (dp in listOf(320, 360)) for (scale in listOf(1f, 1.3f, 2f)) {
            for (locale in listOf(Locale.US, Locale.forLanguageTag("es-ES"))) {
                instrumentation.runOnMainSync {
                    val config = Configuration(context.resources.configuration).apply {
                        screenWidthDp = dp
                        fontScale = scale
                        setLocale(locale)
                    }
                    val ui = ContextThemeWrapper(context.createConfigurationContext(config), R.style.Theme_PixelPals)
                    val density = ui.resources.displayMetrics.density
                    val width = ((dp - 32) * density).roundToInt()
                    val products = com.pixelpals.app.data.catalog.CosmeticCatalog.all(ui).filter { it.pilot }
                    assertEquals(6, products.size)
                    val item = LayoutInflater.from(ui).inflate(R.layout.item_cosmetic, null)
                    val holder = CosmeticCatalogAdapter.CosmeticViewHolder(item)
                    for (product in products) for (balance in listOf(0, 58, 100)) {
                        val info = "$dp $locale $scale ${product.id} $balance"
                        holder.bind(CosmeticCatalogRow.Item(product, CosmeticAction.BUY, true, balance = balance),
                            { fail() }, { fail() })
                        item.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.UNSPECIFIED)
                        item.layout(0, 0, width, item.measuredHeight)
                        val action = item.findViewById<Button>(R.id.btnCosmeticAction)
                        val preview = item.findViewById<Button>(R.id.btnCosmeticPreview)
                        val scope = item.findViewById<TextView>(R.id.txtCosmeticSubtitle)
                        assertTrue(info, action.left >= preview.right || action.top >= preview.bottom)
                        assertTrue(info, action.contentDescription.contains(scope.text))
                        assertTrue(info, action.contentDescription.contains(product.coinPrice.toString()))
                        assertTrue(info, minOf(action.height, preview.height) >= (48 * density).roundToInt())
                        for (label in listOf(action, preview, scope, item.findViewById<TextView>(R.id.txtCosmeticPrice),
                            item.findViewById<TextView>(R.id.txtCosmeticTitle))) readable(label, info)
                    }
                }
            }
        }
    }

    @Test fun walletAndAllPackActionsFit() {
        for (dp in listOf(320, 360, 411)) for (scale in listOf(1f, 1.3f, 2f)) {
            for (locale in listOf(Locale.US, Locale.forLanguageTag("es-ES"))) {
                for (night in listOf(Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES)) {
                    instrumentation.runOnMainSync {
                        val config = Configuration(context.resources.configuration).apply {
                            screenWidthDp = dp
                            fontScale = scale
                            setLocale(locale)
                            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
                        }
                        val ui = ContextThemeWrapper(context.createConfigurationContext(config), R.style.Theme_PixelPals)
                        val info = "$dp dp, $scale, $locale, mode $night"
                        val inflater = LayoutInflater.from(ui)
                        val density = ui.resources.displayMetrics.density
                        val header = ActivityStoreBinding.inflate(inflater)
                        header.configureStoreHeader()
                        for (balance in balances) {
                            header.renderWallet(StoreUiState(balance = balance, isInitialLoading = false, hasLoadedBalance = true))
                            val width = (dp * density).roundToInt()
                            header.root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                                View.MeasureSpec.makeMeasureSpec((700 * density).roundToInt(), View.MeasureSpec.EXACTLY))
                            header.root.layout(0, 0, width, header.root.measuredHeight)
                            assertEquals(info, ui.coinNumber(balance), header.txtStoreWallet.text.toString())
                            assertTrue(info, header.storeWalletCard.contentDescription.contains(ui.coinQuantity(balance)))
                            assertTrue(info, header.storeActions.left >= 0 && header.storeActions.right <= width)
                            assertTrue(info, header.txtStoreTitle.right <= header.storeActions.left ||
                                header.txtStoreTitle.bottom <= header.storeActions.top)
                            readable(header.txtStoreWallet, info)
                        }
                        val item = inflater.inflate(R.layout.item_coin_pack, null)
                        val holder = CoinPackAdapter.CoinPackViewHolder(item)
                        val price = "Rp 1.234.567,00"
                        val button = item.findViewById<Button>(R.id.btnCoinPackBuy)
                        val details = item.findViewById<View>(R.id.packDetails)
                        val width = ((dp - 32) * density).roundToInt()
                        for (product in CoinProduct.CATALOG) {
                            holder.bind(CoinPackRow(product, price, true, false)) { fail() }
                            item.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                                View.MeasureSpec.UNSPECIFIED)
                            item.layout(0, 0, width, item.measuredHeight)
                            assertTrue(info, details.right <= button.left || details.bottom <= button.top)
                            assertTrue(info, button.left >= 0 && button.right <= width)
                            assertTrue(info, button.contentDescription.contains(price))
                            assertTrue(info, button.contentDescription.contains(ui.coinQuantity(product.coinAmount)))
                            readable(button, info)
                            readable(item.findViewById(R.id.txtCoinPackAmount), info)
                            if (product.bonusCoins > 0) readable(item.findViewById(R.id.txtCoinPackBonus), info)
                        }
                    }
                }
            }
        }
    }

    private fun readable(label: TextView, info: String) {
        val message = "$info ${label.text}"
        assertTrue(message, label.lineCount > 0)
        for (i in 0 until label.lineCount) {
            assertEquals(message, 0, label.layout.getEllipsisCount(i))
            // Android counts spaces at soft wraps in getLineWidth, even though they aren't drawn.
            val available = label.width - label.compoundPaddingLeft - label.compoundPaddingRight
            val visible = label.layout.getLineMax(i)
            assertTrue("$message line $i needs $visible of $available px", visible <= available + 1)
        }
        assertTrue(message, label.layout.height <= label.height - label.compoundPaddingTop - label.compoundPaddingBottom + 1)
    }

    @Test fun fittingChoicesUseFullWordsInCompactDialogs(): Unit = runBlocking {
        for (locale in listOf(Locale.US, Locale.forLanguageTag("es-ES"))) {
            val config = Configuration(context.resources.configuration).apply {
                screenWidthDp = 320
                fontScale = 2f
                setLocale(locale)
            }
            for (look in PetLook.entries) instrumentation.runOnMainSync {
                val ui = ContextThemeWrapper(context.createConfigurationContext(config), R.style.Theme_PixelPals)
                val room = LookFittingRoom(ui, this, PetStage.BABY, look, { _, _ -> fail() }, { fail() })
                // Remeasure the same controls after a resize in each direction.
                for (dp in listOf(286, 760, 286)) {
                    val width = (dp * ui.resources.displayMetrics.density).roundToInt()
                    room.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(width * 2, View.MeasureSpec.AT_MOST))
                    room.layout(0, 0, width, room.measuredHeight)
                    val choices = room.descendants.filterIsInstance<Button>().toList()
                    assertTrue(choices.size >= 7)
                    for (button in choices) {
                        readable(button, "$locale $dp $look")
                        for (i in 1 until button.lineCount) {
                            val start = button.layout.getLineStart(i)
                            assertTrue("$look ${button.text}", button.text[start - 1].isWhitespace())
                        }
                    }
                }
                room.release()
            }
        }
    }

    @Test fun allPacksCreditExactlyOnceAcrossBalances(): Unit = runBlocking {
        assumeTrue(BuildConfig.DEBUG && context.packageName in setOf(
            "com.pixelpals.app.debug.backupqarewards", "com.pixelpals.app.backupqaproducts"))
        assumeTrue(InstrumentationRegistry.getArguments().getString("disposablePackage") == context.packageName)
        val wallet = AppServices.repository(context)
        val initial = wallet.getCoinBalance(null)
        val totals = listOf(100, 350, 1000, 2625)
        assertEquals(totals, CoinProduct.CATALOG.map { it.coinAmount })
        try {
            for (balance in balances) for ((index, pack) in CoinProduct.CATALOG.withIndex()) {
                wallet.grantCoins(null, balance - wallet.getCoinBalance(null))
                assertEquals(balance, wallet.getCoinBalance(null))
                val token = UUID.randomUUID().toString()
                val time = System.currentTimeMillis()
                assertTrue(wallet.grantPlayPurchaseOnce(token, pack.productId, 1, time, "debug_preview"))
                assertEquals(balance + totals[index], wallet.getCoinBalance(null))
                assertFalse(wallet.grantPlayPurchaseOnce(token, pack.productId, 1, time, "reconcile"))
                assertEquals(balance + totals[index], wallet.getCoinBalance(null))
            }
        } finally {
            wallet.grantCoins(null, initial - wallet.getCoinBalance(null))
        }
    }
}
