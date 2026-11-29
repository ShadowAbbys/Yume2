package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R

private val DdlcFramePink = Color(0xFFFAB6DA)
private val DdlcInnerBorderPink = Color(0xFFEDA1C8)
private val DdlcInnerBackground = Color(0xFFFCECF4)
private val DdlcMessageInk = Color(0xFF151417)
private val DdlcOkOutlinePlum = Color(0xFFB34389)

@Composable
fun JustAiEasterEggDialog(
    aiName: String,
    onDismiss: () -> Unit
) {
    val cleanName = aiName.trim().ifBlank { "Yume" }
    val messageText = stringResource(R.string.easter_egg_just_ai_format, cleanName)
    val okLabel = stringResource(R.string.easter_egg_ok_label)
    val density = LocalDensity.current
    val okStrokeWidthPx = with(density) { 8.dp.toPx() }

    Dialog(
        onDismissRequest = onDismiss,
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
                .padding(horizontal = 40.dp, vertical = 24.dp)
                .testTag("just_ai_easter_egg_dialog")
        ) {
            // Outer DDLC pink frame with thicker top bar and sharp corners
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 280.dp)
                    .background(DdlcFramePink)
                    .padding(
                        start = 5.dp,
                        end = 5.dp,
                        top = 16.dp,
                        bottom = 5.dp
                    )
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DdlcInnerBackground)
                        .border(width = 1.5.dp, color = DdlcInnerBorderPink)
                        .padding(horizontal = 20.dp, vertical = 22.dp)
                ) {
                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = messageText,
                        color = DdlcMessageInk,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Normal,
                        fontSize = 22.sp,
                        lineHeight = 28.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("easter_egg_message_text")
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    // Classic DDLC "OK" graphic button: chunky white bold text with thick magenta outline
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .widthIn(min = 88.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .semantics {
                                role = Role.Button
                                contentDescription = okLabel
                            }
                            .testTag("easter_egg_ok_button")
                    ) {
                        val okStyle = TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp,
                            letterSpacing = 1.sp,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = okLabel,
                            style = okStyle.copy(
                                color = DdlcOkOutlinePlum,
                                drawStyle = Stroke(
                                    width = okStrokeWidthPx,
                                    join = StrokeJoin.Round,
                                    cap = StrokeCap.Round
                                )
                            )
                        )
                        Text(
                            text = okLabel,
                            style = okStyle.copy(color = Color.White)
                        )
                    }
                }
            }
        }
    }
}
