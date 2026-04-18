package com.gmfruits.materialgmfruits

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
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
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*
import android.content.Context
import android.view.inputmethod.InputMethodManager

class PartyBillsActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    private var partyId   = ""
    private var partyName = ""
    private var marko     = ""
    private var mobile    = ""
    private var date      = ""

    // Bills loaded from Firestore for this party + date
    private val bills = mutableListOf<BillDoc>()

    private lateinit var rvBills:         RecyclerView
    private lateinit var tvPartyHeader:   TextView
    private lateinit var tvTotalBusiness: TextView
    private lateinit var tvBillDate:      TextView
    private lateinit var tvNoBills:       TextView
    private lateinit var billsAdapter:    PartyBillsAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_party_bills)

        partyId   = intent.getStringExtra("partyId")   ?: ""
        partyName = intent.getStringExtra("partyName")  ?: ""
        marko     = intent.getStringExtra("marko")      ?: ""
        mobile    = intent.getStringExtra("mobile")     ?: ""
        date      = intent.getStringExtra("date")       ?: SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        toolbar.title = partyName
        toolbar.setNavigationOnClickListener { finish() }

        tvPartyHeader   = findViewById(R.id.tvPartyNameHeader)
        tvTotalBusiness = findViewById(R.id.tvTotalBusiness)
        tvBillDate      = findViewById(R.id.tvBillDateHeader)
        tvNoBills       = findViewById(R.id.tvNoBills)
        rvBills         = findViewById(R.id.rvPartyBills)

        tvPartyHeader.text = partyName
        tvBillDate.text    = formatDateDisplay(date)

        billsAdapter = PartyBillsAdapter(bills,
            onEdit       = { bill -> showEditBillDialog(bill) },
            onWhatsApp   = { bill -> shareOnWhatsApp(bill) },
            onPrint      = { bill -> printBill(bill) },
            onBoth       = { bill -> shareOnWhatsApp(bill); printBill(bill) }
        )

        rvBills.layoutManager = LinearLayoutManager(this)
        rvBills.adapter = billsAdapter

        loadBills()
    }

    private fun formatDateDisplay(d: String): String {
        return try {
            val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
            val out = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
            out.format(sdf.parse(d)!!)
        } catch (e: Exception) { d }
    }

    // ── LOAD BILLS ────────────────────────────────────────────────────────────
    private fun loadBills() {
        db.collection(AppConstants.COLLECTION_MATERIAL_BILLS)
            .whereEqualTo("partyId",   partyId)
            .whereEqualTo("todayDate", date)
            .get()
            .addOnSuccessListener { snap ->
                bills.clear()
                snap.documents.forEach { doc ->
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
                    bills.add(BillDoc(
                        billId          = doc.id,
                        billNo          = doc.getString("billNo")          ?: doc.id,
                        thekedarName    = doc.getString("thekedarName")    ?: "",
                        partyId         = doc.getString("partyId")         ?: "",
                        partyName       = doc.getString("partyName")       ?: partyName,
                        partyMobile     = doc.getString("partyMobile")     ?: mobile,
                        marko           = doc.getString("marko")           ?: marko,
                        items           = items,
                        subTotal        = doc.getDouble("subTotal")        ?: 0.0,
                        totalGst        = doc.getDouble("totalGst")        ?: 0.0,
                        grandTotal      = doc.getDouble("grandTotal")      ?: 0.0,
                        dateString      = doc.getString("dateString")      ?: date,
                        transactionType = doc.getString("transactionType") ?: "SALE"
                    ))
                }
                // Sort by timestamp desc
                bills.sortByDescending { it.billNo }

                val total = bills.sumOf { it.grandTotal }
                tvTotalBusiness.text = "₹${formatAmount(total)}"
                tvNoBills.visibility = if (bills.isEmpty()) View.VISIBLE else View.GONE

                billsAdapter.notifyDataSetChanged()
            }
    }

    // ── EDIT BILL DIALOG ──────────────────────────────────────────────────────
    private fun showEditBillDialog(bill: BillDoc) {
        val dialog = AlertDialog.Builder(
            this,
            com.google.android.material.R.style.Theme_MaterialComponents_Light_Dialog_Alert
        ).create()

        val view   = LayoutInflater.from(this).inflate(R.layout.dialog_edit_bill, null)
        dialog.setView(view)
        dialog.setCancelable(true)

        val tvTitle    = view.findViewById<TextView>(R.id.tvEditBillTitle)
        val rvItems    = view.findViewById<RecyclerView>(R.id.rvEditItems)
        rvItems.isFocusable = true
        rvItems.isFocusableInTouchMode = true
        rvItems.descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS

        val tvTotal    = view.findViewById<TextView>(R.id.tvEditTotal)
        val btnCancel  = view.findViewById<MaterialButton>(R.id.btnEditCancel)
        val btnSave    = view.findViewById<MaterialButton>(R.id.btnEditSave)

        tvTitle.text = "Edit Bill: ${bill.billNo}"

        // Mutable copy of items for editing
        val editItems = bill.items.map { it.copy() }.toMutableList()

        val editAdapter = EditBillItemsAdapter(editItems) {
            val newTotal = editItems.sumOf { it.totalAmount }
            tvTotal.text = "Total: ₹${formatAmount(newTotal)}"
        }

        rvItems.layoutManager = LinearLayoutManager(this)
        rvItems.adapter = editAdapter

        tvTotal.text = "Total: ₹${formatAmount(bill.grandTotal)}"

        btnCancel.setOnClickListener { dialog.dismiss() }

        btnSave.setOnClickListener {
            val newSub   = editItems.sumOf { it.baseAmount }
            val newGst   = editItems.sumOf { it.gstAmount }
            val newGrand = editItems.sumOf { it.totalAmount }

            btnSave.isEnabled = false
            btnSave.text      = "Saving…"

            db.collection(AppConstants.COLLECTION_MATERIAL_BILLS).document(bill.billId)
                .update(mapOf(
                    "items"       to editItems.map { it.toMap() },
                    "subTotal"    to newSub,
                    "totalGst"    to newGst,
                    "grandTotal"  to newGrand,
                    "lastUpdated" to System.currentTimeMillis()
                ))
                .addOnSuccessListener {
                    Snackbar.make(rvBills, "✅ Bill updated!", Snackbar.LENGTH_SHORT).show()
                    dialog.dismiss()
                    loadBills()
                }
                .addOnFailureListener {
                    Snackbar.make(rvBills, "❌ Update failed: ${it.message}", Snackbar.LENGTH_LONG).show()
                    btnSave.isEnabled = true
                    btnSave.text      = "Save"
                }
        }

        dialog.show()
    }

    // ── PDF GENERATION ────────────────────────────────────────────────────────
    private fun generateBillPdf(bill: BillDoc): File {
        val BILL_WIDTH  = 595  // A4 width  in points (72dpi)
        val PAGE_HEIGHT = 842  // A4 height in points

        val pdfDoc = PdfDocument()

        // ── Helper paints ──
        val bold14 = Paint().apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 14f; color = Color.BLACK; isAntiAlias = true }
        val bold12 = Paint().apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 12f; color = Color.BLACK; isAntiAlias = true }
        val bold11 = Paint().apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 11f; color = Color.BLACK; isAntiAlias = true }
        val bold10 = Paint().apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 10f; color = Color.BLACK; isAntiAlias = true }
        val reg10  = Paint().apply { textSize = 10f; color = Color.BLACK; isAntiAlias = true }
        val reg9   = Paint().apply { textSize = 9f;  color = Color.BLACK; isAntiAlias = true }
        val center14 = Paint().apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 14f; textAlign = Paint.Align.CENTER; color = Color.BLACK; isAntiAlias = true }
        val center18 = Paint().apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 18f; textAlign = Paint.Align.CENTER; color = Color.BLACK; isAntiAlias = true }
        val center10 = Paint().apply { textSize = 10f; textAlign = Paint.Align.CENTER; color = Color.BLACK; isAntiAlias = true }
        val rightBold10 = Paint().apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 10f; textAlign = Paint.Align.RIGHT; color = Color.BLACK; isAntiAlias = true }
        val linePaint = Paint().apply { color = Color.BLACK; strokeWidth = 0.8f; style = Paint.Style.STROKE }
        val thickLine = Paint().apply { color = Color.BLACK; strokeWidth = 1.5f; style = Paint.Style.STROKE }

        val MARGIN = 30f
        val cWidth = BILL_WIDTH - 2 * MARGIN // usable width

        // Column positions (left edge of each column)
        val col0 = MARGIN            // Item name
        val col1 = MARGIN + cWidth * 0.40f  // Qty
        val col2 = MARGIN + cWidth * 0.52f  // Rate
        val col3 = MARGIN + cWidth * 0.65f  // GST %
        val col4 = MARGIN + cWidth * 0.77f  // Amount (right-aligned to MARGIN + cWidth)

        // ── ITEMS PER PAGE logic (split if many items) ──
        val itemsPerPage = 18
        val totalPages   = Math.ceil(bill.items.size.toDouble() / itemsPerPage).toInt().coerceAtLeast(1)

        for (pageIndex in 0 until totalPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(BILL_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
            val page     = pdfDoc.startPage(pageInfo)
            val canvas   = page.canvas

            var y = 0f

            // ──────────────── HEADER BOX ────────────────
            // Outer border
            canvas.drawRect(MARGIN, 10f, BILL_WIDTH - MARGIN.toFloat(), PAGE_HEIGHT - 10f, linePaint)

            y = 30f

            // Company name centred big
            canvas.drawText("GM AGRO", BILL_WIDTH / 2f, y + 14f, center18)
            y += 22f

            canvas.drawText("Halvad, Morbi District, Gujarat", BILL_WIDTH / 2f, y + 10f, center10)
            y += 14f

            canvas.drawText("Ph: 9876543210  |  GST No: 24XXXXX0000X1Z5", BILL_WIDTH / 2f, y + 10f, center10)
            y += 10f

            // Thick separator under header
            canvas.drawLine(MARGIN, y, BILL_WIDTH - MARGIN.toFloat(), y, thickLine)
            y += 10f

            // BILL type label
            val billTypeLabel = when (bill.transactionType) {
                "RETURN" -> "RETURN BILL"
                else     -> "MATERIAL BILL"
            }
            canvas.drawText(billTypeLabel, BILL_WIDTH / 2f, y + 12f, center14)
            y += 16f

            if (totalPages > 1) {
                canvas.drawText("(Page ${pageIndex + 1} of $totalPages)", BILL_WIDTH / 2f, y + 9f, center10)
                y += 13f
            }

            canvas.drawLine(MARGIN, y, BILL_WIDTH - MARGIN.toFloat(), y, thickLine)
            y += 12f

            // ──────────────── PARTY INFO BOX ────────────────
            // Two columns: left = party, right = bill meta
            val midX = MARGIN + cWidth * 0.5f

            // Left column
            canvas.drawText("Party Name :", col0, y + 10f, bold10)
            canvas.drawText(bill.partyName, col0 + 72f, y + 10f, reg10)
            y += 14f

            if (bill.marko.isNotBlank()) {
                canvas.drawText("Marko :", col0, y + 10f, bold10)
                canvas.drawText(bill.marko, col0 + 72f, y + 10f, reg10)
                y += 14f
            }

            if (bill.partyMobile.isNotBlank()) {
                canvas.drawText("Mobile :", col0, y + 10f, bold10)
                canvas.drawText(bill.partyMobile, col0 + 72f, y + 10f, reg10)
                y += 14f
            }

            if (bill.thekedarName.isNotBlank()) {
                canvas.drawText("Thekedar :", col0, y + 10f, bold10)
                canvas.drawText(bill.thekedarName, col0 + 72f, y + 10f, reg10)
                y += 14f
            }

            // Right column (overlay on same y-rows — print from top-right)
            val rightY = 30f + 22f + 14f + 14f + 10f + 10f + 16f + 12f // re-calculate right column start
            val rightCol = BILL_WIDTH - MARGIN.toFloat()
            val rightLabelX = midX + 10f

            val billNoStr   = "Bill No : ${bill.billNo}"
            val dateStr     = "Date    : ${bill.dateString}"
            canvas.drawText(billNoStr, rightLabelX, rightY + 10f, bold10)
            canvas.drawText(dateStr,  rightLabelX, rightY + 24f, bold10)

            canvas.drawLine(MARGIN, y, BILL_WIDTH - MARGIN.toFloat(), y, thickLine)
            y += 10f

            // ──────────────── TABLE HEADER ────────────────
            val tableHeaderY = y
            canvas.drawRect(MARGIN, y, BILL_WIDTH - MARGIN.toFloat(), y + 18f, Paint().apply { color = Color.parseColor("#EEEEEE"); style = Paint.Style.FILL })
            y += 14f

            canvas.drawText("ITEM",     col0 + 2f, y, bold10)
            canvas.drawText("QTY",      col1 + 2f, y, bold10)
            canvas.drawText("RATE",     col2 + 2f, y, bold10)
            canvas.drawText("GST%",     col3 + 2f, y, bold10)
            // Amount right-aligned
            val amtPaint = Paint().apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 10f; textAlign = Paint.Align.RIGHT; color = Color.BLACK; isAntiAlias = true }
            canvas.drawText("AMOUNT",  BILL_WIDTH - MARGIN.toFloat() - 2f, y, amtPaint)
            y += 6f

            canvas.drawLine(MARGIN, y, BILL_WIDTH - MARGIN.toFloat(), y, thickLine)
            y += 8f

            // ──────────────── TABLE ROWS ────────────────
            val pageItems = bill.items.drop(pageIndex * itemsPerPage).take(itemsPerPage)

            pageItems.forEachIndexed { idx, item ->
                val rowY = y + 11f
                // Alternating light rows
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN, y, BILL_WIDTH - MARGIN.toFloat(), y + 15f,
                        Paint().apply { color = Color.parseColor("#F9F9F9"); style = Paint.Style.FILL })
                }

                canvas.drawText(item.materialName, col0 + 2f, rowY, reg10)
                canvas.drawText("${formatQty(item.quantity)} ${item.unit}", col1 + 2f, rowY, reg10)
                canvas.drawText("₹${formatAmount(item.pricePerUnit)}", col2 + 2f, rowY, reg10)
                canvas.drawText(if (item.gstPercent > 0) "${formatQty(item.gstPercent)}%" else "-", col3 + 2f, rowY, reg10)
                canvas.drawText("₹${formatAmount(item.totalAmount)}", BILL_WIDTH - MARGIN.toFloat() - 2f, rowY, amtPaint)

                y += 16f
                canvas.drawLine(MARGIN, y - 1f, BILL_WIDTH - MARGIN.toFloat(), y - 1f, Paint().apply { color = Color.LTGRAY; strokeWidth = 0.5f })
            }

            // Fill remaining rows if less than itemsPerPage (only on last page)
            if (pageIndex == totalPages - 1) {
                val emptyRows = itemsPerPage - pageItems.size
                repeat(emptyRows) {
                    y += 16f
                    canvas.drawLine(MARGIN, y - 1f, BILL_WIDTH - MARGIN.toFloat(), y - 1f,
                        Paint().apply { color = Color.LTGRAY; strokeWidth = 0.5f })
                }
            }

            canvas.drawLine(MARGIN, y, BILL_WIDTH - MARGIN.toFloat(), y, thickLine)
            y += 8f

            // ──────────────── TOTALS (only on last page) ────────────────
            if (pageIndex == totalPages - 1) {
                // Sub total
                if (bill.totalGst > 0) {
                    canvas.drawText("Sub Total :", col2 + 2f, y + 12f, bold10)
                    canvas.drawText("₹${formatAmount(bill.subTotal)}", BILL_WIDTH - MARGIN.toFloat() - 2f, y + 12f, amtPaint)
                    y += 16f

                    canvas.drawText("GST :", col2 + 2f, y + 12f, bold10)
                    canvas.drawText("₹${formatAmount(bill.totalGst)}", BILL_WIDTH - MARGIN.toFloat() - 2f, y + 12f, amtPaint)
                    y += 14f

                    canvas.drawLine(col2, y, BILL_WIDTH - MARGIN.toFloat(), y, thickLine)
                    y += 8f
                }

                // Grand total box
                canvas.drawRect(col2, y, BILL_WIDTH - MARGIN.toFloat(), y + 22f,
                    Paint().apply { color = Color.BLACK; style = Paint.Style.FILL })
                val grandLabelPaint = Paint().apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 11f; color = Color.WHITE; isAntiAlias = true }
                val grandAmtPaint   = Paint().apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 11f; textAlign = Paint.Align.RIGHT; color = Color.WHITE; isAntiAlias = true }
                canvas.drawText("GRAND TOTAL", col2 + 4f, y + 15f, grandLabelPaint)
                canvas.drawText("₹${formatAmount(bill.grandTotal)}", BILL_WIDTH - MARGIN.toFloat() - 4f, y + 15f, grandAmtPaint)
                y += 30f

                // Amount in words
                canvas.drawText("Amount in Words : ${amountToWords(bill.grandTotal)} Rupees Only", col0, y + 10f, reg9)
                y += 20f

                // Footer
                canvas.drawLine(MARGIN, y, BILL_WIDTH - MARGIN.toFloat(), y, thickLine)
                y += 10f

                canvas.drawText("Receiver's Signature", col0, y + 30f, bold10)
                canvas.drawText("For GM Agro", BILL_WIDTH - MARGIN.toFloat(), y + 30f,
                    Paint().apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 10f; textAlign = Paint.Align.RIGHT; color = Color.BLACK; isAntiAlias = true })
                canvas.drawText("Authorised Signatory", BILL_WIDTH - MARGIN.toFloat(), y + 42f,
                    Paint().apply { textSize = 9f; textAlign = Paint.Align.RIGHT; color = Color.BLACK; isAntiAlias = true })

                y += 50f
                canvas.drawLine(MARGIN, y, BILL_WIDTH - MARGIN.toFloat(), y, linePaint)
                canvas.drawText("Thank you for your business!", BILL_WIDTH / 2f, y + 12f, center10)
            }

            pdfDoc.finishPage(page)
        }

        // Save PDF
        val dir = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: filesDir
        dir.mkdirs()
        val file = File(dir, "GMAgro_${bill.billNo}.pdf")
        pdfDoc.writeTo(FileOutputStream(file))
        pdfDoc.close()
        return file
    }

    // ── WHATSAPP SHARE ────────────────────────────────────────────────────────
    private fun shareOnWhatsApp(bill: BillDoc) {
        val mob = bill.partyMobile.trim().replace(" ", "").replace("-", "")

        val file = try {
            generateBillPdf(bill)
        } catch (e: Exception) {
            Snackbar.make(rvBills, "❌ PDF error: ${e.message}", Snackbar.LENGTH_LONG).show()
            return
        }

        val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)

        if (mob.isNotBlank()) {
            // Direct to party's number
            val phone = if (mob.startsWith("+91")) mob else "+91$mob"
            val intent = Intent(Intent.ACTION_SEND).apply {
                type    = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra("jid", "$phone@s.whatsapp.net")
                `package` = "com.whatsapp"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                startActivity(intent)
                return
            } catch (e: Exception) { /* fall through to chooser */ }
        }

        // Fallback: WhatsApp chooser (user selects contact)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type    = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            `package` = "com.whatsapp"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(intent)
        } catch (e: Exception) {
            Snackbar.make(rvBills, "WhatsApp not installed", Snackbar.LENGTH_SHORT).show()
        }
    }

    // ── PRINT ─────────────────────────────────────────────────────────────────
    private fun printBill(bill: BillDoc) {
        val file = try {
            generateBillPdf(bill)
        } catch (e: Exception) {
            Snackbar.make(rvBills, "❌ PDF error: ${e.message}", Snackbar.LENGTH_LONG).show()
            return
        }

        // Use Android print manager with PDF adapter
        val printManager = getSystemService(PRINT_SERVICE) as PrintManager
        val jobName      = "GMAgro_${bill.billNo}"

        try {
            val pdfPrint = PdfPrintAdapter(this, file)
            val attrs    = PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setResolution(PrintAttributes.Resolution("pdf", "pdf", 300, 300))
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build()
            printManager.print(jobName, pdfPrint, attrs)
        } catch (e: Exception) {
            Snackbar.make(rvBills, "❌ Print error: ${e.message}", Snackbar.LENGTH_LONG).show()
        }
    }

    // ── AMOUNT TO WORDS ───────────────────────────────────────────────────────
    private fun amountToWords(amount: Double): String {
        val rupees = amount.toLong()
        val paise  = Math.round((amount - rupees) * 100).toInt()
        val words  = numberToWords(rupees)
        return if (paise > 0) "$words and ${numberToWords(paise.toLong())} Paise" else words
    }

    private fun numberToWords(n: Long): String {
        if (n == 0L) return "Zero"
        val ones   = arrayOf("","One","Two","Three","Four","Five","Six","Seven","Eight","Nine","Ten","Eleven","Twelve","Thirteen","Fourteen","Fifteen","Sixteen","Seventeen","Eighteen","Nineteen")
        val tens   = arrayOf("","","Twenty","Thirty","Forty","Fifty","Sixty","Seventy","Eighty","Ninety")
        fun helper(num: Long): String = when {
            num < 20    -> ones[num.toInt()]
            num < 100   -> tens[(num / 10).toInt()] + if (num % 10 > 0) " " + ones[(num % 10).toInt()] else ""
            num < 1000  -> ones[(num / 100).toInt()] + " Hundred" + if (num % 100 > 0) " " + helper(num % 100) else ""
            num < 100000 -> helper(num / 1000) + " Thousand" + if (num % 1000 > 0) " " + helper(num % 1000) else ""
            num < 10000000 -> helper(num / 100000) + " Lakh" + if (num % 100000 > 0) " " + helper(num % 100000) else ""
            else        -> helper(num / 10000000) + " Crore" + if (num % 10000000 > 0) " " + helper(num % 10000000) else ""
        }
        return helper(n)
    }
}

// ─── Data class for bill document ─────────────────────────────────────────────
data class BillDoc(
    val billId          : String     = "",
    val billNo          : String     = "",
    val thekedarName    : String     = "",
    val partyId         : String     = "",
    val partyName       : String     = "",
    val partyMobile     : String     = "",
    val marko           : String     = "",
    val items           : List<BillItem> = emptyList(),
    val subTotal        : Double     = 0.0,
    val totalGst        : Double     = 0.0,
    val grandTotal      : Double     = 0.0,
    val dateString      : String     = "",
    val transactionType : String     = "SALE"
)

// ─── PartyBillsAdapter ────────────────────────────────────────────────────────
class PartyBillsAdapter(
    private val bills:      List<BillDoc>,
    private val onEdit:     (BillDoc) -> Unit,
    private val onWhatsApp: (BillDoc) -> Unit,
    private val onPrint:    (BillDoc) -> Unit,
    private val onBoth:     (BillDoc) -> Unit
) : RecyclerView.Adapter<PartyBillsAdapter.VH>() {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvBillNo:      TextView      = v.findViewById(R.id.tvBillNoItem)
        val tvDate:        TextView      = v.findViewById(R.id.tvBillDateItem)
        val tvThekedar:    TextView      = v.findViewById(R.id.tvBillThekedar)
        val tvTypeTag:     TextView      = v.findViewById(R.id.tvBillTypeTag)
        val tvTotal:       TextView      = v.findViewById(R.id.tvBillTotalItem)
        val tvItemsSummary:TextView      = v.findViewById(R.id.tvBillItemsSummary)
        val btnEdit:       MaterialButton = v.findViewById(R.id.btnEditBill)
        val btnWhatsApp:   MaterialButton = v.findViewById(R.id.btnWhatsApp)
        val btnPrint:      MaterialButton = v.findViewById(R.id.btnPrint)
        val btnBoth:       MaterialButton = v.findViewById(R.id.btnBoth)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_party_bill_full, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val bill = bills[position]

        holder.tvBillNo.text   = bill.billNo
        holder.tvDate.text     = bill.dateString
        holder.tvThekedar.text = if (bill.thekedarName.isNotBlank()) "Thekedar: ${bill.thekedarName}" else ""

        holder.tvTypeTag.text = bill.transactionType
        holder.tvTypeTag.setBackgroundResource(
            if (bill.transactionType == "RETURN") R.drawable.bg_return_tag else R.drawable.bg_sale_tag
        )

        holder.tvTotal.text = "₹${formatAmount(bill.grandTotal)}"

        val summary = bill.items.joinToString("  •  ") {
            "${it.materialName}: ${formatQty(it.quantity)} ${it.unit}"
        }
        holder.tvItemsSummary.text = summary

        holder.btnEdit.setOnClickListener     { onEdit(bill) }
        holder.btnWhatsApp.setOnClickListener { onWhatsApp(bill) }
        holder.btnPrint.setOnClickListener    { onPrint(bill) }
        holder.btnBoth.setOnClickListener     { onBoth(bill) }


    }

    override fun getItemCount() = bills.size
}

// ─── EditBillItemsAdapter ─────────────────────────────────────────────────────
class EditBillItemsAdapter(
    private val items:       MutableList<BillItem>,
    private val onChanged:   () -> Unit
) : RecyclerView.Adapter<EditBillItemsAdapter.VH>() {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvName:  TextView  = v.findViewById(R.id.tvEditItemName)
        val tvPrice: TextView  = v.findViewById(R.id.tvEditItemPrice)
        val etQty:   EditText  = v.findViewById(R.id.etEditItemQty)
        val tvTotal: TextView  = v.findViewById(R.id.tvEditItemTotal)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_edit_bill_row, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.tvName.text  = item.materialName
        holder.tvPrice.text = "₹${formatAmount(item.pricePerUnit)} / ${item.unit}"

        (holder.etQty.tag as? TextWatcher)?.let { holder.etQty.removeTextChangedListener(it) }
        holder.etQty.setText(formatQty(item.quantity))






        fun recalcAndUpdate(qty: Double) {
            val base  = item.pricePerUnit * qty
            val gst   = if (item.gstPercent > 0) base * item.gstPercent / 100.0 else 0.0
            val total = base + gst
            items[position] = item.copy(
                quantity    = qty,
                baseAmount  = base,
                gstAmount   = gst,
                totalAmount = total
            )
            holder.tvTotal.text = "₹${formatAmount(total)}"
            onChanged()
        }

        recalcAndUpdate(item.quantity)

        val watcher = object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val qty = s.toString().toDoubleOrNull() ?: 0.0
                recalcAndUpdate(qty)
            }
            override fun beforeTextChanged(s: CharSequence?, i: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, i: Int, b: Int, c: Int) {}
        }
        holder.etQty.tag = watcher
        holder.etQty.addTextChangedListener(watcher)
    }

    override fun getItemCount() = items.size
}