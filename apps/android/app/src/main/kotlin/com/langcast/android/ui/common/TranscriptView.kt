package com.langcast.android.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.langcast.android.data.model.Segment
import com.langcast.android.data.model.Token

// Mirrors apps/web/src/TranscriptView.tsx's NO_SPACE_BEFORE check (matches
// tokens that shouldn't get a leading space, e.g. punctuation).
private val NO_SPACE_BEFORE_CHARS = setOf('.', ',', '!', '?', ';', ':', ')', ']', '»', '"', '\'', '’')

/**
 * Shared segment list + tap-word popover, used by both manual playback and
 * Spotify sync (which passes onSeek = null for a read-only view driven by
 * externally interpolated playback position).
 */
@Composable
fun TranscriptView(
    segments: List<Segment>,
    currentTimeSeconds: Double,
    onSeek: ((Double) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    var selectedToken by remember { mutableStateOf<Token?>(null) }
    val activeIndex = segments.indexOfFirst { currentTimeSeconds >= it.start && currentTimeSeconds < it.end }

    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) listState.animateScrollToItem(activeIndex)
    }

    LazyColumn(state = listState, modifier = modifier) {
        itemsIndexed(segments) { i, seg ->
            val isActive = i == activeIndex
            val rowModifier = Modifier
                .fillMaxWidth()
                .background(if (isActive) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                .padding(12.dp)
                .let { base -> if (onSeek != null) base.clickable { onSeek(seg.start) } else base }

            androidx.compose.foundation.layout.Column(modifier = rowModifier) {
                FlowRow {
                    seg.tokens.forEachIndexed { ti, token ->
                        if (ti > 0 && token.surface.firstOrNull() !in NO_SPACE_BEFORE_CHARS) {
                            Text(" ")
                        }
                        Text(
                            token.surface,
                            modifier = Modifier.clickable { selectedToken = token },
                        )
                    }
                    if (seg.tokens.isEmpty()) {
                        Text(seg.sourceText)
                    }
                }
                seg.translatedText?.let {
                    Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    selectedToken?.let { token -> TokenPopover(token) { selectedToken = null } }
}
