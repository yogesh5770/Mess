package com.mess.app.user.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mess.app.user.ui.theme.PrimaryBlue
import com.mess.app.user.ui.theme.SecondaryBlue
import com.mess.app.user.ui.theme.AccentOrange
import com.mess.app.user.viewmodel.HomeViewModel
import com.mess.app.user.model.MonthlyPayment

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToUsage: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    onNavigateToPayment: () -> Unit
) {
    val todayMeal by viewModel.todayMeal.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

    var showConfirmDialog by remember { mutableStateOf(false) }
    var pendingToggle by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // type and new state
    var showNonVegDialog by remember { mutableStateOf<Boolean?>(null) } // null = hide, true/false = pending 
    
    val pendingBill by viewModel.pendingBillAmount.collectAsState()
    val isLocked by viewModel.isCurrentMonthBilled.collectAsState()
    val hasBill by viewModel.hasAnyBill.collectAsState()
    val liveTotal by viewModel.liveUsageAmount.collectAsState()
    val activeBills by viewModel.activeBills.collectAsState()
    val isNonVegAvailable by viewModel.isNonVegAvailable.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Daily Mess", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onNavigateToNotifications) {
                        Icon(Icons.Default.Notifications, contentDescription = "Notifications")
                    }
                    IconButton(onClick = onNavigateToPayment) {
                        Icon(Icons.Default.Payments, contentDescription = "Payments")
                    }
                    IconButton(onClick = onNavigateToUsage) {
                        Icon(Icons.Default.History, contentDescription = "Usage History")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.White,
                    titleContentColor = PrimaryBlue
                )
            )
        }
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
                // 1. Show dynamic Bill Cards (Paid, Pending, Awaiting)
                items(activeBills) { bill ->
                    BillStatusCard(bill = bill, onPayClick = onNavigateToPayment)
                }

                // 2. Show Live Usage Card for strictly unbilled food
                if (!isLocked && !hasBill) {
                    item {
                        LiveUsageCard(amount = liveTotal)
                    }
                }

                item {
                    DateHeader()
                    if (isLocked) {
                        Text(
                            text = "A bill for this month is already being processed. Attendance is locked.",
                            color = Color.Red,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else if (hasBill) {
                        Text(
                            text = "Bill generated. Attendance will lock once payment is initiated.",
                            color = AccentOrange,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }

                item {
                    MealSelectionCard(
                        title = "Breakfast",
                        isChecked = todayMeal.breakfast,
                        enabled = !isLocked,
                        onCheckedChange = { 
                            if (!isLocked) {
                                pendingToggle = "breakfast" to it
                                showConfirmDialog = true 
                            }
                        },
                        extraContent = {
                            if (todayMeal.breakfast) {
                                ExtrasToggle(
                                    checked = todayMeal.breakfastExtras,
                                    onCheckedChange = { viewModel.toggleExtras("breakfast", it) }
                                )
                            }
                            GuestCounter(
                                label = "Add Friend (+₹40)",
                                count = todayMeal.breakfastGuests,
                                onDelta = { viewModel.updateGuests("breakfast", it) }
                            )
                            if (todayMeal.breakfastGuests > 0) {
                                GuestCounter(
                                    label = " Friend Extras (+₹15)",
                                    count = todayMeal.breakfastGuestExtras,
                                    onDelta = { viewModel.updateGuestExtras("breakfast", it) }
                                )
                            }
                        }
                    )
                }

                item {
                    MealSelectionCard(
                        title = "Lunch",
                        isChecked = todayMeal.lunch,
                        enabled = !isLocked,
                        onCheckedChange = { 
                            if (!isLocked) {
                                pendingToggle = "lunch" to it
                                showConfirmDialog = true 
                            }
                        },
                        extraContent = {
                            Column {
                                if (todayMeal.lunch) {
                                    ExtrasToggle(
                                        checked = todayMeal.lunchExtras,
                                        onCheckedChange = { viewModel.toggleExtras("lunch", it) }
                                    )
                                }
                                if (isNonVegAvailable && todayMeal.lunch) {
                                    HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Add Non-Veg Menu (+₹60)", color = PrimaryBlue, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        Checkbox(
                                            checked = todayMeal.nonVeg,
                                            onCheckedChange = { checked ->
                                                if (!isLocked) {
                                                    showNonVegDialog = checked
                                                }
                                            },
                                            colors = CheckboxDefaults.colors(checkedColor = PrimaryBlue)
                                        )
                                    }
                                }
                                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
                                GuestCounter(
                                    label = "Add Friend - Veg (+₹70)",
                                    count = todayMeal.lunchGuestsVeg,
                                    onDelta = { viewModel.updateGuests("lunch", it, false) }
                                )
                                if (isNonVegAvailable) {
                                    GuestCounter(
                                        label = "Add Friend - Non-Veg (+₹130)",
                                        count = todayMeal.lunchGuestsNonVeg,
                                        onDelta = { viewModel.updateGuests("lunch", it, true) }
                                    )
                                }
                                if (todayMeal.lunchGuestsVeg > 0 || todayMeal.lunchGuestsNonVeg > 0) {
                                    GuestCounter(
                                        label = " Friend Extras (+₹15)",
                                        count = todayMeal.lunchGuestExtras,
                                        onDelta = { viewModel.updateGuestExtras("lunch", it) }
                                    )
                                }
                            }
                        }
                    )
                }

                item {
                    MealSelectionCard(
                        title = "Dinner",
                        isChecked = todayMeal.dinner,
                        enabled = !isLocked,
                        onCheckedChange = { 
                            if (!isLocked) {
                                pendingToggle = "dinner" to it
                                showConfirmDialog = true 
                            }
                        },
                        extraContent = {
                            if (todayMeal.dinner) {
                                ExtrasToggle(
                                    checked = todayMeal.dinnerExtras,
                                    onCheckedChange = { viewModel.toggleExtras("dinner", it) }
                                )
                            }
                            GuestCounter(
                                label = "Add Friend (+₹50)",
                                count = todayMeal.dinnerGuests,
                                onDelta = { viewModel.updateGuests("dinner", it) }
                            )
                            if (todayMeal.dinnerGuests > 0) {
                                GuestCounter(
                                    label = " Friend Extras (+₹15)",
                                    count = todayMeal.dinnerGuestExtras,
                                    onDelta = { viewModel.updateGuestExtras("dinner", it) }
                                )
                            }
                        }
                    )
                }

                item {
                    CostSummaryCard(totalCost = todayMeal.cost)
                }
            }

            if (showConfirmDialog && pendingToggle != null) {
                val (type, state) = pendingToggle!!
                AlertDialog(
                    onDismissRequest = { showConfirmDialog = false },
                    title = { Text("Confirm Meal") },
                    text = { 
                        Text("Are you sure you want to mark ${type.replaceFirstChar { it.uppercase() }} as ${if (state) "Present" else "Absent"}?") 
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.toggleMeal(type, state)
                                showConfirmDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                        ) {
                            Text("Yes, Confirm")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showConfirmDialog = false }) {
                            Text("No, Cancel")
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = Color.White
                )
            }

            if (showNonVegDialog != null) {
                val adding = showNonVegDialog!!
                AlertDialog(
                    onDismissRequest = { showNonVegDialog = null },
                    title = { Text(if (adding) "Add Non-Veg?" else "Remove Non-Veg?") },
                    text = { 
                        if (adding) {
                            Text("Are you sure you want to add Non-Veg to your lunch for today? Your total lunch cost will be ₹130 (₹70 Base + ₹60 Non-Veg).")
                        } else {
                            Text("Are you sure you want to revert to regular Veg lunch? Your cost will be back to ₹70.")
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                viewModel.toggleMeal("lunch", true, adding)
                                showNonVegDialog = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                        ) {
                            Text("Confirm")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showNonVegDialog = null }) {
                            Text("Cancel")
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = Color.White
                )
            }

            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = PrimaryBlue
                )
            }
        }
    }
}

@Composable
fun ExtrasToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("Add Extras (+₹15)", color = Color(0xFFFF9800), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(checkedColor = Color(0xFFFF9800))
        )
    }
}

@Composable
fun GuestCounter(
    label: String,
    count: Int,
    onDelta: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 14.sp, color = Color.Gray)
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
            Text("$count", modifier = Modifier.padding(horizontal = 12.dp), fontWeight = FontWeight.Bold)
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
fun DateHeader() {
    val calendar = java.util.Calendar.getInstance()
    val dateFormat = java.text.SimpleDateFormat("EEEE, MMMM dd", java.util.Locale.getDefault())
    val dateString = dateFormat.format(calendar.time)

    Column(modifier = Modifier.padding(bottom = 8.dp)) {
        Text(
            text = "TODAY'S MENU",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Gray,
            letterSpacing = 1.2.sp
        )
        Text(
            text = dateString,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.Black
        )
    }
}

@Composable
fun MealSelectionCard(
    title: String,
    isChecked: Boolean,
    enabled: Boolean = true,
    extraContent: @Composable () -> Unit = {},
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            if (isChecked) PrimaryBlue.copy(alpha = 0.1f) else Color(0xFFF0F2F5),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title.take(1),
                        color = if (isChecked) PrimaryBlue else Color.Gray,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }

                Switch(
                    checked = isChecked,
                    onCheckedChange = onCheckedChange,
                    enabled = enabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = PrimaryBlue,
                        uncheckedThumbColor = Color.LightGray,
                        uncheckedTrackColor = Color(0xFFE0E0E0),
                        disabledCheckedTrackColor = PrimaryBlue.copy(alpha = 0.5f),
                        disabledUncheckedTrackColor = Color(0xFFE0E0E0).copy(alpha = 0.5f)
                    )
                )
            }
            extraContent()
        }
    }
}

@Composable
fun CostSummaryCard(totalCost: Int) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = PrimaryBlue),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Today's Total",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 14.sp
                )
                Text(
                    text = "₹$totalCost",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            
            Surface(
                color = Color.White.copy(alpha = 0.2f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "SAVED",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayNowBanner(amount: Int, onPayClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        onClick = onPayClick
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "New Bill Generated!",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE65100),
                    fontSize = 16.sp
                )
                Text(
                    "You have a pending payment of ₹$amount",
                    color = Color(0xFF944517),
                    fontSize = 14.sp
                )
            }
            
            Button(
                onClick = onPayClick,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE65100)),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text("Pay Now", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun LiveUsageCard(amount: Int) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = PrimaryBlue.copy(alpha = 0.1f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Payments, contentDescription = null, tint = PrimaryBlue)
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text("This Month's Spending", color = Color.Gray, fontSize = 12.sp)
                Text("₹$amount", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = PrimaryBlue)
            }
        }
    }
}
@Composable
fun BillStatusCard(
    bill: com.mess.app.user.model.MonthlyPayment,
    onPayClick: () -> Unit
) {
    val displayMonth = bill.month // Should be e.g. "2026-03"
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Bill for $displayMonth",
                    color = Color.Gray,
                    fontSize = 12.sp
                )
                Text(
                    text = "₹${bill.amount}",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.Black
                )
            }
            
            val (statusText, statusColor, containerColor) = when (bill.status) {
                "Paid" -> Triple("PAID", Color(0xFF4CAF50), Color(0xFFE8F5E9))
                "Awaiting Approval" -> Triple("VERIFYING", Color(0xFFF57C00), Color(0xFFFFF3E0))
                "Rejected" -> Triple("RE-UPLOAD", Color.Red, Color(0xFFFFEBEE))
                else -> Triple("PENDING", PrimaryBlue, Color(0xFFE3F2FD))
            }

            if (bill.status == "Pending" || bill.status == "Rejected") {
                Button(
                    onClick = onPayClick,
                    colors = ButtonDefaults.buttonColors(containerColor = statusColor),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(statusText, fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
            } else {
                Surface(
                    color = containerColor,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = statusText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        color = statusColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
    }
}
