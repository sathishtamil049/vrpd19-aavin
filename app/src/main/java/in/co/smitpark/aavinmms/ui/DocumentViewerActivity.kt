package `in`.co.smitpark.aavinmms.ui

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import `in`.co.smitpark.aavinmms.data.SessionManager
import `in`.co.smitpark.aavinmms.databinding.ActivityDocumentViewerBinding
import `in`.co.smitpark.aavinmms.network.GlideAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

class DocumentViewerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDocumentViewerBinding
    private var zoomScale = 1.0f
    private var rotDeg = 0f

    private var pdfRenderer: PdfRenderer? = null
    private var pdfPfd: ParcelFileDescriptor? = null
    private var currentPage = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDocumentViewerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val title = intent.getStringExtra("doc_title") ?: "Document Viewer"
        val url = intent.getStringExtra("doc_url").orEmpty()
        val type = intent.getStringExtra("doc_type") ?: "image"

        binding.tvDocTitle.text = title
        binding.btnDocClose.setOnClickListener { finish() }

        if (url.isBlank()) {
            showError("Document URL is empty.")
            return
        }

        if (type.equals("pdf", ignoreCase = true)) {
            loadPdfDocument(url)
        } else {
            loadImageDocument(url)
        }
    }

    private fun loadImageDocument(url: String) {
        binding.barImageTools.visibility = View.VISIBLE
        binding.barPdfTools.visibility = View.GONE

        Glide.with(this)
            .load(GlideAuth.buildGlideUrl(this, url))
            .into(binding.ivDocImage)

        binding.btnZoomIn.setOnClickListener {
            zoomScale = (zoomScale + 0.25f).coerceAtMost(3.5f)
            applyTransform()
        }
        binding.btnZoomOut.setOnClickListener {
            zoomScale = (zoomScale - 0.25f).coerceAtLeast(0.5f)
            applyTransform()
        }
        binding.btnRotate.setOnClickListener {
            rotDeg = (rotDeg + 90f) % 360f
            applyTransform()
        }
        binding.btnReset.setOnClickListener {
            zoomScale = 1.0f
            rotDeg = 0f
            applyTransform()
        }
    }

    private fun applyTransform() {
        binding.ivDocImage.scaleX = zoomScale
        binding.ivDocImage.scaleY = zoomScale
        binding.ivDocImage.rotation = rotDeg
    }

    private fun loadPdfDocument(url: String) {
        binding.barImageTools.visibility = View.GONE
        binding.barPdfTools.visibility = View.VISIBLE
        binding.progressDoc.visibility = View.VISIBLE

        lifecycleScope.launch {
            try {
                val pdfFile = withContext(Dispatchers.IO) {
                    val fullUrl = GlideAuth.resolveUrl(url)
                    val token = SessionManager(this@DocumentViewerActivity).getToken().orEmpty()
                    val client = OkHttpClient()
                    val req = Request.Builder()
                        .url(fullUrl)
                        .apply { if (token.isNotBlank()) header("Authorization", "Bearer $token") }
                        .build()
                    val resp = client.newCall(req).execute()
                    if (!resp.isSuccessful) throw RuntimeException("HTTP ${resp.code}")
                    val bytes = resp.body?.bytes() ?: throw RuntimeException("Empty PDF response")
                    val dir = File(cacheDir, "docs").apply { mkdirs() }
                    val out = File(dir, "preview_${System.currentTimeMillis()}.pdf")
                    out.writeBytes(bytes)
                    out
                }

                pdfPfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                pdfRenderer = PdfRenderer(pdfPfd!!)
                currentPage = 0
                renderPdfPage(0)

                binding.btnPdfPrev.setOnClickListener {
                    if (currentPage > 0) renderPdfPage(currentPage - 1)
                }
                binding.btnPdfNext.setOnClickListener {
                    val total = pdfRenderer?.pageCount ?: 0
                    if (currentPage + 1 < total) renderPdfPage(currentPage + 1)
                }
            } catch (e: Exception) {
                showError("Failed to load PDF: ${e.localizedMessage ?: "Unknown error"}")
            } finally {
                binding.progressDoc.visibility = View.GONE
            }
        }
    }

    private fun renderPdfPage(index: Int) {
        val renderer = pdfRenderer ?: return
        if (index < 0 || index >= renderer.pageCount) return
        currentPage = index
        renderer.openPage(index).use { page ->
            val scale = 2
            val bmp = Bitmap.createBitmap(page.width * scale, page.height * scale, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            binding.ivDocImage.setImageBitmap(bmp)
        }
        binding.tvPdfPage.text = "${currentPage + 1} / ${renderer.pageCount}"
        binding.btnPdfPrev.isEnabled = currentPage > 0
        binding.btnPdfNext.isEnabled = currentPage + 1 < renderer.pageCount
    }

    private fun showError(msg: String) {
        binding.tvDocError.text = msg
        binding.tvDocError.visibility = View.VISIBLE
    }

    override fun onDestroy() {
        super.onDestroy()
        try { pdfRenderer?.close() } catch (_: Exception) {}
        try { pdfPfd?.close() } catch (_: Exception) {}
    }
}
