package `in`.co.smitpark.aavinmms.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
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
import `in`.co.smitpark.aavinmms.databinding.ActivityMemberFormBinding
import `in`.co.smitpark.aavinmms.model.Member
import `in`.co.smitpark.aavinmms.network.ApiClient
import `in`.co.smitpark.aavinmms.network.GlideAuth
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

class MemberFormActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMemberFormBinding
    private var editingMember: Member? = null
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

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMemberFormBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val genders = listOf("Male", "Female", "Other")
        val animals = listOf("Cow", "Buffalo", "Both")
        binding.spGender.adapter = ArrayAdapter(this, R.layout.spinner_item, genders)
        binding.spAnimal.adapter = ArrayAdapter(this, R.layout.spinner_item, animals)

        editingMember = intent.getSerializableExtra("member") as? Member
        editingMember?.let { m ->
            binding.tvFormTitle.text = "Edit Member #${m.memCode}"
            binding.etMemCode.setText(m.memCode)
            binding.etRegDate.setText(m.regDate)
            binding.etName.setText(m.name)
            binding.etFatherName.setText(m.fatherName)
            binding.etMobile.setText(m.mobileNo)
            binding.spGender.setSelection(genders.indexOf(m.gender).coerceAtLeast(0))
            binding.spAnimal.setSelection(animals.indexOf(m.animalType).coerceAtLeast(0))
            binding.etAadhar.setText(m.aadharNo)
            binding.etPan.setText(m.panCardNo)
            binding.etRation.setText(m.rationCardNo)
            binding.etBankName.setText(m.bankName)
            binding.etAccNo.setText(m.accNo)
            binding.etIfsc.setText(m.ifsc)
            binding.etBranch.setText(m.branchName)

            loadExistingThumb("photo", m.photoHas, m.photoUrl, "image")
            loadExistingThumb("aadhar", m.aadharDocHas, m.aadharDocUrl, m.aadharDocType)
            loadExistingThumb("pan", m.panDocHas, m.panDocUrl, m.panDocType)
            loadExistingThumb("ration", m.rationDocHas, m.rationDocUrl, m.rationDocType)
            loadExistingThumb("passbook", m.passbookDocHas, m.passbookDocUrl, m.passbookDocType)
        } ?: run {
            binding.etRegDate.setText("2001-01-02")
        }

        bindDocControls("photo", binding.btnCamPhoto, binding.btnUpPhoto, "image/*")
        bindDocControls("aadhar", binding.btnCamAadhar, binding.btnUpAadhar, "*/*")
        bindDocControls("pan", binding.btnCamPan, binding.btnUpPan, "*/*")
        bindDocControls("ration", binding.btnCamRation, binding.btnUpRation, "*/*")
        bindDocControls("passbook", binding.btnCamPassbook, binding.btnUpPassbook, "*/*")

        binding.btnSaveMember.setOnClickListener { saveMember() }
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
        val photoFile = File(dir, "cam_${System.currentTimeMillis()}.jpg")
        tempCameraUri = FileProvider.getUriForFile(this, "$packageName.fileprovider", photoFile)
        takePictureLauncher.launch(tempCameraUri!!)
    }

    private fun launchCropper(uri: Uri) {
        val i = Intent(this, ImageCropActivity::class.java)
        i.putExtra("source_uri", uri.toString())
        cropLauncher.launch(i)
    }

    private fun previewViews(key: String): Pair<ImageView, TextView> = when (key) {
        "photo" -> binding.ivPrevPhoto to binding.tvStatusPhoto
        "aadhar" -> binding.ivPrevAadhar to binding.tvStatusAadhar
        "pan" -> binding.ivPrevPan to binding.tvStatusPan
        "ration" -> binding.ivPrevRation to binding.tvStatusRation
        else -> binding.ivPrevPassbook to binding.tvStatusPassbook
    }

    private fun loadExistingThumb(key: String, hasDoc: Boolean, url: String, type: String) {
        if (!hasDoc || url.isBlank()) return
        val (iv, tv) = previewViews(key)
        tv.text = if (type == "pdf") "PDF Uploaded ✓" else "Image Uploaded ✓"
        if (type != "pdf") {
            Glide.with(this).load(GlideAuth.buildGlideUrl(this, url)).placeholder(R.mipmap.ic_launcher).into(iv)
        }
    }

    private fun updatePreview(key: String, uri: Uri, isPdf: Boolean) {
        val (iv, tv) = previewViews(key)
        if (isPdf) {
            tv.text = "PDF ready to upload"
            iv.setImageResource(R.mipmap.ic_launcher)
        } else {
            tv.text = "Cropped image ready ✓"
            Glide.with(this).load(uri).into(iv)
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

    private fun saveMember() {
        val code = binding.etMemCode.text.toString().trim()
        val name = binding.etName.text.toString().trim()
        if (code.isEmpty() || name.isEmpty()) {
            Toast.makeText(this, "Member Code and Name are required.", Toast.LENGTH_SHORT).show()
            return
        }

        binding.btnSaveMember.isEnabled = false
        binding.progressSave.visibility = View.VISIBLE

        val fields = mutableMapOf(
            "mem_code" to code.toPart(),
            "reg_date" to binding.etRegDate.text.toString().trim().toPart(),
            "name" to name.toPart(),
            "father_name" to binding.etFatherName.text.toString().trim().toPart(),
            "mobile_no" to binding.etMobile.text.toString().trim().toPart(),
            "gender" to binding.spGender.selectedItem.toString().toPart(),
            "animal_type" to binding.spAnimal.selectedItem.toString().toPart(),
            "aadhar_no" to binding.etAadhar.text.toString().trim().toPart(),
            "pan_card_no" to binding.etPan.text.toString().trim().toPart(),
            "ration_card_no" to binding.etRation.text.toString().trim().toPart(),
            "bank_name" to binding.etBankName.text.toString().trim().toPart(),
            "acc_no" to binding.etAccNo.text.toString().trim().toPart(),
            "ifsc" to binding.etIfsc.text.toString().trim().toPart(),
            "branch_name" to binding.etBranch.text.toString().trim().toPart()
        )
        editingMember?.encId?.takeIf { it.isNotBlank() }?.let { fields["enc_id"] = it.toPart() }

        lifecycleScope.launch {
            try {
                val api = ApiClient.create(this@MemberFormActivity)
                val res = api.saveMember(
                    fields = fields,
                    photo = uriToMultipart("photo_file", pickedUris["photo"]),
                    aadharDoc = uriToMultipart("aadhar_file", pickedUris["aadhar"]),
                    panDoc = uriToMultipart("pan_file", pickedUris["pan"]),
                    rationDoc = uriToMultipart("ration_file", pickedUris["ration"]),
                    passbookDoc = uriToMultipart("passbook_file", pickedUris["passbook"])
                )
                val body = res.body()
                if (res.isSuccessful && body != null && body.ok) {
                    Toast.makeText(this@MemberFormActivity, body.message ?: "Saved!", Toast.LENGTH_SHORT).show()
                    finish()
                } else {
                    Toast.makeText(this@MemberFormActivity, body?.error ?: "Save failed (HTTP ${res.code()})", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@MemberFormActivity, "Error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            } finally {
                binding.btnSaveMember.isEnabled = true
                binding.progressSave.visibility = View.GONE
            }
        }
    }
}
