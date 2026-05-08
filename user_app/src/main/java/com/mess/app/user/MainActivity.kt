package com.mess.app.user

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mess.app.user.repository.FirebaseRepository
import com.mess.app.user.repository.UserPreference
import com.mess.app.user.screens.HomeScreen
import com.mess.app.user.screens.NotificationsScreen
import com.mess.app.user.screens.PaymentScreen
import com.mess.app.user.screens.RegistrationScreen
import com.mess.app.user.screens.UsageScreen
import com.mess.app.user.ui.theme.MessTheme
import com.mess.app.user.viewmodel.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.foundation.layout.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        val deviceId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID)
        val repository = FirebaseRepository()
        val userPreference = UserPreference(this)
        
        requestPermissions()
        
        setContent {
            val navController = rememberNavController()
            val userViewModel: UserViewModel = viewModel(
                factory = ViewModelFactory(repository, userPreference, deviceId = deviceId, appContext = applicationContext)
            )
            val userId by userViewModel.userId.collectAsState()

            var isAutoTimeEnabled by remember { mutableStateOf(true) }
            val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

            DisposableEffect(lifecycleOwner) {
                val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                        isAutoTimeEnabled = try {
                            Settings.Global.getInt(contentResolver, Settings.Global.AUTO_TIME) == 1
                        } catch (e: Exception) { true }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            MessTheme {
                if (!isAutoTimeEnabled) {
                    TimeSecurityScreen()
                } else {
                    val appConfig by userViewModel.appConfig.collectAsState()
                    var dismissedUpdate by remember { mutableStateOf(false) }
                    
                    val currentVersion = try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            packageManager.getPackageInfo(packageName, 0).longVersionCode.toInt()
                        } else {
                            @Suppress("DEPRECATION")
                            packageManager.getPackageInfo(packageName, 0).versionCode
                        }
                    } catch (e: Exception) { 0 }

                    val showUpdateDialog = remember(appConfig, dismissedUpdate) {
                        val latest = appConfig?.latestVersionCode ?: 0
                        latest > currentVersion && !dismissedUpdate
                    }

                    if (showUpdateDialog && appConfig != null) {
                        val isForced = appConfig!!.isForced

                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = { 
                                if (!isForced) dismissedUpdate = true 
                            },
                            properties = androidx.compose.ui.window.DialogProperties(
                                dismissOnBackPress = !isForced,
                                dismissOnClickOutside = !isForced
                            ),
                            title = { androidx.compose.material3.Text("Update Available") },
                            text = { androidx.compose.material3.Text("A new version (${appConfig!!.latestVersionName}) is available.\n\nInstalled: V$currentVersion\nLatest: V${appConfig!!.latestVersionCode}") },
                            confirmButton = {
                                androidx.compose.material3.Button(
                                    onClick = {
                                        dismissedUpdate = true
                                        navController.navigate("update")
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    androidx.compose.material3.Text("Update Now")
                                }
                            },
                            dismissButton = if (!isForced) {
                                {
                                    androidx.compose.material3.TextButton(onClick = { dismissedUpdate = true }) {
                                        androidx.compose.material3.Text("Later")
                                    }
                                }
                            } else null,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                            containerColor = androidx.compose.ui.graphics.Color.White
                        )
                    }

                    if (userId == null) {
                        RegistrationScreen(
                            viewModel = userViewModel,
                            onNavigateToHome = { navController.navigate("home") }
                        )
                    } else {
                        NavHost(navController = navController, startDestination = "home") {
                            composable("home") {
                                val homeViewModel: HomeViewModel = viewModel(
                                    factory = ViewModelFactory(repository, userId = userId!!)
                                )
                                HomeScreen(
                                    viewModel = homeViewModel,
                                    onNavigateToUsage = { navController.navigate("usage") },
                                    onNavigateToNotifications = { navController.navigate("notifications") },
                                    onNavigateToPayment = { navController.navigate("payment") }
                                )
                            }
                            composable("update") {
                                val updateUrl = appConfig?.updateUrl ?: ""
                                val updateViewModel: UpdateViewModel = viewModel()
                                com.mess.app.user.screens.UpdateScreen(
                                    url = updateUrl,
                                    viewModel = updateViewModel
                                )
                            }
                            composable("usage") {
                                val usageViewModel: UsageViewModel = viewModel(
                                    factory = ViewModelFactory(repository, userId = userId!!)
                                )
                                UsageScreen(
                                    viewModel = usageViewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("notifications") {
                                val notificationsViewModel: NotificationsViewModel = viewModel(
                                    factory = ViewModelFactory(repository, userId = userId!!)
                                )
                                NotificationsScreen(
                                    viewModel = notificationsViewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable("payment") {
                                val paymentViewModel: PaymentViewModel = viewModel(
                                    factory = ViewModelFactory(repository, userId = userId!!)
                                )
                                PaymentScreen(
                                    viewModel = paymentViewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun requestPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
    }
}

@Composable
fun TimeSecurityScreen() {
    androidx.compose.material3.Surface(
        modifier = Modifier.fillMaxSize(),
        color = androidx.compose.ui.graphics.Color.White
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            androidx.compose.material3.Icon(
                imageVector = Icons.Default.Timer,
                contentDescription = null,
                modifier = Modifier.size(80.dp),
                tint = androidx.compose.ui.graphics.Color(0xFF36F449)
            )
            Spacer(modifier = Modifier.height(24.dp))
            androidx.compose.material3.Text(
                text = "Incorrect Time Detected",
                fontSize = 24.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = androidx.compose.ui.graphics.Color.Black
            )
            Spacer(modifier = Modifier.height(16.dp))
            androidx.compose.material3.Text(
                text = "Your device time is set manually. For security, please go to Settings and enable 'Set time automatically' to use the app.",
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                color = androidx.compose.ui.graphics.Color.Gray,
                fontSize = 16.sp,
                lineHeight = 24.sp
            )
            Spacer(modifier = Modifier.height(32.dp))
            androidx.compose.material3.Text(
                text = "Restart the app after fixing.",
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = androidx.compose.ui.graphics.Color(0xFF1E88E5)
            )
        }
    }
}