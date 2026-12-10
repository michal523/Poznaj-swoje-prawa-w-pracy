package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AiProviderType
import com.example.data.repository.ActiveAiSelection
import com.example.data.repository.AiConfigStore
import com.example.ui.viewmodel.SavedAiProfileUi

private val EXTERNAL_PROVIDERS = listOf(
    AiProviderType.GEMINI_API,
    AiProviderType.OPENAI,
    AiProviderType.ANTHROPIC,
    AiProviderType.GROQ,
    AiProviderType.OPENROUTER,
    AiProviderType.CUSTOM_OPENAI
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiSettingsBottomSheet(
    activeSelection: ActiveAiSelection,
    savedProfiles: List<SavedAiProfileUi>,
    onSelectFirebaseModel: (String) -> Unit,
    onSelectProfile: (String) -> Unit,
    onSaveProfile: (
        name: String,
        providerType: AiProviderType,
        modelId: String,
        baseUrl: String,
        apiKey: String
    ) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showAddForm by remember { mutableStateOf(false) }
    var selectedProvider by remember { mutableStateOf(AiProviderType.OPENAI) }
    var profileName by remember { mutableStateOf("") }
    var modelId by remember { mutableStateOf(AiProviderType.OPENAI.defaultModel) }
    var baseUrl by remember { mutableStateOf(AiProviderType.OPENAI.defaultBaseUrl) }
    var apiKey by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Model i dostawcy AI",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Wybrany silnik działa w Asystencie, wyjaśnieniach pytań oraz generatorach testów i artykułów.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text("Gotowe")
                }
            }

            // Section 1: Built-in Firebase models
            Text(
                text = "WBUDOWANE MODELE FIREBASE AI (BEZ KLUCZA)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AiConfigStore.FIREBASE_MODELS.forEach { option ->
                    val isSelected = activeSelection.isFirebase && activeSelection.modelId == option.id
                    Surface(
                        onClick = { onSelectFirebaseModel(option.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("firebase_model_${option.id}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.background
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { onSelectFirebaseModel(option.id) }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = option.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = option.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = option.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

            // Section 2: Saved external APIs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "WŁASNE API (${savedProfiles.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                OutlinedButton(
                    onClick = { showAddForm = !showAddForm },
                    modifier = Modifier.testTag("toggle_add_api_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (showAddForm) "Ukryj formularz" else "Dodaj API")
                }
            }

            if (savedProfiles.isEmpty() && !showAddForm) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Możesz dodać własny klucz Gemini AI Studio, OpenAI, Anthropic Claude, Groq, OpenRouter lub serwer zgodny z OpenAI. Klucze zapisywane są wyłącznie na tym urządzeniu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            savedProfiles.forEach { item ->
                Surface(
                    onClick = { onSelectProfile(item.entity.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("saved_api_profile_${item.entity.id}"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (item.isActive) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.background
                    },
                    border = BorderStroke(
                        width = if (item.isActive) 1.5.dp else 1.dp,
                        color = if (item.isActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = item.isActive,
                            onClick = { onSelectProfile(item.entity.id) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = item.entity.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (item.isActive) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = "Aktywny profil",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${item.providerType.displayName} • ${item.entity.modelId} • ${item.maskedKeyHint}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onDeleteProfile(item.entity.id) },
                            modifier = Modifier.testTag("delete_ai_profile_${item.entity.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Usuń profil ${item.entity.name}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Section 3: Add new API form
            if (showAddForm) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.background,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SmartToy,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Nowe połączenie API",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Text(
                            text = "Wybierz dostawcę",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EXTERNAL_PROVIDERS.forEach { provider ->
                                FilterChip(
                                    selected = selectedProvider == provider,
                                    onClick = {
                                        selectedProvider = provider
                                        modelId = provider.defaultModel
                                        baseUrl = provider.defaultBaseUrl
                                        formError = null
                                    },
                                    label = { Text(provider.displayName) },
                                    modifier = Modifier.testTag("provider_chip_${provider.name}")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = profileName,
                            onValueChange = {
                                profileName = it
                                formError = null
                            },
                            label = { Text("Nazwa własna (opcjonalnie)") },
                            placeholder = { Text(selectedProvider.displayName) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("api_profile_name_input")
                        )

                        OutlinedTextField(
                            value = modelId,
                            onValueChange = {
                                modelId = it
                                formError = null
                            },
                            label = { Text("Identyfikator modelu") },
                            placeholder = { Text(selectedProvider.defaultModel) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("api_model_id_input")
                        )

                        if (selectedProvider.suggestedModels.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                selectedProvider.suggestedModels.forEach { suggested ->
                                    SuggestionChip(
                                        onClick = { modelId = suggested },
                                        label = { Text(suggested, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = {
                                baseUrl = it
                                formError = null
                            },
                            label = { Text("Base URL") },
                            placeholder = { Text(selectedProvider.defaultBaseUrl) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("api_base_url_input")
                        )

                        OutlinedTextField(
                            value = apiKey,
                            onValueChange = {
                                apiKey = it
                                formError = null
                            },
                            label = {
                                Text(
                                    if (selectedProvider.requiresApiKey) "Klucz API"
                                    else "Klucz API (opcjonalny dla lokalnego serwera)"
                                )
                            },
                            placeholder = { Text("Wklej tajny klucz API…") },
                            singleLine = true,
                            visualTransformation = if (showApiKey) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(onClick = { showApiKey = !showApiKey }) {
                                    Icon(
                                        imageVector = if (showApiKey) {
                                            Icons.Outlined.VisibilityOff
                                        } else {
                                            Icons.Outlined.Visibility
                                        },
                                        contentDescription = if (showApiKey) "Ukryj klucz" else "Pokaż klucz"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("api_key_input")
                        )

                        if (formError != null) {
                            Text(
                                text = formError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = {
                                showAddForm = false
                                formError = null
                            }) {
                                Text("Anuluj")
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val cleanUrl = baseUrl.trim()
                                    val cleanModel = modelId.trim()
                                    val cleanKey = apiKey.trim()
                                    val validProtocol = cleanUrl.startsWith("https://") ||
                                        cleanUrl.startsWith("http://localhost") ||
                                        cleanUrl.startsWith("http://127.0.0.1") ||
                                        cleanUrl.startsWith("http://10.0.2.2") ||
                                        cleanUrl.startsWith("http://192.168.")
                                    when {
                                        cleanModel.isEmpty() ->
                                            formError = "Podaj nazwę modelu (np. ${selectedProvider.defaultModel})."
                                        !validProtocol ->
                                            formError = "Adres Base URL musi zaczynać się od https://."
                                        selectedProvider.requiresApiKey && cleanKey.isEmpty() ->
                                            formError = "Wklej klucz API dla wybranego dostawcy."
                                        else -> {
                                            onSaveProfile(
                                                profileName.ifBlank { selectedProvider.displayName },
                                                selectedProvider,
                                                cleanModel,
                                                cleanUrl,
                                                cleanKey
                                            )
                                            profileName = ""
                                            apiKey = ""
                                            formError = null
                                            showAddForm = false
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("save_ai_profile_button")
                            ) {
                                Text("Zapisz i użyj")
                            }
                        }
                    }
                }
            }
        }
    }
}
