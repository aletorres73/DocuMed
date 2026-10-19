package com.example.documed.ui.screens.update

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.documed.domain.model.UpdateState

@Composable
fun AppUpdateDialog(
    uiState: AppUpdateUiState,
    onStartDownload: () -> Unit,
    onDismiss: () -> Unit,
    onClearError: () -> Unit
) {
    if (uiState.shouldShowDialog) {
        val isForce = uiState.updateState == UpdateState.FORCE_UPDATE

        AlertDialog(
            onDismissRequest = {
                if (!isForce && !uiState.isDownloading) {
                    onDismiss()
                }
            },
            title = {
                Text(
                    text = if (isForce) "Actualización obligatoria" else "Nueva versión disponible"
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isForce) {
                            "Tu versión actual ya no es compatible. Por favor, actualiza la aplicación para continuar utilizándola."
                        } else {
                            "Hay una nueva versión de DocuMed disponible para descargar (${uiState.releaseConfig.versionName.ifBlank { "nueva versión" }})."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )

                    if (uiState.releaseConfig.releaseNotes.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Novedades:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = uiState.releaseConfig.releaseNotes,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    if (uiState.errorMessage != null) {
                        Text(
                            text = uiState.errorMessage,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (uiState.isDownloading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "Descargando actualización...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !uiState.isDownloading,
                    onClick = {
                        onClearError()
                        onStartDownload()
                    }
                ) {
                    Text(
                        text = if (uiState.isDownloading) "Descargando..." else "Actualizar ahora"
                    )
                }
            },
            dismissButton = {
                if (!isForce) {
                    OutlinedButton(
                        enabled = !uiState.isDownloading,
                        onClick = onDismiss
                    ) {
                        Text("Ahora no")
                    }
                }
            }
        )
    }
}
