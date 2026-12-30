package com.example.ui.user

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Share
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AppSnapshotCache
import com.example.data.local.CachedUserProfileBundle
import com.example.data.local.SettingsRepository
import com.example.data.model.ContributionCalendar
import com.example.data.model.GitHubProjectV2
import com.example.data.model.GitHubRepo
import com.example.data.model.GitHubUser
import com.example.data.model.GraphQLRequest
import com.example.data.model.UpdateProfileRequest
import com.example.data.remote.GitHubApiService
import com.example.data.util.GitHubFormatters
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.RepoItemCard
import com.example.ui.components.UserItemCard
import com.example.ui.home.ProjectBoardSheet
import kotlinx.coroutines.launch

private enum class SocialListMode { FOLLOWERS, FOLLOWING }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileScreen(
  username: String,
  apiService: GitHubApiService,
  settingsRepository: SettingsRepository? = null,
  bookmarkedIds: Set<Long>,
  onToggleBookmark: (GitHubRepo) -> Unit,
  onRepoClick: (String, String) -> Unit,
  onUserClick: (String) -> Unit = {},
  onBackClick: () -> Unit
) {
  val token = settingsRepository?.token?.collectAsStateWithLifecycle()?.value.orEmpty()
  val hasToken = token.isNotBlank()

  var user by remember { mutableStateOf<GitHubUser?>(null) }
  var userRepos by remember { mutableStateOf<List<GitHubRepo>>(emptyList()) }
  var orgMembers by remember { mutableStateOf<List<GitHubUser>>(emptyList()) }
  var orgProjects by remember { mutableStateOf<List<GitHubProjectV2>>(emptyList()) }
  var selectedOrgProject by remember { mutableStateOf<GitHubProjectV2?>(null) }
  var calendar by remember { mutableStateOf<ContributionCalendar?>(null) }
  var isFollowing by remember { mutableStateOf(false) }
  var isOwnProfile by remember { mutableStateOf(false) }
  var showEditProfileDialog by remember { mutableStateOf(false) }
  var isTogglingFollow by remember { mutableStateOf(false) }
  var socialSheetMode by remember { mutableStateOf<SocialListMode?>(null) }
  var isLoading by remember { mutableStateOf(true) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  val context = LocalContext.current
  val snapshotCache = remember(context) { AppSnapshotCache.getInstance(context) }
  val scope = rememberCoroutineScope()
  val profileCacheKey = "user:bundle:${username.lowercase()}"

  fun persistProfileBundle() {
    val u = user ?: return
    val bundle = CachedUserProfileBundle(
      user = u,
      repos = userRepos,
      orgMembers = orgMembers,
      orgProjects = orgProjects,
      calendar = calendar,
      isFollowing = isFollowing,
      isOwnProfile = isOwnProfile
    )
    scope.launch {
      snapshotCache.save(profileCacheKey, bundle, CachedUserProfileBundle::class.java)
    }
  }

  fun loadProfile(forceRefresh: Boolean = false) {
    errorMessage = null
    scope.launch {
      val cached = if (!forceRefresh) {
        snapshotCache.load(profileCacheKey, CachedUserProfileBundle::class.java, freshTtlMs = 5L * 60_000L)
      } else null
      if (cached != null) {
        val b = cached.value
        user = b.user
        userRepos = b.repos
        orgMembers = b.orgMembers
        orgProjects = b.orgProjects
        calendar = b.calendar
        isFollowing = b.isFollowing
        isOwnProfile = b.isOwnProfile
        isLoading = false
        if (cached.isFresh) return@launch
      } else {
        isLoading = true
        orgMembers = emptyList()
        orgProjects = emptyList()
      }
      try {
        val loadedUser = apiService.getUser(username)
        user = loadedUser
        val isOrg = loadedUser.type.equals("Organization", ignoreCase = true)
        val loadedRepos = if (isOrg) {
          try {
            apiService.getOrgRepos(username)
          } catch (_: Exception) {
            apiService.getUserRepos(username)
          }
        } else {
          apiService.getUserRepos(username)
        }
        userRepos = loadedRepos
        var loadedMembers = emptyList<GitHubUser>()
        var loadedProjects = emptyList<GitHubProjectV2>()
        var loadedCalendar: ContributionCalendar? = null
        var loadedIsFollowing = isFollowing
        var loadedIsOwn = false

        if (isOrg) {
          try {
            loadedMembers = apiService.getOrgPublicMembers(username, perPage = 24)
            orgMembers = loadedMembers
          } catch (_: Exception) { }
          if (hasToken) {
            try {
              val safeOrg = username.replace("\"", "")
              val orgProjQ = """
                query {
                  organization(login: "$safeOrg") {
                    projectsV2(first: 15, orderBy: {field: UPDATED_AT, direction: DESC}) {
                      nodes {
                        id number title url shortDescription closed public updatedAt
                        items { totalCount }
                      }
                    }
                  }
                }
              """.trimIndent()
              loadedProjects = apiService.executeGraphQL(GraphQLRequest(orgProjQ))
                .data?.organization?.projectsV2?.nodes.orEmpty().filterNotNull()
              orgProjects = loadedProjects
            } catch (_: Exception) { }
          }
        } else if (hasToken) {
          try {
            val me = apiService.getAuthenticatedUser()
            loadedIsOwn = me.login.equals(username, ignoreCase = true)
            isOwnProfile = loadedIsOwn
          } catch (_: Exception) {
            loadedIsOwn = false
            isOwnProfile = false
          }
          if (!loadedIsOwn) {
            try {
              loadedIsFollowing = apiService.isFollowingUser(username).isSuccessful
              isFollowing = loadedIsFollowing
            } catch (_: Exception) { }
          }
          try {
            val safeLogin = username.replace("\"", "")
            val gql = """
              query {
                user(login: "$safeLogin") {
                  contributionsCollection {
                    contributionCalendar {
                      totalContributions
                      weeks {
                        contributionDays {
                          date
                          contributionCount
                          color
                        }
                      }
                    }
                  }
                }
              }
            """.trimIndent()
            loadedCalendar = apiService.executeGraphQL(GraphQLRequest(gql))
              .data?.user?.contributionsCollection?.contributionCalendar
            calendar = loadedCalendar
          } catch (_: Exception) { }
        }
        snapshotCache.save(
          profileCacheKey,
          CachedUserProfileBundle(
            user = loadedUser,
            repos = loadedRepos,
            orgMembers = loadedMembers,
            orgProjects = loadedProjects,
            calendar = loadedCalendar,
            isFollowing = loadedIsFollowing,
            isOwnProfile = loadedIsOwn
          ),
          CachedUserProfileBundle::class.java
        )
      } catch (e: Exception) {
        if (cached == null) {
          errorMessage = GitHubFormatters.errorMessageSpanish(e)
        }
      } finally {
        isLoading = false
      }
    }
  }

  fun toggleFollow() {
    val u = user ?: return
    if (isTogglingFollow) return
    isTogglingFollow = true
    scope.launch {
      try {
        val resp = if (isFollowing) apiService.unfollowUser(username) else apiService.followUser(username)
        if (resp.isSuccessful) {
          val next = !isFollowing
          isFollowing = next
          user = u.copy(followers = ((u.followers ?: 0) + if (next) 1 else -1).coerceAtLeast(0))
          persistProfileBundle()
          Toast.makeText(
            context,
            if (next) "Ahora sigues a @$username" else "Dejaste de seguir a @$username",
            Toast.LENGTH_SHORT
          ).show()
        } else {
          Toast.makeText(context, "No se pudo actualizar (${resp.code()})", Toast.LENGTH_SHORT).show()
        }
      } catch (e: Exception) {
        Toast.makeText(context, GitHubFormatters.errorMessageSpanish(e), Toast.LENGTH_SHORT).show()
      } finally {
        isTogglingFollow = false
      }
    }
  }

  LaunchedEffect(username, hasToken) { loadProfile() }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("@$username") },
        navigationIcon = {
          IconButton(onClick = onBackClick, modifier = Modifier.testTag("user_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
          }
        },
        actions = {
          user?.htmlUrl?.let { url ->
            IconButton(
              onClick = {
                val share = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_TEXT, "@$username en GitHub: $url")
                }
                context.startActivity(Intent.createChooser(share, "@$username"))
              }
            ) {
              Icon(Icons.Default.Share, contentDescription = stringResource(R.string.share))
            }
            IconButton(
              onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
              }
            ) {
              Icon(Icons.Default.OpenInBrowser, contentDescription = stringResource(R.string.open_in_browser))
            }
          }
        }
      )
    }
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
    ) {
      when {
        isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        errorMessage != null -> ErrorStateView(
          message = errorMessage.orEmpty(),
          onRetry = { loadProfile(forceRefresh = true) },
          modifier = Modifier.align(Alignment.Center)
        )
        user != null -> {
          val u = user!!
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 20.dp)
          ) {
            item {
              Card(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                  horizontalAlignment = Alignment.CenterHorizontally
                ) {
                  if (!u.avatarUrl.isNullOrEmpty()) {
                    AsyncImage(
                      model = u.avatarUrl,
                      contentDescription = u.login,
                      modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                  }

                  Text(
                    text = u.name?.takeIf { it.isNotBlank() } ?: u.login,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                  )
                  Text(
                    text = "@${u.login}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                  )

                  if (!u.bio.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                      text = u.bio,
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      textAlign = TextAlign.Center
                    )
                  }

                  if (hasToken) {
                    Spacer(modifier = Modifier.height(12.dp))
                    if (isOwnProfile) {
                      OutlinedButton(
                        onClick = { showEditProfileDialog = true },
                        modifier = Modifier.testTag("edit_profile_btn")
                      ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.edit_profile))
                      }
                    } else if (isFollowing) {
                      OutlinedButton(
                        onClick = { toggleFollow() },
                        enabled = !isTogglingFollow,
                        modifier = Modifier.testTag("follow_toggle_btn")
                      ) {
                        Text(stringResource(R.string.following))
                      }
                    } else {
                      Button(
                        onClick = { toggleFollow() },
                        enabled = !isTogglingFollow,
                        modifier = Modifier.testTag("follow_toggle_btn")
                      ) {
                        Text(stringResource(R.string.follow))
                      }
                    }
                  }

                  Spacer(modifier = Modifier.height(14.dp))
                  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                  Spacer(modifier = Modifier.height(14.dp))

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                  ) {
                    ProfileCounter(
                      value = GitHubFormatters.formatCount(u.followers ?: 0),
                      label = "Seguidores",
                      onClick = { socialSheetMode = SocialListMode.FOLLOWERS }
                    )
                    ProfileCounter(
                      value = GitHubFormatters.formatCount(u.following ?: 0),
                      label = "Siguiendo",
                      onClick = { socialSheetMode = SocialListMode.FOLLOWING }
                    )
                    ProfileCounter(
                      value = GitHubFormatters.formatCount(u.publicRepos ?: 0),
                      label = "Repos",
                      onClick = null
                    )
                  }

                  if (!u.company.isNullOrBlank() || !u.location.isNullOrBlank() || !u.blog.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(
                      modifier = Modifier.fillMaxWidth(),
                      verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                      u.company?.takeIf { it.isNotBlank() }?.let { ProfileMetaRow(Icons.Default.Business, it) }
                      u.location?.takeIf { it.isNotBlank() }?.let { ProfileMetaRow(Icons.Default.LocationOn, it) }
                      u.blog?.takeIf { it.isNotBlank() }?.let { ProfileMetaRow(Icons.Default.Link, it) }
                    }
                  }
                }
              }
            }

            // Contributions Heatmap (GraphQL)
            calendar?.let { cal ->
              item {
                ContributionsHeatmapCard(
                  calendar = cal,
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                )
              }
            }

            // Organization Public Members
            if (orgMembers.isNotEmpty()) {
              item {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                  Text(
                    text = "${stringResource(R.string.org_members)} (${orgMembers.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                  )
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .horizontalScroll(rememberScrollState())
                      .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                  ) {
                    orgMembers.forEach { member ->
                      Card(
                        modifier = Modifier
                          .clip(MaterialTheme.shapes.medium)
                          .clickable { onUserClick(member.login) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                      ) {
                        Row(
                          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                          if (!member.avatarUrl.isNullOrEmpty()) {
                            AsyncImage(
                              model = member.avatarUrl,
                              contentDescription = member.login,
                              modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                            )
                          }
                          Text(
                            text = "@${member.login}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium
                          )
                        }
                      }
                    }
                  }
                }
              }
            }

            // Organization Projects v2
            if (orgProjects.isNotEmpty()) {
              item {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Text(
                    text = "${stringResource(R.string.org_projects)} (${orgProjects.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                  )
                  orgProjects.take(6).forEach { proj ->
                    Card(
                      modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { selectedOrgProject = proj },
                      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                          Text(proj.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                          Text(
                            text = "#${proj.number} · ${proj.items?.totalCount ?: 0} elementos",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                          )
                        }
                        Text(
                          text = "Abrir tablero",
                          style = MaterialTheme.typography.labelMedium,
                          color = MaterialTheme.colorScheme.primary
                        )
                      }
                    }
                  }
                }
              }
            }

            item {
              Text(
                text = "Repositorios públicos (${userRepos.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
              )
            }

            items(userRepos, key = { it.id }) { repo ->
              RepoItemCard(
                repo = repo,
                isBookmarked = bookmarkedIds.contains(repo.id),
                onRepoClick = { onRepoClick(repo.owner.login, repo.name) },
                onBookmarkClick = { onToggleBookmark(repo) }
              )
            }
          }
        }
      }
    }
  }

  socialSheetMode?.let { mode ->
    SocialUsersSheet(
      username = username,
      mode = mode,
      apiService = apiService,
      onUserClick = { login ->
        socialSheetMode = null
        onUserClick(login)
      },
      onDismiss = { socialSheetMode = null }
    )
  }

  val currentProfile = user
  if (showEditProfileDialog && currentProfile != null) {
    EditProfileDialog(
      user = currentProfile,
      apiService = apiService,
      onSaved = { updated ->
        user = updated
        persistProfileBundle()
        Toast.makeText(context, "Perfil actualizado", Toast.LENGTH_SHORT).show()
      },
      onDismiss = { showEditProfileDialog = false }
    )
  }

  selectedOrgProject?.let { proj ->
    ProjectBoardSheet(
      project = proj,
      apiService = apiService,
      onOpenRepo = onRepoClick,
      onDismiss = { selectedOrgProject = null }
    )
  }
}

@Composable
private fun EditProfileDialog(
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
        modifier = Modifier.verticalScroll(rememberScrollState()),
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
        modifier = Modifier.testTag("save_profile_btn")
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
private fun ContributionsHeatmapCard(
  calendar: ContributionCalendar,
  modifier: Modifier = Modifier
) {
  val recentWeeks = remember(calendar) { calendar.weeks.takeLast(26) }
  val scrollState = rememberScrollState(initial = Int.MAX_VALUE)

  Card(
    modifier = modifier,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = stringResource(R.string.contributions_title),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold
        )
        Text(
          text = "${calendar.totalContributions} este año",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary
        )
      }
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(scrollState),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
      ) {
        recentWeeks.forEach { week ->
          Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            week.contributionDays.forEach { day ->
              val color = when {
                day.contributionCount == 0 -> MaterialTheme.colorScheme.surfaceVariant
                day.contributionCount <= 2 -> Color(0xFF0E4429)
                day.contributionCount <= 5 -> Color(0xFF006D32)
                day.contributionCount <= 9 -> Color(0xFF26A641)
                else -> Color(0xFF39D353)
              }
              Box(
                modifier = Modifier
                  .size(11.dp)
                  .clip(RoundedCornerShape(2.dp))
                  .background(color)
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SocialUsersSheet(
  username: String,
  mode: SocialListMode,
  apiService: GitHubApiService,
  onUserClick: (String) -> Unit,
  onDismiss: () -> Unit
) {
  var list by remember(username, mode) { mutableStateOf<List<GitHubUser>>(emptyList()) }
  var isLoading by remember(username, mode) { mutableStateOf(true) }
  var errorMsg by remember(username, mode) { mutableStateOf<String?>(null) }

  LaunchedEffect(username, mode) {
    isLoading = true
    errorMsg = null
    try {
      list = if (mode == SocialListMode.FOLLOWERS) {
        apiService.getUserFollowers(username)
      } else {
        apiService.getUserFollowing(username)
      }
    } catch (e: Exception) {
      errorMsg = GitHubFormatters.errorMessageSpanish(e)
    } finally {
      isLoading = false
    }
  }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 20.dp)
    ) {
      Text(
        text = "${if (mode == SocialListMode.FOLLOWERS) "Seguidores" else "Siguiendo"} de @$username",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
      )
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 200.dp, max = 420.dp)
      ) {
        when {
          isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
          errorMsg != null -> Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error, modifier = Modifier.align(Alignment.Center).padding(16.dp))
          list.isEmpty() -> EmptyStateView(
            icon = Icons.Default.Business,
            title = "Sin usuarios",
            subtitle = "No hay perfiles en esta lista.",
            modifier = Modifier.align(Alignment.Center)
          )
          else -> LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
            items(list, key = { it.id }) { u ->
              UserItemCard(user = u, onUserClick = { onUserClick(u.login) })
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ProfileCounter(
  value: String,
  label: String,
  onClick: (() -> Unit)?
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier
      .clip(MaterialTheme.shapes.small)
      .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
      .padding(horizontal = 10.dp, vertical = 4.dp)
  ) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurface
    )
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
}

@Composable
private fun ProfileMetaRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  text: String
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(16.dp)
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = text,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurface
    )
  }
}
