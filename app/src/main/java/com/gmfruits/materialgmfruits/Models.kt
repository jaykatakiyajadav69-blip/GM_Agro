
package com.gmfruits.materialgmfruits

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

// ─── Party ────────────────────────────────────────────────────────────────────
data class Party(
    val partyId   : String = "",
    val partyName : String = "",
    val mobileNo  : String = "",
    val mobileNo2 : String = "",
    val marko     : String = "",
    val address   : String = ""
)

// ─── Material ─────────────────────────────────────────────────────────────────
data class Material(
    val id           : String = "",
    val name         : String = "",
    val pricePerUnit : Double = 0.0,
    val unit         : String = "",
    val gstPercent   : Double = 0.0,
    val stock        : Double = 0.0   // current stock
)

// ─── BillItem ─────────────────────────────────────────────────────────────────
@Parcelize
data class BillItem(
    val materialId:   String = "",
    val materialName: String = "",
    val unit:         String = "",
    val pricePerUnit: Double = 0.0,
    val gstPercent:   Double = 0.0,
    val quantity:     Double = 0.0,
    val baseAmount:   Double = 0.0,
    val gstAmount:    Double = 0.0,
    val totalAmount:  Double = 0.0,
    val isReturn:     Boolean = false   // ← ADD THIS FIELD (default false = normal sale item)
) : Parcelable

// ─── MaterialBill ─────────────────────────────────────────────────────────────
@Parcelize
data class MaterialBill(
    val billId       : String     = "",
    val billNo       : String     = "",
    val thekedarName : String     = "",
    val partyId      : String     = "",   // empty if walk-in buyer
    val partyName    : String     = "",
    val partyMobile  : String     = "",
    val marko        : String     = "",
    val items        : List<BillItem> = emptyList(),
    val subTotal     : Double     = 0.0,
    val totalGst     : Double     = 0.0,
    val grandTotal   : Double     = 0.0,
    val timestamp    : Long       = 0L,
    val dateString   : String     = "",
    val isReturn     : Boolean    = false  // true = return/stock-in transaction
) : Parcelable

// ─── StockTransaction ─────────────────────────────────────────────────────────
data class StockTransaction(
    val txId         : String = "",
    val materialId   : String = "",
    val materialName : String = "",
    val type         : String = "",   // "SALE", "RETURN", "STOCK_IN"
    val quantity     : Double = 0.0,
    val partyId      : String = "",
    val partyName    : String = "",
    val billId       : String = "",
    val timestamp    : Long   = 0L,
    val dateString   : String = ""
)
