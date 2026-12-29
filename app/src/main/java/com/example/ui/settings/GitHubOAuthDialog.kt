package com.example.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.SettingsRepository
import com.example.data.model.DeviceCodeResponse
import com.example.data.remote.GitHubOAuthService
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun GitHubOAuthDialog(
  settingsRepository: SettingsRepository,
  onTokenReceived: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val oauthService = remember { GitHubOAuthService.create() }
  val configuredClientId = remember {
    BuildConfig.GITHUB_CLIENT_ID.trim()
      .takeUnless { it.isBlank() || it == "GITHUB_CLIENT_ID_PLACEHOLDER" }
      .orEmpty()
  }

  var clientIdInput by remember {
    mutableStateOf(configuredClientId.ifBlank { settingsRepository.currentOAuthClientId() })
  }
  var isRequestingCode by remember { mutableStateOf(false) }
  var deviceCodeState by remember { mutableStateOf<DeviceCodeResponse?>(null) }
  var pollingStatus by remember { mutableStateOf<String?>(null) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  fun startDeviceFlow() {
    val activeClientId = configuredClientId.ifBlank { clientIdInput.trim() }
    if (activeClientId.isBlank()) {
      errorMessage = "Ingresa un Client ID de una GitHub OAuth App con Device Flow activado."
      return
    }
    if (configuredClientId.isBlank()) {
      settingsRepository.saveOAuthClientId(activeClientId)
    }
    isRequestingCode = true
    errorMessage = null
    pollingStatus = null
    deviceCodeState = null
    scope.launch {
      try {
        deviceCodeState = oauthService.requestDeviceCode(clientId = activeClientId)
      } catch (e: Exception) {
        errorMessage = "No se pudo iniciar OAuth (${e.localizedMessage ?: "error de red"})."
      } finally {
        isRequestingCode = false
      }
    }
  }

  LaunchedEffect(configuredClientId) {
    if (configuredClientId.isNotBlank() && deviceCodeState == null && !isRequestingCode) {
      startDeviceFlow()
    }
  }

  LaunchedEffect(deviceCodeState) {
    val activeDevice = deviceCodeState ?: return@LaunchedEffect
    val activeClientId = configuredClientId.ifBlank { clientIdInput.trim() }
    if (activeClientId.isBlank()) return@LaunchedEffect

    var intervalSeconds = activeDevice.interval.coerceAtLeast(5)
    val deadlineMs = System.currentTimeMillis() + (activeDevice.expiresIn.coerceAtLeast(60) * 1000L)
    pollingStatus = "Esperando autorización en GitHub…"

    while (isActive && System.currentTimeMillis() < deadlineMs) {
      delay(intervalSeconds * 1000L)
      if (!isActive) break
      try {
        val tokenResponse = oauthService.pollAccessToken(
          clientId = activeClientId,
          deviceCode = activeDevice.deviceCode
        )
        val accessToken = tokenResponse.accessToken?.trim()
        if (!accessToken.isNullOrEmpty()) {
          onTokenReceived(accessToken)
          return@LaunchedEffect
        }
        when (tokenResponse.error) {
          "authorization_pending" -> {
            pollingStatus = "Esperando autorización en el navegador…"
          }
          "slow_down" -> {
            intervalSeconds += 5
            pollingStatus = "Esperando autorización (pausa ajustada a ${intervalSeconds}s)…"
          }
          "expired_token" -> {
            errorMessage = "El código expiró. Genera uno nuevo para continuar."
            pollingStatus = null
            deviceCodeState = null
            return@LaunchedEffect
          }
          "access_denied" -> {
            errorMessage = "Autorización cancelada en GitHub."
            pollingStatus = null
            deviceCodeState = null
            return@LaunchedEffect
          }
          else -> {
            errorMessage = tokenResponse.errorDescription
              ?: tokenResponse.error
              ?: "Error desconocido durante la autorización."
            pollingStatus = null
            deviceCodeState = null
            return@LaunchedEffect
          }
        }
      } catch (e: Exception) {
        pollingStatus = "Reintentando conexión con GitHub…"
      }
    }

    if (isActive && deviceCodeState != null) {
      errorMessage = "Tiempo de espera agotado. Intenta generar un nuevo código."
      pollingStatus = null
      deviceCodeState = null
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Conectar con GitHub")
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        val currentDevice = deviceCodeState
        if (currentDevice == null) {
          Text(
            text = "Inicia sesión de forma segura en el navegador usando GitHub Device Flow (sin secretos locales).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          if (configuredClientId.isBlank()) {
            Text(
              text = "Configura GITHUB_CLIENT_ID en Secrets o pega aquí el Client ID de tu GitHub OAuth App (Device Flow habilitado).",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
              value = clientIdInput,
              onValueChange = { clientIdInput = it },
              label = { Text("GitHub OAuth Client ID") },
              leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("oauth_client_id_input")
            )
          }

          Button(
            onClick = { startDeviceFlow() },
            enabled = !isRequestingCode && clientIdInput.isNotBlank(),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("oauth_request_code_button")
          ) {
            if (isRequestingCode) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
              )
              Spacer(modifier = Modifier.width(8.dp))
            }
            Text("Generar código de acceso")
          }
        } else {
          Text(
            text = "1. Copia este código de verificación\n2. Ábrelo en GitHub y autoriza GitPulse",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Card(
            colors = CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Text(
                text = currentDevice.userCode,
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("oauth_user_code")
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = currentDevice.verificationUri,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedButton(
              onClick = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("GitHub OAuth Code", currentDevice.userCode))
                Toast.makeText(context, "Código copiado", Toast.LENGTH_SHORT).show()
              },
              modifier = Modifier
                .weight(1f)
                .testTag("oauth_copy_code_button")
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Copiar")
            }

            Button(
              onClick = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("GitHub OAuth Code", currentDevice.userCode))
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(currentDevice.verificationUri))
                runCatching { context.startActivity(intent) }
              },
              modifier = Modifier
                .weight(1.3f)
                .testTag("oauth_open_browser_button")
            ) {
              Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Abrir GitHub")
            }
          }

          pollingStatus?.let { status ->
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.fillMaxWidth()
            ) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }

        errorMessage?.let { err ->
          Text(
            text = err,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
          )
        }
      }
    },
    confirmButton = {
      if (deviceCodeState != null) {
        TextButton(
          onClick = { startDeviceFlow() },
          modifier = Modifier.testTag("oauth_retry_button")
        ) {
          Text("Nuevo código")
        }
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("oauth_cancel_button")
      ) {
        Text("Cancelar")
      }
    }
  )
}
