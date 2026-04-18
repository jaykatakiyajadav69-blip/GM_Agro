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

class PartyManagementActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    // All party bills for the selected date
    private val allPartyBills = mutableListOf<PartyDaySummary>()
    private val filteredList  = mutableListOf<PartyDaySummary>()

    private lateinit var rvParties:    RecyclerView
    private lateinit var etSearch:     TextInputEditText
    private lateinit var tvDate:       TextView
    private lateinit var tvNoData:     TextView
    private lateinit var adapter:      PartyDaySummaryAdapter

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

        adapter = PartyDaySummaryAdapter(filteredList) { summary ->
            val intent = Intent(this, PartyBillsActivity::class.java)
            intent.putExtra("partyId",   summary.partyId)
            intent.putExtra("partyName", summary.partyName)
            intent.putExtra("marko",     summary.marko)
            intent.putExtra("mobile",    summary.mobile)
            intent.putExtra("date",      selectedDate)
            startActivity(intent)
        }

        rvParties.layoutManager = LinearLayoutManager(this)
        rvParties.adapter = adapter

        tvDate.text = formatDateDisplay(selectedDate)

        // Date picker
        findViewById<View>(R.id.layoutDatePicker).setOnClickListener { showDatePicker() }
        findViewById<MaterialButton>(R.id.btnToday).setOnClickListener {
            selectedDate = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
            tvDate.text  = formatDateDisplay(selectedDate)
            loadBillsForDate()
        }

        // Search
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { filterList(s.toString()) }
            override fun beforeTextChanged(s: CharSequence?, i: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, i: Int, b: Int, c: Int) {}
        })

        loadBillsForDate()
    }

    private fun showDatePicker() {
        val cal = Calendar.getInstance()
        // Parse current selected date
        try {
            val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
            cal.time = sdf.parse(selectedDate) ?: Date()
        } catch (e: Exception) { /* use today */ }

        DatePickerDialog(this, { _, year, month, day ->
            selectedDate = "%02d-%02d-%04d".format(day, month + 1, year)
            tvDate.text  = formatDateDisplay(selectedDate)
            loadBillsForDate()
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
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
            .whereEqualTo("transactionType", "SALE")
            .get()
            .addOnSuccessListener { snap ->
                // Group by partyId → sum amounts
                val grouped = mutableMapOf<String, PartyDaySummary>()

                snap.documents.forEach { doc ->
                    val pid   = doc.getString("partyId") ?: return@forEach
                    val pName = doc.getString("partyName") ?: ""
                    val marko = doc.getString("marko") ?: ""
                    val mob   = doc.getString("partyMobile") ?: ""
                    val grand = doc.getDouble("grandTotal") ?: 0.0
                    val bills = grouped[pid]?.billCount ?: 0

                    val existing = grouped[pid]
                    if (existing == null) {
                        grouped[pid] = PartyDaySummary(
                            partyId    = pid,
                            partyName  = pName,
                            marko      = marko,
                            mobile     = mob,
                            totalAmount = grand,
                            billCount  = 1
                        )
                    } else {
                        grouped[pid] = existing.copy(
                            totalAmount = existing.totalAmount + grand,
                            billCount   = existing.billCount + 1
                        )
                    }
                }

                allPartyBills.addAll(
                    grouped.values.sortedByDescending { it.totalAmount }
                )

                filterList(etSearch.text.toString())
            }
    }

    private fun filterList(query: String) {
        filteredList.clear()
        val q = query.trim().lowercase()
        filteredList.addAll(
            if (q.isEmpty()) allPartyBills
            else allPartyBills.filter {
                it.partyName.lowercase().contains(q) || it.marko.lowercase().contains(q)
            }
        )
        adapter.notifyDataSetChanged()
        tvNoData.visibility = if (filteredList.isEmpty()) View.VISIBLE else View.GONE
    }
}

// ─── Data class for party-day summary ─────────────────────────────────────────
data class PartyDaySummary(
    val partyId     : String = "",
    val partyName   : String = "",
    val marko       : String = "",
    val mobile      : String = "",
    val totalAmount : Double = 0.0,
    val billCount   : Int    = 0
)

// ─── Adapter ──────────────────────────────────────────────────────────────────
class PartyDaySummaryAdapter(
    private val list:    List<PartyDaySummary>,
    private val onClick: (PartyDaySummary) -> Unit
) : RecyclerView.Adapter<PartyDaySummaryAdapter.VH>() {

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val tvInitial:  TextView = v.findViewById(R.id.tvPartyInitial)
        val tvName:     TextView = v.findViewById(R.id.tvPartyName)
        val tvMarko:    TextView = v.findViewById(R.id.tvPartyMarko)
        val tvTotal:    TextView = v.findViewById(R.id.tvPartyTotalBusiness)
        val tvBillCnt:  TextView = v.findViewById(R.id.tvBillCount)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_party_summary, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = list[position]
        holder.tvInitial.text = item.partyName.take(1).uppercase()
        holder.tvName.text    = item.partyName
        holder.tvMarko.text   = if (item.marko.isNotBlank()) "Marko: ${item.marko}" else item.mobile
        holder.tvTotal.text   = "₹${formatAmount(item.totalAmount)}"
        holder.tvBillCnt.text = "${item.billCount} bill${if (item.billCount > 1) "s" else ""}"
        holder.itemView.setOnClickListener { onClick(item) }
    }

    override fun getItemCount() = list.size
}