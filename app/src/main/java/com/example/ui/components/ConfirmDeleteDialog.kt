package com.example.ui.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.LocalTimeThemePalette

/**
 * Reusable confirmation dialog shown before any destructive delete/remove action
 * so users never accidentally lose reminders, assignments, routines, notes, PDFs, or diary data.
 */
@Composable
fun ConfirmDeleteDialog(
    title: String,
    body: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmLabel: String? = null,
    containerColor: Color? = null,
    titleColor: Color? = null,
    bodyColor: Color? = null,
    fontFamily: FontFamily? = null,
    confirmTestTag: String = "confirm_delete_button"
) {
    val palette = LocalTimeThemePalette.current
    val strings = LocalAppStrings.current
    val resolvedContainer = containerColor ?: palette.surface
    val resolvedTitle = titleColor ?: palette.textPrimary
    val resolvedBody = bodyColor ?: palette.textSecondary

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = resolvedContainer,
        title = {
            Text(
                text = title,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                color = resolvedTitle
            )
        },
        text = {
            Text(
                text = body,
                color = resolvedBody
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(confirmTestTag)
            ) {
                Text(
                    text = confirmLabel ?: strings.delete,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("cancel_delete_button")
            ) {
                Text(
                    text = strings.cancel,
                    color = resolvedBody
                )
            }
        }
    )
}
