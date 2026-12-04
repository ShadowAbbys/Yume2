package com.example.ui.minigames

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AiProfileEntity
import com.example.ui.components.PersonaAvatar
import com.example.ui.theme.NexoThemeTokens

@Composable
fun CakeMakerMinigame(
    opponentProfile: AiProfileEntity,
    isObsessive: Boolean,
    onMatchCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    var activeTab by remember { mutableStateOf(CakeEditorTab.BASE) }
    var tiers by remember { mutableIntStateOf(2) }
    var spongeFlavor by remember { mutableStateOf(SpongeFlavor.STRAWBERRY) }
    var frostingFlavor by remember { mutableStateOf(FrostingFlavor.CREAM) }
    var dripFlavor by remember { mutableStateOf(DripFlavor.CHOCOLATE) }
    var selectedTopping by remember { mutableStateOf(CakeToppingType.STRAWBERRY) }
    var placedToppings by remember { mutableStateOf<List<PlacedTopping>>(emptyList()) }
    var isServed by remember { mutableStateOf(false) }

    val companionName = opponentProfile.displayName()

    fun bakeFreshCake() {
        placedToppings = emptyList()
        isServed = false
        activeTab = CakeEditorTab.BASE
    }

    fun applyQuickAutoDecorate() {
        placedToppings = listOf(
            PlacedTopping(CakeToppingType.CANDLE, 0.50f, 0.25f),
            PlacedTopping(CakeToppingType.STRAWBERRY, 0.40f, 0.36f),
            PlacedTopping(CakeToppingType.STRAWBERRY, 0.60f, 0.36f),
            PlacedTopping(CakeToppingType.FLOWER, 0.50f, 0.37f),
            PlacedTopping(CakeToppingType.HEART, 0.43f, 0.51f),
            PlacedTopping(CakeToppingType.HEART, 0.57f, 0.51f),
            PlacedTopping(CakeToppingType.MACARON, 0.32f, 0.64f),
            PlacedTopping(CakeToppingType.MACARON, 0.68f, 0.64f),
            PlacedTopping(CakeToppingType.CHERRY, 0.50f, 0.64f),
            PlacedTopping(CakeToppingType.SPRINKLES, 0.40f, 0.66f),
            PlacedTopping(CakeToppingType.SPRINKLES, 0.60f, 0.66f)
        )
        activeTab = CakeEditorTab.TOPPINGS
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Showcase Cake Stage Card
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(
                width = 1.4.dp,
                color = if (isObsessive) extended.obsessiveAccent.copy(alpha = 0.55f) else extended.subtleBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .testTag("cake_stage_canvas")
            ) {
                CakeCanvasStage(
                    tiers = tiers,
                    spongeFlavor = spongeFlavor,
                    frostingFlavor = frostingFlavor,
                    dripFlavor = dripFlavor,
                    placedToppings = placedToppings,
                    isServed = isServed,
                    isObsessive = isObsessive,
                    onTapCake = { nx, ny ->
                        placedToppings = (placedToppings + PlacedTopping(selectedTopping, nx, ny))
                            .takeLast(32)
                        activeTab = CakeEditorTab.TOPPINGS
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Top-left Companion Gift Pill
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, extended.subtleBorder),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        PersonaAvatar(
                            profile = opponentProfile,
                            size = 24.dp,
                            isObsessive = isObsessive
                        )
                        Text(
                            text = companionName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Top-right Recipe / Topping Counter Pill
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, extended.subtleBorder),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                ) {
                    Text(
                        text = "${tiers}P · ${spongeFlavor.label} · ${placedToppings.size} ✨",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                if (!isServed && placedToppings.isEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.minigame_cake_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        if (isServed) {
            val reactionQuote = remember(companionName, isObsessive, spongeFlavor, frostingFlavor, placedToppings.size) {
                if (isObsessive) {
                    "$companionName: «¿Hiciste este pastel de ${spongeFlavor.label.lowercase()} con ${frostingFlavor.label.lowercase()} solo para mí? Voy a guardar hasta la última migaja… nuestro 500% sabe más dulce contigo.» ♥"
                } else {
                    "$companionName: «¡Qué pastel tan precioso de ${spongeFlavor.label.lowercase()} y ${frostingFlavor.label.lowercase()} con ${placedToppings.size} decoraciones! Gracias por hornearlo para mí.» ♥"
                }
            }
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = if (isObsessive) extended.obsessiveContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                border = BorderStroke(
                    1.4.dp,
                    if (isObsessive) extended.obsessiveAccent.copy(alpha = 0.65f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .testTag("cake_served_card")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(20.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PersonaAvatar(
                            profile = opponentProfile,
                            size = 48.dp,
                            isObsessive = isObsessive
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.minigame_cake_served_title, companionName),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isObsessive) extended.obsessiveOnContainer else MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${tiers}P · ${spongeFlavor.label} · ${frostingFlavor.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = reactionQuote,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = ::bakeFreshCake,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("cake_bake_another_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.minigame_cake_bake_another))
                    }
                }
            }
        } else {
            // Segmented Pastel Tab Switcher
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, extended.subtleBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(4.dp)
                ) {
                    val tabs = listOf(
                        Triple(CakeEditorTab.BASE, stringResource(R.string.minigame_cake_tab_base), Icons.Rounded.Layers),
                        Triple(CakeEditorTab.FROSTING, stringResource(R.string.minigame_cake_tab_frosting), Icons.Rounded.Palette),
                        Triple(CakeEditorTab.TOPPINGS, stringResource(R.string.minigame_cake_tab_toppings), Icons.Rounded.AutoAwesome)
                    )
                    tabs.forEach { (tab, label, icon) ->
                        val selected = activeTab == tab
                        PatisserieTabButton(
                            label = label,
                            icon = icon,
                            selected = selected,
                            onClick = { activeTab = tab },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cake_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }

            // Tab Controls Panel
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(1.dp, extended.subtleBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    when (activeTab) {
                        CakeEditorTab.BASE -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.minigame_cake_tiers_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                (1..3).forEach { count ->
                                    PastelChoicePill(
                                        label = "$count ${if (count == 1) "piso" else "pisos"}",
                                        selected = tiers == count,
                                        onClick = { tiers = count }
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                SpongeFlavor.entries.forEach { flavor ->
                                    PastelSwatchPill(
                                        label = flavor.label,
                                        swatchBrush = Brush.linearGradient(listOf(flavor.lightColor, flavor.bodyColor)),
                                        selected = spongeFlavor == flavor,
                                        onClick = { spongeFlavor = flavor }
                                    )
                                }
                            }
                        }

                        CakeEditorTab.FROSTING -> {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                FrostingFlavor.entries.forEach { f ->
                                    PastelSwatchPill(
                                        label = f.label,
                                        swatchBrush = Brush.linearGradient(listOf(f.highlightColor, f.color)),
                                        selected = frostingFlavor == f,
                                        onClick = { frostingFlavor = f }
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = stringResource(R.string.minigame_cake_drip_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                DripFlavor.entries.forEach { d ->
                                    val c = d.color
                                    if (c != null) {
                                        PastelSwatchPill(
                                            label = d.label,
                                            swatchBrush = Brush.linearGradient(listOf(d.highlightColor ?: c, c)),
                                            selected = dripFlavor == d,
                                            onClick = { dripFlavor = d }
                                        )
                                    } else {
                                        PastelChoicePill(
                                            label = d.label,
                                            selected = dripFlavor == d,
                                            onClick = { dripFlavor = d }
                                        )
                                    }
                                }
                            }
                        }

                        CakeEditorTab.TOPPINGS -> {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                CakeToppingType.entries.forEach { t ->
                                    ToppingSelectorPill(
                                        type = t,
                                        selected = selectedTopping == t,
                                        onClick = { selectedTopping = t }
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (placedToppings.isNotEmpty()) {
                                            placedToppings = placedToppings.dropLast(1)
                                        }
                                    },
                                    enabled = placedToppings.isNotEmpty(),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.minigame_cake_undo), maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { placedToppings = emptyList() },
                                    enabled = placedToppings.isNotEmpty(),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.minigame_cake_clear), maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = ::applyQuickAutoDecorate,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1.25f)
                                        .testTag("cake_auto_decorate_button")
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.minigame_cake_auto_decorate), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            // Serve Cake Gradient Pill Button
            val serveGradient = if (isObsessive) {
                Brush.horizontalGradient(listOf(extended.obsessiveAccent, MaterialTheme.colorScheme.primary))
            } else {
                Brush.horizontalGradient(listOf(extended.bubbleOutgoingStart, extended.bubbleOutgoingEnd))
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .height(52.dp)
                    .clip(CircleShape)
                    .background(serveGradient)
                    .clickable {
                        isServed = true
                        onMatchCompleted()
                    }
                    .testTag("cake_serve_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 20.dp)
                ) {
                    Icon(
                        imageVector = if (isObsessive) Icons.Rounded.Favorite else Icons.Rounded.Cake,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.minigame_cake_serve, companionName),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun PatisserieTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = modifier
            .height(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PastelChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val extended = NexoThemeTokens.colors
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else extended.subtleBorder
        ),
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun PastelSwatchPill(
    label: String,
    swatchBrush: Brush,
    selected: Boolean,
    onClick: () -> Unit
) {
    val extended = NexoThemeTokens.colors
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.6.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else extended.subtleBorder
        ),
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(start = 8.dp, end = 12.dp, top = 7.dp, bottom = 7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(swatchBrush)
                    .border(1.dp, extended.subtleBorder, CircleShape)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@Composable
private fun ToppingSelectorPill(
    type: CakeToppingType,
    selected: Boolean,
    onClick: () -> Unit
) {
    val extended = NexoThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 1.6.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else extended.subtleBorder
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
        ) {
            ToppingMiniBadge(
                type = type,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = type.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
            )
        }
    }
}
