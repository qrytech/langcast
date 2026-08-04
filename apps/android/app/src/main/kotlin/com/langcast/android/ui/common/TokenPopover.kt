package com.langcast.android.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.langcast.android.data.model.Token

@Composable
fun TokenPopover(token: Token, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text(token.surface) },
        text = {
            Column {
                Text("lemma: ${token.lemma}")
                Text("POS: ${token.upos}")
                token.feats.forEach { (key, value) -> Text("$key: $value") }
            }
        },
    )
}
