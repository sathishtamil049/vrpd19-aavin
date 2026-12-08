package `in`.co.smitpark.aavinmms.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import `in`.co.smitpark.aavinmms.data.SessionManager
import `in`.co.smitpark.aavinmms.databinding.ActivityReportViewerBinding
import `in`.co.smitpark.aavinmms.network.GlideAuth

class ReportViewerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityReportViewerBinding
    private lateinit var session: SessionManager
    private var reportTitle: String = "VRPD19_Report"

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        binding = ActivityReportViewerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        reportTitle = intent.getStringExtra("report_title") ?: "VRPD-19 Report"
        val rawUrl = intent.getStringExtra("report_url").orEmpty()
        binding.tvReportTitle.text = reportTitle

        binding.btnCloseReport.setOnClickListener { finish() }
        binding.btnPrintPdf.setOnClickListener { printOrSavePdf() }

        if (rawUrl.isBlank()) {
            Toast.makeText(this, "Invalid report URL", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val ws = binding.wvReport.settings
        ws.javaScriptEnabled = true
        ws.domStorageEnabled = true
        ws.loadWithOverviewMode = true
        ws.useWideViewPort = true
        ws.builtInZoomControls = true
        ws.displayZoomControls = false
        ws.cacheMode = WebSettings.LOAD_NO_CACHE

        val token = session.getToken().orEmpty()
        val authHeaders = if (token.isNotBlank()) {
            mapOf("Authorization" to "Bearer $token")
        } else {
            emptyMap()
        }

        binding.wvReport.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (newProgress < 100) {
                    binding.progressReport.visibility = View.VISIBLE
                    binding.progressReport.progress = newProgress
                } else {
                    binding.progressReport.visibility = View.GONE
                }
            }
        }

        binding.wvReport.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                // If user taps an attached KYC PDF/image inside the report, open it in native DocumentViewerActivity
                if (url.contains("/file?")) {
                    val i = Intent(this@ReportViewerActivity, DocumentViewerActivity::class.java)
                    i.putExtra("doc_title", "Attached Document")
                    i.putExtra("doc_url", url)
                    i.putExtra("doc_type", "pdf")
                    startActivity(i)
                    return true
                }
                // Keep internal filter links (e.g., KYC All / Pending / Complete) inside this in-app viewer with Bearer token
                val targetUrl = ensureBtParam(url, token)
                view?.loadUrl(targetUrl, authHeaders)
                return true
            }
        }

        val fullUrl = ensureBtParam(GlideAuth.resolveUrl(rawUrl), token)
        binding.wvReport.loadUrl(fullUrl, authHeaders)
    }

    private fun ensureBtParam(url: String, token: String): String {
        if (token.isBlank() || url.contains("bt=")) return url
        val sep = if (url.contains("?")) "&" else "?"
        return "$url${sep}bt=${Uri.encode(token)}"
    }

    private fun printOrSavePdf() {
        try {
            val pm = getSystemService(Context.PRINT_SERVICE) as PrintManager
            val safeJob = reportTitle.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val adapter = binding.wvReport.createPrintDocumentAdapter(safeJob)
            val attrs = PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build()
            pm.print(safeJob, adapter, attrs)
        } catch (e: Exception) {
            Toast.makeText(this, "Print error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }
}
