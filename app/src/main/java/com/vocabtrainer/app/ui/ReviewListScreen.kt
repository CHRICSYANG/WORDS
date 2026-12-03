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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.vocabtrainer.app.VocabViewModel
import com.vocabtrainer.app.data.DateUtils
import com.vocabtrainer.app.data.ReviewWord
import com.vocabtrainer.app.data.accuracyPercent

private enum class LibraryFilter(val label: String) {
    ALL("全部"),
    DUE("待复习"),
    MASTERED("已掌握"),
    FAVORITE("收藏")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewListScreen(viewModel: VocabViewModel, onBack: () -> Unit) {
    val words by viewModel.reviewWords.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val context = LocalContext.current
    val tts = rememberTtsSpeaker()
    var filter by remember { mutableStateOf(LibraryFilter.ALL) }

    val favoriteIds = remember(favorites) { favorites.map { it.wordId }.toSet() }
    val today = DateUtils.today()
    val filtered = remember(words, filter, favoriteIds, today) {
        when (filter) {
            LibraryFilter.ALL -> words
            LibraryFilter.DUE -> words.filter { !it.mastered && it.dueDate <= today }
            LibraryFilter.MASTERED -> words.filter { it.mastered }
            LibraryFilter.FAVORITE -> words.filter { it.wordId in favoriteIds }
        }
    }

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
                title = { Text("词库（${words.size}）") },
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
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryFilter.entries.forEach { candidate ->
                    FilterChip(
                        selected = filter == candidate,
                        onClick = { filter = candidate },
                        label = { Text(candidate.label) }
                    )
                }
            }
            if (filtered.isEmpty()) {
                EmptyState(
                    title = when (filter) {
                        LibraryFilter.ALL -> "词库为空"
                        LibraryFilter.DUE -> "当前没有待复习单词"
                        LibraryFilter.MASTERED -> "还没有已掌握的单词"
                        LibraryFilter.FAVORITE -> "还没有收藏单词"
                    },
                    subtitle = when (filter) {
                        LibraryFilter.ALL -> "背单词时点「未记住」的单词会进入这里"
                        LibraryFilter.DUE -> "可以休息一下，或去学习新单词"
                        LibraryFilter.MASTERED -> "完成阶段 5 的复习后会标记为已掌握"
                        LibraryFilter.FAVORITE -> "在学习、复习或搜索页点星标即可收藏"
                    },
                    modifier = Modifier.padding(top = 48.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.wordId }) { item ->
                        LibraryCard(
                            item = item,
                            isFavorite = item.wordId in favoriteIds,
                            onSpeak = { speak(item.english) },
                            onToggleFavorite = { viewModel.toggleFavorite(item.wordId) },
                            onRelearn = {
                                viewModel.resetToLearning(item.wordId)
                                Toast.makeText(context, "已重新加入复习计划，明天开始", Toast.LENGTH_SHORT).show()
                            },
                            onDelete = {
                                viewModel.remove(item.wordId)
                                Toast.makeText(context, "已移出复习库", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryCard(
    item: ReviewWord,
    isFavorite: Boolean,
    onSpeak: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRelearn: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.english,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.width(6.dp))
                        if (item.mastered) {
                            InfoPill("已掌握", color = MaterialTheme.colorScheme.secondary)
                        } else if (item.shortTermPending) {
                            InfoPill("今日巩固", color = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.meaning,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (isFavorite) "取消收藏" else "收藏",
                        tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "移出复习库",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (item.mastered) {
                    "已掌握 · 阶段 6/6 · 复习 ${item.reviewCount} 次 · 正确率 ${item.accuracyPercent}% · 错 ${item.wrongCount} 次"
                } else {
                    "第 ${item.unitNo} 课 · 阶段 ${item.stage + 1}/6 · 复习 ${item.reviewCount} 次 · " +
                        "正确率 ${if (item.reviewCount == 0) "—" else "${item.accuracyPercent}%"} · 错 ${item.wrongCount} 次"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (item.mastered) "已毕业，不再进入复习队列" else "下次复习 ${DateUtils.format(item.dueDate)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                if (!item.mastered) {
                    SpeakButton(onClick = onSpeak)
                }
                if (item.mastered) {
                    TextButton(onClick = onRelearn) {
                        Text("重新学习")
                    }
                }
            }
        }
    }
}
