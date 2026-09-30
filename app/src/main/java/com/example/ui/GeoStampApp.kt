package com.example.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.CameraScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.PhotoDetailScreen
import com.example.ui.screens.PhotoReviewScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SurveyMapScreen

@Composable
fun GeoStampApp(
    viewModel: GeoStampViewModel,
    modifier: Modifier = Modifier
) {
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        when (val screen = currentScreen) {
            is AppScreen.Camera -> {
                CameraScreen(viewModel = viewModel)
            }
            is AppScreen.Review -> {
                PhotoReviewScreen(
                    photo = screen.photo,
                    viewModel = viewModel
                )
            }
            is AppScreen.Gallery -> {
                GalleryScreen(viewModel = viewModel)
            }
            is AppScreen.PhotoDetail -> {
                PhotoDetailScreen(
                    photoId = screen.photoId,
                    viewModel = viewModel
                )
            }
            is AppScreen.Settings -> {
                SettingsScreen(viewModel = viewModel)
            }
            is AppScreen.SurveyMap -> {
                SurveyMapScreen(viewModel = viewModel)
            }
        }
    }
}
