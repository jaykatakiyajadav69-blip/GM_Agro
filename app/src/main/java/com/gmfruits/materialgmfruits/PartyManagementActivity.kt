// PartyManagementActivity.kt
package com.gmfruits.materialgmfruits

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointBackward

class PartyManagementActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    private val allPartyBills = mutableListOf<PartyDaySummary>()
    private val filteredList  = mutableListOf<PartyDaySummary>()

    // ✅ CHANGE 1: Map of partyId → Party so we can look up mobileNo2
    private val partyDetailsMap = mutableMapOf<String, Party>()

    private lateinit var rvParties: RecyclerView
    private lateinit var etSearch:  TextInputEditText
    private lateinit var tvDate:    TextView
    private lateinit var tvNoData:  TextView
    private lateinit var adapter:   PartyDaySummaryAdapter

    private var activeFilter = "ALL"

    private lateinit var chipAll:      TextView
    private lateinit var chipParty:    TextView
    private lateinit var chipCustomer: TextView

    private var selectedDate = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_party_management)

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        rvParties = findViewById(R.id.rvParties)
        etSearch  = findViewById(R.id.etSearchParty)
        tvDate    = findViewById(R.id.tvSelectedDate)
        tvNoData  = findViewById(R.id.tvNoData)

        chipAll      = findViewById(R.id.chipAll)
        chipParty    = findViewById(R.id.chipParty)
        chipCustomer = findViewById(R.id.chipCustomer)

        setupFilterChips()

        adapter = PartyDaySummaryAdapter(filteredList) { summary ->
            val intent = Intent(this, PartyBillsActivity::class.java)
            intent.putExtra("partyId",   summary.partyId)
            intent.putExtra("partyName", summary.partyName)
            intent.putExtra("marko",     summary.marko)
            intent.putExtra("mobile",    summary.mobile)
            // ✅ CHANGE 2: Pass mobile2 to PartyBillsActivity
            intent.putExtra("mobile2",   summary.mobile2)
            intent.putExtra("buyerType", summary.buyerType)
            intent.putExtra("date",      selectedDate)
            startActivity(intent)
        }

        rvParties.layoutManager = LinearLayoutManager(this)
        rvParties.adapter = adapter

        tvDate.text = formatDateDisplay(selectedDate)

        findViewById<View>(R.id.layoutDatePicker).setOnClickListener { showDatePicker() }
        findViewById<MaterialButton>(R.id.btnToday).setOnClickListener {
            selectedDate = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
            tvDate.text  = formatDateDisplay(selectedDate)
            loadBillsForDate()
        }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { filterList(s.toString()) }
            override fun beforeTextChanged(s: CharSequence?, i: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, i: Int, b: Int, c: Int) {}
        })

        // ✅ CHANGE 3: Load party details (for mobileNo + mobileNo2) once on start
        loadPartyDetails()
        loadBillsForDate()
    }

    // ✅ CHANGE 3: Load party_list so we have mobileNo and mobileNo2 for every party
    private fun loadPartyDetails() {
        db.collection(AppConstants.COLLECTION_PARTY_LIST)
            .addSnapshotListener { snap, _ ->
                partyDetailsMap.clear()
                snap?.documents?.forEach { doc ->
                    val id = doc.id
                    partyDetailsMap[id] = Party(
                        partyId   = id,
                        partyName = doc.getString("partyName") ?: "",
                        mobileNo  = doc.getString("mobileNo")  ?: "",
                        mobileNo2 = doc.getString("mobileNo2") ?: "",
                        marko     = doc.getString("marko")     ?: "",
                        address   = doc.getString("address")   ?: ""
                    )
                }
                // Re-filter in case summary was already built with stale mobile2
                filterList(etSearch.text?.toString() ?: "")
            }
    }

    private fun setupFilterChips() {
        updateChipUI()
        chipAll.setOnClickListener      { activeFilter = "ALL";      updateChipUI(); filterList(etSearch.text.toString()) }
        chipParty.setOnClickListener    { activeFilter = "PARTY";    updateChipUI(); filterList(etSearch.text.toString()) }
        chipCustomer.setOnClickListener { activeFilter = "CUSTOMER"; updateChipUI(); filterList(etSearch.text.toString()) }
    }

    private fun updateChipUI() {
        listOf(chipAll, chipParty, chipCustomer).forEach { chip ->
            chip.setBackgroundResource(R.drawable.bg_chip_filter_unselected)
            chip.setTextColor(resources.getColor(android.R.color.darker_gray, theme))
        }
        val activeChip = when (activeFilter) {
            "PARTY"    -> chipParty
            "CUSTOMER" -> chipCustomer
            else       -> chipAll
        }
        activeChip.setBackgroundResource(R.drawable.bg_chip_filter_selected)
        activeChip.setTextColor(resources.getColor(android.R.color.white, theme))
    }


    private fun showDatePicker() {
        // Parse currently selected date to millis for pre-selection
        val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
        val selectedMillis = try {
            // MaterialDatePicker uses UTC midnight — add timezone offset
            val parsed = sdf.parse(selectedDate) ?: Date()
            val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
            val local = Calendar.getInstance().also { it.time = parsed }
            cal.set(
                local.get(Calendar.YEAR),
                local.get(Calendar.MONTH),
                local.get(Calendar.DAY_OF_MONTH),
                0, 0, 0
            )
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis
        } catch (e: Exception) {
            MaterialDatePicker.todayInUtcMilliseconds()
        }

        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Select Date")
            .setSelection(selectedMillis)
            .setTheme(R.style.ThemeOverlay_App_MaterialDatePicker)
            .build()

        picker.addOnPositiveButtonClickListener { millis ->
            // Convert UTC millis back to local date string
            val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
            utcCal.timeInMillis = millis
            val localCal = Calendar.getInstance()
            localCal.set(
                utcCal.get(Calendar.YEAR),
                utcCal.get(Calendar.MONTH),
                utcCal.get(Calendar.DAY_OF_MONTH),
                0, 0, 0
            )
            selectedDate = sdf.format(localCal.time)
            tvDate.text  = formatDateDisplay(selectedDate)
            loadBillsForDate()
        }

        picker.show(supportFragmentManager, "DATE_PICKER")
    }
    private fun formatDateDisplay(date: String): String {
        return try {
            val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
            val out = SimpleDateFormat("dd MMM yyyy, EEE", Locale.getDefault())
            out.format(sdf.parse(date)!!)
        } catch (e: Exception) { date }
    }

    private fun loadBillsForDate() {
        allPartyBills.clear()
        filteredList.clear()
        adapter.notifyDataSetChanged()

        db.collection(AppConstants.COLLECTION_MATERIAL_BILLS)
            .whereEqualTo("todayDate", selectedDate)
            .get()
            .addOnSuccessListener { snap ->
                data class Accum(
                    var partyId:     String,
                    var partyName:   String,
                    var marko:       String,
                    var mobile:      String,
                    var buyerType:   String,
                    var saleTotal:   Double,
                    var returnTotal: Double
                )

                val grouped = mutableMapOf<String, Accum>()

                snap.documents.forEach { doc ->
                    val pid       = doc.getString("partyId")          ?: return@forEach
                    val pName     = doc.getString("partyName")         ?: ""
                    val marko     = doc.getString("marko")             ?: ""
                    val mob       = doc.getString("partyMobile")       ?: ""
                    val grand     = doc.getDouble("grandTotal")        ?: 0.0
                    val txType    = doc.getString("transactionType")   ?: "SALE"
                    val buyerType = doc.getString("buyerType")         ?: "PARTY"

                    if (txType != "SALE" && txType != "RETURN") return@forEach

                    val acc = grouped.getOrPut(pid) {
                        Accum(pid, pName, marko, mob, buyerType, 0.0, 0.0)
                    }
                    if (txType == "SALE")   acc.saleTotal   += grand
                    if (txType == "RETURN") acc.returnTotal += grand
                }

                allPartyBills.addAll(
                    grouped.values
                        .filter { it.saleTotal > 0 }
                        .map { acc ->
                            // ✅ CHANGE 4: Look up mobileNo2 from partyDetailsMap
                            val partyDetail = partyDetailsMap[acc.partyId]
                            PartyDaySummary(
                                partyId     = acc.partyId,
                                partyName   = acc.partyName,
                                marko       = acc.marko,
                                mobile      = partyDetail?.mobileNo  ?: acc.mobile,  // prefer party_list data
                                mobile2     = partyDetail?.mobileNo2 ?: "",           // ← from party_list
                                totalAmount = acc.saleTotal - acc.returnTotal,
                                billCount   = 0,
                                buyerType   = acc.buyerType
                            )
                        }
                        .sortedByDescending { it.totalAmount }
                )

                filterList(etSearch.text.toString())
            }
    }

    private fun filterList(query: String) {
        filteredList.clear()
        val q = query.trim().lowercase()

        val typeFiltered = when (activeFilter) {
            "PARTY"    -> allPartyBills.filter { it.buyerType == "PARTY" }
            "CUSTOMER" -> allPartyBills.filter { it.buyerType == "CUSTOMER" }
            else       -> allPartyBills.toList()
        }

        filteredList.addAll(
            if (q.isEmpty()) typeFiltered
            else typeFiltered.filter {
                it.partyName.lowercase().contains(q) || it.marko.lowercase().contains(q)
            }
        )

        adapter.notifyDataSetChanged()
        tvNoData.visibility = if (filteredList.isEmpty()) View.VISIBLE else View.GONE
    }
}

// ─── Data class — added mobile2 field ────────────────────────────────────────
// ✅ CHANGE 1: Added mobile2 field to PartyDaySummary
data class PartyDaySummary(
    val partyId     : String = "",
    val partyName   : String = "",
    val marko       : String = "",
    val mobile      : String = "",
    val mobile2     : String = "",     // ← NEW: second mobile number from party_list
    val totalAmount : Double = 0.0,
    val billCount   : Int    = 0,
    val buyerType   : String = "PARTY"
)

// ─── Adapter (unchanged) ──────────────────────────────────────────────────────
class PartyDaySummaryAdapter(
    private val list:    List<PartyDaySummary>,
    private val onClick: (PartyDaySummary) -> Unit
) : RecyclerView.Adapter<PartyDaySummaryAdapter.VH>() {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvInitial: TextView  = v.findViewById(R.id.tvPartyInitial)
        val tvName:    TextView  = v.findViewById(R.id.tvPartyName)
        val tvMarko:   TextView  = v.findViewById(R.id.tvPartyMarko)
        val tvTotal:   TextView  = v.findViewById(R.id.tvPartyTotalBusiness)
        val tvBillCnt: TextView? = try { v.findViewById(R.id.tvBillCount) } catch (e: Exception) { null }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_party_summary, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = list[position]
        holder.tvInitial.text = item.partyName.take(1).uppercase()
        holder.tvName.text    = item.partyName
        holder.tvMarko.text   = if (item.marko.isNotBlank()) "Marko: ${item.marko}" else item.mobile
        holder.tvTotal.text   = "₹${formatAmount(item.totalAmount)}"
        holder.tvBillCnt?.visibility = View.GONE
        holder.itemView.setOnClickListener { onClick(item) }
    }

    override fun getItemCount() = list.size
}