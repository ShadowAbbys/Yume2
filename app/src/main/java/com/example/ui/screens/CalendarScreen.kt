package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AiProfileEntity
import com.example.data.local.CalendarEventAuthor
import com.example.data.local.CalendarEventEntity
import com.example.data.local.RelationshipStage
import com.example.data.local.RelationshipStatsLogic
import com.example.data.preferences.ApiConfig
import com.example.ui.components.PersonaAvatar
import com.example.ui.components.UserAvatar
import com.example.ui.theme.NexoThemeTokens
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private object CalendarDateUtils {
    private val spanishLocale = Locale("es", "ES")

    fun todayKey(): String = formatKey(Calendar.getInstance())

    fun currentYearMonth(): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    fun formatKey(year: Int, monthZeroBased: Int, day: Int): String =
        "%04d-%02d-%02d".format(Locale.US, year, monthZeroBased + 1, day)

    fun formatKey(cal: Calendar): String =
        formatKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))

    fun parseYearMonth(dateKey: String): Pair<Int, Int>? {
        val parts = dateKey.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull()?.minus(1) ?: return null
        return y to m
    }

    fun formatMonthYearLabel(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val raw = SimpleDateFormat("MMMM yyyy", spanishLocale).format(cal.time)
        return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(spanishLocale) else it.toString() }
    }

    fun formatReadableDate(dateKey: String): String {
        val parts = dateKey.split("-")
        if (parts.size != 3) return dateKey
        val y = parts[0].toIntOrNull() ?: return dateKey
        val m = parts[1].toIntOrNull()?.minus(1) ?: return dateKey
        val d = parts[2].toIntOrNull() ?: return dateKey
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, m)
            set(Calendar.DAY_OF_MONTH, d)
        }
        val raw = SimpleDateFormat("EEEE, d 'de' MMMM", spanishLocale).format(cal.time)
        return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(spanishLocale) else it.toString() }
    }

    /**
     * Returns 42 cells (or 35) aligned Monday-first (`L M X J V S D`), where null = empty leading/trailing slot.
     */
    fun buildMonthGrid(year: Int, monthZeroBased: Int): List<Int?> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        // Map Calendar.MONDAY(2)->0, ..., SUNDAY(1)->6
        val leadingEmpty = when (firstDayOfWeek) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 6
            else -> 0
        }
        val cells = mutableListOf<Int?>()
        repeat(leadingEmpty) { cells.add(null) }
        for (day in 1..daysInMonth) {
            cells.add(day)
        }
        while (cells.size % 7 != 0) {
            cells.add(null)
        }
        return cells
    }
}

@Composable
fun CalendarScreen(
    profiles: List<AiProfileEntity>,
    allEvents: List<CalendarEventEntity>,
    selectedPersonaId: String?,
    apiConfig: ApiConfig,
    isGeneratingMemory: Boolean,
    isEvaluatingRelationship: Boolean,
    feedbackMessage: String?,
    onSelectPersona: (String?) -> Unit,
    onSaveEvent: (
        existingId: Long?,
        personaId: String,
        dateKey: String,
        title: String,
        description: String,
        moodTag: String,
        includeAiComment: Boolean
    ) -> Unit,
    onDeleteEvent: (Long) -> Unit,
    onGenerateAiMemory: (personaId: String, dateKey: String) -> Unit,
    onUpdateRelationshipStage: (personaId: String, stage: String) -> Unit,
    onEvaluateRelationshipWithAi: (personaId: String) -> Unit,
    onClearFeedback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedProfile = remember(profiles, selectedPersonaId) {
        selectedPersonaId?.let { id -> profiles.firstOrNull { it.id == id } }
    }

    if (selectedProfile == null) {
        CalendarPersonaSelectorView(
            profiles = profiles,
            allEvents = allEvents,
            apiConfig = apiConfig,
            onSelectPersona = { onSelectPersona(it.id) },
            modifier = modifier
        )
    } else {
        val personaEvents = remember(allEvents, selectedProfile.id) {
            allEvents.filter { it.personaId == selectedProfile.id }
        }
        AiCalendarDetailView(
            profile = selectedProfile,
            events = personaEvents,
            apiConfig = apiConfig,
            isGeneratingMemory = isGeneratingMemory,
            isEvaluatingRelationship = isEvaluatingRelationship,
            feedbackMessage = feedbackMessage,
            onBackToSelector = { onSelectPersona(null) },
            onSaveEvent = onSaveEvent,
            onDeleteEvent = onDeleteEvent,
            onGenerateAiMemory = onGenerateAiMemory,
            onUpdateRelationshipStage = onUpdateRelationshipStage,
            onEvaluateRelationshipWithAi = onEvaluateRelationshipWithAi,
            onClearFeedback = onClearFeedback,
            modifier = modifier
        )
    }
}

@Composable
private fun CalendarPersonaSelectorView(
    profiles: List<AiProfileEntity>,
    allEvents: List<CalendarEventEntity>,
    apiConfig: ApiConfig,
    onSelectPersona: (AiProfileEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    val eventsByPersona = remember(allEvents) { allEvents.groupBy { it.personaId } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text(
                text = stringResource(R.string.calendar_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.calendar_selector_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(profiles, key = { it.id }) { profile ->
                val isObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
                    profile = profile,
                    justCharacterEventEnabled = apiConfig.justCharacterEventEnabled
                )
                val personaEvents = eventsByPersona[profile.id].orEmpty()
                val latestEvent = personaEvents.firstOrNull()
                val countLabel = when (personaEvents.size) {
                    0 -> stringResource(R.string.calendar_events_count_zero)
                    1 -> stringResource(R.string.calendar_events_count_one)
                    else -> stringResource(R.string.calendar_events_count_many, personaEvents.size)
                }

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = if (isObsessive) {
                        extended.obsessiveContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (isObsessive) 1.3.dp else 1.dp,
                            color = if (isObsessive) {
                                extended.obsessiveAccent.copy(alpha = 0.65f)
                            } else {
                                extended.subtleBorder.copy(alpha = 0.85f)
                            },
                            shape = RoundedCornerShape(22.dp)
                        )
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { onSelectPersona(profile) }
                        .testTag("calendar_select_ai_${profile.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            RelationshipIndicatorGlyph(
                                stage = profile.relationshipStage,
                                iconSize = 16.dp
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy((-10).dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PersonaAvatar(
                                    profile = profile,
                                    size = 44.dp,
                                    showOnlineDot = false,
                                    isObsessive = isObsessive
                                )
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = 2.dp,
                                            color = MaterialTheme.colorScheme.surface,
                                            shape = CircleShape
                                        )
                                ) {
                                    UserAvatar(
                                        avatarPath = apiConfig.userAvatarPath,
                                        userName = apiConfig.userName,
                                        size = 34.dp
                                    )
                                }
                            }
                        }

                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = if (isObsessive) {
                                        extended.obsessiveContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                    }
                                ) {
                                    Text(
                                        text = relationshipLabel(profile.relationshipStage),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isObsessive) {
                                            extended.obsessiveOnContainer
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            if (isObsessive) {
                                Surface(
                                    shape = CircleShape,
                                    color = extended.obsessiveContainer,
                                    border = BorderStroke(0.8.dp, extended.obsessiveAccent.copy(alpha = 0.6f)),
                                    modifier = Modifier.testTag("calendar_obsessive_badge_${profile.id}")
                                ) {
                                    Text(
                                        text = stringResource(R.string.calendar_obsessive_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = extended.obsessiveOnContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Text(
                                text = countLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isObsessive) extended.obsessiveAccent else MaterialTheme.colorScheme.primary
                            )

                            if (latestEvent != null) {
                                Text(
                                    text = "${latestEvent.dateKey} • ${latestEvent.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Text(
                                    text = profile.tagline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiCalendarDetailView(
    profile: AiProfileEntity,
    events: List<CalendarEventEntity>,
    apiConfig: ApiConfig,
    isGeneratingMemory: Boolean,
    isEvaluatingRelationship: Boolean,
    feedbackMessage: String?,
    onBackToSelector: () -> Unit,
    onSaveEvent: (
        existingId: Long?,
        personaId: String,
        dateKey: String,
        title: String,
        description: String,
        moodTag: String,
        includeAiComment: Boolean
    ) -> Unit,
    onDeleteEvent: (Long) -> Unit,
    onGenerateAiMemory: (personaId: String, dateKey: String) -> Unit,
    onUpdateRelationshipStage: (personaId: String, stage: String) -> Unit,
    onEvaluateRelationshipWithAi: (personaId: String) -> Unit,
    onClearFeedback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    val isObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
        profile = profile,
        justCharacterEventEnabled = apiConfig.justCharacterEventEnabled
    )
    val todayKey = remember { CalendarDateUtils.todayKey() }
    val initialYm = remember { CalendarDateUtils.currentYearMonth() }

    var displayedYear by remember(profile.id) { mutableIntStateOf(initialYm.first) }
    var displayedMonth by remember(profile.id) { mutableIntStateOf(initialYm.second) }
    var selectedDateKey by remember(profile.id) { mutableStateOf(todayKey) }

    var showEventEditor by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<CalendarEventEntity?>(null) }
    var eventPendingDeletion by remember { mutableStateOf<CalendarEventEntity?>(null) }
    var showRelationshipDialog by remember { mutableStateOf(false) }

    BackHandler(onBack = onBackToSelector)

    val eventsByDate = remember(events) { events.groupBy { it.dateKey } }
    val dayEvents = remember(eventsByDate, selectedDateKey) {
        eventsByDate[selectedDateKey].orEmpty()
    }
    val otherEventDates = remember(events, selectedDateKey) {
        events.map { it.dateKey }.distinct().filter { it != selectedDateKey }.take(8)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Top Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            IconButton(
                onClick = onBackToSelector,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("calendar_back_to_selector")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = stringResource(R.string.calendar_with_ai, profile.name),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            TextButton(
                onClick = onBackToSelector,
                modifier = Modifier.testTag("calendar_change_ai_button")
            ) {
                Text(stringResource(R.string.calendar_change_ai))
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Dual Avatar + Centered Relationship Indicator Hero Card
            item(key = "relationship_hero") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    if (isObsessive) {
                                        extended.obsessiveContainer.copy(alpha = 0.78f)
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    },
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                )
                            )
                        )
                        .border(
                            width = if (isObsessive) 1.3.dp else 1.dp,
                            color = if (isObsessive) {
                                extended.obsessiveAccent.copy(alpha = 0.65f)
                            } else {
                                extended.subtleBorder.copy(alpha = 0.8f)
                            },
                            shape = RoundedCornerShape(24.dp)
                        )
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 18.dp)
                    ) {
                        // Centered indicator ABOVE the two side-by-side profile pictures
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .border(
                                    width = 1.dp,
                                    color = if (isObsessive) {
                                        extended.obsessiveAccent.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                                    },
                                    shape = CircleShape
                                )
                                .clip(CircleShape)
                                .clickable { showRelationshipDialog = true }
                                .testTag("calendar_relationship_indicator")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                RelationshipIndicatorGlyph(
                                    stage = profile.relationshipStage,
                                    iconSize = 20.dp
                                )
                                Text(
                                    text = relationshipLabel(profile.relationshipStage),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        // AI & User Profile Pictures Side-by-Side
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.width(104.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = 2.5.dp,
                                            color = if (isObsessive) {
                                                extended.obsessiveAccent
                                            } else {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                            },
                                            shape = CircleShape
                                        )
                                ) {
                                    PersonaAvatar(
                                        profile = profile,
                                        size = 76.dp,
                                        showOnlineDot = false,
                                        isObsessive = isObsessive
                                    )
                                }
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Spacer(modifier = Modifier.width(20.dp))

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.width(104.dp)
                            ) {
                                val userNameDisplay = apiConfig.userName.ifBlank { "Tú" }
                                Box(
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = 2.5.dp,
                                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f),
                                            shape = CircleShape
                                        )
                                ) {
                                    UserAvatar(
                                        avatarPath = apiConfig.userAvatarPath,
                                        userName = userNameDisplay,
                                        size = 76.dp
                                    )
                                }
                                Text(
                                    text = userNameDisplay,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        if (isObsessive) {
                            Surface(
                                shape = CircleShape,
                                color = extended.obsessiveContainer,
                                border = BorderStroke(1.dp, extended.obsessiveAccent.copy(alpha = 0.65f)),
                                modifier = Modifier.testTag("calendar_obsessive_badge_${profile.id}")
                            ) {
                                Text(
                                    text = stringResource(R.string.calendar_obsessive_badge),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = extended.obsessiveOnContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.calendar_obsessive_hero_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.obsessiveOnContainer,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("calendar_obsessive_hero_note")
                            )
                        }
                    }
                }
            }

            // Month Grid Calendar Card
            item(key = "month_calendar") {
                MonthCalendarCard(
                    year = displayedYear,
                    monthZeroBased = displayedMonth,
                    selectedDateKey = selectedDateKey,
                    todayKey = todayKey,
                    eventsByDate = eventsByDate,
                    onPreviousMonth = {
                        if (displayedMonth == 0) {
                            displayedMonth = 11
                            displayedYear -= 1
                        } else {
                            displayedMonth -= 1
                        }
                    },
                    onNextMonth = {
                        if (displayedMonth == 11) {
                            displayedMonth = 0
                            displayedYear += 1
                        } else {
                            displayedMonth += 1
                        }
                    },
                    onSelectDay = { day ->
                        selectedDateKey = CalendarDateUtils.formatKey(
                            displayedYear,
                            displayedMonth,
                            day
                        )
                    }
                )
            }

            // Feedback Banner if any error/notice
            if (!feedbackMessage.isNullOrBlank()) {
                item(key = "calendar_feedback") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = feedbackMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onClearFeedback,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cancel),
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Selected Day Header + Actions ("Añadir evento" + "Recuerdo de IA")
            item(key = "selected_day_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = CalendarDateUtils.formatReadableDate(selectedDateKey),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                editingEvent = null
                                showEventEditor = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("add_calendar_event_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.calendar_add_event),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        FilledTonalButton(
                            onClick = { onGenerateAiMemory(profile.id, selectedDateKey) },
                            enabled = !isGeneratingMemory,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("ai_add_memory_button")
                        ) {
                            if (isGeneratingMemory) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.calendar_ai_remembering),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.calendar_ai_remember, profile.name),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (dayEvents.isEmpty()) {
                item(key = "empty_day") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = stringResource(R.string.calendar_empty_day),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(dayEvents, key = { it.id }) { event ->
                    val isAiAuthor = event.authorType == CalendarEventAuthor.AI
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isAiAuthor) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = extended.subtleBorder.copy(alpha = 0.8f),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .testTag("calendar_event_card_${event.id}")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isAiAuthor) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isAiAuthor) {
                                                    Icons.Rounded.AutoAwesome
                                                } else {
                                                    Icons.Rounded.Event
                                                },
                                                contentDescription = null,
                                                tint = if (isAiAuthor) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                },
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = if (isAiAuthor) {
                                                    stringResource(R.string.calendar_author_ai, profile.name)
                                                } else {
                                                    stringResource(R.string.calendar_author_shared)
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isAiAuthor) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                }
                                            )
                                        }
                                    }

                                    if (event.moodTag.isNotBlank()) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                                        ) {
                                            Text(
                                                text = event.moodTag,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }

                                Row {
                                    IconButton(
                                        onClick = {
                                            editingEvent = event
                                            showEventEditor = true
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = stringResource(R.string.edit),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { eventPendingDeletion = event },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("delete_calendar_event_${event.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.delete),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            if (event.description.isNotBlank()) {
                                Text(
                                    text = event.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Quick jump to other dates that have saved memories
            if (otherEventDates.isNotEmpty()) {
                item(key = "other_dates_strip") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.calendar_other_dates_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            otherEventDates.forEach { dateKey ->
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            selectedDateKey = dateKey
                                            CalendarDateUtils.parseYearMonth(dateKey)?.let { (y, m) ->
                                                displayedYear = y
                                                displayedMonth = m
                                            }
                                        }
                                ) {
                                    Text(
                                        text = dateKey,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEventEditor) {
        CalendarEventEditorDialog(
            aiName = profile.name,
            dateKey = selectedDateKey,
            initialEvent = editingEvent,
            onDismiss = {
                showEventEditor = false
                editingEvent = null
            },
            onConfirm = { title, description, moodTag, includeAiComment ->
                onSaveEvent(
                    editingEvent?.id,
                    profile.id,
                    selectedDateKey,
                    title,
                    description,
                    moodTag,
                    includeAiComment
                )
                showEventEditor = false
                editingEvent = null
            }
        )
    }

    if (showRelationshipDialog) {
        RelationshipStageDialog(
            aiName = profile.name,
            currentStage = profile.relationshipStage,
            isEvaluating = isEvaluatingRelationship,
            onSelectStage = { stage ->
                onUpdateRelationshipStage(profile.id, stage)
            },
            onEvaluateWithAi = {
                onEvaluateRelationshipWithAi(profile.id)
            },
            onDismiss = { showRelationshipDialog = false }
        )
    }

    eventPendingDeletion?.let { targetEvent ->
        AlertDialog(
            onDismissRequest = { eventPendingDeletion = null },
            modifier = Modifier.testTag("calendar_delete_event_confirm_dialog"),
            icon = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            },
            title = {
                Text(stringResource(R.string.calendar_delete_event_confirm_title))
            },
            text = {
                Text(
                    if (targetEvent.title.isNotBlank()) {
                        stringResource(
                            R.string.calendar_delete_event_confirm_body,
                            targetEvent.title
                        )
                    } else {
                        stringResource(R.string.calendar_delete_event_confirm_body_generic)
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idToDelete = targetEvent.id
                        eventPendingDeletion = null
                        onDeleteEvent(idToDelete)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_calendar_event_button")
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { eventPendingDeletion = null },
                    modifier = Modifier.testTag("cancel_delete_calendar_event_button")
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun MonthCalendarCard(
    year: Int,
    monthZeroBased: Int,
    selectedDateKey: String,
    todayKey: String,
    eventsByDate: Map<String, List<CalendarEventEntity>>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDay: (Int) -> Unit
) {
    val extended = NexoThemeTokens.colors
    val cells = remember(year, monthZeroBased) {
        CalendarDateUtils.buildMonthGrid(year, monthZeroBased)
    }
    val weeks = remember(cells) { cells.chunked(7) }
    val weekdayLabels = remember { listOf("L", "M", "X", "J", "V", "S", "D") }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = extended.subtleBorder.copy(alpha = 0.8f),
                shape = RoundedCornerShape(22.dp)
            )
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onPreviousMonth,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                Text(
                    text = CalendarDateUtils.formatMonthYearLabel(year, monthZeroBased),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                IconButton(
                    onClick = onNextMonth,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                weekdayLabels.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            weeks.forEach { week ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    week.forEach { day ->
                        if (day == null) {
                            Spacer(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            )
                        } else {
                            val key = CalendarDateUtils.formatKey(year, monthZeroBased, day)
                            val isSelected = key == selectedDateKey
                            val isToday = key == todayKey
                            val dayList = eventsByDate[key].orEmpty()
                            val hasShared = dayList.any { it.authorType != CalendarEventAuthor.AI }
                            val hasAi = dayList.any { it.authorType == CalendarEventAuthor.AI }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .then(
                                        when {
                                            isSelected -> Modifier.background(MaterialTheme.colorScheme.primary)
                                            isToday -> Modifier.border(
                                                width = 1.5.dp,
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                                shape = CircleShape
                                            )
                                            else -> Modifier
                                        }
                                    )
                                    .clickable { onSelectDay(day) }
                                    .testTag("calendar_day_$key")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = day.toString(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) {
                                            Color.White
                                        } else {
                                            MaterialTheme.colorScheme.onBackground
                                        }
                                    )
                                    if (hasShared || hasAi) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            modifier = Modifier.padding(top = 1.dp)
                                        ) {
                                            if (hasShared) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isSelected) Color.White
                                                            else MaterialTheme.colorScheme.secondary
                                                        )
                                                )
                                            }
                                            if (hasAi) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isSelected) Color.White
                                                            else MaterialTheme.colorScheme.primary
                                                        )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RelationshipIndicatorGlyph(
    stage: String,
    iconSize: androidx.compose.ui.unit.Dp = 20.dp
) {
    when (stage) {
        RelationshipStage.MORE_THAN_FRIENDS -> {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = stringResource(R.string.relationship_more_than_friends),
                tint = Color(0xFFE91E63),
                modifier = Modifier.size(iconSize)
            )
        }
        RelationshipStage.FRIENDS -> {
            Icon(
                imageVector = Icons.Rounded.SentimentSatisfiedAlt,
                contentDescription = stringResource(R.string.relationship_friends),
                tint = Color(0xFFF59E0B),
                modifier = Modifier.size(iconSize)
            )
        }
        else -> {
            Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = stringResource(R.string.relationship_acquaintances),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
private fun relationshipLabel(stage: String): String = when (stage) {
    RelationshipStage.MORE_THAN_FRIENDS -> stringResource(R.string.relationship_more_than_friends)
    RelationshipStage.FRIENDS -> stringResource(R.string.relationship_friends)
    else -> stringResource(R.string.relationship_acquaintances)
}

@Composable
private fun CalendarEventEditorDialog(
    aiName: String,
    dateKey: String,
    initialEvent: CalendarEventEntity?,
    onDismiss: () -> Unit,
    onConfirm: (title: String, description: String, moodTag: String, includeAiComment: Boolean) -> Unit
) {
    val extended = NexoThemeTokens.colors
    var title by remember(initialEvent?.id) { mutableStateOf(initialEvent?.title ?: "") }
    var description by remember(initialEvent?.id) { mutableStateOf(initialEvent?.description ?: "") }
    var moodTag by remember(initialEvent?.id) { mutableStateOf(initialEvent?.moodTag ?: "") }
    var includeAiComment by remember(initialEvent?.id) { mutableStateOf(initialEvent == null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialEvent == null) {
                    stringResource(R.string.calendar_event_dialog_new)
                } else {
                    stringResource(R.string.calendar_event_dialog_edit)
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = CalendarDateUtils.formatReadableDate(dateKey),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.calendar_event_title_label)) },
                    placeholder = { Text(stringResource(R.string.calendar_event_title_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.subtleBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calendar_event_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.calendar_event_desc_label)) },
                    placeholder = { Text(stringResource(R.string.calendar_event_desc_hint)) },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.subtleBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calendar_event_desc_input")
                )
                OutlinedTextField(
                    value = moodTag,
                    onValueChange = { moodTag = it },
                    label = { Text("Etiqueta (opcional)") },
                    placeholder = { Text("Ej. Especial, Promesa, Cita…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.subtleBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (initialEvent == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.calendar_event_ai_note_toggle, aiName),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = includeAiComment,
                            onCheckedChange = { includeAiComment = it }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, description, moodTag, includeAiComment) },
                enabled = title.isNotBlank() || description.isNotBlank(),
                modifier = Modifier.testTag("calendar_event_save_button")
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun RelationshipStageDialog(
    aiName: String,
    currentStage: String,
    isEvaluating: Boolean,
    onSelectStage: (String) -> Unit,
    onEvaluateWithAi: () -> Unit,
    onDismiss: () -> Unit
) {
    val stages = listOf(
        Triple(
            RelationshipStage.ACQUAINTANCES,
            stringResource(R.string.relationship_acquaintances),
            "Tres puntos suspensivos (•••): apenas están empezando a conocerse."
        ),
        Triple(
            RelationshipStage.FRIENDS,
            stringResource(R.string.relationship_friends),
            "Cara sonriente: ya comparten confianza, risas y amistad cercana."
        ),
        Triple(
            RelationshipStage.MORE_THAN_FRIENDS,
            stringResource(R.string.relationship_more_than_friends),
            "Corazón: existe un vínculo especial o romántico más allá de la amistad."
        )
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.relationship_dialog_title, aiName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.relationship_dialog_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                stages.forEach { (stageKey, label, desc) ->
                    val selected = currentStage == stageKey
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectStage(stageKey) }
                            .testTag("relationship_option_$stageKey")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            RelationshipIndicatorGlyph(stage = stageKey, iconSize = 22.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onEvaluateWithAi,
                    enabled = !isEvaluating,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("evaluate_relationship_ai_button")
                ) {
                    if (isEvaluating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.relationship_evaluating))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.relationship_evaluate_ai))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.save))
            }
        }
    )
}
