package com.example.documed.ui.screens.profile

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.documed.domain.model.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionPlansScreen(
    viewModel: SubscriptionViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    val userProfile by viewModel.currentUserProfile.collectAsState()
    val config by viewModel.subscriptionConfig.collectAsState()
    val paymentRequests by viewModel.paymentRequests.collectAsState()
    val activeTier by viewModel.activeTier.collectAsState()
    val daysRemaining by viewModel.daysRemaining.collectAsState()
    val isUploading by viewModel.isUploading.collectAsState()
    val uploadMessage by viewModel.uploadMessage.collectAsState()
    val uploadError by viewModel.uploadError.collectAsState()

    var selectedCycle by remember { mutableStateOf("MONTHLY") } // "MONTHLY" | "ANNUAL"
    var selectedPlanForCheckout by remember { mutableStateOf<SubscriptionPlan?>(null) }

    LaunchedEffect(uploadMessage) {
        uploadMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            selectedPlanForCheckout = null
            viewModel.clearMessages()
        }
    }

    LaunchedEffect(uploadError) {
        uploadError?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.clearMessages()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Planes & Suscripción",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. Banner de Estado Actual
            CurrentSubscriptionCard(
                activeTier = activeTier,
                daysRemaining = daysRemaining,
                expiresAt = userProfile?.subscriptionExpiresAt ?: 0L
            )

            // 2. Selector de Ciclo de Facturación
            BillingCycleSelector(
                selectedCycle = selectedCycle,
                onCycleSelected = { selectedCycle = it }
            )

            // 3. Grilla / Lista de Planes
            Text(
                text = "Planes Disponibles",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            config.plans.forEach { plan ->
                PlanCard(
                    plan = plan,
                    billingCycle = selectedCycle,
                    isActivePlan = activeTier.equals(plan.id, ignoreCase = true),
                    onSelect = { selectedPlanForCheckout = plan }
                )
            }

            // 4. Historial de Solicitudes de Pago
            if (paymentRequests.isNotEmpty()) {
                Text(
                    text = "Historial de Comprobantes",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp)
                )

                paymentRequests.forEach { request ->
                    PaymentRequestItem(request = request)
                }
            }
        }
    }

    // Modal de Checkout / Transferencia
    selectedPlanForCheckout?.let { plan ->
        CheckoutModal(
            plan = plan,
            billingCycle = selectedCycle,
            paymentInfo = config.paymentInfo,
            isUploading = isUploading,
            onDismiss = { selectedPlanForCheckout = null },
            onSubmit = { uri, mimeType, amount ->
                viewModel.submitPaymentReceipt(
                    imageUriString = uri.toString(),
                    mimeType = mimeType,
                    planTier = plan.id,
                    billingCycle = selectedCycle,
                    amount = amount
                )
            },
            onCopy = { label, value ->
                clipboardManager.setText(AnnotatedString(value))
                Toast.makeText(context, "$label copiado al portapapeles", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
fun CurrentSubscriptionCard(
    activeTier: String,
    daysRemaining: Long,
    expiresAt: Long
) {
    val isExpired = activeTier == "EXPIRED"
    val containerColor = when {
        isExpired -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
        daysRemaining <= 7 -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
        else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
    }

    val badgeColor = when {
        isExpired -> MaterialTheme.colorScheme.error
        daysRemaining <= 7 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }

    val dateFormatted = remember(expiresAt) {
        if (expiresAt <= 0) "Sin fecha"
        else SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(expiresAt))
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f)),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = badgeColor
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Tu Plan Actual",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = badgeColor
                ) {
                    Text(
                        text = activeTier.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isExpired) "Suscripción Vencida" else "Vence el: $dateFormatted",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isExpired) "Renueva tu plan para mantener tus funciones activas." else "Días restantes: $daysRemaining días",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isExpired) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun BillingCycleSelector(
    selectedCycle: String,
    onCycleSelected: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
        ) {
            Button(
                onClick = { onCycleSelected("MONTHLY") },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedCycle == "MONTHLY") MaterialTheme.colorScheme.primary else Color.Transparent,
                    contentColor = if (selectedCycle == "MONTHLY") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                ),
                elevation = null,
                modifier = Modifier.weight(1f)
            ) {
                Text("Mensual", fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = { onCycleSelected("ANNUAL") },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedCycle == "ANNUAL") MaterialTheme.colorScheme.primary else Color.Transparent,
                    contentColor = if (selectedCycle == "ANNUAL") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                ),
                elevation = null,
                modifier = Modifier.weight(1f)
            ) {
                Text("Anual (-2 meses)", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun PlanCard(
    plan: SubscriptionPlan,
    billingCycle: String,
    isActivePlan: Boolean,
    onSelect: () -> Unit
) {
    val isAnnual = billingCycle == "ANNUAL"
    val price = if (isAnnual) plan.priceAnnualArs else plan.priceArs
    val formattedPrice = "$${String.format(Locale.getDefault(), "%,.0f", price)} ARS"
    val periodText = if (isAnnual) "/ año" else "/ mes"

    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = if (plan.isPopular) 2.dp else 1.dp,
            color = if (plan.isPopular) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (plan.isPopular) 4.dp else 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = plan.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (plan.isPopular) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "MÁS POPULAR",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = formattedPrice,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = periodText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

            // Lista de beneficios
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                plan.features.forEach { feature ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = feature,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onSelect,
                shape = RoundedCornerShape(14.dp),
                enabled = !isActivePlan,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = if (isActivePlan) "Plan Activo Actual" else "Elegir ${plan.name}",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun PaymentRequestItem(request: PaymentRequest) {
    val statusColor = when (request.status) {
        PaymentRequestStatus.APROBADO -> Color(0xFF2E7D32)
        PaymentRequestStatus.PENDIENTE -> Color(0xFFED6C02)
        PaymentRequestStatus.PENDIENTE_REVISION -> Color(0xFF0288D1)
        PaymentRequestStatus.RECHAZADO -> MaterialTheme.colorScheme.error
    }

    val statusText = when (request.status) {
        PaymentRequestStatus.APROBADO -> "Aprobado"
        PaymentRequestStatus.PENDIENTE -> "Pendiente"
        PaymentRequestStatus.PENDIENTE_REVISION -> "En Revisión Manual"
        PaymentRequestStatus.RECHAZADO -> "Rechazado"
    }

    val dateFormatted = remember(request.date) {
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(request.date))
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Plan ${request.planTier} (${request.billingCycle})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "Monto: $${String.format(Locale.getDefault(), "%,.0f", request.amount)} ARS • Fecha: $dateFormatted",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (request.reason.isNotBlank()) {
                Text(
                    text = "Nota: ${request.reason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (request.status == PaymentRequestStatus.RECHAZADO) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun CheckoutModal(
    plan: SubscriptionPlan,
    billingCycle: String,
    paymentInfo: PaymentInfo,
    isUploading: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (Uri, String, Double) -> Unit,
    onCopy: (String, String) -> Unit
) {
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var mimeType by remember { mutableStateOf("image/jpeg") }

    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            selectedUri = it
            val type = context.contentResolver.getType(it) ?: "image/jpeg"
            mimeType = type
        }
    }

    val isAnnual = billingCycle == "ANNUAL"
    val amount = if (isAnnual) plan.priceAnnualArs else plan.priceArs
    val formattedAmount = "$${String.format(Locale.getDefault(), "%,.0f", amount)} ARS"

    AlertDialog(
        onDismissRequest = { if (!isUploading) onDismiss() },
        title = {
            Text(
                text = "Transferencia para Plan ${plan.name}",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Transfiere el monto exacto de $formattedAmount a la siguiente cuenta y adjunta tu comprobante:",
                    style = MaterialTheme.typography.bodyMedium
                )

                // Datos Bancarios
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (paymentInfo.bankName.isNotBlank()) {
                            Text("Banco: ${paymentInfo.bankName}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                        }
                        if (paymentInfo.accountHolder.isNotBlank()) {
                            Text("Titular: ${paymentInfo.accountHolder}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                        }

                        if (paymentInfo.cbu.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("CBU: ${paymentInfo.cbu}", style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { onCopy("CBU", paymentInfo.cbu) }) {
                                    Text("Copiar", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        if (paymentInfo.alias.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Alias: ${paymentInfo.alias}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                TextButton(onClick = { onCopy("Alias", paymentInfo.alias) }) {
                                    Text("Copiar", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                // Adjuntar Comprobante
                OutlinedButton(
                    onClick = { launcher.launch("*/*") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (selectedUri != null) "Cambiar Comprobante" else "Adjuntar Comprobante (PDF/JPG)")
                }

                selectedUri?.let { uri ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Archivo seleccionado listo para enviar",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    selectedUri?.let { uri ->
                        onSubmit(uri, mimeType, amount)
                    }
                },
                enabled = selectedUri != null && !isUploading,
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isUploading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Enviando...")
                } else {
                    Text("Enviar Comprobante")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isUploading
            ) {
                Text("Cancelar")
            }
        }
    )
}
