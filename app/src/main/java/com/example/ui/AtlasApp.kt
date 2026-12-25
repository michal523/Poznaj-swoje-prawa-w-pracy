package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.AtlasAppContainer
import com.example.R
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.ArticleDetailScreen
import com.example.ui.screens.ArticleEditorScreen
import com.example.ui.screens.AtlasScreen
import com.example.ui.screens.CourseScreen
import com.example.ui.screens.CustomQuizBuilderScreen
import com.example.ui.screens.FlashcardScreen
import com.example.ui.screens.LessonReaderScreen
import com.example.ui.screens.QuizHubScreen
import com.example.ui.screens.QuizSessionScreen
import com.example.ui.viewmodel.AiAssistantViewModel
import com.example.ui.viewmodel.AtlasViewModel
import com.example.ui.viewmodel.CourseViewModel
import com.example.ui.viewmodel.FlashcardViewModel
import com.example.ui.viewmodel.QuizViewModel

private const val ROUTE_COURSE = "course"
private const val ROUTE_LESSON_READER = "lesson_reader/{lessonId}"
private const val ROUTE_ATLAS = "atlas"
private const val ROUTE_ARTICLE_DETAIL = "article_detail/{articleId}"
private const val ROUTE_ARTICLE_EDITOR = "article_editor"
private const val ROUTE_QUIZZES = "quizzes"
private const val ROUTE_QUIZ_SESSION = "quiz_session"
private const val ROUTE_QUIZ_BUILDER = "quiz_builder"
private const val ROUTE_FLASHCARDS = "flashcards"
private const val ROUTE_ASSISTANT = "assistant"

private data class TopDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TOP_DESTINATIONS = listOf(
    TopDestination(
        route = ROUTE_COURSE,
        labelRes = R.string.nav_course,
        selectedIcon = Icons.Filled.School,
        unselectedIcon = Icons.Outlined.School,
        testTag = "nav_tab_course"
    ),
    TopDestination(
        route = ROUTE_ATLAS,
        labelRes = R.string.nav_atlas,
        selectedIcon = Icons.Filled.MenuBook,
        unselectedIcon = Icons.Outlined.MenuBook,
        testTag = "nav_tab_atlas"
    ),
    TopDestination(
        route = ROUTE_QUIZZES,
        labelRes = R.string.nav_quizzes,
        selectedIcon = Icons.Filled.Quiz,
        unselectedIcon = Icons.Outlined.Quiz,
        testTag = "nav_tab_quizzes"
    ),
    TopDestination(
        route = ROUTE_FLASHCARDS,
        labelRes = R.string.nav_flashcards,
        selectedIcon = Icons.Filled.Style,
        unselectedIcon = Icons.Outlined.Style,
        testTag = "nav_tab_flashcards"
    ),
    TopDestination(
        route = ROUTE_ASSISTANT,
        labelRes = R.string.nav_assistant,
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_tab_assistant"
    )
)

@Composable
fun AtlasApp(container: AtlasAppContainer) {
    val navController = rememberNavController()

    val courseViewModel: CourseViewModel = viewModel(factory = CourseViewModel.factory(container))
    val atlasViewModel: AtlasViewModel = viewModel(factory = AtlasViewModel.factory(container))
    val quizViewModel: QuizViewModel = viewModel(factory = QuizViewModel.factory(container))
    val flashcardViewModel: FlashcardViewModel = viewModel(factory = FlashcardViewModel.factory(container))
    val assistantViewModel: AiAssistantViewModel = viewModel(factory = AiAssistantViewModel.factory(container))

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in TOP_DESTINATIONS.map { it.route }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showTopLevelNav && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TOP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TOP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_COURSE,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_COURSE) {
                        val state by courseViewModel.uiState.collectAsStateWithLifecycle()
                        CourseScreen(
                            uiState = state,
                            onSearchChange = courseViewModel::setSearchQuery,
                            onFilterChange = courseViewModel::setFilterMode,
                            onOpenLesson = { lessonId ->
                                navController.navigate("lesson_reader/$lessonId")
                            },
                            onStartLessonQuiz = { lesson ->
                                quizViewModel.startLessonQuiz(lesson)
                                navController.navigate(ROUTE_QUIZ_SESSION)
                            }
                        )
                    }

                    composable(
                        route = ROUTE_LESSON_READER,
                        arguments = listOf(navArgument("lessonId") { type = NavType.IntType })
                    ) { entry ->
                        val lessonId = entry.arguments?.getInt("lessonId") ?: 1
                        val courseState by courseViewModel.uiState.collectAsStateWithLifecycle()
                        val lesson = courseState.allLessons.firstOrNull { it.id == lessonId }
                        val idx = courseState.allLessons.indexOfFirst { it.id == lessonId }
                        val prevLesson = if (idx > 0) courseState.allLessons.getOrNull(idx - 1) else null
                        val nextLesson = if (idx >= 0) courseState.allLessons.getOrNull(idx + 1) else null
                        LessonReaderScreen(
                            lesson = lesson,
                            progress = courseState.progressMap[lessonId],
                            prevLesson = prevLesson,
                            nextLesson = nextLesson,
                            onBack = { navController.popBackStack() },
                            onToggleRead = courseViewModel::markLessonRead,
                            onOpenLesson = { targetId ->
                                navController.navigate("lesson_reader/$targetId") {
                                    popUpTo(ROUTE_LESSON_READER) { inclusive = true }
                                }
                            },
                            onStartQuiz = { target ->
                                quizViewModel.startLessonQuiz(target)
                                navController.navigate(ROUTE_QUIZ_SESSION)
                            }
                        )
                    }

                    composable(ROUTE_ATLAS) {
                        val state by atlasViewModel.uiState.collectAsStateWithLifecycle()
                        AtlasScreen(
                            uiState = state,
                            onSearchChange = atlasViewModel::setSearchQuery,
                            onSelectCategory = atlasViewModel::selectCategory,
                            onToggleBookmarkedFilter = atlasViewModel::toggleBookmarkedFilter,
                            onToggleBookmark = atlasViewModel::toggleBookmark,
                            onOpenArticle = { id ->
                                navController.navigate("article_detail/$id")
                            },
                            onCreateArticle = { catId ->
                                atlasViewModel.startNewArticleEditor(catId)
                                navController.navigate(ROUTE_ARTICLE_EDITOR)
                            },
                            onStartCategoryQuiz = { catId ->
                                quizViewModel.startCategoryPractice(catId)
                                navController.navigate(ROUTE_QUIZ_SESSION)
                            }
                        )
                    }

                    composable(
                        route = ROUTE_ARTICLE_DETAIL,
                        arguments = listOf(navArgument("articleId") { type = NavType.IntType })
                    ) { entry ->
                        val articleId = entry.arguments?.getInt("articleId") ?: 1
                        val articleFlow = remember(articleId) { atlasViewModel.observeArticle(articleId) }
                        val article by articleFlow.collectAsStateWithLifecycle(initialValue = null)
                        val relatedQuestions by atlasViewModel.relatedQuestions.collectAsStateWithLifecycle()

                        LaunchedEffect(article?.id) {
                            val art = article
                            if (art != null) {
                                atlasViewModel.loadRelatedQuestions(art.relatedIdsList(), art.categoryId)
                            }
                        }

                        ArticleDetailScreen(
                            article = article,
                            relatedQuestions = relatedQuestions,
                            onBack = { navController.popBackStack() },
                            onToggleBookmark = atlasViewModel::toggleBookmark,
                            onEditArticle = { art ->
                                atlasViewModel.startEditArticle(art)
                                navController.navigate(ROUTE_ARTICLE_EDITOR)
                            },
                            onDeleteArticle = { id ->
                                atlasViewModel.deleteUserArticle(id) {
                                    navController.popBackStack()
                                }
                            },
                            onStartMiniQuiz = { art, ids ->
                                quizViewModel.startMiniQuizFromIds(
                                    title = "Mini-quiz: ${art.title}",
                                    categoryId = art.categoryId,
                                    questionIds = ids
                                )
                                navController.navigate(ROUTE_QUIZ_SESSION)
                            },
                            onAskAi = { questionPrompt ->
                                navigateTopLevel(ROUTE_ASSISTANT)
                                assistantViewModel.sendMessage(questionPrompt)
                            }
                        )
                    }

                    composable(ROUTE_ARTICLE_EDITOR) {
                        val editorState by atlasViewModel.editorState.collectAsStateWithLifecycle()
                        ArticleEditorScreen(
                            editorState = editorState,
                            onUpdateState = atlasViewModel::updateEditor,
                            onGenerateWithAi = atlasViewModel::generateArticleWithAi,
                            onSave = {
                                atlasViewModel.saveEditorArticle { savedId ->
                                    navController.popBackStack()
                                    navController.navigate("article_detail/$savedId")
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ROUTE_QUIZZES) {
                        val hubState by quizViewModel.hubState.collectAsStateWithLifecycle()
                        val sessionState by quizViewModel.sessionState.collectAsStateWithLifecycle()

                        LaunchedEffect(sessionState.isActive) {
                            if (sessionState.isActive) {
                                navController.navigate(ROUTE_QUIZ_SESSION)
                            }
                        }

                        QuizHubScreen(
                            hubState = hubState,
                            emptyMessage = sessionState.emptyMessage,
                            onDismissEmptyMessage = quizViewModel::clearEmptyMessage,
                            onStartExam = { count ->
                                quizViewModel.startExamSimulation(count)
                            },
                            onStartCategoryQuiz = { catId ->
                                quizViewModel.startCategoryPractice(catId)
                            },
                            onStartMistakesReview = {
                                quizViewModel.startMistakesReview()
                            },
                            onStartCustomQuiz = { quizId ->
                                quizViewModel.startCustomQuiz(quizId)
                            },
                            onDeleteCustomQuiz = quizViewModel::deleteCustomQuiz,
                            onOpenQuizBuilder = {
                                quizViewModel.resetBuilder()
                                navController.navigate(ROUTE_QUIZ_BUILDER)
                            }
                        )
                    }

                    composable(ROUTE_QUIZ_SESSION) {
                        val sessionState by quizViewModel.sessionState.collectAsStateWithLifecycle()
                        QuizSessionScreen(
                            sessionState = sessionState,
                            onSelectAnswer = quizViewModel::selectAnswer,
                            onNextQuestion = quizViewModel::nextQuestion,
                            onPreviousQuestion = quizViewModel::previousQuestion,
                            onExplainWithAi = { quizViewModel.explainCurrentQuestionWithAi() },
                            onFollowUpInputChange = quizViewModel::updateFollowUpInput,
                            onSendFollowUp = quizViewModel::sendFollowUpQuestion,
                            onClearFollowUp = quizViewModel::clearFollowUpThread,
                            onFinishEarly = quizViewModel::finishQuiz,
                            onExit = {
                                quizViewModel.exitQuiz()
                                navController.popBackStack()
                            }
                        )
                    }

                    composable(ROUTE_QUIZ_BUILDER) {
                        val builderState by quizViewModel.builderState.collectAsStateWithLifecycle()
                        CustomQuizBuilderScreen(
                            builderState = builderState,
                            onUpdateBuilder = quizViewModel::updateBuilder,
                            onAddManualQuestion = quizViewModel::addManualDraftQuestion,
                            onUpdateManualQuestion = quizViewModel::updateManualDraftQuestion,
                            onRemoveManualQuestion = quizViewModel::removeManualDraftQuestion,
                            onGenerateWithAi = {
                                quizViewModel.generateAiCustomQuiz { createdQuizId ->
                                    navController.popBackStack()
                                    quizViewModel.startCustomQuiz(createdQuizId)
                                    navController.navigate(ROUTE_QUIZ_SESSION)
                                }
                            },
                            onSaveManualQuiz = {
                                quizViewModel.saveManualCustomQuiz { createdQuizId ->
                                    navController.popBackStack()
                                    quizViewModel.startCustomQuiz(createdQuizId)
                                    navController.navigate(ROUTE_QUIZ_SESSION)
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(ROUTE_FLASHCARDS) {
                        val state by flashcardViewModel.uiState.collectAsStateWithLifecycle()
                        FlashcardScreen(
                            uiState = state,
                            onSelectCategory = flashcardViewModel::selectCategory,
                            onToggleNeedsReviewOnly = flashcardViewModel::toggleNeedsReviewOnly,
                            onFlipCard = flashcardViewModel::flipCard,
                            onNextCard = flashcardViewModel::nextCard,
                            onPreviousCard = flashcardViewModel::previousCard,
                            onShuffleDeck = flashcardViewModel::shuffleDeck,
                            onMarkMastered = flashcardViewModel::markMastered,
                            onExplainWithAi = flashcardViewModel::explainCurrentCardWithAi,
                            onFollowUpInputChange = flashcardViewModel::updateFollowUpInput,
                            onSendFollowUp = flashcardViewModel::sendFollowUpQuestion,
                            onClearFollowUp = flashcardViewModel::clearFollowUpThread
                        )
                    }

                    composable(ROUTE_ASSISTANT) {
                        val state by assistantViewModel.uiState.collectAsStateWithLifecycle()
                        AiAssistantScreen(
                            uiState = state,
                            onInputChange = assistantViewModel::updateInput,
                            onSend = { assistantViewModel.sendMessage() },
                            onQuickPrompt = { prompt -> assistantViewModel.sendMessage(prompt) },
                            onResetConversation = assistantViewModel::resetConversation,
                            onSaveAsArticle = { msg -> assistantViewModel.saveMessageAsArticle(msg) },
                            onCreateQuiz = { msg -> assistantViewModel.createQuizFromMessage(msg) },
                            onOpenSavedArticle = { articleId ->
                                navController.navigate("article_detail/$articleId")
                            },
                            onStartGeneratedQuiz = { quizId ->
                                quizViewModel.startCustomQuiz(quizId)
                                navController.navigate(ROUTE_QUIZ_SESSION)
                            },
                            onDismissFeedback = assistantViewModel::clearFeedback,
                            onSelectFirebaseModel = assistantViewModel::selectFirebaseModel,
                            onSelectAiProfile = assistantViewModel::selectAiProfile,
                            onSaveAiProfile = assistantViewModel::saveAiProfile,
                            onDeleteAiProfile = assistantViewModel::deleteAiProfile
                        )
                    }
                }
            }
        }
    }
}
