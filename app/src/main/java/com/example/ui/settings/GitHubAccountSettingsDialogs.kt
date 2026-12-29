package com.example.ui.settings

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CreateSshKeyRequest
import com.example.data.model.EmailsPayloadRequest
import com.example.data.model.GitHubEmail
import com.example.data.model.GitHubGpgKey
import com.example.data.model.GitHubSshKey
import com.example.data.model.GitHubUser
import com.example.data.model.UpdateEmailVisibilityRequest
import com.example.data.model.UpdateProfileRequest
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.theme.GithubAmber
import com.example.ui.theme.GithubGreenLight
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun EditPublicProfileDialog(
  user: GitHubUser,
  apiService: GitHubApiService,
  onSaved: (GitHubUser) -> Unit,
  onDismiss: () -> Unit
) {
  var name by remember { mutableStateOf(user.name.orEmpty()) }
  var bio by remember { mutableStateOf(user.bio.orEmpty()) }
  var company by remember { mutableStateOf(user.company.orEmpty()) }
  var location by remember { mutableStateOf(user.location.orEmpty()) }
  var blog by remember { mutableStateOf(user.blog.orEmpty()) }
  var isSaving by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()

  AlertDialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    title = { Text(stringResource(R.string.edit_profile)) },
    text = {
      Column(
        modifier = Modifier
          .heightIn(max = 400.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Biografía") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Empresa") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Ubicación") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = blog, onValueChange = { blog = it }, label = { Text("Sitio web") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        enabled = !isSaving,
        onClick = {
          isSaving = true
          error = null
          scope.launch {
            try {
              val updated = apiService.updateAuthenticatedUser(
                UpdateProfileRequest(
                  name = name.trim(),
                  bio = bio.trim(),
                  company = company.trim(),
                  location = location.trim(),
                  blog = blog.trim()
                )
              )
              onSaved(updated)
              onDismiss()
            } catch (e: Exception) {
              error = GitHubFormatters.errorMessageSpanish(e)
            } finally {
              isSaving = false
            }
          }
        },
        modifier = Modifier.testTag("settings_save_profile_btn")
      ) {
        Text(if (isSaving) "Guardando…" else "Guardar")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancelar") }
    }
  )
}

@Composable
fun EmailsManagementDialog(
  apiService: GitHubApiService,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var emails by remember { mutableStateOf<List<GitHubEmail>>(emptyList()) }
  var isLoading by remember { mutableStateOf(true) }
  var error by remember { mutableStateOf<String?>(null) }
  var newEmail by remember { mutableStateOf("") }
  var isMutating by remember { mutableStateOf(false) }

  fun loadEmails() {
    isLoading = true
    error = null
    scope.launch {
      try {
        emails = apiService.getUserEmails()
      } catch (e: Exception) {
        error = GitHubFormatters.errorMessageSpanish(e) +
          "\n(Requiere permiso user:email en tu PAT)."
      } finally {
        isLoading = false
      }
    }
  }

  LaunchedEffect(Unit) { loadEmails() }

  val primaryEmail = emails.firstOrNull { it.primary }
  val isEmailPrivate = primaryEmail?.visibility.equals("private", ignoreCase = true)

  AlertDialog(
    onDismissRequest = { if (!isMutating) onDismiss() },
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.settings_emails))
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 420.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        when {
          isLoading -> Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(24.dp),
            contentAlignment = Alignment.Center
          ) { CircularProgressIndicator() }

          error != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { loadEmails() }) { Text(stringResource(R.string.retry)) }
          }

          else -> {
            if (primaryEmail != null) {
              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      "Mantener mi correo privado",
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.SemiBold
                    )
                    Text(
                      "Oculta tu correo principal en operaciones Git basadas en web.",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                  Switch(
                    checked = isEmailPrivate,
                    enabled = !isMutating,
                    onCheckedChange = { makePrivate ->
                      isMutating = true
                      scope.launch {
                        try {
                          val nextVis = if (makePrivate) "private" else "public"
                          emails = apiService.updateEmailVisibility(UpdateEmailVisibilityRequest(nextVis))
                          Toast.makeText(
                            context,
                            if (makePrivate) "Correo configurado como privado" else "Correo visible públicamente",
                            Toast.LENGTH_SHORT
                          ).show()
                        } catch (e: Exception) {
                          Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                        } finally {
                          isMutating = false
                        }
                      }
                    }
                  )
                }
              }
            }

            emails.forEach { item ->
              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = item.email,
                      style = MaterialTheme.typography.bodySmall,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                      if (item.primary) {
                        EmailBadge("Principal", MaterialTheme.colorScheme.primary)
                      }
                      EmailBadge(
                        if (item.verified) "Verificado" else "Sin verificar",
                        if (item.verified) GithubGreenLight else GithubAmber
                      )
                    }
                  }
                  if (!item.primary) {
                    IconButton(
                      enabled = !isMutating,
                      onClick = {
                        isMutating = true
                        scope.launch {
                          try {
                            val resp = apiService.deleteUserEmails(EmailsPayloadRequest(listOf(item.email)))
                            if (resp.isSuccessful) {
                              emails = emails.filterNot { it.email == item.email }
                              Toast.makeText(context, "Correo eliminado", Toast.LENGTH_SHORT).show()
                            } else {
                              Toast.makeText(context, "No se pudo eliminar (${resp.code()})", Toast.LENGTH_SHORT).show()
                            }
                          } catch (e: Exception) {
                            Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                          } finally {
                            isMutating = false
                          }
                        }
                      }
                    ) {
                      Icon(Icons.Default.Delete, contentDescription = "Eliminar correo", tint = MaterialTheme.colorScheme.error)
                    }
                  }
                }
              }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              OutlinedTextField(
                value = newEmail,
                onValueChange = { newEmail = it },
                label = { Text("Añadir correo") },
                singleLine = true,
                modifier = Modifier.weight(1f)
              )
              Button(
                enabled = !isMutating && newEmail.contains("@"),
                onClick = {
                  val clean = newEmail.trim()
                  isMutating = true
                  scope.launch {
                    try {
                      emails = apiService.addUserEmails(EmailsPayloadRequest(listOf(clean)))
                      newEmail = ""
                      Toast.makeText(context, "Correo añadido", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                      Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                    } finally {
                      isMutating = false
                    }
                  }
                }
              ) {
                Icon(Icons.Default.Add, contentDescription = "Añadir", modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss, enabled = !isMutating) { Text("Cerrar") }
    }
  )
}

@Composable
private fun EmailBadge(text: String, color: androidx.compose.ui.graphics.Color) {
  Surface(shape = CircleShape, color = color.copy(alpha = 0.18f)) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = color,
      fontWeight = FontWeight.Medium,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
    )
  }
}

@Composable
fun SshAndGpgKeysDialog(
  apiService: GitHubApiService,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var selectedTab by remember { mutableIntStateOf(0) }
  var sshKeys by remember { mutableStateOf<List<GitHubSshKey>>(emptyList()) }
  var gpgKeys by remember { mutableStateOf<List<GitHubGpgKey>>(emptyList()) }
  var isLoading by remember { mutableStateOf(true) }
  var error by remember { mutableStateOf<String?>(null) }
  var showAddSsh by remember { mutableStateOf(false) }
  var newKeyTitle by remember { mutableStateOf("") }
  var newKeyValue by remember { mutableStateOf("") }
  var isMutating by remember { mutableStateOf(false) }

  fun loadKeys() {
    isLoading = true
    error = null
    scope.launch {
      try {
        sshKeys = apiService.getUserSshKeys()
        gpgKeys = try {
          apiService.getUserGpgKeys()
        } catch (_: Exception) {
          emptyList()
        }
      } catch (e: Exception) {
        error = GitHubFormatters.errorMessageSpanish(e) +
          "\n(Requiere permiso read:public_key / admin:public_key en tu PAT)."
      } finally {
        isLoading = false
      }
    }
  }

  LaunchedEffect(Unit) { loadKeys() }

  AlertDialog(
    onDismissRequest = { if (!isMutating) onDismiss() },
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.VpnKey, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.settings_ssh_gpg))
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 440.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        SecondaryTabRow(selectedTabIndex = selectedTab) {
          Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("SSH (${sshKeys.size})") })
          Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("GPG (${gpgKeys.size})") })
        }

        when {
          isLoading -> Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(24.dp),
            contentAlignment = Alignment.Center
          ) { CircularProgressIndicator() }

          error != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { loadKeys() }) { Text(stringResource(R.string.retry)) }
          }

          selectedTab == 0 -> {
            if (sshKeys.isEmpty()) {
              Text("No tienes claves SSH registradas.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            sshKeys.forEach { key ->
              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(Icons.Default.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = key.title?.ifBlank { null } ?: "Clave SSH #${key.id}",
                      style = MaterialTheme.typography.bodySmall,
                      fontWeight = FontWeight.SemiBold
                    )
                    Text(
                      text = key.key.take(36) + "…",
                      fontFamily = JetBrainsMonoFontFamily,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                  IconButton(
                    enabled = !isMutating,
                    onClick = {
                      isMutating = true
                      scope.launch {
                        try {
                          val resp = apiService.deleteUserSshKey(key.id)
                          if (resp.isSuccessful) {
                            sshKeys = sshKeys.filterNot { it.id == key.id }
                            Toast.makeText(context, "Clave SSH eliminada", Toast.LENGTH_SHORT).show()
                          } else {
                            Toast.makeText(context, "Error (${resp.code()})", Toast.LENGTH_SHORT).show()
                          }
                        } catch (e: Exception) {
                          Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                        } finally {
                          isMutating = false
                        }
                      }
                    }
                  ) {
                    Icon(Icons.Default.Delete, contentDescription = "Eliminar clave SSH", tint = MaterialTheme.colorScheme.error)
                  }
                }
              }
            }

            if (showAddSsh) {
              OutlinedTextField(
                value = newKeyTitle,
                onValueChange = { newKeyTitle = it },
                label = { Text("Título (ej. Pixel / Portátil)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
              )
              OutlinedTextField(
                value = newKeyValue,
                onValueChange = { newKeyValue = it },
                label = { Text("Clave pública (ssh-ed25519 / ssh-rsa…)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { showAddSsh = false }, enabled = !isMutating) { Text("Cancelar") }
                Button(
                  enabled = !isMutating && newKeyTitle.isNotBlank() && newKeyValue.isNotBlank(),
                  onClick = {
                    isMutating = true
                    scope.launch {
                      try {
                        val created = apiService.createUserSshKey(
                          CreateSshKeyRequest(newKeyTitle.trim(), newKeyValue.trim())
                        )
                        sshKeys = listOf(created) + sshKeys
                        newKeyTitle = ""
                        newKeyValue = ""
                        showAddSsh = false
                        Toast.makeText(context, "Clave SSH añadida", Toast.LENGTH_SHORT).show()
                      } catch (e: Exception) {
                        Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                      } finally {
                        isMutating = false
                      }
                    }
                  }
                ) { Text("Guardar clave") }
              }
            } else {
              OutlinedButton(
                onClick = { showAddSsh = true },
                modifier = Modifier.fillMaxWidth()
              ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Añadir clave SSH")
              }
            }
          }

          else -> {
            if (gpgKeys.isEmpty()) {
              Text("No tienes claves GPG registradas.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            gpgKeys.forEach { gpg ->
              Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = GithubGreenLight, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = gpg.keyId,
                      fontFamily = JetBrainsMonoFontFamily,
                      style = MaterialTheme.typography.bodySmall,
                      fontWeight = FontWeight.SemiBold
                    )
                    val emailList = gpg.emails.joinToString(", ") { it.email }
                    if (emailList.isNotBlank()) {
                      Text(
                        text = emailList,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                    }
                  }
                  IconButton(
                    enabled = !isMutating,
                    onClick = {
                      isMutating = true
                      scope.launch {
                        try {
                          val resp = apiService.deleteUserGpgKey(gpg.id)
                          if (resp.isSuccessful) {
                            gpgKeys = gpgKeys.filterNot { it.id == gpg.id }
                            Toast.makeText(context, "Clave GPG eliminada", Toast.LENGTH_SHORT).show()
                          } else {
                            Toast.makeText(context, "Error (${resp.code()})", Toast.LENGTH_SHORT).show()
                          }
                        } catch (e: Exception) {
                          Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                        } finally {
                          isMutating = false
                        }
                      }
                    }
                  ) {
                    Icon(Icons.Default.Delete, contentDescription = "Eliminar clave GPG", tint = MaterialTheme.colorScheme.error)
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss, enabled = !isMutating) { Text("Cerrar") }
    }
  )
}

@Composable
fun BlockedUsersDialog(
  apiService: GitHubApiService,
  onUserClick: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var blocked by remember { mutableStateOf<List<GitHubUser>>(emptyList()) }
  var isLoading by remember { mutableStateOf(true) }
  var error by remember { mutableStateOf<String?>(null) }
  var usernameInput by remember { mutableStateOf("") }
  var isMutating by remember { mutableStateOf(false) }

  fun loadBlocked() {
    isLoading = true
    error = null
    scope.launch {
      try {
        blocked = apiService.getBlockedUsers()
      } catch (e: Exception) {
        error = GitHubFormatters.errorMessageSpanish(e) +
          "\n(Requiere permiso user en tu PAT)."
      } finally {
        isLoading = false
      }
    }
  }

  LaunchedEffect(Unit) { loadBlocked() }

  AlertDialog(
    onDismissRequest = { if (!isMutating) onDismiss() },
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.settings_blocked_users))
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 400.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedTextField(
            value = usernameInput,
            onValueChange = { usernameInput = it },
            label = { Text("Usuario (@login)") },
            singleLine = true,
            modifier = Modifier.weight(1f)
          )
          Button(
            enabled = !isMutating && usernameInput.isNotBlank(),
            onClick = {
              val clean = usernameInput.trim().removePrefix("@")
              isMutating = true
              scope.launch {
                try {
                  val resp = apiService.blockUser(clean)
                  if (resp.isSuccessful) {
                    usernameInput = ""
                    loadBlocked()
                    Toast.makeText(context, "@$clean bloqueado", Toast.LENGTH_SHORT).show()
                  } else {
                    Toast.makeText(context, "Error (${resp.code()})", Toast.LENGTH_SHORT).show()
                  }
                } catch (e: Exception) {
                  Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                } finally {
                  isMutating = false
                }
              }
            }
          ) { Text("Bloquear") }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        when {
          isLoading -> Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(20.dp),
            contentAlignment = Alignment.Center
          ) { CircularProgressIndicator() }

          error != null -> Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)

          blocked.isEmpty() -> Text(
            "No has bloqueado a ningún usuario.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          else -> blocked.forEach { user ->
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable {
                    onDismiss()
                    onUserClick(user.login)
                  }
                  .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                if (!user.avatarUrl.isNullOrEmpty()) {
                  AsyncImage(
                    model = user.avatarUrl,
                    contentDescription = user.login,
                    modifier = Modifier
                      .size(28.dp)
                      .clip(CircleShape)
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                  text = "@${user.login}",
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.weight(1f)
                )
                TextButton(
                  enabled = !isMutating,
                  onClick = {
                    isMutating = true
                    scope.launch {
                      try {
                        val resp = apiService.unblockUser(user.login)
                        if (resp.isSuccessful) {
                          blocked = blocked.filterNot { it.login == user.login }
                          Toast.makeText(context, "@${user.login} desbloqueado", Toast.LENGTH_SHORT).show()
                        }
                      } catch (e: Exception) {
                        Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
                      } finally {
                        isMutating = false
                      }
                    }
                  }
                ) { Text("Desbloquear") }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss, enabled = !isMutating) { Text("Cerrar") }
    }
  )
}
