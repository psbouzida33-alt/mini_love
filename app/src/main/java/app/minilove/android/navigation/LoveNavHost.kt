package app.minilove.android.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.minilove.android.feature.gallery.GalleryScreen

@Composable
fun LoveNavHost() {
    NavHost(navController = rememberNavController(), startDestination = GalleryRoute) {
        composable<GalleryRoute> { GalleryScreen() }
    }
}
