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
import com.google.android.material.bottomsheet.BottomSheetDialog

class MainActivity : AppCompatActivity() {


    private lateinit var btnOverflowMenu: TextView
    private val db = FirebaseFirestore.getInstance()
    private val partyList    = mutableListOf<Party>()
    private val materialList = mutableListOf<Material>()
    private val billItems    = mutableListOf<BillItem>()
    private val quantities   = mutableMapOf<String, Double>()

    private var transactionType = "SALE"

    // ── PARTY SELECTION ───────────────────────────────────────────────────────
    private var selectedPartyId:   String? = null
    private var selectedPartyName: String? = null
    private val partyNamesList = mutableListOf<String>()
    private val partyIdMap     = mutableMapOf<String, String>()
    private val partyMarkoMap  = mutableMapOf<String, String>()

    // ── Stores the existing today's bill doc id for the selected party ────────
    private var todayBillDocId: String? = null

    // ── Quantities that ALREADY exist in today's bill (before user adds more) ─
    private val existingBillQuantities = mutableMapOf<String, Double>()

    // ── BillItems built from existing today's bill (shown read-only) ──────────
    private val existingBillItems = mutableListOf<BillItem>()

    private var isPartyMode = true

    // ─── EXISTING VIEWS (unchanged) ───────────────────────────────────────────
    private lateinit var etThekedarName:  TextInputEditText
    private lateinit var tilThekedarName: TextInputLayout
    private lateinit var spnParty:        Spinner
    private lateinit var tilPartySearch:  TextInputLayout
    private lateinit var tilWalkInName:   TextInputLayout
    private lateinit var etWalkInName:    TextInputEditText
    private lateinit var rbParty:         RadioButton
    private lateinit var rbWalkIn:        RadioButton
    private lateinit var tilVehicleNo:    TextInputLayout
    private lateinit var etVehicleNo:     TextInputEditText
    private lateinit var btnTypeSale:     FrameLayout
    private lateinit var btnTypeReturn:   FrameLayout
    private lateinit var btnTypeStockIn:  FrameLayout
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
    private lateinit var tvTodayPartiesCount: TextView
    private lateinit var cardBillDetails: com.google.android.material.card.MaterialCardView
    private lateinit var rgBuyerType:     RadioGroup

    // ─── NEW STAFF FIELDS — PARTY MODE ───────────────────────────────────────
    private lateinit var tilThekedarMobile: TextInputLayout
    private lateinit var etThekedarMobile:  TextInputEditText
    private lateinit var tilPackerName:     TextInputLayout
    private lateinit var etPackerName:      TextInputEditText
    private lateinit var tilPackerMobile:   TextInputLayout
    private lateinit var etPackerMobile:    TextInputEditText

    // ─── NEW STAFF FIELDS — CUSTOMER MODE ────────────────────────────────────
    private lateinit var tilCustomerMobile:    TextInputLayout
    private lateinit var etCustomerMobile:     TextInputEditText
    private lateinit var tilDriverMobile:      TextInputLayout
    private lateinit var etDriverMobile:       TextInputEditText
    private lateinit var tilSupervisorName:    TextInputLayout
    private lateinit var etSupervisorName:     TextInputEditText
    private lateinit var tilSupervisorMobile:  TextInputLayout
    private lateinit var etSupervisorMobile:   TextInputEditText
    private lateinit var tilThekedarNameCust:  TextInputLayout
    private lateinit var etThekedarNameCust:   TextInputEditText
    private lateinit var tilThekedarMobileCust: TextInputLayout
    private lateinit var etThekedarMobileCust:  TextInputEditText
    private lateinit var tilPackerNameCust:    TextInputLayout
    private lateinit var etPackerNameCust:     TextInputEditText
    private lateinit var tilPackerMobileCust:  TextInputLayout
    private lateinit var etPackerMobileCust:   TextInputEditText

    private lateinit var billItemsAdapter:         BillItemsAdapter
    private lateinit var materialsAdapter:          MaterialsAdapter
    private lateinit var existingBillItemsAdapter: ExistingBillItemsAdapter

    private var tvExistingItemsLabel: TextView? = null
    private var rvExistingBillItemsView: RecyclerView? = null
    private var dividerExistingNew: View? = null
    private var tvNewItemsLabel: TextView? = null

    private lateinit var rootView: View

    // ── LIFECYCLE ─────────────────────────────────────────────────────────────
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        rootView = findViewById(android.R.id.content)

        // ── ONE-TIME PARTY IMPORT — remove after first run ──────────────────
        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        if (!prefs.getBoolean("party_import_done", false)) {
            PartyImporter.importAllParties(this) {
                prefs.edit().putBoolean("party_import_done", true).apply()
            }
        }
        // ── END ONE-TIME IMPORT ─────────────────────────────────────────────

        initViews()
        setupRecyclerViews()
        setupTransactionTypeTabs()
        setupBuyerTypeToggle()
        setupPartySpinner()
        loadParties()
        loadMaterials()
        setupListeners()
        setTodayDate()
        loadTodayStats()
        deleteExpiredBills()
    }

    // ── SNACKBAR HELPERS ──────────────────────────────────────────────────────
    private fun showSuccess(msg: String) = Snackbar.make(rootView, msg, Snackbar.LENGTH_SHORT).apply {
        setBackgroundTint(resources.getColor(android.R.color.holo_green_dark, theme))
        setTextColor(resources.getColor(android.R.color.white, theme))
    }.show()

    private fun showError(msg: String) = Snackbar.make(rootView, msg, Snackbar.LENGTH_LONG).apply {
        setBackgroundTint(resources.getColor(android.R.color.holo_red_dark, theme))
        setTextColor(resources.getColor(android.R.color.white, theme))
    }.show()

    private fun showWarning(msg: String) = Snackbar.make(rootView, msg, Snackbar.LENGTH_LONG).apply {
        setBackgroundTint(resources.getColor(android.R.color.holo_orange_dark, theme))
        setTextColor(resources.getColor(android.R.color.white, theme))
    }.show()

    private fun showInfo(msg: String) = Snackbar.make(rootView, msg, Snackbar.LENGTH_SHORT).apply {
        setBackgroundTint(resources.getColor(android.R.color.holo_blue_dark, theme))
        setTextColor(resources.getColor(android.R.color.white, theme))
    }.show()

    // ── INIT ──────────────────────────────────────────────────────────────────
    private fun initViews() {
        tilThekedarName      = findViewById(R.id.tilThekedarName)
        etThekedarName       = findViewById(R.id.etThekedarName)
        spnParty             = findViewById(R.id.spnParty)
        tilPartySearch       = findViewById(R.id.tilPartySearch)
        tilWalkInName        = findViewById(R.id.tilWalkInName)
        etWalkInName         = findViewById(R.id.etWalkInName)
        rbParty              = findViewById(R.id.rbParty)
        rbWalkIn             = findViewById(R.id.rbWalkIn)
        tilVehicleNo         = findViewById(R.id.tilVehicleNo)
        etVehicleNo          = findViewById(R.id.etVehicleNo)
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
        tvTodayPartiesCount  = findViewById(R.id.tvTodayPartiesCount)
        cardBillDetails      = findViewById(R.id.cardBillDetails)
        rgBuyerType          = findViewById(R.id.rgBuyerType)

        tilThekedarMobile = findViewById(R.id.tilThekedarMobile)
        etThekedarMobile  = findViewById(R.id.etThekedarMobile)
        tilPackerName     = findViewById(R.id.tilPackerName)
        etPackerName      = findViewById(R.id.etPackerName)
        tilPackerMobile   = findViewById(R.id.tilPackerMobile)
        etPackerMobile    = findViewById(R.id.etPackerMobile)

        tilCustomerMobile     = findViewById(R.id.tilCustomerMobile)
        etCustomerMobile      = findViewById(R.id.etCustomerMobile)
        tilDriverMobile       = findViewById(R.id.tilDriverMobile)
        etDriverMobile        = findViewById(R.id.etDriverMobile)
        tilSupervisorName     = findViewById(R.id.tilSupervisorName)
        etSupervisorName      = findViewById(R.id.etSupervisorName)
        tilSupervisorMobile   = findViewById(R.id.tilSupervisorMobile)
        etSupervisorMobile    = findViewById(R.id.etSupervisorMobile)
        tilThekedarNameCust   = findViewById(R.id.tilThekedarNameCust)
        etThekedarNameCust    = findViewById(R.id.etThekedarNameCust)
        tilThekedarMobileCust = findViewById(R.id.tilThekedarMobileCust)
        etThekedarMobileCust  = findViewById(R.id.etThekedarMobileCust)
        tilPackerNameCust     = findViewById(R.id.tilPackerNameCust)
        etPackerNameCust      = findViewById(R.id.etPackerNameCust)
        tilPackerMobileCust   = findViewById(R.id.tilPackerMobileCust)
        etPackerMobileCust    = findViewById(R.id.etPackerMobileCust)
        btnOverflowMenu = findViewById(R.id.btnOverflowMenu)
    }

    private fun setTodayDate() {
        tvTodayDate.text = SimpleDateFormat("dd MMM yyyy, EEE", Locale.getDefault()).format(Date())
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
                    .filter { it.getString("transactionType") == "SALE" }
                    .sumOf { it.getDouble("grandTotal") ?: 0.0 }

                val totalReturns = bills
                    .filter { it.getString("transactionType") == "RETURN" }
                    .sumOf { it.getDouble("grandTotal") ?: 0.0 }

                val uniqueParties = bills
                    .filter { it.getString("transactionType") != "RETURN" && it.getString("transactionType") != "STOCK_IN" }
                    .mapNotNull { it.getString("partyId") }
                    .toSet().size

                tvTodaySalesAmount.text  = "₹${formatAmount(totalSales - totalReturns)}"
                tvTodayPartiesCount.text = uniqueParties.toString()
            }
    }

    // ── AUTO-DELETE bills older than 30 days ──────────────────────────────────
// Runs once on app start, silently in background.
// Deletes BOTH MAT- and RET- bills where todayDate is more than 30 days ago.
// No UI impact — failures are silently ignored.
    private fun deleteExpiredBills() {
        val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())

        // Build set of date strings for the last 30 days (inclusive) — these are SAFE, do NOT delete
        val safeDates = mutableSetOf<String>()
        val cal = Calendar.getInstance()
        repeat(31) {   // today + 30 days back = 31 dates
            safeDates.add(sdf.format(cal.time))
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }

        // Query ALL bills, then filter client-side for todayDate NOT in safeDates
        // This avoids any timestamp dependency — works even on old records with no timestamp
        db.collection(AppConstants.COLLECTION_MATERIAL_BILLS)
            .get()
            .addOnSuccessListener { snap ->
                if (snap.isEmpty) return@addOnSuccessListener

                val toDelete = snap.documents.filter { doc ->
                    val todayDateField = doc.getString("todayDate") ?: ""
                    // Delete if todayDate is set AND not in the safe (last 30 days) set
                    todayDateField.isNotBlank() && todayDateField !in safeDates
                }

                if (toDelete.isEmpty()) return@addOnSuccessListener

                // Batch delete in chunks of 500 (Firestore limit)
                var start = 0
                while (start < toDelete.size) {
                    val batch = db.batch()
                    val end   = minOf(start + 500, toDelete.size)
                    toDelete.subList(start, end).forEach { doc ->
                        batch.delete(doc.reference)
                    }
                    batch.commit()
                    start = end
                }
            }
            .addOnFailureListener { /* silently ignore */ }
    }

    // ── TRANSACTION TYPE TABS ─────────────────────────────────────────────────
    private fun setupTransactionTypeTabs() {
        updateTabUI()
        btnTypeSale.setOnClickListener {
            clearAllQuantities()
            transactionType = "SALE"
            updateTabUI()
            syncBillItems()
        }
        btnTypeReturn.setOnClickListener {
            clearAllQuantities()
            transactionType = "RETURN"
            updateTabUI()
            syncBillItems()
        }
        btnTypeStockIn.setOnClickListener {
            clearAllQuantities()
            transactionType = "STOCK_IN"
            updateTabUI()
            syncBillItems()
        }
    }

    private fun clearAllQuantities() {
        quantities.clear()
        existingBillQuantities.clear()
        existingBillItems.clear()
        todayBillDocId = null
        selectedPartyId   = null
        selectedPartyName = null
        resetSpinnerToDefault()
        materialList.forEach { quantities[it.id] = 0.0 }
        if (::materialsAdapter.isInitialized) materialsAdapter.notifyDataSetChanged()
        if (::existingBillItemsAdapter.isInitialized) existingBillItemsAdapter.notifyDataSetChanged()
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
            cardBillDetails.visibility = View.GONE
            rvBillItems.visibility = View.GONE
            tvNoItems.visibility   = View.GONE
            cardSummary.visibility = View.GONE
            val cardBillItems = rvBillItems.parent?.parent as? com.google.android.material.card.MaterialCardView
            cardBillItems?.visibility = View.GONE
        } else {
            cardBillDetails.visibility = View.VISIBLE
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
            "SALE"     -> "Save Bill"
            else       -> "Save"
        }
    }

    // ── BUYER TYPE TOGGLE ─────────────────────────────────────────────────────
    private fun setupBuyerTypeToggle() {
        rbParty.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                isPartyMode = true
                etThekedarName.isEnabled  = true
                tilThekedarName.isEnabled = true
                tilThekedarName.hint      = "Thekedar Name"
                applyBuyerTypeVisibility()
                updateSaveButtonText()
            }
        }
        rbWalkIn.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                isPartyMode = false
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
        todayBillDocId    = null
        existingBillQuantities.clear()
        existingBillItems.clear()
        tilPartySearch.error = null
        resetSpinnerToDefault()
        quantities.clear()
        materialList.forEach { quantities[it.id] = 0.0 }
        materialsAdapter.notifyDataSetChanged()
        if (::existingBillItemsAdapter.isInitialized) existingBillItemsAdapter.notifyDataSetChanged()
        syncBillItems()
    }

    // ── applyBuyerTypeVisibility ──────────────────────────────────────────────
    private fun applyBuyerTypeVisibility() {
        if (isPartyMode) {
            findViewById<LinearLayout>(R.id.rowThekedarParty).visibility = View.VISIBLE
            findViewById<LinearLayout>(R.id.rowPackerParty).visibility   = View.VISIBLE
            tilPartySearch.visibility = View.VISIBLE

            findViewById<LinearLayout>(R.id.rowCustomerNameMobile).visibility = View.GONE
            findViewById<LinearLayout>(R.id.rowVehicleDriver).visibility      = View.GONE
            findViewById<LinearLayout>(R.id.rowSupervisor).visibility         = View.GONE
            findViewById<LinearLayout>(R.id.rowThekedarCust).visibility       = View.GONE
            findViewById<LinearLayout>(R.id.rowPackerCust).visibility         = View.GONE
        } else {
            tilPartySearch.visibility = View.GONE
            findViewById<LinearLayout>(R.id.rowCustomerNameMobile).visibility = View.VISIBLE
            findViewById<LinearLayout>(R.id.rowVehicleDriver).visibility      =
                if (transactionType == "SALE") View.VISIBLE else View.GONE
            findViewById<LinearLayout>(R.id.rowSupervisor).visibility         = View.VISIBLE
            findViewById<LinearLayout>(R.id.rowThekedarCust).visibility       = View.VISIBLE
            findViewById<LinearLayout>(R.id.rowPackerCust).visibility         = View.VISIBLE

            findViewById<LinearLayout>(R.id.rowThekedarParty).visibility = View.GONE
            findViewById<LinearLayout>(R.id.rowPackerParty).visibility   = View.GONE
        }
    }

    // ── RECYCLER VIEWS ────────────────────────────────────────────────────────
    private fun setupRecyclerViews() {
        materialsAdapter = MaterialsAdapter(
            materials    = materialList,
            quantities   = quantities,
            existingQtys = existingBillQuantities,
            onQtyChanged = { materialId, qty ->
                quantities[materialId] = qty
                syncBillItems()
            }
        )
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

        existingBillItemsAdapter = ExistingBillItemsAdapter(existingBillItems)
        setupExistingBillRecyclerView()
    }

    private fun setupExistingBillRecyclerView() {
        rvExistingBillItemsView = try { findViewById(R.id.rvExistingBillItems) } catch (e: Exception) { null }
        tvExistingItemsLabel    = try { findViewById(R.id.tvExistingItemsLabel) } catch (e: Exception) { null }
        dividerExistingNew      = try { findViewById(R.id.dividerExistingNew)   } catch (e: Exception) { null }
        tvNewItemsLabel         = try { findViewById(R.id.tvNewItemsLabel)      } catch (e: Exception) { null }

        rvExistingBillItemsView?.let {
            it.layoutManager = LinearLayoutManager(this)
            it.adapter       = existingBillItemsAdapter
            it.isNestedScrollingEnabled = false
        }
    }

    private fun updateExistingItemsVisibility() {
        val hasExisting = existingBillItems.isNotEmpty()
        val hasNew      = billItems.isNotEmpty()
        tvExistingItemsLabel?.visibility    = if (hasExisting) View.VISIBLE else View.GONE
        rvExistingBillItemsView?.visibility = if (hasExisting) View.VISIBLE else View.GONE
        dividerExistingNew?.visibility      = if (hasExisting && hasNew) View.VISIBLE else View.GONE
        tvNewItemsLabel?.visibility         = if (hasExisting && hasNew) View.VISIBLE else View.GONE
    }

    // ── PARTY SPINNER + SEARCH DIALOG ────────────────────────────────────────
    private fun setupPartySpinner() {
        resetSpinnerToDefault()
        spnParty.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_UP) showPartySearchDialog()
            true
        }
    }

    private fun resetSpinnerToDefault() {
        spnParty.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_item, listOf("Select Party ▾")
        ).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
    }

    private fun setSpinnerPartyName(displayName: String) {
        spnParty.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_item, listOf(displayName)
        ).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
    }

    private fun loadParties() {
        db.collection(AppConstants.COLLECTION_PARTY_LIST)
            .addSnapshotListener { snapshot, _ ->
                partyList.clear(); partyNamesList.clear()
                partyIdMap.clear(); partyMarkoMap.clear()
                snapshot?.documents?.forEach { doc ->
                    val name = doc.getString("partyName") ?: return@forEach
                    if (name.isBlank()) return@forEach
                    val id    = doc.id
                    val marko = doc.getString("marko") ?: ""
                    partyList.add(
                        Party(
                            partyId   = id, partyName = name,
                            mobileNo  = doc.getString("mobileNo")  ?: "",
                            mobileNo2 = doc.getString("mobileNo2") ?: "",
                            marko     = marko, address = doc.getString("address") ?: ""
                        )
                    )
                    partyNamesList.add(name)
                    partyIdMap[name]    = id
                    partyMarkoMap[name] = marko
                }
                partyNamesList.sort()
            }
    }

    private fun showPartySearchDialog() {
        // ── BottomSheetDialog — premium, responsive on phone + tablet ─────────
        val dialog = BottomSheetDialog(this, R.style.PartyPickerBottomSheet)

        // ── Root layout ────────────────────────────────────────────────────────
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // ── Header bar ─────────────────────────────────────────────────────────
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(android.graphics.Color.parseColor("#1565C0"))
            val dp16 = (16 * resources.displayMetrics.density).toInt()
            val dp12 = (12 * resources.displayMetrics.density).toInt()
            setPadding(dp16, dp16, dp16, dp12)
        }

        // Drag handle
        val handle = View(this).apply {
            val dp40 = (40 * resources.displayMetrics.density).toInt()
            val dp4  = (4  * resources.displayMetrics.density).toInt()
            layoutParams = LinearLayout.LayoutParams(dp40, dp4).also {
                it.gravity = android.view.Gravity.CENTER_HORIZONTAL
                it.bottomMargin = (8 * resources.displayMetrics.density).toInt()
            }
            background = resources.getDrawable(android.R.drawable.divider_horizontal_bright, null)
            alpha = 0.4f
        }

        val tvTitle = TextView(this).apply {
            text = "Select Party"
            textSize = 18f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(android.graphics.Color.WHITE)
            val dp4 = (4 * resources.displayMetrics.density).toInt()
            setPadding(0, dp4, 0, 0)
        }

        header.addView(handle)
        header.addView(tvTitle)

        // ── Search field ───────────────────────────────────────────────────────
        val searchContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val dp12 = (12 * resources.displayMetrics.density).toInt()
            val dp10 = (10 * resources.displayMetrics.density).toInt()
            setPadding(dp12, dp10, dp12, dp10)
            setBackgroundColor(android.graphics.Color.parseColor("#F0F4FF"))
            gravity = android.view.Gravity.CENTER_VERTICAL
        }

        val searchIcon = TextView(this).apply {
            text = "🔍"
            textSize = 16f
            val dp8 = (8 * resources.displayMetrics.density).toInt()
            setPadding(dp8, 0, dp8, 0)
        }

        val etSearch = EditText(this).apply {
            hint = "Search by name or marko…"
            setHintTextColor(android.graphics.Color.parseColor("#9E9E9E"))
            setTextColor(android.graphics.Color.parseColor("#1A1A2E"))
            textSize = 15f
            background = null
            setSingleLine()
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            isFocusable = true
            isFocusableInTouchMode = true
        }
        searchContainer.addView(searchIcon)
        searchContainer.addView(etSearch)

        // ── Divider below search ───────────────────────────────────────────────
        val searchDivider = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (1 * resources.displayMetrics.density).toInt()
            )
            setBackgroundColor(android.graphics.Color.parseColor("#E0E0E0"))
        }

        // ── Party list (scrollable) ────────────────────────────────────────────
        val listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val scrollView = ScrollView(this).apply {
            val maxHeight = (resources.displayMetrics.heightPixels * 0.55).toInt()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, maxHeight
            )
            addView(listContainer)
        }

        // ── Assemble root ──────────────────────────────────────────────────────
        root.addView(header)
        root.addView(searchContainer)
        root.addView(searchDivider)
        root.addView(scrollView)

        // ── Build party list (same logic as before) ────────────────────────────
        fun buildList(filter: String) {
            listContainer.removeAllViews()
            val filtered = if (filter.isEmpty()) partyNamesList
            else partyNamesList.filter { name ->
                name.contains(filter, ignoreCase = true) ||
                        (partyMarkoMap[name] ?: "").contains(filter, ignoreCase = true)
            }

            if (filtered.isEmpty()) {
                listContainer.addView(TextView(this).apply {
                    text = "No parties found"
                    textSize = 14f
                    gravity = android.view.Gravity.CENTER
                    val dp32 = (32 * resources.displayMetrics.density).toInt()
                    setPadding(dp32, dp32, dp32, dp32)
                    setTextColor(resources.getColor(android.R.color.darker_gray, theme))
                })
                return
            }

            filtered.forEachIndexed { index, name ->
                val marko       = partyMarkoMap[name] ?: ""
                val displayText = if (marko.isNotBlank()) "$name  ($marko)" else name

                // Row
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    val dp16 = (16 * resources.displayMetrics.density).toInt()
                    val dp14 = (14 * resources.displayMetrics.density).toInt()
                    setPadding(dp16, dp14, dp16, dp14)
                    isClickable = true
                    isFocusable = true
                    // Ripple feedback
                    background = android.util.TypedValue().also {
                        theme.resolveAttribute(android.R.attr.selectableItemBackground, it, true)
                    }.let { resources.getDrawable(it.resourceId, theme) }

                    setOnClickListener {
                        val partyId = partyIdMap[name] ?: return@setOnClickListener
                        selectedPartyId   = partyId
                        selectedPartyName = name
                        tilPartySearch.error = null
                        setSpinnerPartyName(displayText)
                        dialog.dismiss()
                        loadPartyTodayBill(partyId)

                    }
                }

                // Avatar circle with first letter
                val avatar = TextView(this).apply {
                    text = name.take(1).uppercase()
                    textSize = 15f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                    setTextColor(android.graphics.Color.WHITE)
                    gravity = android.view.Gravity.CENTER
                    val dp36 = (36 * resources.displayMetrics.density).toInt()
                    val dp8  = (8  * resources.displayMetrics.density).toInt()
                    layoutParams = LinearLayout.LayoutParams(dp36, dp36).also {
                        it.marginEnd = dp8
                    }
                    // Blue circle background
                    background = android.graphics.drawable.GradientDrawable().apply {
                        shape = android.graphics.drawable.GradientDrawable.OVAL
                        setColor(android.graphics.Color.parseColor("#1565C0"))
                    }
                }

                // Name + marko column
                val textCol = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }

                val tvName = TextView(this).apply {
                    text = name
                    textSize = 15f
                    setTextColor(android.graphics.Color.parseColor("#1A1A2E"))
                    setSingleLine()
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }

                val tvMarko = TextView(this).apply {
                    text = if (marko.isNotBlank()) "Marko: $marko" else ""
                    textSize = 12f
                    setTextColor(android.graphics.Color.parseColor("#757575"))
                    visibility = if (marko.isNotBlank()) View.VISIBLE else View.GONE
                }

                textCol.addView(tvName)
                textCol.addView(tvMarko)
                row.addView(avatar)
                row.addView(textCol)
                listContainer.addView(row)

                // Thin divider between rows (not after last)
                if (index < filtered.size - 1) {
                    listContainer.addView(View(this).apply {
                        val dp1  = (1  * resources.displayMetrics.density).toInt()
                        val dp60 = (60 * resources.displayMetrics.density).toInt()
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, dp1
                        ).also { it.marginStart = dp60 }
                        setBackgroundColor(android.graphics.Color.parseColor("#F0F0F0"))
                    })
                }
            }
        }

        buildList("")
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { buildList(s.toString()) }
            override fun beforeTextChanged(s: CharSequence?, i: Int, i1: Int, i2: Int) {}
            override fun onTextChanged(s: CharSequence?, i: Int, i1: Int, i2: Int) {}
        })

        dialog.setContentView(root)

// Force focus + keyboard on the search field
        etSearch.requestFocus()
        dialog.window?.setSoftInputMode(
            android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
        )
        dialog.show()
    }

    // ── LOAD TODAY'S BILL FOR SELECTED PARTY ─────────────────────────────────
    // BUG FIX 3: This method is now properly called when a party is selected.
    // Previously it was never called, so:
    //   • todayBillDocId was always null
    //   • saveDailyBill() always went to the "create new" branch (getNextBillNumber)
    //   • New items overwrote the old doc or created duplicates
    // Now with todayBillDocId correctly set, saveDailyBill() merges items into
    // the existing document, so newspaper + kataran both appear in the same bill.
    private fun loadPartyTodayBill(partyId: String) {
        val todayDate = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())

        // Reset state before loading
        quantities.clear()
        existingBillQuantities.clear()
        existingBillItems.clear()
        todayBillDocId = null
        materialList.forEach { quantities[it.id] = 0.0 }

        if (::materialsAdapter.isInitialized) materialsAdapter.notifyDataSetChanged()
        if (::existingBillItemsAdapter.isInitialized) existingBillItemsAdapter.notifyDataSetChanged()

        db.collection(AppConstants.COLLECTION_MATERIAL_BILLS)
            .whereEqualTo("partyId", partyId)
            .whereEqualTo("todayDate", todayDate)
            .whereEqualTo("transactionType", "SALE")
            .get()
            .addOnSuccessListener { snap ->
                if (!snap.isEmpty) {
                    val doc = snap.documents[0]
                    todayBillDocId = doc.id  // ← KEY: sets the doc id for merge on save

                    // ── Populate staff fields from existing bill ───────────────
                    etThekedarName.setText(doc.getString("thekedarName") ?: "")
                    etThekedarMobile.setText(doc.getString("thekedarMobile") ?: "")
                    etPackerName.setText(doc.getString("packerName") ?: "")
                    etPackerMobile.setText(doc.getString("packerMobile") ?: "")

                    @Suppress("UNCHECKED_CAST")
                    val items = (doc.get("items") as? List<Map<String, Any>>) ?: emptyList()

                    items.filter { (it["isReturn"] as? Boolean) != true }
                        .forEach { itemMap ->
                            val materialId   = itemMap["materialId"]   as? String ?: return@forEach
                            val qty          = (itemMap["quantity"]    as? Number)?.toDouble() ?: 0.0
                            val materialName = itemMap["materialName"] as? String ?: ""
                            val unit         = itemMap["unit"]         as? String ?: ""
                            val pricePerUnit = (itemMap["pricePerUnit"] as? Number)?.toDouble() ?: 0.0
                            val gstPercent   = (itemMap["gstPercent"]  as? Number)?.toDouble() ?: 0.0
                            val baseAmount   = (itemMap["baseAmount"]  as? Number)?.toDouble() ?: 0.0
                            val gstAmount    = (itemMap["gstAmount"]   as? Number)?.toDouble() ?: 0.0
                            val totalAmount  = (itemMap["totalAmount"] as? Number)?.toDouble() ?: 0.0

                            existingBillQuantities[materialId] = qty

                            existingBillItems.add(
                                BillItem(
                                    materialId   = materialId,
                                    materialName = materialName,
                                    unit         = unit,
                                    pricePerUnit = pricePerUnit,
                                    gstPercent   = gstPercent,
                                    quantity     = qty,
                                    baseAmount   = baseAmount,
                                    gstAmount    = gstAmount,
                                    totalAmount  = totalAmount,
                                    isReturn     = false
                                )
                            )
                        }

                    materialsAdapter.notifyDataSetChanged()
                    existingBillItemsAdapter.notifyDataSetChanged()
                    syncBillItems()

                    val label = if (transactionType == "RETURN")
                        "Today's bill loaded — enter qty to return"
                    else
                        "Existing bill found — enter additional qty to add"
                    showInfo("ℹ️ $label")
                } else {
                    todayBillDocId = null
                    materialsAdapter.notifyDataSetChanged()
                    existingBillItemsAdapter.notifyDataSetChanged()
                    syncBillItems()
                    if (transactionType == "SALE") {
                        showInfo("ℹ️ No bill yet today for this party. Starting fresh.")
                    } else if (transactionType == "RETURN") {
                        showInfo("ℹ️ No bill today — enter qty to return from past purchases.")
                    }
                }
            }
            .addOnFailureListener {
                showError("Failed to load today's bill: ${it.message}")
                materialsAdapter.notifyDataSetChanged()
                existingBillItemsAdapter.notifyDataSetChanged()
                syncBillItems()
            }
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
                if (::materialsAdapter.isInitialized) materialsAdapter.notifyDataSetChanged()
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
                        materialId   = mat.id, materialName = mat.name, unit = mat.unit,
                        pricePerUnit = mat.pricePerUnit, gstPercent = mat.gstPercent,
                        quantity     = qty, baseAmount = base, gstAmount = gst,
                        totalAmount  = base + gst,
                        isReturn     = transactionType == "RETURN"
                    )
                )
            }
        }
        billItemsAdapter.notifyDataSetChanged()
        updateExistingItemsVisibility()
        updateSummary()
    }

    private fun updateSummary() {
        if (transactionType == "STOCK_IN") { cardSummary.visibility = View.GONE; return }
        if (billItems.isEmpty() && existingBillItems.isEmpty()) {
            cardSummary.visibility = View.GONE; tvNoItems.visibility = View.VISIBLE; return
        }
        tvNoItems.visibility   = View.GONE
        cardSummary.visibility = View.VISIBLE

        val existingGrand = existingBillItems.sumOf { it.totalAmount }
        val newSub   = billItems.filter { !it.isReturn }.sumOf { it.baseAmount }
        val newGst   = billItems.filter { !it.isReturn }.sumOf { it.gstAmount }
        val newGrand = billItems.filter { !it.isReturn }.sumOf { it.totalAmount }
        val returnTotal = billItems.filter { it.isReturn }.sumOf { it.totalAmount }

        val displaySub   = existingBillItems.sumOf { it.baseAmount } + newSub
        val displayGst   = existingBillItems.sumOf { it.gstAmount }  + newGst
        val grand        = existingGrand + newGrand - returnTotal

        tvSubTotal.text   = "Sub: ₹${formatAmount(displaySub)}"
        tvTotalGst.text   = "GST: ₹${formatAmount(displayGst)}"
        tvGrandTotal.text = "₹${formatAmount(grand)}"
    }

    // ── LISTENERS ─────────────────────────────────────────────────────────────
    private fun setupListeners() {
        btnSaveAndCreateBill.setOnClickListener { if (validateTransaction()) saveTransaction() }
        btnReset.setOnClickListener             { resetForm() }
        btnManageMaterials.setOnClickListener   { startActivity(Intent(this, MaterialManagementActivity::class.java)) }
        btnManageParties.setOnClickListener     { startActivity(Intent(this, PartyManagementActivity::class.java)) }
        btnDailyReport.setOnClickListener       { startActivity(Intent(this, DailyReportActivity::class.java)) }
        btnOverflowMenu.setOnClickListener { view ->
            val popup = android.widget.PopupMenu(this, view)
            popup.menu.add(0, 1, 0, "🔑 Change Password")
            popup.menu.add(0, 2, 1, "📧 Change Email")
            popup.setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    1 -> {
                        startActivity(
                            Intent(this, LoginActivity::class.java)
                                .putExtra("mode", "change_password")
                        )
                        true
                    }
                    2 -> {
                        startActivity(
                            Intent(this, LoginActivity::class.java)
                                .putExtra("mode", "change_email")
                        )
                        true
                    }
                    else -> false
                }
            }
            popup.show()
        }
    }

    // ── VALIDATION ────────────────────────────────────────────────────────────
    private fun validateTransaction(): Boolean {
        var valid = true
        if (transactionType != "STOCK_IN") {
            if (isPartyMode) {
                if (selectedPartyId.isNullOrBlank()) {
                    tilPartySearch.error = "Please select a party"; valid = false
                } else { tilPartySearch.error = null }
                if (transactionType != "RETURN") {
                    if (etThekedarName.text.isNullOrBlank()) {
                        tilThekedarName.error = "Enter Thekedar name"
                        if (valid) etThekedarName.requestFocus(); valid = false
                    } else { tilThekedarName.error = null }
                } else { tilThekedarName.error = null }
            } else {
                if (etWalkInName.text.isNullOrBlank()) {
                    tilWalkInName.error = "Enter customer name"
                    if (valid) etWalkInName.requestFocus(); valid = false
                } else { tilWalkInName.error = null }
            }
        }
        if (billItems.isEmpty()) {
            showWarning("⚠️ Add at least one item with quantity"); valid = false
        }
        if (transactionType == "SALE") {
            for (item in billItems.filter { !it.isReturn }) {
                val material = materialList.find { it.id == item.materialId } ?: continue
                if (material.stock < item.quantity) {
                    showWarning("⚠️ ${material.name}: Only ${formatQty(material.stock)} available in stock")
                    valid = false; break
                }
            }
        }
        if (transactionType == "RETURN" && isPartyMode) {
            for (item in billItems.filter { it.isReturn }) {
                val existingQty = existingBillQuantities[item.materialId] ?: 0.0
                if (existingQty > 0 && item.quantity > existingQty) {
                    val mat = materialList.find { it.id == item.materialId }
                    showWarning("⚠️ ${mat?.name}: Cannot return more than sold (${formatQty(existingQty)} sold today)")
                    valid = false; break
                }
            }
        }
        return valid
    }

    // ── SAVE TRANSACTION ──────────────────────────────────────────────────────
    private fun saveTransaction() {
        val sdf       = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.getDefault())
        val dateStr   = sdf.format(Date())
        val todayDate = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())

        if (transactionType == "STOCK_IN") {
            updateStockForItems(isAddingStock = true)
            showSuccess("✅ Stock updated successfully!")
            resetFormStockIn(); return
        }

        if (transactionType == "RETURN") {
            if (isPartyMode) {
                val party = partyList.find { it.partyId == selectedPartyId }
                if (party == null) { showError("Party not found. Please re-select."); return }
                processReturn(party, dateStr, todayDate)
            } else {
                processCustomerReturn(dateStr, todayDate)
            }
            return
        }

        // ── SALE ──────────────────────────────────────────────────────────────
        val thekedar  = etThekedarName.text?.toString()?.trim() ?: ""
        val sub   = billItems.filter { !it.isReturn }.sumOf { it.baseAmount }
        val gst   = billItems.filter { !it.isReturn }.sumOf { it.gstAmount }
        val grand = billItems.filter { !it.isReturn }.sumOf { it.totalAmount }

        if (isPartyMode) {
            val party = partyList.find { it.partyId == selectedPartyId }
            if (party == null) { showError("Party not found. Please re-select."); return }

            saveDailyBill(
                partyId      = party.partyId, partyName = party.partyName,
                partyMobile  = party.mobileNo.ifBlank { party.mobileNo2 },
                partyMobile2 = party.mobileNo2,
                marko        = party.marko, thekedar = thekedar,
                dateStr      = dateStr, todayDate = todayDate,
                sub = sub, gst = gst, grand = grand, buyerType = "PARTY"
            )
        } else {
            // ── Customer (Walk-in) SALE ───────────────────────────────────────
            val customerName   = etWalkInName.text?.toString()?.trim() ?: "Customer"
            val customerMobile = etCustomerMobile.text?.toString()?.trim() ?: ""
            val vehicleNo      = etVehicleNo.text?.toString()?.trim() ?: ""
            getNextBillNumber { billNo ->
                val bill = buildCustomerBillMap(
                    billNo, customerName, customerMobile, vehicleNo,
                    sub, gst, grand, dateStr, todayDate
                )
                db.collection(AppConstants.COLLECTION_MATERIAL_BILLS).document(billNo).set(bill)
                    .addOnSuccessListener {
                        updateStockForItems(isAddingStock = false)
                        showSuccess("✅ $billNo saved for $customerName!")
                        resetForm()
                    }
                    .addOnFailureListener { showError("Save failed: ${it.message}") }
            }
        }
    }

    // ── SALE: SAVE / MERGE DAILY BILL (Party only) ────────────────────────────
    // BUG FIX 3 (continued): Now that todayBillDocId is correctly set by
    // loadPartyTodayBill(), this merge branch executes on the 2nd sale for
    // the same party on the same day — keeping all previous items intact
    // and only adding/updating new quantities.
    private fun saveDailyBill(
        partyId: String, partyName: String, partyMobile: String, partyMobile2: String, marko: String,
        thekedar: String, dateStr: String, todayDate: String,
        sub: Double, gst: Double, grand: Double, buyerType: String
    ) {
        btnSaveAndCreateBill.isEnabled = false
        btnSaveAndCreateBill.text      = "Saving…"

        val existingDocId = todayBillDocId

        if (existingDocId != null) {
            // ── MERGE into existing bill ──────────────────────────────────────
            db.collection(AppConstants.COLLECTION_MATERIAL_BILLS).document(existingDocId)
                .get()
                .addOnSuccessListener { existingDoc ->
                    @Suppress("UNCHECKED_CAST")
                    val existingItemsRaw = (existingDoc.get("items") as? List<Map<String, Any>>) ?: emptyList()
                    val mergedItems = existingItemsRaw.map { mapToSavedBillItem(it) }.toMutableList()

                    // For each NEW item user just entered:
                    //   - If material already in bill → ADD quantities (not replace)
                    //   - If material not in bill yet → append as new item
                    billItems.filter { !it.isReturn }.forEach { newItem ->
                        val existingIdx = mergedItems.indexOfFirst {
                            it.materialId == newItem.materialId && !it.isReturn
                        }
                        if (existingIdx >= 0) {
                            // Material exists → merge quantities
                            val old       = mergedItems[existingIdx]
                            val mergedQty = old.quantity + newItem.quantity
                            val mergedBase = old.pricePerUnit * mergedQty
                            val mergedGst  = if (old.gstPercent > 0) mergedBase * old.gstPercent / 100.0 else 0.0
                            mergedItems[existingIdx] = old.copy(
                                quantity    = mergedQty,
                                baseAmount  = mergedBase,
                                gstAmount   = mergedGst,
                                totalAmount = mergedBase + mergedGst
                            )
                        } else {
                            // New material → add to list
                            mergedItems.add(newItem)
                        }
                    }

                    val oldGrand   = existingDoc.getDouble("grandTotal") ?: 0.0
                    val newSub     = mergedItems.filter { !it.isReturn }.sumOf { it.baseAmount }
                    val newGst     = mergedItems.filter { !it.isReturn }.sumOf { it.gstAmount }
                    val newGrand   = mergedItems.filter { !it.isReturn }.sumOf { it.totalAmount }
                    val deltaGrand = newGrand - oldGrand

                    db.collection(AppConstants.COLLECTION_MATERIAL_BILLS).document(existingDocId)
                        .update(mapOf(
                            "items"          to mergedItems.map { it.toMap() },
                            "subTotal"       to newSub,
                            "totalGst"       to newGst,
                            "grandTotal"     to newGrand,
                            "dateString"     to dateStr,
                            "lastUpdated"    to System.currentTimeMillis(),
                            "thekedarName"   to thekedar,
                            "thekedarMobile" to etThekedarMobile.text?.toString()?.trim().orEmpty(),
                            "packerName"     to etPackerName.text?.toString()?.trim().orEmpty(),
                            "packerMobile"   to etPackerMobile.text?.toString()?.trim().orEmpty()
                        ))
                        .addOnSuccessListener {
                            updateStockForItems(isAddingStock = false)
                            updatePartyBalance(partyId, deltaGrand)
                            showSuccess("✅ Bill updated for $partyName!")
                            resetFormAndEnableBtn()
                        }
                        .addOnFailureListener {
                            showError("Update failed: ${it.message}")
                            resetFormAndEnableBtn()
                        }
                }
                .addOnFailureListener {
                    showError("Could not load existing bill: ${it.message}")
                    resetFormAndEnableBtn()
                }
        } else {
            // ── CREATE new bill for this party today ──────────────────────────
            getNextBillNumber { billNo ->
                val bill = buildPartyBillMap(
                    billNo, thekedar, partyId, partyName, partyMobile, partyMobile2, marko,
                    sub, gst, grand, dateStr, todayDate
                )
                db.collection(AppConstants.COLLECTION_MATERIAL_BILLS).document(billNo).set(bill)
                    .addOnSuccessListener {
                        updateStockForItems(isAddingStock = false)
                        updatePartyBalance(partyId, grand)
                        showSuccess("✅ $billNo created for $partyName!")
                        resetFormAndEnableBtn()
                    }
                    .addOnFailureListener {
                        showError("Save failed: ${it.message}")
                        resetFormAndEnableBtn()
                    }
            }
        }
    }

    // ── RETURN PROCESSING ─────────────────────────────────────────────────────
    private fun processReturn(party: Party, dateStr: String, todayDate: String) {
        btnSaveAndCreateBill.isEnabled = false
        btnSaveAndCreateBill.text      = "Processing…"

        val existingDocId = todayBillDocId

        val sameDayReturnItems     = mutableListOf<BillItem>()
        val previousDayReturnItems = mutableListOf<BillItem>()

        billItems.forEach { item ->
            val existingQty = existingBillQuantities[item.materialId] ?: 0.0
            if (existingQty > 0) sameDayReturnItems.add(item)
            else previousDayReturnItems.add(item)
        }

        if (sameDayReturnItems.isEmpty() && previousDayReturnItems.isEmpty()) {
            showWarning("⚠️ No return quantity entered")
            resetFormAndEnableBtn(); return
        }

        if (sameDayReturnItems.isNotEmpty() && existingDocId != null) {
            db.collection(AppConstants.COLLECTION_MATERIAL_BILLS).document(existingDocId)
                .get()
                .addOnSuccessListener { existingDoc ->
                    @Suppress("UNCHECKED_CAST")
                    val existingItems = (existingDoc.get("items") as? List<Map<String, Any>>)
                        ?.map { mapToSavedBillItem(it) }?.toMutableList() ?: mutableListOf()

                    sameDayReturnItems.forEach { returnItem ->
                        val idx = existingItems.indexOfFirst {
                            it.materialId == returnItem.materialId && !it.isReturn
                        }
                        if (idx >= 0) {
                            val old    = existingItems[idx]
                            val newQty = old.quantity - returnItem.quantity
                            if (newQty <= 0.0) {
                                existingItems.removeAt(idx)
                            } else {
                                val newBase = old.pricePerUnit * newQty
                                val newGst  = if (old.gstPercent > 0) newBase * old.gstPercent / 100.0 else 0.0
                                existingItems[idx] = old.copy(
                                    quantity    = newQty,
                                    baseAmount  = newBase,
                                    gstAmount   = newGst,
                                    totalAmount = newBase + newGst
                                )
                            }
                        }
                    }

                    val newSub    = existingItems.filter { !it.isReturn }.sumOf { it.baseAmount }
                    val newGst    = existingItems.filter { !it.isReturn }.sumOf { it.gstAmount }
                    val newGrand  = existingItems.filter { !it.isReturn }.sumOf { it.totalAmount }
                    val returnGrandSameDay = sameDayReturnItems.sumOf { it.totalAmount }

                    db.collection(AppConstants.COLLECTION_MATERIAL_BILLS).document(existingDocId)
                        .update(mapOf(
                            "items"       to existingItems.map { it.toMap() },
                            "subTotal"    to newSub,
                            "totalGst"    to newGst,
                            "grandTotal"  to newGrand,
                            "lastUpdated" to System.currentTimeMillis()
                        ))
                        .addOnSuccessListener {
                            sameDayReturnItems.forEach { item ->
                                val ref = db.collection(AppConstants.COLLECTION_MATERIAL_DETAILS).document(item.materialId)
                                db.runTransaction { t ->
                                    val current = t.get(ref).getDouble("stock") ?: 0.0
                                    t.update(ref, "stock", current + item.quantity)
                                }
                            }
                            updatePartyBalance(party.partyId, -returnGrandSameDay)

                            if (previousDayReturnItems.isNotEmpty()) {
                                savePreviousDayReturnItems(previousDayReturnItems, party, dateStr, todayDate)
                            } else {
                                showSuccess("✅ Return processed. Bill updated.")
                                resetFormAndEnableBtn()
                            }
                        }
                        .addOnFailureListener {
                            showError("Return failed: ${it.message}")
                            resetFormAndEnableBtn()
                        }
                }
        } else if (sameDayReturnItems.isNotEmpty() && existingDocId == null) {
            val allReturns = sameDayReturnItems + previousDayReturnItems
            savePreviousDayReturnItems(allReturns, party, dateStr, todayDate)
        } else {
            savePreviousDayReturnItems(previousDayReturnItems, party, dateStr, todayDate)
        }
    }

    private fun savePreviousDayReturnItems(
        returnItems: List<BillItem>,
        party: Party,
        dateStr: String,
        todayDate: String
    ) {
        val returnGrand = returnItems.sumOf { it.totalAmount }
        val returnSub   = returnItems.sumOf { it.baseAmount }
        val returnGst   = returnItems.sumOf { it.gstAmount }

        getNextBillNumber { billNo ->
            val returnDoc = mapOf(
                "billNo"          to billNo,
                "thekedarName"    to "",
                "partyId"         to party.partyId,
                "partyName"       to party.partyName,
                "partyMobile"     to party.mobileNo.ifBlank { party.mobileNo2 },
                "partyMobile2"    to party.mobileNo2,
                "marko"           to party.marko,
                "items"           to returnItems.map { it.toMap() },
                "subTotal"        to returnSub,
                "totalGst"        to returnGst,
                "grandTotal"      to returnGrand,
                "timestamp"       to System.currentTimeMillis(),
                "dateString"      to dateStr,
                "todayDate"       to todayDate,
                "transactionType" to "RETURN",
                "buyerType"       to "PARTY"
            )
            db.collection(AppConstants.COLLECTION_MATERIAL_BILLS).document(billNo).set(returnDoc)
                .addOnSuccessListener {
                    returnItems.forEach { item ->
                        val ref = db.collection(AppConstants.COLLECTION_MATERIAL_DETAILS).document(item.materialId)
                        db.runTransaction { t ->
                            val current = t.get(ref).getDouble("stock") ?: 0.0
                            t.update(ref, "stock", current + item.quantity)
                        }
                    }
                    updatePartyBalance(party.partyId, -returnGrand)
                    showSuccess("✅ Return recorded as $billNo")
                    resetFormAndEnableBtn()
                }
                .addOnFailureListener {
                    showError("Return save failed: ${it.message}")
                    resetFormAndEnableBtn()
                }
        }
    }

    // ── CUSTOMER RETURN ───────────────────────────────────────────────────────
    private fun processCustomerReturn(dateStr: String, todayDate: String) {
        btnSaveAndCreateBill.isEnabled = false
        btnSaveAndCreateBill.text      = "Processing…"
        val customerName   = etWalkInName.text?.toString()?.trim() ?: "Customer"
        val customerMobile = etCustomerMobile.text?.toString()?.trim() ?: ""
        val grand = billItems.sumOf { it.totalAmount }

        updateStockForItems(isAddingStock = true)

        getNextBillNumber { billNo ->
            val returnDoc = mapOf(
                "billNo"          to billNo,
                "partyId"         to billNo,
                "partyName"       to customerName,
                "partyMobile"     to customerMobile,
                "transactionType" to "RETURN",
                "buyerType"       to "CUSTOMER",
                "items"           to billItems.map { it.toMap() },
                "subTotal"        to billItems.sumOf { it.baseAmount },
                "totalGst"        to billItems.sumOf { it.gstAmount },
                "grandTotal"      to grand,
                "timestamp"       to System.currentTimeMillis(),
                "dateString"      to dateStr,
                "todayDate"       to todayDate
            )
            db.collection(AppConstants.COLLECTION_MATERIAL_BILLS).document(billNo).set(returnDoc)
                .addOnSuccessListener {
                    showSuccess("✅ Customer return recorded. Stock restored.")
                    resetFormAndEnableBtn()
                }
                .addOnFailureListener {
                    showWarning("⚠️ Stock restored, but record save failed: ${it.message}")
                    resetFormAndEnableBtn()
                }
        }
    }

    // ── STOCK UPDATE ──────────────────────────────────────────────────────────
    private fun updateStockForItems(isAddingStock: Boolean) {
        billItems.forEach { item ->
            val qty = Math.abs(item.quantity)
            val ref = db.collection(AppConstants.COLLECTION_MATERIAL_DETAILS).document(item.materialId)
            db.runTransaction { t ->
                val current = t.get(ref).getDouble("stock") ?: 0.0
                t.update(ref, "stock",
                    if (isAddingStock) current + qty
                    else maxOf(0.0, current - qty))
            }
        }
    }

    private fun updatePartyBalance(partyId: String, amount: Double) {
        if (partyId == "WALKIN" || partyId.startsWith("MAT-") || partyId.startsWith("RET-")) return
        val ref = db.collection(AppConstants.COLLECTION_PARTY_LIST).document(partyId)
        db.runTransaction { t ->
            val current = t.get(ref).getDouble("balance") ?: 0.0
            t.update(ref, "balance", current + amount)
        }
    }

    // ── BILL MAP BUILDERS ─────────────────────────────────────────────────────
    private fun buildPartyBillMap(
        billNo: String, thekedar: String,
        partyId: String, partyName: String, partyMobile: String, partyMobile2: String, marko: String,
        sub: Double, gst: Double, grand: Double,
        dateStr: String, todayDate: String
    ): Map<String, Any> = mapOf(
        "billNo"          to billNo,
        "thekedarName"    to thekedar,
        "thekedarMobile"  to etThekedarMobile.text?.toString()?.trim().orEmpty(),
        "packerName"      to etPackerName.text?.toString()?.trim().orEmpty(),
        "packerMobile"    to etPackerMobile.text?.toString()?.trim().orEmpty(),
        "partyId"         to partyId,
        "partyName"       to partyName,
        "partyMobile"     to partyMobile,
        "partyMobile2"    to partyMobile2,
        "marko"           to marko,
        "items"           to billItems.filter { !it.isReturn }.map { it.toMap() },
        "subTotal"        to sub,
        "totalGst"        to gst,
        "grandTotal"      to grand,
        "timestamp"       to System.currentTimeMillis(),
        "dateString"      to dateStr,
        "todayDate"       to todayDate,
        "transactionType" to "SALE",
        "buyerType"       to "PARTY"
    )

    private fun buildCustomerBillMap(
        billNo: String, customerName: String, customerMobile: String, vehicleNo: String,
        sub: Double, gst: Double, grand: Double,
        dateStr: String, todayDate: String
    ): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "billNo"          to billNo,
            "partyId"         to billNo,
            "partyName"       to customerName,
            "partyMobile"     to customerMobile,
            "transactionType" to "SALE",
            "buyerType"       to "CUSTOMER",
            "items"           to billItems.filter { !it.isReturn }.map { it.toMap() },
            "subTotal"        to sub,
            "totalGst"        to gst,
            "grandTotal"      to grand,
            "timestamp"       to System.currentTimeMillis(),
            "dateString"      to dateStr,
            "todayDate"       to todayDate
        )
        if (vehicleNo.isNotBlank())
            map["vehicleNo"] = vehicleNo
        val driverMobile = etDriverMobile.text?.toString()?.trim() ?: ""
        if (driverMobile.isNotBlank())
            map["driverMobile"] = driverMobile
        val supervisorName = etSupervisorName.text?.toString()?.trim() ?: ""
        if (supervisorName.isNotBlank())
            map["supervisorName"] = supervisorName
        val supervisorMobile = etSupervisorMobile.text?.toString()?.trim() ?: ""
        if (supervisorMobile.isNotBlank())
            map["supervisorMobile"] = supervisorMobile
        val thekedarNameCust = etThekedarNameCust.text?.toString()?.trim() ?: ""
        if (thekedarNameCust.isNotBlank())
            map["thekedarName"] = thekedarNameCust
        val thekedarMobileCust = etThekedarMobileCust.text?.toString()?.trim() ?: ""
        if (thekedarMobileCust.isNotBlank())
            map["thekedarMobile"] = thekedarMobileCust
        val packerNameCust = etPackerNameCust.text?.toString()?.trim() ?: ""
        if (packerNameCust.isNotBlank())
            map["packerName"] = packerNameCust
        val packerMobileCust = etPackerMobileCust.text?.toString()?.trim() ?: ""
        if (packerMobileCust.isNotBlank())
            map["packerMobile"] = packerMobileCust
        return map
    }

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

    private fun resetFormAndEnableBtn() {
        btnSaveAndCreateBill.isEnabled = true
        updateSaveButtonText(); resetForm()
    }

    private fun resetFormStockIn() {
        billItems.clear(); quantities.clear()
        existingBillQuantities.clear(); existingBillItems.clear(); todayBillDocId = null
        materialList.forEach { quantities[it.id] = 0.0 }
        materialsAdapter.notifyDataSetChanged()
        billItemsAdapter.notifyDataSetChanged()
        existingBillItemsAdapter.notifyDataSetChanged()
        updateSummary()
    }

    private fun resetForm() {
        billItems.clear(); quantities.clear()
        existingBillQuantities.clear(); existingBillItems.clear(); todayBillDocId = null
        materialList.forEach { quantities[it.id] = 0.0 }
        materialsAdapter.notifyDataSetChanged()
        billItemsAdapter.notifyDataSetChanged()
        existingBillItemsAdapter.notifyDataSetChanged()

        etThekedarName.text?.clear()
        tilThekedarName.hint  = "Thekedar Name"
        tilThekedarName.error = null
        tilWalkInName.error   = null
        etWalkInName.text?.clear()
        etVehicleNo.text?.clear()
        tilVehicleNo.error = null
        selectedPartyId = null; selectedPartyName = null
        tilPartySearch.error = null
        resetSpinnerToDefault()
        rbParty.isChecked = true; isPartyMode = true
        etThekedarName.isEnabled  = true; tilThekedarName.isEnabled = true
        applyBuyerTypeVisibility()
        updateSaveButtonText()
        updateSummary()

        etThekedarMobile.text?.clear()
        etPackerName.text?.clear()
        etPackerMobile.text?.clear()
        etCustomerMobile.text?.clear()
        etDriverMobile.text?.clear()
        etSupervisorName.text?.clear()
        etSupervisorMobile.text?.clear()
        etThekedarNameCust.text?.clear()
        etThekedarMobileCust.text?.clear()
        etPackerNameCust.text?.clear()
        etPackerMobileCust.text?.clear()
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
        totalAmount  = (map["totalAmount"] as? Number)?.toDouble() ?: 0.0,
        isReturn     = map["isReturn"]     as? Boolean ?: false
    )
}

// ═══════════════════════════════════════════════════════════════════════════
// Extension: BillItem → Map
// ═══════════════════════════════════════════════════════════════════════════
fun BillItem.toMap(): Map<String, Any> = mapOf(
    "materialId"   to materialId, "materialName" to materialName, "unit" to unit,
    "pricePerUnit" to pricePerUnit, "gstPercent" to gstPercent, "quantity" to quantity,
    "baseAmount"   to baseAmount, "gstAmount" to gstAmount, "totalAmount" to totalAmount,
    "isReturn"     to isReturn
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
    private val materials:    List<Material>,
    private val quantities:   MutableMap<String, Double>,
    private val existingQtys: Map<String, Double>,
    private val onQtyChanged: (String, Double) -> Unit
) : RecyclerView.Adapter<MaterialsAdapter.VH>() {

    private var isStockInMode = false
    fun setStockInMode(v: Boolean) { isStockInMode = v; notifyDataSetChanged() }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvName:  TextView = v.findViewById(R.id.tvMaterialName)
        val tvPrice: TextView = v.findViewById(R.id.tvMaterialPrice)
        val tvStock: TextView = v.findViewById(R.id.tvStock)
        val etQty:   EditText = v.findViewById(R.id.etMaterialQty)
        val tvTotal: TextView = v.findViewById(R.id.tvMaterialTotal)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_material_row, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val mat         = materials[position]
        val qty         = quantities[mat.id] ?: 0.0
        val existingQty = existingQtys[mat.id] ?: 0.0

        holder.tvName.text = mat.name

        val tvTodayBadge = holder.itemView.findViewById<TextView>(R.id.tvTodayQtyBadge)
        if (existingQty > 0) {
            tvTodayBadge.text = "✓ today: ${formatQty(existingQty)} ${mat.unit}"
            tvTodayBadge.visibility = View.VISIBLE
        } else {
            tvTodayBadge.visibility = View.GONE
        }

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
        val item       = items[position]
        val displayQty = formatQty(Math.abs(item.quantity))
        holder.tvName.text     = if (item.isReturn) "↩ ${item.materialName} (RETURN)" else item.materialName
        holder.tvQtyPrice.text = "$displayQty ${item.unit} × ₹${formatAmount(item.pricePerUnit)}"
        if (item.gstPercent > 0) {
            holder.tvGst.visibility = View.VISIBLE
            holder.tvGst.text = "GST ${formatQty(item.gstPercent)}%: ₹${formatAmount(Math.abs(item.gstAmount))}"
        } else { holder.tvGst.visibility = View.GONE }
        holder.tvTotal.text = if (item.isReturn)
            "-₹${formatAmount(Math.abs(item.totalAmount))}"
        else
            "₹${formatAmount(item.totalAmount)}"
        holder.btnDelete.setOnClickListener { onDelete(item.materialId) }
    }

    override fun getItemCount() = items.size
}

// ═══════════════════════════════════════════════════════════════════════════
// ExistingBillItemsAdapter
// ═══════════════════════════════════════════════════════════════════════════
class ExistingBillItemsAdapter(
    private val items: MutableList<BillItem>
) : RecyclerView.Adapter<ExistingBillItemsAdapter.VH>() {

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
        holder.tvName.text     = "✓ ${item.materialName}"
        holder.tvQtyPrice.text = "${formatQty(item.quantity)} ${item.unit} × ₹${formatAmount(item.pricePerUnit)}"
        if (item.gstPercent > 0) {
            holder.tvGst.visibility = View.VISIBLE
            holder.tvGst.text = "GST ${formatQty(item.gstPercent)}%: ₹${formatAmount(item.gstAmount)}"
        } else { holder.tvGst.visibility = View.GONE }
        holder.tvTotal.text = "₹${formatAmount(item.totalAmount)}"
        holder.tvName.setTextColor(
            holder.itemView.context.resources.getColor(android.R.color.darker_gray, null)
        )
        holder.tvTotal.setTextColor(
            holder.itemView.context.resources.getColor(android.R.color.darker_gray, null)
        )
        holder.btnDelete.visibility = View.GONE
    }

    override fun getItemCount() = items.size
}