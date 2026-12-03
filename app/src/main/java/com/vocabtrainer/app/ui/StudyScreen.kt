package com.vocabtrainer.app.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vocabtrainer.app.VocabViewModel
import com.vocabtrainer.app.data.Word
import com.vocabtrainer.app.data.WordUnit
import kotlinx.coroutines.delay

enum class StudyMode(val label: String) {
    FLASHCARD("翻卡自评"),
    CHOICE("英→中四选一"),
    SPELLING("拼写填空")
}

private data class StudyItem(
    val word: Word,
    val retry: Boolean,
    val uid: Int
)

private data class AnswerFeedback(
    val correct: Boolean,
    val selected: String?
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyScreen(unit: WordUnit, viewModel: VocabViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val tts = rememberTtsSpeaker()

    var mode by remember(unit.no) { mutableStateOf(StudyMode.FLASHCARD) }
    var round by remember(unit.no) { mutableIntStateOf(0) }
    var queue by remember(unit.no, mode, round) {
        mutableStateOf(unit.words.shuffled().mapIndexed { i, word -> StudyItem(word, false, i) })
    }
    var nextUid by remember(unit.no, mode, round) { mutableIntStateOf(unit.words.size) }
    var index by remember(unit.no, mode, round) { mutableIntStateOf(0) }
    var revealed by remember(unit.no, mode, round) { mutableStateOf(false) }
    var feedback by remember(unit.no, mode, round) { mutableStateOf<AnswerFeedback?>(null) }
    var spelling by remember(unit.no, mode, round) { mutableStateOf("") }
    var rememberedCount by remember(unit.no, mode, round) { mutableIntStateOf(0) }
    var forgottenCount by remember(unit.no, mode, round) { mutableIntStateOf(0) }
    var retried by remember(unit.no, mode, round) { mutableStateOf(setOf<String>()) }

    val units by viewModel.units.collectAsState()
    val allWords = remember(units) { units.flatMap { it.words } }
    val item = queue.getOrNull(index)
    val options = remember(item?.uid) {
        item?.let { buildOptions(it.word, allWords) } ?: emptyList()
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
        feedback = null
        spelling = ""
        index += 1
    }

    fun scheduleRetry(word: Word) {
        if (word.id in retried) return
        retried = retried + word.id
        val insertAt = (index + 4).coerceAtMost(queue.size)
        queue = queue.toMutableList().apply {
            add(insertAt, StudyItem(word, retry = true, uid = nextUid++))
        }
    }

    fun handleAnswer(remembered: Boolean) {
        val current = item ?: return
        viewModel.logStudy()
        if (current.retry) {
            viewModel.resolveShortTerm(current.word.id, remembered)
            if (remembered) rememberedCount++ else forgottenCount++
        } else if (remembered) {
            viewModel.markStudyRemembered(current.word)
            rememberedCount++
        } else {
            viewModel.markStudyForgotten(current.word)
            forgottenCount++
            scheduleRetry(current.word)
        }
        advance()
    }

    fun handleChoice(option: String) {
        val current = item ?: return
        if (feedback != null) return
        val correct = option == current.word.meaning
        feedback = AnswerFeedback(correct, option)
        viewModel.logStudy()
        if (current.retry) {
            viewModel.resolveShortTerm(current.word.id, correct)
            if (correct) rememberedCount++ else forgottenCount++
        } else if (correct) {
            viewModel.markStudyRemembered(current.word)
            rememberedCount++
        } else {
            viewModel.markStudyForgotten(current.word)
            forgottenCount++
            scheduleRetry(current.word)
        }
    }

    fun submitSpelling() {
        val current = item ?: return
        if (feedback != null || spelling.isBlank()) return
        val correct = normalizeAnswer(spelling) == normalizeAnswer(current.word.english)
        feedback = AnswerFeedback(correct, spelling)
        viewModel.logStudy()
        if (current.retry) {
            viewModel.resolveShortTerm(current.word.id, correct)
            if (correct) rememberedCount++ else forgottenCount++
        } else if (correct) {
            viewModel.markStudyRemembered(current.word)
            rememberedCount++
        } else {
            viewModel.markStudyForgotten(current.word)
            forgottenCount++
            scheduleRetry(current.word)
        }
    }

    LaunchedEffect(feedback, item?.uid) {
        if (feedback?.correct == true) {
            delay(750)
            advance()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("第 ${unit.no} 课 · ${unit.displayTitle}") },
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
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StudyMode.entries.forEach { candidate ->
                    FilterChip(
                        selected = mode == candidate,
                        onClick = { if (mode != candidate) mode = candidate },
                        label = { Text(candidate.label) }
                    )
                }
            }

            if (item == null) {
                CompletionPanel(
                    remembered = rememberedCount,
                    forgotten = forgottenCount,
                    onAgain = { round++ },
                    onBack = onBack
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${index + 1} / ${queue.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (item.retry) {
                        Spacer(Modifier.padding(horizontal = 4.dp))
                        InfoPill("当日巩固", color = MaterialTheme.colorScheme.tertiary)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "已记住 $rememberedCount · 未记住 $forgottenCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { index.toFloat() / queue.size },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))

                when (mode) {
                    StudyMode.FLASHCARD -> FlashcardStudy(
                        item = item,
                        revealed = revealed,
                        onSpeak = { speak(item.word.english) },
                        onReveal = { revealed = true },
                        onForgotten = { handleAnswer(false) },
                        onRemembered = { handleAnswer(true) },
                        modifier = Modifier.weight(1f)
                    )

                    StudyMode.CHOICE -> ChoiceStudy(
                        item = item,
                        options = options,
                        feedback = feedback,
                        onSpeak = { speak(item.word.english) },
                        onSelect = { handleChoice(it) },
                        onContinue = { advance() },
                        modifier = Modifier.weight(1f)
                    )

                    StudyMode.SPELLING -> SpellingStudy(
                        item = item,
                        spelling = spelling,
                        feedback = feedback,
                        onSpellingChange = { spelling = it },
                        onSubmit = { submitSpelling() },
                        onContinue = { advance() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FlashcardStudy(
    item: StudyItem,
    revealed: Boolean,
    onSpeak: () -> Unit,
    onReveal: () -> Unit,
    onForgotten: () -> Unit,
    onRemembered: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        RecallCard(
            english = item.word.english,
            meaning = item.word.meaning,
            revealed = revealed,
            onSpeak = onSpeak,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
        Spacer(Modifier.height(14.dp))
        if (!revealed) {
            Button(
                onClick = onReveal,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("显示释义", style = MaterialTheme.typography.titleMedium)
            }
        } else {
            AnswerButtons(
                onForgotten = onForgotten,
                onRemembered = onRemembered
            )
        }
    }
}

@Composable
private fun ChoiceStudy(
    item: StudyItem,
    options: List<String>,
    feedback: AnswerFeedback?,
    onSpeak: () -> Unit,
    onSelect: (String) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "选择正确的中文释义",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = item.word.english,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.clickable { onSpeak() }
                )
                TextButton(onClick = onSpeak) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text("朗读", color = MaterialTheme.colorScheme.primary)
                }
                if (feedback != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (feedback.correct) "回答正确" else "正确释义：${item.word.meaning}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (feedback.correct) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                val isCorrectOption = option == item.word.meaning
                val isSelected = feedback?.selected == option
                val container = when {
                    feedback != null && isCorrectOption -> MaterialTheme.colorScheme.primaryContainer
                    feedback != null && isSelected && !feedback.correct -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surface
                }
                val content = when {
                    feedback != null && isCorrectOption -> MaterialTheme.colorScheme.onPrimaryContainer
                    feedback != null && isSelected && !feedback.correct -> MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.onSurface
                }
                OutlinedButton(
                    onClick = { onSelect(option) },
                    enabled = feedback == null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = container,
                        contentColor = content,
                        disabledContainerColor = container,
                        disabledContentColor = content
                    )
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        if (feedback != null && !feedback.correct) {
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(if (item.retry) "继续" else "继续（已加入复习库）")
            }
        }
    }
}

@Composable
private fun SpellingStudy(
    item: StudyItem,
    spelling: String,
    feedback: AnswerFeedback?,
    onSpellingChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "根据释义拼写英文",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = item.word.meaning,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                if (feedback == null) {
                    Text(
                        text = "共 ${normalizeAnswer(item.word.english).length} 个字符（不含空格标点）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = if (feedback.correct) "拼写正确" else "正确拼写：${item.word.english}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (feedback.correct) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = spelling,
            onValueChange = onSpellingChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("输入英文") },
            singleLine = true,
            enabled = feedback == null,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSubmit() })
        )
        Spacer(Modifier.height(10.dp))
        if (feedback == null) {
            Button(
                onClick = onSubmit,
                enabled = spelling.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("提交")
            }
        } else if (!feedback.correct) {
            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(if (item.retry) "继续" else "继续（已加入复习库）")
            }
        }
    }
}

@Composable
private fun CompletionPanel(
    remembered: Int,
    forgotten: Int,
    onAgain: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "本单元完成",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "已记住 $remembered 个 · 未记住 $forgotten 个",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (forgotten > 0) {
                "未记住的词已进入复习库，明天开始按记忆曲线复习"
            } else {
                "全部记住，继续保持"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = onAgain,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("再背一遍")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onBack,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("返回单元列表")
        }
    }
}

private fun buildOptions(word: Word, pool: List<Word>): List<String> {
    val distractors = pool.asSequence()
        .map { it.meaning }
        .filter { it != word.meaning }
        .distinct()
        .toList()
        .shuffled()
        .take(3)
    return (distractors + word.meaning).shuffled()
}

private fun normalizeAnswer(text: String): String =
    text.lowercase().filter { it.isLetterOrDigit() }
