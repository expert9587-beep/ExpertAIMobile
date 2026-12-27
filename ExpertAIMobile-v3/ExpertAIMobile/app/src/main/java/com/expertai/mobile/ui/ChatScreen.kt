package com.expertai.mobile.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.expertai.mobile.ai.ChatMessage
import com.expertai.mobile.ai.ProviderKind
import com.expertai.mobile.ai.Providers

@Composable
fun ChatScreen(vm: ChatViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var typed by remember { mutableStateOf("") }

    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) vm.startListening() }

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.size - 1)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(DeepNavy, Color(0xFF0A1230))))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text("ExpertAI Mobile", style = MaterialTheme.typography.headlineSmall, color = RoyalBlue)
                Text(
                    "AI: ${state.providerLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF8FA6D8)
                )
            }
            Button(onClick = { vm.clearChat() }) { Text("Saaf") }
            Spacer(Modifier.width(8.dp))
            Button(onClick = { vm.toggleSettings() }) {
                Text(if (state.showSettings) "Band" else "Settings")
            }
        }
        Spacer(Modifier.height(12.dp))

        if (state.showSettings) {
            SettingsPanel(vm = vm, activeId = state.providerId)
            Spacer(Modifier.height(12.dp))
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            items(state.messages) { msg -> MessageBubble(msg) }
            if (state.isThinking) {
                item {
                    Text(
                        text = "Soch raha hoon...",
                        color = Color(0xFF8FA6D8),
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }

        if (state.isListening) {
            Text(
                text = state.partialText.ifEmpty { "Sun raha hoon..." },
                color = RoyalBlue,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        }

        state.error?.let {
            Text(text = it, color = Color(0xFFFF8A8A), modifier = Modifier.padding(vertical = 6.dp))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Type karo ya bolo...") },
                singleLine = true
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    vm.sendMessage(typed)
                    typed = ""
                },
                enabled = typed.isNotBlank() && !state.isThinking
            ) {
                Text("Send")
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.isListening) {
                Button(onClick = { vm.stopListening() }) { Text("Ruko") }
            } else {
                Button(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) vm.startListening()
                        else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    enabled = !state.isThinking
                ) {
                    Text("Bolo")
                }
            }
            if (state.isSpeaking) {
                Button(onClick = { vm.stopSpeaking() }) { Text("Chup") }
            }
            Button(onClick = { vm.setWakeWord(!state.wakeOn) }) {
                Text(if (state.wakeOn) "Wake: ON" else "Wake: OFF")
            }
        }
    }
}

@Composable
private fun SettingsPanel(vm: ChatViewModel, activeId: String) {
    var selectedId by remember { mutableStateOf(activeId) }
    val spec = Providers.byId(selectedId)
    var apiKey by remember(selectedId) { mutableStateOf("") }
    var model by remember(selectedId) { mutableStateOf(vm.modelFor(selectedId)) }
    var baseUrl by remember(selectedId) { mutableStateOf(vm.baseUrlFor(selectedId)) }
    var wakeKey by remember { mutableStateOf("") }
    val isCustom = spec.kind == ProviderKind.OPENAI_COMPATIBLE && spec.id == "custom"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(NavyCard, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text("AI provider chuno", color = Color.White)
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Providers.all.forEach { p ->
                FilterChip(
                    selected = p.id == selectedId,
                    onClick = { selectedId = p.id },
                    label = { Text(p.label) }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        if (vm.hasKeyFor(selectedId)) {
            Text(
                "Is provider ki key saved hai. Badalni ho to naya daalo.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF8FA6D8)
            )
            Spacer(Modifier.height(6.dp))
        }

        OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("API key") },
            placeholder = { Text(spec.keyHint) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = model,
            onValueChange = { model = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Model") },
            singleLine = true
        )
        if (isCustom) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Base URL") },
                placeholder = { Text("https://api.example.com/v1") },
                singleLine = true
            )
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { vm.saveProviderSettings(selectedId, apiKey, model, baseUrl) },
            enabled = apiKey.isNotBlank() || vm.hasKeyFor(selectedId)
        ) {
            Text("Save")
        }

        Spacer(Modifier.height(16.dp))
        Text("Wake word ke liye Picovoice AccessKey", color = Color.White)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = wakeKey,
            onValueChange = { wakeKey = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Picovoice AccessKey") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation()
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                vm.savePorcupineKey(wakeKey)
                wakeKey = ""
            },
            enabled = wakeKey.isNotBlank()
        ) {
            Text("Wake key save")
        }
    }
}

@Composable
private fun MessageBubble(msg: ChatMessage) {
    val bubbleColor = if (msg.fromUser) Color(0xFF1E3A8A) else NavyCard
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start
    ) {
        Text(
            text = msg.text,
            color = Color.White,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .background(bubbleColor, RoundedCornerShape(16.dp))
                .padding(12.dp)
        )
    }
}
