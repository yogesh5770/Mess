package com.mess.app.user.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mess.app.user.ui.theme.PrimaryBlue
import com.mess.app.user.viewmodel.UsageViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsageScreen(
    viewModel: UsageViewModel,
    onBack: () -> Unit
) {
    val usageRecords by viewModel.monthlyUsage.collectAsState()
    val totalCost by viewModel.totalCost.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

    val currentMonth by viewModel.currentMonth.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Monthly Usage", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.changeMonth(-1) }) {
                        Icon(imageVector = Icons.Default.ArrowBackIosNew, contentDescription = "Prev", tint = PrimaryBlue, size = 20)
                    }
                    IconButton(onClick = { viewModel.changeMonth(1) }) {
                        Icon(imageVector = Icons.Default.ArrowForwardIos, contentDescription = "Next", tint = PrimaryBlue, size = 20)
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
            Column(modifier = Modifier.fillMaxSize()) {
                UsageMonthHeader(currentMonth, totalCost)

                if (usageRecords.isEmpty() && !isLoading) {
                    EmptyUsageView()
                } else {
                    UsageTable(usageRecords)
                }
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
fun UsageMonthHeader(month: String, total: Int) {
    val displayMonth = try {
        val date = SimpleDateFormat("yyyy-MM", Locale.getDefault()).parse(month)
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(date!!)
    } catch (e: Exception) { month }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = PrimaryBlue),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(displayMonth, color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
                Text("Total Spend", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Text("₹$total", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
fun UsageTable(records: List<com.mess.app.user.model.MealRecord>) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            UsageTableHeader()
        }
        items(records) { record ->
            UsageRow(record)
        }
    }
}

@Composable
fun UsageTableHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("DATE", modifier = Modifier.weight(1.5f), fontWeight = FontWeight.Black, color = Color.Gray, fontSize = 11.sp)
        Text("BRK", modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = FontWeight.Black, color = Color.Gray, fontSize = 11.sp)
        Text("LUN", modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = FontWeight.Black, color = Color.Gray, fontSize = 11.sp)
        Text("DIN", modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = FontWeight.Black, color = Color.Gray, fontSize = 11.sp)
        Text("COST", modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End, fontWeight = FontWeight.Black, color = Color.Gray, fontSize = 11.sp)
    }
}

@Composable
fun UsageRow(record: com.mess.app.user.model.MealRecord) {
    val dateParts = record.date.split("-")
    val day = dateParts.last()
    
    // Parse to get day name (e.g. Mon, Tue)
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    val dateObj = sdf.parse(record.date)
    val dayName = dateObj?.let { SimpleDateFormat("EEE", Locale.getDefault()).format(it) } ?: ""

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1.5f)) {
                Text(day, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Color.Black)
                Text(dayName.uppercase(), fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color.Gray)
            }
            
            MealStatusIcon(record.breakfast, Modifier.weight(1f))
            MealStatusIcon(record.lunch, Modifier.weight(1f))
            MealStatusIcon(record.dinner, Modifier.weight(1f))
            
            Text("₹${record.cost}", modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = PrimaryBlue)
        }
    }
}

@Composable
fun MealStatusIcon(active: Boolean, modifier: Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (active) {
            Icon(Icons.Default.CheckCircle, contentDescription = "Yes", tint = Color(0xFF4CAF50), size = 18)
        } else {
            Icon(Icons.Default.Cancel, contentDescription = "No", tint = Color(0xFFFF5252).copy(alpha = 0.3f), size = 18)
        }
    }
}

@Composable
fun Icon(imageVector: androidx.compose.ui.graphics.vector.ImageVector, contentDescription: String, tint: Color, size: Int) {
    androidx.compose.material3.Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = tint,
        modifier = Modifier.size(size.dp)
    )
}

@Composable
fun EmptyUsageView() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("No meal records found for this month.", color = Color.Gray)
    }
}
