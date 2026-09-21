package com.example.documed.ui.screens.appointments

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.documed.ui.screens.clients.ClientViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppointmentListScreen(
    appointmentViewModel: AppointmentViewModel,
    onAddAppointment: () -> Unit,
    onBack: () -> Unit
) {
    val appointments by appointmentViewModel.appointments.collectAsState()
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Agenda & Turnos", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Atrás")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddAppointment) {
                Icon(Icons.Default.Add, contentDescription = "Nuevo Turno")
            }
        }
    ) { padding ->
        if (appointments.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("No hay turnos programados.", color = MaterialTheme.colorScheme.outline)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(appointments) { app ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(16.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.clientName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(dateFormat.format(Date(app.dateTime)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                if (app.notes.isNotBlank()) {
                                    Text(app.notes, style = MaterialTheme.typography.bodySmall)
                                }
                            }

                            if (app.status == "scheduled") {
                                IconButton(onClick = { appointmentViewModel.updateStatus(app.appointmentId, "completed") }) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Marcar Completado", tint = MaterialTheme.colorScheme.primary)
                                }
                            } else {
                                AssistChip(onClick = {}, label = { Text(app.status.uppercase()) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppointmentFormScreen(
    clientId: String?,
    appointmentViewModel: AppointmentViewModel,
    clientViewModel: ClientViewModel,
    onDone: () -> Unit,
    onBack: () -> Unit
) {
    val clients by clientViewModel.clients.collectAsState()
    val dict by clientViewModel.dictionary.collectAsState()

    var selectedClientId by remember { mutableStateOf(clientId ?: "") }
    var clientName by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    LaunchedEffect(selectedClientId, clients) {
        if (selectedClientId.isNotEmpty()) {
            val c = clients.find { it.clientId == selectedClientId }
            if (c != null) clientName = c.fullName
        } else if (clients.isNotEmpty()) {
            selectedClientId = clients.first().clientId
            clientName = clients.first().fullName
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nuevo Turno") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Atrás")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("${dict.clientLabel}:", fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = clientName,
                onValueChange = { clientName = it },
                label = { Text("Nombre del ${dict.clientLabel}") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Motivo / Observaciones del Turno") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = {
                    if (clientName.isNotBlank()) {
                        val futureTime = System.currentTimeMillis() + 86400000L
                        appointmentViewModel.saveAppointment(selectedClientId, clientName, futureTime, notes, onDone)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Programar Turno", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}
