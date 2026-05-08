package com.mess.app.owner.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.QrCode2
import coil.compose.AsyncImage
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mess.app.owner.viewmodel.DashboardViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerDashboardScreen(
    viewModel: DashboardViewModel,
    onNavigateToMonthlySummary: () -> Unit,
    onUserClick: (String) -> Unit
) {
    val summary by viewModel.dailySummary.collectAsState()
    val usersToday by viewModel.userMeals.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

    var showDialog by remember { mutableStateOf(false) }
    var selectedUserForEdit by remember { mutableStateOf<Pair<com.mess.app.owner.model.UserMealRecord, String>?>(null) } // Record and MealType
    val userAppUrl by viewModel.userAppDownloadUrl.collectAsState()
    var showQrDialog by remember { mutableStateOf(false) }
    
    val isNonVegAvailable by viewModel.isNonVegAvailable.collectAsState()
    var showNonVegConfirmDialog by remember { mutableStateOf<Boolean?>(null) } // null = hide, true/false = pending state

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Owner Dashboard", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { showQrDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.QrCode2,
                            contentDescription = "User App QR",
                            tint = Color(0xFF1E88E5),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    IconButton(onClick = onNavigateToMonthlySummary) {
                        Icon(
                            imageVector = Icons.Default.List,
                            contentDescription = "History",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.White,
                    titleContentColor = Color(0xFF1E88E5)
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(Color(0xFFF7F9FC))
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    DailyStatsOverview(summary)
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Today's Users (${usersToday.size})",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black.copy(alpha = 0.7f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Non-Veg Available", fontSize = 14.sp)
                            Checkbox(
                                checked = isNonVegAvailable,
                                onCheckedChange = { showNonVegConfirmDialog = it },
                                colors = CheckboxDefaults.colors(checkedColor = Color(0xFF1E88E5))
                            )
                        }
                    }
                }

                if (usersToday.isEmpty() && !isLoading) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(100.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No users ate today yet.", color = Color.Gray)
                        }
                    }
                } else {
                    items(usersToday) { userRecord ->
                        UserMealCard(
                            userRecord = userRecord,
                            onToggle = { mealType, _ ->
                                selectedUserForEdit = Pair(userRecord, mealType)
                                showDialog = true
                            },
                            onGuestDelta = { mealType, delta, isNonVeg ->
                                viewModel.updateGuestCount(userRecord.userId, mealType, delta, isNonVeg)
                            },
                            onGuestExtraDelta = { mealType, delta ->
                                viewModel.updateGuestExtras(userRecord.userId, mealType, delta)
                            },
                            onExtraToggle = { mealType, state ->
                                viewModel.toggleExtras(userRecord.userId, mealType, state)
                            },
                            onClick = { onUserClick(userRecord.userId) },
                            isNonVegAvailable = isNonVegAvailable
                        )
                    }
                }
                
            }

            if (showDialog && selectedUserForEdit != null) {
                val (userRecord, mealType) = selectedUserForEdit!!
                val currentState = when(mealType) {
                    "breakfast" -> userRecord.record.breakfast
                    "lunch" -> userRecord.record.lunch
                    "dinner" -> userRecord.record.dinner
                    else -> false
                }
                
                AlertDialog(
                    onDismissRequest = { showDialog = false },
                    title = { Text("Update Meal Status") },
                    text = { 
                        Text("Do you want to mark ${userRecord.userName} as ${if (!currentState) "Present" else "Absent"} for ${mealType.replaceFirstChar { it.uppercase() }}?") 
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.toggleMeal(userRecord.userId, userRecord.userName, mealType, !currentState)
                                showDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E88E5))
                        ) {
                            Text("Confirm")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDialog = false }) {
                            Text("Cancel")
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = Color.White
                )
            }

            if (showNonVegConfirmDialog != null) {
                val pendingState = showNonVegConfirmDialog!!
                AlertDialog(
                    onDismissRequest = { showNonVegConfirmDialog = null },
                    title = { Text(if (pendingState) "Enable Non-Veg?" else "Disable Non-Veg?") },
                    text = { Text(if (pendingState) "Are you sure you want to make Non-Veg available for Lunch today? Users will be able to select it." else "Are you sure you want to disable Non-Veg for today?") },
                    confirmButton = {
                        Button(onClick = {
                            viewModel.toggleNonVegAvailable(pendingState)
                            showNonVegConfirmDialog = null
                        }) { Text("Yes") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showNonVegConfirmDialog = null }) { Text("Cancel") }
                    }
                )
            }

            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Color(0xFF1E88E5)
                )
            }

            if (showQrDialog) {
                AlertDialog(
                    onDismissRequest = { showQrDialog = false },
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Text("Download User App", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            Text("Ask members to scan this QR", fontSize = 14.sp, color = Color.Gray)
                        }
                    },
                    text = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (userAppUrl != null) {
                                val encodedUrl = java.net.URLEncoder.encode(userAppUrl, "UTF-8")
                                AsyncImage(
                                    model = "https://api.qrserver.com/v1/create-qr-code/?size=500x500&data=$encodedUrl",
                                    contentDescription = "User App QR Code",
                                    modifier = Modifier.size(220.dp)
                                )
                            } else {
                                Text("Please update User App Download URL in Firebase first.", color = Color.Red, fontSize = 12.sp)
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = { showQrDialog = false },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E88E5))
                        ) {
                            Text("Close")
                        }
                    },
                    shape = RoundedCornerShape(24.dp),
                    containerColor = Color.White
                )
            }
        }
    }
}

@Composable
fun DailyStatsOverview(summary: com.mess.app.owner.model.DailySummary) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E88E5)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text("TOTAL REVENUE TODAY", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("₹${summary.totalCost}", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
            
            Spacer(modifier = Modifier.height(24.dp))
            
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SummaryStat(label = "Breakfast", count = summary.breakfastCount)
                SummaryStat(label = "Lunch", count = summary.lunchCount)
                SummaryStat(label = "Dinner", count = summary.dinnerCount)
            }
        }
    }
}

@Composable
fun SummaryStat(label: String, count: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(count.toString(), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
    }
}

@Composable
fun UserMealCard(
    userRecord: com.mess.app.owner.model.UserMealRecord,
    onToggle: (String, Boolean) -> Unit,
    onGuestDelta: (String, Int, Boolean) -> Unit,
    onGuestExtraDelta: (String, Int) -> Unit,
    onExtraToggle: (String, Boolean) -> Unit,
    onClick: () -> Unit,
    isNonVegAvailable: Boolean
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.clickable { expanded = !expanded }) {
            Row(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(userRecord.userName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Total Today: ₹${userRecord.record.cost}", color = Color(0xFF1E88E5), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge("B", userRecord.record.breakfast) { onToggle("breakfast", !userRecord.record.breakfast) }
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusBadge("L", userRecord.record.lunch) { onToggle("lunch", !userRecord.record.lunch) }
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusBadge("D", userRecord.record.dinner) { onToggle("dinner", !userRecord.record.dinner) }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    HorizontalDivider(color = Color.LightGray.copy(alpha = 0.3f))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("EXTRAS & GUESTS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                    
                    // Edit extras status
                    Text("USER PERSONAL EXTRAS (+₹15 each)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserExtraToggle("Breakfast", userRecord.record.breakfastExtras && userRecord.record.breakfast) { onExtraToggle("breakfast", it) }
                        UserExtraToggle("Lunch", userRecord.record.lunchExtras && userRecord.record.lunch) { onExtraToggle("lunch", it) }
                        UserExtraToggle("Dinner", userRecord.record.dinnerExtras && userRecord.record.dinner) { onExtraToggle("dinner", it) }
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    GuestCounterOwner(
                        label = "Breakfast Guests",
                        count = userRecord.record.breakfastGuests,
                        onDelta = { onGuestDelta("breakfast", it, false) }
                    )
                    if (userRecord.record.breakfastGuests > 0) {
                        GuestCounterOwner(
                            label = "Breakfast Friend Extras (+15)",
                            count = userRecord.record.breakfastGuestExtras,
                            onDelta = { onGuestExtraDelta("breakfast", it) }
                        )
                    }
                    
                    GuestCounterOwner(
                        label = "Lunch - Veg Guests",
                        count = userRecord.record.lunchGuestsVeg,
                        onDelta = { onGuestDelta("lunch", it, false) }
                    )

                    if (isNonVegAvailable) {
                        GuestCounterOwner(
                            label = "Lunch - Non-Veg Guests",
                            count = userRecord.record.lunchGuestsNonVeg,
                            onDelta = { onGuestDelta("lunch", it, true) }
                        )
                    }
                    
                    if (userRecord.record.lunchGuestsVeg > 0 || userRecord.record.lunchGuestsNonVeg > 0) {
                        GuestCounterOwner(
                            label = "Lunch Friend Extras (+15)",
                            count = userRecord.record.lunchGuestExtras,
                            onDelta = { onGuestExtraDelta("lunch", it) }
                        )
                    }

                    GuestCounterOwner(
                        label = "Dinner Guests",
                        count = userRecord.record.dinnerGuests,
                        onDelta = { onGuestDelta("dinner", it, false) }
                    )
                    if (userRecord.record.dinnerGuests > 0) {
                        GuestCounterOwner(
                            label = "Dinner Friend Extras (+15)",
                            count = userRecord.record.dinnerGuestExtras,
                            onDelta = { onGuestExtraDelta("dinner", it) }
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onClick,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF7F9FC), contentColor = Color(0xFF1E88E5)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("View Profile & History", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun GuestCounterOwner(
    label: String,
    count: Int,
    onDelta: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 13.sp, color = Color.DarkGray)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                onClick = { onDelta(-1) },
                modifier = Modifier.size(32.dp),
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFFFEBEE)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("−", color = Color.Red, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
            Text("$count", modifier = Modifier.padding(horizontal = 12.dp), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Surface(
                onClick = { onDelta(1) },
                modifier = Modifier.size(32.dp),
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFE8F5E9)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("+", color = Color(0xFF4CAF50), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
        }
    }
}

@Composable
fun StatusBadge(label: String, isActive: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = if (isActive) Color(0xFFE8F5E9) else Color(0xFFFFEBEE),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            color = if (isActive) Color(0xFF4CAF50) else Color(0xFFF44336),
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}



@Composable
fun UserExtraToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(checkedColor = Color(0xFFFF9800))
        )
        Text(label, fontSize = 12.sp, color = Color.DarkGray)
    }
}
