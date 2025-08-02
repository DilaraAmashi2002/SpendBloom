package com.example.spendbloom

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class landing2 : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Hide the status bar
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN
        // Hide the action bar
        supportActionBar?.hide()

        enableEdgeToEdge()
        setContentView(R.layout.activity_landing2)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, 0, systemBars.right, systemBars.bottom) // Removed top padding
            insets
        }

        val imageView = findViewById<ImageView>(R.id.imageView4)
        imageView.setOnClickListener {
            val intent = Intent(this, loginbg::class.java)
            startActivity(intent)
        }
    }
}
