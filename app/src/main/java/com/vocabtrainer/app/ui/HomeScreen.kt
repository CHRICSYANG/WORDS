package com.vocabtrainer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vocabtrainer.app.VocabViewModel
import com.vocabtrainer.app.data.DailyStat
import com.vocabtrainer.app.data.DateUtils
import com.vocabtrainer.app.data.MemoryCurve
import com.vocabtrainer.app.data.WordUnit
import kotlinx.coroutines.launch

private data class WeekDayStat(
    val date: Int,
    val learned: Int,
    val reviewed: Int,
    val label: String
) {
    val total: Int get() = learned + reviewed
}

@Composable
fun HomeScreen(
    viewModel: VocabViewModel,
    onOpenUnit: (WordUnit) -> Unit,
    onOpenReview: () -> Unit,
    onOpenReviewList: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenSearch: () -> Unit
) {
    val units by viewModel.units.collectAsState()
    val wordsLoading by viewModel.wordsLoading.collectAsState()
    val reviewWords by viewModel.reviewWords.collectAsState()
    val unitReviewCounts by viewModel.unitReviewCounts.collectAsState()
    val unitMasteredCounts by viewModel.unitMasteredCounts.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val dailyStats by viewModel.dailyStats.collectAsState()

    val today = DateUtils.today()
    val activeWords = reviewWords.filter { !it.mastered }
    val dueCount = activeWords.count { it.dueDate <= today }
    val masteredCount = reviewWords.count { it.mastered }
    val todayStat = dailyStats.firstOrNull { it.date == today } ?: DailyStat(today, 0, 0)
    val suggestedNew = (MemoryCurve.DAILY_NEW_GOAL - dueCount).coerceAtLeast(0)
    val streak = remember(dailyStats, today) { computeStreak(dailyStats, today) }
    val weekStats = remember(dailyStats, today) {
        (6 downTo 0).map { offset ->
            val date = DateUtils.plusDays(today, -offset)
            val stat = dailyStats.firstOrNull { it.date == date }
            WeekDayStat(
                date = date,
                learned = stat?.learned ?: 0,
                reviewed = stat?.reviewed ?: 0,
                label = DateUtils.formatShort(date)
            )
        }
    }
    val unitRows = remember(units) { units.chunked(2) }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    if (wordsLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "正在加载词库…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    Scaffold { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "单词记忆",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "UNIT 背单词 · 按记忆曲线安排复习",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "已掌握 $masteredCount / ${viewModel.totalWords}",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            item {
                TodayTaskCard(
                    dueCount = dueCount,
                    suggestedNew = suggestedNew,
                    learnedToday = todayStat.learned,
                    reviewedToday = todayStat.reviewed,
                    onReview = onOpenReview,
                    onStudy = {
                        scope.launch { listState.animateScrollToItem(5) }
                    }
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionCard(
                        icon = Icons.Filled.Search,
                        label = "搜索单词",
                        value = "${viewModel.totalWords} 词",
                        modifier = Modifier.weight(1f),
                        onClick = onOpenSearch
                    )
                    QuickActionCard(
                        icon = Icons.Filled.Favorite,
                        label = "收藏夹",
                        value = "${favorites.size} 个",
                        modifier = Modifier.weight(1f),
                        onClick = onOpenFavorites
                    )
                    QuickActionCard(
                        icon = Icons.AutoMirrored.Filled.List,
                        label = "词库",
                        value = "${reviewWords.size} 条",
                        modifier = Modifier.weight(1f),
                        onClick = onOpenReviewList
                    )
                }
            }

            item {
                WeekStatsCard(
                    week = weekStats,
                    streak = streak,
                    totalLearned = weekStats.sumOf { it.learned },
                    totalReviewed = weekStats.sumOf { it.reviewed }
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "UNIT 进度",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${units.size} 个单元",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(unitRows, key = { row -> row.first().no }) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { unit ->
                        UnitProgressCard(
                            unit = unit,
                            mastered = unitMasteredCounts[unit.no] ?: 0,
                            reviewCount = unitReviewCounts[unit.no] ?: 0,
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenUnit(unit) }
                        )
                    }
                    if (row.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayTaskCard(
    dueCount: Int,
    suggestedNew: Int,
    learnedToday: Int,
    reviewedToday: Int,
    onReview: () -> Unit,
    onStudy: () -> Unit
) {
    val done = reviewedToday
    val totalTask = done + dueCount
    val progress = if (totalTask == 0) 1f else done.toFloat() / totalTask

    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "今日任务",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (dueCount > 0) "$dueCount 个单词待复习" else "今天没有到期单词",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "建议新学 $suggestedNew 个 · 今日已学 $learnedToday · 已复习 $reviewedToday",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                    )
                }
                ProgressRing(
                    progress = progress,
                    modifier = Modifier.size(68.dp),
                    strokeWidth = 7.dp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = "${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onReview,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (dueCount > 0) "开始复习" else "提前复习")
                }
                OutlinedButton(
                    onClick = onStudy,
                    modifier = Modifier.weight(1f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.4f)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Text("去学习")
                }
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WeekStatsCard(
    week: List<WeekDayStat>,
    streak: Int,
    totalLearned: Int,
    totalReviewed: Int
) {
    val maxValue = maxOf(1, week.maxOfOrNull { it.total } ?: 1)
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "近 7 天学习",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "学习 $totalLearned · 复习 $totalReviewed",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "连续打卡",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$streak 天",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                week.forEach { day ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(60.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .background(
                                        MaterialTheme.colorScheme.surfaceVariant,
                                        RoundedCornerShape(6.dp)
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                if (day.learned > 0) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(56.dp * (day.learned.toFloat() / maxValue))
                                            .background(
                                                MaterialTheme.colorScheme.secondary,
                                                RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
                                            )
                                    )
                                }
                                if (day.reviewed > 0) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(56.dp * (day.reviewed.toFloat() / maxValue))
                                            .background(
                                                MaterialTheme.colorScheme.primary,
                                                RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
                                            )
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = day.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendDot(
                    color = MaterialTheme.colorScheme.secondary,
                    text = "学习"
                )
                LegendDot(
                    color = MaterialTheme.colorScheme.primary,
                    text = "复习"
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, RoundedCornerShape(50))
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun UnitProgressCard(
    unit: WordUnit,
    mastered: Int,
    reviewCount: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val total = unit.words.size
    val progress = if (total == 0) 0f else mastered.toFloat() / total
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProgressRing(
                progress = progress,
                modifier = Modifier.size(48.dp),
                strokeWidth = 5.dp
            ) {
                Text(
                    text = "${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "第 ${unit.no} 课",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = unit.displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "掌握 $mastered / $total" + if (reviewCount > 0) " · 复习中 $reviewCount" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

private fun computeStreak(stats: List<DailyStat>, today: Int): Int {
    val byDate = stats.associateBy { it.date }
    var day = if ((byDate[today]?.total ?: 0) > 0) today else DateUtils.plusDays(today, -1)
    var count = 0
    while (true) {
        val stat = byDate[day] ?: break
        if (stat.total <= 0) break
        count++
        day = DateUtils.plusDays(day, -1)
    }
    return count
}
