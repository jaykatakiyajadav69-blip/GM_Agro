// DailyReportActivity.kt
package com.gmfruits.materialgmfruits

import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.Environment
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

// ─── Data classes ─────────────────────────────────────────────────────────────

data class DashMaterialRow(
    val materialId:   String,
    val materialName: String,
    val unit:         String,
    val totalQty:     Double,
    val pricePerUnit: Double,
    val totalAmount:  Double
)

data class DashPartyRow(
    val partyId:    String,
    val partyName:  String,
    val marko:      String,
    val mobile:     String,
    val mobile2:    String,
    val buyerType:  String,
    val netPayable: Double
)

data class TodayPartyRow(
    val partyId:    String,
    val partyName:  String,
    val marko:      String,
    val mobile:     String,
    val mobile2:    String,
    val buyerType:  String,
    val saleTotal:  Double,
    val retTotal:   Double
)

data class RecentPartyRow(
    val partyId:   String,
    val partyName: String,
    val marko:     String,
    val mobile:    String,
    val mobile2:   String,
    val buyerType: String,
    val date:      String,
    val saleTotal: Double,
    val retTotal:  Double
)

// Top-level data class so it is accessible in both generateAndShareDailyPdf and buildAndSharePdf
data class RetMatItem(
    var name:    String,
    var unit:    String,
    var qty:     Double,
    var price:   Double,
    var gstPct:  Double = 0.0
)

// ─── Activity ─────────────────────────────────────────────────────────────────

class DailyReportActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    private val todayDate = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())

    // ── TAB 1 data ────────────────────────────────────────────────────────────
    private val materialRows   = mutableListOf<DashMaterialRow>()
    private val todayPartyRows = mutableListOf<TodayPartyRow>()
    private var rawTotalSale   = 0.0
    private var rawBillCount   = 0

    // ── TAB 2 data ────────────────────────────────────────────────────────────
    private val recentDays = mutableListOf<RecentDaySection>()

    // ── Common ────────────────────────────────────────────────────────────────
    private var sortMode = "AMOUNT"
    private val partyDetailsMap = mutableMapOf<String, Party>()

    private lateinit var rootView: View

    // ── Views: Tab toggle ─────────────────────────────────────────────────────
    private lateinit var btnTabMaterials:    TextView
    private lateinit var btnTabRecent:       TextView
    private lateinit var layoutTabMaterials: LinearLayout
    private lateinit var layoutTabRecent:    LinearLayout

    // ── Views: Tab 1 ──────────────────────────────────────────────────────────
    private lateinit var tvTotalSale:      TextView
    private lateinit var tvBillCount:      TextView
    private lateinit var chipSortAmount:   TextView
    private lateinit var chipSortQty:      TextView
    private lateinit var rvMaterials:      RecyclerView
    private lateinit var btnDownload:      MaterialButton
    private lateinit var btnWhatsApp:      MaterialButton
    private lateinit var btnBoth:          MaterialButton
    private lateinit var tvNoData:         TextView
    private lateinit var tvGrandTotal:     TextView
    private lateinit var cardTodayParties: MaterialCardView
    private lateinit var llTodayParties:   LinearLayout

    // Return section views (shown only if returns exist)
    private lateinit var cardReturnSection:  MaterialCardView
    private lateinit var llReturnItems:      LinearLayout
    private lateinit var tvReturnTotal:      TextView
    private lateinit var tvNetSaleReturn:    TextView

    // ── Views: Tab 2 ──────────────────────────────────────────────────────────
    private lateinit var llRecentDays:  LinearLayout
    private lateinit var tvRecentEmpty: TextView

    // ── Adapters ──────────────────────────────────────────────────────────────
    private lateinit var matAdapter: DashMaterialAdapter

    data class RecentDaySection(
        val dateLabel: String,
        val dateStr:   String,
        val parties:   MutableList<RecentPartyRow> = mutableListOf()
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_daily_report)
        rootView = findViewById(android.R.id.content)
        bindViews()
        setupAdapters()
        setupTabToggle()
        setupSortChips()
        setupButtons()
        loadPartyDetails()
    }

    private fun bindViews() {
        btnTabMaterials    = findViewById(R.id.btnTabMaterials)
        btnTabRecent       = findViewById(R.id.btnTabRecent)
        layoutTabMaterials = findViewById(R.id.layoutTabMaterials)
        layoutTabRecent    = findViewById(R.id.layoutTabRecent)

        tvTotalSale      = findViewById(R.id.tvDashTotalSale)
        tvBillCount      = findViewById(R.id.tvDashBillCount)
        chipSortAmount   = findViewById(R.id.chipDashSortAmount)
        chipSortQty      = findViewById(R.id.chipDashSortQty)
        rvMaterials      = findViewById(R.id.rvDashMaterials)
        btnDownload      = findViewById(R.id.btnDashDownload)
        btnWhatsApp      = findViewById(R.id.btnDashWhatsApp)
        btnBoth          = findViewById(R.id.btnDashBoth)
        tvNoData         = findViewById(R.id.tvDashNoData)
        tvGrandTotal     = findViewById(R.id.tvDashGrandTotal)
        llRecentDays     = findViewById(R.id.llRecentDays)
        tvRecentEmpty    = findViewById(R.id.tvRecentEmpty)
        cardTodayParties = findViewById(R.id.cardTodayParties)
        llTodayParties   = findViewById(R.id.llTodayParties)

        // Return section views
        cardReturnSection = findViewById(R.id.cardReturnSection)
        llReturnItems     = findViewById(R.id.llReturnItems)
        tvReturnTotal     = findViewById(R.id.tvReturnTotal)
        tvNetSaleReturn   = findViewById(R.id.tvNetSaleReturn)
    }

    private fun setupAdapters() {
        matAdapter = DashMaterialAdapter(materialRows)
        rvMaterials.layoutManager = LinearLayoutManager(this)
        rvMaterials.adapter = matAdapter
        rvMaterials.isNestedScrollingEnabled = false
    }

    // ── TAB TOGGLE ────────────────────────────────────────────────────────────
    private fun setupTabToggle() {
        showTab(1)
        btnTabMaterials.setOnClickListener { showTab(1) }
        btnTabRecent.setOnClickListener    { showTab(2) }
    }

    private fun showTab(tab: Int) {
        btnTabMaterials.setBackgroundColor(Color.parseColor("#E3F2FD"))
        btnTabMaterials.setTextColor(Color.parseColor("#1565C0"))
        btnTabRecent.setBackgroundColor(Color.parseColor("#E3F2FD"))
        btnTabRecent.setTextColor(Color.parseColor("#1565C0"))

        if (tab == 1) {
            layoutTabMaterials.visibility = View.VISIBLE
            layoutTabRecent.visibility    = View.GONE
            btnTabMaterials.setBackgroundColor(Color.WHITE)
            btnTabMaterials.setTextColor(Color.parseColor("#1565C0"))
        } else {
            layoutTabMaterials.visibility = View.GONE
            layoutTabRecent.visibility    = View.VISIBLE
            btnTabRecent.setBackgroundColor(Color.WHITE)
            btnTabRecent.setTextColor(Color.parseColor("#1565C0"))
            renderRecentDaysUI()
        }
    }

    private fun setupSortChips() {
        refreshSortUI()
        chipSortAmount.setOnClickListener { sortMode = "AMOUNT"; refreshSortUI(); renderMaterials() }
        chipSortQty.setOnClickListener    { sortMode = "QTY";    refreshSortUI(); renderMaterials() }
    }

    private fun refreshSortUI() {
        if (sortMode == "AMOUNT") {
            chipSortAmount.setBackgroundResource(R.drawable.bg_chip_filter_selected)
            chipSortAmount.setTextColor(Color.WHITE)
            chipSortQty.setBackgroundResource(R.drawable.bg_chip_filter_unselected)
            chipSortQty.setTextColor(Color.DKGRAY)
        } else {
            chipSortQty.setBackgroundResource(R.drawable.bg_chip_filter_selected)
            chipSortQty.setTextColor(Color.WHITE)
            chipSortAmount.setBackgroundResource(R.drawable.bg_chip_filter_unselected)
            chipSortAmount.setTextColor(Color.DKGRAY)
        }
    }

    private fun setupButtons() {
        val OWNER_MOBILE = "919313100840"   // E.164 without +, always opens this chat

        btnDownload.setOnClickListener {
            generateAndShareDailyPdf(openWhatsApp = false, print = true)
        }

        btnWhatsApp.setOnClickListener {
            if (materialRows.isEmpty()) { showSnack("No sales data for today"); return@setOnClickListener }
            generateAndShareDailyPdf(openWhatsApp = false, print = false)
            // Open WhatsApp to owner number after PDF is generated
            // We delay slightly so the PDF file is written before sharing
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                openPdfOnWhatsApp(OWNER_MOBILE)
            }, 1500)
        }

        btnBoth.setOnClickListener {
            if (materialRows.isEmpty()) { showSnack("No sales data for today"); return@setOnClickListener }
            generateAndShareDailyPdf(openWhatsApp = false, print = true)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                openPdfOnWhatsApp(OWNER_MOBILE)
            }, 1500)
        }
    }

    private fun openPdfOnWhatsApp(mobile: String) {
        val dir  = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: filesDir
        val file = dir.listFiles { f -> f.name.endsWith(".pdf") }
            ?.maxByOrNull { it.lastModified() } ?: run {
            showSnack("PDF not found — generate first")
            return
        }

        val uri = FileProvider.getUriForFile(
            this, "${packageName}.fileprovider", file
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra("jid", "$mobile@s.whatsapp.net")  // pre-fills the recipient
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        try {
            startActivity(intent)
        } catch (e: Exception) {
            showSnack("WhatsApp not installed")
        }
    }

    // ── LOAD PARTY DETAILS ────────────────────────────────────────────────────
    private fun loadPartyDetails() {
        db.collection(AppConstants.COLLECTION_PARTY_LIST)
            .get()                          // ← one-time fetch, not a live listener
            .addOnSuccessListener { snap ->
                partyDetailsMap.clear()
                snap.documents.forEach { doc ->
                    partyDetailsMap[doc.id] = Party(
                        partyId   = doc.id,
                        partyName = doc.getString("partyName") ?: "",
                        mobileNo  = doc.getString("mobileNo")  ?: "",
                        mobileNo2 = doc.getString("mobileNo2") ?: "",
                        marko     = doc.getString("marko")     ?: "",
                        address   = doc.getString("address")   ?: ""
                    )
                }
                loadTodayData()
                loadRecentDays()
            }
            .addOnFailureListener {
                // Even if party details fail, still load bills
                loadTodayData()
                loadRecentDays()
            }
    }

    // ── TAB 1: LOAD TODAY'S DATA ───────────────────────────────────────────────
    private fun loadTodayData() {
        tvNoData.visibility = View.GONE
        db.collection(AppConstants.COLLECTION_MATERIAL_BILLS)
            .whereEqualTo("todayDate", todayDate)
            .get()
            .addOnSuccessListener { snap -> processTodayData(snap.documents) }
            .addOnFailureListener { showSnack("Error loading today: ${it.message}") }
    }

    private fun processTodayData(docs: List<com.google.firebase.firestore.DocumentSnapshot>) {

        data class MatAccum(
            var name: String, var unit: String, var price: Double,
            var saleQty: Double, var saleAmt: Double,
            var retQty:  Double, var retAmt:  Double
        )
        data class PartyAccum(
            var name: String, var marko: String, var mobile: String,
            var buyerType: String, var saleTotal: Double, var retTotal: Double
        )

        val matMap         = mutableMapOf<String, MatAccum>()
        val partyMap       = mutableMapOf<String, PartyAccum>()
        val countedBillIds = mutableSetOf<String>()
        var totalSale      = 0.0

        docs.forEach { doc ->
            val txType = doc.getString("transactionType") ?: "SALE"
            if (txType == "STOCK_IN") return@forEach

            val docId     = doc.id
            val grand     = doc.getDouble("grandTotal") ?: 0.0
            val pid       = doc.getString("partyId")    ?: ""
            val pName     = doc.getString("partyName")  ?: ""
            val marko     = doc.getString("marko")      ?: ""
            val mobile    = doc.getString("partyMobile")?: ""
            val buyerType = doc.getString("buyerType")  ?: "PARTY"

            // Include both parties AND customers (customers have pid = billNo like MAT-xxxxx)
            val isCustomer = buyerType.equals("CUSTOMER", ignoreCase = true)
            val isValidParty = pid.isNotBlank() && !pid.startsWith("STK-")

            if (isValidParty) {
                // Use billNo as key for customers (since each customer bill is separate),
                // use partyId as key for parties (to aggregate across multiple bills)
                val mapKey = if (isCustomer) doc.id else pid
                val pAcc = partyMap.getOrPut(mapKey) { PartyAccum(pName, marko, mobile, buyerType, 0.0, 0.0) }
                if (txType == "SALE")   { pAcc.saleTotal += grand; totalSale += grand }
                if (txType == "RETURN") { pAcc.retTotal  += grand }
            } else {
                if (txType == "SALE") totalSale += grand
            }

// ✅ Always count each bill (document)
            if (txType == "SALE") {
                countedBillIds.add(docId)
            }

            @Suppress("UNCHECKED_CAST")
            val items = (doc.get("items") as? List<Map<String, Any>>) ?: emptyList()
            items.forEach { m ->
                val matId   = m["materialId"]    as? String ?: return@forEach
                val matName = m["materialName"]  as? String ?: ""
                val unit    = m["unit"]          as? String ?: ""
                val qty     = (m["quantity"]     as? Number)?.toDouble() ?: 0.0
                val amt     = (m["totalAmount"]  as? Number)?.toDouble() ?: 0.0
                val price   = (m["pricePerUnit"] as? Number)?.toDouble() ?: 0.0
                val isRet   = m["isReturn"] as? Boolean ?: (txType == "RETURN")

                val mAcc = matMap.getOrPut(matId) { MatAccum(matName, unit, price, 0.0, 0.0, 0.0, 0.0) }
                mAcc.name = matName; mAcc.unit = unit; mAcc.price = price
                if (isRet) { mAcc.retQty += qty; mAcc.retAmt += amt }
                else       { mAcc.saleQty += qty; mAcc.saleAmt += amt }
            }
        }

        rawTotalSale = totalSale
        rawBillCount = countedBillIds.size

        val allMats = matMap.entries.map { (id, acc) ->
            val netQty = (acc.saleQty - acc.retQty).coerceAtLeast(0.0)
            DashMaterialRow(
                materialId   = id, materialName = acc.name, unit = acc.unit,
                totalQty     = netQty, pricePerUnit = acc.price,
                totalAmount  = netQty * acc.price
            )
        }.filter { it.totalQty > 0 || it.totalAmount > 0 }

        materialRows.clear(); materialRows.addAll(allMats)

        val buyers = partyMap.entries.map { (key, acc) ->
            // For parties, look up details from partyDetailsMap; for customers, use bill data directly
            val d = if (!acc.buyerType.equals("CUSTOMER", ignoreCase = true)) partyDetailsMap[key] else null
            TodayPartyRow(
                partyId = key, partyName = acc.name, marko = acc.marko,
                mobile  = d?.mobileNo ?: acc.mobile, mobile2 = d?.mobileNo2 ?: "",
                buyerType = acc.buyerType,
                saleTotal = acc.saleTotal, retTotal = acc.retTotal
            )
        }.sortedByDescending { it.saleTotal }

        todayPartyRows.clear(); todayPartyRows.addAll(buyers)

        tvTotalSale.text  = "₹${formatAmount(totalSale)}"
        tvBillCount.text  = "${countedBillIds.size} Bills"
        tvGrandTotal.text = "₹${formatAmount(totalSale)}"

        renderMaterials()
        tvNoData.visibility = if (materialRows.isEmpty()) View.VISIBLE else View.GONE
        renderTodayPartiesUI()

        // Load return data to show return section in UI
        loadReturnSectionForUI()
    }

    private fun renderMaterials() {
        val sorted = if (sortMode == "QTY")
            materialRows.sortedByDescending { it.totalQty }
        else
            materialRows.sortedByDescending { it.totalAmount }
        materialRows.clear(); materialRows.addAll(sorted)
        matAdapter.notifyDataSetChanged()
    }

    // ── LOAD AND RENDER RETURN SECTION IN UI ──────────────────────────────────
    private fun loadReturnSectionForUI() {
        db.collection(AppConstants.COLLECTION_MATERIAL_BILLS)
            .whereEqualTo("todayDate", todayDate)
            .whereEqualTo("transactionType", "RETURN")
            .get()
            .addOnSuccessListener { retSnap ->
                val retMatMap        = mutableMapOf<String, RetMatItem>()
                var returnGrandTotal = 0.0

                retSnap.documents.forEach { doc ->
                    returnGrandTotal += doc.getDouble("grandTotal") ?: 0.0
                    @Suppress("UNCHECKED_CAST")
                    val items = (doc.get("items") as? List<Map<String, Any>>) ?: emptyList()
                    items.forEach { m ->
                        val matId   = m["materialId"]    as? String ?: return@forEach
                        val matName = m["materialName"]  as? String ?: ""
                        val unit    = m["unit"]          as? String ?: ""
                        val qty     = (m["quantity"]     as? Number)?.toDouble() ?: 0.0
                        val price   = (m["pricePerUnit"] as? Number)?.toDouble() ?: 0.0
                        val gstPct  = (m["gstPercent"]   as? Number)?.toDouble() ?: 0.0
                        val acc = retMatMap.getOrPut(matId) { RetMatItem(matName, unit, 0.0, price, gstPct) }
                        acc.qty   += qty
                        acc.price  = price
                        acc.gstPct = gstPct
                        acc.name   = matName
                        acc.unit   = unit
                    }
                }

                // ✅ CHANGE 1: Update tvTotalSale to show net (sale - return)
                val net = rawTotalSale - returnGrandTotal
                tvTotalSale.text  = "₹${formatAmount(net)}"
                tvGrandTotal.text = "₹${formatAmount(net)}"
                tvBillCount.text  = "${rawBillCount} Bills"

                if (retMatMap.isEmpty() || returnGrandTotal <= 0.0) {
                    cardReturnSection.visibility = View.GONE
                    return@addOnSuccessListener
                }

                cardReturnSection.visibility = View.VISIBLE
                llReturnItems.removeAllViews()
                val inflater = LayoutInflater.from(this)

                retMatMap.values.forEach { rm ->
                    val row = inflater.inflate(R.layout.item_return_material_row, llReturnItems, false)
                    row.findViewById<TextView>(R.id.tvRetMatName).text  = rm.name
                    row.findViewById<TextView>(R.id.tvRetMatUnit).text  = rm.unit
                    row.findViewById<TextView>(R.id.tvRetMatPrice).text = "₹${formatAmount(rm.price)}"
                    val gstText = if (rm.gstPct > 0) "${formatQty(rm.gstPct)}%" else "-"
                    row.findViewById<TextView>(R.id.tvRetMatGst).text   = gstText
                    val total = rm.qty * rm.price * (1 + rm.gstPct / 100.0)
                    row.findViewById<TextView>(R.id.tvRetMatTotal).text = "₹${formatAmount(total)}"
                    llReturnItems.addView(row)
                }

                tvReturnTotal.text   = "₹${formatAmount(returnGrandTotal)}"
                tvNetSaleReturn.text = "₹${formatAmount(net)}"
            }
            .addOnFailureListener {
                cardReturnSection.visibility = View.GONE
            }
    }

    // ── RENDER TODAY'S PARTIES ────────────────────────────────────────────────
    private fun renderTodayPartiesUI() {
        llTodayParties.removeAllViews()
        if (todayPartyRows.isEmpty()) {
            cardTodayParties.visibility = View.GONE
            return
        }
        cardTodayParties.visibility = View.VISIBLE
        val inflater = LayoutInflater.from(this)
        todayPartyRows.forEach { party ->
            val row = inflater.inflate(R.layout.item_recent_party_row, llTodayParties, false)
            row.findViewById<TextView>(R.id.tvRpInitial).text = party.partyName.take(1).uppercase()
            row.findViewById<TextView>(R.id.tvRpName).text    = party.partyName
            val sub = buildString {
                if (party.marko.isNotBlank()) append(party.marko)
                else if (party.mobile.isNotBlank()) append(party.mobile)
                append(if (party.buyerType.equals("CUSTOMER", ignoreCase = true)) " · Customer" else " · Party")
            }
            row.findViewById<TextView>(R.id.tvRpSub).text = sub
            val net = party.saleTotal - party.retTotal
            val tvAmount = row.findViewById<TextView>(R.id.tvRpAmount)
            tvAmount.text = "₹${formatAmount(net)}"
            // Red text if net payable is negative
            if (net < 0) {
                tvAmount.setTextColor(Color.parseColor("#B71C1C"))
                row.setBackgroundColor(Color.parseColor("#FFF5F5"))
            } else {
                tvAmount.setTextColor(Color.parseColor("#1565C0"))
                row.setBackgroundColor(Color.TRANSPARENT)
            }
            row.setOnClickListener {
                startActivity(Intent(this, PartyBillsActivity::class.java).apply {
                    putExtra("partyId",   party.partyId)
                    putExtra("partyName", party.partyName)
                    putExtra("marko",     party.marko)
                    putExtra("mobile",    party.mobile)
                    putExtra("mobile2",   party.mobile2)
                    putExtra("buyerType", party.buyerType)
                    putExtra("date",      todayDate)
                })
            }
            llTodayParties.addView(row)
        }
    }


    // ── TAB 2: LOAD RECENT 3 NON-EMPTY DAYS (excluding today) ────────────────
    private fun loadRecentDays() {
        val sdf     = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
        val dispSdf = SimpleDateFormat("dd MMM yyyy, EEE", Locale.getDefault())
        val candidates = mutableListOf<String>()
        val tempCal = Calendar.getInstance()
        repeat(30) {
            tempCal.add(Calendar.DAY_OF_YEAR, -1)
            candidates.add(sdf.format(tempCal.time))
        }
        recentDays.clear()
        fetchRecentDaysSequentially(candidates, 0, dispSdf)
    }

    private fun fetchRecentDaysSequentially(
        candidates: List<String>,
        index: Int,
        dispSdf: SimpleDateFormat
    ) {
        if (recentDays.size >= 3 || index >= candidates.size) {
            renderRecentDaysUI(); return
        }
        val dateStr = candidates[index]
        db.collection(AppConstants.COLLECTION_MATERIAL_BILLS)
            .whereEqualTo("todayDate", dateStr)
            .get()
            .addOnSuccessListener { snap ->
                data class PA(var name: String, var marko: String, var mobile: String, var buyerType: String, var sale: Double, var ret: Double)
                val partyMap = mutableMapOf<String, PA>()
                snap.documents.forEach { doc ->
                    val txType = doc.getString("transactionType") ?: "SALE"
                    if (txType == "STOCK_IN") return@forEach
                    val pid = doc.getString("partyId") ?: return@forEach
                    if (pid.isBlank() || pid.startsWith("STK-")) return@forEach
                    val buyerType = doc.getString("buyerType") ?: "PARTY"
                    val isCustomer = buyerType.equals("CUSTOMER", ignoreCase = true)
                    // For customers use doc.id as unique key; for parties use partyId to aggregate
                    val mapKey = if (isCustomer) doc.id else pid
                    val acc = partyMap.getOrPut(mapKey) {
                        PA(
                            doc.getString("partyName")   ?: "",
                            doc.getString("marko")       ?: "",
                            doc.getString("partyMobile") ?: "",
                            buyerType,
                            0.0, 0.0
                        )
                    }
                    val grand = doc.getDouble("grandTotal") ?: 0.0
                    if (txType == "SALE")   acc.sale += grand
                    if (txType == "RETURN") acc.ret  += grand
                }
                if (partyMap.isNotEmpty()) {
                    val section = RecentDaySection(
                        dateLabel = try {
                            dispSdf.format(SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).parse(dateStr)!!)
                        } catch (_: Exception) { dateStr },
                        dateStr = dateStr
                    )
                    partyMap.forEach { (key, acc) ->
                        val d = if (!acc.buyerType.equals("CUSTOMER", ignoreCase = true)) partyDetailsMap[key] else null
                        section.parties.add(RecentPartyRow(
                            partyId = key, partyName = acc.name, marko = acc.marko,
                            mobile  = d?.mobileNo ?: acc.mobile, mobile2 = d?.mobileNo2 ?: "",
                            buyerType = acc.buyerType, date = dateStr,
                            saleTotal = acc.sale, retTotal = acc.ret
                        ))
                    }
                    section.parties.sortByDescending { it.saleTotal }
                    recentDays.add(section)
                }
                fetchRecentDaysSequentially(candidates, index + 1, dispSdf)
            }
            .addOnFailureListener { fetchRecentDaysSequentially(candidates, index + 1, dispSdf) }
    }

    // ── RENDER TAB 2 ──────────────────────────────────────────────────────────
    private fun renderRecentDaysUI() {
        llRecentDays.removeAllViews()
        if (recentDays.isEmpty()) { tvRecentEmpty.visibility = View.VISIBLE; return }
        tvRecentEmpty.visibility = View.GONE
        val inflater = LayoutInflater.from(this)
        recentDays.forEach { section ->
            val dp = resources.displayMetrics.density.toInt()
            llRecentDays.addView(TextView(this).apply {
                text = "📅  ${section.dateLabel}"; textSize = 12f
                setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#1565C0"))
                setPadding(16 * dp, 10 * dp, 16 * dp, 10 * dp)
            })
            if (section.parties.isEmpty()) {
                llRecentDays.addView(TextView(this).apply {
                    text = "No bills found"; textSize = 12f; setTextColor(Color.GRAY)
                    setPadding(16 * dp, 12 * dp, 16 * dp, 12 * dp)
                })
            } else {
                section.parties.forEach { party ->
                    val row = inflater.inflate(R.layout.item_recent_party_row, llRecentDays, false)
                    row.findViewById<TextView>(R.id.tvRpInitial).text = party.partyName.take(1).uppercase()
                    row.findViewById<TextView>(R.id.tvRpName).text    = party.partyName
                    val sub = buildString {
                        if (party.marko.isNotBlank()) append(party.marko)
                        else if (party.mobile.isNotBlank()) append(party.mobile)
                        append(if (party.buyerType.equals("CUSTOMER", ignoreCase = true)) " · Customer" else " · Party")
                    }
                    row.findViewById<TextView>(R.id.tvRpSub).text    = sub
                    val net = party.saleTotal - party.retTotal
                    val tvAmount = row.findViewById<TextView>(R.id.tvRpAmount)
                    tvAmount.text = "₹${formatAmount(net)}"
                    if (net < 0) {
                        tvAmount.setTextColor(Color.parseColor("#B71C1C"))
                        row.setBackgroundColor(Color.parseColor("#FFF5F5"))
                    } else {
                        tvAmount.setTextColor(Color.parseColor("#1565C0"))
                        row.setBackgroundColor(Color.TRANSPARENT)
                    }
                    row.setOnClickListener {
                        startActivity(Intent(this, PartyBillsActivity::class.java).apply {
                            putExtra("partyId",   party.partyId)
                            putExtra("partyName", party.partyName)
                            putExtra("marko",     party.marko)
                            putExtra("mobile",    party.mobile)
                            putExtra("mobile2",   party.mobile2)
                            putExtra("buyerType", party.buyerType)
                            putExtra("date",      party.date)
                        })
                    }
                    llRecentDays.addView(row)
                }
            }
            llRecentDays.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (1 * resources.displayMetrics.density).toInt()
                )
                setBackgroundColor(Color.parseColor("#E0E0E0"))
            })
        }
    }

    private fun showSnack(msg: String) = Snackbar.make(rootView, msg, Snackbar.LENGTH_LONG).show()

    // ─────────────────────────────────────────────────────────────────────────
    // STEP 1: Query today's RETURN documents → build RetMatItem map → call buildAndSharePdf
    // ─────────────────────────────────────────────────────────────────────────
    private fun generateAndShareDailyPdf(openWhatsApp: Boolean, print: Boolean) {
        if (materialRows.isEmpty()) { showSnack("No sales data for today"); return }

        db.collection(AppConstants.COLLECTION_MATERIAL_BILLS)
            .whereEqualTo("todayDate", todayDate)
            .whereEqualTo("transactionType", "RETURN")
            .get()
            .addOnSuccessListener { retSnap ->
                val retMatMap      = mutableMapOf<String, RetMatItem>()
                var returnGrandTotal = 0.0

                retSnap.documents.forEach { doc ->
                    returnGrandTotal += doc.getDouble("grandTotal") ?: 0.0
                    @Suppress("UNCHECKED_CAST")
                    val items = (doc.get("items") as? List<Map<String, Any>>) ?: emptyList()
                    items.forEach { m ->
                        val matId   = m["materialId"]    as? String ?: return@forEach
                        val matName = m["materialName"]  as? String ?: ""
                        val unit    = m["unit"]          as? String ?: ""
                        val qty     = (m["quantity"]     as? Number)?.toDouble() ?: 0.0
                        val price   = (m["pricePerUnit"] as? Number)?.toDouble() ?: 0.0
                        val gstPct  = (m["gstPercent"]   as? Number)?.toDouble() ?: 0.0
                        val acc = retMatMap.getOrPut(matId) { RetMatItem(matName, unit, 0.0, price, gstPct) }
                        acc.qty   += qty
                        acc.price  = price
                        acc.gstPct = gstPct
                        acc.name   = matName
                        acc.unit   = unit
                    }
                }
                buildAndSharePdf(retMatMap, returnGrandTotal, openWhatsApp, print)
            }
            .addOnFailureListener {
                buildAndSharePdf(emptyMap(), 0.0, openWhatsApp, print)
            }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // STEP 2: Render PDF canvas — BLACK & WHITE, no extra colours
    //         Sale table → (optional) Return table → Net line → Buttons
    // ─────────────────────────────────────────────────────────────────────────
    private fun buildAndSharePdf(
        retMatMap:        Map<String, RetMatItem>,
        returnGrandTotal: Double,
        openWhatsApp:     Boolean,
        print:            Boolean
    ) {
        val hasReturns = retMatMap.isNotEmpty() && returnGrandTotal > 0.0

        val ROW_H = 15f
        val HEADER_H = 18f
        val MAX_ROWS_PER_PAGE = 18

        val W  = 595; val H = 842
        val MG = 32f; val cW = W.toFloat() - 2f * MG
        val pdf = PdfDocument()

        // ── Paint helpers ─────────────────────────────────────────────────────
        fun p(sz: Float, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) =
            Paint().apply {
                typeface  = if (bold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT
                textSize  = sz; color = Color.BLACK; textAlign = align; isAntiAlias = true
            }
        fun lp(w: Float) =
            Paint().apply { color = Color.BLACK; strokeWidth = w; style = Paint.Style.STROKE; isAntiAlias = true }
        fun fp(c: Int) =
            Paint().apply { color = c; style = Paint.Style.FILL }

        val thick = lp(1.5f)
        val thin  = lp(0.5f)

        val sortedMats = if (sortMode == "QTY")
            materialRows.sortedByDescending { it.totalQty }
        else
            materialRows.sortedByDescending { it.totalAmount }

        val totalPages = Math.ceil(sortedMats.size / MAX_ROWS_PER_PAGE.toDouble()).toInt().coerceAtLeast(1)

        for (pg in 0 until totalPages) {

                val page = pdf.startPage(PdfDocument.PageInfo.Builder(W, H, pg + 1).create())
                val canvas = page.canvas
                var y = 0f

                // Outer border
                canvas.drawRect(MG, 10f, W - MG, H.toFloat() - 10f, lp(0.8f))
                y = 22f

                // ── TITLE ─────────────────────────────────────────────────────────────
                canvas.drawText("GM AGRO", W / 2f, y + 18f, p(22f, true, Paint.Align.CENTER)); y += 24f
                canvas.drawText("Daily Sales Report", W / 2f, y + 10f, p(11f, false, Paint.Align.CENTER)); y += 14f
                val dispDate = try {
                    SimpleDateFormat("dd MMM yyyy, EEEE", Locale.getDefault())
                        .format(SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).parse(todayDate)!!)
                } catch (_: Exception) { todayDate }
                canvas.drawText(dispDate, W / 2f, y + 10f, p(9f, false, Paint.Align.CENTER)); y += 14f
                canvas.drawText(
                    "Generated: ${SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault()).format(Date())}",
                    W / 2f, y + 8f, p(7f, false, Paint.Align.CENTER)
                ); y += 14f
                canvas.drawLine(MG, y, W - MG, y, thick); y += 8f

                    // ── COLUMN POSITIONS ──────────────────────────────────────────────────
                    // MATERIAL | UNIT | PRICE | QTY | TOTAL
                    val xN  = MG
                    val xU  = xN  + cW * 0.33f
                    val xP  = xU  + cW * 0.13f
                    val xS  = xP  + cW * 0.17f
                    val xT  = xS  + cW * 0.16f
                    val xBR = W.toFloat() - MG

                    val cxU = (xU + xP)  / 2f
                    val cxP = (xP + xS)  / 2f
                    val cxS = (xS + xT)  / 2f
                    val cxT = (xT + xBR) / 2f

                    fun drawVerts(y1: Float, y2: Float) {
                        listOf(xU, xP, xS, xT).forEach { x -> canvas.drawLine(x, y1, x, y2, thin) }
                    }

                // ── SALE TABLE ────────────────────────────────────────────────────────
                canvas.drawText(
                    "MATERIALS SOLD",
                    MG + 4f, y + 10f, p(9f, true)
                ); y += 16f

                // Header row — light grey fill
                canvas.drawRect(xN, y, xBR, y + 16f, fp(Color.parseColor("#EEEEEE")))
                canvas.drawText("MATERIAL", xN + 4f, y + 11f, p(8f, true))
                canvas.drawText("UNIT",     cxU, y + 11f, p(8f, true, Paint.Align.CENTER))
                canvas.drawText("PRICE",    cxP, y + 11f, p(8f, true, Paint.Align.CENTER))
                canvas.drawText("QTY",      cxS, y + 11f, p(8f, true, Paint.Align.CENTER))
                canvas.drawText("TOTAL",    cxT, y + 11f, p(8f, true, Paint.Align.CENTER))
                canvas.drawLine(xN, y + 16f, xBR, y + 16f, thick); y += 18f

                val sortedMats = if (sortMode == "QTY")
                    materialRows.sortedByDescending { it.totalQty }
                else
                    materialRows.sortedByDescending { it.totalAmount }

                            val pageItems = sortedMats.drop(pg * MAX_ROWS_PER_PAGE).take(MAX_ROWS_PER_PAGE)

                    pageItems.forEachIndexed { idx, m ->
                        val ty = y + 10f

                canvas.drawText(m.materialName, xN + 4f, ty, p(8f))
                canvas.drawText(m.unit, cxU, ty, p(8f, align = Paint.Align.CENTER))
                canvas.drawText(formatAmount(m.pricePerUnit), cxP, ty, p(8f, align = Paint.Align.CENTER))
                canvas.drawText(formatQty(m.totalQty), cxS, ty, p(8f, align = Paint.Align.CENTER))
                canvas.drawText(formatAmount(m.totalAmount), cxT, ty, p(8f, align = Paint.Align.CENTER))

                drawVerts(y, y + ROW_H)
                y += ROW_H
            }

            val emptyRows = MAX_ROWS_PER_PAGE - pageItems.size

            repeat(emptyRows) {
                val rowTop = y
                y += ROW_H

                // draw borders only (no text)
                        drawVerts(rowTop, y)
                    }
                canvas.drawLine(xN, y, xBR, y, thick); y += 4f

                // TOTAL SALE row
                canvas.drawRect(xN, y, xBR, y + 20f, fp(Color.parseColor("#EEEEEE")))
                canvas.drawText("TOTAL SALE", MG + 4f, y + 14f, p(10f, true))
                canvas.drawText(formatAmount(rawTotalSale), xBR - 4f, y + 14f, p(10f, true, Paint.Align.RIGHT))
                canvas.drawLine(xN, y + 20f, xBR, y + 20f, thick); y += 26f

                // ── RETURN SECTION — only drawn when returns exist ─────────────────────
                if (hasReturns) {
                    canvas.drawText("RETURNS", MG + 4f, y + 10f, p(9f, true)); y += 16f

            // Return table header
            canvas.drawRect(xN, y, xBR, y + 16f, fp(Color.parseColor("#EEEEEE")))
            canvas.drawText("MATERIAL", xN + 4f, y + 11f, p(8f, true))
            canvas.drawText("UNIT",  cxU, y + 11f, p(8f, true, Paint.Align.CENTER))
            canvas.drawText("PRICE", cxP, y + 11f, p(8f, true, Paint.Align.CENTER))
            canvas.drawText("QTY",   cxS, y + 11f, p(8f, true, Paint.Align.CENTER))
            canvas.drawText("TOTAL", cxT, y + 11f, p(8f, true, Paint.Align.CENTER))
            canvas.drawLine(xN, y + 16f, xBR, y + 16f, thick); y += 18f

            retMatMap.values.forEach { rm ->
                if (y > H - 80f) return@forEach
                val rowH  = 15f
                val ty    = y + 10f
                val total = rm.qty * rm.price * (1 + rm.gstPct / 100.0)
                canvas.drawText(rm.name,                xN + 4f, ty, p(8f))
                canvas.drawText(rm.unit,                cxU, ty, p(8f, align = Paint.Align.CENTER))
                canvas.drawText(formatAmount(rm.price), cxP, ty, p(8f, align = Paint.Align.CENTER))
                canvas.drawText(formatQty(rm.qty),      cxS, ty, p(8f, align = Paint.Align.CENTER))
                canvas.drawText(formatAmount(total),    cxT, ty, p(8f, align = Paint.Align.CENTER))
                drawVerts(y, y + rowH)
                y += rowH
            }
            canvas.drawLine(xN, y, xBR, y, thick); y += 4f

            // TOTAL RETURN row
            canvas.drawRect(xN, y, xBR, y + 18f, fp(Color.parseColor("#EEEEEE")))
            canvas.drawText("TOTAL RETURN", MG + 4f, y + 13f, p(9f, true))
            canvas.drawText(formatAmount(returnGrandTotal), xBR - 4f, y + 13f, p(9f, true, Paint.Align.RIGHT))
            canvas.drawLine(xN, y + 18f, xBR, y + 18f, thick); y += 22f

            // NET = Sale - Return
            val net = rawTotalSale - returnGrandTotal
            canvas.drawRect(xN, y, xBR, y + 20f, fp(Color.parseColor("#EEEEEE")))
            canvas.drawText("NET (Sale - Return)", MG + 4f, y + 14f, p(10f, true))
            canvas.drawText(formatAmount(net), xBR - 4f, y + 14f, p(10f, true, Paint.Align.RIGHT))
            canvas.drawLine(xN, y + 20f, xBR, y + 20f, thick)
        }
            if (totalPages > 1) {
                canvas.drawText(
                    "Page ${pg + 1} / $totalPages",
                    W / 2f,
                    H - 20f,
                    p(8f, false, Paint.Align.CENTER)
                )
            }

        pdf.finishPage(page)

        // ── WRITE PDF FILE ────────────────────────────────────────────────────
        val ts   = SimpleDateFormat("dd-MM-yyyy_HH-mm", Locale.getDefault()).format(Date())
        val dir  = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: filesDir
        dir.mkdirs()
        val file = File(dir, "GMAgro_DailyReport_${ts}.pdf")
        try {
            pdf.writeTo(FileOutputStream(file))
            pdf.close()
        } catch (e: Exception) {
            pdf.close()
            showSnack("PDF error: ${e.message}")
            return
        }

        val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)

        // ── PRINT ─────────────────────────────────────────────────────────────
            // ── PRINT ─────────────────────────────────────────────────────────────
            if (print) {
                val pm = getSystemService(PRINT_SERVICE) as PrintManager
                try {
                    pm.print(
                        "GMAgro_Daily_$ts",
                        PdfPrintAdapter(this, file),
                        PrintAttributes.Builder()
                            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                            .setResolution(PrintAttributes.Resolution("pdf", "pdf", 300, 300))
                            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                            .build()
                    )
                } catch (e: Exception) {
                    showSnack("Print error: ${e.message}")
                }
            }
// WhatsApp is now handled by openPdfOnWhatsApp() called from setupButtons()

        // ── WHATSAPP ──────────────────────────────────────────────────────────
        if (openWhatsApp) {
            val waIntent = Intent(Intent.ACTION_SEND).apply {
                type      = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                `package` = "com.whatsapp"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                startActivity(waIntent)
            } catch (_: Exception) {
                try {
                    startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            },
                            "Share Report"
                        )
                    )
                } catch (_: Exception) {
                    showSnack("Could not share PDF")
                }
            }
        }
    }


    }
}

// ═══════════════════════════════════════════════════════════════════════════
// DashMaterialAdapter — NO grey horizontal lines between rows
// ═══════════════════════════════════════════════════════════════════════════
class DashMaterialAdapter(
    private val items: List<DashMaterialRow>
) : RecyclerView.Adapter<DashMaterialAdapter.VH>() {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvRank:   TextView = v.findViewById(R.id.tvDmRank)
        val tvName:   TextView = v.findViewById(R.id.tvDmName)
        val tvQty:    TextView = v.findViewById(R.id.tvDmQty)
        val tvPrice:  TextView = v.findViewById(R.id.tvDmPrice)
        val tvGst:    TextView = v.findViewById(R.id.tvDmGst)
        val tvAmount: TextView = v.findViewById(R.id.tvDmAmount)
        // Divider line — we hide it completely
//        val divider:  View?    = v.findViewById(R.id.viewDmDivider)
        val bar:      View     = v.findViewById(R.id.viewDmBar)
    }

    override fun onCreateViewHolder(p: ViewGroup, t: Int): VH =
        VH(LayoutInflater.from(p.context).inflate(R.layout.item_dash_material_row, p, false))

    override fun onBindViewHolder(h: VH, pos: Int) {
        val m   = items[pos]
        val max = items.maxOfOrNull { it.totalAmount } ?: 1.0
        h.tvRank.text   = "#${pos + 1}"
        h.tvName.text   = m.materialName
        h.tvGst.text    = m.unit
        h.tvQty.text    = formatQty(m.totalQty)
        h.tvPrice.text  = "₹${formatAmount(m.pricePerUnit)}"
        h.tvAmount.text = "₹${formatAmount(m.totalAmount)}"
        h.tvAmount.setTextColor(
            if (m.totalAmount < 0) Color.parseColor("#B71C1C") else Color.parseColor("#1565C0")
        )
        val pct = if (max > 0) (m.totalAmount / max).coerceIn(0.0, 1.0).toFloat() else 0f
        h.bar.post {
            val parent = h.bar.parent as? View ?: return@post
            val lp = h.bar.layoutParams
            lp.width = (parent.width * pct).toInt().coerceAtLeast(4)
            h.bar.layoutParams = lp
        }
        h.bar.setBackgroundColor(Color.parseColor("#BDBDBD"))

        // Hide the divider line completely — no grey lines between rows
//        h.divider?.visibility = View.GONE
    }

    override fun getItemCount() = items.size
}

// ═══════════════════════════════════════════════════════════════════════════
// DashNegPartyAdapter — kept for compilation safety but not used in UI
// ═══════════════════════════════════════════════════════════════════════════
class DashNegPartyAdapter(
    private val items: List<DashPartyRow>
) : RecyclerView.Adapter<DashNegPartyAdapter.VH>() {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvInitial: TextView = v.findViewById(R.id.tvDnpInitial)
        val tvName:    TextView = v.findViewById(R.id.tvDnpName)
        val tvSub:     TextView = v.findViewById(R.id.tvDnpSub)
        val tvNet:     TextView = v.findViewById(R.id.tvDnpNet)
    }

    override fun onCreateViewHolder(p: ViewGroup, t: Int): VH =
        VH(LayoutInflater.from(p.context).inflate(R.layout.item_dash_neg_party_row, p, false))

    override fun onBindViewHolder(h: VH, pos: Int) {
        val pr = items[pos]
        h.tvInitial.text = pr.partyName.take(1).uppercase()
        h.tvName.text    = pr.partyName
        h.tvSub.text     = if (pr.marko.isNotBlank()) pr.marko else pr.mobile
        h.tvNet.text     = "-₹${formatAmount(Math.abs(pr.netPayable))}"
    }

    override fun getItemCount() = items.size
}