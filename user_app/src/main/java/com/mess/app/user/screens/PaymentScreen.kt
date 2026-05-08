package com.mess.app.user.screens

import com.mess.app.user.utils.QRHelper
import kotlinx.coroutines.launch

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mess.app.user.ui.theme.PrimaryBlue
import com.mess.app.user.viewmodel.PaymentViewModel
import android.content.Intent
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.*
import android.widget.Toast

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentScreen(
    viewModel: PaymentViewModel,
    onBack: () -> Unit
) {
    val currentMonth by viewModel.currentMonth.collectAsState()
    val paymentInfo by viewModel.paymentInfo.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val context = LocalContext.current

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            viewModel.uploadProof(context, paymentInfo?.amount ?: 0, it.toString())
        }
    }

    var showScreenshotPrompt by remember { mutableStateOf(false) }

    val upiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val response = result.data?.getStringExtra("response")
        
        if (response != null) {
            // Strictly check for SUCCESS status in the response string
            if (response.contains("Status=SUCCESS", ignoreCase = true) || 
                response.contains("Status=Completed", ignoreCase = true)) {
                
                // If the app confirms success, we verify it
                viewModel.verifyUpiPayment()
            } else {
                // If it failed or was cancelled, we show a dialog asking for screenshot
                showScreenshotPrompt = true
            }
        } else {
            // No response likely means the user backed out early
            showScreenshotPrompt = true
        }
    }

    val displayFormatter = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    val monthDate = SimpleDateFormat("yyyy-MM", Locale.getDefault()).parse(currentMonth)
    val displayMonth = monthDate?.let { displayFormatter.format(it) } ?: currentMonth

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Make Payment", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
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
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MonthSelector(
                    displayMonth = displayMonth,
                    onPrevious = { viewModel.changeMonth(-1) },
                    onNext = { viewModel.changeMonth(1) }
                )

                Spacer(modifier = Modifier.height(24.dp))

                if (paymentInfo == null) {
                    NoBillView()
                } else {
                    PaymentInfoCard(paymentInfo!!)
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    if (paymentInfo?.status == "Pending" || paymentInfo?.status == "Rejected") {
                        UPISection(
                            amount = paymentInfo!!.amount,
                            onPayNow = { 
                                // Simplified raw UPI URI for P2P transfers
                                // Note: Using the integer amount directly and removing the transaction note
                                // to make it look like a standard "trusted" personal transfer.
                                val upiUri = Uri.parse("upi://pay?pa=8248345770@ybl&pn=YOGESH%20T&am=${paymentInfo!!.amount}&cu=INR")
                                
                                val intent = Intent(Intent.ACTION_VIEW, upiUri)
                                try {
                                    val chooser = Intent.createChooser(intent, "Select Payment App")
                                    upiLauncher.launch(chooser)
                                } catch (e: Exception) {
                                    Toast.makeText(context, "No UPI apps found", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onUploadScreenshot = { launcher.launch("image/*") }
                        )
                    } else if (paymentInfo?.status == "Paid" || paymentInfo?.status == "Awaiting Approval") {
                        SuccessSection()
                    }
                }
            }

            if (showScreenshotPrompt) {
                ScreenshotPromptDialog(
                    onDismiss = { showScreenshotPrompt = false },
                    onUploadClicked = { 
                        showScreenshotPrompt = false
                        launcher.launch("image/*")
                    }
                )
            }

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = PrimaryBlue)
                }
            }
        }
    }
}

@Composable
fun MonthSelector(displayMonth: String, onPrevious: () -> Unit, onNext: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onPrevious) { Icon(Icons.Default.ChevronLeft, "Prev") }
            Text(displayMonth, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            IconButton(onClick = onNext) { Icon(Icons.Default.ChevronRight, "Next") }
        }
    }
}

@Composable
fun NoBillView() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Default.Info, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(64.dp))
        Spacer(modifier = Modifier.height(16.dp))
        Text("No bills generated for this month yet.", color = Color.Gray)
    }
}

@Composable
fun PaymentInfoCard(payment: com.mess.app.user.model.MonthlyPayment) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Amount Due", color = Color.Gray, fontSize = 14.sp)
            Text("₹${payment.amount}", fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, color = PrimaryBlue)
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Surface(
                color = when(payment.status) {
                    "Paid" -> Color(0xFFE8F5E9)
                    "Rejected" -> Color(0xFFFFEBEE)
                    else -> Color(0xFFFFF3E0)
                },
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = payment.status,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    color = when(payment.status) {
                        "Paid" -> Color(0xFF4CAF50)
                        "Rejected" -> Color(0xFFF44336)
                        else -> Color(0xFFFF9800)
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun UPISection(amount: Int, onPayNow: () -> Unit, onUploadScreenshot: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val context = LocalContext.current
            Text(
                "Scan & Pay via Any App", 
                fontWeight = FontWeight.Bold, 
                fontSize = 20.sp,
                color = PrimaryBlue
            )
            Spacer(modifier = Modifier.height(16.dp))
            
            // Real Scannable QR Code using free API
            val upiUri = "upi://pay?pa=8248345770@ybl&pn=YOGESH%20T&am=$amount&cu=INR"
            val qrApiUrl = "https://api.qrserver.com/v1/create-qr-code/?size=500x500&data=${Uri.encode(upiUri)}"

            Card(
                modifier = Modifier
                    .size(200.dp)
                    .border(2.dp, Color(0xFFEEEEEE), RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp)
            ) {
                // Using Coil AsyncImage for real-time QR generation
                coil.compose.AsyncImage(
                    model = qrApiUrl,
                    contentDescription = "Payment QR Code",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Account Name: YOGESH T", fontSize = 14.sp, color = Color.Gray)
                Text("UPI ID: 8248345770@ybl", fontWeight = FontWeight.Bold, color = Color.DarkGray)
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Grouped Buttons
            val scope = rememberCoroutineScope()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { 
                        scope.launch {
                            QRHelper.saveQrToGallery(context, qrApiUrl)
                        }
                    },
                    modifier = Modifier.weight(1f).height(56.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save QR", fontSize = 14.sp)
                }
                
                Button(
                    onClick = onUploadScreenshot,
                    modifier = Modifier.weight(1f).height(56.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                ) {
                    Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send Proof", fontSize = 14.sp)
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                "1. Take screenshot of this QR\n2. Open any Payment App & Scan it\n3. After paying, click 'Send Proof' above",
                fontSize = 12.sp,
                color = Color.Gray,
                lineHeight = 18.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
fun SuccessSection() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Default.CheckCircle, 
            contentDescription = null, 
            tint = Color(0xFF4CAF50), 
            modifier = Modifier.size(80.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            "Payment Uploaded Successfully!", 
            fontWeight = FontWeight.Bold, 
            fontSize = 20.sp, 
            color = Color(0xFF4CAF50)
        )
    }
}

@Composable
fun ScreenshotPromptDialog(onDismiss: () -> Unit, onUploadClicked: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Payment Not Confirmed") },
        text = { Text("The payment session didn't return a success message. If you have already paid, please upload the screenshot for manual verification.") },
        confirmButton = {
            Button(onClick = onUploadClicked, colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)) {
                Text("Upload Screenshot")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(16.dp),
        containerColor = Color.White
    )
}
