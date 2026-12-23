package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.CortexEngine
import com.example.core.AppLanguage
import com.example.core.KeystoreVault
import com.example.core.configureAppCheck
import com.example.data.ItachiRepository
import com.example.data.PreferencesStore
import com.example.platform.AvieOverlayService
import com.example.platform.VoiceController
import com.example.ui.AuthScreen
import com.example.ui.ItachiShell
import com.example.ui.ItachiViewModel
import com.example.ui.theme.ItachiTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var launchRouteState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val firebaseReady = FirebaseApp.getApps(this).isNotEmpty()
        if (firebaseReady) {
            // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModels.
            configureAppCheck(this, intent)
        }

        enableEdgeToEdge()
        launchRouteState.value = intent?.getStringExtra(AvieOverlayService.EXTRA_LAUNCH_ROUTE)

        setContent {
            val prefsStore = remember { PreferencesStore(applicationContext) }
            val prefs by prefsStore.preferences.collectAsStateWithLifecycle(
                initialValue = com.example.data.AppPreferences()
            )
            ItachiTheme(darkTheme = prefs.darkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    if (!firebaseReady) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Firebase Configuration Missing",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "This APK was built without app/google-services.json. Add the GOOGLE_SERVICES_JSON secret in GitHub Actions and rebuild the release APK to enable Sign-In, sync, and AI.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }
                    } else {
                        ItachiRoot(
                            prefsStore = prefsStore,
                            darkTheme = prefs.darkTheme,
                            languageCode = prefs.languageCode,
                            launchRoute = launchRouteState.value
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launchRouteState.value = intent.getStringExtra(AvieOverlayService.EXTRA_LAUNCH_ROUTE)
    }
}

@Composable
private fun ItachiRoot(
    prefsStore: PreferencesStore,
    darkTheme: Boolean,
    languageCode: String,
    launchRoute: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(
            language = AppLanguage.fromCode(languageCode),
            onLanguageChange = { lang -> scope.launch { prefsStore.setLanguage(lang.code) } },
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            val vm: ItachiViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val appCtx = context.applicationContext
                        val vault = KeystoreVault(appCtx)
                        val repo = ItachiRepository(appCtx)
                        val cortex = CortexEngine(vault)
                        val voice = VoiceController(appCtx)
                        ItachiViewModel(appCtx, repo, prefsStore, vault, cortex, voice)
                    }
                }
            )
            ItachiShell(
                vm = vm,
                initialLaunchRoute = launchRoute,
                onSignedOut = { currentUser = null }
            )
        }
    }
}
