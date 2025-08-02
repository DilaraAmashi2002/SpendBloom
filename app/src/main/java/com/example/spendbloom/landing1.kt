package com.example.spendbloom

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class landing1 : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Hide status bar
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN
        // Hide action bar
        supportActionBar?.hide()

        enableEdgeToEdge()
        setContentView(R.layout.activity_landing1)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, 0, systemBars.right, systemBars.bottom) // remove top padding
            insets
        }

        val imageView = findViewById<ImageView>(R.id.imageView4)
        imageView.setOnClickListener {
            val intent = Intent(this, landing2::class.java)
            startActivity(intent)
        }
    }
}
