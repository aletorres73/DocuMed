package com.example.documed.ui.screens.profile

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.documed.domain.model.*
import com.example.documed.domain.service.PlanUsageStats
import com.example.documed.domain.service.ResourceUsage
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt
import androidx.core.net.toUri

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
    val usageStats by viewModel.usageStats.collectAsState()

    val isUploading by viewModel.isUploading.collectAsState()
    val isCreatingCheckout by viewModel.isCreatingCheckout.collectAsState()
    val uploadMessage by viewModel.uploadMessage.collectAsState()
    val uploadError by viewModel.uploadError.collectAsState()
    val enabledPlans = config.plans.filter { it.enable }

    var selectedCycle by remember { mutableStateOf("MONTHLY") } // "MONTHLY" | "ANNUAL"
    var selectedPlanForCheckout by remember { mutableStateOf<SubscriptionPlan?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onReturnedFromCheckout()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.checkoutUrl.collect { url ->
            selectedPlanForCheckout = null
            try {
                CustomTabsIntent.Builder()
                    .setShowTitle(true)
                    .build()
                    .launchUrl(context, url.toUri())
            } catch (_: Exception) {
                context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
            }
        }
    }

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
            // 1. Banner de Estado Actual y Consumo
            CurrentSubscriptionCard(
                activeTier = activeTier,
                daysRemaining = daysRemaining,
                expiresAt = userProfile?.subscriptionExpiresAt ?: 0L,
                usageStats = usageStats
            )

            if (enabledPlans.isEmpty()) {
                Text(
                    text = "No hay planes de suscripción disponibles en este momento.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                BillingCycleSelector(
                    selectedCycle = selectedCycle,
                    onCycleSelected = { selectedCycle = it }
                )

                Text(
                    text = "Planes Disponibles",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                enabledPlans.forEach { plan ->
                    PlanCard(
                        plan = plan,
                        billingCycle = selectedCycle,
                        isActivePlan = activeTier.equals(plan.id, ignoreCase = true),
                        onSelect = { selectedPlanForCheckout = plan }
                    )
                }
            }

            // 4. Historial de Solicitudes de Pago
            if (paymentRequests.isNotEmpty()) {
                Text(
                    text = "Historial de Pagos",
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

    // Modal de Checkout (Mercado Pago + Transferencia)
    selectedPlanForCheckout?.let { plan ->
        CheckoutModal(
            plan = plan,
            billingCycle = selectedCycle,
            paymentInfo = config.paymentInfo,
            isUploading = isUploading,
            isCreatingCheckout = isCreatingCheckout,
            onDismiss = { selectedPlanForCheckout = null },
            onPayWithMercadoPago = {
                viewModel.startMercadoPagoCheckout(
                    planTier = plan.id,
                    billingCycle = selectedCycle
                )
            },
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
    expiresAt: Long,
    usageStats: PlanUsageStats? = null
) {
    val isExpired = activeTier == "EXPIRED"
    val containerGradient = when {
        isExpired -> listOf(
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
        )
        daysRemaining <= 7 -> listOf(
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.2f)
        )
        else -> listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)
        )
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
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(brush = Brush.horizontalGradient(colors = containerGradient))
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = badgeColor.copy(alpha = 0.15f)
                        ) {
                            Icon(
                                Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = badgeColor,
                                modifier = Modifier.padding(8.dp).size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Tu Plan Actual",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = badgeColor,
                        shadowElevation = 2.dp
                    ) {
                        Text(
                            text = activeTier.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (isExpired) "Suscripción Vencida" else "Vence el: $dateFormatted",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isExpired) "Renueva tu plan para mantener tus funciones activas." else "Días restantes: $daysRemaining días",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (isExpired) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f)
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(6.dp).size(24.dp)
                            )
                        }
                    }
                }

                // Seccion de Consumo del Plan
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PieChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Consumo del Plan Activo",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (usageStats == null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "Cargando consumo...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (usageStats.isError) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                        ) {
                            Text(
                                text = "No se pudo cargar el consumo: ${usageStats.errorMessage}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    } else {
                        ResourceUsageBar(
                            usage = usageStats.clientUsage,
                            icon = Icons.Default.People
                        )
                        ResourceUsageBar(
                            usage = usageStats.appointmentUsage,
                            icon = Icons.Default.Event
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResourceUsageBar(
    usage: ResourceUsage,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    val isUnlimited = usage.isUnlimited
    val limit = usage.limit
    val current = usage.current

    val isFull = !isUnlimited && limit != null && current >= limit
    val isNear = !isUnlimited && limit != null && current >= (limit * 0.85)

    val percentage = if (!isUnlimited && limit != null && limit > 0) {
        ((current.toFloat() / limit.toFloat()) * 100).roundToInt()
    } else 0

    val barColor = when {
        isFull -> MaterialTheme.colorScheme.error
        isNear -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(6.dp).size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = usage.resourceName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (isUnlimited) {
                            Text(
                                text = "Sin límites de registro en tu plan",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (limit != null) {
                            val remaining = (limit - current).coerceAtLeast(0)
                            Text(
                                text = if (remaining == 0) "Límite alcanzado" else "Te quedan $remaining disponibles",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (remaining == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (isUnlimited) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "$current",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "• Ilimitado",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = barColor.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = "$current / $limit ($percentage%)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = barColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            val ratio = if (isUnlimited) 1f
            else if (limit == null || limit <= 0) 0f
            else (current.toFloat() / limit.toFloat()).coerceIn(0f, 1f)

            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = if (isUnlimited) MaterialTheme.colorScheme.primary else barColor,
                trackColor = if (isUnlimited) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f) else barColor.copy(alpha = 0.15f)
            )
        }
    }
}

@Composable
fun BillingCycleSelector(
    selectedCycle: String,
    onCycleSelected: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val isMonthly = selectedCycle == "MONTHLY"
            val isAnnual = selectedCycle == "ANNUAL"

            Surface(
                onClick = { onCycleSelected("MONTHLY") },
                shape = RoundedCornerShape(14.dp),
                color = if (isMonthly) MaterialTheme.colorScheme.primary else Color.Transparent,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Mensual",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isMonthly) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                onClick = { onCycleSelected("ANNUAL") },
                shape = RoundedCornerShape(14.dp),
                color = if (isAnnual) MaterialTheme.colorScheme.primary else Color.Transparent,
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Anual",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isAnnual) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isAnnual) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f) else MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "Ahorrá 2 meses",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isAnnual) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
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

    val cardBorder = if (plan.isPopular) {
        BorderStroke(
            width = 2.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.secondary
                )
            )
        )
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        border = cardBorder,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (plan.isPopular) 6.dp else 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (plan.isPopular) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header: Name + Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = if (plan.isPopular) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Icon(
                                imageVector = if (plan.isPopular) Icons.Default.Star else Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = if (plan.isPopular) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(8.dp).size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = plan.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (plan.isPopular) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shadowElevation = 1.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "MÁS POPULAR",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                // Price Section
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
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
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }
                            if (isAnnual && price > 0) {
                                val approxMonthly = price / 12
                                Text(
                                    text = "Equivalente a ~$${String.format(Locale.getDefault(), "%,.0f", approxMonthly)} ARS / mes",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                // Beneficios / Límites del plan
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Beneficios / Límites del plan:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val displayFeatures = remember(plan.features) {
                        plan.features.filterNot { feature ->
                            val lower = feature.lowercase()
                            (lower.contains("paciente") || lower.contains("cliente") || lower.contains("turno") || lower.contains("movimiento")) &&
                                    (lower.contains("hasta") || lower.contains("ilimitado"))
                        }
                    }

                    displayFeatures.forEach { feature ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            ) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(3.dp).size(14.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = feature,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    val formatLimit: (Int) -> String = { limit ->
                        if (limit >= 10000) "Ilimitado" else "$limit"
                    }

                    val formatStorageGbLimit: (Int?) -> String = { limitMb ->
                        if (limitMb == null) {
                            "Sin límite configurado"
                        } else if (limitMb >= 100000) {
                            "Ilimitado"
                        } else {
                            val gb = (limitMb / 1024.0).roundToInt()
                            val displayGb = if (gb == 0 && limitMb > 0) 1 else gb
                            "$displayGb GB"
                        }
                    }

                    LimitItem(
                        icon = Icons.Default.People,
                        label = "Clientes / Pacientes",
                        value = formatLimit(plan.maxClients)
                    )
                    LimitItem(
                        icon = Icons.Default.Event,
                        label = "Turnos por mes",
                        value = formatLimit(plan.maxAppointmentsPerMonth)
                    )
                    LimitItem(
                        icon = Icons.Default.PhotoLibrary,
                        label = "Almacenamiento de fotos",
                        value = formatStorageGbLimit(plan.maxHistoryPhotosStorageMb)
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Button(
                    onClick = onSelect,
                    shape = RoundedCornerShape(16.dp),
                    enabled = !isActivePlan,
                    colors = if (plan.isPopular && !isActivePlan) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (isActivePlan) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Plan Activo Actual", fontWeight = FontWeight.Bold)
                        } else {
                            Text("Elegir ${plan.name}", fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun formatBillingCycle(cycle: String): String {
    return when (cycle.uppercase().trim()) {
        "MONTHLY", "MENSUAL" -> "Mensual"
        "ANNUAL", "ANUAL" -> "Anual"
        else -> cycle.ifBlank { "Mensual" }
    }
}

private fun formatPlanTier(tier: String): String {
    return when (tier.uppercase().trim()) {
        "PRO", "PROFESSIONAL" -> "Profesional"
        "BASIC" -> "Básico"
        "TEAM" -> "Equipo"
        "FREE" -> "Gratuito"
        "TRIAL", "PRO_TRIAL" -> "Prueba"
        "EXPIRED" -> "Expirado"
        else -> tier.ifBlank { "Profesional" }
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

    val formattedCycle = remember(request.billingCycle) { formatBillingCycle(request.billingCycle) }
    val formattedTier = remember(request.planTier) { formatPlanTier(request.planTier) }

    val dateFormatted = remember(request.date) {
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("es-AR")).format(Date(request.date))
    }

    Card(
        shape = RoundedCornerShape(18.dp),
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = statusColor.copy(alpha = 0.15f)
                    ) {
                        Icon(
                            Icons.Default.Receipt,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.padding(6.dp).size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Plan $formattedTier ($formattedCycle)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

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

            val methodLabel = if (request.method.equals(PaymentMethod.MERCADOPAGO, ignoreCase = true)) {
                "Mercado Pago"
            } else {
                "Transferencia"
            }

            Text(
                text = "Monto: $${String.format(Locale.getDefault(), "%,.0f", request.amount)} ARS • $methodLabel • $dateFormatted",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (request.reason.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (request.status == PaymentRequestStatus.RECHAZADO) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = "Nota: ${request.reason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (request.status == PaymentRequestStatus.RECHAZADO) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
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
    isCreatingCheckout: Boolean,
    onDismiss: () -> Unit,
    onPayWithMercadoPago: () -> Unit,
    onSubmit: (Uri, String, Double) -> Unit,
    onCopy: (String, String) -> Unit
) {
    var selectedMethod by remember { mutableStateOf(PaymentMethod.MERCADOPAGO) }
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
    val isBusy = isUploading || isCreatingCheckout
    val mpBlue = Color(0xFF009EE3)

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            val cleanPlanName = plan.name.trim()
            val modalTitle = if (cleanPlanName.startsWith("Plan", ignoreCase = true)) {
                "Activar $cleanPlanName"
            } else {
                "Activar Plan $cleanPlanName"
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = modalTitle,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "${if (isAnnual) "Suscripción Anual" else "Suscripción Mensual"} • $formattedAmount",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Selector de método de pago
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedMethod == PaymentMethod.MERCADOPAGO,
                        onClick = { if (!isBusy) selectedMethod = PaymentMethod.MERCADOPAGO },
                        label = { Text("Mercado Pago", maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.CreditCard,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = selectedMethod == PaymentMethod.TRANSFER,
                        onClick = { if (!isBusy) selectedMethod = PaymentMethod.TRANSFER },
                        label = { Text("Transferencia", maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.AccountBalance,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (selectedMethod == PaymentMethod.MERCADOPAGO) {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = mpBlue.copy(alpha = 0.1f)
                        ),
                        border = BorderStroke(1.dp, mpBlue.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = mpBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Activación automática e inmediata",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = mpBlue
                                )
                            }
                            Text(
                                text = "Pagá $formattedAmount con dinero en cuenta de Mercado Pago, tarjeta de débito o crédito (pago único, sin débito automático).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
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
                                    Text(
                                        text = "CBU: ${paymentInfo.cbu}",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { onCopy("CBU", paymentInfo.cbu) }) {
                                        Text("Copiar", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                    }
                                }
                            }

                            if (paymentInfo.alias.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Alias: ${paymentInfo.alias}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { onCopy("Alias", paymentInfo.alias) }) {
                                        Text("Copiar", style = MaterialTheme.typography.labelSmall, maxLines = 1)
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

                    selectedUri?.let {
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
            }
        },
        confirmButton = {
            if (selectedMethod == PaymentMethod.MERCADOPAGO) {
                Button(
                    onClick = onPayWithMercadoPago,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = mpBlue,
                        contentColor = Color.White
                    )
                ) {
                    if (isCreatingCheckout) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Abriendo...")
                    } else {
                        Text("Pagar con Mercado Pago")
                    }
                }
            } else {
                Button(
                    onClick = {
                        selectedUri?.let { uri ->
                            onSubmit(uri, mimeType, amount)
                        }
                    },
                    enabled = selectedUri != null && !isBusy,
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
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy
            ) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun LimitItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (value == "Sin límite configurado") MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
        )
    }
}
