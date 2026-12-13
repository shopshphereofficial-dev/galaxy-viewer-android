package com.utilitynest.galaxyviewer

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.davemorrissey.labs.subscaleview.ImageSource
import com.davemorrissey.labs.subscaleview.SubsamplingScaleImageView
import com.davemorrissey.labs.subscaleview.decoder.SkiaImageRegionDecoder

class MainActivity : AppCompatActivity() {
    private lateinit var viewer: SubsamplingScaleImageView
    private lateinit var status: TextView
    private val pickCode = 71

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFF080B14.toInt()) }
        val header = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 18, 20, 12) }
        header.addView(TextView(this).apply { text = "GALAXY VIEWER"; textSize = 21f; setTextColor(0xFFEAF2FF.toInt()); letterSpacing = .12f })
        header.addView(TextView(this).apply { text = "Huge TIFF / BigTIFF • pinch to zoom • drag to move"; textSize = 12f; setTextColor(0xFF9AAAC4.toInt()); setPadding(0, 5, 0, 12) })
        header.addView(Button(this).apply {
            text = "OPEN TIFF / IMAGE"
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                    putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/tiff", "image/x-tiff", "image/jpeg", "image/png"))
                }
                startActivityForResult(intent, pickCode)
            }
        })
        status = TextView(this).apply { text = "Select a TIFF, BigTIFF, JPEG or PNG."; textSize = 12f; setTextColor(0xFFB8C6DD.toInt()); setPadding(20, 8, 20, 10) }
        viewer = SubsamplingScaleImageView(this).apply {
            setBackgroundColor(0xFF05070D.toInt())
            setMinimumScaleType(SubsamplingScaleImageView.SCALE_TYPE_CENTER_INSIDE)
            setPanLimit(SubsamplingScaleImageView.PAN_LIMIT_INSIDE)
            isQuickScaleEnabled = true; isZoomEnabled = true; isPanEnabled = true
        }
        root.addView(header); root.addView(status)
        root.addView(viewer, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
    }

    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != pickCode || resultCode != Activity.RESULT_OK) return
        val uri: Uri = data?.data ?: return
        try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        val name = uri.lastPathSegment ?: "Selected image"
        val mime = contentResolver.getType(uri)?.lowercase().orEmpty()
        val isTiff = mime.contains("tiff") || name.substringAfterLast('.', "").lowercase() in setOf("tif", "tiff", "btf", "bigtiff")
        status.text = if (isTiff) "Opening TIFF with native tiled decoder: $name" else "Opening image: $name"
        try {
            if (isTiff) {
                viewer.setRegionDecoderClass(TiffRegionDecoder::class.java)
            } else {
                viewer.setRegionDecoderClass(SkiaImageRegionDecoder::class.java)
            }
            viewer.setOnImageEventListener(object : SubsamplingScaleImageView.OnImageEventListener {
                override fun onReady() { status.post { status.text = "Ready: $name • pinch to zoom, drag to explore" } }
                override fun onImageLoaded() { status.post { status.text = "Loaded: $name" } }
                override fun onPreviewLoadError(e: Exception) {}
                override fun onImageLoadError(e: Exception) {
                    status.post { status.text = "Could not decode this file: ${e.message ?: "unsupported TIFF encoding"}" }
                }
                override fun onTileLoadError(e: Exception) {
                    status.post { status.text = "A TIFF tile could not be decoded: ${e.message ?: "decoder error"}" }
                }
                override fun onPreviewReleased() {}
            })
            viewer.setImage(ImageSource.uri(uri))
        } catch (e: Exception) {
            status.text = "Unable to open file: ${e.message ?: "unsupported format"}"
            Toast.makeText(this, status.text, Toast.LENGTH_LONG).show()
        }
    }
}
