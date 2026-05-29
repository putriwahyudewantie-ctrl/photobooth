package com.example.dyuputrana
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Button
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.print.PrintHelper
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import com.bumptech.glide.load.resource.bitmap.FitCenter
import android.view.Surface



class MainActivity : ComponentActivity() {

    private lateinit var previewView: PreviewView
    private var imageCapture: ImageCapture? = null
    private lateinit var cameraExecutor: ExecutorService
    private val thumbnails = mutableListOf<ImageView>()
    private val recentPhotos = mutableListOf<Uri>()

    private val CAMERA_PERMISSION_CODE = 10

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        previewView = findViewById(R.id.previewView)
        thumbnails.addAll(
            listOf(
                findViewById(R.id.thumb1),
                findViewById(R.id.thumb2),
                findViewById(R.id.thumb3),
                findViewById(R.id.thumb4)
            )
        )

        val btnStart: Button = findViewById(R.id.btnStart)
        val btnCapture: Button = findViewById(R.id.btnCapture)
        val btnRetake: Button = findViewById(R.id.btnRetake)
        val btnSave: Button = findViewById(R.id.btnSave)
        val btnPrint: Button = findViewById(R.id.btnPrint)
        val btnShare: Button = findViewById(R.id.btnShare)

        cameraExecutor = Executors.newSingleThreadExecutor()

        btnStart.setOnClickListener {
            if (allPermissionsGranted()) {
                startCamera()
            } else {
                requestPermissions()
            }
        }

        btnCapture.setOnClickListener { takePhoto() }

        btnRetake.setOnClickListener {
            if (recentPhotos.isNotEmpty()) {
                recentPhotos.removeLast()
                updateThumbnails()
                Toast.makeText(this, "Foto terakhir dihapus.", Toast.LENGTH_SHORT).show()
            }
        }

        btnSave.setOnClickListener {
            Toast.makeText(this, "Foto otomatis disimpan ke galeri.", Toast.LENGTH_SHORT).show()
        }

        btnPrint.setOnClickListener { printLastPhoto() }
        btnShare.setOnClickListener { shareLastPhoto() }

        // Langsung minta izin saat awal
        requestPermissions()
    }
    private fun allPermissionsGranted(): Boolean {
        val cameraPermission = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
        return cameraPermission == PackageManager.PERMISSION_GRANTED
    }

    private fun requestPermissions() {
        val permissions = mutableListOf(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            permissions.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
        ActivityCompat.requestPermissions(this, permissions.toTypedArray(), CAMERA_PERMISSION_CODE)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_PERMISSION_CODE) {
            if (grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                startCamera()
            } else {
                Toast.makeText(this, "Izin kamera diperlukan untuk melanjutkan.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            val rotation = previewView.display?.rotation ?: Surface.ROTATION_0

            val preview = Preview.Builder()
                .setTargetRotation(rotation)
                .build()
                .also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                    previewView.scaleX = -1f

                }
            imageCapture = ImageCapture.Builder()
                .setTargetRotation(rotation)
                .build()

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_FRONT_CAMERA,
                    preview,
                    imageCapture
                )
                Toast.makeText(this, "Kamera aktif.", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Kamera gagal dimuat: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }


    private fun takePhoto() {
        val capture = imageCapture ?: return
        val photoFile = File(externalMediaDirs.first(), "photo_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()

        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onError(exc: ImageCaptureException) {
                    Toast.makeText(applicationContext, "Gagal ambil foto: ${exc.message}", Toast.LENGTH_SHORT).show()
                }

                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    val uri = Uri.fromFile(photoFile)
                    addPhoto(uri)
                    MediaStore.Images.Media.insertImage(contentResolver, photoFile.absolutePath, photoFile.name, "Dyuputrana Booth Photo")
                    Toast.makeText(applicationContext, "Foto disimpan ke galeri.", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    private fun addPhoto(uri: Uri) {
        if (recentPhotos.size >= 4) recentPhotos.removeFirst()
        recentPhotos.add(uri)
        updateThumbnails()
    }

    private fun updateThumbnails() {
        for (i in thumbnails.indices) {
            if (i < recentPhotos.size) {
                Glide.with(this)
                    .load(recentPhotos[i])
                    .transform(FitCenter(), CenterCrop())
                    .into(thumbnails[i])

                if (CameraSelector.DEFAULT_FRONT_CAMERA == CameraSelector.DEFAULT_FRONT_CAMERA) {
                    thumbnails[i].scaleX = -1f
                } else {
                    thumbnails[i].scaleX = 1f
                }
            } else {
                thumbnails[i].setImageDrawable(null)
            }
        }
    }



    private fun printLastPhoto() {
        if (recentPhotos.isEmpty()) {
            Toast.makeText(this, "Belum ada foto untuk dicetak.", Toast.LENGTH_SHORT).show()
            return
        }
        val bitmap = MediaStore.Images.Media.getBitmap(contentResolver, recentPhotos.last())
        PrintHelper(this).apply {
            scaleMode = PrintHelper.SCALE_MODE_FIT
            printBitmap("Dyuputrana Booth Photo", bitmap)
        }
    }

    private fun shareLastPhoto() {
        if (recentPhotos.isEmpty()) {
            Toast.makeText(this, "Belum ada foto untuk dibagikan.", Toast.LENGTH_SHORT).show()
            return
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, recentPhotos.last())
        }
        startActivity(Intent.createChooser(shareIntent, "Bagikan ke:"))
    }
}