package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AccountEntity
import com.example.data.local.DocumentEntity
import com.example.data.local.DocumentLineEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.JournalLineEntity
import com.example.data.local.PartyEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.ProductEntity
import com.example.data.repository.AccountCodes
import com.example.data.repository.DashboardPeriod
import com.example.data.repository.DocTypes
import com.example.data.repository.OpenKhataRepository
import com.example.data.supabase.AuthDeepLink
import com.example.data.supabase.AuthSessionManager
import com.example.data.supabase.AuthValidators
import com.example.data.supabase.SecureSessionStore
import com.example.data.supabase.SupabaseClient
import com.example.export.CsvAndBackupManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OpenKhataIntegrationTest {

    private lateinit var repo: OpenKhataRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val client = SupabaseClient(context)
        val store = SecureSessionStore(context)
        val auth = AuthSessionManager(client, store)
        repo = OpenKhataRepository(client, auth)
    }

    @Test
    fun `auth validators enforce email, password strength, and full name rules`() {
        assertNotNull(AuthValidators.validateEmail(""))
        assertNotNull(AuthValidators.validateEmail("not-an-email"))
        assertNull(AuthValidators.validateEmail("owner@openkhata.in"))

        assertNotNull(AuthValidators.validatePassword("", isSignUp = false))
        assertNull(AuthValidators.validatePassword("pass", isSignUp = false))
        assertNotNull(AuthValidators.validatePassword("short1", isSignUp = true))
        assertNotNull(AuthValidators.validatePassword("onlyletters", isSignUp = true))
        assertNotNull(AuthValidators.validatePassword("12345678", isSignUp = true))
        assertNull(AuthValidators.validatePassword("KhataPass1", isSignUp = true))

        assertNotNull(AuthValidators.validateFullName("A"))
        assertNull(AuthValidators.validateFullName("Ramesh Kumar"))
    }

    @Test
    fun `deep link parser handles recovery, verification, errors, and ignores unrelated URIs`() {
        val recoveryUri = Uri.parse("openkhata://auth/callback#access_token=tok123&refresh_token=ref456&type=recovery")
        val recovery = AuthValidators.parseDeepLink(recoveryUri)
        assertTrue(recovery is AuthDeepLink.Recovery)
        assertEquals("tok123", (recovery as AuthDeepLink.Recovery).accessToken)
        assertEquals("ref456", recovery.refreshToken)

        val verifyUri = Uri.parse("openkhata://auth/callback#access_token=vtok&refresh_token=vref&type=signup")
        val verify = AuthValidators.parseDeepLink(verifyUri)
        assertTrue(verify is AuthDeepLink.Verification)
        assertEquals("vtok", (verify as AuthDeepLink.Verification).accessToken)

        val errorUri = Uri.parse("openkhata://auth/callback?error=access_denied&error_description=Email+link+expired")
        val err = AuthValidators.parseDeepLink(errorUri)
        assertTrue(err is AuthDeepLink.Error)
        assertEquals("Email link expired", (err as AuthDeepLink.Error).message)

        assertNull(AuthValidators.parseDeepLink(Uri.parse("https://example.com/auth/callback#access_token=bad")))
        assertNull(AuthValidators.parseDeepLink(Uri.parse("openkhata://wrong/path#access_token=bad")))
        assertTrue(AuthValidators.parseDeepLink(Uri.parse("openkhata://auth/callback")) is AuthDeepLink.Error)
    }

    @Test
    fun `cloud report computations balance trial balance, balance sheet, GST, and party ledger`() {
        val accounts = listOf(
            AccountEntity(AccountCodes.CASH, "Cash", "ASSET"),
            AccountEntity(AccountCodes.BANK, "Bank", "ASSET"),
            AccountEntity(AccountCodes.AR, "Accounts Receivable", "ASSET"),
            AccountEntity(AccountCodes.INVENTORY, "Inventory", "ASSET"),
            AccountEntity(AccountCodes.GST_INPUT, "GST Input", "ASSET"),
            AccountEntity(AccountCodes.AP, "Accounts Payable", "LIABILITY"),
            AccountEntity(AccountCodes.CGST_OUTPUT, "CGST Output", "LIABILITY"),
            AccountEntity(AccountCodes.SGST_OUTPUT, "SGST Output", "LIABILITY"),
            AccountEntity(AccountCodes.EQUITY, "Owner Equity", "EQUITY"),
            AccountEntity(AccountCodes.SALES, "Sales", "REVENUE"),
            AccountCodes.COGS.let { AccountEntity(it, "COGS", "EXPENSE") },
        )

        val jLines = listOf(
            // Opening stock ₹5,000
            JournalLineEntity(1, 1, AccountCodes.INVENTORY, "Inventory", 500_000L, 0L),
            JournalLineEntity(2, 1, AccountCodes.EQUITY, "Owner Equity", 0L, 500_000L),
            // Sale invoice ₹2,000 + ₹180 CGST + ₹180 SGST = ₹2,360 (COGS ₹1,000)
            JournalLineEntity(3, 2, AccountCodes.AR, "Accounts Receivable", 236_000L, 0L),
            JournalLineEntity(4, 2, AccountCodes.SALES, "Sales", 0L, 200_000L),
            JournalLineEntity(5, 2, AccountCodes.CGST_OUTPUT, "CGST Output", 0L, 18_000L),
            JournalLineEntity(6, 2, AccountCodes.SGST_OUTPUT, "SGST Output", 0L, 18_000L),
            JournalLineEntity(7, 2, AccountCodes.COGS, "COGS", 100_000L, 0L),
            JournalLineEntity(8, 2, AccountCodes.INVENTORY, "Inventory", 0L, 100_000L),
            // Partial UPI payment ₹1,000
            JournalLineEntity(9, 3, AccountCodes.BANK, "Bank", 100_000L, 0L),
            JournalLineEntity(10, 3, AccountCodes.AR, "Accounts Receivable", 0L, 100_000L),
        )

        val tb = repo.computeTrialBalance(accounts, jLines)
        assertTrue("Trial balance must balance", tb.isBalanced)
        assertEquals(tb.totalDebitPaise, tb.totalCreditPaise)

        val bs = repo.computeBalanceSheet(accounts, jLines)
        assertTrue("Balance sheet must balance", bs.isBalanced)
        assertEquals(136_000L, bs.accountsReceivablePaise)
        assertEquals(100_000L, bs.bankBalancePaise)

        val pnl = repo.computeProfitAndLoss(accounts, jLines)
        assertEquals(200_000L, pnl.netRevenuePaise)
        assertEquals(100_000L, pnl.grossProfitPaise)

        val now = 1_700_000_000_000L
        val party = PartyEntity(id = 10L, name = "Acme Retail", role = "CUSTOMER", gstin = "29AADCA4521M1Z2", createdAtMillis = now - 10_000L)
        val doc = DocumentEntity(
            id = 1L, docNumber = "INV-2627-0001", docType = DocTypes.TAX_INVOICE, status = "PARTIAL",
            docDateMillis = now - 5_000L, dueDateMillis = now - 1_000L, partyId = 10L, partyName = "Acme Retail",
            partyGstin = "29AADCA4521M1Z2", idempotencyKey = "k1",
            taxableTotalPaise = 200_000L, cgstTotalPaise = 18_000L, sgstTotalPaise = 18_000L,
            grandTotalPaise = 236_000L, paidAmountPaise = 100_000L,
        )
        val docLine = DocumentLineEntity(
            id = 1L, documentId = 1L, productId = 1L, description = "Widget Pro", hsnSac = "8471",
            qtyMilli = 2_000L, unitPricePaise = 100_000L, taxablePaise = 200_000L, cgstPaise = 18_000L, sgstPaise = 18_000L, lineTotalPaise = 236_000L,
        )
        val payment = PaymentEntity(
            id = 1L, receiptNumber = "RCPT-2627-0001", direction = "RECEIVED", partyId = 10L,
            partyName = "Acme Retail", method = "UPI", amountPaise = 100_000L, dateMillis = now - 2_000L, idempotencyKey = "p1",
        )
        val product = ProductEntity(
            id = 1L, name = "Widget Pro", currentStockMilli = 2_000L, reorderThresholdMilli = 5_000L,
            purchasePricePaise = 50_000L, salesPricePaise = 100_000L, avgCostPaise = 50_000L,
        )

        val gst = repo.computeGstSummary(listOf(doc), listOf(docLine))
        assertEquals(36_000L, gst.outputTotalTaxPaise)
        assertEquals(1, gst.b2bInvoices.size)
        assertEquals(1, gst.hsnSummary.size)

        val ledger = repo.computePartyLedger(party, listOf(doc), listOf(payment))
        assertEquals(2, ledger.size)
        assertEquals(136_000L, ledger.last().runningBalancePaise)

        val aging = repo.computePartyAging(listOf(party), listOf(doc), nowMillis = now)
        assertEquals(1, aging.size)
        assertEquals(136_000L, aging.first().totalOutstandingPaise)

        val dash = repo.computeDashboardMetrics(
            DashboardPeriod.ALL_TIME, listOf(doc), listOf(payment), emptyList(), listOf(product), jLines, nowMillis = now,
        )
        assertEquals(236_000L, dash.periodSalesPaise)
        assertEquals(100_000L, dash.periodCashReceivedPaise)
        assertEquals(1, dash.lowStockCount)
        assertEquals(1, dash.overdueInvoiceCount)
    }

    @Test
    fun `CSV exporter formats and escapes cloud data cleanly`() {
        val doc = DocumentEntity(
            id = 1L, docNumber = "INV-1", docType = DocTypes.TAX_INVOICE, status = "FINALIZED",
            docDateMillis = 1_700_000_000_000L, partyName = "Ramesh, Sons & Co.", idempotencyKey = "c1",
            taxableTotalPaise = 100_000L, grandTotalPaise = 118_000L,
        )
        val csv = CsvAndBackupManager.exportSalesRegisterCsv(listOf(doc))
        assertTrue(csv.contains("\"Ramesh, Sons & Co.\""))
        assertTrue(csv.contains(",1180,"))

        val exp = ExpenseEntity(
            id = 1L, expenseNumber = "EXP-1", category = "Rent", expenseAccountCode = AccountCodes.EXP_RENT,
            description = "Office \"Main\" Rent", baseAmountPaise = 500_000L, totalAmountPaise = 500_000L,
            dateMillis = 1_700_000_000_000L, idempotencyKey = "e1",
        )
        val expCsv = CsvAndBackupManager.exportExpensesCsv(listOf(exp))
        assertTrue(expCsv.contains("\"Office \"\"Main\"\" Rent\""))
    }
}
