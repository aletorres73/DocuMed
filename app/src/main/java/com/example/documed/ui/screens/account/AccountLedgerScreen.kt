package com.example.documed.ui.screens.account

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.documed.domain.model.AccountMovement
import com.example.documed.domain.model.MovementType
import com.example.documed.ui.components.DocuMedEmptyState
import com.example.documed.ui.components.DocuMedTopBar
import com.example.documed.util.PdfGenerator
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountLedgerScreen(
    clientId: String,
    viewModel: AccountViewModel,
    onNavigateToNewPayment: (clientId: String, amount: Double?, concept: String?, chargeId: String?) -> Unit,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var selectedFilterTab by remember { mutableIntStateOf(0) }
    var isHeaderExpanded by rememberSaveable { mutableStateOf(true) }
    var editingMovement by remember { mutableStateOf<AccountMovement?>(null) }
    var deletingMovement by remember { mutableStateOf<AccountMovement?>(null) }

    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
    val context = LocalContext.current

    LaunchedEffect(clientId) {
        viewModel.loadClientAccount(clientId)
    }

    editingMovement?.let { movement ->
        EditMovementDialog(
            movement = movement,
            onDismiss = { editingMovement = null },
            onConfirm = { updatedMovement ->
                viewModel.updateMovement(updatedMovement) {
                    editingMovement = null
                }
            }
        )
    }

    deletingMovement?.let { movement ->
        DeleteMovementDialog(
            movement = movement,
            onDismiss = { deletingMovement = null },
            onConfirm = {
                viewModel.deleteMovement(movement) {
                    deletingMovement = null
                }
            }
        )
    }

    Scaffold(
        topBar = {
            DocuMedTopBar(
                title = {
                    Column {
                        Text(
                            text = "Cuenta Corriente",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = state.client?.fullName ?: "Cargando...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        state.client?.let { client ->
                            val pdfFile = PdfGenerator.generateAccountPdf(
                                context,
                                client,
                                state.movements,
                                state.currentBalance
                            )
                            if (pdfFile != null) {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    pdfFile
                                )
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "Compartir PDF"))
                            } else {
                                Toast.makeText(context, "Error al generar PDF", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "Exportar PDF")
                    }
                }
            )
        }
    ) { padding ->
        val allPayments = remember(state.movements) {
            state.movements.filter { it.type == MovementType.PAYMENT }
        }

        val allCharges = remember(state.movements) {
            state.movements.filter { it.type == MovementType.CHARGE }
        }

        // Determine movements to show in current tab
        val displayMovements = when (selectedFilterTab) {
            1 -> allCharges
            2 -> allPayments
            else -> {
                // Tab "Todos": Show charges, plus payments that do not belong to any charge
                val standalonePayments = allPayments.filter { pay ->
                    val cleanPayConcept = pay.concept.trim().lowercase().removePrefix("abono a ").trim()
                    pay.parentChargeId.isBlank() && allCharges.none { charge -> charge.concept.trim().lowercase() == cleanPayConcept }
                }
                (allCharges + standalonePayments).sortedByDescending { it.date }
            }
        }

        val pageSize = 15
        var visibleCount by remember(clientId, selectedFilterTab) { mutableIntStateOf(pageSize) }
        val pagedMovements = remember(displayMovements, visibleCount) {
            displayMovements.take(visibleCount)
        }
        val hasMoreMovements = displayMovements.size > visibleCount

        val headerBg = when {
            state.currentBalance > 0 -> MaterialTheme.colorScheme.errorContainer
            state.currentBalance < 0 -> Color(0xFFE8F5E9)
            else -> MaterialTheme.colorScheme.primaryContainer
        }

        val headerTitle = when {
            state.currentBalance > 0 -> "SALDO PENDIENTE (DEUDA)"
            state.currentBalance < 0 -> "SALDO A FAVOR (CRÉDITO)"
            else -> "ESTADO DE CUENTA (AL DÍA)"
        }

        val headerTextColor = when {
            state.currentBalance > 0 -> MaterialTheme.colorScheme.error
            state.currentBalance < 0 -> Color(0xFF2E7D32)
            else -> MaterialTheme.colorScheme.primary
        }

        val headerLabelColor = when {
            state.currentBalance > 0 -> MaterialTheme.colorScheme.onErrorContainer
            state.currentBalance < 0 -> Color(0xFF1B5E20)
            else -> MaterialTheme.colorScheme.onPrimaryContainer
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = headerBg),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(if (isHeaderExpanded) 18.dp else 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Header row with title & collapse/expand button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isHeaderExpanded = !isHeaderExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (isHeaderExpanded) headerTitle else "$headerTitle: $${String.format(Locale.getDefault(), "%.2f", Math.abs(state.currentBalance))}",
                                style = if (isHeaderExpanded) MaterialTheme.typography.labelSmall else MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isHeaderExpanded) headerLabelColor else headerTextColor
                            )
                        }

                        IconButton(
                            onClick = { isHeaderExpanded = !isHeaderExpanded },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = if (isHeaderExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (isHeaderExpanded) "Contraer saldo" else "Expandir saldo",
                                tint = headerTextColor
                            )
                        }
                    }

                    AnimatedVisibility(visible = isHeaderExpanded) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$${String.format(Locale.getDefault(), "%.2f", Math.abs(state.currentBalance))}",
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = headerTextColor
                            )

                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceAround
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Total Cargado", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = "$${String.format(Locale.getDefault(), "%.0f", state.totalCharged)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Total Pagado", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = "$${String.format(Locale.getDefault(), "%.0f", state.totalPaid)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF2E7D32)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { onNavigateToNewPayment(clientId, null, null, null) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 16.dp)
            ) {
                Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Registrar Movimiento", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(16.dp))

            TabRow(
                selectedTabIndex = selectedFilterTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = selectedFilterTab == 0,
                    onClick = { selectedFilterTab = 0 },
                    text = { Text("Todos (${displayMovements.size})") }
                )
                Tab(
                    selected = selectedFilterTab == 1,
                    onClick = { selectedFilterTab = 1 },
                    text = { Text("Cargos (${allCharges.size})") }
                )
                Tab(
                    selected = selectedFilterTab == 2,
                    onClick = { selectedFilterTab = 2 },
                    text = { Text("Pagos (${allPayments.size})") }
                )
            }

            if (displayMovements.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    DocuMedEmptyState(
                        title = "Sin movimientos registrados",
                        subtitle = "Usa el botón superior 'Registrar Movimiento' para ingresar servicios con su estado de pago o abonos a cuenta.",
                        icon = Icons.Default.ReceiptLong
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(pagedMovements) { mov ->
                        val associatedPayments = if (mov.type == MovementType.CHARGE) {
                            val cleanChargeConcept = mov.concept.trim().lowercase()
                            allPayments.filter { pay ->
                                (pay.parentChargeId.isNotBlank() && pay.parentChargeId == mov.movementId) ||
                                (pay.parentChargeId.isBlank() && pay.concept.trim().lowercase().removePrefix("abono a ").trim() == cleanChargeConcept)
                            }
                        } else emptyList()

                        AccountMovementCard(
                            movement = mov,
                            associatedPayments = associatedPayments,
                            dateFormat = dateFormat,
                            onEdit = { editingMovement = mov },
                            onDelete = { deletingMovement = mov },
                            onPayCharge = { amount, concept, chargeId -> onNavigateToNewPayment(clientId, amount, concept, chargeId) }
                        )
                    }

                    if (hasMoreMovements) {
                        item {
                            LaunchedEffect(visibleCount, displayMovements.size) {
                                visibleCount += pageSize
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                TextButton(onClick = { visibleCount += pageSize }) {
                                    Text("Cargar más (${displayMovements.size - pagedMovements.size} restantes)")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AccountMovementCard(
    movement: AccountMovement,
    associatedPayments: List<AccountMovement> = emptyList(),
    dateFormat: SimpleDateFormat,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPayCharge: (amount: Double, concept: String, chargeId: String) -> Unit
) {
    val isCharge = movement.type == MovementType.CHARGE
    val cardBg = if (isCharge) MaterialTheme.colorScheme.surface else Color(0xFFF1F8E9)
    val iconBg = if (isCharge) MaterialTheme.colorScheme.errorContainer else Color(0xFFC8E6C9)
    val iconColor = if (isCharge) MaterialTheme.colorScheme.error else Color(0xFF2E7D32)
    var showMenu by remember { mutableStateOf(false) }
    var isExpanded by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header Row: Icon, Concept, Date, Total Amount (+ $200)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(iconBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isCharge) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                            contentDescription = null,
                            tint = iconColor
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = movement.concept.ifEmpty { if (isCharge) "Cargo de Servicio" else "Pago Recibido" },
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${if (isCharge) "Deuda / Servicio" else "Pago (" + movement.method + ")"} • ${dateFormat.format(Date(movement.date))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${if (isCharge) "+" else "-"}$${movement.amount.toInt()}",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        color = if (isCharge) MaterialTheme.colorScheme.error else Color(0xFF2E7D32)
                    )

                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Opciones",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Editar") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    onEdit()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Eliminar",
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }

            if (isCharge) {
                Spacer(modifier = Modifier.height(12.dp))
                
                // Visual Progress Bar
                val progress = if (movement.amount > 0) (movement.paidAmount / movement.amount).toFloat().coerceIn(0f, 1f) else 0f
                val progressColor = when (movement.status) {
                    "PAID" -> Color(0xFF2E7D32)
                    "PARTIAL" -> Color(0xFFE65100)
                    else -> MaterialTheme.colorScheme.error
                }

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = progressColor,
                    trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                )

                Spacer(modifier = Modifier.height(10.dp))

                val remainingDebt = (movement.amount - movement.paidAmount).coerceAtLeast(0.0)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        when (movement.status) {
                            "PAID" -> {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFC8E6C9)
                                ) {
                                    Text("PAGADO", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                                Text("Abonado $${movement.paidAmount.toInt()} de $${movement.amount.toInt()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            "PARTIAL" -> {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFFFECB3)
                                ) {
                                    Text("PARCIAL", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE65100), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                                Text("Abonado $${movement.paidAmount.toInt()} de $${movement.amount.toInt()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            else -> {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Text("PENDIENTE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                                Text("Abonado $0 de $${movement.amount.toInt()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    if (remainingDebt > 0) {
                        Text(
                            text = "Saldo: $${remainingDebt.toInt()}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                if (associatedPayments.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isExpanded = !isExpanded }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isExpanded) "Ocultar abonos" else "Ver ${associatedPayments.size} abono(s) realizado(s)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    AnimatedVisibility(visible = isExpanded) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            associatedPayments.forEach { pay ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFF1F8E9),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "• Abono (${pay.method})",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF2E7D32)
                                            )
                                            Text(
                                                text = dateFormat.format(Date(pay.date)),
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "-$${pay.amount.toInt()}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF2E7D32)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (movement.status != "PAID") {
                    Spacer(modifier = Modifier.height(8.dp))
                    val abonoConcept = "Abono a ${movement.concept}"
                    OutlinedButton(
                        onClick = { onPayCharge(remainingDebt, abonoConcept, movement.movementId) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF2E7D32))
                    ) {
                        Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (movement.status == "PARTIAL") "Abonar Resto ($${remainingDebt.toInt()})" else "Abonar Servicio ($${movement.amount.toInt()})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EditMovementDialog(
    movement: AccountMovement,
    onDismiss: () -> Unit,
    onConfirm: (AccountMovement) -> Unit
) {
    val isCharge = movement.type == MovementType.CHARGE
    var amountText by remember { mutableStateOf(if (movement.amount > 0) movement.amount.toInt().toString() else "") }
    var concept by remember { mutableStateOf(movement.concept) }
    var method by remember { mutableStateOf(if (movement.method.isNotBlank() && movement.method != "-") movement.method else "Efectivo") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isCharge) "Editar Cargo / Deuda" else "Editar Pago / Abono",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monto ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = concept,
                    onValueChange = { concept = it },
                    label = { Text("Concepto") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                if (!isCharge) {
                    Text("Medio de Pago:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Efectivo", "Transferencia", "Tarjeta").forEach { m ->
                            FilterChip(
                                selected = method == m,
                                onClick = { method = m },
                                label = { Text(m, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull() ?: 0.0
                    if (amount > 0 && concept.isNotBlank()) {
                        val updated = movement.copy(
                            amount = amount,
                            concept = concept,
                            method = if (isCharge) "-" else method
                        )
                        onConfirm(updated)
                    }
                },
                enabled = amountText.isNotBlank() && concept.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isCharge) MaterialTheme.colorScheme.error else Color(0xFF2E7D32)
                )
            ) {
                Text("Guardar Cambios")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun DeleteMovementDialog(
    movement: AccountMovement,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val isCharge = movement.type == MovementType.CHARGE

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = if (isCharge) "Eliminar Cargo" else "Eliminar Pago",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "¿Estás seguro de que deseas eliminar este ${if (isCharge) "cargo" else "pago"} de $${movement.amount.toInt()} (${movement.concept})? Esta acción recalculará el saldo del cliente."
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Eliminar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
