package com.vocabtrainer.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vocabtrainer.app.data.WordUnit
import com.vocabtrainer.app.ui.FavoritesScreen
import com.vocabtrainer.app.ui.HomeScreen
import com.vocabtrainer.app.ui.ReviewListScreen
import com.vocabtrainer.app.ui.ReviewScreen
import com.vocabtrainer.app.ui.SearchScreen
import com.vocabtrainer.app.ui.StudyScreen
import com.vocabtrainer.app.ui.VocabTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VocabTheme {
                VocabApp()
            }
        }
    }
}

private sealed interface Screen {
    data object Home : Screen
    data class Study(val unit: WordUnit) : Screen
    data object Review : Screen
    data object ReviewList : Screen
    data object Favorites : Screen
    data object Search : Screen
}

@Composable
fun VocabApp(viewModel: VocabViewModel = viewModel()) {
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }

    BackHandler(enabled = screen !is Screen.Home) {
        screen = Screen.Home
    }

    when (val current = screen) {
        Screen.Home -> HomeScreen(
            viewModel = viewModel,
            onOpenUnit = { screen = Screen.Study(it) },
            onOpenReview = { screen = Screen.Review },
            onOpenReviewList = { screen = Screen.ReviewList },
            onOpenFavorites = { screen = Screen.Favorites },
            onOpenSearch = { screen = Screen.Search }
        )

        is Screen.Study -> StudyScreen(
            unit = current.unit,
            viewModel = viewModel,
            onBack = { screen = Screen.Home }
        )

        Screen.Review -> ReviewScreen(
            viewModel = viewModel,
            onBack = { screen = Screen.Home }
        )

        Screen.ReviewList -> ReviewListScreen(
            viewModel = viewModel,
            onBack = { screen = Screen.Home }
        )

        Screen.Favorites -> FavoritesScreen(
            viewModel = viewModel,
            onBack = { screen = Screen.Home }
        )

        Screen.Search -> SearchScreen(
            viewModel = viewModel,
            onBack = { screen = Screen.Home }
        )
    }
}
