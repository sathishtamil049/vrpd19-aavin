package `in`.co.smitpark.aavinmms.ui

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import `in`.co.smitpark.aavinmms.databinding.ActivityImageCropBinding
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

class ImageCropActivity : AppCompatActivity() {

    private lateinit var binding: ActivityImageCropBinding
    private var originalBmp: Bitmap? = null
    private var currentBmp: Bitmap? = null
    private var rotDeg = 0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityImageCropBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val uriStr = intent.getStringExtra("source_uri")
        if (uriStr.isNullOrBlank()) {
            finish()
            return
        }

        try {
            val uri = Uri.parse(uriStr)
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes == null) {
                finish()
                return
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = if (bytes.size > 2_000_000) 2 else 1 }
            originalBmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            currentBmp = originalBmp
            binding.ivCropPreview.setImageBitmap(currentBmp)
        } catch (e: Exception) {
            Toast.makeText(this, "Could not open image: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        binding.btnCropCancel.setOnClickListener {
            setResult(Activity.RESULT_CANCELED)
            finish()
        }

        binding.btnCropRotate.setOnClickListener {
            rotDeg = (rotDeg + 90f) % 360f
            currentBmp = rotateBitmap(currentBmp ?: return@setOnClickListener, 90f)
            binding.ivCropPreview.setImageBitmap(currentBmp)
        }

        binding.btnCropSquare.setOnClickListener {
            val src = currentBmp ?: return@setOnClickListener
            val side = min(src.width, src.height)
            val x = (src.width - side) / 2
            val y = (src.height - side) / 2
            currentBmp = Bitmap.createBitmap(src, x, y, side, side)
            binding.ivCropPreview.setImageBitmap(currentBmp)
        }

        binding.btnCropCard.setOnClickListener {
            val src = currentBmp ?: return@setOnClickListener
            val targetH = (src.width * 2) / 3
            if (targetH <= src.height) {
                val y = (src.height - targetH) / 2
                currentBmp = Bitmap.createBitmap(src, 0, y, src.width, targetH)
            } else {
                val targetW = (src.height * 3) / 2
                val x = ((src.width - targetW) / 2).coerceAtLeast(0)
                currentBmp = Bitmap.createBitmap(src, x, 0, targetW.coerceAtMost(src.width), src.height)
            }
            binding.ivCropPreview.setImageBitmap(currentBmp)
        }

        binding.btnCropFull.setOnClickListener {
            currentBmp = originalBmp
            rotDeg = 0f
            binding.ivCropPreview.setImageBitmap(currentBmp)
        }

        binding.btnCropDone.setOnClickListener {
            val bmp = currentBmp ?: return@setOnClickListener
            try {
                val dir = File(cacheDir, "cropped").apply { mkdirs() }
                val outFile = File(dir, "crop_${System.currentTimeMillis()}.jpg")
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                }
                val outUri = FileProvider.getUriForFile(this, "$packageName.fileprovider", outFile)
                val res = Intent().putExtra("cropped_uri", outUri.toString())
                setResult(Activity.RESULT_OK, res)
                finish()
            } catch (e: Exception) {
                Toast.makeText(this, "Save failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun rotateBitmap(src: Bitmap, deg: Float): Bitmap {
        val m = Matrix().apply { postRotate(deg) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }
}
