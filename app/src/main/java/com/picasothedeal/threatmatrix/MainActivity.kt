package com.picasothedeal.threatmatrix

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.picasothedeal.threatmatrix.data.ApiService
import com.picasothedeal.threatmatrix.data.ThreatRepository
import com.picasothedeal.threatmatrix.data.TokenManager
import com.picasothedeal.threatmatrix.ui.FeedScreen
import com.picasothedeal.threatmatrix.ui.ThreatViewModel
import com.picasothedeal.threatmatrix.ui.theme.ThreatMatrixTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.Cache
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File

private const val API_HOST = "threat-matrix-api.picasothedealer-com.workers.dev"
private const val HTTP_CACHE_BYTES = 10L * 1024 * 1024

class MainActivity : ComponentActivity() {

    private val viewModel: ThreatViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val store = TokenManager(applicationContext, API_HOST)
                val client = OkHttpClient.Builder()
                    .cookieJar(store)
                    // honours the server's cache headers and keeps the last feed for offline use
                    .cache(Cache(File(applicationContext.cacheDir, "http"), HTTP_CACHE_BYTES))
                    .build()
                val api = Retrofit.Builder()
                    .baseUrl("https://$API_HOST/")
                    .client(client)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build()
                    .create(ApiService::class.java)
                return ThreatViewModel(ThreatRepository(api), store) as T
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    viewModel.tick()
                    delay(60_000)
                }
            }
        }

        setContent {
            val dark = viewModel.darkTheme ?: isSystemInDarkTheme()
            ThreatMatrixTheme(dark = dark) {
                FeedScreen(viewModel = viewModel, dark = dark)
            }
        }
    }
}
