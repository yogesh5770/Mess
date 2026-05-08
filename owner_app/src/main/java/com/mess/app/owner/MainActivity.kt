package com.mess.app.owner

import android.content.Context
import android.os.Bundle
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Timer
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import com.mess.app.owner.repository.OwnerPreference
import com.mess.app.owner.repository.OwnerRepository
import kotlinx.coroutines.launch
import com.mess.app.owner.screens.OwnerDashboardScreen
import com.mess.app.owner.screens.OwnerLoginScreen
import com.mess.app.owner.viewmodel.DashboardViewModel
import android.content.Intent
import android.net.Uri
import com.mess.app.owner.ui.theme.MessTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        val repository = OwnerRepository()
        val ownerPreference = OwnerPreference(this)
        
        setContent {
            val navController = rememberNavController()
            val isLoggedIn by ownerPreference.isLoggedIn.collectAsState(initial = false)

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

            if (!isAutoTimeEnabled) {
                TimeSecurityScreen()
            } else if (!isLoggedIn) {
                OwnerLoginScreen(onLoginSuccess = { 
                    lifecycleScope.launch {
                        ownerPreference.setLoggedIn(true)
                    }
                })
            } else {
                var appConfigState by remember { mutableStateOf<com.mess.app.owner.model.AppConfig?>(null) }
                var dismissedUpdate by remember { mutableStateOf(false) }
                
                LaunchedEffect(Unit) {
                    repository.observeAppConfig().collect { config ->
                        appConfigState = config
                    }
                }

                val currentVersion = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        packageManager.getPackageInfo(packageName, 0).longVersionCode.toInt()
                    } else {
                        @Suppress("DEPRECATION")
                        packageManager.getPackageInfo(packageName, 0).versionCode
                    }
                } catch (e: Exception) { 0 }

                val showUpdateDialog = remember(appConfigState, dismissedUpdate) {
                    val config = appConfigState
                    val latest = config?.latestVersionCode ?: 0
                    latest > currentVersion && !dismissedUpdate
                }

                appConfigState?.let { config ->
                    if (showUpdateDialog) {
                        AlertDialog(
                            onDismissRequest = { 
                                if (!config.isForced) dismissedUpdate = true 
                            },
                            title = { Text("Update Available") },
                            text = { Text("A new version (${config.latestVersionName}) is available.\n\nInstalled: V$currentVersion\nLatest: V${config.latestVersionCode}") },
                            confirmButton = {
                                Button(onClick = {
                                    dismissedUpdate = true
                                    navController.navigate("update")
                                }) {
                                    Text("Update Now")
                                }
                            },
                            dismissButton = if (!config.isForced) {
                                {
                                    TextButton(onClick = { dismissedUpdate = true }) {
                                        Text("Later")
                                    }
                                }
                            } else null,
                            shape = RoundedCornerShape(16.dp),
                            containerColor = Color.White
                        )
                    }
                }

                NavHost(navController = navController, startDestination = "dashboard") {
                    composable("dashboard") {
                        val dashboardViewModel: DashboardViewModel = viewModel(
                            factory = DashboardViewModelFactory(repository)
                        )
                        OwnerDashboardScreen(
                            viewModel = dashboardViewModel,
                            onNavigateToMonthlySummary = { navController.navigate("monthly_summary") },
                            onUserClick = { userId -> navController.navigate("user_detail/$userId") }
                        )
                    }
                    composable("update") {
                        val updateUrl = appConfigState?.updateUrl ?: ""
                        val updateViewModel: com.mess.app.owner.viewmodel.UpdateViewModel = viewModel()
                        com.mess.app.owner.screens.UpdateScreen(
                            url = updateUrl,
                            viewModel = updateViewModel
                        )
                    }
                    composable("user_detail/{userId}") { backStackEntry ->
                        val userId = backStackEntry.arguments?.getString("userId") ?: ""
                        val userDetailViewModel: com.mess.app.owner.viewmodel.UserDetailViewModel = viewModel(
                            factory = object : androidx.lifecycle.ViewModelProvider.Factory {
                                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                                    return com.mess.app.owner.viewmodel.UserDetailViewModel(repository, userId) as T
                                }
                            }
                        )
                        com.mess.app.owner.screens.UserDetailScreen(
                            viewModel = userDetailViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("monthly_summary") {
                        val monthlySummaryViewModel: com.mess.app.owner.viewmodel.MonthlySummaryViewModel = viewModel(
                            factory = object : androidx.lifecycle.ViewModelProvider.Factory {
                                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                                    return com.mess.app.owner.viewmodel.MonthlySummaryViewModel(repository) as T
                                }
                            }
                        )
                        com.mess.app.owner.screens.MonthlySummaryScreen(
                            viewModel = monthlySummaryViewModel,
                            onBack = { navController.popBackStack() },
                            onNavigateToVerification = { navController.navigate("payment_verification") },
                            onNavigateToHistory = { navController.navigate("payment_history") }
                        )
                    }
                    composable("payment_verification") {
                        val verificationViewModel: com.mess.app.owner.viewmodel.VerificationViewModel = viewModel(
                            factory = object : androidx.lifecycle.ViewModelProvider.Factory {
                                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                                    return com.mess.app.owner.viewmodel.VerificationViewModel(repository) as T
                                }
                            }
                        )
                        com.mess.app.owner.screens.PaymentVerificationScreen(
                            viewModel = verificationViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("payment_history") {
                        val historyViewModel: com.mess.app.owner.viewmodel.PaymentHistoryViewModel = viewModel(
                            factory = object : androidx.lifecycle.ViewModelProvider.Factory {
                                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                                    return com.mess.app.owner.viewmodel.PaymentHistoryViewModel(repository) as T
                                }
                            }
                        )
                        com.mess.app.owner.screens.PaymentHistoryScreen(
                            viewModel = historyViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TimeSecurityScreen() {
    MessTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.White
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    modifier = Modifier.size(80.dp),
                    tint = Color(0xFF36F449)
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Incorrect Time Detected",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Your device time is set manually. For security, please go to Settings and enable 'Set time automatically'.",
                    textAlign = TextAlign.Center,
                    color = Color.Gray,
                    fontSize = 16.sp,
                    lineHeight = 24.sp
                )
                Spacer(modifier = Modifier.height(32.dp))
                Text(
                    text = "Restart the app after fixing.",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1E88E5)
                )
            }
        }
    }
}

class DashboardViewModelFactory(private val repository: OwnerRepository) : androidx.lifecycle.ViewModelProvider.Factory {
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
        return DashboardViewModel(repository) as T
    }
}
