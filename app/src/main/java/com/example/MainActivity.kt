package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.ImageLoader
import coil.decode.SvgDecoder
import com.example.ui.screens.GameApp
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AppViewModelFactory
import com.example.ui.viewmodel.GameViewModel
import com.example.ui.viewmodel.MatchViewModel
import com.example.ui.viewmodel.SaveManagerViewModel
import com.example.ui.viewmodel.SquadViewModel
import com.example.ui.viewmodel.TransfersViewModel
import dagger.hilt.android.AndroidEntryPoint
import okhttp3.OkHttpClient

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Coil to support SVG rendering, hardware bitmaps and set User-Agent header
        val imageLoader = ImageLoader.Builder(this)
            .allowHardware(true)
            .okHttpClient {
                OkHttpClient.Builder()
                    .addInterceptor { chain ->
                        val request = chain.request().newBuilder()
                            .header(
                                "User-Agent",
                                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/114.0.0.0 Safari/537.36"
                            )
                            .build()
                        chain.proceed(request)
                    }
                    .build()
            }
            .components {
                add(SvgDecoder.Factory())
            }
            .build()
        coil.Coil.setImageLoader(imageLoader)

        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                val factory = AppViewModelFactory(application)
                val gameViewModel: GameViewModel = viewModel(factory = factory)
                val matchViewModel: MatchViewModel = viewModel(factory = factory)
                val transfersViewModel: TransfersViewModel = viewModel(factory = factory)
                val squadViewModel: SquadViewModel = viewModel(factory = factory)
                val saveManagerViewModel: SaveManagerViewModel = viewModel(factory = factory)

                GameApp(
                    viewModel = gameViewModel,
                    matchViewModel = matchViewModel,
                    transfersViewModel = transfersViewModel,
                    squadViewModel = squadViewModel,
                    saveManagerViewModel = saveManagerViewModel
                )
            }
        }
    }
}
