package com.spooferpro.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.model.LatLng
import com.spooferpro.data.PlaceSuggestion
import com.spooferpro.ui.theme.LocalHapticsEnabled
import com.spooferpro.ui.theme.LocalIosFeelEnabled
import com.spooferpro.ui.theme.LocalSpooferColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationSearchBar(
    onLocationSelected: (LatLng, String) -> Unit,
    onFavoritesClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onSearch: suspend (String) -> List<PlaceSuggestion>,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSpooferColors.current
    val iosFeel = LocalIosFeelEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val haptic = LocalHapticFeedback.current

    var query by rememberSaveable { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<PlaceSuggestion>>(emptyList()) }
    var isActive by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var searchJob by remember { mutableStateOf<Job?>(null) }
    val focusRequester = remember { FocusRequester() }

    if (iosFeel && !isActive) {
        CupertinoLiquidGlassSurface(
            modifier =
                modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
            shape = CircleShape,
            isClear = true,
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier =
                        Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(CircleShape)
                            .clickable {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                isActive = true
                            },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = query.ifBlank { "Search address..." },
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (query.isBlank()) colors.textMuted else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onFavoritesClick()
                        },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            Icons.Default.Favorite,
                            contentDescription = "Favorites",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onHistoryClick()
                        },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            Icons.Default.History,
                            contentDescription = "History",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSettingsClick()
                        },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
        return
    }

    LaunchedEffect(isActive) {
        if (isActive && iosFeel) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    SearchBar(
        query = query,
        onQueryChange = { newQuery ->
            query = newQuery
            searchJob?.cancel()
            if (newQuery.length >= 2) {
                searchJob =
                    scope.launch {
                        delay(280)
                        try {
                            suggestions = onSearch(newQuery)
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Exception) {
                            suggestions = emptyList()
                        }
                    }
            } else {
                suggestions = emptyList()
            }
        },
        onSearch = { q ->
            if (q.isNotBlank() && suggestions.isNotEmpty()) {
                val first = suggestions.first()
                val label = first.label.ifBlank { first.name }
                onLocationSelected(LatLng(first.latitude, first.longitude), label)
                query = label
            }
            suggestions = emptyList()
            isActive = false
        },
        active = isActive,
        onActiveChange = { isActive = it },
        modifier = modifier.fillMaxWidth().focusRequester(focusRequester),
        placeholder = { Text("Search address...", maxLines = 1, color = colors.textMuted) },
        leadingIcon = {
            Icon(
                Icons.Default.Search,
                contentDescription = "Search",
                tint = colors.accent,
                modifier = Modifier.size(20.dp),
            )
        },
        trailingIcon = {
            if (isActive && query.isNotEmpty()) {
                IconButton(onClick = {
                    query = ""
                    suggestions = emptyList()
                }) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Clear",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else if (isActive) {
                IconButton(onClick = { isActive = false }) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Close",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                Row {
                    IconButton(onClick = onFavoritesClick) {
                        Icon(
                            Icons.Default.Favorite,
                            contentDescription = "Favorites",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onHistoryClick) {
                        Icon(
                            Icons.Default.History,
                            contentDescription = "History",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        },
        shape = CircleShape,
        colors =
            SearchBarDefaults.colors(
                containerColor = if (isActive) colors.card else colors.cardElevated,
                dividerColor = colors.separator,
            ),
        tonalElevation = if (iosFeel) 0.dp else 3.dp,
        shadowElevation = if (iosFeel) 0.dp else 3.dp,
    ) {
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            itemsIndexed(suggestions) { index, place ->
                val subtitle =
                    place.locality.ifBlank {
                        place.label.split(",").drop(1).joinToString(",").trim()
                    }
                val selectedLabel = place.label.ifBlank { place.name }

                ListItem(
                    leadingContent = {
                        Icon(
                            Icons.Default.Place,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    headlineContent = {
                        Text(
                            place.name.ifBlank { place.label },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = colors.textPrimary,
                        )
                    },
                    supportingContent = {
                        if (subtitle.isNotEmpty()) {
                            Text(
                                subtitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = colors.textSecondary,
                            )
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier =
                        Modifier
                            .padding(horizontal = 4.dp)
                            .clickable {
                                isActive = false
                                query = selectedLabel
                                suggestions = emptyList()
                                onLocationSelected(LatLng(place.latitude, place.longitude), selectedLabel)
                            },
                )
                if (index < suggestions.lastIndex) {
                    CupertinoDivider(startIndent = 52.dp)
                }
            }
        }
    }
}
