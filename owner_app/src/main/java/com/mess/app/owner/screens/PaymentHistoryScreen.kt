package com.mess.app.owner.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mess.app.owner.model.MonthlyPayment
import com.mess.app.owner.viewmodel.PaymentHistoryViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentHistoryScreen(
    viewModel: PaymentHistoryViewModel,
    onBack: () -> Unit
) {
    val history by viewModel.history.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Payment Ledger", fontWeight = FontWeight.Bold) },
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
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = Color(0xFF1E88E5))
            } else if (history.isEmpty()) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.History, 
                        contentDescription = null, 
                        modifier = Modifier.size(64.dp), 
                        tint = Color.LightGray
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("No payment history found.", color = Color.Gray)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    history.forEach { (month, payments) ->
                        item {
                            MonthHeader(month)
                        }
                        items(payments) { payment ->
                            HistoryPaymentCard(payment)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MonthHeader(month: String) {
    val displayMonth = try {
        val date = SimpleDateFormat("yyyy-MM", Locale.getDefault()).parse(month)
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(date!!)
    } catch (e: Exception) { month }

    Text(
        text = displayMonth,
        fontSize = 18.sp,
        fontWeight = FontWeight.ExtraBold,
        color = Color(0xFF1E88E5),
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
fun HistoryPaymentCard(payment: MonthlyPayment) {
    val dateDisplay = if (payment.approvedAt > 0) {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(payment.approvedAt))
    } else ""

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFE8F5E9),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Payments, contentDescription = null, tint = Color(0xFF4CAF50), modifier = Modifier.size(20.dp))
                }
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(payment.userName, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                if (dateDisplay.isNotEmpty()) {
                    Text("Paid on $dateDisplay", color = Color.Gray, fontSize = 11.sp)
                }
            }
            
            Column(horizontalAlignment = Alignment.End) {
                Text("₹${payment.amount}", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Color(0xFF4CAF50))
                Text("RECEIVED", color = Color(0xFF4CAF50), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
