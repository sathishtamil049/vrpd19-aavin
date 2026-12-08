package `in`.co.smitpark.aavinmms.ui

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import `in`.co.smitpark.aavinmms.R
import `in`.co.smitpark.aavinmms.data.AppDatabase
import `in`.co.smitpark.aavinmms.data.MemberEntity
import `in`.co.smitpark.aavinmms.data.SessionManager
import `in`.co.smitpark.aavinmms.databinding.ActivityMainBinding
import `in`.co.smitpark.aavinmms.model.Member
import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.activity.result.contract.ActivityResultContracts
import `in`.co.smitpark.aavinmms.network.ApiClient
import `in`.co.smitpark.aavinmms.network.GlideAuth
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var session: SessionManager
    private lateinit var adapter: MemberAdapter
    private lateinit var db: AppDatabase

    private var currentKycFilter = ""
    private var searchJob: Job? = null

    private val importFilePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) uploadImportFile(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (!session.isLoggedIn()) {
            goToLogin()
            return
        }

        db = AppDatabase.getInstance(this)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.tvUserInfo.text = "${session.getFullName()} (${session.getRole().uppercase()})"

        adapter = MemberAdapter { member ->
            val i = Intent(this, MemberDetailActivity::class.java)
            i.putExtra("member", member)
            startActivity(i)
        }
        binding.rvMembers.layoutManager = LinearLayoutManager(this)
        binding.rvMembers.adapter = adapter

        binding.swipeRefresh.setOnRefreshListener { loadMembers() }
        binding.btnLogout.setOnClickListener {
            lifecycleScope.launch {
                withContext(Dispatchers.IO) { db.memberDao().clearAll() }
                session.clear()
                goToLogin()
            }
        }
        binding.fabAddMember.setOnClickListener {
            startActivity(Intent(this, MemberFormActivity::class.java))
        }

        if (session.isAdmin()) {
            binding.adminToolsBar.visibility = View.VISIBLE
            binding.btnAdminAllPdf.setOnClickListener { openAdminReport("all_pdf") }
            binding.btnAdminChecklist.setOnClickListener { openAdminReport("kyc_checklist") }
            binding.btnAdminNotice.setOnClickListener { openAdminReport("tamil_notice") }
            binding.btnAdminExport.setOnClickListener { openAdminReport("export_csv") }
            binding.btnAdminImport.setOnClickListener { importFilePicker.launch("*/*") }
        }

        binding.chipGroupKyc.setOnCheckedStateChangeListener { _, checkedIds ->
            currentKycFilter = when (checkedIds.firstOrNull()) {
                R.id.chipPending -> "pending"
                R.id.chipComplete -> "complete"
                else -> ""
            }
            loadMembers()
        }

        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchJob?.cancel()
                searchJob = lifecycleScope.launch {
                    delay(300)
                    loadMembers()
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    override fun onResume() {
        super.onResume()
        if (!session.isLoggedIn()) {
            goToLogin()
            return
        }
        loadMembers()
    }

    private fun loadMembers() {
        binding.swipeRefresh.isRefreshing = true
        val q = binding.etSearch.text?.toString()?.trim().orEmpty()

        lifecycleScope.launch {
            try {
                val api = ApiClient.create(this@MainActivity)
                val res = api.getMembers(query = q, kycStatus = currentKycFilter)
                if (res.code() == 401 || res.body()?.sessionExpired == true) {
                    withContext(Dispatchers.IO) { db.memberDao().clearAll() }
                    Toast.makeText(this@MainActivity, "Session expired. Please sign in again.", Toast.LENGTH_LONG).show()
                    session.clear()
                    goToLogin()
                    return@launch
                }
                val body = res.body()
                if (res.isSuccessful && body != null && body.ok) {
                    binding.tvOfflineBanner.visibility = View.GONE
                    adapter.submitList(body.members)
                    body.stats?.let { st ->
                        binding.tvStatTotal.text = st.total.toString()
                        binding.tvStatComplete.text = st.kycComplete.toString()
                        binding.tvStatPending.text = st.kycPending.toString()
                    }
                    // Save full unfiltered list into Room for offline viewing
                    if (q.isEmpty() && currentKycFilter.isEmpty()) {
                        withContext(Dispatchers.IO) {
                            db.memberDao().replaceAll(body.members.map { MemberEntity.fromModel(it) })
                        }
                    }
                } else {
                    loadFromOfflineCache(q, currentKycFilter)
                }
            } catch (_: Exception) {
                loadFromOfflineCache(q, currentKycFilter)
            } finally {
                binding.swipeRefresh.isRefreshing = false
            }
        }
    }

    private suspend fun loadFromOfflineCache(q: String, kycFilter: String) {
        val cached = withContext(Dispatchers.IO) { db.memberDao().getAll().map { it.toModel() } }
        if (cached.isEmpty()) {
            Toast.makeText(this, "Offline and no cached members available yet.", Toast.LENGTH_SHORT).show()
            return
        }
        binding.tvOfflineBanner.visibility = View.VISIBLE
        val qLow = q.lowercase()
        val filtered: List<Member> = cached.filter { m ->
            val matchQ = qLow.isEmpty() || listOf(
                m.memCode, m.name, m.fatherName, m.mobileNo, m.panCardNo, m.rationCardNo, m.aadharNo
            ).any { it.lowercase().contains(qLow) }
            val matchKyc = when (kycFilter) {
                "pending" -> !m.kycComplete
                "complete" -> m.kycComplete
                else -> true
            }
            matchQ && matchKyc
        }
        adapter.submitList(filtered)
        binding.tvStatTotal.text = cached.size.toString()
        val comp = cached.count { it.kycComplete }
        binding.tvStatComplete.text = comp.toString()
        binding.tvStatPending.text = (cached.size - comp).toString()
    }


    private fun openAdminReport(kind: String) {
        if (kind == "export_csv") {
            downloadCsvInApp()
            return
        }
        lifecycleScope.launch {
            try {
                val api = ApiClient.create(this@MainActivity)
                val res = api.getReportUrls()
                val body = res.body()
                if (!res.isSuccessful || body == null || !body.ok) {
                    Toast.makeText(this@MainActivity, body?.error ?: "Could not fetch report link", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val (rel, title) = when (kind) {
                    "all_pdf" -> body.allPdfUrl to "All Members Bilingual PDF"
                    "kyc_checklist" -> body.kycChecklistUrl to "KYC Checklist Report"
                    "tamil_notice" -> body.tamilNoticeUrl to "Tamil KYC Notice"
                    else -> "" to ""
                }
                if (rel.isBlank()) return@launch
                val i = Intent(this@MainActivity, ReportViewerActivity::class.java)
                i.putExtra("report_title", title)
                i.putExtra("report_url", rel)
                startActivity(i)
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "Error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun downloadCsvInApp() {
        binding.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            try {
                val savedName = withContext(Dispatchers.IO) {
                    val token = session.getToken().orEmpty()
                    val url = GlideAuth.resolveUrl("api/mobile/export-csv")
                    val req = Request.Builder()
                        .url(url)
                        .apply { if (token.isNotBlank()) header("Authorization", "Bearer $token") }
                        .build()
                    val resp = OkHttpClient().newCall(req).execute()
                    if (!resp.isSuccessful) throw RuntimeException("HTTP ${resp.code}")
                    val bytes = resp.body?.bytes() ?: throw RuntimeException("Empty CSV")

                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                    val fname = "VRPD19_Members_$stamp.csv"

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val cv = ContentValues().apply {
                            put(MediaStore.Downloads.DISPLAY_NAME, fname)
                            put(MediaStore.Downloads.MIME_TYPE, "text/csv")
                            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                        }
                        val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv)
                            ?: throw RuntimeException("Could not create Downloads file")
                        contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    } else {
                        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                        dir.mkdirs()
                        File(dir, fname).writeBytes(bytes)
                    }
                    fname
                }
                Toast.makeText(this@MainActivity, "Saved to Downloads: $savedName", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "CSV Export error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            } finally {
                binding.swipeRefresh.isRefreshing = false
            }
        }
    }

    private fun uploadImportFile(uri: Uri) {
        binding.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            try {
                val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw RuntimeException("Cannot read selected file")
                val mime = contentResolver.getType(uri) ?: "application/octet-stream"
                val ext = if (mime.contains("spreadsheet") || uri.toString().endsWith(".xlsx", true)) "xlsx" else "csv"
                val part = MultipartBody.Part.createFormData(
                    "import_file", "members_import.$ext", bytes.toRequestBody(mime.toMediaTypeOrNull())
                )
                val upd = "1".toRequestBody("text/plain".toMediaTypeOrNull())
                val api = ApiClient.create(this@MainActivity)
                val res = api.importMembers(part, upd)
                val body = res.body()
                Toast.makeText(this@MainActivity, body?.message ?: body?.error ?: "Import finished", Toast.LENGTH_LONG).show()
                if (body?.ok == true) loadMembers()
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "Import error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            } finally {
                binding.swipeRefresh.isRefreshing = false
            }
        }
    }

    private fun goToLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }
}
