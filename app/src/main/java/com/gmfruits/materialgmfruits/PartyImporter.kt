package com.gmfruits.materialgmfruits

import android.content.Context
import android.widget.Toast
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

object PartyImporter {

    private val db = FirebaseFirestore.getInstance()

    data class PartyEntry(
        val partyId:   String,
        val partyName: String,
        val marko:     String,
        val address:   String,
        val mobileNo:  String,
        val mobileNo2: String,
        val createdAt: String
    ) {
        fun toMap(): Map<String, Any> = mapOf(
            "partyId"   to partyId,
            "partyName" to partyName,
            "marko"     to marko,
            "address"   to address,
            "mobileNo"  to mobileNo,
            "mobileNo2" to mobileNo2,
            "createdAt" to createdAt
        )
    }

    fun importAllParties(context: Context, onSuccess: () -> Unit) {
        val currentDate = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
        val parties     = buildPartyList(currentDate)

        // Firestore batch limit is 500 — split if needed
        val chunks = parties.chunked(500)
        var completed = 0

        chunks.forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { party ->
                val ref = db.collection(AppConstants.COLLECTION_PARTY_LIST).document(party.partyId)
                batch.set(ref, party.toMap())
            }
            batch.commit()
                .addOnSuccessListener {
                    completed++
                    if (completed == chunks.size) {
                        Toast.makeText(
                            context,
                            "✅ ${parties.size} Parties imported successfully!",
                            Toast.LENGTH_LONG
                        ).show()
                        onSuccess()
                    }
                }
                .addOnFailureListener { e ->
                    Toast.makeText(
                        context,
                        "❌ Import failed: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
        }
    }

    private fun buildPartyList(date: String): List<PartyEntry> {
        data class RawParty(val name: String, val marko: String, val mo1: String, val mo2Raw: String)

        val raw = listOf(
            RawParty("SONU KUMAR BROTHERS - BIHAR", "SKB2", "9693566902", ""),
            RawParty("MITHILESH KUMAR SAHNI - BIHAR", "MKV", "8999735637", ""),
            RawParty("SHRI GURADATTA FRUIT SUPPLIERS", "SGFK", "9503836573", ""),
            RawParty("ROSHAN SAHANI --BIHAR", "RNS", "8509746001", ""),
            RawParty("RR JASDAL", "CRR", "9725099370", ""),
            RawParty("KASHMIR FRUIT CENTER NASIRBHAI-DAHOD", "KFD", "9426398151", "9313100840"),
            RawParty("PAPUKUMAR MAHETA-BIHAR", "RR", "9102703653", ""),
            RawParty("NITYANANAD SINGH CO-MKS", "NSR", "9305388955", ""),
            RawParty("SINGH FRUIT COMPANY JHUMARI TALAIYA", "JSFC", "9304054423", ""),
            RawParty("RAJA FRUIT CENTRE - DEOGHAR JHARKHAND", "RFCJ", "9313100840", ""),
            RawParty("ASHOK GUPTA FRUIT COMMISION AGENTS-RAMG", "RNT", "7992401949", "9313100840"),
            RawParty("MD.TANWEER ALAM & COMPANY - PATNA", "TAP", "7070215737", ""),
            RawParty("BHARAT LAL & SONS ODISHA BARIPADA", "BLSO", "9861087298", ""),
            RawParty("GOVINDRAM WADHUMAL- BURHANPUR MP", "WG", "9313100840", ""),
            RawParty("VISHAL FRUIT COMPANY MANJERI", "VFCM", "6006410981", "9313100840"),
            RawParty("MH FRUITS CO-MANGALORE", "MA0002", "9902823861", ""),
            RawParty("RAMIZ AYUB MOHAMAD - MANEKCHOK ADI", "RAYUB", "9998365644", ""),
            RawParty("MITHUN DEBNATH - AGARTALA TRIPURA", "NDN", "8794551412", "9313100840"),
            RawParty("GHURAN KUMAR YADAV GUWAHATI", "GKY", "9313100840", ""),
            RawParty("ADESH HIRAMAN NANDALE-SATANA NASHIK", "AHH", "9860904561", ""),
            RawParty("ULINK AGRITECH PRIVATE LIMITED", "INI 2", "8108178711", "8108178723"),
            RawParty("KRISHNA VEGETABLE AND FRUIT SUPPLIR", "C KBC", "7722047133", ""),
            RawParty("SAI FRUIT CO. AZADPUR -DELHI", "SFCDA", "9313100840", ""),
            RawParty("HARSHRAJ COMPANY --DHANBAD", "HRCD", "9313100840", ""),
            RawParty("SHAMBHU FRUIT COMPANY-BOKARO JHARKHAND", "SFCB", "9431321232", "9313100840"),
            RawParty("EKNATH ENAMKE RAMCHANDRA - RAJAPUR", "SVF", "9921127477", ""),
            RawParty("SAMEER JAMEEL QURESHI DELHI C-O JO", "SJO", "8887276238", ""),
            RawParty("IMRAN YUSUF JASDHAN RAJKOT", "CIK", "9726601966", ""),
            RawParty("NABEDUL HUSSAN-C-O RASID", "NHR", "7488653783", ""),
            RawParty("DHIRENDRAKUMAR SINH C-O AVS BIHAR", "DKR", "7020287631", ""),
            RawParty("SHIV FRUIT RAJKOT", "SFR", "9428201601", ""),
            RawParty("HINDUSTAN FRUIT COMPANY & SONS- RANCHI", "HFCS", "9313100840", ""),
            RawParty("RASIDUL SK MAIMUL HOQUE-NAYAGRAM - WESTB", "MBC", "8104946018", ""),
            RawParty("KRUNAL TRIKAMDAS CHANDNANI - ADIPUR", "KTCA", "7859912513", ""),
            RawParty("ANIL MADHUKAR VIBHUTE - SOLAPUR", "AVS", "9049572491", ""),
            RawParty("JINANI AHMADBHAI IKABALBHAI", "KFCM", "9909446127", ""),
            RawParty("MEHUL BHAI VAKANER", "C MEHU", "", ""),
            RawParty("SHIVA SWAMY FRUIT COMPANY HYDERABAD", "SSFC", "9313100840", ""),
            RawParty("SURESH DEENDAYAL GUPTA", "DG", "8743036101", ""),
            RawParty("GAJUMAL MULCHAND FRUITS - AHMEDABAD", "GMA", "9313100840", ""),
            RawParty("SOKIN BHAI SANGOLA C/O HMC", "SO", "9923341920", ""),
            RawParty("S.S.FALTAN", "SSFT", "9021505810", ""),
            RawParty("HASRAT ALI", "HRM", "9709740955", ""),
            RawParty("SL RAJENDIRAN FRUIT - PUDUCHERRY", "SLR", "9313100840", ""),
            RawParty("SRI SAI BALAJI TRADERS-TIRUPATI", "SSBT", "9313100840", ""),
            RawParty("ASIF MOMIN QURESHI-C-O SO SOKINBHAI -DELHI", "AO", "9923172856", ""),
            RawParty("RAJ KUMAR SANJAY - MP", "RS", "9981103509", "9881103509"),
            RawParty("SWAPNIL MOHAN RAKSHE-SANGLI MAHARASHTR", "SMR", "7387234903", ""),
            RawParty("CHANDAN KUMAR BIHAR", "CCF", "9142390903", ""),
            RawParty("BG FRUITS", "BGF", "7019334836", ""),
            RawParty("RAHUL KUMAR LAXMI SHANKAR - KANPUR", "RLS", "9415040828", ""),
            RawParty("AJAY FRUIT MERCHANT", "MJR1", "9329515522", ""),
            RawParty("SHIV FRUITS COMPANY", "PG", "9881375739", ""),
            RawParty("KRK FRUITS SRIRAM IMPEX - PANRUTI", "KRKP", "9313100840", ""),
            RawParty("SINGH MANISH", "MKS", "9527461154", ""),
            RawParty("JO DELHI", "JO", "9871946684", ""),
            RawParty("SAI RAM FRUITS CHENNAI", "SRF", "9884804830", "9313100840"),
            RawParty("DNYANESHWAR MADHUKAR GHATKAR NASHIK MA", "DMG", "8180886887", ""),
            RawParty("HAMID MOMIN FRUIT CO. DELHI", "HMC", "7834841764", ""),
            RawParty("ASAGAR ALEE BIHAR", "JS", "9155302774", ""),
            RawParty("ABHIMANYU CHOUDHARY", "ABC", "7209645665", ""),
            RawParty("SANJAYBHAI NASIK (C/O DKS)", "CSN", "9113193354", ""),
            RawParty("MDR FRUIT COMPANY - GUWAHATI", "MDR", "9313100840", ""),
            RawParty("MITHLESH KUMAR SAHANI -BIHAR", "MSV", "8250272329", ""),
            RawParty("VICKY KUMAR BIHAR", "VK", "8227870065", ""),
            RawParty("ABHISHEK KUMAR PRADIP SAHANI-BIHAR", "APS", "8873929970", ""),
            RawParty("VAISHNO FRUITS COMPANY - JAMMU", "VFC", "9797596397", ""),
            RawParty("GAFFARBHAI ADAMBHAI JAMNAGAR", "CHG", "9904096845", ""),
            RawParty("SSR INTERNATIONAL S.S.RAJENDARAN - MADURAI", "SSRI", "9825604877", ""),
            RawParty("TUFUIL TUFUIL AHEMD COMPANY UP", "TFC", "8840140030", ""),
            RawParty("NJS NITESHKUMAR JAISAWAL - BIHAR", "NJS", "9049572491", ""),
            RawParty("AKR MD REYAZUDEN BIHAR", "AKR", "6289314453", ""),
            RawParty("GHOUSIYA FRUITS-TUMKUR GFCT", "GFCT", "9313100840", ""),
            RawParty("PANKAJBHAI V", "C PANKAJ V", "", ""),
            RawParty("VIJAYBHAI", "C VIJAY", "", ""),
            RawParty("MEHULNBHAI", "C MEHUL", "", ""),
            // Row 77 "C LALO" skipped — empty name
            RawParty("JAGATPAL VARMA UTTARPRADESH", "JPV", "9819510586", ""),
            RawParty("AJAYBHAI VAKANER", "CAW", "", ""),
            RawParty("AJUBHAI VAKANER", "CAJU", "", ""),
            RawParty("AJAYBHAI VAKANER", "CAJAY", "", ""),
            RawParty("JINANI AHMADBHAI IKABALBHAI", "KFCM", "9909446127", ""),
            RawParty("KASHMIR FRUIT CENTER NASIRBHAI-DAHOD", "KFD", "9426398151", ""),
            RawParty("MAHADEV BHAI DEVSHI BHAI THAN", "C MAHADEV", "9662682569", ""),
            RawParty("MAHESHBHAI GHODASAR", "AR13622", "6355244074", ""),
            RawParty("KIRANBHAI VAKANER", "C KIRAN", "", ""),
            RawParty("GM Garden", "GM", "9313100840", ""),
            RawParty("GM Mandi", "GM", "9313100840", "")
        )

        return raw.mapIndexed { index, r ->
            PartyEntry(
                partyId   = "PARTY-%03d".format(index + 1),
                partyName = r.name,
                marko     = r.marko,
                address   = extractAddress(r.name),
                mobileNo  = r.mo1,
                mobileNo2 = if (r.mo2Raw.isNotBlank()) r.mo2Raw else "9313100840",
                createdAt = date
            )
        }
    }

    private fun extractAddress(name: String): String {
        val idx = name.lastIndexOf('-')
        if (idx < 0) return ""
        return name.substring(idx + 1).trim()
    }
}