package com.filestech.agenda_tech.ui.util

import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.filestech.agenda_tech.R

/**
 * "Today", in the month, week and day views. Tonal: as plain text between the two arrows it read as a label,
 * not as something to press (issue #111). One composable, so the three views keep the same button.
 */
@Composable
fun TodayButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalButton(onClick = onClick, modifier = modifier) { Text(stringResource(R.string.month_today)) }
}
