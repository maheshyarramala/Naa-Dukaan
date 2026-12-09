package com.example.data.local.entity

import androidx.room.Embedded

data class CustomerWithBalance(
    @Embedded val customer: CustomerEntity,
    val totalDebitPaise: Long,
    val totalCreditPaise: Long,
    val totalPaymentsPaise: Long,
    val ledgerEntryCount: Int,
) {
    val outstandingPaise: Long
        get() = totalDebitPaise - totalCreditPaise
}

data class LedgerEntryWithCustomer(
    @Embedded val entry: CustomerLedgerEntity,
    val customerName: String,
    val customerMobile: String,
)
