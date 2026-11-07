package com.ifce.adveditor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ifce.adveditor.feature.library.LibraryRoute
import com.ifce.adveditor.ui.theme.ADVEditorTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ADVEditorTheme {
                LibraryRoute()
            }
        }
    }
}
