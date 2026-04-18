package com.gmfruits.materialgmfruits

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

class MaterialManagementActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    private val allMaterials      = mutableListOf<Material>()
    private val filteredMaterials = mutableListOf<Material>()

    private lateinit var toolbar:        MaterialToolbar
    private lateinit var rvMaterialList: RecyclerView
    private lateinit var fabAddMaterial: ExtendedFloatingActionButton

    private lateinit var manageAdapter: MaterialManageAdapter

    // ──────────────────────────────────────────────────────────────────────────
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_material_management)

        initViews()
        setupToolbar()
        setupRecyclerView()
        setupFab()
        loadMaterials()
    }

    // ── INIT ──────────────────────────────────────────────────────────────────
    private fun initViews() {
        toolbar        = findViewById(R.id.toolbar)
        rvMaterialList = findViewById(R.id.rvMaterialList)
        fabAddMaterial = findViewById(R.id.fabAddMaterial)
    }

    private fun setupToolbar() {
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener { finish() }
    }

    private fun setupRecyclerView() {
        manageAdapter = MaterialManageAdapter(
            filteredMaterials,
            onEdit   = { mat -> showAddEditDialog(mat) },
            onDelete = { mat -> showDeleteDialog(mat) }
        )
        rvMaterialList.layoutManager = LinearLayoutManager(this)
        rvMaterialList.adapter       = manageAdapter

        rvMaterialList.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (dy > 10 && fabAddMaterial.isExtended)   fabAddMaterial.shrink()
                if (dy < -10 && !fabAddMaterial.isExtended) fabAddMaterial.extend()
            }
        })

        fabAddMaterial.post {
            val fabHeight = fabAddMaterial.height
            rvMaterialList.setPadding(0, 0, 0, fabHeight + 40)
            rvMaterialList.clipToPadding = false
        }
    }

    private fun setupFab() {
        fabAddMaterial.setOnClickListener { showAddEditDialog(null) }
    }

    // ── FIRESTORE LOAD ────────────────────────────────────────────────────────
    private fun loadMaterials() {
        db.collection(AppConstants.COLLECTION_MATERIAL_DETAILS)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Toast.makeText(this, "Error: ${error.message}", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }
                allMaterials.clear()
                snapshot?.documents?.forEach { doc ->
                    allMaterials.add(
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
                applyFilter("")
            }
    }

    private fun applyFilter(query: String) {
        val q = query.trim().lowercase()
        filteredMaterials.clear()
        if (q.isEmpty()) {
            filteredMaterials.addAll(allMaterials)
        } else {
            allMaterials.filterTo(filteredMaterials) {
                it.name.lowercase().contains(q) ||
                        it.unit.lowercase().contains(q) ||
                        it.id.lowercase().contains(q)
            }
        }
        manageAdapter.notifyDataSetChanged()
    }

    // ── ADD / EDIT DIALOG ─────────────────────────────────────────────────────
    private fun showAddEditDialog(existingMaterial: Material?) {
        val isEdit = existingMaterial != null

        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_material, null)

        val tilName   = dialogView.findViewById<TextInputLayout>(R.id.tilMatName)
        val etName    = dialogView.findViewById<TextInputEditText>(R.id.etMatName)
        val tilPrice  = dialogView.findViewById<TextInputLayout>(R.id.tilMatPrice)
        val etPrice   = dialogView.findViewById<TextInputEditText>(R.id.etMatPrice)
        val tilUnit   = dialogView.findViewById<TextInputLayout>(R.id.tilMatUnit)
        val etUnit    = dialogView.findViewById<TextInputEditText>(R.id.etMatUnit)
        val tilGst    = dialogView.findViewById<TextInputLayout>(R.id.tilMatGst)
        val etGst     = dialogView.findViewById<TextInputEditText>(R.id.etMatGst)
        val btnCancel = dialogView.findViewById<MaterialButton>(R.id.btnDialogCancel)
        val btnSave   = dialogView.findViewById<MaterialButton>(R.id.btnDialogSave)
        val etStock  = dialogView.findViewById<TextInputEditText>(R.id.etMatStock)

        if (isEdit && existingMaterial != null) {
            etName.setText(existingMaterial.name)
            etPrice.setText(formatAmt(existingMaterial.pricePerUnit))
            etUnit.setText(existingMaterial.unit)
            etGst.setText(

                if (existingMaterial.gstPercent > 0) formatAmt(existingMaterial.gstPercent) else ""
            )


            etStock.setText(formatAmt(existingMaterial.stock))
            btnSave.text = "Update"
        }

        val dialog = MaterialAlertDialogBuilder(this, R.style.MaterialAlertDialog_Rounded)
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        btnCancel.setOnClickListener { dialog.dismiss() }

        btnSave.setOnClickListener {
            val name  = etName.text?.toString()?.trim() ?: ""
            val price = etPrice.text?.toString()?.trim()?.toDoubleOrNull()
            val unit  = etUnit.text?.toString()?.trim() ?: ""
            val gst   = etGst.text?.toString()?.trim()?.toDoubleOrNull() ?: 0.0
            val stockInput = etStock.text?.toString()?.trim()

            val stock = if (stockInput.isNullOrEmpty()) {
                if (existingMaterial != null) existingMaterial.stock else 0.0
            } else {
                stockInput.toDoubleOrNull() ?: 0.0
            }

            var valid = true

            if (name.isEmpty()) {
                tilName.error = "Material name is required"
                valid = false
            } else {
                tilName.error = null
            }

            if (price == null || price <= 0) {
                tilPrice.error = "Enter a valid price"
                valid = false
            } else {
                tilPrice.error = null
            }

            if (unit.isEmpty()) {
                tilUnit.error = "Unit is required (e.g. KG, Box)"
                valid = false
            } else {
                tilUnit.error = null
            }

            if (!valid) return@setOnClickListener

            btnSave.isEnabled = false
            btnSave.text      = if (isEdit) "Saving…" else "Adding…"

            if (isEdit && existingMaterial != null) {
                val updates = mapOf(
                    "name"         to name,
                    "pricePerUnit" to price!!,
                    "unit"         to unit,
                    "gstPercent"   to gst,
                    "stock"        to stock
                )
                db.collection(AppConstants.COLLECTION_MATERIAL_DETAILS)
                    .document(existingMaterial.id)
                    .update(updates)
                    .addOnSuccessListener {
                        dialog.dismiss()
                        Toast.makeText(this, "✅ Material updated!", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener { e ->
                        btnSave.isEnabled = true
                        btnSave.text      = "Update"
                        Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
            } else {
                getNextMaterialDocId { docId ->
                    val data = hashMapOf(
                        "name"         to name,
                        "pricePerUnit" to price!!,
                        "unit"         to unit,
                        "gstPercent"   to gst,
                        "stock"        to stock,
                        "createdAt"    to System.currentTimeMillis()
                    )
                    db.collection(AppConstants.COLLECTION_MATERIAL_DETAILS)
                        .document(docId)
                        .set(data)
                        .addOnSuccessListener {
                            dialog.dismiss()
                            Toast.makeText(
                                this, "✅ Material added ($docId)", Toast.LENGTH_SHORT
                            ).show()
                        }
                        .addOnFailureListener { e ->
                            btnSave.isEnabled = true
                            btnSave.text      = "Add"
                            Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                }
            }
        }

        dialog.show()
    }

    // ── DELETE DIALOG ─────────────────────────────────────────────────────────
    private fun showDeleteDialog(material: Material) {
        val dialogView = LayoutInflater.from(this)
            .inflate(R.layout.dialog_delete_confirm, null)

        val tvName    = dialogView.findViewById<TextView>(R.id.tvDeleteMaterialName)
        val btnCancel = dialogView.findViewById<MaterialButton>(R.id.btnDeleteCancel)
        val btnDelete = dialogView.findViewById<MaterialButton>(R.id.btnDeleteConfirm)

        tvName.text = material.name

        val dialog = MaterialAlertDialogBuilder(this, R.style.MaterialAlertDialog_Rounded)
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        btnCancel.setOnClickListener { dialog.dismiss() }

        btnDelete.setOnClickListener {
            btnDelete.isEnabled = false
            btnDelete.text      = "Deleting…"
            db.collection(AppConstants.COLLECTION_MATERIAL_DETAILS)
                .document(material.id)
                .delete()
                .addOnSuccessListener {
                    dialog.dismiss()
                    Toast.makeText(this, "🗑️ Material deleted", Toast.LENGTH_SHORT).show()
                }
                .addOnFailureListener { e ->
                    btnDelete.isEnabled = true
                    btnDelete.text      = "Delete"
                    Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        }

        dialog.show()
    }

    // ── DOC ID GENERATOR ──────────────────────────────────────────────────────
    private fun getNextMaterialDocId(callback: (String) -> Unit) {
        val counterRef = db.collection("counters").document("material_details")
        db.runTransaction { t ->
            val snap    = t.get(counterRef)
            val nextVal = (snap.getLong("count") ?: 0L) + 1L
            t.set(counterRef, mapOf("count" to nextVal))
            nextVal
        }.addOnSuccessListener { nextVal ->
            val docId = if (nextVal < 1000) "MAT-%03d".format(nextVal) else "MAT-$nextVal"
            callback(docId)
        }.addOnFailureListener {
            callback("MAT-${System.currentTimeMillis().toString().takeLast(6)}")
        }
    }

    // ── LOCAL FORMAT HELPERS (avoid clash with top-level functions) ───────────
    private fun formatAmt(n: Double): String =
        if (n == Math.floor(n) && !n.isInfinite()) n.toLong().toString()
        else "%.2f".format(n)
}

// ═══════════════════════════════════════════════════════════════════════════
// MaterialManageAdapter
// ═══════════════════════════════════════════════════════════════════════════
class MaterialManageAdapter(
    private val items:    List<Material>,
    private val onEdit:   (Material) -> Unit,
    private val onDelete: (Material) -> Unit
) : RecyclerView.Adapter<MaterialManageAdapter.VH>() {

    private val badgeColors = listOf(
        "#1565C0", "#2E7D32", "#6A1B9A", "#AD1457",
        "#E65100", "#00695C", "#0277BD", "#37474F"
    )

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
//        val tvBadge:    TextView    = v.findViewById(R.id.tvBadge)
        val tvMatName:  TextView    = v.findViewById(R.id.tvMatName)
        val tvMatPrice: TextView    = v.findViewById(R.id.tvMatPrice)
        val tvMatGst:   TextView    = v.findViewById(R.id.tvMatGst)
        val tvMatStock: TextView    = v.findViewById(R.id.tvMatStock)

        val btnEdit:    ImageButton = v.findViewById(R.id.btnEditMat)   // ✅ FIXED
        val btnDelete:  ImageButton = v.findViewById(R.id.btnDeleteMat) // ✅ FIXED
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_material_manage, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val mat = items[position]
        val ctx = holder.itemView.context

        // ── Badge ─────────────────────────────────────────────────────────────
//        holder.tvBadge.text = (position + 1).toString()
//        val badgeColor = Color.parseColor(badgeColors[position % badgeColors.size])
//        val bgDrawable = holder.tvBadge.background
//        if (bgDrawable is GradientDrawable) {
//            bgDrawable.setColor(badgeColor)
//        } else {
//            holder.tvBadge.setBackgroundColor(badgeColor)
//        }

        // ── Text ──────────────────────────────────────────────────────────────
        holder.tvMatName.text  = mat.name
        holder.tvMatPrice.text = "₹${fmtA(mat.pricePerUnit)} / ${mat.unit}"

        // ── Stock ─────────────────────────────────────────────────────────────
        holder.tvMatStock.text = "Stock: ${fmtQ(mat.stock)}"
        holder.tvMatStock.setTextColor(
            if (mat.stock <= 0)
                ContextCompat.getColor(ctx, android.R.color.holo_red_dark)
            else
                ContextCompat.getColor(ctx, android.R.color.holo_green_dark)
        )

        // ── GST badge ─────────────────────────────────────────────────────────
        if (mat.gstPercent > 0) {
            holder.tvMatGst.visibility = View.VISIBLE
            holder.tvMatGst.text       = "GST ${fmtQ(mat.gstPercent)}%"
        } else {
            holder.tvMatGst.visibility = View.GONE
        }

        // ── Clicks ────────────────────────────────────────────────────────────
        holder.btnEdit.setOnClickListener   { onEdit(mat) }
        holder.btnDelete.setOnClickListener { onDelete(mat) }
        holder.itemView.setOnClickListener  { onEdit(mat) }
    }

    override fun getItemCount(): Int = items.size

    // Adapter-local helpers (no clash with any top-level fun)
    private fun fmtA(n: Double): String =
        if (n == Math.floor(n) && !n.isInfinite()) n.toLong().toString()
        else "%.2f".format(n)

    private fun fmtQ(n: Double): String =
        if (n == Math.floor(n) && !n.isInfinite()) n.toLong().toString()
        else "%.2f".format(n)
}