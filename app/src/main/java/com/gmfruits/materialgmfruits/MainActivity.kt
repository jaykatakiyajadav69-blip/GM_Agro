// MainActivity.kt
package com.gmfruits.materialgmfruits

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private val partyList    = mutableListOf<Party>()
    private val materialList = mutableListOf<Material>()
    private val billItems    = mutableListOf<BillItem>()
    private val quantities   = mutableMapOf<String, Double>()

    private var transactionType = "SALE"

    // ── PARTY SELECTION (friend's approach) ──────────────────────────────────
    private var selectedPartyId:   String? = null
    private var selectedPartyName: String? = null

    // Friend's maps for party lookup
    private val partyNamesList = mutableListOf<String>()
    private val partyIdMap     = mutableMapOf<String, String>()
    private val partyMarkoMap  = mutableMapOf<String, String>()

    private var isPartyMode = true

    // Views
    private lateinit var etThekedarName:  TextInputEditText
    private lateinit var tilThekedarName: TextInputLayout
    private lateinit var spnParty:        Spinner          // ← replaces actvPartySearch
    private lateinit var tilPartySearch:  TextInputLayout
    private lateinit var tilWalkInName:   TextInputLayout
    private lateinit var etWalkInName:    TextInputEditText
    private lateinit var rbParty:         RadioButton
    private lateinit var rbWalkIn:        RadioButton

    private lateinit var btnTypeSale:    FrameLayout
    private lateinit var btnTypeReturn:  FrameLayout
    private lateinit var btnTypeStockIn: FrameLayout

    private lateinit var layoutReturnNotice:  LinearLayout
    private lateinit var layoutStockInNotice: LinearLayout

    private lateinit var rvMaterials: RecyclerView
    private lateinit var rvBillItems: RecyclerView

    private lateinit var tvSubTotal:       TextView
    private lateinit var tvTotalGst:       TextView
    private lateinit var tvGrandTotal:     TextView
    private lateinit var tvBillItemsLabel: TextView
    private lateinit var cardSummary:      CardView
    private lateinit var tvNoItems:        TextView

    private lateinit var btnSaveAndCreateBill: MaterialButton
    private lateinit var btnManageMaterials:   MaterialButton
    private lateinit var btnManageParties:     MaterialButton
    private lateinit var btnDailyReport:       MaterialButton
    private lateinit var btnReset:             MaterialButton

    private lateinit var tvTodayDate:         TextView
    private lateinit var tvTodaySalesAmount:  TextView
    private lateinit var tvTodayBillsCount:   TextView
    private lateinit var tvTodayPartiesCount: TextView

    private lateinit var billItemsAdapter: BillItemsAdapter
    private lateinit var materialsAdapter: MaterialsAdapter

    private lateinit var rootView: View

    // ── LIFECYCLE ─────────────────────────────────────────────────────────────
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        rootView = findViewById(android.R.id.content)
        initViews()
        setupRecyclerViews()
        setupTransactionTypeTabs()
        setupBuyerTypeToggle()
        setupPartySpinner()       // friend's spinner setup
        loadParties()
        loadMaterials()
        setupListeners()
        setTodayDate()
        loadTodayStats()
    }

    // ── SNACKBAR HELPERS ──────────────────────────────────────────────────────
    private fun showSuccess(message: String) {
        Snackbar.make(rootView, message, Snackbar.LENGTH_SHORT).apply {
            setBackgroundTint(resources.getColor(android.R.color.holo_green_dark, theme))
            setTextColor(resources.getColor(android.R.color.white, theme))
        }.show()
    }

    private fun showError(message: String) {
        Snackbar.make(rootView, message, Snackbar.LENGTH_LONG).apply {
            setBackgroundTint(resources.getColor(android.R.color.holo_red_dark, theme))
            setTextColor(resources.getColor(android.R.color.white, theme))
        }.show()
    }

    private fun showWarning(message: String) {
        Snackbar.make(rootView, message, Snackbar.LENGTH_LONG).apply {
            setBackgroundTint(resources.getColor(android.R.color.holo_orange_dark, theme))
            setTextColor(resources.getColor(android.R.color.white, theme))
        }.show()
    }

    @Suppress("unused")
    private fun showInfo(message: String) {
        Snackbar.make(rootView, message, Snackbar.LENGTH_SHORT).apply {
            setBackgroundTint(resources.getColor(android.R.color.holo_blue_dark, theme))
            setTextColor(resources.getColor(android.R.color.white, theme))
        }.show()
    }

    // ── INIT ──────────────────────────────────────────────────────────────────
    private fun initViews() {
        tilThekedarName      = findViewById(R.id.tilThekedarName)
        etThekedarName       = findViewById(R.id.etThekedarName)
        spnParty             = findViewById(R.id.spnParty)          // ← new spinner id
        tilPartySearch       = findViewById(R.id.tilPartySearch)
        tilWalkInName        = findViewById(R.id.tilWalkInName)
        etWalkInName         = findViewById(R.id.etWalkInName)
        rbParty              = findViewById(R.id.rbParty)
        rbWalkIn             = findViewById(R.id.rbWalkIn)
        btnTypeSale          = findViewById(R.id.btnTypeSale)
        btnTypeReturn        = findViewById(R.id.btnTypeReturn)
        btnTypeStockIn       = findViewById(R.id.btnTypeStockIn)
        layoutReturnNotice   = findViewById(R.id.layoutReturnNotice)
        layoutStockInNotice  = findViewById(R.id.layoutStockInNotice)
        rvMaterials          = findViewById(R.id.rvMaterials)
        rvBillItems          = findViewById(R.id.rvBillItems)
        tvSubTotal           = findViewById(R.id.tvSubTotal)
        tvTotalGst           = findViewById(R.id.tvTotalGst)
        tvGrandTotal         = findViewById(R.id.tvGrandTotal)
        tvBillItemsLabel     = findViewById(R.id.tvBillItemsLabel)
        cardSummary          = findViewById(R.id.cardSummary)
        tvNoItems            = findViewById(R.id.tvNoItems)
        btnSaveAndCreateBill = findViewById(R.id.btnSaveAndCreateBill)
        btnManageMaterials   = findViewById(R.id.btnManageMaterials)
        btnManageParties     = findViewById(R.id.btnManageParties)
        btnDailyReport       = findViewById(R.id.btnDailyReport)
        btnReset             = findViewById(R.id.btnReset)
        tvTodayDate          = findViewById(R.id.tvTodayDate)
        tvTodaySalesAmount   = findViewById(R.id.tvTodaySalesAmount)
        tvTodayBillsCount    = findViewById(R.id.tvTodayBillsCount)
        tvTodayPartiesCount  = findViewById(R.id.tvTodayPartiesCount)
    }

    // ── DATE ──────────────────────────────────────────────────────────────────
    private fun setTodayDate() {
        val sdf = SimpleDateFormat("dd MMM yyyy, EEE", Locale.getDefault())
        tvTodayDate.text = sdf.format(Date())
    }

    // ── TODAY STATS ───────────────────────────────────────────────────────────
    private fun loadTodayStats() {
        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0);      set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        db.collection(AppConstants.COLLECTION_MATERIAL_BILLS)
            .whereGreaterThanOrEqualTo("timestamp", todayStart)
            .addSnapshotListener { snapshot, _ ->
                val bills = snapshot?.documents ?: return@addSnapshotListener
                val totalSales = bills
                    .filter { it.getString("transactionType") != "RETURN" }
                    .sumOf { it.getDouble("grandTotal") ?: 0.0 }
                val uniqueParties = bills.mapNotNull { it.getString("partyId") }.toSet().size
                tvTodaySalesAmount.text  = "₹${formatAmount(totalSales)}"
                tvTodayBillsCount.text   = bills.size.toString()
                tvTodayPartiesCount.text = uniqueParties.toString()
            }
    }

    // ── TRANSACTION TYPE TABS ─────────────────────────────────────────────────
    private fun setupTransactionTypeTabs() {
        updateTabUI()
        btnTypeSale.setOnClickListener {
            if (transactionType == "STOCK_IN") clearAllQuantities()
            transactionType = "SALE"
            updateTabUI(); syncBillItems()
        }
        btnTypeReturn.setOnClickListener {
            if (transactionType == "STOCK_IN") clearAllQuantities()
            transactionType = "RETURN"
            updateTabUI(); syncBillItems()
        }
        btnTypeStockIn.setOnClickListener {
            clearAllQuantities()
            transactionType = "STOCK_IN"
            updateTabUI(); syncBillItems()
        }
    }

    private fun clearAllQuantities() {
        quantities.clear()
        materialList.forEach { quantities[it.id] = 0.0 }
        materialsAdapter.notifyDataSetChanged()
    }

    private fun updateTabUI() {
        listOf(btnTypeSale, btnTypeReturn, btnTypeStockIn).forEach { tab ->
            tab.setBackgroundResource(R.drawable.bg_tab_unselected)
            (tab.getChildAt(0) as? TextView)?.setTextColor(
                resources.getColor(android.R.color.holo_blue_dark, theme)
            )
        }
        val selectedTab = when (transactionType) {
            "RETURN"   -> btnTypeReturn
            "STOCK_IN" -> btnTypeStockIn
            else       -> btnTypeSale
        }
        selectedTab.setBackgroundResource(R.drawable.bg_tab_selected)
        (selectedTab.getChildAt(0) as? TextView)?.setTextColor(
            resources.getColor(android.R.color.white, theme)
        )

        layoutReturnNotice.visibility  = if (transactionType == "RETURN")   View.VISIBLE else View.GONE
        layoutStockInNotice.visibility = if (transactionType == "STOCK_IN") View.VISIBLE else View.GONE

        tvBillItemsLabel.text = when (transactionType) {
            "RETURN"   -> "Return Items"
            "STOCK_IN" -> "Stock In Items"
            else       -> "Bill Items"
        }
        updateSaveButtonText()

        if (transactionType == "STOCK_IN") {
            tilThekedarName.visibility = View.GONE
            rbParty.isEnabled  = false
            rbWalkIn.isEnabled = false
            tilPartySearch.visibility = View.GONE
            tilWalkInName.visibility  = View.GONE
            rvBillItems.visibility    = View.GONE
            tvNoItems.visibility      = View.GONE
            cardSummary.visibility    = View.GONE
            val cardBillItems = rvBillItems.parent?.parent as? com.google.android.material.card.MaterialCardView
            cardBillItems?.visibility = View.GONE
        } else {
            tilThekedarName.visibility = View.VISIBLE
            rbParty.isEnabled  = true
            rbWalkIn.isEnabled = true
            rvBillItems.visibility = View.VISIBLE
            val cardBillItems = rvBillItems.parent?.parent as? com.google.android.material.card.MaterialCardView
            cardBillItems?.visibility = View.VISIBLE
            applyBuyerTypeVisibility()
        }

        materialsAdapter.setStockInMode(transactionType == "STOCK_IN")
    }

    private fun updateSaveButtonText() {
        btnSaveAndCreateBill.text = when (transactionType) {
            "RETURN"   -> "Process Return"
            "STOCK_IN" -> "Add to Stock"
            "SALE"     -> if (isPartyMode) "Save" else "Create Bill"
            else       -> "Save"
        }
    }

    // ── BUYER TYPE TOGGLE ─────────────────────────────────────────────────────
    private fun setupBuyerTypeToggle() {
        rbParty.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                isPartyMode               = true
                etThekedarName.isEnabled  = true
                tilThekedarName.isEnabled = true
                tilThekedarName.hint      = "Thekedar Name"
                applyBuyerTypeVisibility()
                updateSaveButtonText()
            }
        }
        rbWalkIn.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                isPartyMode               = false
                etThekedarName.isEnabled  = true
                tilThekedarName.isEnabled = true
                tilThekedarName.hint      = "Mobile Number"
                tilThekedarName.error     = null
                clearPartySelection()
                applyBuyerTypeVisibility()
                updateSaveButtonText()
            }
        }
    }

    private fun clearPartySelection() {
        selectedPartyId   = null
        selectedPartyName = null
        tilPartySearch.error = null
        resetSpinnerToDefault()
    }

    private fun applyBuyerTypeVisibility() {
        tilPartySearch.visibility = if (isPartyMode) View.VISIBLE else View.GONE
        tilWalkInName.visibility  = if (isPartyMode) View.GONE    else View.VISIBLE
    }

    // ── RECYCLER VIEWS ────────────────────────────────────────────────────────
    private fun setupRecyclerViews() {
        materialsAdapter = MaterialsAdapter(materialList, quantities) { materialId, qty ->
            quantities[materialId] = qty
            syncBillItems()
        }
        rvMaterials.layoutManager = LinearLayoutManager(this)
        rvMaterials.adapter       = materialsAdapter
        rvMaterials.isNestedScrollingEnabled = false

        billItemsAdapter = BillItemsAdapter(billItems) { materialId ->
            quantities[materialId] = 0.0
            syncBillItems()
            materialsAdapter.notifyDataSetChanged()
        }
        rvBillItems.layoutManager = LinearLayoutManager(this)
        rvBillItems.adapter       = billItemsAdapter
        rvBillItems.isNestedScrollingEnabled = false
    }

    // ── PARTY SELECTION — FRIEND'S APPROACH ───────────────────────────────────

    /** Initial spinner setup — called once in onCreate */
    private fun setupPartySpinner() {
        resetSpinnerToDefault()
        spnParty.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_UP) {
                showPartySearchDialog()
            }
            true
        }
    }

    /** Reset spinner text back to placeholder */
    private fun resetSpinnerToDefault() {
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, listOf("Select Party ▾"))
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spnParty.adapter = adapter
    }

    /** Update spinner to show selected party name */
    private fun setSpinnerPartyName(name: String) {
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, listOf(name))
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spnParty.adapter = adapter
    }

    /** Load parties from Firestore into friend's maps */
    private fun loadParties() {
        db.collection(AppConstants.COLLECTION_PARTY_LIST)
            .addSnapshotListener { snapshot, _ ->
                partyList.clear()
                partyNamesList.clear()
                partyIdMap.clear()
                partyMarkoMap.clear()

                snapshot?.documents?.forEach { doc ->
                    val name  = doc.getString("partyName") ?: return@forEach
                    if (name.isBlank()) return@forEach
                    val id    = doc.id
                    val marko = doc.getString("marko") ?: ""
                    val mobile  = doc.getString("mobileNo")  ?: ""
                    val mobile2 = doc.getString("mobileNo2") ?: ""
                    val address = doc.getString("address")   ?: ""

                    partyList.add(
                        Party(
                            partyId   = id,
                            partyName = name,
                            mobileNo  = mobile,
                            mobileNo2 = mobile2,
                            marko     = marko,
                            address   = address
                        )
                    )
                    partyNamesList.add(name)
                    partyIdMap[name]   = id
                    partyMarkoMap[name] = marko
                }
                partyNamesList.sort()
            }
    }

    /** Friend's search dialog */
    private fun showPartySearchDialog() {
        val dialogLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(8, 8, 8, 8)
        }

        val etSearch = EditText(this).apply {
            hint = "Search party..."
            setPadding(20, 20, 20, 20)
        }

        val listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val scrollView = ScrollView(this).apply {
            addView(listContainer)
        }

        dialogLayout.addView(etSearch)
        dialogLayout.addView(scrollView)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Select Party")
            .setView(dialogLayout)
            .create()

        fun buildList(filter: String) {
            listContainer.removeAllViews()
            val filtered = if (filter.isEmpty()) partyNamesList
            else partyNamesList.filter { it.contains(filter, ignoreCase = true) }

            if (filtered.isEmpty()) {
                val tvEmpty = TextView(this).apply {
                    text = "No parties found"
                    textSize = 14f
                    setPadding(20, 30, 20, 30)
                    setTextColor(resources.getColor(android.R.color.darker_gray, theme))
                }
                listContainer.addView(tvEmpty)
                return
            }

            for (name in filtered) {
                val marko = partyMarkoMap[name] ?: ""
                val displayText = if (marko.isNotBlank()) "$name  ($marko)" else name

                val tv = TextView(this).apply {
                    text = displayText
                    textSize = 16f
                    setPadding(20, 22, 20, 22)
                    setTextColor(resources.getColor(android.R.color.black, theme))
                }

                // Divider
                val divider = View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, 1
                    )
                    setBackgroundColor(resources.getColor(android.R.color.darker_gray, theme))
                    alpha = 0.2f
                }

                tv.setOnClickListener {
                    // ✅ Set all three party fields — guaranteed never null after this
                    selectedPartyId   = partyIdMap[name]
                    selectedPartyName = name
                    tilPartySearch.error = null
                    setSpinnerPartyName(displayText)
                    dialog.dismiss()
                }

                listContainer.addView(tv)
                listContainer.addView(divider)
            }
        }

        buildList("")

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { buildList(s.toString()) }
            override fun beforeTextChanged(s: CharSequence?, i: Int, i1: Int, i2: Int) {}
            override fun onTextChanged(s: CharSequence?, i: Int, i1: Int, i2: Int) {}
        })

        dialog.show()
    }

    // ── MATERIALS ─────────────────────────────────────────────────────────────
    private fun loadMaterials() {
        db.collection(AppConstants.COLLECTION_MATERIAL_DETAILS)
            .addSnapshotListener { snapshot, _ ->
                materialList.clear()
                snapshot?.documents?.forEach { doc ->
                    materialList.add(
                        Material(
                            id           = doc.id,
                            name         = doc.getString("name")         ?: "",
                            pricePerUnit = doc.getDouble("pricePerUnit") ?: 0.0,
                            unit         = doc.getString("unit")         ?: "",
                            gstPercent   = doc.getDouble("gstPercent")   ?: 0.0,
                            stock        = doc.getDouble("stock")        ?: 0.0
                        )
                    )
                }
                quantities.clear()
                materialList.forEach { quantities[it.id] = 0.0 }
                materialsAdapter.notifyDataSetChanged()
            }
    }

    // ── BILL SYNC ─────────────────────────────────────────────────────────────
    private fun syncBillItems() {
        billItems.clear()
        materialList.forEach { mat ->
            val qty = quantities[mat.id] ?: 0.0
            if (qty > 0) {
                val base = mat.pricePerUnit * qty
                val gst  = if (mat.gstPercent > 0) base * mat.gstPercent / 100.0 else 0.0
                billItems.add(
                    BillItem(
                        materialId   = mat.id,
                        materialName = mat.name,
                        unit         = mat.unit,
                        pricePerUnit = mat.pricePerUnit,
                        gstPercent   = mat.gstPercent,
                        quantity     = qty,
                        baseAmount   = base,
                        gstAmount    = gst,
                        totalAmount  = base + gst
                    )
                )
            }
        }
        billItemsAdapter.notifyDataSetChanged()
        updateSummary()
    }

    private fun updateSummary() {
        if (transactionType == "STOCK_IN") { cardSummary.visibility = View.GONE; return }
        if (billItems.isEmpty()) {
            cardSummary.visibility = View.GONE; tvNoItems.visibility = View.VISIBLE; return
        }
        tvNoItems.visibility   = View.GONE
        cardSummary.visibility = View.VISIBLE
        val sub   = billItems.sumOf { it.baseAmount }
        val gst   = billItems.sumOf { it.gstAmount }
        val grand = billItems.sumOf { it.totalAmount }
        tvSubTotal.text   = "Sub: ₹${formatAmount(sub)}"
        tvTotalGst.text   = "GST: ₹${formatAmount(gst)}"
        tvGrandTotal.text = "₹${formatAmount(grand)}"
    }

    // ── LISTENERS ─────────────────────────────────────────────────────────────
    private fun setupListeners() {
        btnSaveAndCreateBill.setOnClickListener { if (validateTransaction()) saveTransaction() }
        btnReset.setOnClickListener             { resetForm() }
        btnManageMaterials.setOnClickListener   { startActivity(Intent(this, MaterialManagementActivity::class.java)) }
        btnManageParties.setOnClickListener     { startActivity(Intent(this, PartyManagementActivity::class.java)) }
        btnDailyReport.setOnClickListener       { startActivity(Intent(this, DailyReportActivity::class.java)) }
    }

    // ── VALIDATION ────────────────────────────────────────────────────────────
    private fun validateTransaction(): Boolean {
        var valid = true

        if (transactionType != "STOCK_IN") {
            if (isPartyMode) {
                if (etThekedarName.text.isNullOrBlank()) {
                    tilThekedarName.error = "Enter Thekedar name"
                    if (valid) etThekedarName.requestFocus()
                    valid = false
                } else {
                    tilThekedarName.error = null
                }

                if (selectedPartyId.isNullOrBlank()) {
                    tilPartySearch.error = "Please select a party from the list"
                    valid = false
                } else {
                    tilPartySearch.error = null
                }
            } else {
                if (etWalkInName.text.isNullOrBlank()) {
                    tilWalkInName.error = "Enter buyer name"
                    if (valid) etWalkInName.requestFocus()
                    valid = false
                } else {
                    tilWalkInName.error = null
                }
                if (etThekedarName.text.isNullOrBlank()) {
                    tilThekedarName.error = "Enter mobile number"
                    if (valid) etThekedarName.requestFocus()
                    valid = false
                } else {
                    tilThekedarName.error = null
                }
            }
        }

        if (billItems.isEmpty()) {
            showWarning("⚠️ Please add at least one item with quantity")
            valid = false
        }

        if (transactionType == "SALE") {
            for (item in billItems) {
                val material = materialList.find { it.id == item.materialId } ?: continue
                if (material.stock <= 0) {
                    showError("❌ ${material.name} is OUT OF STOCK")
                    valid = false; break
                }
                if (item.quantity > material.stock) {
                    showWarning("⚠️ ${material.name}: Only ${formatQty(material.stock)} ${material.unit} available")
                    valid = false; break
                }
            }
        }

        return valid
    }

    // ── SAVE TRANSACTION ──────────────────────────────────────────────────────
    private fun saveTransaction() {
        val thekedar  = if (isPartyMode) etThekedarName.text?.toString()?.trim() ?: "" else ""
        val sdf       = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.getDefault())
        val dateStr   = sdf.format(Date())
        val todayDate = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
        val sub       = billItems.sumOf { it.baseAmount }
        val gst       = billItems.sumOf { it.gstAmount }
        val grand     = billItems.sumOf { it.totalAmount }

        if (transactionType == "STOCK_IN") {
            updateStockForItems(isAddingStock = true)
            showSuccess("✅ Stock updated successfully!")
            resetFormStockIn()
            return
        }

        val partyId: String; val partyName: String
        val partyMobile: String; val marko: String

        if (isPartyMode) {
            val party = partyList.find { it.partyId == selectedPartyId }
            if (party == null) { showError("Party not found. Please re-select."); return }
            partyId     = party.partyId
            partyName   = party.partyName
            partyMobile = party.mobileNo.ifBlank { party.mobileNo2 }
            marko       = party.marko
        } else {
            partyId     = "WALKIN"
            partyName   = etWalkInName.text?.toString()?.trim() ?: "Walk-in"
            partyMobile = etThekedarName.text?.toString()?.trim() ?: ""
            marko       = ""
        }

        if (transactionType == "SALE" && isPartyMode) {
            checkAndSaveDailyBill(partyId, partyName, partyMobile, marko,
                thekedar, dateStr, todayDate, sub, gst, grand)
        } else {
            getNextBillNumber { billNo ->
                val bill = buildBillMap(billNo, thekedar, partyId, partyName, partyMobile,
                    marko, sub, gst, grand, dateStr, todayDate, transactionType)
                db.collection(AppConstants.COLLECTION_MATERIAL_BILLS).document(billNo).set(bill)
                    .addOnSuccessListener {
                        if (transactionType == "RETURN") {
                            updateStockForItems(isAddingStock = true)
                            updatePartyBalance(partyId, -grand)
                        } else {
                            updateStockForItems(isAddingStock = false)
                        }
                        showSuccess("✅ $billNo saved successfully!")
                        resetForm()
                    }
                    .addOnFailureListener { showError("Save failed: ${it.message}") }
            }
        }
    }

    private fun checkAndSaveDailyBill(
        partyId: String, partyName: String, partyMobile: String, marko: String,
        thekedar: String, dateStr: String, todayDate: String,
        sub: Double, gst: Double, grand: Double
    ) {
        btnSaveAndCreateBill.isEnabled = false
        btnSaveAndCreateBill.text      = "Saving…"

        db.collection(AppConstants.COLLECTION_MATERIAL_BILLS)
            .whereEqualTo("partyId", partyId)
            .whereEqualTo("todayDate", todayDate)
            .whereEqualTo("transactionType", "SALE")
            .get()
            .addOnSuccessListener { snap ->
                if (!snap.isEmpty) {
                    val existingDoc = snap.documents[0]
                    val existingId  = existingDoc.id
                    @Suppress("UNCHECKED_CAST")
                    val existingItems = (existingDoc.get("items") as? List<Map<String, Any>>)
                        ?.map { mapToSavedBillItem(it) }?.toMutableList() ?: mutableListOf()

                    billItems.forEach { newItem ->
                        val idx = existingItems.indexOfFirst { it.materialId == newItem.materialId }
                        if (idx >= 0) {
                            val old = existingItems[idx]
                            val mergedBase = old.baseAmount + newItem.baseAmount
                            val mergedGst  = old.gstAmount  + newItem.gstAmount
                            existingItems[idx] = old.copy(
                                quantity    = old.quantity + newItem.quantity,
                                baseAmount  = mergedBase,
                                gstAmount   = mergedGst,
                                totalAmount = mergedBase + mergedGst
                            )
                        } else { existingItems.add(newItem) }
                    }

                    val newSub   = existingItems.sumOf { it.baseAmount }
                    val newGst   = existingItems.sumOf { it.gstAmount }
                    val newGrand = existingItems.sumOf { it.totalAmount }

                    db.collection(AppConstants.COLLECTION_MATERIAL_BILLS).document(existingId)
                        .update(mapOf(
                            "items" to existingItems.map { it.toMap() },
                            "subTotal"    to newSub, "totalGst" to newGst,
                            "grandTotal"  to newGrand, "dateString" to dateStr,
                            "lastUpdated" to System.currentTimeMillis()
                        ))
                        .addOnSuccessListener {
                            updateStockForItems(isAddingStock = false)
                            updatePartyBalance(partyId, grand)
                            showSuccess("✅ Bill updated ($existingId)")
                            resetFormAndEnableBtn()
                        }
                        .addOnFailureListener { showError("Update failed: ${it.message}"); resetFormAndEnableBtn() }
                } else {
                    getNextBillNumber { billNo ->
                        val bill = buildBillMap(billNo, thekedar, partyId, partyName, partyMobile,
                            marko, sub, gst, grand, dateStr, todayDate, "SALE")
                        db.collection(AppConstants.COLLECTION_MATERIAL_BILLS).document(billNo).set(bill)
                            .addOnSuccessListener {
                                updateStockForItems(isAddingStock = false)
                                updatePartyBalance(partyId, grand)
                                showSuccess("✅ $billNo created!")
                                resetFormAndEnableBtn()
                            }
                            .addOnFailureListener { showError("Save failed: ${it.message}"); resetFormAndEnableBtn() }
                    }
                }
            }
            .addOnFailureListener { showError("Error: ${it.message}"); resetFormAndEnableBtn() }
    }

    private fun resetFormAndEnableBtn() {
        btnSaveAndCreateBill.isEnabled = true
        updateSaveButtonText()
        resetForm()
    }

    private fun updateStockForItems(isAddingStock: Boolean) {
        billItems.forEach { item ->
            val ref = db.collection(AppConstants.COLLECTION_MATERIAL_DETAILS).document(item.materialId)
            db.runTransaction { t ->
                val current = t.get(ref).getDouble("stock") ?: 0.0
                t.update(ref, "stock", if (isAddingStock) current + item.quantity else maxOf(0.0, current - item.quantity))
            }
        }
    }

    private fun updatePartyBalance(partyId: String, amount: Double) {
        if (partyId == "WALKIN") return
        val ref = db.collection(AppConstants.COLLECTION_PARTY_LIST).document(partyId)
        db.runTransaction { t ->
            val current = t.get(ref).getDouble("balance") ?: 0.0
            t.update(ref, "balance", current + amount)
        }
    }

    private fun buildBillMap(
        billNo: String, thekedar: String,
        partyId: String, partyName: String, partyMobile: String, marko: String,
        sub: Double, gst: Double, grand: Double,
        dateStr: String, todayDate: String, txType: String
    ): Map<String, Any> = mapOf(
        "billNo" to billNo, "thekedarName" to thekedar, "partyId" to partyId,
        "partyName" to partyName, "partyMobile" to partyMobile, "marko" to marko,
        "items" to billItems.map { it.toMap() },
        "subTotal" to sub, "totalGst" to gst, "grandTotal" to grand,
        "timestamp" to System.currentTimeMillis(), "dateString" to dateStr,
        "todayDate" to todayDate, "transactionType" to txType
    )

    private fun getNextBillNumber(callback: (String) -> Unit) {
        val counterRef = db.collection("counters").document("material_bill")
        db.runTransaction { t ->
            val snap    = t.get(counterRef)
            val nextVal = (snap.getLong("count") ?: 0L) + 1L
            t.set(counterRef, mapOf("count" to nextVal)); nextVal
        }.addOnSuccessListener { nextVal ->
            val prefix = when (transactionType) { "RETURN" -> "RET"; "STOCK_IN" -> "STK"; else -> "MAT" }
            callback("$prefix-%05d".format(nextVal))
        }.addOnFailureListener {
            callback("MAT-${System.currentTimeMillis().toString().takeLast(8)}")
        }
    }

    private fun resetFormStockIn() {
        billItems.clear()
        quantities.clear()
        materialList.forEach { quantities[it.id] = 0.0 }
        materialsAdapter.notifyDataSetChanged()
        billItemsAdapter.notifyDataSetChanged()
        updateSummary()
    }

    private fun resetForm() {
        billItems.clear()
        quantities.clear()
        materialList.forEach { quantities[it.id] = 0.0 }
        materialsAdapter.notifyDataSetChanged()
        billItemsAdapter.notifyDataSetChanged()

        etThekedarName.text?.clear()
        tilThekedarName.hint  = "Thekedar Name"
        tilThekedarName.error = null
        tilWalkInName.error   = null
        etWalkInName.text?.clear()

        // ✅ Simple, clean party reset — no watchers, no suppress flags needed
        selectedPartyId   = null
        selectedPartyName = null
        tilPartySearch.error = null
        resetSpinnerToDefault()

        rbParty.isChecked         = true
        isPartyMode               = true
        etThekedarName.isEnabled  = true
        tilThekedarName.isEnabled = true
        applyBuyerTypeVisibility()
        updateSaveButtonText()
        updateSummary()
    }

    private fun mapToSavedBillItem(map: Map<String, Any>): BillItem = BillItem(
        materialId   = map["materialId"]   as? String ?: "",
        materialName = map["materialName"] as? String ?: "",
        unit         = map["unit"]         as? String ?: "",
        pricePerUnit = (map["pricePerUnit"] as? Number)?.toDouble() ?: 0.0,
        gstPercent   = (map["gstPercent"]  as? Number)?.toDouble() ?: 0.0,
        quantity     = (map["quantity"]    as? Number)?.toDouble() ?: 0.0,
        baseAmount   = (map["baseAmount"]  as? Number)?.toDouble() ?: 0.0,
        gstAmount    = (map["gstAmount"]   as? Number)?.toDouble() ?: 0.0,
        totalAmount  = (map["totalAmount"] as? Number)?.toDouble() ?: 0.0
    )
}

// ═══════════════════════════════════════════════════════════════════════════
// Extension: BillItem → Map (for Firestore)
// ═══════════════════════════════════════════════════════════════════════════
fun BillItem.toMap(): Map<String, Any> = mapOf(
    "materialId" to materialId, "materialName" to materialName, "unit" to unit,
    "pricePerUnit" to pricePerUnit, "gstPercent" to gstPercent, "quantity" to quantity,
    "baseAmount" to baseAmount, "gstAmount" to gstAmount, "totalAmount" to totalAmount
)

// ═══════════════════════════════════════════════════════════════════════════
// Utility
// ═══════════════════════════════════════════════════════════════════════════
fun formatAmount(n: Double): String =
    if (n == Math.floor(n) && !n.isInfinite()) n.toLong().toString() else "%.2f".format(n)

fun formatQty(n: Double): String =
    if (n == Math.floor(n) && !n.isInfinite()) n.toLong().toString() else "%.2f".format(n)

// ═══════════════════════════════════════════════════════════════════════════
// MaterialsAdapter
// ═══════════════════════════════════════════════════════════════════════════
class MaterialsAdapter(
    private val materials: List<Material>,
    private val quantities: MutableMap<String, Double>,
    private val onQtyChanged: (String, Double) -> Unit
) : RecyclerView.Adapter<MaterialsAdapter.VH>() {

    private var isStockInMode = false
    fun setStockInMode(v: Boolean) { isStockInMode = v; notifyDataSetChanged() }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvName:  TextView = v.findViewById(R.id.tvMaterialName)
        val tvPrice: TextView = v.findViewById(R.id.tvMaterialPrice)
        val tvStock: TextView = v.findViewById(R.id.tvMaterialStock)
        val etQty:   EditText = v.findViewById(R.id.etMaterialQty)
        val tvTotal: TextView = v.findViewById(R.id.tvMaterialTotal)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_material_row, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val mat = materials[position]
        val qty = quantities[mat.id] ?: 0.0

        holder.tvName.text  = mat.name
        val gstStr = if (mat.gstPercent > 0) " +GST ${formatQty(mat.gstPercent)}%" else ""
        holder.tvPrice.text = "₹${formatAmount(mat.pricePerUnit)}/${mat.unit}$gstStr"

        val stock = mat.stock
        holder.tvStock.text = formatQty(stock)
        holder.tvStock.setTextColor(
            if (stock <= 0) holder.itemView.context.resources.getColor(android.R.color.holo_red_dark, null)
            else            holder.itemView.context.resources.getColor(android.R.color.holo_green_dark, null)
        )

        (holder.etQty.tag as? TextWatcher)?.let { holder.etQty.removeTextChangedListener(it) }
        holder.etQty.setText(if (qty == 0.0) "" else formatQty(qty))

        holder.etQty.hint = "0"

        fun updateTotal() {
            if (isStockInMode) { holder.tvTotal.text = ""; holder.tvTotal.visibility = View.INVISIBLE; return }
            holder.tvTotal.visibility = View.VISIBLE
            val q    = quantities[mat.id] ?: 0.0
            val base = mat.pricePerUnit * q
            val gst  = if (mat.gstPercent > 0) base * mat.gstPercent / 100.0 else 0.0
            holder.tvTotal.text = if (q > 0) "₹${formatAmount(base + gst)}" else ""
        }
        updateTotal()

        val watcher = object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val q = s.toString().toDoubleOrNull() ?: 0.0
                quantities[mat.id] = q; updateTotal(); onQtyChanged(mat.id, q)
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        }
        holder.etQty.tag = watcher
        holder.etQty.addTextChangedListener(watcher)
    }

    override fun getItemCount() = materials.size
}

// ═══════════════════════════════════════════════════════════════════════════
// BillItemsAdapter
// ═══════════════════════════════════════════════════════════════════════════
class BillItemsAdapter(
    private val items: MutableList<BillItem>,
    private val onDelete: (String) -> Unit
) : RecyclerView.Adapter<BillItemsAdapter.VH>() {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvName:     TextView    = v.findViewById(R.id.tvItemName)
        val tvQtyPrice: TextView    = v.findViewById(R.id.tvQtyPrice)
        val tvGst:      TextView    = v.findViewById(R.id.tvGst)
        val tvTotal:    TextView    = v.findViewById(R.id.tvItemTotal)
        val btnDelete:  ImageButton = v.findViewById(R.id.btnDeleteItem)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_bill_row, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.tvName.text     = item.materialName
        holder.tvQtyPrice.text = "${formatQty(item.quantity)} ${item.unit} × ₹${formatAmount(item.pricePerUnit)}"
        if (item.gstPercent > 0) {
            holder.tvGst.visibility = View.VISIBLE
            holder.tvGst.text = "GST ${formatQty(item.gstPercent)}%: ₹${formatAmount(item.gstAmount)}"
        } else {
            holder.tvGst.visibility = View.GONE
        }
        holder.tvTotal.text = "₹${formatAmount(item.totalAmount)}"
        holder.btnDelete.setOnClickListener { onDelete(item.materialId) }
    }

    override fun getItemCount() = items.size
}