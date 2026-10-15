package com.example.documed.ui.screens.payments

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.documed.domain.model.Payment
import com.example.documed.ui.components.DocuMedEmptyState
import com.example.documed.ui.components.DocuMedTopBar
import com.example.documed.ui.screens.clients.ClientViewModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentListScreen(
    paymentViewModel: PaymentViewModel,
    onAddPayment: () -> Unit,
    onBack: () -> Unit
) {
    val payments by paymentViewModel.payments.collectAsState()
    val totalToday by paymentViewModel.totalToday.collectAsState()
    val totalThisMonth by paymentViewModel.totalThisMonth.collectAsState()

    var selectedMethodFilter by remember { mutableStateOf("Todos") }
    var searchQuery by remember { mutableStateOf("") }
    var isHeaderExpanded by rememberSaveable { mutableStateOf(true) }

    var editingPayment by remember { mutableStateOf<Payment?>(null) }
    var deletingPayment by remember { mutableStateOf<Payment?>(null) }

    val currencyFormatter = remember { NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-CL")).apply { maximumFractionDigits = 0 } }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }

    val filteredPayments = remember(payments, selectedMethodFilter, searchQuery) {
        payments.filter { pay ->
            val matchesMethod = selectedMethodFilter == "Todos" || pay.method.equals(selectedMethodFilter, ignoreCase = true)
            val matchesSearch = searchQuery.isBlank() ||
                    pay.clientName.contains(searchQuery, ignoreCase = true) ||
                    pay.concept.contains(searchQuery, ignoreCase = true)
            matchesMethod && matchesSearch
        }.sortedByDescending { it.date }
    }

    editingPayment?.let { oldPay ->
        EditPaymentDialog(
            payment = oldPay,
            onDismiss = { editingPayment = null },
            onConfirm = { updatedPay ->
                paymentViewModel.updatePayment(updatedPay, oldPay) {
                    editingPayment = null
                }
            }
        )
    }

    deletingPayment?.let { pay ->
        DeletePaymentDialog(
            payment = pay,
            onDismiss = { deletingPayment = null },
            onConfirm = {
                paymentViewModel.deletePayment(pay) {
                    deletingPayment = null
                }
            }
        )
    }

    Scaffold(
        topBar = {
            DocuMedTopBar(
                title = { Text("Caja & Cobros", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge) }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddPayment,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Nuevo Cobro", fontWeight = FontWeight.SemiBold) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Dashboard Header Summary (Collapsible)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(if (isHeaderExpanded) 18.dp else 12.dp)
                ) {
                    // Header row with collapse/expand toggle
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
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (isHeaderExpanded) "Recaudado Este Mes" else "Mes: ${currencyFormatter.format(totalThisMonth)} • Hoy: ${currencyFormatter.format(totalToday)}",
                                style = if (isHeaderExpanded) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        IconButton(
                            onClick = { isHeaderExpanded = !isHeaderExpanded },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = if (isHeaderExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (isHeaderExpanded) "Contraer resumen" else "Expandir resumen",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    AnimatedVisibility(visible = isHeaderExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        ) {
                            Text(
                                text = currencyFormatter.format(totalThisMonth),
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )

                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))
                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Today,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Ingresos de Hoy:",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Text(
                                    text = currencyFormatter.format(totalToday),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Filters & Search Bar
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Buscar por paciente o concepto...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Limpiar")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf("Todos", "Efectivo", "Transferencia", "Tarjeta").forEach { method ->
                        FilterChip(
                            selected = selectedMethodFilter == method,
                            onClick = { selectedMethodFilter = method },
                            label = { Text(method, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Payments List
            if (filteredPayments.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    DocuMedEmptyState(
                        title = if (searchQuery.isNotBlank() || selectedMethodFilter != "Todos") "Sin resultados de cobro" else "Aún no hay cobros registrados",
                        subtitle = if (searchQuery.isNotBlank() || selectedMethodFilter != "Todos") "Prueba modificando la búsqueda o el filtro de medio de pago." else "Presiona 'Nuevo Cobro' para registrar la primera entrada en caja.",
                        icon = Icons.Default.MoneyOff,
                        actionButton = {
                            Button(
                                onClick = onAddPayment,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Registrar Cobro")
                            }
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 80.dp)
                ) {
                    items(filteredPayments) { pay ->
                        PaymentCardItem(
                            pay = pay,
                            currencyFormatter = currencyFormatter,
                            dateFormat = dateFormat,
                            onEdit = { editingPayment = pay },
                            onDelete = { deletingPayment = pay }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentCardItem(
    pay: Payment,
    currencyFormatter: NumberFormat,
    dateFormat: SimpleDateFormat,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val methodIcon = when (pay.method) {
        "Transferencia" -> Icons.Default.SwapHoriz
        "Tarjeta" -> Icons.Default.CreditCard
        else -> Icons.Default.AccountBalanceWallet
    }
    var showMenu by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = methodIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pay.clientName,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = pay.concept,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${pay.method} • ${dateFormat.format(Date(pay.date))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "+${currencyFormatter.format(pay.amount)}",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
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
    }
}

@Composable
fun EditPaymentDialog(
    payment: Payment,
    onDismiss: () -> Unit,
    onConfirm: (Payment) -> Unit
) {
    var amountText by remember { mutableStateOf(if (payment.amount > 0) payment.amount.toInt().toString() else "") }
    var concept by remember { mutableStateOf(payment.concept) }
    var method by remember { mutableStateOf(if (payment.method.isNotBlank()) payment.method else "Efectivo") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar Cobro", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Paciente: ${payment.clientName}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monto Cobrado ($)") },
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
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull() ?: 0.0
                    if (amount > 0 && concept.isNotBlank()) {
                        val updated = payment.copy(
                            amount = amount,
                            concept = concept,
                            method = method
                        )
                        onConfirm(updated)
                    }
                },
                enabled = amountText.isNotBlank() && concept.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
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
fun DeletePaymentDialog(
    payment: Payment,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text("Eliminar Cobro", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                text = "¿Estás seguro de que deseas eliminar este cobro de $${payment.amount.toInt()} de ${payment.clientName} (${payment.concept})? Esta acción actualizará los totales y la cuenta corriente."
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentFormScreen(
    clientId: String?,
    initialAmount: Double? = null,
    initialConcept: String? = null,
    initialChargeId: String? = null,
    paymentViewModel: PaymentViewModel,
    clientViewModel: ClientViewModel,
    onDone: () -> Unit,
    onBack: () -> Unit
) {
    val clients by clientViewModel.clients.collectAsState()
    val dict by clientViewModel.dictionary.collectAsState()
    val isSaving by paymentViewModel.isSaving.collectAsState()

    var entryType by remember { mutableStateOf(if (initialAmount != null && initialAmount > 0) "DIRECT_PAYMENT" else "SERVICE") }
    var selectedClientId by remember { mutableStateOf(clientId ?: "") }
    var selectedClientName by remember { mutableStateOf("") }
    
    var totalAmountText by remember { mutableStateOf("") }
    var paidAmountText by remember { mutableStateOf(if (initialAmount != null && initialAmount > 0) initialAmount.toInt().toString() else "") }
    var statusChoice by remember { mutableStateOf("PENDING") }
    var method by remember { mutableStateOf("Efectivo") }
    var concept by remember { mutableStateOf(initialConcept ?: "") }
    var selectedDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var expandedClientDropdown by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val dateFormater = remember { SimpleDateFormat("dd 'de' MMMM, yyyy", Locale.getDefault()) }

    LaunchedEffect(selectedClientId, clients) {
        if (selectedClientId.isNotEmpty()) {
            val c = clients.find { it.clientId == selectedClientId }
            if (c != null) {
                selectedClientName = c.fullName
            }
        } else if (clients.isNotEmpty()) {
            selectedClientId = clients.first().clientId
            selectedClientName = clients.first().fullName
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDateMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        selectedDateMillis = it
                    }
                    showDatePicker = false
                }) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Scaffold(
        topBar = {
            DocuMedTopBar(
                title = { Text("Registrar Movimiento / Cobro", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Selector de Modo: Servicio/Cargo vs Abono Directo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = entryType == "SERVICE",
                    onClick = { entryType = "SERVICE" },
                    label = { Text("Servicio / Cargo", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.weight(1f),
                    enabled = !isSaving
                )
                FilterChip(
                    selected = entryType == "DIRECT_PAYMENT",
                    onClick = { entryType = "DIRECT_PAYMENT" },
                    label = { Text("Abono Directo", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.weight(1f),
                    enabled = !isSaving
                )
            }

            // Cliente Dropdown
            Text("${dict.clientLabel}:", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            ExposedDropdownMenuBox(
                expanded = expandedClientDropdown,
                onExpandedChange = { if (!isSaving) expandedClientDropdown = !expandedClientDropdown }
            ) {
                OutlinedTextField(
                    value = selectedClientName.ifBlank { "Seleccionar ${dict.clientLabel}" },
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(dict.clientLabel) },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedClientDropdown) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth(),
                    enabled = !isSaving
                )
                ExposedDropdownMenu(
                    expanded = expandedClientDropdown,
                    onDismissRequest = { expandedClientDropdown = false }
                ) {
                    if (clients.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("No hay ${dict.clientLabel.lowercase()}s registrados") },
                            onClick = { expandedClientDropdown = false }
                        )
                    } else {
                        clients.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.fullName) },
                                onClick = {
                                    selectedClientId = c.clientId
                                    selectedClientName = c.fullName
                                    expandedClientDropdown = false
                                }
                            )
                        }
                    }
                }
            }

            // Concepto
            OutlinedTextField(
                value = concept,
                onValueChange = { concept = it },
                label = { Text("Concepto / Descripción") },
                placeholder = { Text(if (entryType == "SERVICE") "Ej: Consulta, Sesión Podología" else "Ej: Abono a Cuenta") },
                leadingIcon = { Icon(Icons.Default.Receipt, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                enabled = !isSaving
            )

            // Si es Servicio / Cargo:
            if (entryType == "SERVICE") {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Monto del Servicio",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = totalAmountText,
                            onValueChange = { newValue ->
                                if (newValue.all { it.isDigit() || it == '.' || it == ',' }) {
                                    totalAmountText = newValue
                                }
                            },
                            placeholder = { Text("0", fontSize = 28.sp) },
                            leadingIcon = {
                                Text(
                                    "$",
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(start = 12.dp)
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = LocalTextStyle.current.copy(
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent
                            ),
                            singleLine = true,
                            enabled = !isSaving
                        )
                    }
                }

                Text("Estado del Pago:", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = statusChoice == "PENDING",
                        onClick = { statusChoice = "PENDING" },
                        label = { Text("Pendiente", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier.weight(1f),
                        enabled = !isSaving
                    )
                    FilterChip(
                        selected = statusChoice == "PARTIAL",
                        onClick = { statusChoice = "PARTIAL" },
                        label = { Text("Parcial", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFFFECB3),
                            selectedLabelColor = Color(0xFFE65100)
                        ),
                        modifier = Modifier.weight(1f),
                        enabled = !isSaving
                    )
                    FilterChip(
                        selected = statusChoice == "PAID",
                        onClick = { statusChoice = "PAID" },
                        label = { Text("Pagado", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFC8E6C9),
                            selectedLabelColor = Color(0xFF2E7D32)
                        ),
                        modifier = Modifier.weight(1f),
                        enabled = !isSaving
                    )
                }

                if (statusChoice == "PARTIAL") {
                    OutlinedTextField(
                        value = paidAmountText,
                        onValueChange = { newValue ->
                            if (newValue.all { it.isDigit() || it == '.' || it == ',' }) {
                                paidAmountText = newValue
                            }
                        },
                        label = { Text("Monto Abonado Hoy ($)") },
                        placeholder = { Text("Ej: 4000") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        enabled = !isSaving
                    )
                }

                if (statusChoice == "PARTIAL" || statusChoice == "PAID") {
                    Text("Medio de Pago:", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf("Efectivo", "Transferencia", "Tarjeta").forEach { m ->
                            FilterChip(
                                selected = method == m,
                                onClick = { method = m },
                                label = { Text(m) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.weight(1f),
                                enabled = !isSaving
                            )
                        }
                    }
                }
            } else {
                // Si es Abono Directo:
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Monto a Abonar",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = paidAmountText,
                            onValueChange = { newValue ->
                                if (newValue.all { it.isDigit() || it == '.' || it == ',' }) {
                                    paidAmountText = newValue
                                }
                            },
                            placeholder = { Text("0", fontSize = 28.sp) },
                            leadingIcon = {
                                Text(
                                    "$",
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(start = 12.dp)
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = LocalTextStyle.current.copy(
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent
                            ),
                            singleLine = true,
                            enabled = !isSaving
                        )
                    }
                }

                Text("Medio de Pago:", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf("Efectivo", "Transferencia", "Tarjeta").forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.weight(1f),
                            enabled = !isSaving
                        )
                    }
                }
            }

            // Fecha
            Text("Fecha del Movimiento:", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(
                value = dateFormater.format(Date(selectedDateMillis)),
                onValueChange = {},
                readOnly = true,
                leadingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = { showDatePicker = true },
                        enabled = !isSaving
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Cambiar fecha")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isSaving) { showDatePicker = true },
                shape = RoundedCornerShape(12.dp),
                enabled = !isSaving
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    val totalAmount = totalAmountText.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val inputPaidAmount = paidAmountText.replace(',', '.').toDoubleOrNull() ?: 0.0

                    val actualTotal = if (entryType == "SERVICE") totalAmount else 0.0
                    val actualPaid = if (entryType == "SERVICE") {
                        when (statusChoice) {
                            "PAID" -> totalAmount
                            "PARTIAL" -> inputPaidAmount
                            else -> 0.0
                        }
                    } else {
                        inputPaidAmount
                    }

                    if (selectedClientName.isNotBlank() && concept.isNotBlank() && (actualTotal > 0 || actualPaid > 0)) {
                        paymentViewModel.addServiceOrPayment(
                            clientId = selectedClientId,
                            clientName = selectedClientName,
                            totalServiceAmount = actualTotal,
                            paidAmount = actualPaid,
                            method = method,
                            concept = concept,
                            chargeId = initialChargeId ?: "",
                            date = selectedDateMillis,
                            onDone = onDone
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(12.dp),
                enabled = selectedClientName.isNotBlank() && concept.isNotBlank() && !isSaving,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Guardando...", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                } else {
                    Text("Confirmar Movimiento", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        }
    }
}
