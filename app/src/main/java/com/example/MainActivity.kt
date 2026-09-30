package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.GeoStampApp
import com.example.ui.GeoStampViewModel
import com.example.ui.theme.GeoStampTheme

class MainActivity : ComponentActivity() {

    private val viewModel: GeoStampViewModel by viewModels {
        GeoStampViewModel.Factory(application)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GeoStampTheme {
                GeoStampApp(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onPermissionsResult()
    }
}
