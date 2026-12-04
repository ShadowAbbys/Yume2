package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.local.AiMacroEntity
import com.example.data.local.AiProfileEntity
import com.example.data.local.MacroCategory
import com.example.data.local.RelationshipStatsLogic
import com.example.macro.MacroPermissionHelper
import com.example.ui.components.AssignMacroToChatsDialog
import com.example.ui.components.CategoryManagerDialog
import com.example.ui.components.CreateOrRenameCategoryDialog
import com.example.ui.components.InstalledAppIcon
import com.example.ui.components.MacroRuleEditorDialog
import com.example.ui.components.PersonaAvatar
import com.example.ui.theme.NexoThemeTokens
import kotlinx.coroutines.launch

private enum class MacroScopeFilter {
    ALL,
    GLOBAL_ONLY,
    CHARACTER_ONLY
}

@Composable
fun MacrosScreen(
    allMacros: List<AiMacroEntity>,
    profiles: List<AiProfileEntity>,
    categories: List<String>,
    showBackButton: Boolean = false,
    applyHeaderTopPadding: Boolean = true,
    onBackClick: () -> Unit = {},
    onOpenMacroPermissions: () -> Unit = {},
    onSaveMacro: (
        existingId: Long?,
        personaId: String?,
        title: String,
        targetPackage: String,
        targetAppName: String,
        triggerContext: String,
        cooldownMinutes: Int,
        isEnabled: Boolean,
        isGlobal: Boolean,
        category: String,
        assignedPersonaIds: List<String>,
        allowReply: Boolean,
        maxReplyTurns: Int
    ) -> Unit,
    onToggleMacro: (Long, Boolean) -> Unit,
    onDeleteMacro: (Long) -> Unit,
    onTestMacro: suspend (AiMacroEntity, String?) -> Result<String>,
    onMoveMacroCategory: (Long, String) -> Unit,
    onUpdateGlobalAssignments: (Long, List<String>) -> Unit,
    onCloneMacroToPersonas: (Long, List<String>) -> Unit,
    onPromoteMacroToGlobal: (Long) -> Unit,
    onAddCategory: (String) -> Unit,
    onRenameCategory: (String, String) -> Unit,
    onDeleteCategory: (String) -> Unit,
    justCharacterEventEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val extended = NexoThemeTokens.colors
    val scope = rememberCoroutineScope()

    var hasAllMacroPerms by remember {
        mutableStateOf(MacroPermissionHelper.hasAllMacroPermissions(context))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAllMacroPerms = MacroPermissionHelper.hasAllMacroPermissions(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var scopeFilter by rememberSaveable { mutableStateOf(MacroScopeFilter.ALL) }
    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }

    var editingMacro by remember { mutableStateOf<AiMacroEntity?>(null) }
    var showCreateEditor by remember { mutableStateOf(false) }
    var prefilledCategoryForCreate by remember { mutableStateOf(MacroCategory.GENERAL) }
    var showCategoryManager by remember { mutableStateOf(false) }
    var showQuickAddCategory by remember { mutableStateOf(false) }
    var reuseTargetMacro by remember { mutableStateOf<AiMacroEntity?>(null) }

    var testingMacroId by remember { mutableStateOf<Long?>(null) }
    var testFeedback by remember { mutableStateOf<Pair<Long, String>?>(null) }

    val profilesById = remember(profiles) { profiles.associateBy { it.id } }
    val obsessiveProfile = remember(profiles, justCharacterEventEnabled) {
        profiles.firstOrNull {
            RelationshipStatsLogic.isObsessiveLoveActive(
                profile = it,
                justCharacterEventEnabled = justCharacterEventEnabled
            )
        }
    }

    val macroCountsByCategory = remember(allMacros, categories) {
        val map = mutableMapOf<String, Int>()
        categories.forEach { cat ->
            map[cat] = allMacros.count {
                MacroCategory.normalize(it.category).equals(cat, ignoreCase = true)
            }
        }
        map
    }

    val filteredMacros = remember(allMacros, scopeFilter, selectedCategory, searchQuery, profilesById) {
        val q = searchQuery.trim()
        allMacros.filter { macro ->
            val scopeOk = when (scopeFilter) {
                MacroScopeFilter.ALL -> true
                MacroScopeFilter.GLOBAL_ONLY -> macro.isGlobal
                MacroScopeFilter.CHARACTER_ONLY -> !macro.isGlobal
            }
            val catOk = selectedCategory == null ||
                MacroCategory.normalize(macro.category).equals(selectedCategory, ignoreCase = true)
            val ownerName = macro.personaId?.let { profilesById[it]?.displayName() }.orEmpty()
            val queryOk = q.isBlank() ||
                macro.title.contains(q, ignoreCase = true) ||
                macro.targetAppName.contains(q, ignoreCase = true) ||
                macro.targetPackage.contains(q, ignoreCase = true) ||
                macro.category.contains(q, ignoreCase = true) ||
                macro.triggerContext.contains(q, ignoreCase = true) ||
                ownerName.contains(q, ignoreCase = true)
            scopeOk && catOk && queryOk
        }
    }

    val groupedByCategory = remember(filteredMacros, categories) {
        val orderedCats = categories.toMutableList()
        filteredMacros.forEach { macro ->
            val cat = MacroCategory.normalize(macro.category)
            if (orderedCats.none { it.equals(cat, ignoreCase = true) }) {
                orderedCats.add(cat)
            }
        }
        orderedCats.mapNotNull { cat ->
            val items = filteredMacros.filter {
                MacroCategory.normalize(it.category).equals(cat, ignoreCase = true)
            }
            if (items.isEmpty()) null else cat to items
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .then(if (applyHeaderTopPadding) Modifier.statusBarsPadding() else Modifier)
            .then(if (showBackButton) Modifier.navigationBarsPadding() else Modifier)
    ) {
        if (showBackButton) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("macros_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.macros_screen_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(
                            R.string.macros_count_summary,
                            allMacros.size,
                            allMacros.count { it.isEnabled }
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = {
                        prefilledCategoryForCreate = selectedCategory ?: MacroCategory.GENERAL
                        editingMacro = null
                        showCreateEditor = true
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(42.dp)
                        .testTag("macros_create_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.macros_new_cta))
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.macros_screen_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        prefilledCategoryForCreate = selectedCategory ?: MacroCategory.GENERAL
                        editingMacro = null
                        showCreateEditor = true
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(42.dp)
                        .testTag("macros_create_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.macros_new_cta))
                }
            }
        }

        // Permissions + Search + Filters
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            if (obsessiveProfile != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = extended.obsessiveContainer,
                    border = BorderStroke(1.2.dp, extended.obsessiveAccent.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("macros_obsessive_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = extended.obsessiveAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(
                                R.string.macros_obsessive_banner,
                                obsessiveProfile.displayName()
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = extended.obsessiveOnContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            val permColor = if (hasAllMacroPerms) extended.onlineDot else extended.warningAccent
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = permColor.copy(alpha = 0.11f),
                border = BorderStroke(1.dp, permColor.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenMacroPermissions)
                    .testTag("macros_permissions_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = if (hasAllMacroPerms) {
                            Icons.Rounded.NotificationsActive
                        } else {
                            Icons.Rounded.WarningAmber
                        },
                        contentDescription = null,
                        tint = permColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(
                            if (hasAllMacroPerms) {
                                R.string.macros_perms_ready_pill
                            } else {
                                R.string.macros_perms_needed_pill
                            }
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = stringResource(
                            R.string.macros_count_summary,
                            allMacros.size,
                            allMacros.count { it.isEnabled }
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.macros_search_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel))
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = extended.subtleBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("macros_search_input")
            )

            // Scope filter row + category manager icon
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = scopeFilter == MacroScopeFilter.ALL,
                        onClick = { scopeFilter = MacroScopeFilter.ALL },
                        label = { Text(stringResource(R.string.macros_filter_all)) },
                        modifier = Modifier.testTag("macros_scope_filter_all")
                    )
                    FilterChip(
                        selected = scopeFilter == MacroScopeFilter.GLOBAL_ONLY,
                        onClick = { scopeFilter = MacroScopeFilter.GLOBAL_ONLY },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text(stringResource(R.string.macros_filter_global)) },
                        modifier = Modifier.testTag("macros_scope_filter_global")
                    )
                    FilterChip(
                        selected = scopeFilter == MacroScopeFilter.CHARACTER_ONLY,
                        onClick = { scopeFilter = MacroScopeFilter.CHARACTER_ONLY },
                        label = { Text(stringResource(R.string.macros_filter_character)) },
                        modifier = Modifier.testTag("macros_scope_filter_character")
                    )
                }

                IconButton(
                    onClick = { showCategoryManager = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("macros_manage_categories_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = stringResource(R.string.macros_category_manage),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Horizontal category chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("${stringResource(R.string.macros_category_all)} (${allMacros.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("macros_cat_chip_all")
                )
                categories.forEach { cat ->
                    val count = macroCountsByCategory[cat] ?: 0
                    val isSelected = selectedCategory?.equals(cat, ignoreCase = true) == true
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCategory = if (isSelected) null else cat },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Label,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text("$cat ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("macros_cat_chip_$cat")
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = { showQuickAddCategory = true },
                    label = { Text(stringResource(R.string.macros_category_add)) },
                    modifier = Modifier.testTag("macros_add_category_chip")
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (filteredMacros.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.macros_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.macros_empty_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = {
                            prefilledCategoryForCreate = selectedCategory ?: MacroCategory.GENERAL
                            editingMacro = null
                            showCreateEditor = true
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .height(46.dp)
                            .testTag("macros_empty_create_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.macros_create_first_global))
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                groupedByCategory.forEach { (categoryName, categoryMacros) ->
                    item(key = "cat_header_$categoryName") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Label,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = categoryName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                ) {
                                    Text(
                                        text = categoryMacros.size.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    prefilledCategoryForCreate = categoryName
                                    editingMacro = null
                                    showCreateEditor = true
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("add_macro_in_cat_$categoryName")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = stringResource(R.string.macros_new_cta),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    items(
                        items = categoryMacros,
                        key = { "${categoryName}_${it.id}" }
                    ) { macro ->
                        MacroManagerCard(
                            macro = macro,
                            profilesById = profilesById,
                            categories = categories,
                            justCharacterEventEnabled = justCharacterEventEnabled,
                            isTesting = testingMacroId == macro.id,
                            testFeedback = if (testFeedback?.first == macro.id) testFeedback?.second else null,
                            onToggleEnabled = { enabled -> onToggleMacro(macro.id, enabled) },
                            onEdit = {
                                editingMacro = macro
                                showCreateEditor = true
                            },
                            onDelete = { onDeleteMacro(macro.id) },
                            onTest = {
                                if (testingMacroId == null) {
                                    testingMacroId = macro.id
                                    testFeedback = null
                                    scope.launch {
                                        val res = onTestMacro(macro, null)
                                        testingMacroId = null
                                        testFeedback = res.fold(
                                            onSuccess = { macro.id to "Enviado: $it" },
                                            onFailure = { macro.id to (it.message ?: "Error al probar") }
                                        )
                                    }
                                }
                            },
                            onOpenReuse = { reuseTargetMacro = macro },
                            onPromoteToGlobal = { onPromoteMacroToGlobal(macro.id) },
                            onMoveCategory = { newCat -> onMoveMacroCategory(macro.id, newCat) }
                        )
                    }
                }
            }
        }
    }

    if (showCreateEditor) {
        val editing = editingMacro
        MacroRuleEditorDialog(
            initialTitle = editing?.title ?: "",
            initialPackage = editing?.targetPackage ?: "com.discord",
            initialAppName = editing?.targetAppName ?: "Discord",
            initialContext = editing?.triggerContext
                ?: "Comenta en personaje qué está haciendo en esta app con humor o curiosidad.",
            initialCooldownMinutes = editing?.cooldownMinutes ?: 5,
            availableCategories = categories,
            initialCategory = editing?.category ?: prefilledCategoryForCreate,
            showScopeControls = true,
            initialIsGlobal = editing?.isGlobal ?: true,
            initialPersonaId = editing?.personaId ?: profiles.firstOrNull()?.id,
            initialAssignedPersonaIds = editing?.parsedAssignedPersonaIds().orEmpty(),
            allProfiles = profiles,
            isEditing = editing != null,
            initialAllowReply = editing?.allowReply ?: true,
            initialMaxReplyTurns = editing?.maxReplyTurns ?: 1,
            onCreateCategory = onAddCategory,
            onDismiss = {
                showCreateEditor = false
                editingMacro = null
            },
            onConfirm = { result ->
                onSaveMacro(
                    editing?.id,
                    result.personaId,
                    result.title,
                    result.targetPackage,
                    result.targetAppName,
                    result.triggerContext,
                    result.cooldownMinutes,
                    editing?.isEnabled ?: true,
                    result.isGlobal,
                    result.category,
                    result.assignedPersonaIds,
                    result.allowReply,
                    result.maxReplyTurns
                )
                showCreateEditor = false
                editingMacro = null
            }
        )
    }

    if (showCategoryManager) {
        CategoryManagerDialog(
            categories = categories,
            macroCountsByCategory = macroCountsByCategory,
            onCreateCategory = onAddCategory,
            onRenameCategory = onRenameCategory,
            onDeleteCategory = onDeleteCategory,
            onDismiss = { showCategoryManager = false }
        )
    }

    if (showQuickAddCategory) {
        CreateOrRenameCategoryDialog(
            initialName = "",
            isRename = false,
            onDismiss = { showQuickAddCategory = false },
            onConfirm = { newCat ->
                onAddCategory(newCat)
                selectedCategory = MacroCategory.normalize(newCat)
                showQuickAddCategory = false
            }
        )
    }

    reuseTargetMacro?.let { target ->
        AssignMacroToChatsDialog(
            macro = target,
            profiles = profiles,
            onSaveGlobalAssignment = onUpdateGlobalAssignments,
            onCloneToPersonas = onCloneMacroToPersonas,
            onDismiss = { reuseTargetMacro = null }
        )
    }
}

@Composable
private fun MacroManagerCard(
    macro: AiMacroEntity,
    profilesById: Map<String, AiProfileEntity>,
    categories: List<String>,
    justCharacterEventEnabled: Boolean = true,
    isTesting: Boolean,
    testFeedback: String?,
    onToggleEnabled: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onTest: () -> Unit,
    onOpenReuse: () -> Unit,
    onPromoteToGlobal: () -> Unit,
    onMoveCategory: (String) -> Unit
) {
    val extended = NexoThemeTokens.colors
    var categoryMenuOpen by remember { mutableStateOf(false) }

    val assignedIds = remember(macro.assignedPersonaIds) { macro.parsedAssignedPersonaIds() }
    val ownerProfile = macro.personaId?.let { profilesById[it] }
    val isObsessiveMacro = RelationshipStatsLogic.isObsessiveLoveActive(
        profile = ownerProfile,
        justCharacterEventEnabled = justCharacterEventEnabled
    ) || (macro.isGlobal && assignedIds.any {
        RelationshipStatsLogic.isObsessiveLoveActive(
            profile = profilesById[it],
            justCharacterEventEnabled = justCharacterEventEnabled
        )
    }) || (macro.isGlobal && assignedIds.isEmpty() && profilesById.values.any {
        RelationshipStatsLogic.isObsessiveLoveActive(
            profile = it,
            justCharacterEventEnabled = justCharacterEventEnabled
        )
    })

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isObsessiveMacro) {
            extended.obsessiveContainer.copy(alpha = 0.38f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        border = BorderStroke(
            width = if (isObsessiveMacro) 1.3.dp else 1.dp,
            color = when {
                isObsessiveMacro -> extended.obsessiveAccent.copy(alpha = 0.65f)
                macro.isEnabled -> MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                else -> extended.subtleBorder.copy(alpha = 0.7f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("global_macro_card_${macro.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InstalledAppIcon(
                    packageName = macro.targetPackage,
                    appName = macro.targetAppName,
                    size = 42.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = macro.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${macro.targetAppName} · cada ${macro.cooldownMinutes} min",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Switch(
                    checked = macro.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("global_macro_switch_${macro.id}")
                )
            }

            // Scope + Category badges
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                if (macro.isGlobal) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = when {
                                    assignedIds.isEmpty() -> stringResource(R.string.macros_scope_global_all_badge)
                                    else -> stringResource(
                                        R.string.macros_scope_global_count_badge,
                                        assignedIds.size
                                    )
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                } else if (ownerProfile != null) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(start = 5.dp, end = 9.dp, top = 3.dp, bottom = 3.dp)
                        ) {
                            PersonaAvatar(
                                profile = ownerProfile,
                                size = 18.dp,
                                isObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
                                    profile = ownerProfile,
                                    justCharacterEventEnabled = justCharacterEventEnabled
                                )
                            )
                            Text(
                                text = ownerProfile.displayName(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                if (isObsessiveMacro) {
                    Surface(
                        shape = CircleShape,
                        color = extended.obsessiveContainer,
                        border = BorderStroke(0.8.dp, extended.obsessiveAccent.copy(alpha = 0.6f)),
                        modifier = Modifier.testTag("macro_obsessive_badge_${macro.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = extended.obsessiveAccent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = stringResource(R.string.macros_obsessive_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = extended.obsessiveOnContainer
                            )
                        }
                    }
                }

                Box {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extended.subtleBorder),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { categoryMenuOpen = true }
                            .testTag("macro_card_category_chip_${macro.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Label,
                                contentDescription = stringResource(R.string.macros_move_category_cta),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = MacroCategory.normalize(macro.category),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = categoryMenuOpen,
                        onDismissRequest = { categoryMenuOpen = false }
                    ) {
                        categories.forEach { cat ->
                            val current = MacroCategory.normalize(macro.category).equals(cat, ignoreCase = true)
                            DropdownMenuItem(
                                text = { Text(cat) },
                                leadingIcon = {
                                    if (current) {
                                        Icon(Icons.Rounded.Check, contentDescription = null)
                                    } else {
                                        Icon(Icons.Rounded.Label, contentDescription = null)
                                    }
                                },
                                onClick = {
                                    categoryMenuOpen = false
                                    onMoveCategory(cat)
                                }
                            )
                        }
                    }
                }

                if (macro.allowReply) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f)
                    ) {
                        Text(
                            text = if (macro.maxReplyTurns == 1) "1 respuesta" else "${macro.maxReplyTurns} respuestas",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (macro.isGlobal && assignedIds.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    assignedIds.mapNotNull { profilesById[it] }.forEach { p ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                            border = BorderStroke(1.dp, extended.subtleBorder.copy(alpha = 0.6f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(start = 4.dp, end = 8.dp, top = 2.dp, bottom = 2.dp)
                            ) {
                                PersonaAvatar(
                                    profile = p,
                                    size = 16.dp,
                                    isObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
                                        profile = p,
                                        justCharacterEventEnabled = justCharacterEventEnabled
                                    )
                                )
                                Text(
                                    text = p.displayName(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = macro.triggerContext,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onOpenReuse,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("reuse_macro_button_${macro.id}")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.macros_reuse_cta),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }

                if (!macro.isGlobal) {
                    TextButton(
                        onClick = onPromoteToGlobal,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("promote_macro_button_${macro.id}")
                    ) {
                        Text(
                            text = stringResource(R.string.macros_promote_global_cta),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                IconButton(
                    onClick = onTest,
                    enabled = !isTesting,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("test_global_macro_${macro.id}")
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.macro_test_button),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("edit_global_macro_${macro.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.edit),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("delete_global_macro_${macro.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.delete),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (!testFeedback.isNullOrBlank()) {
                Text(
                    text = testFeedback,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
