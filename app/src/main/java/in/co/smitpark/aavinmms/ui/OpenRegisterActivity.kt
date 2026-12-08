package `in`.co.smitpark.aavinmms.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import `in`.co.smitpark.aavinmms.R
import `in`.co.smitpark.aavinmms.databinding.ActivityOpenRegisterBinding
import `in`.co.smitpark.aavinmms.model.OpenLookupRequest
import `in`.co.smitpark.aavinmms.network.ApiClient
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

class OpenRegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOpenRegisterBinding
    private var mode = "new"
    private var encId = ""

    private var activeKey: String = ""
    private var tempCameraUri: Uri? = null
    private val pickedUris = mutableMapOf<String, Uri>()

    private val cameraPermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCameraNow() else Toast.makeText(this, "Camera permission denied.", Toast.LENGTH_SHORT).show()
    }

    private val takePictureLauncher = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && tempCameraUri != null) {
            launchCropper(tempCameraUri!!)
        }
    }

    private val filePickerLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && activeKey.isNotEmpty()) {
            val mime = contentResolver.getType(uri) ?: ""
            if (mime.startsWith("image/")) {
                launchCropper(uri)
            } else {
                pickedUris[activeKey] = uri
                updatePreview(activeKey, uri, isPdf = true)
            }
        }
    }

    private val cropLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val cropped = res.data?.getStringExtra("cropped_uri")
            if (!cropped.isNullOrBlank() && activeKey.isNotEmpty()) {
                val uri = Uri.parse(cropped)
                pickedUris[activeKey] = uri
                updatePreview(activeKey, uri, isPdf = false)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOpenRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnLookup.setOnClickListener { doLookup() }
        binding.btnNewMode.setOnClickListener {
            mode = "new"
            encId = ""
            resetDocPreviews()
            binding.openFormContainer.visibility = View.VISIBLE
            binding.etOpenCode.isEnabled = true
            binding.etOpenCode.setText(binding.etLookupCode.text.toString().trim())
            binding.tvOpenStatus.text = "New Member Registration Mode"
            binding.tvOpenStatus.visibility = View.VISIBLE
        }

        bindDocControls("photo", binding.btnOpenCamPhoto, binding.btnOpenUpPhoto, "image/*")
        bindDocControls("aadhar", binding.btnOpenCamAadhar, binding.btnOpenUpAadhar, "*/*")
        bindDocControls("pan", binding.btnOpenCamPan, binding.btnOpenUpPan, "*/*")
        bindDocControls("ration", binding.btnOpenCamRation, binding.btnOpenUpRation, "*/*")
        bindDocControls("passbook", binding.btnOpenCamPassbook, binding.btnOpenUpPassbook, "*/*")

        binding.btnOpenSubmit.setOnClickListener { doSubmit() }
    }

    private fun bindDocControls(key: String, camBtn: View, upBtn: View, mime: String) {
        camBtn.setOnClickListener {
            activeKey = key
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                launchCameraNow()
            } else {
                cameraPermLauncher.launch(Manifest.permission.CAMERA)
            }
        }
        upBtn.setOnClickListener {
            activeKey = key
            filePickerLauncher.launch(mime)
        }
    }

    private fun launchCameraNow() {
        val dir = File(cacheDir, "camera").apply { mkdirs() }
        val photoFile = File(dir, "open_cam_${System.currentTimeMillis()}.jpg")
        tempCameraUri = FileProvider.getUriForFile(this, "$packageName.fileprovider", photoFile)
        takePictureLauncher.launch(tempCameraUri!!)
    }

    private fun launchCropper(uri: Uri) {
        val i = Intent(this, ImageCropActivity::class.java)
        i.putExtra("source_uri", uri.toString())
        cropLauncher.launch(i)
    }

    private fun previewViews(key: String): Pair<ImageView, TextView> = when (key) {
        "photo" -> binding.ivOpenPrevPhoto to binding.tvOpenStatusPhoto
        "aadhar" -> binding.ivOpenPrevAadhar to binding.tvOpenStatusAadhar
        "pan" -> binding.ivOpenPrevPan to binding.tvOpenStatusPan
        "ration" -> binding.ivOpenPrevRation to binding.tvOpenStatusRation
        else -> binding.ivOpenPrevPassbook to binding.tvOpenStatusPassbook
    }

    private fun resetDocPreviews() {
        pickedUris.clear()
        listOf("photo", "aadhar", "pan", "ration", "passbook").forEach { key ->
            val (iv, tv) = previewViews(key)
            iv.setImageResource(R.mipmap.ic_launcher)
            tv.text = "Not attached"
        }
    }

    private fun setExistingDocStatus(key: String, hasDoc: Boolean) {
        val (_, tv) = previewViews(key)
        tv.text = if (hasDoc) "Already uploaded ✓ (tap to replace)" else "Not uploaded"
    }

    private fun updatePreview(key: String, uri: Uri, isPdf: Boolean) {
        val (iv, tv) = previewViews(key)
        if (isPdf) {
            tv.text = "PDF ready to upload ✓"
            iv.setImageResource(R.mipmap.ic_launcher)
        } else {
            tv.text = "Cropped image ready ✓"
            Glide.with(this).load(uri).into(iv)
        }
    }

    private fun doLookup() {
        val code = binding.etLookupCode.text.toString().trim()
        if (code.isEmpty()) {
            Toast.makeText(this, "Enter Member ID", Toast.LENGTH_SHORT).show()
            return
        }
        lifecycleScope.launch {
            try {
                val api = ApiClient.create(this@OpenRegisterActivity)
                val res = api.openLookup(OpenLookupRequest(code))
                val body = res.body()
                if (res.isSuccessful && body != null && body.ok && body.member != null) {
                    val m = body.member
                    mode = "existing"
                    encId = m.encId
                    resetDocPreviews()

                    binding.openFormContainer.visibility = View.VISIBLE
                    binding.etOpenCode.setText(m.memCode)
                    binding.etOpenCode.isEnabled = false
                    binding.etOpenName.setText(m.name)
                    binding.etOpenFather.setText(m.fatherName)
                    binding.etOpenMobile.setText(m.mobileNo)
                    binding.etOpenAadhar.setText(m.aadharNo)
                    binding.etOpenPan.setText(m.panCardNo)
                    binding.etOpenRation.setText(m.rationCardNo)
                    binding.etOpenBank.setText(m.bankName)
                    binding.etOpenAcc.setText(m.accNo)
                    binding.etOpenIfsc.setText(m.ifsc)
                    binding.etOpenBranch.setText(m.branchName)

                    setExistingDocStatus("photo", m.photoHas)
                    setExistingDocStatus("aadhar", m.aadharDocHas)
                    setExistingDocStatus("pan", m.panDocHas)
                    setExistingDocStatus("ration", m.rationDocHas)
                    setExistingDocStatus("passbook", m.passbookDocHas)

                    binding.tvOpenStatus.text = "Found Member #${m.memCode} (${m.name}) — Ready to Update"
                    binding.tvOpenStatus.visibility = View.VISIBLE
                } else {
                    binding.tvOpenStatus.text = body?.error ?: "Member not found. Tap 'Register as New Member Instead'."
                    binding.tvOpenStatus.visibility = View.VISIBLE
                    binding.openFormContainer.visibility = View.GONE
                }
            } catch (e: Exception) {
                Toast.makeText(this@OpenRegisterActivity, "Error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun String.toPart(): RequestBody =
        this.toRequestBody("text/plain".toMediaTypeOrNull())

    private fun uriToMultipart(partName: String, uri: Uri?): MultipartBody.Part? {
        uri ?: return null
        val mime = contentResolver.getType(uri) ?: "image/jpeg"
        val ext = if (mime.contains("pdf")) "pdf" else "jpg"
        val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        return MultipartBody.Part.createFormData(partName, "$partName.$ext", bytes.toRequestBody(mime.toMediaTypeOrNull()))
    }

    private fun doSubmit() {
        val code = binding.etOpenCode.text.toString().trim()
        val name = binding.etOpenName.text.toString().trim()
        if (code.isEmpty() || name.isEmpty()) {
            Toast.makeText(this, "Member Code and Name are required.", Toast.LENGTH_SHORT).show()
            return
        }
        binding.btnOpenSubmit.isEnabled = false
        binding.progressOpenSave.visibility = View.VISIBLE

        val fields = mutableMapOf(
            "mode" to mode.toPart(),
            "enc_id" to encId.toPart(),
            "mem_code" to code.toPart(),
            "name" to name.toPart(),
            "father_name" to binding.etOpenFather.text.toString().trim().toPart(),
            "mobile_no" to binding.etOpenMobile.text.toString().trim().toPart(),
            "aadhar_no" to binding.etOpenAadhar.text.toString().trim().toPart(),
            "pan_card_no" to binding.etOpenPan.text.toString().trim().toPart(),
            "ration_card_no" to binding.etOpenRation.text.toString().trim().toPart(),
            "bank_name" to binding.etOpenBank.text.toString().trim().toPart(),
            "acc_no" to binding.etOpenAcc.text.toString().trim().toPart(),
            "ifsc" to binding.etOpenIfsc.text.toString().trim().toPart(),
            "branch_name" to binding.etOpenBranch.text.toString().trim().toPart()
        )

        lifecycleScope.launch {
            try {
                val api = ApiClient.create(this@OpenRegisterActivity)
                val res = api.openSave(
                    fields = fields,
                    photo = uriToMultipart("photo_file", pickedUris["photo"]),
                    aadharDoc = uriToMultipart("aadhar_file", pickedUris["aadhar"]),
                    panDoc = uriToMultipart("pan_file", pickedUris["pan"]),
                    rationDoc = uriToMultipart("ration_file", pickedUris["ration"]),
                    passbookDoc = uriToMultipart("passbook_file", pickedUris["passbook"])
                )
                val body = res.body()
                if (res.isSuccessful && body != null && body.ok) {
                    Toast.makeText(this@OpenRegisterActivity, body.message ?: "Submitted!", Toast.LENGTH_LONG).show()
                    finish()
                } else {
                    Toast.makeText(this@OpenRegisterActivity, body?.error ?: "Failed to submit", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@OpenRegisterActivity, "Error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            } finally {
                binding.btnOpenSubmit.isEnabled = true
                binding.progressOpenSave.visibility = View.GONE
            }
        }
    }
}
