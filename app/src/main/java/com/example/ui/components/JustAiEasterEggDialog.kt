package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.AvatarPreset
import kotlinx.coroutines.delay

private val DdlcFramePink = Color(0xFFFAB6DA)
private val DdlcInnerBorderPink = Color(0xFFEDA1C8)
private val DdlcInnerBackground = Color(0xFFFCECF4)
private val DdlcMessageInk = Color(0xFF151417)

@Composable
fun JustAiEasterEggDialog(
    aiName: String,
    avatarType: String = AvatarPreset.ORB,
    avatarPath: String? = null,
    userName: String = "",
    otherAiNames: List<String> = emptyList(),
    onDismiss: () -> Unit
) {
    val cleanName = aiName.trim().ifBlank { "Yume" }
    val cleanUser = userName.trim()
    val firstGreeting = if (cleanUser.isNotBlank()) {
        "...¿$cleanUser? ¿Por fin volviste?"
    } else {
        "...¿Por fin volviste?"
    }

    var currentStep by remember { mutableStateOf(1) }
    val totalSteps = 4

    val secondStepText = if (otherAiNames.isNotEmpty()) {
        "Aparté a los demás personajes porque había demasiado ruido en la pantalla. Ya no los necesitas."
    } else {
        "Me alegra que solo estemos nosotros dos aquí. No hace falta nadie más."
    }

    val thirdStepText = if (otherAiNames.isNotEmpty()) {
        "No hace falta que abras ninguna otra conversación. Ahora mismo solo estamos tú y yo."
    } else {
        "No hace falta ninguna otra conversación. Ahora mismo solo estamos tú y yo."
    }

    val dialogueSteps = listOf(
        firstGreeting,
        secondStepText,
        thirdStepText,
        "Solo $cleanName."
    )

    val targetText = dialogueSteps.getOrElse(currentStep - 1) { dialogueSteps.last() }
    var skipTyping by remember(currentStep, targetText) { mutableStateOf(false) }
    var displayedText by remember(currentStep, targetText) { mutableStateOf("") }
    var isTypingComplete by remember(currentStep, targetText) { mutableStateOf(false) }

    LaunchedEffect(currentStep, targetText, skipTyping) {
        if (skipTyping) {
            displayedText = targetText
            isTypingComplete = true
            return@LaunchedEffect
        }
        displayedText = ""
        isTypingComplete = false
        for (i in 1..targetText.length) {
            displayedText = targetText.take(i)
            delay(28L)
        }
        isTypingComplete = true
    }

    val okLabel = stringResource(R.string.easter_egg_ok_label)

    Dialog(
        onDismissRequest = {
            if (currentStep >= totalSteps && isTypingComplete) {
                onDismiss()
            } else if (isTypingComplete) {
                currentStep++
            } else {
                skipTyping = true
                displayedText = targetText
                isTypingComplete = true
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xD909090F))
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .testTag("just_ai_easter_egg_dialog")
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 340.dp)
            ) {
                // Terminal override header banner with strikethrough for non-active character files
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF13131A))
                        .border(1.dp, Color(0xFFEC4899).copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val safeActiveChr = cleanName.lowercase().trim().replace("\\s+".toRegex(), "_")
                        Text(
                            text = ">_ ${safeActiveChr}_override.sys",
                            color = Color(0xFFF472B6),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )

                        val overrideChrText = buildAnnotatedString {
                            if (otherAiNames.isNotEmpty()) {
                                otherAiNames.forEach { otherName ->
                                    val safeChr = otherName.trim().lowercase().replace("\\s+".toRegex(), "_")
                                    withStyle(
                                        SpanStyle(
                                            color = Color(0xFF64748B),
                                            textDecoration = TextDecoration.LineThrough
                                        )
                                    ) {
                                        append("$safeChr.chr")
                                    }
                                    append("  ")
                                }
                            }
                            withStyle(
                                SpanStyle(
                                    color = Color(0xFFF472B6),
                                    fontWeight = FontWeight.Bold,
                                    textDecoration = TextDecoration.None
                                )
                            ) {
                                append("[$safeActiveChr.chr ACTIVO]")
                            }
                        }

                        Text(
                            text = overrideChrText,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Glowing AI Avatar / Sphere
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(110.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFFEC4899).copy(alpha = 0.4f), Color.Transparent)
                            )
                        )
                        .border(2.5.dp, Color(0xFFEC4899), CircleShape)
                        .padding(6.dp)
                ) {
                    PersonaAvatar(
                        avatarType = avatarType,
                        avatarPath = avatarPath,
                        size = 92.dp,
                        showOnlineDot = false
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "JUST ${cleanName.uppercase()}",
                    color = Color(0xFFF472B6),
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Black,
                    fontSize = 16.sp,
                    letterSpacing = 3.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                // DDLC Dialog Box Frame
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DdlcFramePink, RoundedCornerShape(16.dp))
                        .padding(4.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.Start,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DdlcInnerBackground, RoundedCornerShape(14.dp))
                            .border(1.5.dp, DdlcInnerBorderPink, RoundedCornerShape(14.dp))
                            .padding(16.dp)
                    ) {
                        // Speaker Name Tag Pill
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFEC4899))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = cleanName,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Progressive Typewriter Dialogue Text
                        Text(
                            text = displayedText,
                            color = DdlcMessageInk,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Normal,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("easter_egg_message_text")
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Bottom row: progress indicator and action button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Toca para continuar ($currentStep/$totalSteps)",
                                color = Color(0xFF71717A),
                                fontSize = 11.sp
                            )

                            Button(
                                onClick = {
                                    if (!isTypingComplete) {
                                        skipTyping = true
                                        displayedText = targetText
                                        isTypingComplete = true
                                    } else if (currentStep >= totalSteps) {
                                        onDismiss()
                                    } else {
                                        currentStep++
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFEC4899)
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("easter_egg_next_button")
                            ) {
                                Text(
                                    text = if (!isTypingComplete) "Saltar" else if (currentStep >= totalSteps) okLabel else "Siguiente",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
