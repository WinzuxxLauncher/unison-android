package app.unison.music

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle

class MainActivity : ComponentActivity() {
    private val vm: UnisonVM by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UnisonTheme {
                // Заставка показывается один раз за запуск (и не повторяется при повороте экрана).
                var showSplash by rememberSaveable { mutableStateOf(true) }
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    AnimatedBackdrop()
                    Box(Modifier.fillMaxSize().systemBarsPadding()) {
                        Root(vm)
                    }
                    if (showSplash) SplashOverlay { showSplash = false }
                }
            }
        }
    }
}

@Composable
private fun Root(vm: UnisonVM) {
    val s by vm.state.collectAsStateWithLifecycle()
    // Смена экрана: старый тает, новый всплывает снизу (pane-in на сайте).
    AnimatedContent(
        targetState = s.screen,
        transitionSpec = {
            (fadeIn(tween(320)) + slideInVertically(tween(320)) { it / 40 }) togetherWith fadeOut(tween(180))
        },
        label = "screen",
    ) { screen ->
        when (screen) {
            Screen.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                BarsLoader()
            }
            Screen.Auth -> AuthScreen(s, vm)
            Screen.Lobby -> LobbyScreen(s, vm)
            Screen.Room -> RoomScreen(s, vm)
        }
    }
}
