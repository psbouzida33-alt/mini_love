package app.minilove.android.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.minilove.android.feature.gallery.GalleryScreen
import app.minilove.android.feature.update.UpdateCardRoute

@Composable
fun LoveNavHost() {
    NavHost(navController = rememberNavController(), startDestination = GalleryRoute) {
        composable<GalleryRoute> {
            GalleryScreen(top = { UpdateCardRoute(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) })
        }
    }
}
