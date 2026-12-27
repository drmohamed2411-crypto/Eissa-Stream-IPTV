package com.novastream.iptv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novastream.iptv.ui.MainViewModel
import com.novastream.iptv.ui.components.FocusableCard
import com.novastream.iptv.ui.i18n.LocalStrings
import com.novastream.iptv.ui.theme.NovaColors

@Composable
fun AccountsScreen(
    viewModel: MainViewModel,
    onOpenAddDialog: () -> Unit
) {
    val strings = LocalStrings.current
    val accounts by viewModel.accounts.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaColors.Background)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.navAccounts, color = NovaColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Button(
                onClick = onOpenAddDialog,
                colors = ButtonDefaults.buttonColors(containerColor = NovaColors.Primary)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Color(0xFF041421))
                Spacer(Modifier.width(6.dp))
                Text(strings.addAccount, color = Color(0xFF041421), fontWeight = FontWeight.Bold)
            }
        }

        if (accounts.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(strings.noAccountSubtitle, color = NovaColors.TextSecondary)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                items(accounts, key = { it.id }) { acc ->
                    FocusableCard(
                        onClick = { if (!acc.isActive) viewModel.switchAccount(acc.id) },
                        selected = acc.isActive,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(acc.profileName, color = NovaColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    if (acc.isActive) {
                                        Spacer(Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(NovaColors.AccentGreen.copy(alpha = 0.2f))
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(strings.active, color = NovaColors.AccentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                Text("${acc.serverUrl}  •  ${acc.username}", color = NovaColors.TextSecondary, fontSize = 12.sp)
                                Text(
                                    "${strings.expiryDate}: ${acc.expDate}  •  ${strings.connections}: ${acc.activeCons}/${acc.maxConnections}",
                                    color = NovaColors.Primary,
                                    fontSize = 12.sp
                                )
                            }

                            if (!acc.isActive) {
                                TextButton(onClick = { viewModel.switchAccount(acc.id) }) {
                                    Text(strings.switchAccount, color = NovaColors.Primary, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = NovaColors.AccentGreen, modifier = Modifier.padding(8.dp))
                            }

                            IconButton(onClick = { viewModel.deleteAccount(acc.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = NovaColors.AccentRed)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddXtreamAccountDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var profileName by remember { mutableStateOf("") }
    var serverUrl by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = NovaColors.Primary,
        unfocusedBorderColor = NovaColors.BorderSubtle,
        focusedTextColor = NovaColors.TextPrimary,
        unfocusedTextColor = NovaColors.TextPrimary,
        focusedLabelColor = NovaColors.Primary,
        unfocusedLabelColor = NovaColors.TextSecondary
    )

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        containerColor = NovaColors.SurfaceElevated,
        title = { Text(strings.addAccount, color = NovaColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = profileName,
                    onValueChange = { profileName = it },
                    label = { Text(strings.profileName) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = { Text(strings.serverUrl) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(strings.username) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(strings.password) },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) androidx.compose.material.icons.Icons.Default.VisibilityOff else androidx.compose.material.icons.Icons.Default.Visibility,
                                contentDescription = null,
                                tint = NovaColors.Primary
                            )
                        }
                    },
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = NovaColors.AccentRed, fontSize = 12.sp)
                }
                if (isLoading) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = NovaColors.Primary)
                        Text(strings.connecting, color = NovaColors.Primary, fontSize = 13.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isLoading && serverUrl.isNotBlank() && username.isNotBlank() && password.isNotBlank(),
                onClick = {
                    isLoading = true
                    errorMsg = null
                    viewModel.addAccount(profileName, serverUrl, username, password) { result ->
                        isLoading = false
                        result.onSuccess { onDismiss() }
                            .onFailure { errorMsg = it.message ?: "Connection failed" }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NovaColors.Primary)
            ) {
                Text(strings.connect, color = Color(0xFF041421), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(enabled = !isLoading, onClick = onDismiss) {
                Text(strings.cancel, color = NovaColors.TextSecondary)
            }
        }
    )
}
