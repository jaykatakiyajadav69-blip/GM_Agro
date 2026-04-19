// PartyBillsActivity.kt
package com.gmfruits.materialgmfruits

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.Environment
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*
import com.gmfruits.materialgmfruits.R

class PartyBillsActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    private var partyId    = ""
    private var partyName  = ""
    private var marko      = ""
    private var mobile     = ""
    private var mobile2    = ""
    private var buyerType  = ""
    private var date       = ""

    // ── Extra fields loaded from Firestore bill doc ───────────────────────────
    private var vehicleNo        = ""
    private var driverMobile     = ""
    private var supervisorName   = ""
    private var supervisorMobile = ""
    private var thekedarName     = ""
    private var thekedarMobile   = ""
    private var packerName       = ""
    private var packerMobile     = ""

    // Fallback owner number — used when party/customer mobile is missing
    private val OWNER_MOBILE = "9313100840"

    private var saleBillDoc:    BillDoc? = null
    private val returnBillDocs = mutableListOf<BillDoc>()

    private val saleItems   = mutableListOf<BillItem>()
    private val returnItems = mutableListOf<BillItem>()

    private lateinit var tvPartyNameHeader: TextView
    private lateinit var tvTotalBusiness:   TextView
    private lateinit var tvBillDateHeader:  TextView
    private lateinit var tvNoBills:         TextView

    private lateinit var cardSaleBill:   com.google.android.material.card.MaterialCardView
    private lateinit var cardReturnBill: com.google.android.material.card.MaterialCardView
    private lateinit var cardNetTotal:   com.google.android.material.card.MaterialCardView
    private lateinit var cardActions:    com.google.android.material.card.MaterialCardView

    private lateinit var tvSaleBillNo:      TextView
    private lateinit var tvReturnBillNo:    TextView
    private lateinit var tvSaleTotal:       TextView
    private lateinit var tvReturnTotal:     TextView
    private lateinit var tvNetSaleAmount:   TextView
    private lateinit var tvNetReturnAmount: TextView
    private lateinit var tvNetPayable:      TextView
    private lateinit var rowNetReturn:      LinearLayout

    private lateinit var rvSaleItems:   RecyclerView
    private lateinit var rvReturnItems: RecyclerView

    private lateinit var btnEditSale:   MaterialButton
    private lateinit var btnEditReturn: MaterialButton
    private lateinit var btnWhatsApp:   MaterialButton
    private lateinit var btnPrint:      MaterialButton
    private lateinit var btnBoth:       MaterialButton

    private lateinit var saleAdapter:   PartyBillItemsAdapter
    private lateinit var returnAdapter: PartyBillItemsAdapter

    private var saleEditMode   = false
    private var returnEditMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_party_bills)

        partyId   = intent.getStringExtra("partyId")   ?: ""
        partyName = intent.getStringExtra("partyName")  ?: ""
        marko     = intent.getStringExtra("marko")      ?: ""
        mobile    = intent.getStringExtra("mobile")     ?: ""
        mobile2   = intent.getStringExtra("mobile2")    ?: ""
        buyerType = intent.getStringExtra("buyerType")  ?: ""
        date      = intent.getStringExtra("date")
            ?: SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        toolbar.title = partyName
        toolbar.setNavigationOnClickListener { finish() }

        bindViews()
        setupRecyclerViews()
        setupActionButtons()

        tvPartyNameHeader.text = partyName
        tvBillDateHeader.text  = formatDateDisplay(date)

        loadBills()
    }

    private fun bindViews() {
        tvPartyNameHeader = findViewById(R.id.tvPartyNameHeader)
        tvTotalBusiness   = findViewById(R.id.tvTotalBusiness)
        tvBillDateHeader  = findViewById(R.id.tvBillDateHeader)
        tvNoBills         = findViewById(R.id.tvNoBills)

        cardSaleBill   = findViewById(R.id.cardSaleBill)
        cardReturnBill = findViewById(R.id.cardReturnBill)
        cardNetTotal   = findViewById(R.id.cardNetTotal)
        cardActions    = findViewById(R.id.cardActions)

        tvSaleBillNo      = findViewById(R.id.tvSaleBillNo)
        tvReturnBillNo    = findViewById(R.id.tvReturnBillNo)
        tvSaleTotal       = findViewById(R.id.tvSaleTotal)
        tvReturnTotal     = findViewById(R.id.tvReturnTotal)
        tvNetSaleAmount   = findViewById(R.id.tvNetSaleAmount)
        tvNetReturnAmount = findViewById(R.id.tvNetReturnAmount)
        tvNetPayable      = findViewById(R.id.tvNetPayable)
        rowNetReturn      = findViewById(R.id.rowNetReturn)

        rvSaleItems   = findViewById(R.id.rvSaleItems)
        rvReturnItems = findViewById(R.id.rvReturnItems)

        btnEditSale   = findViewById(R.id.btnEditSale)
        btnEditReturn = findViewById(R.id.btnEditReturn)
        btnWhatsApp   = findViewById(R.id.btnWhatsApp)
        btnPrint      = findViewById(R.id.btnPrint)
        btnBoth       = findViewById(R.id.btnBoth)
    }

    private fun setupRecyclerViews() {
        saleAdapter = PartyBillItemsAdapter(
            items        = saleItems,
            isEditMode   = { saleEditMode },
            accentColor  = "#000000",
            onQtyChanged = { refreshTotals() }
        )
        rvSaleItems.layoutManager            = LinearLayoutManager(this)
        rvSaleItems.adapter                  = saleAdapter
        rvSaleItems.isNestedScrollingEnabled = false

        returnAdapter = PartyBillItemsAdapter(
            items        = returnItems,
            isEditMode   = { returnEditMode },
            accentColor  = "#000000",
            onQtyChanged = { refreshTotals() }
        )
        rvReturnItems.layoutManager            = LinearLayoutManager(this)
        rvReturnItems.adapter                  = returnAdapter
        rvReturnItems.isNestedScrollingEnabled = false
    }

    private fun setupActionButtons() {
        btnEditSale.setOnClickListener {
            if (!saleEditMode) {
                saleEditMode = true
                btnEditSale.text = "💾 Save"
                saleAdapter.notifyDataSetChanged()
            } else { saveSaleEdits() }
        }

        btnEditReturn.setOnClickListener {
            if (!returnEditMode) {
                returnEditMode = true
                btnEditReturn.text = "💾 Save"
                returnAdapter.notifyDataSetChanged()
            } else { saveReturnEdits() }
        }

        btnWhatsApp.setOnClickListener {
            val bill = saleBillDoc ?: return@setOnClickListener
            shareOnWhatsApp(bill)
        }

        btnPrint.setOnClickListener {
            val bill = saleBillDoc ?: return@setOnClickListener
            printBill(bill)
        }

        btnBoth.setOnClickListener {
            val bill = saleBillDoc ?: return@setOnClickListener
            shareOnWhatsApp(bill)
            printBill(bill)
        }
    }

    // ── LOAD BILLS ────────────────────────────────────────────────────────────
    private fun loadBills() {
        db.collection(AppConstants.COLLECTION_MATERIAL_BILLS)
            .whereEqualTo("partyId",   partyId)
            .whereEqualTo("todayDate", date)
            .get()
            .addOnSuccessListener { snap ->
                saleBillDoc = null
                returnBillDocs.clear()
                snap.documents.forEach { doc ->
                    val txType  = doc.getString("transactionType") ?: "SALE"
                    val billDoc = docToBillDoc(doc)
                    when (txType) {
                        "SALE"   -> {
                            val ex = saleBillDoc
                            if (ex == null || billDoc.billNo > ex.billNo) saleBillDoc = billDoc
                        }
                        "RETURN" -> returnBillDocs.add(billDoc)
                    }
                }

                // ── Populate all extra fields from the sale bill doc ──────────
                saleBillDoc?.let { bill ->
                    if (bill.partyMobile.isNotBlank())     mobile           = bill.partyMobile
                    if (bill.partyMobile2.isNotBlank())    mobile2          = bill.partyMobile2
                    vehicleNo        = bill.vehicleNo
                    driverMobile     = bill.driverMobile
                    supervisorName   = bill.supervisorName
                    supervisorMobile = bill.supervisorMobile
                    thekedarName     = bill.thekedarName
                    thekedarMobile   = bill.thekedarMobile
                    packerName       = bill.packerName
                    packerMobile     = bill.packerMobile
                }

                buildWorkingLists()
                renderUI()
            }
            .addOnFailureListener {
                Snackbar.make(rvSaleItems, "Error: ${it.message}", Snackbar.LENGTH_LONG).show()
            }
    }

    // ── MAP FIRESTORE DOC → BillDoc ───────────────────────────────────────────
    private fun docToBillDoc(doc: com.google.firebase.firestore.DocumentSnapshot): BillDoc {
        @Suppress("UNCHECKED_CAST")
        val itemMaps = doc.get("items") as? List<Map<String, Any>> ?: emptyList()
        val items = itemMaps.map { m ->
            BillItem(
                materialId   = m["materialId"]   as? String ?: "",
                materialName = m["materialName"] as? String ?: "",
                unit         = m["unit"]         as? String ?: "",
                pricePerUnit = (m["pricePerUnit"] as? Number)?.toDouble() ?: 0.0,
                gstPercent   = (m["gstPercent"]  as? Number)?.toDouble() ?: 0.0,
                quantity     = (m["quantity"]    as? Number)?.toDouble() ?: 0.0,
                baseAmount   = (m["baseAmount"]  as? Number)?.toDouble() ?: 0.0,
                gstAmount    = (m["gstAmount"]   as? Number)?.toDouble() ?: 0.0,
                totalAmount  = (m["totalAmount"] as? Number)?.toDouble() ?: 0.0
            )
        }
        return BillDoc(
            billId           = doc.id,
            billNo           = doc.getString("billNo")           ?: doc.id,
            thekedarName     = doc.getString("thekedarName")     ?: "",
            thekedarMobile   = doc.getString("thekedarMobile")   ?: "",
            packerName       = doc.getString("packerName")       ?: "",
            packerMobile     = doc.getString("packerMobile")     ?: "",
            partyId          = doc.getString("partyId")          ?: "",
            partyName        = doc.getString("partyName")        ?: partyName,
            partyMobile      = doc.getString("partyMobile")      ?: mobile,
            partyMobile2     = doc.getString("partyMobile2")     ?: mobile2,
            marko            = doc.getString("marko")            ?: marko,
            vehicleNo        = doc.getString("vehicleNo")        ?: "",
            driverMobile     = doc.getString("driverMobile")     ?: "",
            supervisorName   = doc.getString("supervisorName")   ?: "",
            supervisorMobile = doc.getString("supervisorMobile") ?: "",
            items            = items,
            subTotal         = doc.getDouble("subTotal")         ?: 0.0,
            totalGst         = doc.getDouble("totalGst")         ?: 0.0,
            grandTotal       = doc.getDouble("grandTotal")       ?: 0.0,
            dateString       = doc.getString("dateString")       ?: date,
            transactionType  = doc.getString("transactionType")  ?: "SALE"
        )
    }

    private fun buildWorkingLists() {
        saleItems.clear(); returnItems.clear()
        saleBillDoc?.items?.forEach { saleItems.add(it.copy()) }
        val rMap = mutableMapOf<String, BillItem>()
        returnBillDocs.forEach { doc ->
            doc.items.forEach { item ->
                val prev = rMap[item.materialId]
                if (prev == null) rMap[item.materialId] = item.copy()
                else rMap[item.materialId] = prev.copy(
                    quantity    = prev.quantity    + item.quantity,
                    baseAmount  = prev.baseAmount  + item.baseAmount,
                    gstAmount   = prev.gstAmount   + item.gstAmount,
                    totalAmount = prev.totalAmount + item.totalAmount
                )
            }
        }
        returnItems.addAll(rMap.values)
    }

    private fun renderUI() {
        val hasSale    = saleBillDoc != null && saleItems.isNotEmpty()
        val returnTotal = returnItems.sumOf { it.totalAmount }
        val hasReturn  = returnBillDocs.isNotEmpty() && returnItems.isNotEmpty() && returnTotal > 0.0

        if (!hasSale && !hasReturn) {
            tvNoBills.visibility      = View.VISIBLE
            cardSaleBill.visibility   = View.GONE
            cardReturnBill.visibility = View.GONE
            cardNetTotal.visibility   = View.GONE
            cardActions.visibility    = View.GONE
            tvTotalBusiness.text = "₹0"
            return
        }
        tvNoBills.visibility = View.GONE

        if (hasSale) {
            cardSaleBill.visibility = View.VISIBLE
            tvSaleBillNo.text = saleBillDoc!!.billNo
            saleAdapter.notifyDataSetChanged()
        } else {
            cardSaleBill.visibility = View.GONE
        }

        if (hasReturn) {
            cardReturnBill.visibility = View.VISIBLE
            tvReturnBillNo.text = returnBillDocs.joinToString(", ") { it.billNo }
            returnAdapter.notifyDataSetChanged()
        } else {
            cardReturnBill.visibility = View.GONE
        }

        cardNetTotal.visibility = View.VISIBLE
        cardActions.visibility  = View.VISIBLE
        refreshTotals()
    }

    private fun refreshTotals() {
        val sG = saleItems.sumOf { it.totalAmount }
        val rG = returnItems.sumOf { it.totalAmount }
        val np = sG - rG

        tvSaleTotal.text     = "₹${formatAmount(sG)}"
        tvReturnTotal.text   = "₹${formatAmount(rG)}"
        tvNetSaleAmount.text = "₹${formatAmount(sG)}"

        if (rG > 0.0) {
            rowNetReturn.visibility = View.VISIBLE
            tvNetReturnAmount.text  = "- ₹${formatAmount(rG)}"
        } else {
            rowNetReturn.visibility = View.GONE
        }

        tvNetPayable.text = "₹${formatAmount(np)}"
        tvTotalBusiness.text = "₹${formatAmount(np)}"
    }

    // ── SAVE SALE EDITS ───────────────────────────────────────────────────────
    private fun saveSaleEdits() {
        val doc = saleBillDoc ?: return
        btnEditSale.isEnabled = false; btnEditSale.text = "Saving…"

        val origQty = doc.items.associate { it.materialId to it.quantity }

        val updated = saleItems
            .filter { it.quantity > 0.0 }
            .map { it ->
                val base = it.pricePerUnit * it.quantity
                val gst  = if (it.gstPercent > 0) base * it.gstPercent / 100.0 else 0.0
                it.copy(baseAmount = base, gstAmount = gst, totalAmount = base + gst)
            }

        val nSub   = updated.sumOf { it.baseAmount }
        val nGst   = updated.sumOf { it.gstAmount }
        val nGrand = updated.sumOf { it.totalAmount }

        data class SD(val id: String, val delta: Double)
        val allIds = (origQty.keys + updated.map { it.materialId }).toSet()
        val deltas = allIds.mapNotNull { id ->
            val newQ = updated.find { it.materialId == id }?.quantity ?: 0.0
            val oldQ = origQty[id] ?: 0.0
            val d    = -(newQ - oldQ)
            if (d != 0.0) SD(id, d) else null
        }

        fun applyDeltas(idx: Int, done: () -> Unit) {
            if (idx >= deltas.size) { done(); return }
            val ref = db.collection(AppConstants.COLLECTION_MATERIAL_DETAILS).document(deltas[idx].id)
            db.runTransaction { t ->
                t.update(ref, "stock",
                    ((t.get(ref).getDouble("stock") ?: 0.0) + deltas[idx].delta).coerceAtLeast(0.0))
            }.addOnSuccessListener { applyDeltas(idx + 1, done) }
                .addOnFailureListener { applyDeltas(idx + 1, done) }
        }

        applyDeltas(0) {
            db.collection(AppConstants.COLLECTION_MATERIAL_BILLS).document(doc.billId)
                .update(mapOf(
                    "items"       to updated.map { it.toMap() },
                    "subTotal"    to nSub,
                    "totalGst"    to nGst,
                    "grandTotal"  to nGrand,
                    "lastUpdated" to System.currentTimeMillis()
                ))
                .addOnSuccessListener {
                    saleItems.clear()
                    saleItems.addAll(updated)
                    saleBillDoc = saleBillDoc!!.copy(
                        items = updated, subTotal = nSub, totalGst = nGst, grandTotal = nGrand
                    )
                    saleEditMode = false
                    btnEditSale.isEnabled = true; btnEditSale.text = "✏ Edit"
                    saleAdapter.notifyDataSetChanged(); refreshTotals()
                    Snackbar.make(rvSaleItems, "✅ Bill saved!", Snackbar.LENGTH_SHORT).show()
                }
                .addOnFailureListener { e ->
                    btnEditSale.isEnabled = true; btnEditSale.text = "💾 Save"
                    Snackbar.make(rvSaleItems, "❌ ${e.message}", Snackbar.LENGTH_LONG).show()
                }
        }
    }

    // ── SAVE RETURN EDITS ─────────────────────────────────────────────────────
    private fun saveReturnEdits() {
        if (returnBillDocs.isEmpty()) return
        btnEditReturn.isEnabled = false; btnEditReturn.text = "Saving…"

        val origQty = mutableMapOf<String, Double>()
        returnBillDocs.forEach { d ->
            d.items.forEach { origQty[it.materialId] = (origQty[it.materialId] ?: 0.0) + it.quantity }
        }

        val updated = returnItems
            .filter { it.quantity > 0.0 }
            .map { it ->
                val base = it.pricePerUnit * it.quantity
                val gst  = if (it.gstPercent > 0) base * it.gstPercent / 100.0 else 0.0
                it.copy(baseAmount = base, gstAmount = gst, totalAmount = base + gst)
            }

        val nSub   = updated.sumOf { it.baseAmount }
        val nGst   = updated.sumOf { it.gstAmount }
        val nGrand = updated.sumOf { it.totalAmount }

        data class SD(val id: String, val delta: Double)
        val allIds = (origQty.keys + updated.map { it.materialId }).toSet()
        val deltas = allIds.mapNotNull { id ->
            val newQ = updated.find { it.materialId == id }?.quantity ?: 0.0
            val oldQ = origQty[id] ?: 0.0
            val d    = newQ - oldQ
            if (d != 0.0) SD(id, d) else null
        }

        fun applyDeltas(idx: Int, done: () -> Unit) {
            if (idx >= deltas.size) { done(); return }
            val ref = db.collection(AppConstants.COLLECTION_MATERIAL_DETAILS).document(deltas[idx].id)
            db.runTransaction { t ->
                t.update(ref, "stock",
                    ((t.get(ref).getDouble("stock") ?: 0.0) + deltas[idx].delta).coerceAtLeast(0.0))
            }.addOnSuccessListener { applyDeltas(idx + 1, done) }
                .addOnFailureListener { applyDeltas(idx + 1, done) }
        }

        applyDeltas(0) {
            db.collection(AppConstants.COLLECTION_MATERIAL_BILLS).document(returnBillDocs[0].billId)
                .update(mapOf(
                    "items"       to updated.map { it.toMap() },
                    "subTotal"    to nSub,
                    "totalGst"    to nGst,
                    "grandTotal"  to nGrand,
                    "lastUpdated" to System.currentTimeMillis()
                ))
                .addOnSuccessListener {
                    returnItems.clear()
                    returnItems.addAll(updated)
                    returnBillDocs[0] = returnBillDocs[0].copy(
                        items = updated, subTotal = nSub, totalGst = nGst, grandTotal = nGrand
                    )
                    returnEditMode = false
                    btnEditReturn.isEnabled = true; btnEditReturn.text = "✏ Edit"
                    returnAdapter.notifyDataSetChanged(); refreshTotals()
                    Snackbar.make(rvSaleItems, "✅ Return saved!", Snackbar.LENGTH_SHORT).show()
                }
                .addOnFailureListener { e ->
                    btnEditReturn.isEnabled = true; btnEditReturn.text = "💾 Save"
                    Snackbar.make(rvSaleItems, "❌ ${e.message}", Snackbar.LENGTH_LONG).show()
                }
        }
    }

    // ── PDF GENERATION ────────────────────────────────────────────────────────
    private fun generateBillPdf(bill: BillDoc): File {
        val W   = 595
        val H   = 842
        val pdf = PdfDocument()

        fun p(size: Float, bold: Boolean = false, color: Int = Color.BLACK, align: Paint.Align = Paint.Align.LEFT) =
            Paint().apply {
                typeface  = if (bold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT
                textSize  = size; this.color = color; textAlign = align; isAntiAlias = true
            }
        fun line(w: Float, color: Int = Color.BLACK) =
            Paint().apply { this.color = color; strokeWidth = w; style = Paint.Style.STROKE; isAntiAlias = true }
        fun fill(color: Int) =
            Paint().apply { this.color = color; style = Paint.Style.FILL }

        val bold10  = p(10f, true)
        val reg10   = p(10f)
        val reg9    = p(9f)

        val ctr18B = p(18f, true,  align = Paint.Align.CENTER)
        val ctr14B = p(14f, true,  align = Paint.Align.CENTER)
        val ctr10  = p(10f,        align = Paint.Align.CENTER)
        val ctr9   = p(9f,         align = Paint.Align.CENTER)
        val ctr9B  = p(9f,  true,  align = Paint.Align.CENTER)

        val right9B     = p(9f,  true,  align = Paint.Align.RIGHT)
        val netPayLabel = p(11f, true, Color.BLACK)
        val netPayValue = p(11f, true, Color.BLACK, Paint.Align.RIGHT)

        val thick  = line(1.8f)
        val mid    = line(0.9f)
        val ltGray = line(0.5f, Color.LTGRAY)

        val MG  = 28f
        val PAD = 5f
        val cW  = W.toFloat() - 2f * MG

        val xL  = MG
        val xQ  = xL + cW * 0.40f
        val xR  = xQ + cW * 0.13f
        val xG  = xR + cW * 0.13f
        val xA  = xG + cW * 0.10f
        val xBR = W.toFloat() - MG

        val cxQ = (xQ + xR) / 2f
        val cxR = (xR + xG) / 2f
        val cxG = (xG + xA) / 2f
        val cxA = (xA + xBR) / 2f

        val ROW_H  = 17f
        val HDR_H  = 20f
        val PER_PG = 18

        fun drawVerts(c: android.graphics.Canvas, y1: Float, y2: Float) {
            c.drawLine(xQ, y1, xQ, y2, mid)
            c.drawLine(xR, y1, xR, y2, mid)
            c.drawLine(xG, y1, xG, y2, mid)
            c.drawLine(xA, y1, xA, y2, mid)
        }

        fun drawHeader(c: android.graphics.Canvas, topLineY: Float, itemLabel: String = "ITEM"): Float {
            val botY = topLineY + HDR_H
            c.drawRect(xL, topLineY, xBR, botY, fill(Color.parseColor("#DDDDDD")))
            drawVerts(c, topLineY, botY)
            val tY = topLineY + HDR_H * 0.68f
            c.drawText(itemLabel, xL + PAD, tY, ctr9B.apply { textAlign = Paint.Align.LEFT })
            c.drawText("QTY",    cxQ, tY, ctr9B.apply { textAlign = Paint.Align.CENTER })
            c.drawText("RATE",   cxR, tY, ctr9B)
            c.drawText("GST%",   cxG, tY, ctr9B)
            c.drawText("AMOUNT", cxA, tY, ctr9B)
            c.drawLine(xL, botY, xBR, botY, thick)
            return botY
        }

        fun drawRow(c: android.graphics.Canvas, y: Float, item: BillItem, idx: Int): Float {
            val bot = y + ROW_H
            val tY  = y + ROW_H * 0.68f
            if (idx % 2 == 1) c.drawRect(xL, y, xBR, bot, fill(Color.parseColor("#F5F5F5")))
            c.drawText(item.materialName,                          xL + PAD, tY, reg9)
            c.drawText("${formatQty(item.quantity)} ${item.unit}", cxQ,       tY, ctr9)
            c.drawText(formatAmount(item.pricePerUnit),            cxR,       tY, ctr9)
            c.drawText(if (item.gstPercent > 0) "${formatQty(item.gstPercent)}%" else "-", cxG, tY, ctr9)
            c.drawText(formatAmount(item.totalAmount),             cxA,       tY, ctr9)
            c.drawLine(xL, bot, xBR, bot, ltGray)
            drawVerts(c, y, bot)
            return bot
        }

        // ── Draw one info row, returns new y (skips if value is blank) ─────────
        fun drawInfoRow(
            c: android.graphics.Canvas,
            label: String, value: String,
            x: Float, y: Float,
            labelWidth: Float = 90f
        ): Float {
            if (value.isBlank()) return y
            c.drawText("$label :", x, y + 11f, bold10)
            c.drawText(value, x + labelWidth, y + 11f, reg10)
            return y + 14f
        }

        val returnTotal = returnItems.sumOf { it.totalAmount }
        val showReturn  = returnTotal > 0.0
        val saleGrand   = saleItems.sumOf { it.totalAmount }
        val netPayable  = saleGrand - returnTotal

        val isCustomerBill = buyerType.equals("CUSTOMER", ignoreCase = true)
        val totalPages     = maxOf(1, Math.ceil(saleItems.size.toDouble() / PER_PG).toInt())

        for (pg in 0 until totalPages) {
            val page   = pdf.startPage(PdfDocument.PageInfo.Builder(W, H, pg + 1).create())
            val canvas = page.canvas
            var y      = 0f

            canvas.drawRect(xL, 10f, xBR, H.toFloat() - 10f, line(0.6f).apply { style = Paint.Style.STROKE })
            y = 26f

            canvas.drawText("GM AGRO", W / 2f, y + 16f, ctr18B);                                               y += 22f
            canvas.drawText("Halvad, Morbi District, Gujarat", W / 2f, y + 10f, ctr10);                        y += 13f
            canvas.drawText("Ph: 9876543210  |  GST: 24XXXXX0000X1Z5", W / 2f, y + 9f, ctr9);                 y += 15f
            canvas.drawLine(xL, y, xBR, y, thick);                                                              y += 8f
            canvas.drawText("MATERIAL BILL", W / 2f, y + 12f, ctr14B);                                         y += 18f
            if (totalPages > 1) { canvas.drawText("Page ${pg + 1} / $totalPages", W / 2f, y + 9f, ctr9);      y += 12f }
            canvas.drawLine(xL, y, xBR, y, thick);                                                              y += 10f

            // ── BILL HEADER INFO ───────────────────────────────────────────────
            val infoTop = y
            val midX    = xL + cW * 0.50f + 8f

            if (isCustomerBill) {
                // ── CUSTOMER BILL ──────────────────────────────────────────────
                // Shows: Customer Name, Customer Mobile, Vehicle No,
                //        Driver Mobile, Supervisor Name, Supervisor Mobile,
                //        Thekedar Name, Thekedar Mobile, Packer Name, Packer Mobile
                y = drawInfoRow(canvas, "Customer Name",   bill.partyName,                              xL + PAD, y)
                y = drawInfoRow(canvas, "Customer Mobile", bill.partyMobile,                             xL + PAD, y)
                y = drawInfoRow(canvas, "Vehicle No",      bill.vehicleNo.ifBlank { vehicleNo },         xL + PAD, y)
                y = drawInfoRow(canvas, "Driver Mobile",   bill.driverMobile.ifBlank { driverMobile },   xL + PAD, y)
                y = drawInfoRow(canvas, "Supervisor Name", bill.supervisorName.ifBlank { supervisorName }, xL + PAD, y)
                y = drawInfoRow(canvas, "Supervisor Mob",  bill.supervisorMobile.ifBlank { supervisorMobile }, xL + PAD, y)
                y = drawInfoRow(canvas, "Thekedar Name",   bill.thekedarName.ifBlank { thekedarName },   xL + PAD, y)
                y = drawInfoRow(canvas, "Thekedar Mobile", bill.thekedarMobile.ifBlank { thekedarMobile }, xL + PAD, y)
                y = drawInfoRow(canvas, "Packer Name",     bill.packerName.ifBlank { packerName },       xL + PAD, y)
                y = drawInfoRow(canvas, "Packer Mobile",   bill.packerMobile.ifBlank { packerMobile },   xL + PAD, y)

            } else {
                // ── PARTY BILL ─────────────────────────────────────────────────
                // Shows: Party Name, Marko (if set), Mobile No,
                //        Thekedar Name, Thekedar Mobile, Packer Name, Packer Mobile
                // NOTE: Vehicle No is intentionally NOT shown for party bills.
                y = drawInfoRow(canvas, "Party Name",      bill.partyName,                              xL + PAD, y)
                if (bill.marko.isNotBlank())
                    y = drawInfoRow(canvas, "Marko",       bill.marko,                                  xL + PAD, y)
                y = drawInfoRow(canvas, "Mobile No",       bill.partyMobile,                             xL + PAD, y)
                y = drawInfoRow(canvas, "Thekedar Name",   bill.thekedarName.ifBlank { thekedarName },   xL + PAD, y)
                y = drawInfoRow(canvas, "Thekedar Mobile", bill.thekedarMobile.ifBlank { thekedarMobile }, xL + PAD, y)
                y = drawInfoRow(canvas, "Packer Name",     bill.packerName.ifBlank { packerName },       xL + PAD, y)
                y = drawInfoRow(canvas, "Packer Mobile",   bill.packerMobile.ifBlank { packerMobile },   xL + PAD, y)
            }

            // Right column — always at fixed infoTop position
            canvas.drawText("Bill No : ${bill.billNo}",     midX, infoTop + 11f, bold10)
            canvas.drawText("Date    : ${bill.dateString}", midX, infoTop + 25f, bold10)

            canvas.drawLine(xL, y, xBR, y, thick);                                                              y += 4f
            y = drawHeader(canvas, y, "ITEM")

            val pageItems = saleItems.drop(pg * PER_PG).take(PER_PG)
            pageItems.forEachIndexed { idx, item -> y = drawRow(canvas, y, item, idx) }

            if (pg == totalPages - 1) {
                val fillerCount = PER_PG - pageItems.size
                repeat(fillerCount) { _ ->
                    val rowTop = y; y += ROW_H
                    canvas.drawLine(xL, y, xBR, y, ltGray)
                    drawVerts(canvas, rowTop, y)
                }
            }

            canvas.drawLine(xL, y, xBR, y, thick);                                                              y += 4f
            canvas.drawText("Sale Total :", xA + PAD, y + 10f, p(9f, true))
            canvas.drawText(formatAmount(saleGrand), xBR - PAD, y + 10f, right9B);                             y += 16f

            // ── RETURN TABLE (last page, if return > 0) ────────────────────────
            if (pg == totalPages - 1 && showReturn) {
                canvas.drawLine(xL, y, xBR, y, thick);                                                          y += 4f
                canvas.drawRect(xL, y, xBR, y + 16f, fill(Color.parseColor("#EEEEEE")))
                canvas.drawText("↩  RETURN ITEMS", W / 2f, y + 11f, p(10f, true, align = Paint.Align.CENTER))
                canvas.drawLine(xL, y + 16f, xBR, y + 16f, mid)
                y += 16f
                canvas.drawLine(xL, y, xBR, y, thick); y += 1f
                y = drawHeader(canvas, y, "ITEM")
                returnItems.forEachIndexed { idx, item -> y = drawRow(canvas, y, item, idx) }
                canvas.drawLine(xL, y, xBR, y, thick);                                                          y += 4f
                canvas.drawText("Return Total :", xA + PAD, y + 10f, p(9f, true))
                canvas.drawText(formatAmount(returnTotal), xBR - PAD, y + 10f, right9B);                       y += 16f
            }

            // ── NET PAYABLE (last page only) ───────────────────────────────────
            if (pg == totalPages - 1) {
                canvas.drawLine(xL, y, xBR, y, thick); y += 4f
                canvas.drawText("NET PAYABLE", xL + PAD, y + 14f, netPayLabel)
                canvas.drawText(formatAmount(netPayable), xBR - PAD, y + 14f, netPayValue)
                y += 20f
                canvas.drawLine(xL, y, xBR, y, thick); y += 6f
            }

            pdf.finishPage(page)
        }

        val ts       = SimpleDateFormat("dd-MM-yyyy_HH-mm", Locale.getDefault()).format(Date())
        val safeName = partyName.replace(Regex("[^A-Za-z0-9_\\-]"), "_")
        val dir      = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: filesDir
        dir.mkdirs()
        val file = File(dir, "${safeName}_${ts}.pdf")
        pdf.writeTo(FileOutputStream(file))
        pdf.close()
        return file
    }

    // ── WHATSAPP SHARE ────────────────────────────────────────────────────────
    /**
     * Routing logic (NO contact picker shown — chat opens automatically):
     *
     *   PARTY bill:
     *     1. partyMobile (from Firestore)
     *     2. partyMobile2 (from Firestore)
     *     3. OWNER_MOBILE (9313100840)
     *
     *   CUSTOMER bill:
     *     1. partyMobile (from Firestore)
     *     2. OWNER_MOBILE (9313100840)
     */
    private fun shareOnWhatsApp(bill: BillDoc) {
        val file = try { generateBillPdf(bill) } catch (e: Exception) {
            Snackbar.make(rvSaleItems, "PDF error: ${e.message}", Snackbar.LENGTH_LONG).show(); return
        }
        val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)

        val targetPhone: String = if (buyerType.equals("CUSTOMER", ignoreCase = true)) {
            // CUSTOMER: partyMobile → owner
            val mob = bill.partyMobile.trim().replace(" ", "").replace("-", "")
            mob.ifBlank { OWNER_MOBILE }
        } else {
            // PARTY: partyMobile → partyMobile2 → owner
            val mob1 = bill.partyMobile.trim().replace(" ", "").replace("-", "")
            if (mob1.isNotBlank()) mob1 else {
                val mob2 = bill.partyMobile2.trim().replace(" ", "").replace("-", "")
                mob2.ifBlank { OWNER_MOBILE }
            }
        }

        sendWhatsAppDirect(uri, targetPhone)
    }

    /**
     * Opens WhatsApp directly to [mobile] with the PDF.
     * Chat window opens immediately — no contact picker.
     * Falls back to generic share if WhatsApp is not installed.
     */
    private fun sendWhatsAppDirect(uri: android.net.Uri, mobile: String) {
        // Ensure E.164 format without leading '+' for the JID
        val digits = mobile.trimStart('+').replace(" ", "").replace("-", "")
        val e164   = if (digits.startsWith("91") && digits.length > 10) digits else "91$digits"

        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            // JID tells WhatsApp which chat to open — no chooser dialog appears
            putExtra("jid", "$e164@s.whatsapp.net")
            `package` = "com.whatsapp"
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            // WhatsApp not installed — fallback to system share sheet
            startActivity(android.content.Intent.createChooser(
                android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }, "Share Bill via…"
            ))
        }
    }

    private fun printBill(bill: BillDoc) {
        val file = try { generateBillPdf(bill) } catch (e: Exception) {
            Snackbar.make(rvSaleItems, "PDF error: ${e.message}", Snackbar.LENGTH_LONG).show(); return
        }
        val pm = getSystemService(PRINT_SERVICE) as PrintManager
        try {
            pm.print("GMAgro_${bill.billNo}", PdfPrintAdapter(this, file),
                PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setResolution(PrintAttributes.Resolution("pdf", "pdf", 300, 300))
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS).build())
        } catch (e: Exception) {
            Snackbar.make(rvSaleItems, "Print error: ${e.message}", Snackbar.LENGTH_LONG).show()
        }
    }

    private fun formatDateDisplay(d: String): String = try {
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
            .format(SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).parse(d)!!)
    } catch (_: Exception) { d }
}

// ─────────────────────────────────────────────────────────────────────────────
// BillDoc — full model with all party + customer fields
// ─────────────────────────────────────────────────────────────────────────────
data class BillDoc(
    val billId:           String        = "",
    val billNo:           String        = "",
    // ── Party bill fields ─────────────────────────────────────────────────────
    val thekedarName:     String        = "",
    val thekedarMobile:   String        = "",
    val packerName:       String        = "",
    val packerMobile:     String        = "",
    val partyId:          String        = "",
    val partyName:        String        = "",
    val partyMobile:      String        = "",   // primary mobile (party or customer)
    val partyMobile2:     String        = "",   // secondary mobile (party bills only)
    val marko:            String        = "",
    // ── Customer bill extra fields ────────────────────────────────────────────
    val vehicleNo:        String        = "",
    val driverMobile:     String        = "",
    val supervisorName:   String        = "",
    val supervisorMobile: String        = "",
    // ── Common ───────────────────────────────────────────────────────────────
    val items:            List<BillItem> = emptyList(),
    val subTotal:         Double        = 0.0,
    val totalGst:         Double        = 0.0,
    val grandTotal:       Double        = 0.0,
    val dateString:       String        = "",
    val transactionType:  String        = "SALE"
)

// ─────────────────────────────────────────────────────────────────────────────
// PartyBillItemsAdapter (unchanged)
// ─────────────────────────────────────────────────────────────────────────────
class PartyBillItemsAdapter(
    private val items:        MutableList<BillItem>,
    private val isEditMode:   () -> Boolean,
    private val accentColor:  String,
    private val onQtyChanged: () -> Unit
) : RecyclerView.Adapter<PartyBillItemsAdapter.VH>() {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvName:  TextView = v.findViewById(R.id.tvPbItemName)
        val tvQty:   TextView = v.findViewById(R.id.tvPbItemQty)
        val etQty:   EditText = v.findViewById(R.id.etPbItemQty)
        val tvUnit:  TextView = v.findViewById(R.id.tvPbItemUnit)
        val tvTotal: TextView = v.findViewById(R.id.tvPbItemTotal)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_party_bill_row, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item     = items[position]
        val editMode = isEditMode()

        holder.tvName.text = item.materialName
        holder.tvUnit.text = item.unit

        (holder.etQty.tag as? TextWatcher)?.let { holder.etQty.removeTextChangedListener(it) }
        holder.etQty.tag = null

        if (editMode) {
            holder.tvQty.visibility = View.GONE
            holder.etQty.visibility = View.VISIBLE
            holder.etQty.setText(formatQty(item.quantity))
            holder.etQty.setTextColor(Color.parseColor(accentColor))

            val watcher = object : TextWatcher {
                override fun afterTextChanged(s: Editable?) {
                    val pos = holder.getAdapterPosition()
                    if (pos < 0 || pos >= items.size) return
                    val cur  = items[pos]
                    val q    = s.toString().toDoubleOrNull() ?: 0.0
                    val base = cur.pricePerUnit * q
                    val gst  = if (cur.gstPercent > 0) base * cur.gstPercent / 100.0 else 0.0
                    items[pos] = cur.copy(quantity = q, baseAmount = base, gstAmount = gst, totalAmount = base + gst)
                    holder.tvTotal.text = "₹${formatAmount(base + gst)}"
                    onQtyChanged()
                }
                override fun beforeTextChanged(s: CharSequence?, i: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, i: Int, b: Int, c: Int) {}
            }
            holder.etQty.tag = watcher
            holder.etQty.addTextChangedListener(watcher)
        } else {
            holder.tvQty.visibility = View.VISIBLE
            holder.etQty.visibility = View.GONE
            holder.tvQty.text       = formatQty(item.quantity)
        }

        holder.tvTotal.text = "₹${formatAmount(item.totalAmount)}"
        holder.tvTotal.setTextColor(Color.parseColor(accentColor))
    }

    override fun getItemCount() = items.size
}