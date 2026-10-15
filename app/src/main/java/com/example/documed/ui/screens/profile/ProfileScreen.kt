package com.example.documed.ui.screens.profile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.documed.domain.model.BusinessCategory
import com.example.documed.ui.components.DocuMedTopBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onLogout: () -> Unit
) {
    val tenant by viewModel.currentTenant.collectAsState()
    val userProfile by viewModel.currentUserProfile.collectAsState()

    Scaffold(
        topBar = {
            DocuMedTopBar(
                title = { Text("Perfil de Usuario", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge) }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // User Personal Profile Card (MDC users/{uid})
            userProfile?.let { user ->
                var isEditingUser by remember { mutableStateOf(false) }
                var editedName by remember(user.name) { mutableStateOf(user.name) }
                var editedLastName by remember(user.lastName) { mutableStateOf(user.lastName) }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Datos Personales (MDC)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (!isEditingUser) {
                                TextButton(onClick = { isEditingUser = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Editar perfil", modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Editar")
                                }
                            }
                        }
                        HorizontalDivider()

                        if (isEditingUser) {
                            OutlinedTextField(
                                value = editedName,
                                onValueChange = { editedName = it },
                                label = { Text("Nombre") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = editedLastName,
                                onValueChange = { editedLastName = it },
                                label = { Text("Apellido") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = {
                                    editedName = user.name
                                    editedLastName = user.lastName
                                    isEditingUser = false
                                }) {
                                    Text("Cancelar")
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        viewModel.updateUserProfile(editedName, editedLastName)
                                        isEditingUser = false
                                    }
                                ) {
                                    Text("Guardar")
                                }
                            }
                        } else {
                            Text(
                                text = "Nombre: ${if (user.name.isNotBlank() || user.lastName.isNotBlank()) "${user.name} ${user.lastName}".trim() else "Sin especificar"}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(text = "Email: ${user.email.ifBlank { "Sin registrar" }}", style = MaterialTheme.typography.bodyMedium)
                            Text(text = "Plan Activo: ${user.activePlanTier.uppercase()}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = "Estado Email: ${if (user.isEmailVerified) "Verificado" else "No verificado"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (user.isEmailVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
            }

            // Tenant Business Info Card
            tenant?.let { t ->
                var isEditingName by remember { mutableStateOf(false) }
                var editedBusinessName by remember(t.businessName) { mutableStateOf(t.businessName) }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Información del Negocio / Tenant",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (!isEditingName) {
                                TextButton(onClick = { isEditingName = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Editar nombre", modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Editar")
                                }
                            }
                        }
                        HorizontalDivider()

                        if (isEditingName) {
                            OutlinedTextField(
                                value = editedBusinessName,
                                onValueChange = { editedBusinessName = it },
                                label = { Text("Nombre del Negocio / Local") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = {
                                    editedBusinessName = t.businessName
                                    isEditingName = false
                                }) {
                                    Text("Cancelar")
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        viewModel.updateBusinessName(editedBusinessName)
                                        isEditingName = false
                                    },
                                    enabled = editedBusinessName.isNotBlank()
                                ) {
                                    Text("Guardar")
                                }
                            }
                        } else {
                            Text(text = "Nombre del Negocio: ${t.businessName}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text(text = "Propietario ID: ${t.ownerId}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(text = "Suscripción: ${t.subscriptionStatus.uppercase()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }

                // Category Selection
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Rubro / Especialidad",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        Text(
                            text = "Cambiar el rubro ajustará la terminología de toda la aplicación.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )
                        HorizontalDivider(modifier = Modifier.padding(bottom = 8.dp))

                        val radioOptions = BusinessCategory.entries
                        radioOptions.forEach { category ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(
                                        selected = (t.businessCategory == category),
                                        onClick = { viewModel.onCategorySelected(category) },
                                        role = Role.RadioButton
                                    )
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = (t.businessCategory == category),
                                    onClick = null
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = category.displayName,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                    }
                }
            } ?: run {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            }

            Spacer(modifier = Modifier.weight(1f, fill = false))

            Button(
                onClick = {
                    viewModel.logout()
                    onLogout()
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Cerrar Sesión")
            }
        }
    }
}
