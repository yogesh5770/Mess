package com.mess.app.owner.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mess.app.owner.viewmodel.UserDetailViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserDetailScreen(
    viewModel: UserDetailViewModel,
    onBack: () -> Unit
) {
    val user by viewModel.user.collectAsState()
    val history by viewModel.mealHistory.collectAsState()
    val currentMonth by viewModel.currentMonth.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val context = LocalContext.current
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(user?.name ?: "User Details", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.White,
                    titleContentColor = Color(0xFF1E88E5)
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
                // User Info Card
                item {
                    UserInfoCard(
                        name = user?.name ?: "Loading...",
                        phone = user?.phone ?: "",
                        onCall = {
                            user?.phone?.let {
                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$it"))
                                context.startActivity(intent)
                            }
                        }
                    )
                }

                // Month Selector
                item {
                    DetailMonthSelector(
                        currentMonth = currentMonth,
                        onPrevious = { viewModel.changeMonth(-1) },
                        onNext = { viewModel.changeMonth(1) }
                    )
                }

                // Payment Status Card
                item {
                    val bill by viewModel.monthlyBill.collectAsState()
                    PaymentStatusCard(bill)
                }

                // History Table Header
                item {
                    HistoryHeader()
                }

                // History List
                if (history.isEmpty() && !isLoading) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            Text("No records for this month", color = Color.Gray)
                        }
                    }
                } else {
                    items(history) { record ->
                        val isToday = record.date == today
                        HistoryRow(
                            record = record,
                            isToday = isToday,
                            onToggle = { type, state ->
                                viewModel.toggleMeal(type, state)
                            }
                        )
                    }
                }
            }

            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Color(0xFF1E88E5)
                )
            }
        }
    }
}

@Composable
fun PaymentStatusCard(bill: com.mess.app.owner.model.MonthlyPayment?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Payment Status", color = Color.Gray, fontSize = 12.sp)
                    Text(
                        if (bill == null) "Bill Not Generated" else "Amount: ₹${bill.amount}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color(0xFF1E88E5)
                    )
                }
                
                if (bill != null) {
                    Surface(
                        color = when(bill.status) {
                            "Paid" -> Color(0xFFE8F5E9)
                            "Rejected" -> Color(0xFFFFEBEE)
                            else -> Color(0xFFFFF3E0)
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            bill.status,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            color = when(bill.status) {
                                "Paid" -> Color(0xFF4CAF50)
                                "Rejected" -> Color(0xFFF44336)
                                else -> Color(0xFFFF9800)
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
            
            if (bill?.status == "Paid" && bill.approvedAt > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                val date = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(bill.approvedAt))
                Text("Approved on: $date", fontSize = 11.sp, color = Color.Gray)
            }
        }
    }
}

@Composable
fun UserInfoCard(name: String, phone: String, onCall: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(60.dp),
                shape = CircleShape,
                color = Color(0xFF1E88E5).copy(alpha = 0.1f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = Color(0xFF1E88E5)
                    )
                }
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(phone, color = Color.Gray, fontSize = 14.sp)
            }

            IconButton(
                onClick = onCall,
                modifier = Modifier
                    .size(48.dp)
                    .background(Color(0xFF4CAF50), CircleShape)
            ) {
                Icon(Icons.Default.Call, contentDescription = "Call", tint = Color.White)
            }
        }
    }
}

@Composable
fun DetailMonthSelector(currentMonth: String, onPrevious: () -> Unit, onNext: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onPrevious) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "Prev")
            }
            Text(
                dateFormat(currentMonth),
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            IconButton(onClick = onNext) {
                Icon(Icons.Default.ChevronRight, contentDescription = "Next")
            }
        }
    }
}

@Composable
fun HistoryHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("Date", modifier = Modifier.weight(1.5f), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.Gray)
        Text("B", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.Gray)
        Text("L", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.Gray)
        Text("D", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.Gray)
        Text("Cost", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.Gray)
    }
}

@Composable
fun HistoryRow(
    record: com.mess.app.owner.model.MealRecord,
    isToday: Boolean,
    onToggle: (String, Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = if (isToday) Color(0xFFE3F2FD) else Color.White)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatDay(record.date),
                modifier = Modifier.weight(1.5f),
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            
            Box(Modifier.weight(1f)) {
                MealToggle(isActive = record.breakfast, enabled = isToday) { onToggle("breakfast", it) }
            }
            Box(Modifier.weight(1f)) {
                MealToggle(isActive = record.lunch, enabled = isToday) { onToggle("lunch", it) }
            }
            Box(Modifier.weight(1f)) {
                MealToggle(isActive = record.dinner, enabled = isToday) { onToggle("dinner", it) }
            }
            
            Text(
                text = "₹${record.cost}",
                modifier = Modifier.weight(1f),
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = if (record.cost > 0) Color(0xFF1E88E5) else Color.Gray
            )
        }
    }
}

@Composable
fun MealToggle(isActive: Boolean, enabled: Boolean, onToggle: (Boolean) -> Unit) {
    if (enabled) {
        Checkbox(
            checked = isActive,
            onCheckedChange = onToggle,
            colors = CheckboxDefaults.colors(checkedColor = Color(0xFF4CAF50))
        )
    } else {
        Icon(
            if (isActive) Icons.Default.CheckCircle else Icons.Default.Cancel,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = if (isActive) Color(0xFF4CAF50) else Color(0xFFFF5252).copy(alpha = 0.3f)
        )
    }
}

private fun dateFormat(monthStr: String): String {
    return try {
        val parser = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val formatter = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        formatter.format(parser.parse(monthStr)!!)
    } catch (e: Exception) {
        monthStr
    }
}

private fun formatDay(dateStr: String): String {
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val formatter = SimpleDateFormat("dd MMM, EEE", Locale.getDefault())
        formatter.format(parser.parse(dateStr)!!)
    } catch (e: Exception) {
        dateStr
    }
}
