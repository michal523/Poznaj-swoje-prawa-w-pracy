package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.ContestCatalog
import com.example.ui.components.AiExplanationPanel
import com.example.ui.components.AiFollowUpDrawer
import com.example.ui.components.CategoryBadge
import com.example.ui.components.OfflineExplanationCard
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.pastelForCategory
import com.example.ui.viewmodel.FlashcardUiState

@Composable
fun FlashcardScreen(
    uiState: FlashcardUiState,
    onSelectCategory: (Int?) -> Unit,
    onToggleNeedsReviewOnly: () -> Unit,
    onFlipCard: () -> Unit,
    onNextCard: () -> Unit,
    onPreviousCard: () -> Unit,
    onShuffleDeck: () -> Unit,
    onMarkMastered: (Boolean) -> Unit,
    onExplainWithAi: () -> Unit,
    onFollowUpInputChange: (String) -> Unit,
    onSendFollowUp: (String?) -> Unit,
    onClearFollowUp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(
        targetValue = if (uiState.isFlipped) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "flashcard_flip"
    )
    val isDark = LocalIsDarkTheme.current
    val card = uiState.currentCard

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    text = "FISZKI PRAWNE",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Szybkie powtórki",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    IconButton(
                        onClick = onShuffleDeck,
                        modifier = Modifier.testTag("flashcard_shuffle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shuffle,
                            contentDescription = "Wymieszaj fiszki",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Stats + filter strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        text = "Opanowane: ${uiState.masteredCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                FilterChip(
                    selected = uiState.onlyNeedsReview,
                    onClick = onToggleNeedsReviewOnly,
                    label = { Text("Do powtórki (${uiState.reviewCount})") },
                    modifier = Modifier.testTag("flashcard_filter_review")
                )
            }

            // Category Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = uiState.selectedCategoryId == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("Wszystkie") }
                    )
                }
                items(ContestCatalog.categories, key = { "fc_cat_${it.id}" }) { cat ->
                    FilterChip(
                        selected = uiState.selectedCategoryId == cat.id,
                        onClick = { onSelectCategory(cat.id) },
                        label = { Text(cat.shortName) }
                    )
                }
            }

            if (card == null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Style,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Brak fiszek dla wybranego filtra",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Wyłącz filtr „Do powtórki” lub wybierz inny dział prawa pracy.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                val pastel = pastelForCategory(card.categoryId, isDark)
                val correctLetter = listOf("A", "B", "C").getOrElse(card.correctIndex) { "A" }
                val progress = uiState.progressMap[card.id]

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Fiszka ${uiState.currentIndex + 1} z ${uiState.deck.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (progress?.flashcardMastered == true) {
                        Text(
                            text = "Opanowana",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

                // Animated Flip Card
                Surface(
                    onClick = onFlipCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(300.dp)
                        .graphicsLayer {
                            rotationY = rotation
                            cameraDistance = 12f * density
                        }
                        .testTag("flashcard_card"),
                    shape = RoundedCornerShape(24.dp),
                    color = if (rotation <= 90f) MaterialTheme.colorScheme.surface else pastel.container,
                    border = BorderStroke(
                        1.dp,
                        if (rotation <= 90f) MaterialTheme.colorScheme.outline else pastel.border
                    ),
                    tonalElevation = 2.dp
                ) {
                    if (rotation <= 90f) {
                        // Front of card
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(22.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryBadge(categoryId = card.categoryId)
                                Text(
                                    text = "#${card.id}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = card.questionText,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Start
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.TouchApp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Dotknij kartę, aby odkryć odpowiedź",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    } else {
                        // Back of card (counter-rotated so text reads naturally)
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { rotationY = 180f }
                                .padding(22.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "POPRAWNA ODPOWIEDŹ ($correctLetter)",
                                style = MaterialTheme.typography.labelMedium,
                                color = pastel.onContainer.copy(alpha = 0.85f)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = card.optionAt(card.correctIndex),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = pastel.onContainer
                                )
                                if (!card.legalBasis.isNullOrBlank()) {
                                    Text(
                                        text = card.legalBasis,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = pastel.onContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            Text(
                                text = "Dotknij ponownie, aby wrócić do pytania",
                                style = MaterialTheme.typography.bodySmall,
                                color = pastel.onContainer.copy(alpha = 0.75f)
                            )
                        }
                    }
                }

                // Controls row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPreviousCard,
                        modifier = Modifier.testTag("flashcard_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Poprzednia fiszka"
                        )
                    }

                    OutlinedButton(
                        onClick = { onMarkMastered(false) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("flashcard_review_button"),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Powtórz")
                    }

                    Button(
                        onClick = { onMarkMastered(true) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("flashcard_mastered_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Umiem")
                    }

                    IconButton(
                        onClick = onNextCard,
                        modifier = Modifier.testTag("flashcard_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = "Następna fiszka"
                        )
                    }
                }

                if (uiState.isFlipped) {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        OfflineExplanationCard(
                            question = card,
                            isCorrect = null
                        )
                    }
                }

                OutlinedButton(
                    onClick = onExplainWithAi,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .testTag("flashcard_explain_ai_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pogłęb i dopytaj AI")
                }

                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    AiExplanationPanel(
                        state = uiState.aiExplanationState,
                        onRetry = onExplainWithAi
                    )
                }

                if (uiState.isAiDrawerOpen) {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        AiFollowUpDrawer(
                            turns = uiState.aiFollowUpTurns,
                            input = uiState.aiFollowUpInput,
                            isSending = uiState.aiFollowUpSending,
                            streamingText = uiState.aiFollowUpStreaming,
                            errorMessage = uiState.aiFollowUpError,
                            onInputChange = onFollowUpInputChange,
                            onSend = onSendFollowUp,
                            onClear = onClearFollowUp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
