package com.carlostamayo.clasealvolante

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.carlostamayo.clasealvolante.ui.AppNavigation
import com.carlostamayo.clasealvolante.ui.theme.ClaseAlVolanteTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as ClaseAlVolanteApp).container
        setContent {
            ClaseAlVolanteTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation(container)
                }
            }
        }
    }
}
