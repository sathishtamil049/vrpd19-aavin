package `in`.co.smitpark.aavinmms.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import `in`.co.smitpark.aavinmms.R
import `in`.co.smitpark.aavinmms.data.SessionManager
import `in`.co.smitpark.aavinmms.databinding.ActivityMemberDetailBinding
import `in`.co.smitpark.aavinmms.model.DeleteRequest
import `in`.co.smitpark.aavinmms.model.Member
import `in`.co.smitpark.aavinmms.network.ApiClient
import `in`.co.smitpark.aavinmms.network.GlideAuth
import kotlinx.coroutines.launch

class MemberDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMemberDetailBinding
    private lateinit var session: SessionManager
    private lateinit var member: Member

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        binding = ActivityMemberDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val m = intent.getSerializableExtra("member") as? Member
        if (m == null) {
            finish()
            return
        }
        member = m

        binding.tvDetailHeader.text = "#${m.memCode} — ${m.name}"
        binding.tvDetailKycStatus.text = if (m.kycComplete) "✓ KYC Complete (6/6)" else "⚠ KYC Pending"

        // Load member photo via Glide & enable full-screen tap
        if (m.photoHas && m.photoUrl.isNotBlank()) {
            Glide.with(this)
                .load(GlideAuth.buildGlideUrl(this, m.photoUrl))
                .transform(CenterCrop(), RoundedCorners(18))
                .placeholder(R.mipmap.ic_launcher)
                .error(R.mipmap.ic_launcher)
                .into(binding.ivDetailPhoto)
            binding.tvPhotoTapHint.visibility = View.VISIBLE
            binding.ivDetailPhoto.setOnClickListener {
                openDocViewer("Passport Photo — ${m.name}", m.photoUrl, "image")
            }
        }

        binding.tvDetailBody.text = buildString {
            appendLine("Father / Husband: ${m.fatherName.ifBlank { "-" }}")
            appendLine("Registration Date: ${m.regDate.ifBlank { "-" }}")
            appendLine("Animal / Gender: ${m.animalType} / ${m.gender}")
            appendLine("Mobile: ${m.mobileNo.ifBlank { "-" }}")
            appendLine()
            appendLine("Aadhaar No: ${m.aadharNo.ifBlank { "-" }}")
            appendLine("PAN No: ${m.panCardNo.ifBlank { "-" }}")
            appendLine("Ration Card: ${m.rationCardNo.ifBlank { "-" }}")
            appendLine()
            appendLine("Bank: ${m.bankName.ifBlank { "-" }}")
            appendLine("Account No: ${m.accNo.ifBlank { "-" }}")
            appendLine("IFSC: ${m.ifsc.ifBlank { "-" }}")
            appendLine("Branch: ${m.branchName.ifBlank { "-" }}")
        }

        bindDocButton(binding.btnViewAadhar, "Aadhaar", m.aadharDocHas, m.aadharDocUrl, m.aadharDocType)
        bindDocButton(binding.btnViewPan, "PAN Card", m.panDocHas, m.panDocUrl, m.panDocType)
        bindDocButton(binding.btnViewRation, "Ration Card", m.rationDocHas, m.rationDocUrl, m.rationDocType)
        bindDocButton(binding.btnViewPassbook, "Passbook", m.passbookDocHas, m.passbookDocUrl, m.passbookDocType)

        binding.btnDetailEdit.setOnClickListener {
            val i = Intent(this, MemberFormActivity::class.java)
            i.putExtra("member", member)
            startActivity(i)
            finish()
        }

        binding.btnDetailWhatsapp.setOnClickListener {
            val phone = member.mobileNo.replace(Regex("[^0-9]"), "")
            val msg = "வணக்கம் ${member.name} (உறுப்பினர் எண்: ${member.memCode}), " +
                "VRPD-19 கூவாடு பால் சங்கத்தில் உங்கள் KYC ஆவணங்களை புதுப்பிக்கவும்."
            val url = if (phone.length >= 10) {
                "https://wa.me/91${phone.takeLast(10)}?text=${Uri.encode(msg)}"
            } else {
                "https://wa.me/?text=${Uri.encode(msg)}"
            }
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }

        if (session.isAdmin()) {
            binding.btnDetailDelete.visibility = View.VISIBLE
            binding.btnDetailDelete.setOnClickListener { confirmDelete() }
            binding.btnDetailPdf.visibility = if (m.pdfUrl.isNotBlank()) View.VISIBLE else View.GONE
            binding.btnDetailPdf.setOnClickListener {
                val i = Intent(this, ReportViewerActivity::class.java)
                i.putExtra("report_title", "Member #${m.memCode} — ${m.name}")
                i.putExtra("report_url", m.pdfUrl)
                startActivity(i)
            }
        } else {
            binding.btnDetailDelete.visibility = View.GONE
            binding.btnDetailPdf.visibility = View.GONE
        }
    }

    private fun bindDocButton(btn: Button, label: String, hasDoc: Boolean, url: String, type: String) {
        if (hasDoc && url.isNotBlank()) {
            btn.isEnabled = true
            btn.alpha = 1.0f
            btn.text = "View $label"
            btn.setOnClickListener {
                openDocViewer("$label — ${member.name}", url, type.ifBlank { "image" })
            }
        } else {
            btn.isEnabled = false
            btn.alpha = 0.45f
            btn.text = "$label (None)"
        }
    }

    private fun openDocViewer(title: String, url: String, type: String) {
        val i = Intent(this, DocumentViewerActivity::class.java)
        i.putExtra("doc_title", title)
        i.putExtra("doc_url", url)
        i.putExtra("doc_type", type)
        startActivity(i)
    }

    private fun confirmDelete() {
        AlertDialog.Builder(this)
            .setTitle("Delete Member")
            .setMessage("Permanently delete #${member.memCode} (${member.name})?")
            .setPositiveButton("Delete") { _, _ -> performDelete() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun performDelete() {
        lifecycleScope.launch {
            try {
                val api = ApiClient.create(this@MemberDetailActivity)
                val res = api.deleteMember(DeleteRequest(member.encId))
                if (res.isSuccessful && res.body()?.ok == true) {
                    Toast.makeText(this@MemberDetailActivity, "Member deleted.", Toast.LENGTH_SHORT).show()
                    finish()
                } else {
                    Toast.makeText(this@MemberDetailActivity, res.body()?.error ?: "Delete failed", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@MemberDetailActivity, "Error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }
}
