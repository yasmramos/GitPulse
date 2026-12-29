package com.example.ui.settings

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.SettingsRepository
import com.example.data.local.ThemeMode
import com.example.data.model.GitHubUser
import com.example.data.model.RateLimitBucket
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.notifications.NotificationsScheduler
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  apiService: GitHubApiService,
  settingsRepository: SettingsRepository,
  onUserClick: (String) -> Unit
) {
  val context = LocalContext.current
  val savedToken by settingsRepository.token.collectAsStateWithLifecycle()
  val savedAccounts by settingsRepository.savedAccounts.collectAsStateWithLifecycle()
  val themeMode by settingsRepository.themeMode.collectAsStateWithLifecycle()
  val alertsEnabled by settingsRepository.notificationsEnabled.collectAsStateWithLifecycle()

  var tokenInput by remember(savedToken) { mutableStateOf(savedToken) }
  var showToken by remember { mutableStateOf(false) }
  var isVerifying by remember { mutableStateOf(false) }
  var isCheckingAlerts by remember { mutableStateOf(false) }
  var connectedUser by remember { mutableStateOf<GitHubUser?>(null) }
  var rateLimit by remember { mutableStateOf<RateLimitBucket?>(null) }
  var statusMessage by remember { mutableStateOf<String?>(null) }
  var isError by remember { mutableStateOf(false) }
  val coroutineScope = rememberCoroutineScope()

  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      settingsRepository.setNotificationsEnabled(true)
      NotificationsScheduler.schedule(context)
      Toast.makeText(context, "Alertas periódicas activadas", Toast.LENGTH_SHORT).show()
    } else {
      settingsRepository.setNotificationsEnabled(false)
      Toast.makeText(context, "Permiso de notificaciones denegado", Toast.LENGTH_SHORT).show()
    }
  }

  fun refreshQuotaAndUser() {
    coroutineScope.launch {
      isVerifying = true
      statusMessage = null
      isError = false
      try {
        val limits = apiService.getRateLimit()
        rateLimit = limits.resources?.core
        if (settingsRepository.currentToken().isNotEmpty()) {
          val me = apiService.getAuthenticatedUser()
          connectedUser = me
          settingsRepository.saveAccount("@${me.login}", settingsRepository.currentToken())
          statusMessage = "Conectado como @${me.login}"
        } else {
          connectedUser = null
        }
      } catch (e: Exception) {
        connectedUser = null
        isError = true
        statusMessage = GitHubFormatters.errorMessageSpanish(e)
      } finally {
        isVerifying = false
      }
    }
  }

  LaunchedEffect(savedToken) {
    refreshQuotaAndUser()
  }

  Column(modifier = Modifier.fillMaxSize()) {
    TopAppBar(
      title = { Text(stringResource(R.string.settings_title)) }
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      // Theme Selector Card
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text(
            text = stringResource(R.string.settings_theme_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
          )
          Spacer(modifier = Modifier.height(10.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            listOf(
              Triple(ThemeMode.DARK, R.string.theme_dark, Icons.Outlined.DarkMode),
              Triple(ThemeMode.LIGHT, R.string.theme_light, Icons.Outlined.LightMode),
              Triple(ThemeMode.SYSTEM, R.string.theme_system, Icons.Outlined.SettingsBrightness)
            ).forEach { (mode, labelRes, icon) ->
              FilterChip(
                selected = themeMode == mode,
                onClick = { settingsRepository.setThemeMode(mode) },
                leadingIcon = {
                  Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text(stringResource(labelRes)) },
                modifier = Modifier.testTag("theme_chip_${mode.key}")
              )
            }
          }
        }
      }

      // GitHub PAT Card
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              Icons.Default.Key,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.settings_pat_title),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = stringResource(R.string.settings_pat_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          connectedUser?.let { me ->
            Spacer(modifier = Modifier.height(12.dp))
            Card(
              onClick = { onUserClick(me.login) },
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                if (!me.avatarUrl.isNullOrEmpty()) {
                  AsyncImage(
                    model = me.avatarUrl,
                    contentDescription = me.login,
                    modifier = Modifier
                      .size(40.dp)
                      .clip(CircleShape)
                  )
                  Spacer(modifier = Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = me.name ?: me.login,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                  )
                  Text(
                    text = "@${me.login} · Ver perfil",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                  )
                }
                Icon(
                  Icons.Default.CheckCircle,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary
                )
              }
            }
          }

          rateLimit?.let { bucket ->
            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = "Cuota de API: ${bucket.remaining} / ${bucket.limit} peticiones restantes",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          Spacer(modifier = Modifier.height(12.dp))
          OutlinedTextField(
            value = tokenInput,
            onValueChange = { tokenInput = it },
            label = { Text("ghp_… / github_pat_…") },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { showToken = !showToken }) {
                Icon(
                  imageVector = if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                  contentDescription = if (showToken) "Ocultar token" else "Mostrar token"
                )
              }
            },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("pat_input")
          )

          Spacer(modifier = Modifier.height(12.dp))
          Button(
            onClick = {
              settingsRepository.saveToken(tokenInput)
              refreshQuotaAndUser()
            },
            enabled = !isVerifying && tokenInput.isNotBlank(),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("save_pat_button")
          ) {
            if (isVerifying) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
              )
              Spacer(modifier = Modifier.width(8.dp))
            }
            Text(stringResource(R.string.settings_save_verify))
          }

          if (savedToken.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
              onClick = {
                tokenInput = ""
                settingsRepository.clearToken()
                connectedUser = null
                refreshQuotaAndUser()
              },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("clear_pat_button")
            ) {
              Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.settings_disconnect))
            }
          }

          statusMessage?.let { msg ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = msg,
              style = MaterialTheme.typography.bodySmall,
              color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
            )
          }

          if (savedAccounts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = stringResource(R.string.saved_accounts),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              savedAccounts.forEach { acc ->
                val isActive = acc.token == savedToken
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  FilterChip(
                    selected = isActive,
                    onClick = {
                      if (!isActive) {
                        settingsRepository.switchAccount(acc)
                        tokenInput = acc.token
                        Toast.makeText(context, "Cambiado a ${acc.label}", Toast.LENGTH_SHORT).show()
                      }
                    },
                    label = { Text(acc.label) },
                    modifier = Modifier.weight(1f)
                  )
                  IconButton(
                    onClick = { settingsRepository.removeAccount(acc.token) }
                  ) {
                    Icon(
                      Icons.Default.Delete,
                      contentDescription = "Quitar cuenta ${acc.label}",
                      modifier = Modifier.size(18.dp),
                      tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                }
              }
            }
          }
        }
      }

      // Background Notifications Alerts Card
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(
                Icons.Default.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
              )
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text(
                  text = stringResource(R.string.settings_alerts_title),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold
                )
                Text(
                  text = "Revisa cada 15 min si hay notificaciones sin leer",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
            Switch(
              checked = alertsEnabled,
              onCheckedChange = { enable ->
                if (!enable) {
                  settingsRepository.setNotificationsEnabled(false)
                  NotificationsScheduler.cancel(context)
                } else if (savedToken.isBlank()) {
                  Toast.makeText(context, "Conecta primero tu token de GitHub", Toast.LENGTH_SHORT).show()
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationsScheduler.hasPermission(context)) {
                  notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                  settingsRepository.setNotificationsEnabled(true)
                  NotificationsScheduler.schedule(context)
                  Toast.makeText(context, "Alertas periódicas activadas", Toast.LENGTH_SHORT).show()
                }
              },
              modifier = Modifier.testTag("bg_alerts_switch")
            )
          }
          if (savedToken.isNotBlank()) {
            OutlinedButton(
              onClick = {
                if (isCheckingAlerts) return@OutlinedButton
                isCheckingAlerts = true
                coroutineScope.launch {
                  try {
                    val count = NotificationsScheduler.checkOnce(context, forceNotifyIfUnread = true)
                    Toast.makeText(
                      context,
                      if (count > 0) "Tienes $count sin leer" else "No hay notificaciones sin leer",
                      Toast.LENGTH_SHORT
                    ).show()
                  } catch (e: Exception) {
                    Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                  } finally {
                    isCheckingAlerts = false
                  }
                }
              },
              enabled = !isCheckingAlerts,
              modifier = Modifier.fillMaxWidth().testTag("check_alerts_now_btn")
            ) {
              Text(if (isCheckingAlerts) "Comprobando…" else "Comprobar ahora")
            }
          }
        }
      }

      // About Card
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text(
            text = "Acerca de GitPulse",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "Cliente de GitHub para Android con explorador de código, issues y PRs, visor de README en Markdown, marcadores sin conexión con Room y autenticación opcional con token personal.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Spacer(modifier = Modifier.height(10.dp))
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = "Versión 1.1.0",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }
  }
}
