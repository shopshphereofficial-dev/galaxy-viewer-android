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

class MainActivity : AppCompatActivity() {
    private lateinit var viewer: SubsamplingScaleImageView
    private lateinit var status: TextView
    private val pickCode = 71

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFF080B14.toInt()) }
        val header = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20, 18, 20, 12) }
        header.addView(TextView(this).apply { text = "GALAXY VIEWER"; textSize = 21f; setTextColor(0xFFEAF2FF.toInt()); letterSpacing = .12f })
        header.addView(TextView(this).apply { text = "Explore huge images • pinch to zoom • drag to move"; textSize = 12f; setTextColor(0xFF9AAAC4.toInt()); setPadding(0, 5, 0, 12) })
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
        status = TextView(this).apply { text = "Select your downloaded TIFF file to begin."; textSize = 12f; setTextColor(0xFFB8C6DD.toInt()); setPadding(20, 8, 20, 10) }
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
        status.text = "Opening: $name"
        try {
            viewer.setImage(ImageSource.uri(uri))
            status.text = "Loaded: $name • Pinch to zoom, drag to explore"
        } catch (_: Exception) {
            status.text = "This TIFF encoding may not be supported by this Android decoder. Try the JPEG preview."
            Toast.makeText(this, "Unable to decode this TIFF on this device", Toast.LENGTH_LONG).show()
        }
    }
}
