package com.example.data

import android.content.SharedPreferences

/**
 * Utility for reading, writing, and calculating Money Source ("Nguồn tiền": Tiền mặt & Tài khoản)
 * with exact 64-bit Double precision while preserving backward compatibility with legacy Float keys.
 */
object MoneySourcePrefs {
    const val KEY_MANUAL_CASH = "manual_cash_adjustment"
    const val KEY_MANUAL_ACCOUNT = "manual_account_adjustment"
    const val EXACT_BITS_SUFFIX = "_exact_bits"

    fun exactBitsKey(key: String): String = "$key$EXACT_BITS_SUFFIX"

    fun putExactDouble(editor: SharedPreferences.Editor, key: String, value: Double) {
        val safeValue = if (value.isNaN() || value.isInfinite()) 0.0 else value
        editor.putFloat(key, safeValue.toFloat())
        editor.putLong(exactBitsKey(key), java.lang.Double.doubleToRawLongBits(safeValue))
    }

    fun getExactDouble(prefs: SharedPreferences, key: String, defaultValue: Double = 0.0): Double {
        val hasLegacy = prefs.contains(key)
        val legacyValue: Double? = if (hasLegacy) {
            try {
                prefs.getFloat(key, defaultValue.toFloat()).toDouble()
            } catch (_: Exception) {
                val raw = prefs.all[key]
                when (raw) {
                    is Number -> raw.toDouble()
                    else -> raw?.toString()?.toDoubleOrNull()
                }
            }
        } else null

        val bitsKey = exactBitsKey(key)
        if (prefs.contains(bitsKey)) {
            try {
                val bits = prefs.getLong(bitsKey, 0L)
                val exact = java.lang.Double.longBitsToDouble(bits)
                if (!exact.isNaN() && !exact.isInfinite()) {
                    // Guard against any legacy caller that wrote only the Float key without updating exact_bits
                    if (legacyValue == null || exact.toFloat() == legacyValue.toFloat()) {
                        return exact
                    }
                }
            } catch (_: Exception) {
                // Fall back to legacy value
            }
        }

        return legacyValue ?: defaultValue
    }

    fun getSafeBoolean(prefs: SharedPreferences, key: String, defaultValue: Boolean = false): Boolean {
        return try {
            prefs.getBoolean(key, defaultValue)
        } catch (_: Exception) {
            val raw = prefs.all[key]
            when (raw) {
                is Boolean -> raw
                is Number -> raw.toInt() != 0
                else -> raw?.toString()?.lowercase()?.trim()?.let { it == "true" || it == "1" } ?: defaultValue
            }
        }
    }

    fun getSafeLong(prefs: SharedPreferences, key: String, defaultValue: Long = 0L): Long {
        return try {
            prefs.getLong(key, defaultValue)
        } catch (_: Exception) {
            val raw = prefs.all[key]
            when (raw) {
                is Number -> raw.toLong()
                else -> raw?.toString()?.toLongOrNull() ?: defaultValue
            }
        }
    }

    data class MoneySourceSnapshot(
        val invoiceCashTotal: Double,
        val invoiceAccountTotal: Double,
        val manualCashAdjustment: Double,
        val manualAccountAdjustment: Double,
        val cashBalance: Double,
        val accountBalance: Double
    )

    /**
     * Computes (tongTienMat, tongTaiKhoan) from invoices + SharedPreferences metadata
     * using the exact same accounting rule displayed in ManagementTab and CreateImportOrderScreen.
     */
    fun computeInvoiceTotals(invoices: List<Invoice>, prefs: SharedPreferences): Pair<Double, Double> {
        var tongTienMat = 0.0
        var tongTaiKhoan = 0.0
        for (invoice in invoices) {
            val id = invoice.id
            val paymentMethod = prefs.getString("invoice_payment_method_$id", "TM") ?: "TM"
            val isCurrentlyDebt = getSafeBoolean(prefs, "invoice_debt_$id", false)
            val paidDebtAmount = getExactDouble(prefs, "invoice_debt_paid_$id", 0.0)
            val isDebtInvoice = isCurrentlyDebt || paidDebtAmount > 0.0

            if (isDebtInvoice) {
                tongTienMat += getExactDouble(prefs, "invoice_debt_paid_tm_$id", 0.0)
                tongTaiKhoan += getExactDouble(prefs, "invoice_debt_paid_ck_$id", 0.0)
            } else {
                if (paymentMethod == "TM") {
                    tongTienMat += invoice.totalAmount
                } else if (paymentMethod == "CK") {
                    tongTaiKhoan += invoice.totalAmount
                }
            }
        }
        return Pair(tongTienMat, tongTaiKhoan)
    }

    fun computeSnapshot(
        invoices: List<Invoice>,
        prefs: SharedPreferences,
        overrideManualCash: Double? = null,
        overrideManualAccount: Double? = null
    ): MoneySourceSnapshot {
        val (invoiceCashTotal, invoiceAccountTotal) = computeInvoiceTotals(invoices, prefs)
        val manualCash = overrideManualCash ?: getExactDouble(prefs, KEY_MANUAL_CASH, 0.0)
        val manualAccount = overrideManualAccount ?: getExactDouble(prefs, KEY_MANUAL_ACCOUNT, 0.0)
        return MoneySourceSnapshot(
            invoiceCashTotal = invoiceCashTotal,
            invoiceAccountTotal = invoiceAccountTotal,
            manualCashAdjustment = manualCash,
            manualAccountAdjustment = manualAccount,
            cashBalance = invoiceCashTotal + manualCash,
            accountBalance = invoiceAccountTotal + manualAccount
        )
    }
}
