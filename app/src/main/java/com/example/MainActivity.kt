package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.editor.DocumentEditorScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.PdfToolRunnerScreen
import com.example.ui.screens.SignupScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.SmartBizTheme
import com.example.ui.viewmodel.Screen
import com.example.ui.viewmodel.SmartBizViewModel
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PDFBoxResourceLoader.init(applicationContext)
        enableEdgeToEdge()
        setContent {
            SmartBizTheme {
                val viewModel: SmartBizViewModel = viewModel()
                val currentScreen by viewModel.currentScreen.collectAsState()

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AnimatedContent(
                        targetState = currentScreen,
                        transitionSpec = {
                            when {
                                initialState is Screen.Splash -> {
                                    (fadeIn(tween(420, easing = FastOutSlowInEasing)) +
                                        scaleIn(initialScale = 0.96f, animationSpec = tween(420, easing = FastOutSlowInEasing))) togetherWith
                                        fadeOut(tween(300, easing = FastOutSlowInEasing))
                                }
                                targetState is Screen.DocumentEditor -> {
                                    (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 4 } + fadeIn(tween(260))) togetherWith
                                        (slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { -it / 6 } + fadeOut(tween(200)))
                                }
                                initialState is Screen.DocumentEditor && targetState is Screen.Dashboard -> {
                                    (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { -it / 6 } + fadeIn(tween(240))) togetherWith
                                        (slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 4 } + fadeOut(tween(200)))
                                }
                                targetState is Screen.Dashboard -> {
                                    (fadeIn(tween(340, easing = FastOutSlowInEasing)) +
                                        scaleIn(initialScale = 0.97f, animationSpec = tween(340))) togetherWith
                                        fadeOut(tween(240))
                                }
                                else -> {
                                    fadeIn(tween(280)) togetherWith fadeOut(tween(220))
                                }
                            }
                        },
                        label = "screen_navigation"
                    ) { screen ->
                        when (screen) {
                            is Screen.Splash -> SplashScreen(onFinished = { viewModel.finishSplash() })
                            is Screen.Login -> LoginScreen(viewModel)
                            is Screen.Signup -> SignupScreen(viewModel)
                            is Screen.Dashboard -> DashboardScreen(viewModel)
                            is Screen.DocumentEditor -> DocumentEditorScreen(viewModel)
                            is Screen.ToolRunner -> PdfToolRunnerScreen(viewModel)
                            is Screen.Guide -> GuideScreen(viewModel)
                        }
                    }
                }
            }
        }
    }
}
