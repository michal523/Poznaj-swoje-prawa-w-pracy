package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.model.ContestCatalog
import com.example.ui.components.AiExplanationPanel
import com.example.ui.components.AiFollowUpDrawer
import com.example.ui.components.CategoryBadge
import com.example.ui.components.OfflineExplanationCard
import com.example.ui.viewmodel.QuizSessionUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizSessionScreen(
    sessionState: QuizSessionUiState,
    onSelectAnswer: (Int) -> Unit,
    onNextQuestion: () -> Unit,
    onPreviousQuestion: () -> Unit,
    onExplainWithAi: () -> Unit,
    onFollowUpInputChange: (String) -> Unit,
    onSendFollowUp: (String?) -> Unit,
    onClearFollowUp: () -> Unit,
    onFinishEarly: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        onExit()
    }

    if (sessionState.isFinished) {
        QuizResultsView(
            sessionState = sessionState,
            onDone = onExit,
            modifier = modifier
        )
        return
    }

    val question = sessionState.currentQuestion
    val total = sessionState.questions.size.coerceAtLeast(1)
    val selectedOption = sessionState.currentSelectedOption
    val isAnswered = selectedOption != null

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = sessionState.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1
                        )
                        Text(
                            text = "Pytanie ${sessionState.currentIndex + 1} z $total",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onExit,
                        modifier = Modifier.testTag("exit_quiz_button")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Zakończ quiz")
                    }
                },
                actions = {
                    if (sessionState.isTimed) {
                        val min = sessionState.remainingSeconds / 60
                        val sec = sessionState.remainingSeconds % 60
                        val urgent = sessionState.remainingSeconds <= 120
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (urgent) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Timer,
                                    contentDescription = "Pozostały czas",
                                    tint = if (urgent) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "%02d:%02d".format(min, sec),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (urgent) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = onFinishEarly,
                            modifier = Modifier.padding(end = 10.dp)
                        ) {
                            Text("Zakończ")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        if (question == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Brak pytań w sesji.")
            }
            return@Scaffold
        }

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
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LinearProgressIndicator(
                    progress = { (sessionState.currentIndex + 1).toFloat() / total.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryBadge(categoryId = question.categoryId)
                    Text(
                        text = "#${question.id}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = question.questionText,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(18.dp)
                    )
                }

                val options = listOf(question.optionA, question.optionB, question.optionC)
                val letters = listOf("A", "B", "C")

                options.forEachIndexed { idx, optText ->
                    val isSelected = selectedOption == idx
                    val isCorrectOption = question.correctIndex == idx

                    val containerColor = when {
                        !isAnswered -> MaterialTheme.colorScheme.surface
                        isCorrectOption -> MaterialTheme.colorScheme.tertiaryContainer
                        isSelected -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val borderColor = when {
                        !isAnswered -> MaterialTheme.colorScheme.outline
                        isCorrectOption -> MaterialTheme.colorScheme.tertiary
                        isSelected -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.outline
                    }
                    val textColor = when {
                        !isAnswered -> MaterialTheme.colorScheme.onSurface
                        isCorrectOption -> MaterialTheme.colorScheme.onTertiaryContainer
                        isSelected -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Surface(
                        onClick = { onSelectAnswer(idx) },
                        enabled = !isAnswered,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quiz_option_$idx"),
                        shape = RoundedCornerShape(16.dp),
                        color = containerColor,
                        border = BorderStroke(if (isSelected || (isAnswered && isCorrectOption)) 1.5.dp else 1.dp, borderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isAnswered && isCorrectOption) MaterialTheme.colorScheme.tertiary
                                else if (isAnswered && isSelected) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = letters[idx],
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isAnswered && (isCorrectOption || isSelected)) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            Text(
                                text = optText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = textColor,
                                modifier = Modifier.weight(1f)
                            )
                            if (isAnswered && isCorrectOption) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = "Poprawna odpowiedź",
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            } else if (isAnswered && isSelected) {
                                Icon(
                                    imageVector = Icons.Outlined.Cancel,
                                    contentDescription = "Błędna odpowiedź",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                if (isAnswered) {
                    OfflineExplanationCard(
                        question = question,
                        isCorrect = selectedOption == question.correctIndex
                    )

                    OutlinedButton(
                        onClick = onExplainWithAi,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("explain_ai_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_explain_ai))
                    }

                    AiExplanationPanel(
                        state = sessionState.aiExplanationState,
                        onRetry = onExplainWithAi
                    )

                    if (sessionState.isAiDrawerOpen) {
                        AiFollowUpDrawer(
                            turns = sessionState.aiFollowUpTurns,
                            input = sessionState.aiFollowUpInput,
                            isSending = sessionState.aiFollowUpSending,
                            streamingText = sessionState.aiFollowUpStreaming,
                            errorMessage = sessionState.aiFollowUpError,
                            onInputChange = onFollowUpInputChange,
                            onSend = onSendFollowUp,
                            onClear = onClearFollowUp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onPreviousQuestion,
                        enabled = sessionState.currentIndex > 0,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Poprzednie")
                    }
                    Button(
                        onClick = onNextQuestion,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quiz_next_button")
                    ) {
                        Text(
                            if (sessionState.currentIndex + 1 == total) "Zakończ test" else "Następne"
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuizResultsView(
    sessionState: QuizSessionUiState,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val total = sessionState.questions.size.coerceAtLeast(1)
    val correct = sessionState.correctCount
    val pct = (correct * 100) / total
    val missedQuestions = sessionState.questions.filter { q ->
        sessionState.selectedAnswers[q.id] != q.correctIndex
    }
    val categoryStats = sessionState.questions
        .groupBy { it.categoryId }
        .entries
        .sortedBy { it.key }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Podsumowanie testu") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.Outlined.Close, contentDescription = "Zamknij")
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
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (pct >= 70) MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EmojiEvents,
                                contentDescription = null,
                                tint = if (pct >= 70) MaterialTheme.colorScheme.tertiary
                                else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Poprawne odpowiedzi: $correct z $total",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Czas: ${sessionState.elapsedSeconds / 60} min ${sessionState.elapsedSeconds % 60} s",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "Wynik według działów",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                items(categoryStats, key = { "stat_${it.key}" }) { (catId, qs) ->
                    val catCorrect = qs.count { q -> sessionState.selectedAnswers[q.id] == q.correctIndex }
                    val info = ContestCatalog.byId(catId)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = info.name,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "$catCorrect / ${qs.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (missedQuestions.isNotEmpty()) {
                    item {
                        Text(
                            text = "Błędne lub pominięte pytania (${missedQuestions.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    items(missedQuestions, key = { "missed_${it.id}" }) { q ->
                        val correctLetter = listOf("A", "B", "C").getOrElse(q.correctIndex) { "A" }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                CategoryBadge(categoryId = q.categoryId, useShortName = true)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = q.questionText,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Poprawna odpowiedź ($correctLetter): ${q.optionAt(q.correctIndex)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    fontWeight = FontWeight.Medium
                                )
                                if (!q.legalBasis.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = q.legalBasis,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (!q.explanation.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = q.explanation,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = onDone,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("quiz_finish_done_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Wróć do quizów")
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}
