package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LightOutline
import com.example.ui.theme.LightTextMuted
import com.example.ui.theme.LightTextPrimary
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioEmeraldBg
import com.example.ui.theme.StudioEmeraldDark

enum class StudioFlowStep(val number: Int, val label: String) {
    UPLOAD(1, "Upload"),
    EDIT(2, "Edit"),
    DOWNLOAD(3, "Download")
}

@Composable
fun GuidedFlowStrip(
    activeStep: StudioFlowStep,
    onStepClick: ((StudioFlowStep) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("guided_flow_strip"),
        color = Color(0xFFF8FBFA),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudioFlowStep.entries.forEachIndexed { index, step ->
                val isCompleted = step.number < activeStep.number
                val isActive = step == activeStep
                val canClick = onStepClick != null && (step.number <= activeStep.number || isActive || step == StudioFlowStep.DOWNLOAD)

                val pillBg by animateColorAsState(
                    targetValue = when {
                        isActive -> StudioEmerald
                        isCompleted -> StudioEmeraldBg
                        else -> Color.Transparent
                    },
                    animationSpec = tween(220),
                    label = "stepPillBg"
                )
                val badgeBg by animateColorAsState(
                    targetValue = when {
                        isActive -> Color.White
                        isCompleted -> StudioEmerald
                        else -> Color(0xFFE2E8F0)
                    },
                    animationSpec = tween(220),
                    label = "stepBadgeBg"
                )
                val labelColor by animateColorAsState(
                    targetValue = when {
                        isActive -> Color.White
                        isCompleted -> StudioEmeraldDark
                        else -> LightTextMuted
                    },
                    animationSpec = tween(220),
                    label = "stepLabelColor"
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(pillBg)
                        .then(
                            if (canClick && onStepClick != null) {
                                Modifier.clickable { onStepClick(step) }
                            } else Modifier
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("flow_step_${step.label.lowercase()}"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(badgeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCompleted) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = "Completed",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        } else {
                            Text(
                                text = step.number.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isActive) StudioEmerald else LightTextPrimary
                            )
                        }
                    }
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = step.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = labelColor,
                        maxLines = 1
                    )
                }

                if (index < StudioFlowStep.entries.lastIndex) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = LightOutline,
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .size(18.dp)
                    )
                }
            }
        }
    }
}
