package com.example.ui.settings

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.data.local.AppSnapshotCache
import com.example.data.local.BookmarkEntity
import com.example.data.local.BookmarksOfflineRepository
import com.example.data.local.CodeFontScale
import com.example.data.local.GitHubCacheManager
import com.example.data.local.ReadmeCache
import com.example.data.local.SettingsRepository
import com.example.data.local.StartTab
import com.example.data.local.ThemeMode
import com.example.data.model.GitHubUser
import com.example.data.model.RateLimitResources
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.notifications.NotificationsScheduler
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  apiService: GitHubApiService,
  settingsRepository: SettingsRepository,
  bookmarks: List<BookmarkEntity> = emptyList(),
  onRestoreBookmarks: (List<BookmarkEntity>) -> Unit = {},
  onUserClick: (String) -> Unit
) {
  val context = LocalContext.current
  val readmeCache = remember(context) { ReadmeCache(context) }
  val offlineRepo = remember(context) { BookmarksOfflineRepository(context) }
  val snapshotCache = remember(context) { AppSnapshotCache.getInstance(context) }

  val savedToken by settingsRepository.token.collectAsStateWithLifecycle()
  val savedAccounts by settingsRepository.savedAccounts.collectAsStateWithLifecycle()
  val themeMode by settingsRepository.themeMode.collectAsStateWithLifecycle()
  val startTab by settingsRepository.startTab.collectAsStateWithLifecycle()
  val codeFontScale by settingsRepository.codeFontScale.collectAsStateWithLifecycle()
  val codeWordWrap by settingsRepository.codeWordWrap.collectAsStateWithLifecycle()
  val inboxDefaultAll by settingsRepository.inboxDefaultAll.collectAsStateWithLifecycle()
  val alertsEnabled by settingsRepository.notificationsEnabled.collectAsStateWithLifecycle()
  val recentSearches by settingsRepository.recentSearches.collectAsStateWithLifecycle()
  val recentRepos by settingsRepository.recentRepos.collectAsStateWithLifecycle()

  var tokenInput by remember(savedToken) { mutableStateOf(savedToken) }
  var showToken by remember { mutableStateOf(false) }
  var showOAuthDialog by remember { mutableStateOf(false) }
  var isVerifying by remember { mutableStateOf(false) }
  var isCheckingAlerts by remember { mutableStateOf(false) }
  var connectedUser by remember { mutableStateOf<GitHubUser?>(null) }
  var oauthScopes by remember { mutableStateOf<String?>(null) }
  var rateLimits by remember { mutableStateOf<RateLimitResources?>(null) }
  var statusMessage by remember { mutableStateOf<String?>(null) }
  var isError by remember { mutableStateOf(false) }

  var cacheStats by remember { mutableStateOf(readmeCache.stats()) }
  var offlineStats by remember { mutableStateOf(offlineRepo.stats()) }
  var httpStats by remember { mutableStateOf(GitHubCacheManager.httpCacheStats(context)) }
  var imageStats by remember { mutableStateOf(GitHubCacheManager.imageCacheStats(context)) }
  var snapshotStats by remember { mutableStateOf(0 to 0L) }
  val coroutineScope = rememberCoroutineScope()
  var showEditProfileDialog by remember { mutableStateOf(false) }
  var showEmailsDialog by remember { mutableStateOf(false) }
  var showSshGpgDialog by remember { mutableStateOf(false) }
  var showBlockedUsersDialog by remember { mutableStateOf(false) }

  fun refreshCacheStats() {
    cacheStats = readmeCache.stats()
    offlineStats = offlineRepo.stats()
    httpStats = GitHubCacheManager.httpCacheStats(context)
    imageStats = GitHubCacheManager.imageCacheStats(context)
    coroutineScope.launch { snapshotStats = snapshotCache.stats() }
  }

  fun invalidateAccountCaches() {
    GitHubCacheManager.clearHttpCache(context)
    coroutineScope.launch { snapshotCache.clear() }
    // READMEs of private repositories must not survive a logout or account switch.
    readmeCache.clear()
    refreshCacheStats()
  }

  val exportBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json")
  ) { uri ->
    if (uri != null) {
      try {
        val json = settingsRepository.exportConfigJson(bookmarks)
        context.contentResolver.openOutputStream(uri)?.use { out ->
          out.write(json.toByteArray(Charsets.UTF_8))
        }
        Toast.makeText(context, "Respaldo exportado (${bookmarks.size} guardados)", Toast.LENGTH_SHORT).show()
      } catch (e: Exception) {
        Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
      }
    }
  }

  val importBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      try {
        val raw = context.contentResolver.openInputStream(uri)?.use {
          it.bufferedReader(Charsets.UTF_8).readText()
        }.orEmpty()
        val result = settingsRepository.importConfigJson(raw)
        if (result.bookmarks.isNotEmpty()) {
          onRestoreBookmarks(result.bookmarks)
        }
        Toast.makeText(
          context,
          "Importados ${result.appliedSettingsCount} ajustes y ${result.bookmarks.size} guardados",
          Toast.LENGTH_LONG
        ).show()
      } catch (_: Exception) {
        Toast.makeText(context, "El archivo JSON no es un respaldo válido de GitPulse", Toast.LENGTH_SHORT).show()
      }
    }
  }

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
        rateLimits = limits.resources
        if (settingsRepository.currentToken().isNotEmpty()) {
          val resp = apiService.getAuthenticatedUserResponse()
          if (resp.isSuccessful && resp.body() != null) {
            val me = resp.body()!!
            connectedUser = me
            oauthScopes = resp.headers()["X-OAuth-Scopes"]?.takeIf { it.isNotBlank() }
            settingsRepository.saveAccount("@${me.login}", settingsRepository.currentToken())
            statusMessage = "Conectado como @${me.login}"
          } else {
            throw IllegalStateException("Error HTTP ${resp.code()}")
          }
        } else {
          connectedUser = null
          oauthScopes = null
        }
      } catch (e: Exception) {
        connectedUser = null
        oauthScopes = null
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
      // Theme & Start Tab Card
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
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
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

          Spacer(modifier = Modifier.height(12.dp))
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          Spacer(modifier = Modifier.height(10.dp))

          Text(
            text = stringResource(R.string.settings_start_tab),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
          )
          Spacer(modifier = Modifier.height(6.dp))
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            listOf(
              StartTab.HOME to R.string.nav_home,
              StartTab.INBOX to R.string.nav_inbox,
              StartTab.EXPLORE to R.string.nav_explore
            ).forEach { (tab, labelRes) ->
              FilterChip(
                selected = startTab == tab,
                onClick = {
                  settingsRepository.setStartTab(tab)
                  Toast.makeText(context, "Se aplicará al abrir la app", Toast.LENGTH_SHORT).show()
                },
                label = { Text(stringResource(labelRes)) },
                modifier = Modifier.testTag("start_tab_${tab.key}")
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

          rateLimits?.let { res ->
            Spacer(modifier = Modifier.height(10.dp))
            res.core?.let { bucket ->
              Text(
                text = "Cuota Core: ${bucket.remaining} / ${bucket.limit} restantes",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            res.search?.let { searchBucket ->
              Text(
                text = "Cuota Búsqueda: ${searchBucket.remaining} / ${searchBucket.limit} por minuto",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
          oauthScopes?.let { scopes ->
            Text(
              text = "Permisos del token: $scopes",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary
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
              invalidateAccountCaches()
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

          Spacer(modifier = Modifier.height(8.dp))
          FilledTonalButton(
            onClick = { showOAuthDialog = true },
            enabled = !isVerifying,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("oauth_login_button")
          ) {
            Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.oauth_login_button))
          }

          if (savedToken.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
              onClick = {
                tokenInput = ""
                settingsRepository.clearToken()
                invalidateAccountCaches()
                connectedUser = null
                oauthScopes = null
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
                        invalidateAccountCaches()
                        tokenInput = acc.token
                        Toast.makeText(context, "Cambiado a ${acc.label}", Toast.LENGTH_SHORT).show()
                      }
                    },
                    label = { Text(acc.label) },
                    modifier = Modifier.weight(1f)
                  )
                  IconButton(
                    onClick = {
                      settingsRepository.removeAccount(acc.token)
                      if (isActive) invalidateAccountCaches()
                    }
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

      // GitHub Web Account Settings Card (Profile, Emails, SSH/GPG, Blocked users)
      if (connectedUser != null) {
        Card(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                Icons.Default.ManageAccounts,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.settings_account_github),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
              )
            }
            Spacer(modifier = Modifier.height(8.dp))

            SettingsNavRow(
              icon = Icons.Default.Edit,
              title = stringResource(R.string.edit_profile),
              subtitle = "Nombre, biografía, empresa, ubicación y web",
              testTag = "settings_edit_profile_row",
              onClick = { showEditProfileDialog = true }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsNavRow(
              icon = Icons.Default.Email,
              title = stringResource(R.string.settings_emails),
              subtitle = "Añadir/eliminar correos y privacidad del correo",
              testTag = "settings_emails_row",
              onClick = { showEmailsDialog = true }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsNavRow(
              icon = Icons.Default.VpnKey,
              title = stringResource(R.string.settings_ssh_gpg),
              subtitle = "Gestionar claves públicas SSH y GPG",
              testTag = "settings_ssh_gpg_row",
              onClick = { showSshGpgDialog = true }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsNavRow(
              icon = Icons.Default.Block,
              title = stringResource(R.string.settings_blocked_users),
              subtitle = "Ver, bloquear o desbloquear cuentas",
              testTag = "settings_blocked_users_row",
              onClick = { showBlockedUsersDialog = true }
            )
          }
        }
      }

      // Code Viewer & Editor Preferences Card
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.settings_code_prefs),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold
            )
          }
          Text(
            text = "Tamaño de texto del código",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            listOf(
              CodeFontScale.COMPACT to "Compacto",
              CodeFontScale.NORMAL to "Normal",
              CodeFontScale.LARGE to "Grande"
            ).forEach { (scale, label) ->
              FilterChip(
                selected = codeFontScale == scale,
                onClick = { settingsRepository.setCodeFontScale(scale) },
                label = { Text(label) },
                modifier = Modifier.testTag("code_font_${scale.key}")
              )
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Ajuste de línea automático",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
              )
              Text(
                text = "Envuelve líneas largas en lugar de desplazarte en horizontal",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Switch(
              checked = codeWordWrap,
              onCheckedChange = { settingsRepository.setCodeWordWrap(it) },
              modifier = Modifier.testTag("code_word_wrap_switch")
            )
          }
        }
      }

      // Background Notifications Alerts & Inbox Preferences Card
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Mostrar leídas por defecto",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
              )
              Text(
                text = "Incluye hilos ya leídos al abrir el Buzón",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Switch(
              checked = inboxDefaultAll,
              onCheckedChange = { settingsRepository.setInboxDefaultAll(it) },
              modifier = Modifier.testTag("inbox_default_all_switch")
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
              modifier = Modifier
                .fillMaxWidth()
                .testTag("check_alerts_now_btn")
            ) {
              Text(if (isCheckingAlerts) "Comprobando…" else "Comprobar ahora")
            }
          }
        }
      }

      // Local Storage & Cache Card
      Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.settings_storage_cache),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold
            )
          }
          val totalCachedFiles = cacheStats.first + offlineStats.first + httpStats.first + imageStats.first + snapshotStats.first
          Text(
            text = "Caché HTTP de red: ${httpStats.first} archivos (${GitHubFormatters.formatBytes(httpStats.second)})\n" +
              "Caché de datos y archivos: ${snapshotStats.first} entradas (${GitHubFormatters.formatBytes(snapshotStats.second)})\n" +
              "Caché de imágenes: ${imageStats.first} archivos (${GitHubFormatters.formatBytes(imageStats.second)})\n" +
              "READMEs offline: ${cacheStats.first} archivos (${GitHubFormatters.formatBytes(cacheStats.second)})\n" +
              "Árboles offline de guardados: ${offlineStats.first} repos (${GitHubFormatters.formatBytes(offlineStats.second)})\n" +
              "Historial reciente: ${recentRepos.size} repos · ${recentSearches.size} búsquedas",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedButton(
              enabled = totalCachedFiles > 0,
              onClick = {
                coroutineScope.launch {
                  val removed = GitHubCacheManager.clearAllCaches(context)
                  refreshCacheStats()
                  Toast.makeText(context, "$removed archivos eliminados de caché", Toast.LENGTH_SHORT).show()
                }
              },
              modifier = Modifier
                .weight(1f)
                .testTag("clear_readme_cache_btn")
            ) {
              Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Vaciar caché", maxLines = 1)
            }
            OutlinedButton(
              enabled = recentRepos.isNotEmpty() || recentSearches.isNotEmpty(),
              onClick = {
                settingsRepository.clearRecentRepos()
                settingsRepository.clearRecentSearches()
                Toast.makeText(context, "Historial limpio", Toast.LENGTH_SHORT).show()
              },
              modifier = Modifier
                .weight(1f)
                .testTag("clear_history_btn")
            ) {
              Text("Limpiar historial", maxLines = 1)
            }
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          Text(
            text = "Respaldo portable (ajustes, historial y repos guardados sin exponer tokens)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedButton(
              onClick = { exportBackupLauncher.launch("gitpulse-backup.json") },
              modifier = Modifier
                .weight(1f)
                .testTag("export_backup_btn")
            ) {
              Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(stringResource(R.string.export_backup), maxLines = 1)
            }
            OutlinedButton(
              onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/plain")) },
              modifier = Modifier
                .weight(1f)
                .testTag("import_backup_btn")
            ) {
              Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text(stringResource(R.string.import_backup), maxLines = 1)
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
            text = "Versión 1.2.0",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }
    }
  }

  val currentUser = connectedUser
  if (showEditProfileDialog && currentUser != null) {
    EditPublicProfileDialog(
      user = currentUser,
      apiService = apiService,
      onSaved = { updated ->
        connectedUser = updated
        Toast.makeText(context, "Perfil actualizado", Toast.LENGTH_SHORT).show()
      },
      onDismiss = { showEditProfileDialog = false }
    )
  }

  if (showEmailsDialog) {
    EmailsManagementDialog(
      apiService = apiService,
      onDismiss = { showEmailsDialog = false }
    )
  }

  if (showSshGpgDialog) {
    SshAndGpgKeysDialog(
      apiService = apiService,
      onDismiss = { showSshGpgDialog = false }
    )
  }

  if (showBlockedUsersDialog) {
    BlockedUsersDialog(
      apiService = apiService,
      onUserClick = onUserClick,
      onDismiss = { showBlockedUsersDialog = false }
    )
  }

  if (showOAuthDialog) {
    GitHubOAuthDialog(
      settingsRepository = settingsRepository,
      onTokenReceived = { token ->
        tokenInput = token
        settingsRepository.saveToken(token)
        invalidateAccountCaches()
        refreshQuotaAndUser()
        showOAuthDialog = false
        Toast.makeText(context, "Sesión OAuth conectada", Toast.LENGTH_SHORT).show()
      },
      onDismiss = { showOAuthDialog = false }
    )
  }
}

@Composable
private fun SettingsNavRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  testTag: String,
  onClick: () -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.small)
      .clickable(onClick = onClick)
      .padding(vertical = 10.dp, horizontal = 4.dp)
      .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

