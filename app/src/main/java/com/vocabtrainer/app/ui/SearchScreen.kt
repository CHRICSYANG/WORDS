package com.vocabtrainer.app.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.vocabtrainer.app.VocabViewModel
import com.vocabtrainer.app.data.ReviewWord
import com.vocabtrainer.app.data.Word
import com.vocabtrainer.app.data.accuracyPercent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(viewModel: VocabViewModel, onBack: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val results = remember(query) { viewModel.searchWords(query) }
    val reviewWords by viewModel.reviewWords.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val statsById = remember(reviewWords) { reviewWords.associateBy { it.wordId } }
    val favoriteIds = remember(favorites) { favorites.map { it.wordId }.toSet() }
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
                title = { Text("搜索单词") },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("输入英文或中文，如 abandon / 放弃") },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "清空")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
            )
            Spacer(Modifier.height(10.dp))
            when {
                query.isBlank() -> EmptyState(
                    title = "搜索全库 ${viewModel.totalWords} 个单词",
                    subtitle = "支持英文、中文模糊匹配；结果中可朗读或加入收藏",
                    modifier = Modifier.padding(top = 40.dp)
                )

                results.isEmpty() -> EmptyState(
                    title = "没有找到匹配的单词",
                    subtitle = "换个关键词试试，或检查拼写",
                    modifier = Modifier.padding(top = 40.dp)
                )

                else -> {
                    Text(
                        text = "找到 ${results.size} 个结果" + if (results.size >= 100) "（仅显示前 100 个）" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(results, key = { it.id }) { word ->
                            SearchResultCard(
                                word = word,
                                stat = statsById[word.id],
                                isFavorite = word.id in favoriteIds,
                                onSpeak = { speak(word.english) },
                                onToggleFavorite = { viewModel.toggleFavorite(word.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultCard(
    word: Word,
    stat: ReviewWord?,
    isFavorite: Boolean,
    onSpeak: () -> Unit,
    onToggleFavorite: () -> Unit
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
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = if (isFavorite) "取消收藏" else "收藏",
                    tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SpeakButton(onClick = onSpeak)
        }
    }
}
