package com.mess.app.owner.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mess.app.owner.viewmodel.MonthlySummaryViewModel
import java.text.SimpleDateFormat
import java.util.Locale

// Define Filter Type
enum class BillFilter { ALL, PAID, PENDING }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlySummaryScreen(
    viewModel: MonthlySummaryViewModel,
    onBack: () -> Unit,
    onNavigateToVerification: () -> Unit,
    onNavigateToHistory: () -> Unit
) {
    val userBills by viewModel.userBills.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val currentMonth by viewModel.currentMonth.collectAsState()
    val isBillingAllowed by viewModel.isBillingAllowed.collectAsState()
    
    var selectedFilter by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(BillFilter.ALL) }
    var userToDelete by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<com.mess.app.owner.model.MonthlyPayment?>(null) }
    var showGenerateConfirm by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    val filteredBills = when(selectedFilter) {
        BillFilter.ALL -> userBills
        BillFilter.PAID -> userBills.filter { it.status == "Paid" }
        BillFilter.PENDING -> userBills.filter { it.status != "Paid" }
    }

    val displayFormatter = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    val monthDate = SimpleDateFormat("yyyy-MM", Locale.getDefault()).parse(currentMonth)
    val displayMonth = monthDate?.let { displayFormatter.format(it) } ?: currentMonth

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Payment Dashboard", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.loadMonthlyUsage() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color(0xFF1E88E5))
                    }
                    IconButton(onClick = onNavigateToVerification) {
                        Icon(Icons.Default.Verified, contentDescription = "Verification", tint = Color(0xFF1E88E5))
                    }
                    IconButton(onClick = onNavigateToHistory) {
                        Icon(Icons.Default.History, contentDescription = "Full History", tint = Color(0xFF1E88E5))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.White,
                    titleContentColor = Color(0xFF1E88E5)
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(Color(0xFFF7F9FC))
        ) {
            SummaryMonthSelector(
                currentMonth = displayMonth,
                onPreviousMonth = { viewModel.changeMonth(-1) },
                onNextMonth = { viewModel.changeMonth(1) }
            )

            Box(modifier = Modifier.fillMaxSize()) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = Color(0xFF1E88E5)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            StatsDashboard(userBills)
                        }

                        item {
                            FilterRow(selectedFilter) { selectedFilter = it }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showGenerateConfirm = true },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    enabled = isBillingAllowed,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E88E5))
                                ) {
                                    Text("Notify Users", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }

                                OutlinedButton(
                                    onClick = onNavigateToVerification,
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF4CAF50)),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF4CAF50))
                                ) {
                                    Text("Verify Paid", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        
                        if (showGenerateConfirm) {
                            item {
                                AlertDialog(
                                    onDismissRequest = { showGenerateConfirm = false },
                                    title = { Text("Notify All Users?") },
                                    text = { Text("This will generate bills for $displayMonth and send push notifications to all members. Continue?") },
                                    confirmButton = {
                                        Button(onClick = {
                                            viewModel.generateBills()
                                            showGenerateConfirm = false
                                        }) { Text("Yes, Notify") }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showGenerateConfirm = false }) { Text("Cancel") }
                                    }
                                )
                            }
                        }

                        if (filteredBills.isEmpty()) {
                            item {
                                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                    Text("No users found", color = Color.Gray)
                                }
                            }
                        }

                        items(filteredBills) { bill ->
                            UserBillCard(
                                bill = bill,
                                onDelete = { userToDelete = bill }
                            )
                        }
                        
                        item { Spacer(modifier = Modifier.height(32.dp)) }
                    }
                }


                if (userToDelete != null) {
                    AlertDialog(
                        onDismissRequest = { userToDelete = null },
                        title = { Text("Delete User Data") },
                        text = { Text("Are you sure you want to delete ${userToDelete?.userName}'s account? This will clear all their bills, meals, and history FOREVER.") },
                        confirmButton = {
                            Button(
                                onClick = {
                                    viewModel.deleteUser(userToDelete!!.userId)
                                    userToDelete = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                            ) {
                                Text("Delete Forever", color = Color.White)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { userToDelete = null }) {
                                Text("Cancel")
                            }
                        },
                        containerColor = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun SummaryMonthSelector(
    currentMonth: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .padding(vertical = 12.dp, horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPreviousMonth) {
            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Month")
        }
        
        Text(
            text = currentMonth,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black
        )
        
        IconButton(onClick = onNextMonth) {
            Icon(Icons.Default.ChevronRight, contentDescription = "Next Month")
        }
    }
}

@Composable
fun StatsDashboard(bills: List<com.mess.app.owner.model.MonthlyPayment>) {
    val totalAmount = bills.sumOf { it.amount }
    val paidAmount = bills.filter { it.status == "Paid" }.sumOf { it.amount }
    val pendingAmount = totalAmount - paidAmount
    
    val totalUsers = bills.size
    val paidUsers = bills.count { it.status == "Paid" }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Top Main Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E88E5)),
            shape = RoundedCornerShape(20.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text("Monthly Expected Revenue", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                Text("₹$totalAmount", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                
                Spacer(modifier = Modifier.height(16.dp))
                
                LinearProgressIndicator(
                    progress = if (totalAmount > 0) paidAmount.toFloat() / totalAmount else 0f,
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.2f),
                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("$paidUsers of $totalUsers users paid", color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp)
                    Text("${if (totalAmount > 0) (paidAmount * 100 / totalAmount) else 0}% Collected", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        
        // Small Detail Cards
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DashboardMiniCard(
                title = "Collected",
                amount = paidAmount.toString(),
                color = Color(0xFF4CAF50),
                modifier = Modifier.weight(1f)
            )
            DashboardMiniCard(
                title = "Pending",
                amount = pendingAmount.toString(),
                color = Color(0xFFF44336),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun DashboardMiniCard(title: String, amount: String, color: Color, modifier: Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, color = Color.Gray, fontSize = 12.sp)
            Text("₹$amount", color = color, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterRow(selected: BillFilter, onSelected: (BillFilter) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = selected == BillFilter.ALL,
            onClick = { onSelected(BillFilter.ALL) },
            label = { Text("All") },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFE3F2FD), selectedLabelColor = Color(0xFF1E88E5))
        )
        FilterChip(
            selected = selected == BillFilter.PAID,
            onClick = { onSelected(BillFilter.PAID) },
            label = { Text("Paid") },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFE8F5E9), selectedLabelColor = Color(0xFF4CAF50))
        )
        FilterChip(
            selected = selected == BillFilter.PENDING,
            onClick = { onSelected(BillFilter.PENDING) },
            label = { Text("Pending") },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Color(0xFFFFEBEE), selectedLabelColor = Color(0xFFF44336))
        )
    }
}

@Composable
fun UserBillCard(
    bill: com.mess.app.owner.model.MonthlyPayment,
    onDelete: () -> Unit
) {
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
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF1F3F4),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(24.dp))
                }
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(bill.userName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                val (statusText, statusColor) = when(bill.status) {
                    "Paid" -> "Paid" to Color(0xFF4CAF50)
                    "Awaiting Approval" -> "Verifying" to Color(0xFFF57C00)
                    else -> "Pending" to Color(0xFFF44336)
                }
                Text(statusText, color = statusColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            
            Text("₹${bill.amount}", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = Color(0xFF1E88E5))
            
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.LightGray, modifier = Modifier.size(20.dp))
            }
        }
    }
}
