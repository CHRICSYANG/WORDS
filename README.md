# 单词记忆（Words）

一个简洁的安卓背单词 App：按 UNIT 选择单词表、先回想再看释义，未记住的单词自动进入本地复习库，并按艾宾浩斯记忆曲线安排复习。

单词数据来自用户提供的 `单词表v7.pdf`（扫描版），经 OCR 解析后整理为应用内置数据 `app/src/main/assets/words.json`，随工程一起入库，构建时不依赖任何外部文件。

## 功能

- **按 UNIT 背单词**：首页列出全部 40 个 UNIT，点击进入后随机打乱顺序出现英文单词。
- **先回想，再看释义**：默认只显示英文，点「显示释义」后显示准确中文释义，同时出现「未记住」「已记住」两个按钮。
- **未记住入库**：点「未记住」的单词写入本地 Room（SQLite）数据库，首页「未记住词库」可查看全部单词、记忆阶段和下次复习日期，也可手动移出。
- **每日复习**：首页顶部显示今天到期的复习数量，点「开始复习」逐词复习；复习结果实时更新下次复习时间和记忆阶段。
- **纯本地运行**：不联网、不收集任何数据，卸载即清除全部记录。

## 记忆曲线规则

采用简化的艾宾浩斯间隔重复（参考 SM-2 的间隔序列，规则固定、简单可预期）：

| 记忆阶段 | 0 | 1 | 2 | 3 | 4 | 5 |
| --- | --- | --- | --- | --- | --- | --- |
| 下次间隔（天） | 1 | 2 | 4 | 7 | 15 | 30 |

- 学习时点「未记住」：单词写入复习库，阶段记为 0，**次日**（+1 天）到期复习。
- 复习时点「已记住」：阶段 +1，按新阶段对应的间隔安排下次复习（依次为 2、4、7、15、30 天，30 天封顶，之后每 30 天巩固一次）。
- 复习时点「未记住」：阶段重置为 0，**次日**再次复习，并累计错误次数。
- 因此一个总记不住的单词会依次经历 1 → 2 → 4 → 7 → 15 → 30 天的间隔；每次答错都会回到 1 天重新开始。
- 首页的「今日复习」= 所有 `到期日期 <= 今天` 的单词；日期按手机本地时区计算，跨天以本地零点为界。

## 数据说明

- 来源：`单词表v7.pdf`，共 127 页、40 个 UNIT（第 1–40 课）。
- 解析结果：**40 个 UNIT，2221 个单词/短语**（含词组、一词多义合并为同一条释义）。
- 解析方式：扫描页 OCR（RapidOCR + Tesseract 英文列二次识别），按版面坐标还原「英文 / 音标 / 中文释义」三列并合并跨页条目；随后做完整性统计、词典校验和抽样页面逐条对照，修正了 20 余处 OCR 错字。
- `words.json` 结构：

```json
{
  "units": [
    {
      "no": 1,
      "title": "01 - Fall in Love with English",
      "words": [
        { "id": "1-1", "en": "add up", "zh": "合计" }
      ]
    }
  ]
}
```

> 说明：原 PDF 为扫描件且带有水印，个别生僻字仍可能存在识别误差；如发现错误可直接修改 `words.json` 中对应条目，重新构建即可。

## 构建与安装

环境要求：JDK 17+，Android SDK（compileSdk 35、build-tools 35.0.0）。首次构建需联网下载 Gradle 与依赖。

### Android Studio

1. 用 Android Studio 打开本目录（或 `File > Open` 选择本工程）。
2. 等待 Gradle Sync 完成（会自动下载依赖）。
3. 连接手机或启动模拟器，点击 Run。

### 命令行

```bash
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。

安装到手机（需开启 USB 调试）：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

也可以直接把 APK 传到手机点击安装（debug 包使用 Android 默认调试签名）。

### GitHub Actions

`.github/workflows/android-build.yml` 会在以下场景自动构建：

- push 到 `main` 分支；
- 手动触发（Actions → Android Build → Run workflow）；
- 推送 `v*` 标签时，额外创建 GitHub Release 并附上 debug APK。

每次构建都会上传名为 `vocab-app-debug` 的 artifact（内含 `app-debug.apk`）。

## 工程结构

```
app/src/main/
├── assets/words.json                  # 内置单词数据（40 UNIT / 2221 词）
├── java/com/vocabtrainer/app/
│   ├── MainActivity.kt                # 入口与页面导航
│   ├── VocabViewModel.kt              # 状态与业务动作
│   ├── data/
│   │   ├── Models.kt                  # Word / WordUnit
│   │   ├── WordRepository.kt          # 读取 assets/words.json
│   │   ├── AppDatabase.kt             # Room 实体、DAO、数据库
│   │   └── ReviewRepository.kt        # 记忆曲线与复习读写
│   └── ui/                            # Compose 界面（首页/学习/复习/词库）
└── res/                               # 主题、图标、字符串
```

技术栈：Kotlin 2.0、Jetpack Compose（Material 3）、Room、KSP；minSdk 24，targetSdk 35。

## 使用提示

- 学习时「已记住」不会写入复习库，只有「未记住」的单词才进入复习计划。
- 复习时「已记住」会推进记忆阶段；「未记住」会重置到阶段 0。
- 若想彻底移除某个词，进入「未记住词库」点右侧删除按钮。
- 每天打开首页即可看到当天需要复习的单词数量，建议在固定时间完成复习。
