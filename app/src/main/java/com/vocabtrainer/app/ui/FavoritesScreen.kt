package com.vocabtrainer.app.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vocabtrainer.app.VocabViewModel
import com.vocabtrainer.app.data.ReviewWord
import com.vocabtrainer.app.data.Word
import com.vocabtrainer.app.data.accuracyPercent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(viewModel: VocabViewModel, onBack: () -> Unit) {
    val favorites by viewModel.favorites.collectAsState()
    val reviewWords by viewModel.reviewWords.collectAsState()
    val statsById = remember(reviewWords) { reviewWords.associateBy { it.wordId } }
    val words = remember(favorites) { favorites.mapNotNull { viewModel.wordById(it.wordId) } }
    val context = LocalContext.current
    val tts = rememberTtsSpeaker()

    fun speak(text: String) {
        when (tts.state) {
            TtsState.READY -> tts.speak(text)
            TtsState.FAILED -> Toast.makeText(context, "语音朗读不可用，请检查系统 TTS 引擎", Toast.LENGTH_SHORT).show()
            TtsState.INITIALIZING -> Toast.makeText(context, "语音正在初始化，请稍后再试", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("收藏夹（${words.size}）") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        if (words.isEmpty()) {
            EmptyState(
                title = "收藏夹为空",
                subtitle = "在学习、复习或搜索页点星标，就能把难词收藏到这里",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(words, key = { it.id }) { word ->
                    FavoriteCard(
                        word = word,
                        stat = statsById[word.id],
                        onSpeak = { speak(word.english) },
                        onRemove = { viewModel.toggleFavorite(word.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoriteCard(
    word: Word,
    stat: ReviewWord?,
    onSpeak: () -> Unit,
    onRemove: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = word.english,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(6.dp))
                    when {
                        stat?.mastered == true -> InfoPill("已掌握", color = MaterialTheme.colorScheme.secondary)
                        stat != null -> InfoPill("阶段 ${stat.stage + 1}/6")
                        else -> InfoPill("未学习", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = word.meaning,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append("第 ${word.unitNo} 课")
                        if (stat != null && stat.reviewCount > 0) {
                            append(" · 复习 ${stat.reviewCount} 次 · 正确率 ${stat.accuracyPercent}%")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Filled.Favorite,
                    contentDescription = "取消收藏",
                    tint = MaterialTheme.colorScheme.error
                )
            }
            SpeakButton(onClick = onSpeak)
        }
    }
}
