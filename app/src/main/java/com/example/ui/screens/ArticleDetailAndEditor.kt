package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ArticleEntity
import com.example.data.local.QuestionEntity
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CategoryPickerRow
import com.example.ui.components.SourceTag
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.pastelForCategory
import com.example.ui.viewmodel.AiDraftState
import com.example.ui.viewmodel.ArticleEditorState
import java.io.File
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArticleDetailScreen(
    article: ArticleEntity?,
    relatedQuestions: List<QuestionEntity>,
    onBack: () -> Unit,
    onToggleBookmark: (ArticleEntity) -> Unit,
    onEditArticle: (ArticleEntity) -> Unit,
    onDeleteArticle: (Int) -> Unit,
    onStartMiniQuiz: (ArticleEntity, List<Int>) -> Unit,
    onAskAi: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Poradnik prawny") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("article_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    if (article != null) {
                        IconButton(
                            onClick = { onToggleBookmark(article) },
                            modifier = Modifier.testTag("article_detail_bookmark_button")
                        ) {
                            Icon(
                                imageVector = if (article.isBookmarked) {
                                    Icons.Filled.Bookmark
                                } else {
                                    Icons.Outlined.BookmarkBorder
                                },
                                contentDescription = "Zakładka"
                            )
                        }
                        if (article.source != ArticleEntity.SOURCE_BUILTIN) {
                            IconButton(
                                onClick = { onEditArticle(article) },
                                modifier = Modifier.testTag("article_edit_button")
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edytuj")
                            }
                            IconButton(
                                onClick = { onDeleteArticle(article.id) },
                                modifier = Modifier.testTag("article_delete_button")
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Usuń")
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        if (article == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val isDark = LocalIsDarkTheme.current
        val pastel = pastelForCategory(article.categoryId, isDark)
        val takeaways = article.takeawaysList()
        val paragraphs = article.content.split("\n\n").filter { it.isNotBlank() }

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
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!article.imageUri.isNullOrBlank()) {
                    item {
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
                                .height(200.dp)
                                .clip(RoundedCornerShape(18.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                }

                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryBadge(categoryId = article.categoryId)
                        SourceTag(source = article.source)
                        Text(
                            text = "${article.readingMinutes} min",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item {
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = article.subtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Gavel,
                                contentDescription = "Podstawa prawna",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Podstawa prawna: ${article.legalBasis}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (takeaways.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = pastel.container,
                            border = BorderStroke(1.dp, pastel.border)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "W pigułce na konkurs",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = pastel.onContainer
                                )
                                takeaways.forEach { point ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CheckCircleOutline,
                                            contentDescription = null,
                                            tint = pastel.onContainer,
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(16.dp)
                                        )
                                        Text(
                                            text = point,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = pastel.onContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                items(paragraphs) { paragraph ->
                    Text(
                        text = paragraph.trim(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                item {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val ids = relatedQuestions.map { it.id }
                                onStartMiniQuiz(article, ids)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("article_mini_quiz_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Quiz,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mini-quiz")
                        }

                        OutlinedButton(
                            onClick = {
                                onAskAi("Wyjaśnij najważniejsze wyjątki i haczyki konkursowe dotyczące tematu: ${article.title} (${article.legalBasis}).")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("article_ask_ai_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Dopytaj AI")
                        }
                    }
                }

                if (relatedQuestions.isNotEmpty()) {
                    item {
                        Text(
                            text = "Powiązane pytania z bazy (${relatedQuestions.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    items(relatedQuestions, key = { "rel_${it.id}" }) { q ->
                        val ansLetter = listOf("A", "B", "C").getOrElse(q.correctIndex) { "A" }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = q.questionText,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Odpowiedź $ansLetter: ${q.optionAt(q.correctIndex)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArticleEditorScreen(
    editorState: ArticleEditorState,
    onUpdateState: ((ArticleEditorState) -> ArticleEditorState) -> Unit,
    onGenerateWithAi: () -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val localPath = copyUriToInternalFile(context, uri)
            if (localPath != null) {
                onUpdateState { it.copy(imageUri = localPath) }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (editorState.editingArticleId == null) "Nowy artykuł" else "Edytuj artykuł"
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("editor_back_button")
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
                // AI Article Generator card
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
                                text = "Generator artykułu AI",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Podaj zagadnienie, a AI przygotuje tytuł, podstawę prawną, punkty „W pigułce” oraz treść do dalszej edycji.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = editorState.aiTopicPrompt,
                            onValueChange = { txt -> onUpdateState { it.copy(aiTopicPrompt = txt) } },
                            label = { Text("Temat dla AI (np. Umowa zlecenie a stosunek pracy)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("article_ai_topic_input"),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = onGenerateWithAi,
                                enabled = editorState.aiDraftState !is AiDraftState.Loading,
                                modifier = Modifier.testTag("generate_article_ai_button")
                            ) {
                                if (editorState.aiDraftState is AiDraftState.Loading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Generuję…")
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Wygeneruj szkic AI")
                                }
                            }
                            if (editorState.aiDraftState is AiDraftState.Generated) {
                                Text(
                                    text = "Gotowe! Sprawdź i zapisz.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                        if (editorState.aiDraftState is AiDraftState.Error) {
                            Text(
                                text = editorState.aiDraftState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                Text(
                    text = "Dział konkursu",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                CategoryPickerRow(
                    selectedCategoryId = editorState.categoryId,
                    onSelectCategory = { id -> onUpdateState { it.copy(categoryId = id) } }
                )

                OutlinedTextField(
                    value = editorState.title,
                    onValueChange = { txt -> onUpdateState { it.copy(title = txt) } },
                    label = { Text("Tytuł artykułu *") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("article_title_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = editorState.subtitle,
                    onValueChange = { txt -> onUpdateState { it.copy(subtitle = txt) } },
                    label = { Text("Krótkie wprowadzenie") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("article_subtitle_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = editorState.legalBasis,
                    onValueChange = { txt -> onUpdateState { it.copy(legalBasis = txt) } },
                    label = { Text("Podstawa prawna (np. Art. 22 KP)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("article_legal_basis_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = editorState.takeawaysText,
                    onValueChange = { txt -> onUpdateState { it.copy(takeawaysText = txt) } },
                    label = { Text("W pigułce (każdy punkt w nowej linii)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("article_takeaways_input"),
                    minLines = 3,
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = editorState.content,
                    onValueChange = { txt -> onUpdateState { it.copy(content = txt) } },
                    label = { Text("Treść opracowania *") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("article_content_input"),
                    minLines = 6,
                    shape = RoundedCornerShape(12.dp)
                )

                // Zero-permission Photo Picker for optional article illustration
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("pick_article_image_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (editorState.imageUri == null) "Dodaj ilustrację" else "Zmień ilustrację")
                    }

                    if (editorState.imageUri != null) {
                        OutlinedButton(
                            onClick = { onUpdateState { it.copy(imageUri = null) } },
                            modifier = Modifier.testTag("remove_article_image_button")
                        ) {
                            Text("Usuń zdjęcie")
                        }
                    }
                }

                if (!editorState.imageUri.isNullOrBlank()) {
                    AsyncImage(
                        model = File(editorState.imageUri),
                        contentDescription = "Wybrana ilustracja artykułu",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop
                    )
                }

                if (!editorState.validationError.isNullOrBlank()) {
                    Text(
                        text = editorState.validationError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = onSave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_article_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "Zapisz artykuł w Atlasie",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

private fun copyUriToInternalFile(context: Context, uri: Uri): String? {
    return try {
        val dir = File(context.filesDir, "article_images")
        if (!dir.exists()) dir.mkdirs()
        val dest = File(dir, "img_${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        dest.absolutePath
    } catch (_: Exception) {
        null
    }
}
