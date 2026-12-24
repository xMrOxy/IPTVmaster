package com.iptvmaster.app.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iptvmaster.app.R
import com.iptvmaster.app.core.common.LocalAppLocale
import com.iptvmaster.app.core.common.LocalIsTablet
import com.iptvmaster.app.core.common.LocalIsTv
import com.iptvmaster.app.domain.model.Category
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CatalogBg = Color(0xFF0A0F1A)
private val SidebarBg = Color(0xFF101722)
private val SelectedCategoryColor = Color(0xFFF5B041)

@Composable
fun CatalogBrowserScaffold(
    sectionTitle: String,
    categories: List<Category>,
    selectedCategoryId: String?,
    onSelectCategory: (String?) -> Unit,
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
    isFavoritesSelected: Boolean = false,
    onSelectFavorites: () -> Unit,
    isContinueWatchingSelected: Boolean = false,
    onSelectContinueWatching: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val isTv = LocalIsTv.current
    val isTablet = LocalIsTablet.current
    val appLocale = LocalAppLocale.current
    val config = LocalConfiguration.current
    val isWide = isTv || config.screenWidthDp >= 500 || config.orientation == Configuration.ORIENTATION_LANDSCAPE
    val sidebarWidth = when {
        isTablet && config.screenWidthDp >= 900 -> 260.dp
        isTablet -> 220.dp
        isTv || config.screenWidthDp >= 900 -> 230.dp
        else -> 180.dp
    }
    val selectedCategoryName = when {
        isFavoritesSelected -> stringResource(R.string.catalog_selected_favorites)
        isContinueWatchingSelected -> stringResource(R.string.catalog_selected_continue)
        else -> categories.firstOrNull { it.id == selectedCategoryId }?.name ?: stringResource(R.string.catalog_selected_all)
    }
    val timeLabel = remember(appLocale) { SimpleDateFormat("HH:mm", appLocale).format(Date()) }
    val dateLabel = remember(appLocale) { SimpleDateFormat("EEEE, dd MMM yyyy", appLocale).format(Date()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CatalogBg),
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0D131D))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = Color.White,
                    )
                }
                if (isWide) {
                    Column {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.7f),
                        )
                    }
                } else {
                    Text(
                        text = sectionTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                }
            }

            if (isWide) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.LiveTv,
                        contentDescription = null,
                        tint = Color(0xFF1ED99A),
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = sectionTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isWide) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = selectedCategoryName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.catalog_categories),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.6f),
                        )
                    }
                }
                IconButton(onClick = onOpenSearch) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = stringResource(R.string.home_search),
                        tint = Color.White,
                    )
                }
            }
        }

        // Body: 2-pane sidebar + grid on wide screens, chips + grid on narrow portrait phones
        if (isWide) {
            Row(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier
                        .width(sidebarWidth)
                        .fillMaxHeight()
                        .background(SidebarBg),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    item {
                        CategorySidebarItem(
                            label = stringResource(R.string.catalog_favorites),
                            selected = isFavoritesSelected,
                            onClick = onSelectFavorites,
                        )
                    }
                    if (onSelectContinueWatching != null) {
                        item {
                            CategorySidebarItem(
                                label = stringResource(R.string.catalog_continue_watching),
                                selected = !isFavoritesSelected && isContinueWatchingSelected,
                                onClick = onSelectContinueWatching,
                            )
                        }
                    }
                    item {
                        CategorySidebarItem(
                            label = stringResource(R.string.catalog_all),
                            selected = !isFavoritesSelected && !isContinueWatchingSelected && selectedCategoryId == null,
                            onClick = { onSelectCategory(null) },
                        )
                    }
                    items(categories, key = { it.id }) { cat ->
                        CategorySidebarItem(
                            label = cat.name.uppercase(),
                            selected = !isFavoritesSelected && !isContinueWatchingSelected && selectedCategoryId == cat.id,
                            onClick = { onSelectCategory(cat.id) },
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    content()
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = isFavoritesSelected,
                            onClick = onSelectFavorites,
                            label = { Text(stringResource(R.string.catalog_favorites_chip)) },
                        )
                    }
                    if (onSelectContinueWatching != null) {
                        item {
                            FilterChip(
                                selected = !isFavoritesSelected && isContinueWatchingSelected,
                                onClick = onSelectContinueWatching,
                                label = { Text(stringResource(R.string.catalog_continue_watching_chip)) },
                            )
                        }
                    }
                    item {
                        FilterChip(
                            selected = !isFavoritesSelected && !isContinueWatchingSelected && selectedCategoryId == null,
                            onClick = { onSelectCategory(null) },
                            label = { Text(stringResource(R.string.catalog_all_chip)) },
                        )
                    }
                    items(categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = !isFavoritesSelected && !isContinueWatchingSelected && selectedCategoryId == cat.id,
                            onClick = { onSelectCategory(cat.id) },
                            label = { Text(cat.name) },
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun CategorySidebarItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick),
        color = when {
            isFocused -> Color.White.copy(alpha = 0.14f)
            selected -> Color.White.copy(alpha = 0.08f)
            else -> Color.Transparent
        },
        border = if (isFocused) BorderStroke(1.5.dp, Color.White) else null,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) SelectedCategoryColor else Color.White.copy(alpha = 0.88f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}
