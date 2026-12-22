package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.LessonProgressEntity
import com.example.data.model.LessonModel
import com.example.ui.components.iconForCategory
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.pastelForCategory
import com.example.ui.viewmodel.CourseFilterMode
import com.example.ui.viewmodel.CourseModuleGroup
import com.example.ui.viewmodel.CourseUiState

@Composable
fun CourseScreen(
    uiState: CourseUiState,
    onSearchChange: (String) -> Unit,
    onFilterChange: (CourseFilterMode) -> Unit,
    onOpenLesson: (Int) -> Unit,
    onStartLessonQuiz: (LessonModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val totalAll = (uiState.officialLessonsTotal + uiState.extendedLessonsTotal).coerceAtLeast(1)
    val completedAll = uiState.officialLessonsCompleted + uiState.extendedLessonsCompleted

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (uiState.isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            return@Box
        }

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "KURS OD PODSTAW",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "38 lekcji prawa pracy",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Wszystkie rozdziały są otwarte od razu. Każda lekcja zawiera regułę, liczby, wyjątki, przykład oraz sprawdzian ze wszystkich pytań.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Progress summary card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Postęp całego kursu",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "$completedAll / $totalAll",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { completedAll.toFloat() / totalAll.toFloat() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp),
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Baza PIP (407 pytań): ${uiState.officialLessonsCompleted}/${uiState.officialLessonsTotal}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Wiedza ogólna: ${uiState.extendedLessonsCompleted}/${uiState.extendedLessonsTotal}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        uiState.nextRecommendedLesson?.let { next ->
                            Button(
                                onClick = { onOpenLesson(next.id) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("course_continue_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Zalecana lekcja ${next.order}: ${next.title}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Search bar
            item {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Szukaj lekcji, przepisu lub tematu…") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = "Szukaj w kursie")
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Wyczyść wyszukiwanie")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("course_search_input")
                )
            }

            // Filter pills
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = uiState.filterMode == CourseFilterMode.ALL,
                        onClick = { onFilterChange(CourseFilterMode.ALL) },
                        label = { Text("Wszystko (38)") },
                        modifier = Modifier.testTag("course_filter_all")
                    )
                    FilterChip(
                        selected = uiState.filterMode == CourseFilterMode.OFFICIAL,
                        onClick = { onFilterChange(CourseFilterMode.OFFICIAL) },
                        label = { Text("Baza PIP 407 (34)") },
                        modifier = Modifier.testTag("course_filter_official")
                    )
                    FilterChip(
                        selected = uiState.filterMode == CourseFilterMode.EXTENDED,
                        onClick = { onFilterChange(CourseFilterMode.EXTENDED) },
                        label = { Text("Wiedza ogólna (4)") },
                        modifier = Modifier.testTag("course_filter_extended")
                    )
                }
            }

            if (uiState.modules.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Nie znaleziono lekcji pasujących do wyszukiwania.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(uiState.modules, key = { "mod_${it.category.id}" }) { group ->
                    CourseModuleCard(
                        group = group,
                        progressMap = uiState.progressMap,
                        isDark = isDark,
                        onOpenLesson = onOpenLesson,
                        onStartLessonQuiz = onStartLessonQuiz
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun CourseModuleCard(
    group: CourseModuleGroup,
    progressMap: Map<Int, LessonProgressEntity>,
    isDark: Boolean,
    onOpenLesson: (Int) -> Unit,
    onStartLessonQuiz: (LessonModel) -> Unit
) {
    val pastel = pastelForCategory(group.category.id, isDark)
    val total = group.lessons.size.coerceAtLeast(1)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, pastel.border)
    ) {
        Column {
            // Pastel module header
            Surface(
                color = pastel.container,
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = iconForCategory(group.category.id),
                                contentDescription = null,
                                tint = pastel.onContainer
                            )
                            Column {
                                Text(
                                    text = if (group.isExtended) {
                                        group.category.name
                                    } else {
                                        "${group.category.id}. ${group.category.name}"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = pastel.onContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (group.isExtended) {
                                        "Poza bazą 407 • Etap okręgowy i centralny"
                                    } else {
                                        group.category.legalScope
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = pastel.onContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                        Text(
                            text = "${group.completedCount}/${group.lessons.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = pastel.onContainer
                        )
                    }
                    LinearProgressIndicator(
                        progress = { group.completedCount.toFloat() / total.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp),
                        color = pastel.accent,
                        trackColor = pastel.onContainer.copy(alpha = 0.15f)
                    )
                }
            }

            // Unlocked lessons list
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                group.lessons.forEach { lesson ->
                    LessonRowItem(
                        lesson = lesson,
                        progress = progressMap[lesson.id],
                        onOpenLesson = { onOpenLesson(lesson.id) },
                        onStartQuiz = { onStartLessonQuiz(lesson) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LessonRowItem(
    lesson: LessonModel,
    progress: LessonProgressEntity?,
    onOpenLesson: () -> Unit,
    onStartQuiz: () -> Unit
) {
    val isDone = progress != null && (progress.isRead || progress.attempts > 0)
    val bestLabel = if (progress != null && progress.attempts > 0 && progress.bestTotal > 0) {
        val pct = (progress.bestCorrect * 100) / progress.bestTotal
        "Najlepszy wynik: ${progress.bestCorrect}/${progress.bestTotal} ($pct%)"
    } else null

    Surface(
        onClick = onOpenLesson,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("course_lesson_row_${lesson.id}"),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(
            1.dp,
            if (isDone) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isDone) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Ukończono lekcję",
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "${lesson.order}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = lesson.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${lesson.readingMinutes} min",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "• ${lesson.totalQuestionCount} pytań",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (bestLabel != null) {
                    Text(
                        text = bestLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            IconButton(
                onClick = onStartQuiz,
                modifier = Modifier.testTag("course_lesson_quiz_icon_${lesson.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Quiz,
                    contentDescription = "Sprawdzian z lekcji ${lesson.title}",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
