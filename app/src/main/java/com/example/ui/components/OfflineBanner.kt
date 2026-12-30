package com.example.ui.components

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.GitHubCacheManager

@Composable
fun rememberIsOnline(): Boolean {
  val context = LocalContext.current
  var isOnline by remember(context) {
    mutableStateOf(GitHubCacheManager.isNetworkConnected(context))
  }
  DisposableEffect(context) {
    val connectivityManager = context.getSystemService(ConnectivityManager::class.java)
    val callback = object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        isOnline = GitHubCacheManager.isNetworkConnected(context)
      }

      override fun onLost(network: Network) {
        isOnline = GitHubCacheManager.isNetworkConnected(context)
      }

      override fun onCapabilitiesChanged(network: Network, networkCapabilities: android.net.NetworkCapabilities) {
        isOnline = GitHubCacheManager.isNetworkConnected(context)
      }
    }
    val registered = runCatching {
      connectivityManager?.registerDefaultNetworkCallback(callback)
    }.isSuccess
    onDispose {
      if (registered) runCatching { connectivityManager?.unregisterNetworkCallback(callback) }
    }
  }
  return isOnline
}

@Composable
fun OfflineBanner(
  modifier: Modifier = Modifier,
  isOnline: Boolean = rememberIsOnline()
) {
  if (!isOnline) {
    Surface(
      color = MaterialTheme.colorScheme.tertiaryContainer,
      contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
      modifier = modifier
        .fillMaxWidth()
        .testTag("offline_banner")
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          imageVector = Icons.Default.CloudOff,
          contentDescription = null,
          modifier = Modifier.size(16.dp)
        )
        Text(
          text = stringResource(R.string.offline_banner),
          style = MaterialTheme.typography.labelMedium
        )
      }
    }
  }
}
