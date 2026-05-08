package com.mess.app.owner.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mess.app.owner.viewmodel.VerificationViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentVerificationScreen(
    viewModel: VerificationViewModel,
    onBack: () -> Unit
) {
    val pendingPayments by viewModel.pendingPayments.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val currentMonth by viewModel.currentMonth.collectAsState()

    val displayFormatter = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    val monthDate = SimpleDateFormat("yyyy-MM", Locale.getDefault()).parse(currentMonth)
    val displayMonth = monthDate?.let { displayFormatter.format(it) } ?: currentMonth

    var selectedProofUrl by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Verify Payments", fontWeight = FontWeight.Bold) },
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
                } else if (pendingPayments.isEmpty()) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(64.dp))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No pending bills for $displayMonth.", 
                            color = Color.Gray,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 32.dp)
                        )
                        Text(
                            text = "Bills must be generated from the 'Monthly Summary' screen first.",
                            fontSize = 12.sp,
                            color = Color.Gray.copy(alpha = 0.7f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(pendingPayments) { payment ->
                            VerificationCard(
                                payment = payment,
                                onApprove = { viewModel.verifyPayment(payment.userId, true) },
                                onReject = { viewModel.verifyPayment(payment.userId, false) },
                                onViewProof = { selectedProofUrl = it }
                            )
                        }
                    }
                }
            }
        }

        if (selectedProofUrl != null) {
            ProofViewerDialog(
                url = selectedProofUrl!!,
                onDismiss = { selectedProofUrl = null }
            )
        }
    }
}

@Composable
fun VerificationCard(
    payment: com.mess.app.owner.model.MonthlyPayment,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onViewProof: (String) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(payment.userName, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Amount: ₹${payment.amount}", color = Color(0xFF1E88E5), fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = when(payment.status) {
                                    "Paid" -> Color(0xFFE8F5E9)
                                    "Rejected" -> Color(0xFFFFEBEE)
                                    "Awaiting Approval" -> Color(0xFFFFF3E0)
                                    else -> Color(0xFFF5F5F5)
                                }
                            ) {
                                Text(
                                    payment.status, 
                                    fontSize = 10.sp, 
                                    color = when(payment.status) {
                                        "Paid" -> Color(0xFF4CAF50)
                                        "Rejected" -> Color(0xFFD32F2F)
                                        "Awaiting Approval" -> Color(0xFFE65100)
                                        else -> Color.Gray
                                    },
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    
                    if (payment.proofUrl.isNotEmpty()) {
                        Button(
                            onClick = { onViewProof(payment.proofUrl) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE3F2FD), contentColor = Color(0xFF1E88E5)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("View Proof", fontSize = 12.sp)
                        }
                    } else {
                        Text(
                            "No proof yet", 
                            fontSize = 12.sp, 
                            color = Color.Gray,
                            modifier = Modifier.background(Color(0xFFF7F9FC), RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier.weight(1f),
                        enabled = payment.status != "Paid",
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Red),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.Red.copy(alpha = 0.5f))
                    ) {
                        Text("Reject")
                    }
                    
                    Button(
                        onClick = onApprove,
                        modifier = Modifier.weight(1f),
                        enabled = payment.status != "Paid",
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                    ) {
                        Text("Approve")
                    }
                }
            }
            
            // Success Overlay
            if (payment.status == "Paid") {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color(0xFF4CAF50).copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF4CAF50), modifier = Modifier.size(48.dp))
                }
            }

            // Reject Overlay
            if (payment.status == "Rejected") {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color(0xFFF44336).copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Cancel, contentDescription = null, tint = Color(0xFFF44336), modifier = Modifier.size(48.dp))
                }
            }
        }
    }
}

@Composable
fun ProofViewerDialog(url: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
        title = { Text("Payment Proof") },
        text = {
            Box(modifier = Modifier.fillMaxWidth().height(400.dp)) {
                // Coil will handle the image loading
                AsyncImage(
                    model = url,
                    contentDescription = "Payment Screenshot",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            }
        },
        shape = RoundedCornerShape(16.dp),
        containerColor = Color.White
    )
}
