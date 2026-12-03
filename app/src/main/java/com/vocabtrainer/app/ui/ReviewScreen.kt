package com.vocabtrainer.app.ui

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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

private data class ReviewItem(
    val word: ReviewWord,
    val retry: Boolean,
    val early: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(viewModel: VocabViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val tts = rememberTtsSpeaker()
    val unitCounts by viewModel.unitReviewCounts.collectAsState()

    var unitFilter by remember { mutableStateOf<Int?>(null) }
    var early by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var loaded by remember { mutableStateOf(false) }
    var queue by remember { mutableStateOf<List<ReviewItem>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    var rememberedCount by remember { mutableIntStateOf(0) }
    var forgottenCount by remember { mutableIntStateOf(0) }
    var retried by remember { mutableStateOf(setOf<String>()) }

    LaunchedEffect(unitFilter, early, reloadKey) {
        loaded = false
        val today = DateUtils.today()
        val pool = viewModel.reviewPool(unitFilter, early)
        queue = pool.map { word ->
            ReviewItem(
                word = word,
                retry = word.shortTermPending,
                early = word.dueDate > today
            )
        }
        index = 0
        revealed = false
        rememberedCount = 0
        forgottenCount = 0
        retried = emptySet()
        loaded = true
    }

    val speak: (String) -> Unit = { text ->
        when (tts.state) {
            TtsState.READY -> tts.speak(text)
            TtsState.FAILED -> Toast.makeText(
                context,
                "语音朗读不可用，请检查系统 TTS 引擎",
                Toast.LENGTH_SHORT
            ).show()

            TtsState.INITIALIZING -> Toast.makeText(
                context,
                "语音正在初始化，请稍后再试",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun advance() {
        revealed = false
        index += 1
    }

    fun answer(remembered: Boolean) {
        val current = queue.getOrNull(index) ?: return
        viewModel.logReview()
        if (current.retry) {
            viewModel.resolveShortTerm(current.word.wordId, remembered)
        } else if (remembered) {
            viewModel.markReviewRemembered(current.word)
        } else {
            viewModel.markReviewForgotten(current.word)
            if (current.word.wordId !in retried) {
                retried = retried + current.word.wordId
                val insertAt = (index + 4).coerceAtMost(queue.size)
                queue = queue.toMutableList().apply {
                    add(
                        insertAt,
                        current.copy(
                            retry = true,
                            word = current.word.copy(
                                stage = 0,
                                shortTermPending = true,
                                dueDate = DateUtils.today()
                            )
                        )
                    )
                }
            }
        }
        if (remembered) rememberedCount++ else forgottenCount++
        advance()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("复习") },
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "提前复习",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.padding(horizontal = 3.dp))
                Switch(checked = early, onCheckedChange = { early = it })
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (early) "含未到期单词" else "仅到期单词",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = unitFilter == null,
                    onClick = { unitFilter = null },
                    label = { Text("全部单元") }
                )
                unitCounts.keys.sorted().forEach { unitNo ->
                    FilterChip(
                        selected = unitFilter == unitNo,
                        onClick = { unitFilter = unitNo },
                        label = { Text("第 $unitNo 课") }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            when {
                !loaded -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }

                queue.isEmpty() -> Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (early) {
                        EmptyState(
                            title = "没有可复习的单词",
                            subtitle = "当前筛选的单元里还没有加入复习库的单词，先去单元里背单词吧"
                        )
                    } else {
                        EmptyState(
                            title = "今天没有到期单词",
                            subtitle = "可以点「提前复习」巩固未到期的单词，或去单元里学习新词",
                            actionLabel = "提前复习"
                        ) { early = true }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onBack) { Text("返回首页") }
                }

                index >= queue.size -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        CelebrationConfetti(modifier = Modifier.fillMaxSize())
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (early) "提前复习完成" else "今日复习完成",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "已记住 $rememberedCount 个 · 未记住 $forgottenCount 个",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "记住的词进入下一阶段；未记住的词今天还会再巩固一次，明天继续复习",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Spacer(Modifier.height(28.dp))
                            Button(
                                onClick = { reloadKey++ },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Text("再来一轮")
                            }
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Text("返回首页")
                            }
                        }
                    }
                }

                else -> {
                    val current = queue[index]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProgressRing(
                            progress = index.toFloat() / queue.size,
                            modifier = Modifier.size(52.dp),
                            strokeWidth = 5.dp
                        ) {
                            Text(
                                text = "${index}/${queue.size}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.padding(horizontal = 6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (current.early) {
                                    InfoPill("提前", color = MaterialTheme.colorScheme.tertiary)
                                }
                                if (current.retry) {
                                    InfoPill("当日巩固", color = MaterialTheme.colorScheme.secondary)
                                }
                                InfoPill("阶段 ${current.word.stage + 1}/6")
                            }
                            Text(
                                text = if (current.early) {
                                    "原定 ${DateUtils.format(current.word.dueDate)} 复习"
                                } else {
                                    "剩余 ${queue.size - index} 个"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    RecallCard(
                        english = current.word.english,
                        meaning = current.word.meaning,
                        revealed = revealed,
                        onSpeak = { speak(current.word.english) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                    Spacer(Modifier.height(14.dp))
                    if (!revealed) {
                        Button(
                            onClick = { revealed = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Text("显示释义", style = MaterialTheme.typography.titleMedium)
                        }
                    } else {
                        AnswerButtons(
                            onForgotten = { answer(false) },
                            onRemembered = { answer(true) }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}
