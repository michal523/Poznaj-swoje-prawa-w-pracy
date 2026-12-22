package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Accessible
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.ChildFriendly
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ArticleEntity
import com.example.data.model.ContestCatalog
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.pastelForCategory
import com.example.ui.viewmodel.AiExplanationUiState

fun iconForCategory(categoryId: Int): ImageVector = when (categoryId) {
    1 -> Icons.Outlined.Balance
    2 -> Icons.Outlined.WorkOutline
    3 -> Icons.Outlined.Payments
    4 -> Icons.Outlined.Schedule
    5 -> Icons.Outlined.ChildFriendly
    6 -> Icons.Outlined.BeachAccess
    7 -> Icons.Outlined.School
    8 -> Icons.Outlined.Accessible
    9 -> Icons.Outlined.Badge
    10 -> Icons.Outlined.Public
    11 -> Icons.Outlined.BusinessCenter
    12 -> Icons.AutoMirrored.Outlined.MenuBook
    13 -> Icons.Outlined.FlightTakeoff
    14 -> Icons.Outlined.Gavel
    15 -> Icons.Outlined.ReportProblem
    16 -> Icons.Outlined.HealthAndSafety
    17 -> Icons.AutoMirrored.Outlined.MenuBook
    else -> Icons.Outlined.Balance
}

@Composable
fun CategoryBadge(
    categoryId: Int,
    modifier: Modifier = Modifier,
    useShortName: Boolean = false
) {
    val isDark = LocalIsDarkTheme.current
    val style = pastelForCategory(categoryId, isDark)
    val info = ContestCatalog.byId(categoryId)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = style.container,
        border = BorderStroke(1.dp, style.border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = iconForCategory(categoryId),
                contentDescription = null,
                tint = style.onContainer,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (useShortName) info.shortName else info.name,
                style = MaterialTheme.typography.labelSmall,
                color = style.onContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SourceTag(source: String, modifier: Modifier = Modifier) {
    val label = when (source) {
        ArticleEntity.SOURCE_AI -> "AI"
        ArticleEntity.SOURCE_USER -> "Własny"
        else -> "Poradnik"
    }
    val container = when (source) {
        ArticleEntity.SOURCE_AI -> MaterialTheme.colorScheme.secondaryContainer
        ArticleEntity.SOURCE_USER -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val content = when (source) {
        ArticleEntity.SOURCE_AI -> MaterialTheme.colorScheme.onSecondaryContainer
        ArticleEntity.SOURCE_USER -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (source == ArticleEntity.SOURCE_AI) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = content
            )
        }
    }
}

@Composable
fun CategoryPickerRow(
    selectedCategoryId: Int,
    onSelectCategory: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(ContestCatalog.categories, key = { it.id }) { cat ->
            val selected = cat.id == selectedCategoryId
            val pastel = pastelForCategory(cat.id, isDark)
            Surface(
                onClick = { onSelectCategory(cat.id) },
                modifier = Modifier.testTag("pick_category_${cat.id}"),
                shape = RoundedCornerShape(12.dp),
                color = if (selected) pastel.container else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) pastel.accent else MaterialTheme.colorScheme.outline
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = iconForCategory(cat.id),
                        contentDescription = null,
                        tint = if (selected) pastel.onContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${cat.id}. ${cat.shortName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) pastel.onContainer else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun AiExplanationPanel(
    state: AiExplanationUiState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (state is AiExplanationUiState.Idle) return

    val isError = state is AiExplanationUiState.Error
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_explanation_panel"),
        shape = RoundedCornerShape(16.dp),
        color = if (isError) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        },
        border = BorderStroke(
            1.dp,
            if (isError) MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.outline
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = "Wyjaśnienie AI",
                    tint = if (isError) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isError) "Nie udało się połączyć z AI" else "Wyjaśnienie z podstawą prawną",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isError) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            when (state) {
                AiExplanationUiState.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Analizuję przepisy prawa pracy…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is AiExplanationUiState.Streaming -> {
                    Text(
                        text = state.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                is AiExplanationUiState.Success -> {
                    Text(
                        text = state.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                is AiExplanationUiState.Error -> {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onRetry,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier.testTag("ai_explanation_retry_button")
                    ) {
                        Text("Spróbuj ponownie")
                    }
                }
                AiExplanationUiState.Idle -> Unit
            }
        }
    }
}
