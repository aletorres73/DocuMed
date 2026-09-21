package com.example.documed.ui.screens.evolutions

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PhotoCamera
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
fun EvolutionListScreen(
    clientId: String,
    evolutionViewModel: EvolutionViewModel,
    clientViewModel: ClientViewModel,
    onAddEvolution: () -> Unit,
    onBack: () -> Unit
) {
    val evolutions by evolutionViewModel.evolutions.collectAsState()
    val dict by clientViewModel.dictionary.collectAsState()

    LaunchedEffect(clientId) {
        evolutionViewModel.loadForClient(clientId)
    }

    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(dict.evolutionLabel, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Atrás")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddEvolution) {
                Icon(Icons.Default.Add, contentDescription = "Nueva Entrada")
            }
        }
    ) { padding ->
        if (evolutions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No hay entradas registradas en esta ${dict.evolutionLabel.lowercase()}.",
                    color = MaterialTheme.colorScheme.outline
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(evolutions) { evo ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = evo.reason,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = dateFormat.format(Date(evo.date)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = evo.notes,
                                style = MaterialTheme.typography.bodyMedium
                            )

                            if (evo.metrics.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                HorizontalDivider()
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Métricas registradas: ${evo.metrics}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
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
fun EvolutionFormScreen(
    clientId: String,
    evolutionViewModel: EvolutionViewModel,
    clientViewModel: ClientViewModel,
    onDone: () -> Unit,
    onBack: () -> Unit
) {
    val dict by clientViewModel.dictionary.collectAsState()
    var reason by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var metricKey by remember { mutableStateOf("") }
    var metricVal by remember { mutableStateOf("") }
    val metricsMap = remember { mutableStateMapOf<String, Any>() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nueva Entrada - ${dict.evolutionLabel}") },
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
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text(dict.reasonLabel) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notas / Observaciones del Trabajo") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                shape = RoundedCornerShape(12.dp)
            )

            Text("Métricas / Datos Flexibles (Opcional)", fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = metricKey,
                    onValueChange = { metricKey = it },
                    label = { Text("Clave (ej: Peso, Dolor)") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp)
                )
                OutlinedTextField(
                    value = metricVal,
                    onValueChange = { metricVal = it },
                    label = { Text("Valor") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp)
                )
                Button(
                    onClick = {
                        if (metricKey.isNotBlank() && metricVal.isNotBlank()) {
                            metricsMap[metricKey.trim()] = metricVal.trim()
                            metricKey = ""
                            metricVal = ""
                        }
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("+")
                }
            }

            if (metricsMap.isNotEmpty()) {
                Text("Métricas añadidas: $metricsMap", style = MaterialTheme.typography.bodySmall)
            }

            OutlinedButton(
                onClick = { /* Photo camera action */ },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.PhotoCamera, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Adjuntar Foto (Antes / Después)")
            }

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = {
                    if (reason.isNotBlank()) {
                        evolutionViewModel.addEvolution(clientId, reason, notes, metricsMap.toMap(), onDone)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Guardar Registro", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}
