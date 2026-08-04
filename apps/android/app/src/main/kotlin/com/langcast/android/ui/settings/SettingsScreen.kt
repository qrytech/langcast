package com.langcast.android.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(currentUrl: String?, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(currentUrl ?: "http://") }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Backend server", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Enter the pipeline API's address — your PC's LAN IP and port, " +
                "e.g. http://10.174.104.136:8000. Find your PC's IP via " +
                "ipconfig; it can change across networks.",
        )
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Backend URL") },
        )
        Button(onClick = { onSave(text) }, modifier = Modifier.fillMaxWidth()) {
            Text("Save")
        }
    }
}
