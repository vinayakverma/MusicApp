package com.example.music001

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun LyricsView(
    timedLyrics: List<TimedLyricLine>?,
    currentPositionMs: Long,
    modifier: Modifier = Modifier,
    onLyricClicked: (timeMs: Long) -> Unit = {} // Added callback for tap-to-seek
) {
    if (timedLyrics.isNullOrEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "No lyrics available or lyrics are not timed.",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        return
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val currentLineIndex by remember(timedLyrics, currentPositionMs) {
        derivedStateOf {
            timedLyrics.indexOfLast { it.timestampMs <= currentPositionMs }
        }
    }

    LaunchedEffect(currentLineIndex) {
        if (currentLineIndex != -1 && timedLyrics.isNotEmpty() && currentLineIndex < timedLyrics.size) {
            val viewportHeight = listState.layoutInfo.viewportSize.height
            val scrollOffset = -(viewportHeight / 3)
            coroutineScope.launch {
                listState.animateScrollToItem(index = currentLineIndex, scrollOffset = scrollOffset)
            }
        } else if (currentPositionMs == 0L && timedLyrics.isNotEmpty() && listState.firstVisibleItemIndex != 0) {
            coroutineScope.launch {
                listState.animateScrollToItem(index = 0)
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 16.dp, horizontal = 12.dp)
    ) {
        itemsIndexed(timedLyrics, key = { _, line -> line.timestampMs.toString() + line.text }) { index, line ->
            val isCurrentLine = index == currentLineIndex
            Text(
                text = line.text,
                fontSize = if (isCurrentLine) 20.sp else 18.sp,
                fontWeight = if (isCurrentLine) FontWeight.Bold else FontWeight.Normal,
                color = if (isCurrentLine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onLyricClicked(line.timestampMs) } // Added clickable modifier
                    .padding(vertical = if (isCurrentLine) 8.dp else 6.dp)
            )
        }
    }
}
