package com.spooferpro.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.model.LatLng
import com.spooferpro.data.PlaceSuggestion
import com.spooferpro.ui.theme.LocalIosFeelEnabled
import com.spooferpro.ui.theme.LocalSpooferColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LocationInputField(
    value: String,
    onValueChange: (String) -> Unit,
    onLocationSelected: (LatLng, String) -> Unit,
    placeholder: String,
    onSearch: suspend (String) -> List<PlaceSuggestion>,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    isResolving: Boolean = false,
    colors: TextFieldColors =
        TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
        ),
) {
    val spooferColors = LocalSpooferColors.current
    val iosFeel = LocalIosFeelEnabled.current
    val scope = rememberCoroutineScope()
    var suggestions by remember { mutableStateOf<List<PlaceSuggestion>>(emptyList()) }
    var isFocused by remember { mutableStateOf(false) }
    var isSearching by remember { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }

    Column(modifier = modifier) {
        TextField(
            value = value,
            onValueChange = { newValue ->
                onValueChange(newValue)
                searchJob?.cancel()
                if (newValue.trim().length >= 2) {
                    searchJob =
                        scope.launch {
                            delay(280)
                            isSearching = true
                            try {
                                suggestions = onSearch(newValue)
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Exception) {
                                suggestions = emptyList()
                            } finally {
                                isSearching = false
                            }
                        }
                } else {
                    suggestions = emptyList()
                    isSearching = false
                }
            },
            placeholder = {
                Text(
                    text = placeholder,
                    color = spooferColors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            singleLine = true,
            leadingIcon = leadingIcon,
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isSearching || isResolving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = spooferColors.accent,
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    if (isFocused && value.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                onValueChange("")
                                suggestions = emptyList()
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Clear",
                                tint = spooferColors.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    trailingIcon?.invoke()
                }
            },
            colors = colors,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focusState ->
                        isFocused = focusState.isFocused
                        if (!focusState.isFocused) {
                            suggestions = emptyList()
                        }
                    },
        )

        AnimatedVisibility(visible = isFocused && suggestions.isNotEmpty()) {
            Surface(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                shape = RoundedCornerShape(if (iosFeel) 14.dp else 10.dp),
                color = spooferColors.cardElevated,
                border = BorderStroke(0.75.dp, spooferColors.border),
                tonalElevation = if (iosFeel) 0.dp else 4.dp,
                shadowElevation = if (iosFeel) 6.dp else 4.dp,
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .verticalScroll(rememberScrollState()),
                ) {
                    suggestions.forEachIndexed { idx, place ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val selectedLabel = place.label.ifBlank { place.name }
                                        suggestions = emptyList()
                                        onValueChange(selectedLabel)
                                        onLocationSelected(LatLng(place.latitude, place.longitude), selectedLabel)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(modifier = Modifier.padding(end = 10.dp)) {
                                Icon(
                                    Icons.Default.Place,
                                    contentDescription = null,
                                    tint = spooferColors.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = place.name.ifBlank { place.label },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = spooferColors.textPrimary,
                                )
                                if (place.locality.isNotBlank()) {
                                    Text(
                                        text = place.locality,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = spooferColors.textSecondary,
                                    )
                                }
                            }
                        }
                        if (idx < suggestions.lastIndex) {
                            CupertinoDivider(startIndent = 40.dp)
                        }
                    }
                }
            }
        }
    }
}
