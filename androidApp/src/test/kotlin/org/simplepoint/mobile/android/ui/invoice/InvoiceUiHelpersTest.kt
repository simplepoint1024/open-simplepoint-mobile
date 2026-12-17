package org.simplepoint.mobile.android.ui.invoice

import org.simplepoint.mobile.android.i18n.MobileStrings
import org.simplepoint.mobile.core.design.SemanticStatusTone
import org.simplepoint.mobile.feature.invoice.InvoiceItemView
import org.simplepoint.mobile.feature.invoice.InvoiceUsageStatus
import org.simplepoint.mobile.feature.invoice.InvoiceVerifyStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InvoiceUiHelpersTest {

    @Test
    fun invoiceStringsExistAcrossAllThreeSupportedLocales() {
        listOf("zh-CN", "en-US", "ja-JP").forEach { locale ->
            val strings = MobileStrings.forLocale(locale)
            assertTrue(strings.invoiceEntryTitle.isNotBlank())
            assertTrue(strings.invoiceWalletTitle.isNotBlank())
            assertTrue(strings.invoiceTabMine.isNotBlank())
            assertTrue(strings.invoiceTabShared.isNotBlank())
            assertTrue(strings.invoiceTabPool.isNotBlank())
            assertTrue(strings.invoiceSplitFull.isNotBlank())
            assertTrue(strings.invoiceSplitByLine.isNotBlank())
            assertTrue(strings.invoiceSplitByAmount.isNotBlank())
        }
    }

    @Test
    fun threeLampHelpersMapVerifyBuyerAndReuseTonesAccurately() {
        val (verifiedLabel, verifiedTone) = invoiceVerifyLamp(InvoiceVerifyStatus.VERIFIED, "zh-CN")
        assertEquals("已验真", verifiedLabel)
        assertEquals(SemanticStatusTone.SUCCESS, verifiedTone)

        val (redLabel, redTone) = invoiceVerifyLamp(InvoiceVerifyStatus.RED_FLUSHED, "zh-CN")
        assertEquals("已红冲", redLabel)
        assertEquals(SemanticStatusTone.DANGER, redTone)

        val (buyerBlock, buyerTone) = invoiceBuyerLamp("BLOCK", "zh-CN")
        assertEquals("抬头不符", buyerBlock)
        assertEquals(SemanticStatusTone.DANGER, buyerTone)

        val partialInvoice = InvoiceItemView(
            id = "inv-1",
            totalAmount = 1060.0,
            availableGross = 424.0,
            usageStatus = InvoiceUsageStatus.PARTIALLY_USED,
            verifyStatus = InvoiceVerifyStatus.VERIFIED
        )
        val (reuseLabel, reuseTone) = invoiceReuseLamp(partialInvoice, "zh-CN")
        assertEquals("剩余可拆", reuseLabel)
        assertEquals(SemanticStatusTone.INFO, reuseTone)

        val frozenInvoice = partialInvoice.copy(verifyStatus = InvoiceVerifyStatus.RED_FLUSHED)
        val (frozenLabel, frozenTone) = invoiceReuseLamp(frozenInvoice, "zh-CN")
        assertEquals("已冻结", frozenLabel)
        assertEquals(SemanticStatusTone.DANGER, frozenTone)
    }
}
