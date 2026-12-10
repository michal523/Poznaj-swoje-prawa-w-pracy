package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CustomQuizWithCount
import com.example.data.local.QuizSessionEntity
import com.example.data.model.ContestCatalog
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CategoryPickerRow
import com.example.ui.components.SourceTag
import com.example.ui.components.iconForCategory
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.pastelForCategory
import com.example.ui.viewmodel.AiDraftState
import com.example.ui.viewmodel.CustomQuizBuilderState
import com.example.ui.viewmodel.ManualDraftQuestion
import com.example.ui.viewmodel.QuizHubUiState

@Composable
fun QuizHubScreen(
    hubState: QuizHubUiState,
    emptyMessage: String?,
    onDismissEmptyMessage: () -> Unit,
    onStartExam: (Int) -> Unit,
    onStartCategoryQuiz: (Int) -> Unit,
    onStartMistakesReview: () -> Unit,
    onStartCustomQuiz: (Int) -> Unit,
    onDeleteCustomQuiz: (Int) -> Unit,
    onOpenQuizBuilder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val totalQ = hubState.totalQuestions.coerceAtLeast(1)
    val masteryFraction = (hubState.masteredCount.toFloat() / totalQ.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "CENTRUM TESTÓW",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Sprawdź swoją wiedzę",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (!emptyMessage.isNullOrBlank()) {
                item {
                    Surface(
                        onClick = onDismissEmptyMessage,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = emptyMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            // Overall Progress Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Opanowanie bazy pytań",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${hubState.masteredCount} / ${hubState.totalQuestions}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { masteryFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp),
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Rozwiązane: ${hubState.answeredCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Do powtórki: ${hubState.reviewCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hubState.reviewCount > 0) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Mode 1: Timed School Stage Simulation
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Symulacja etapu szkolnego",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Losowy zestaw z pełnej bazy 407 pytań na czas z raportem wyników po zakończeniu.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onStartExam(25) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("start_exam_25_button")
                            ) {
                                Text("25 pytań (25 min)")
                            }
                            OutlinedButton(
                                onClick = { onStartExam(40) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("start_exam_40_button")
                            ) {
                                Text("40 pytań (40 min)")
                            }
                        }
                    }
                }
            }

            // Mode 2: Mistakes Review
            item {
                Surface(
                    onClick = onStartMistakesReview,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("start_mistakes_button"),
                    shape = RoundedCornerShape(18.dp),
                    color = if (hubState.reviewCount > 0) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                tint = if (hubState.reviewCount > 0) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Powtórka błędnych odpowiedzi",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (hubState.reviewCount > 0) {
                                        "Masz ${hubState.reviewCount} pytań wymagających utrwalenia"
                                    } else {
                                        "Brak zaległych błędów — dobra robota!"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Outlined.PlayArrow,
                            contentDescription = "Uruchom powtórkę",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Mode 3: Custom Quizzes (Manual + AI)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Własne testy i generator AI",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    OutlinedButton(
                        onClick = onOpenQuizBuilder,
                        modifier = Modifier.testTag("open_quiz_builder_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Nowy test")
                    }
                }
            }

            if (hubState.customQuizzes.isEmpty()) {
                item {
                    Surface(
                        onClick = onOpenQuizBuilder,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "Nie masz jeszcze własnych testów. Dodaj własne pytania lub wygeneruj zestaw przez AI!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(hubState.customQuizzes, key = { "cq_${it.id}" }) { quiz ->
                    CustomQuizCard(
                        quiz = quiz,
                        onPlay = { onStartCustomQuiz(quiz.id) },
                        onDelete = { onDeleteCustomQuiz(quiz.id) }
                    )
                }
            }

            // Mode 4: Training by 16 Categories
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Trening działami (16 tematów)",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            items(ContestCatalog.categories, key = { "cat_q_${it.id}" }) { cat ->
                val pastel = pastelForCategory(cat.id, isDark)
                val qCount = hubState.categoryCounts[cat.id] ?: 0
                Surface(
                    onClick = { onStartCategoryQuiz(cat.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_quiz_${cat.id}"),
                    shape = RoundedCornerShape(16.dp),
                    color = pastel.container,
                    border = BorderStroke(1.dp, pastel.border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = iconForCategory(cat.id),
                                contentDescription = null,
                                tint = pastel.onContainer
                            )
                            Column {
                                Text(
                                    text = "${cat.id}. ${cat.name}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = pastel.onContainer
                                )
                                Text(
                                    text = "$qCount pytań • ${cat.legalScope}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = pastel.onContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Outlined.PlayArrow,
                            contentDescription = "Trenuj dział ${cat.name}",
                            tint = pastel.onContainer
                        )
                    }
                }
            }

            if (hubState.recentSessions.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Ostatnie podejścia",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                items(hubState.recentSessions.take(5), key = { "sess_${it.id}" }) { session ->
                    SessionHistoryRow(session)
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun CustomQuizCard(
    quiz: CustomQuizWithCount,
    onPlay: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        onClick = onPlay,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("custom_quiz_card_${quiz.id}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryBadge(categoryId = quiz.categoryId, useShortName = true)
                    SourceTag(source = quiz.source)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = quiz.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${quiz.questionCount} pytań • ${quiz.description}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_custom_quiz_${quiz.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Usuń test",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.PlayArrow,
                    contentDescription = "Rozpocznij test",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun SessionHistoryRow(session: QuizSessionEntity) {
    val pct = if (session.totalQuestions > 0) {
        (session.correctCount * 100) / session.totalQuestions
    } else 0
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Czas: ${session.durationSeconds / 60}m ${session.durationSeconds % 60}s",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "${session.correctCount}/${session.totalQuestions} ($pct%)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (pct >= 70) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomQuizBuilderScreen(
    builderState: CustomQuizBuilderState,
    onUpdateBuilder: ((CustomQuizBuilderState) -> CustomQuizBuilderState) -> Unit,
    onAddManualQuestion: () -> Unit,
    onUpdateManualQuestion: (Int, (ManualDraftQuestion) -> ManualDraftQuestion) -> Unit,
    onRemoveManualQuestion: (Int) -> Unit,
    onGenerateWithAi: () -> Unit,
    onSaveManualQuiz: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Kreator własnego testu") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("quiz_builder_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Wybierz dział prawa pracy",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                CategoryPickerRow(
                    selectedCategoryId = builderState.categoryId,
                    onSelectCategory = { id -> onUpdateBuilder { it.copy(categoryId = id) } }
                )

                // Section A: AI Quiz Generator
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "Generator zestawu pytań AI",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        OutlinedTextField(
                            value = builderState.aiTopic,
                            onValueChange = { txt -> onUpdateBuilder { it.copy(aiTopic = txt) } },
                            label = { Text("Temat pytań (np. Urlop na żądanie i siła wyższa)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quiz_ai_topic_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Liczba pytań:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            listOf(3, 5, 8).forEach { cnt ->
                                FilterChip(
                                    selected = builderState.aiQuestionCount == cnt,
                                    onClick = { onUpdateBuilder { it.copy(aiQuestionCount = cnt) } },
                                    label = { Text("$cnt") }
                                )
                            }
                        }
                        Button(
                            onClick = onGenerateWithAi,
                            enabled = builderState.aiState !is AiDraftState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("generate_quiz_ai_button")
                        ) {
                            if (builderState.aiState is AiDraftState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Tworzę pytania przez AI…")
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Wygeneruj i uruchom test AI")
                            }
                        }
                        if (builderState.aiState is AiDraftState.Error) {
                            Text(
                                text = builderState.aiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                // Section B: Manual Quiz Creator
                Text(
                    text = "Lub dodaj pytania ręcznie",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )

                OutlinedTextField(
                    value = builderState.title,
                    onValueChange = { txt -> onUpdateBuilder { it.copy(title = txt) } },
                    label = { Text("Nazwa własnego testu *") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_quiz_title_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = builderState.description,
                    onValueChange = { txt -> onUpdateBuilder { it.copy(description = txt) } },
                    label = { Text("Krótki opis (opcjonalnie)") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                builderState.draftQuestions.forEachIndexed { index, q ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Pytanie ${index + 1}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (builderState.draftQuestions.size > 1) {
                                    IconButton(onClick = { onRemoveManualQuestion(index) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Usuń pytanie"
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = q.questionText,
                                onValueChange = { txt ->
                                    onUpdateManualQuestion(index) { it.copy(questionText = txt) }
                                },
                                label = { Text("Treść pytania *") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = q.optionA,
                                onValueChange = { txt ->
                                    onUpdateManualQuestion(index) { it.copy(optionA = txt) }
                                },
                                label = { Text("Odpowiedź A *") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = q.optionB,
                                onValueChange = { txt ->
                                    onUpdateManualQuestion(index) { it.copy(optionB = txt) }
                                },
                                label = { Text("Odpowiedź B *") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = q.optionC,
                                onValueChange = { txt ->
                                    onUpdateManualQuestion(index) { it.copy(optionC = txt) }
                                },
                                label = { Text("Odpowiedź C *") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Poprawna:", style = MaterialTheme.typography.labelMedium)
                                listOf("A", "B", "C").forEachIndexed { optIdx, label ->
                                    FilterChip(
                                        selected = q.correctIndex == optIdx,
                                        onClick = {
                                            onUpdateManualQuestion(index) {
                                                it.copy(correctIndex = optIdx)
                                            }
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onAddManualQuestion,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_manual_question_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Dodaj kolejne pytanie")
                }

                if (!builderState.validationError.isNullOrBlank()) {
                    Text(
                        text = builderState.validationError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = onSaveManualQuiz,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_manual_quiz_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Zapisz własny test")
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
