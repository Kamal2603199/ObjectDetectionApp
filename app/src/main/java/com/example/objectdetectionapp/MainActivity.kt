package com.example.objectdetectionapp

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.provider.MediaStore
import android.widget.*
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeler
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.objects.DetectedObject
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions

class MainActivity : AppCompatActivity() {

    companion object {
        private const val IMAGE_REQUEST_CODE = 5
        private const val CAMERA_PERMISSION_CODE = 1
        private const val CAMERA_REQUEST_CODE = 2
    }

    var bitmap: Bitmap? = null
    var Gate: String = "No"
    var Index: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val button1: Button = findViewById(R.id.button)
        val button2: Button = findViewById(R.id.button2)
        val button3: Button = findViewById(R.id.button3)
        val switch1: Switch = findViewById(R.id.switch1)
        val text: TextView = findViewById(R.id.textView2)

        switch1.setOnClickListener {
            Gate = if (switch1.isChecked) "Yes" else "No"
            switch1.text = "Using image labeling model : $Gate"
        }

        button1.setOnClickListener {
            pickImageGallery()
        }

        button2.setOnClickListener {
            text.text = ""
            text.alpha = 0f
            Index = 0
            findObjects(bitmap, text)
        }

        button3.setOnClickListener {
            if (ContextCompat.checkSelfPermission(this,
                    android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                startActivityForResult(intent, CAMERA_REQUEST_CODE)
            } else {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(android.Manifest.permission.CAMERA),
                    CAMERA_PERMISSION_CODE
                )
            }
        }
    }

    private fun findObjects(bitmap: Bitmap?, text: TextView) {
        val options = ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()

        val objectDetector = ObjectDetection.getClient(options)
        val labeler = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS)

        if (bitmap != null) {
            val image = InputImage.fromBitmap(bitmap, 0)
            objectDetector.process(image).addOnSuccessListener { objects ->
                bitmap.writeLabelsAndDrawRectangles(objects, labeler, text)
            }.addOnFailureListener { e -> }
        }
    }

    fun Bitmap.writeLabelsAndDrawRectangles(
        objects: List<DetectedObject>,
        labeler: ImageLabeler,
        text: TextView
    ): Bitmap? {
        val imageView: ImageView = findViewById(R.id.imageView4)
        val myBitmap = copy(config ?: Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(myBitmap)
        var objIndx = 0

        for (obj in objects) {
            val boundingBox = obj.boundingBox
            var prevConf = 0
            var currConf = 0
            var objLabel = "I DON'T KNOW"
            objIndx += 1

            if (Gate == "No") {
                for (label in obj.labels) {
                    currConf = label.confidence.toInt()
                    if (currConf >= prevConf) {
                        objLabel = label.text
                    }
                    prevConf = currConf
                }
            } else if (Gate == "Yes") {
                // Safely crop — avoid out of bounds
                val left = boundingBox.left.coerceAtLeast(0)
                val top = boundingBox.top.coerceAtLeast(0)
                val width = boundingBox.width().coerceAtMost(myBitmap.width - left)
                val height = boundingBox.height().coerceAtMost(myBitmap.height - top)

                if (width > 0 && height > 0) {
                    val croppedBitmap = Bitmap.createBitmap(myBitmap, left, top, width, height)
                    val img = InputImage.fromBitmap(croppedBitmap, 0)
                    val currentIndex = objIndx

                    labeler.process(img).addOnSuccessListener { labels ->
                        Index += 1
                        if (labels.isNotEmpty()) {
                            val outputText = text.text.toString() +
                                    "$currentIndex --> ${labels[0].text} : ${"%.2f".format(labels[0].confidence)}\n"
                            text.text = outputText
                            text.alpha = 0.8f
                        }
                    }
                }
                objLabel = objIndx.toString()
            }

            Paint().apply {
                color = Color.RED
                style = Paint.Style.STROKE
                strokeWidth = 4.0f
                isAntiAlias = true
                canvas.drawRect(boundingBox, this)
            }

            Paint().apply {
                color = Color.RED
                textSize = 32.0f
                isAntiAlias = true
                canvas.drawText(
                    objLabel,
                    boundingBox.left.toFloat(),
                    boundingBox.top.toFloat() - 8f,
                    this
                )
            }
        }

        imageView.setImageBitmap(myBitmap)
        return myBitmap
    }

    private fun pickImageGallery() {
        val intent = Intent(Intent.ACTION_PICK)
        intent.type = "image/*"
        startActivityForResult(intent, IMAGE_REQUEST_CODE)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_PERMISSION_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                startActivityForResult(intent, CAMERA_REQUEST_CODE)
            } else {
                Toast.makeText(
                    this,
                    "Camera permission denied!",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val imageView: ImageView = findViewById(R.id.imageView4)
        if (resultCode == Activity.RESULT_OK) {
            if (requestCode == IMAGE_REQUEST_CODE) {
                val imageUri: Uri? = data?.data
                bitmap = MediaStore.Images.Media.getBitmap(
                    contentResolver, Uri.parse(imageUri.toString())
                )
                imageView.setImageBitmap(bitmap)
            } else if (requestCode == CAMERA_REQUEST_CODE) {
                bitmap = data!!.extras!!.get("data") as Bitmap
                imageView.setImageBitmap(bitmap)
            }
        }
    }
}