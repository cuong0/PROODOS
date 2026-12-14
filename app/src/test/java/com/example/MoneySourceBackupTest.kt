package com.example

import android.content.SharedPreferences
import com.example.data.Invoice
import com.example.data.MoneySourcePrefs
import org.junit.Assert.assertEquals
import org.junit.Test

class MoneySourceBackupTest {

    private class InMemorySharedPreferences : SharedPreferences {
        private val map = linkedMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = map.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? =
            (map[key] as? String) ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (map[key] as? MutableSet<String>) ?: defValues
        override fun getInt(key: String?, defValue: Int): Int =
            (map[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long =
            (map[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float =
            (map[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
            (map[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = map.containsKey(key)
        override fun edit(): SharedPreferences.Editor = EditorImpl()
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        private inner class EditorImpl : SharedPreferences.Editor {
            private var clearRequested = false
            private val updates = linkedMapOf<String, Any?>()
            private val removals = linkedSetOf<String>()

            override fun putString(key: String?, value: String?) = apply { if (key != null) updates[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) updates[key] = values }
            override fun putInt(key: String?, value: Int) = apply { if (key != null) updates[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) updates[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) updates[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) updates[key] = value }
            override fun remove(key: String?) = apply { if (key != null) removals.add(key) }
            override fun clear() = apply { clearRequested = true }

            override fun commit(): Boolean {
                if (clearRequested) map.clear()
                removals.forEach { map.remove(it) }
                updates.forEach { (k, v) ->
                    if (v == null) map.remove(k) else map[k] = v
                }
                return true
            }

            override fun apply() {
                commit()
            }
        }
    }

    @Test
    fun `exact double preserves large VND amounts beyond 32-bit float precision`() {
        val prefs = InMemorySharedPreferences()
        val largeCash = 250_123_457.0
        val largeNegativeAccount = -987_654_321.0

        val editor = prefs.edit()
        MoneySourcePrefs.putExactDouble(editor, MoneySourcePrefs.KEY_MANUAL_CASH, largeCash)
        MoneySourcePrefs.putExactDouble(editor, MoneySourcePrefs.KEY_MANUAL_ACCOUNT, largeNegativeAccount)
        editor.commit()

        assertEquals(largeCash, MoneySourcePrefs.getExactDouble(prefs, MoneySourcePrefs.KEY_MANUAL_CASH, 0.0), 0.0)
        assertEquals(largeNegativeAccount, MoneySourcePrefs.getExactDouble(prefs, MoneySourcePrefs.KEY_MANUAL_ACCOUNT, 0.0), 0.0)
    }

    @Test
    fun `legacy float overwrite invalidates stale exact bits`() {
        val prefs = InMemorySharedPreferences()
        val editor = prefs.edit()
        MoneySourcePrefs.putExactDouble(editor, MoneySourcePrefs.KEY_MANUAL_CASH, 250_123_457.0)
        editor.commit()

        // Simulate a legacy caller writing only the float key
        prefs.edit().putFloat(MoneySourcePrefs.KEY_MANUAL_CASH, 50_000f).commit()

        assertEquals(50_000.0, MoneySourcePrefs.getExactDouble(prefs, MoneySourcePrefs.KEY_MANUAL_CASH, 0.0), 0.0)
    }

    @Test
    fun `computeSnapshot and restore balance math stay exact with zero drift`() {
        val prefs = InMemorySharedPreferences()
        val invoices = listOf(
            // Cash invoice (TM)
            Invoice(id = 1, timestamp = 1_700_000_001L, storeName = "Cửa hàng A", totalAmount = 123_456_789.0, profit = 12_000_000.0),
            // Bank transfer invoice (CK)
            Invoice(id = 2, timestamp = 1_700_000_002L, storeName = "Cửa hàng A", totalAmount = 234_567_891.0, profit = 20_000_000.0),
            // Paid-off debt invoice paid via mixed TM + CK
            Invoice(id = 3, timestamp = 1_700_000_003L, storeName = "Cửa hàng A", totalAmount = 100_000_579.0, profit = 10_000_000.0),
            // Active partial debt invoice paid partially via TM
            Invoice(id = 4, timestamp = 1_700_000_004L, storeName = "Cửa hàng A", totalAmount = 50_000_000.0, profit = 5_000_000.0)
        )

        val manualCash = 18_765_433.0
        val manualAccount = -31_234_567.0

        val ed = prefs.edit()
        ed.putString("invoice_payment_method_1", "TM")
        ed.putBoolean("invoice_debt_1", false)

        ed.putString("invoice_payment_method_2", "CK")
        ed.putBoolean("invoice_debt_2", false)

        ed.putString("invoice_payment_method_3", "CK")
        ed.putBoolean("invoice_debt_3", false)
        MoneySourcePrefs.putExactDouble(ed, "invoice_debt_paid_3", 100_000_579.0)
        MoneySourcePrefs.putExactDouble(ed, "invoice_debt_paid_tm_3", 45_000_123.0)
        MoneySourcePrefs.putExactDouble(ed, "invoice_debt_paid_ck_3", 55_000_456.0)

        ed.putString("invoice_payment_method_4", "TM")
        ed.putBoolean("invoice_debt_4", true)
        MoneySourcePrefs.putExactDouble(ed, "invoice_debt_paid_4", 12_345_678.0)
        MoneySourcePrefs.putExactDouble(ed, "invoice_debt_paid_tm_4", 12_345_678.0)
        MoneySourcePrefs.putExactDouble(ed, "invoice_debt_paid_ck_4", 0.0)

        MoneySourcePrefs.putExactDouble(ed, MoneySourcePrefs.KEY_MANUAL_CASH, manualCash)
        MoneySourcePrefs.putExactDouble(ed, MoneySourcePrefs.KEY_MANUAL_ACCOUNT, manualAccount)
        ed.commit()

        val exportedSnapshot = MoneySourcePrefs.computeSnapshot(invoices, prefs)
        val expectedInvoiceCash = 123_456_789.0 + 45_000_123.0 + 12_345_678.0
        val expectedInvoiceAccount = 234_567_891.0 + 55_000_456.0
        assertEquals(expectedInvoiceCash, exportedSnapshot.invoiceCashTotal, 0.0)
        assertEquals(expectedInvoiceAccount, exportedSnapshot.invoiceAccountTotal, 0.0)
        assertEquals(expectedInvoiceCash + manualCash, exportedSnapshot.cashBalance, 0.0)
        assertEquals(expectedInvoiceAccount + manualAccount, exportedSnapshot.accountBalance, 0.0)

        // Simulate restore reconciliation: recompute manual adjustment from restored invoice totals + saved balances
        val (restoredInvoiceCash, restoredInvoiceAccount) = MoneySourcePrefs.computeInvoiceTotals(invoices, prefs)
        val restoredManualCash = exportedSnapshot.cashBalance - restoredInvoiceCash
        val restoredManualAccount = exportedSnapshot.accountBalance - restoredInvoiceAccount

        val restoredPrefs = InMemorySharedPreferences()
        val red = restoredPrefs.edit()
        red.putString("invoice_payment_method_1", "TM")
        red.putBoolean("invoice_debt_1", false)
        red.putString("invoice_payment_method_2", "CK")
        red.putBoolean("invoice_debt_2", false)
        red.putString("invoice_payment_method_3", "CK")
        red.putBoolean("invoice_debt_3", false)
        MoneySourcePrefs.putExactDouble(red, "invoice_debt_paid_3", 100_000_579.0)
        MoneySourcePrefs.putExactDouble(red, "invoice_debt_paid_tm_3", 45_000_123.0)
        MoneySourcePrefs.putExactDouble(red, "invoice_debt_paid_ck_3", 55_000_456.0)
        red.putString("invoice_payment_method_4", "TM")
        red.putBoolean("invoice_debt_4", true)
        MoneySourcePrefs.putExactDouble(red, "invoice_debt_paid_4", 12_345_678.0)
        MoneySourcePrefs.putExactDouble(red, "invoice_debt_paid_tm_4", 12_345_678.0)
        MoneySourcePrefs.putExactDouble(red, "invoice_debt_paid_ck_4", 0.0)
        MoneySourcePrefs.putExactDouble(red, MoneySourcePrefs.KEY_MANUAL_CASH, restoredManualCash)
        MoneySourcePrefs.putExactDouble(red, MoneySourcePrefs.KEY_MANUAL_ACCOUNT, restoredManualAccount)
        red.commit()

        val afterSnapshot = MoneySourcePrefs.computeSnapshot(invoices, restoredPrefs)
        assertEquals(exportedSnapshot.cashBalance, afterSnapshot.cashBalance, 0.0)
        assertEquals(exportedSnapshot.accountBalance, afterSnapshot.accountBalance, 0.0)
        assertEquals(exportedSnapshot.manualCashAdjustment, afterSnapshot.manualCashAdjustment, 0.0)
        assertEquals(exportedSnapshot.manualAccountAdjustment, afterSnapshot.manualAccountAdjustment, 0.0)
    }
}
