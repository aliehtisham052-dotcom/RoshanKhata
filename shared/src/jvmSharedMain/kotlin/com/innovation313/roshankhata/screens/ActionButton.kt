package com.innovation313.roshankhata.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/** A page's main button (2 Jan 2027): the chosen green with dark words, the same by day and by night. */
@Composable
internal fun actionColors(): ButtonColors = LocalRoshanColors.current.let { ButtonDefaults.buttonColors(containerColor = it.action, contentColor = it.onAction) }

/** The line round it, without which the pale page swallows the green's shape; none while the button waits. */
@Composable
internal fun actionEdge(enabled: Boolean = true): BorderStroke? = if (enabled) BorderStroke(1.dp, LocalRoshanColors.current.actionEdge) else null
