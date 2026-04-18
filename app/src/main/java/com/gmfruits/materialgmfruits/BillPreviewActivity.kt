//package com.gmfruits.materialgmfruits
//
//import android.content.Intent
//import android.graphics.pdf.PdfDocument
//import android.os.Bundle
//import android.os.CancellationSignal
//import android.os.ParcelFileDescriptor
//import android.print.*
//import android.view.View
//import android.widget.*
//import androidx.appcompat.app.AppCompatActivity
//import com.google.android.material.button.MaterialButton
//import com.google.firebase.firestore.FirebaseFirestore
//import java.io.FileOutputStream
//
//class BillPreviewActivity : AppCompatActivity() {
//
//    private lateinit var container: LinearLayout
//    private lateinit var btnPrint: MaterialButton
//    private lateinit var btnWhatsapp: MaterialButton
//    private lateinit var btnSave: MaterialButton
//
//    private lateinit var bill: MaterialBill
//    private val db = FirebaseFirestore.getInstance()
//
//    override fun onCreate(savedInstanceState: Bundle?) {
//        super.onCreate(savedInstanceState)
//        setContentView(R.layout.activity_bill_preview)
//
//        container = findViewById(R.id.billContainer)
//        btnPrint = findViewById(R.id.btnPrint)
//        btnWhatsapp = findViewById(R.id.btnWhatsapp)
//        btnSave = findViewById(R.id.btnSave)
//
//        // ✅ FIX SAFE GET
//        bill = intent.getParcelableExtra("bill")!!
//
//        loadBillUI()
//
//        btnPrint.setOnClickListener { printBill() }
//        btnWhatsapp.setOnClickListener { shareWhatsApp() }
//        btnSave.setOnClickListener { saveToFirebase() }
//    }
//
//    private fun loadBillUI() {
//
//        findViewById<TextView>(R.id.tvParty).text = "Party: ${bill.partyName}"
//        findViewById<TextView>(R.id.tvMarko).text = "Marko: ${bill.marko}"
//        findViewById<TextView>(R.id.tvThekedar).text = "Thekedar: ${bill.thekedarName}"
//        findViewById<TextView>(R.id.tvMobile).text = "Mobile: ${bill.partyMobile}"
//
//        findViewById<TextView>(R.id.tvBillNo).text = "Bill No: ${bill.billNo}"
//        findViewById<TextView>(R.id.tvDate).text = bill.dateString
//
//        val table = findViewById<TableLayout>(R.id.tableItems)
//
//        bill.items.forEachIndexed { index, item ->
//
//            val row = TableRow(this)
//
//            fun cell(text: String): TextView {
//                return TextView(this).apply {
//                    setPadding(8, 8, 8, 8)
//                    this.text = text
//                    setBackgroundResource(R.drawable.cell_border)
//                }
//            }
//
//            row.addView(cell("${index + 1}"))
//            row.addView(cell(item.materialName))
//            row.addView(cell(formatQty(item.quantity)))
//            row.addView(cell(formatAmount(item.pricePerUnit)))
//            row.addView(cell(item.unit))
//            row.addView(cell("${formatQty(item.gstPercent)}%"))
//            row.addView(cell(formatAmount(item.totalAmount)))
//
//            table.addView(row)
//        }
//
//        findViewById<TextView>(R.id.tvTotal).text =
//            "Total: ₹${formatAmount(bill.grandTotal)}"
//    }
//
//    // ================= PRINT =================
//    private fun printBill() {
//
//        val printManager = getSystemService(PRINT_SERVICE) as PrintManager
//
//        val adapter = object : PrintDocumentAdapter() {
//
//            override fun onLayout(
//                oldAttributes: PrintAttributes?,
//                newAttributes: PrintAttributes?,
//                cancellationSignal: CancellationSignal?,
//                callback: LayoutResultCallback?,
//                extras: Bundle?
//            ) {
//
//                if (cancellationSignal?.isCanceled == true) {
//                    callback?.onLayoutCancelled()
//                    return
//                }
//
//                val info = PrintDocumentInfo.Builder("bill.pdf")
//                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
//                    .build()
//
//                callback?.onLayoutFinished(info, true)
//            }
//
//            override fun onWrite(
//                pages: Array<out PageRange>,
//                destination: ParcelFileDescriptor,
//                cancellationSignal: CancellationSignal,
//                callback: WriteResultCallback
//            ) {
//
//                val pdf = PdfDocument()
//                val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
//                val page = pdf.startPage(pageInfo)
//
//                val canvas = page.canvas
//
//                container.measure(
//                    View.MeasureSpec.makeMeasureSpec(595, View.MeasureSpec.EXACTLY),
//                    View.MeasureSpec.makeMeasureSpec(842, View.MeasureSpec.UNSPECIFIED)
//                )
//
//                container.layout(0, 0, container.measuredWidth, container.measuredHeight)
//                container.draw(canvas)
//
//                pdf.finishPage(page)
//
//                try {
//                    pdf.writeTo(FileOutputStream(destination.fileDescriptor))
//                } catch (e: Exception) {
//                    e.printStackTrace()
//                } finally {
//                    pdf.close()
//                }
//
//                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
//            }
//        }
//
//        printManager.print("Bill", adapter, PrintAttributes.Builder().build())
//    }
//
//    // ================= WHATSAPP =================
//    private fun shareWhatsApp() {
//
//        val message = "Bill No: ${bill.billNo}\nTotal: ₹${bill.grandTotal}"
//
//        val intent = Intent(Intent.ACTION_SEND)
//        intent.type = "text/plain"
//        intent.putExtra(Intent.EXTRA_TEXT, message)
//
//        // ✅ Direct WhatsApp open if number exists
//        if (bill.partyMobile.isNotBlank()) {
//            intent.setPackage("com.whatsapp")
//        }
//
//        startActivity(Intent.createChooser(intent, "Send via"))
//    }
//
//    // ================= FIREBASE =================
//    private fun saveToFirebase() {
//
//        val itemsList = bill.items.map {
//            hashMapOf(
//                "name" to it.materialName,
//                "qty" to it.quantity,
//                "price" to it.pricePerUnit,
//                "unit" to it.unit,
//                "gst" to it.gstPercent,
//                "amount" to it.totalAmount
//            )
//        }
//
//        val data = hashMapOf(
//            "billNo" to bill.billNo,
//            "partyName" to bill.partyName,
//            "marko" to bill.marko,
//            "thekedarName" to bill.thekedarName,
//            "mobile" to bill.partyMobile,
//            "createdAt" to bill.dateString,
//            "total" to bill.grandTotal,
//            "items" to itemsList
//        )
//
//        db.collection("Material_Bills")
//            .document(bill.billNo) // ✅ professional ID
//            .set(data)
//            .addOnSuccessListener {
//                Toast.makeText(this, "Saved!", Toast.LENGTH_SHORT).show()
//                finish()
//            }
//            .addOnFailureListener {
//                Toast.makeText(this, "Error: ${it.message}", Toast.LENGTH_SHORT).show()
//            }
//    }
//}