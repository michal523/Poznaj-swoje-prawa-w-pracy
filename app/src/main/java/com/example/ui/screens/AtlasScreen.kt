package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ArticleEntity
import com.example.data.local.QuestionEntity
import com.example.data.model.ContestCatalog
import com.example.ui.components.CategoryBadge
import com.example.ui.components.SourceTag
import com.example.ui.components.iconForCategory
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.pastelForCategory
import com.example.ui.viewmodel.AtlasUiState
import java.io.File

@Composable
fun AtlasScreen(
    uiState: AtlasUiState,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (Int?) -> Unit,
    onToggleBookmarkedFilter: () -> Unit,
    onToggleBookmark: (ArticleEntity) -> Unit,
    onOpenArticle: (Int) -> Unit,
    onCreateArticle: (Int?) -> Unit,
    onStartCategoryQuiz: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onCreateArticle(uiState.selectedCategoryId) },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.action_add_article)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_article_fab")
            )
        }
    ) { innerPadding ->
        if (!uiState.isReady && uiState.articles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Ładowanie bazy 407 pytań i poradnika…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return@Scaffold
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            val isWide = maxWidth >= 680.dp
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 880.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                item {
                    AtlasHeroHeader(
                        totalQuestions = uiState.totalQuestions,
                        masteredCount = uiState.masteredCount,
                        articleCount = uiState.articles.size
                    )
                }

                item {
                    SearchAndFilterBar(
                        query = uiState.searchQuery,
                        onQueryChange = onSearchChange,
                        showBookmarkedOnly = uiState.showBookmarkedOnly,
                        onToggleBookmarkedOnly = onToggleBookmarkedFilter
                    )
                }

                item {
                    CategoryPastelStrip(
                        selectedCategoryId = uiState.selectedCategoryId,
                        counts = uiState.categoryQuestionCounts,
                        onSelectCategory = onSelectCategory
                    )
                }

                if (uiState.selectedCategoryId != null) {
                    val catInfo = ContestCatalog.byId(uiState.selectedCategoryId)
                    val qCount = uiState.categoryQuestionCounts[catInfo.id] ?: 0
                    item {
                        SelectedCategoryBanner(
                            categoryId = catInfo.id,
                            title = catInfo.name,
                            description = catInfo.description,
                            legalScope = catInfo.legalScope,
                            questionCount = qCount,
                            onStartQuiz = { onStartCategoryQuiz(catInfo.id) }
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (uiState.selectedCategoryId == null) {
                                "Kompendium prawa pracy"
                            } else {
                                "Artykuły w dziale"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${uiState.articles.size} opracowań",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (uiState.articles.isEmpty()) {
                    item {
                        EmptyAtlasCard(
                            onAddArticle = { onCreateArticle(uiState.selectedCategoryId) }
                        )
                    }
                } else if (isWide) {
                    val pairs = uiState.articles.chunked(2)
                    items(pairs, key = { row -> row.joinToString("-") { it.id.toString() } }) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { article ->
                                ArticleEditorialCard(
                                    article = article,
                                    onClick = { onOpenArticle(article.id) },
                                    onToggleBookmark = { onToggleBookmark(article) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(uiState.articles, key = { it.id }) { article ->
                        ArticleEditorialCard(
                            article = article,
                            onClick = { onOpenArticle(article.id) },
                            onToggleBookmark = { onToggleBookmark(article) },
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                        )
                    }
                }

                if (uiState.matchingQuestions.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Dopasowane pytania konkursowe (${uiState.matchingQuestions.size})",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                    }
                    items(uiState.matchingQuestions, key = { "q_${it.id}" }) { question ->
                        SearchQuestionResultCard(
                            question = question,
                            onPracticeCategory = { onStartCategoryQuiz(question.categoryId) },
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AtlasHeroHeader(
    totalQuestions: Int,
    masteredCount: Int,
    articleCount: Int
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Text(
            text = "ATLAS PRAWA PRACY",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.contest_subtitle),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column {
                Image(
                    painter = painterResource(id = R.drawable.img_atlas_hero_1796892867868),
                    contentDescription = stringResource(R.string.cd_hero_banner),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp),
                    contentScale = ContentScale.Crop
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeroMetric(label = "Baza pytań", value = "$totalQuestions")
                    HeroMetric(label = "Opracowania", value = "$articleCount")
                    HeroMetric(label = "Opanowane", value = "$masteredCount")
                }
            }
        }
    }
}

@Composable
private fun HeroMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SearchAndFilterBar(
    query: String,
    onQueryChange: (String) -> Unit,
    showBookmarkedOnly: Boolean,
    onToggleBookmarkedOnly: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .weight(1f)
                .testTag("atlas_search_input"),
            placeholder = {
                Text(
                    text = stringResource(R.string.search_atlas_hint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = stringResource(R.string.cd_search_icon)
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Outlined.Clear,
                            contentDescription = stringResource(R.string.cd_clear_search)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            )
        )

        Surface(
            onClick = onToggleBookmarkedOnly,
            modifier = Modifier
                .size(54.dp)
                .testTag("atlas_bookmark_filter"),
            shape = RoundedCornerShape(14.dp),
            color = if (showBookmarkedOnly) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(
                1.dp,
                if (showBookmarkedOnly) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline
            )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (showBookmarkedOnly) {
                        Icons.Filled.Bookmark
                    } else {
                        Icons.Outlined.BookmarkBorder
                    },
                    contentDescription = "Filtruj zapisane zakładki",
                    tint = if (showBookmarkedOnly) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

@Composable
private fun CategoryPastelStrip(
    selectedCategoryId: Int?,
    counts: Map<Int, Int>,
    onSelectCategory: (Int?) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            val allSelected = selectedCategoryId == null
            Surface(
                onClick = { onSelectCategory(null) },
                modifier = Modifier.testTag("atlas_category_all"),
                shape = RoundedCornerShape(16.dp),
                color = if (allSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    1.dp,
                    if (allSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline
                )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MenuBook,
                        contentDescription = null,
                        tint = if (allSelected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Wszystkie działy",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (allSelected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "16 rozdziałów",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (allSelected) {
                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }

        items(ContestCatalog.categories, key = { it.id }) { cat ->
            val selected = selectedCategoryId == cat.id
            val pastel = pastelForCategory(cat.id, isDark)
            val count = counts[cat.id] ?: 0
            Surface(
                onClick = { onSelectCategory(cat.id) },
                modifier = Modifier
                    .widthIn(min = 132.dp, max = 180.dp)
                    .testTag("atlas_category_${cat.id}"),
                shape = RoundedCornerShape(16.dp),
                color = pastel.container,
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) pastel.accent else pastel.border
                )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = iconForCategory(cat.id),
                        contentDescription = null,
                        tint = pastel.onContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = cat.shortName,
                        style = MaterialTheme.typography.labelLarge,
                        color = pastel.onContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$count pytań",
                        style = MaterialTheme.typography.bodySmall,
                        color = pastel.onContainer.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectedCategoryBanner(
    categoryId: Int,
    title: String,
    description: String,
    legalScope: String,
    questionCount: Int,
    onStartQuiz: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val pastel = pastelForCategory(categoryId, isDark)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        shape = RoundedCornerShape(18.dp),
        color = pastel.container,
        border = BorderStroke(1.dp, pastel.border)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Dział $categoryId • $legalScope",
                    style = MaterialTheme.typography.labelMedium,
                    color = pastel.onContainer.copy(alpha = 0.85f)
                )
                Text(
                    text = "$questionCount pytań",
                    style = MaterialTheme.typography.labelMedium,
                    color = pastel.onContainer
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = pastel.onContainer
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = pastel.onContainer.copy(alpha = 0.9f)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                onClick = onStartQuiz,
                modifier = Modifier.testTag("banner_start_category_quiz"),
                shape = RoundedCornerShape(12.dp),
                color = pastel.onContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Quiz,
                        contentDescription = null,
                        tint = pastel.container,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Trenuj pytania z tego działu",
                        style = MaterialTheme.typography.labelLarge,
                        color = pastel.container
                    )
                }
            }
        }
    }
}

@Composable
private fun ArticleEditorialCard(
    article: ArticleEntity,
    onClick: () -> Unit,
    onToggleBookmark: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val pastel = pastelForCategory(article.categoryId, isDark)
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("article_card_${article.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (!article.imageUri.isNullOrBlank()) {
                val modelData: Any = if (article.imageUri.startsWith("/")) {
                    File(article.imageUri)
                } else {
                    article.imageUri
                }
                AsyncImage(
                    model = modelData,
                    contentDescription = article.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.height(12.dp))
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(pastel.container)
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    CategoryBadge(categoryId = article.categoryId, useShortName = true)
                    SourceTag(source = article.source)
                }
                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.testTag("bookmark_article_${article.id}")
                ) {
                    Icon(
                        imageVector = if (article.isBookmarked) {
                            Icons.Filled.Bookmark
                        } else {
                            Icons.Outlined.BookmarkBorder
                        },
                        contentDescription = "Zapisz zakładkę",
                        tint = if (article.isBookmarked) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = article.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = article.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${article.readingMinutes} min • ${article.legalBasis}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 220.dp)
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = "Czytaj artykuł",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SearchQuestionResultCard(
    question: QuestionEntity,
    onPracticeCategory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val correctLetter = listOf("A", "B", "C").getOrElse(question.correctIndex) { "A" }
    Surface(
        onClick = onPracticeCategory,
        modifier = modifier
            .fillMaxWidth()
            .testTag("search_question_${question.id}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryBadge(categoryId = question.categoryId, useShortName = true)
                Text(
                    text = "Pytanie #${question.id}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = question.questionText,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Poprawna odpowiedź ($correctLetter): ${question.optionAt(question.correctIndex)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun EmptyAtlasCard(onAddArticle: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.MenuBook,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Brak opracowań dla tego filtra",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Zmień wyszukiwanie lub utwórz własny artykuł ręcznie albo z pomocą AI.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                onClick = onAddArticle,
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    text = "Dodaj artykuł",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}
