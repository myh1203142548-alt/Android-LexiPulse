# 词脉 (LexiPulse)

[![Platform](https://img.shields.io/badge/Android-7.0%2B%20(API%2024--35)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![UI](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Offline](https://img.shields.io/badge/Offline-100%25%20No%20Internet-0F766E)](#纯离线与零权限说明)
[![License](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

一款界面温润克制、**零网络权限、纯离线运行**的 Android 原生 **CET-4 四级 / CET-6 六级 / 考研英语** 单词记忆应用（Kotlin + Jetpack Compose）。内置 **FSRS-4.5 动态记忆调度**、词根词缀星图与近义辨析矩阵、认知负荷阶梯考核、离线趣味小游戏，并提供完整的**卸载重装留存与换机迁移**历史学习记录保存方案。

**[下载 Android 安装包（APK，约 15.9 MB）](https://github.com/myh1203142548-alt/Android-LexiPulse/releases/download/v1.0.0/LexiPulse-1.0.0.apk)**

支持 Android 7.0 及以上设备，无需登录 GitHub 即可下载。

---

## 界面预览

| 今日学习 | 结构解码初识 | 测验与 FSRS 间隔反馈 |
| :---: | :---: | :---: |
| ![今日学习](docs/screenshots/home.png) | ![结构解码](docs/screenshots/study_decode.png) | ![测验与FSRS反馈](docs/screenshots/study_quiz_fsrs.png) |

| 词根星图（Canvas 交互） | 趣味挑战竞技场 | 数据备份与防卸载保护 |
| :---: | :---: | :---: |
| ![词根星图](docs/screenshots/root_constellation.png) | ![趣味挑战](docs/screenshots/arena.png) | ![数据备份](docs/screenshots/stats_backup.png) |

| 恢复预览与 SHA-256 校验 | 学习历史记录明细 | 三库总览与成就勋章馆 |
| :---: | :---: | :---: |
| ![恢复预览](docs/screenshots/restore_preview.png) | ![学习历史明细](docs/screenshots/history_detail.png) | ![成就与总览](docs/screenshots/stats_achievements.png) |

---

## 核心特性

### 1. 全量离线考纲词库与词脉图谱
- **三库全量覆盖（共 6,158 个去重核心词，三库共享记忆进度）**：
  - **CET-4 大学英语四级**：3,846 词（154 关，每关 25 词）
  - **CET-6 大学英语六级**：5,406 词（217 关）
  - **考研英语（一/二）**：4,801 词（193 关）
- **词根词缀与近义辨析矩阵**：基于开源 `skywind3000/ECDICT` 构建 5.32 MB 预置 SQLite 词库 `vocab_seed.db`，包含 **368 个词根/词缀**（2,467 条词-根关联）、**1,076 组近义与易混辨析**（3,729 条细微语义对比），以及 **36,948 条预计算高干扰度易混选项**（平均每词 6.00 个干扰项）。
- **交互式词根星图与秒级检索**：支持离线中英文及词根检索；点击词根打开 Canvas 辐射星图，节点按掌握状态着色，支持查词与专题记忆。

### 2. FSRS-4.5 科学编排与认知阶梯考核
- **动态记忆建模（DSR 模型）**：独立追踪每个单词的难度 $D$、记忆稳定性 $S$ 与实时可提取率 $R$；每次作答显示「忘记 / 困难 / 良好 / 轻松」预测间隔并结合正误、耗时与提示情况智能推荐评分。
- **科学呈现逻辑与防干扰错峰**：复习队列按**最低实时保留率优先**抢救临界遗忘词；新词按 BNC / 现代语料库词频与柯林斯星级划分 T1–T4 梯度，支持切换「科学编排 / 考频冲刺 / 词根工坊」，初学阶段自动错开近义词以减少记忆干扰；连续遗忘 ≥ 4 次自动标记为顽固词供专项攻坚。
- **认知负荷阶梯考核**：随掌握度自动升级题型：`L0 结构解码` → `L1 看英选义` → `L2 看义选词 / 听音辨词` → `L3 近义细微辨析`（自动掩码目标词）→ `L4 主动拼写产出`（字母拼块/键盘及逐字符对比）。同时提供「经典记忆翻卡」自评模式，支持美式 / 英式本地离线 TTS 朗读。

### 3. 趣味挑战与坚持引导
- **长期激励闭环**：连续打卡火焰与「冻结合约盾」（每满 7 天赠送 1 枚，可抵消单日断签）、7 阶学术段位、12 项成就勋章与每日学术悬赏任务。
- **3 款离线快节奏训练**：**词脉闪电战（60s 极速，5 连击 +2s）**、**易混词擂台（10 轮对比对决）**、**词根工坊（构词匹配）**。
- **可视化统计面板**：Canvas 绘制 **FSRS 遗忘曲线对比图**、**未来 7 天复习负荷预测柱状图**、**近 12 周学习热力图**与三库协同掌握总览。

### 4. 三重历史学习记录保存与换机迁移
确保学习者在**卸载重装**或**更换新手机**时保留完整记录（涵盖个人档案与偏好、FSRS 词卡状态、复习流水、每日学习账本、成就解锁时间、已领任务、小游戏战绩）：
1. **下载目录自动备份（Android 10+ 免权限）**：每次学习、收藏、领奖或小游戏完成后自动通过 `MediaStore.Downloads` 更新 `下载/LexiPulse/LexiPulse_AutoBackup.json`，卸载重装后副本仍保留；内置**空状态保护**，重装后的空白数据不会覆盖原有备份。
2. **文件导出 / 导入（SAF）与一键分享（FileProvider）**：可导出带 **SHA-256 校验码** 的 `.json` 备份文件，或一键分享至微信、QQ、快传、邮件发送到新手机。
3. **系统级自动备份与直连换机规则**：已配置 `backup_rules.xml` 与 `data_extraction_rules.xml`，仅包含轻量用户数据库 `lexipulse_user.db` 与备份配置，排除静态词库 `vocab_seed.db`。
4. **安全校验与幂等智能合并**：导入前执行格式与 SHA-256 完整性校验并弹出预览窗口，支持 **智能合并恢复（推荐）**（按较新时间戳保留状态、收藏并集、流水去重、每日数据取最大值）与 **完整覆盖恢复**；词条同时记录 `wordId` 与 `wordLower`，支持跨词库版本重映射。
5. **学习历史记录明细**：内置「每日学习账本」与「复习流水」双标签页，点击词条可直达详情。

---

## 纯离线与零权限说明

词脉不申请 `INTERNET`、`ACCESS_NETWORK_STATE` 或任何运行时外部存储读写权限（仅在清单中通过 `<queries>` 声明系统 `TTS_SERVICE` 用于本地离线发音）。所有词库检索、记忆调度、测验评估、统计绘制与备份恢复均完全在设备本地完成，不收集或上传任何用户数据。

---

## 下载与安装

点击 [下载 LexiPulse-1.0.0.apk](https://github.com/myh1203142548-alt/Android-LexiPulse/releases/download/v1.0.0/LexiPulse-1.0.0.apk)，支持 Android 7.0 / API 24 及以上设备，直接安装即可，下载过程无需登录 GitHub。也可以前往 [v1.0.0 Release 发布页](https://github.com/myh1203142548-alt/Android-LexiPulse/releases/tag/v1.0.0) 下载。  
如需验证文件完整性，可比对 Release 附带的 [SHA256SUMS.txt](https://github.com/myh1203142548-alt/Android-LexiPulse/releases/download/v1.0.0/SHA256SUMS.txt)：

```bash
shasum -a 256 LexiPulse-1.0.0.apk
```

---

## 项目结构

```text
.
├── app/
│   ├── build.gradle.kts              # 模块构建与可选 Release 签名配置
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml   # 零网络权限 + TTS 查询 + 系统备份规则 + FileProvider
│       │   ├── assets/
│       │   │   ├── vocab_seed.db     # 预置离线 SQLite 考纲词库（5.32 MB）
│       │   │   └── ECDICT_LICENSE.txt
│       │   ├── java/com/lexipulse/vocab/
│       │   │   ├── MainActivity.kt
│       │   │   ├── domain/           # Models, FsrsScheduler, LearningPathScheduler, AssessmentEngine, GamificationEngine, BackupModels
│       │   │   ├── data/             # LexiconAssetDb, UserProgressDb, BackupStorageManager, VocabRepository, OfflineTtsManager
│       │   │   └── ui/               # theme/, viewmodel/, components/, screens/, MainApp.kt
│       │   └── res/                  # 图标、主题、backup_rules.xml、data_extraction_rules.xml、file_paths.xml
│       └── test/java/com/lexipulse/vocab/domain/
│           ├── FsrsSchedulerTest.kt
│           ├── AssessmentEngineTest.kt
│           ├── LearningPathSchedulerTest.kt
│           ├── GamificationEngineTest.kt
│           └── BackupCodecTest.kt
├── scripts/
│   └── build_vocab_db.py             # 可选：从 skywind3000/ECDICT 重新构建离线词库
├── docs/screenshots/                 # 应用运行截图
├── gradle/wrapper/
├── keystore.properties.example       # 正式签名配置模板
├── CHANGELOG.md
├── LICENSE
├── build.gradle.kts
└── settings.gradle.kts
```

---

## 本地构建与测试

### 环境要求
- JDK 17
- Android SDK（`compileSdk 35`、`minSdk 24`、`targetSdk 35`）
- Gradle 8.11.1（仓库已内置 `gradlew` Wrapper）
- Python 3（仅重新构建词库 `scripts/build_vocab_db.py` 时需要）

### 常用命令

```bash
# 运行全部 JVM 单元测试（共 19 项）
./gradlew testDebugUnitTest

# 构建 Debug 安装包
./gradlew assembleDebug

# 构建 Release 安装包（未配置 keystore.properties 时自动使用默认签名）
./gradlew assembleRelease

# 可选：重新下载 ECDICT 源数据并构建 app/src/main/assets/vocab_seed.db
python3 scripts/build_vocab_db.py
```

### 使用自定义正式密钥签名

1. 将 `keystore.properties.example` 复制为 `keystore.properties`（已被 `.gitignore` 忽略）。
2. 填入你的密钥文件路径、别名与密码：
   ```properties
   storeFile=release.jks
   storePassword=YOUR_STORE_PASSWORD
   keyAlias=YOUR_KEY_ALIAS
   keyPassword=YOUR_KEY_PASSWORD
   ```
3. 执行 `./gradlew assembleRelease`，输出产物位于 `app/build/outputs/apk/release/app-release.apk`。

---

## 开源协议与致谢

- 本项目基于 [MIT License](LICENSE) 开源。
- 预置离线四级/六级/考研词库、词根图谱与近义辨析数据基于开源项目 [skywind3000/ECDICT](https://github.com/skywind3000/ECDICT)（MIT License）加工构建，详见应用内及 [ECDICT_LICENSE.txt](app/src/main/assets/ECDICT_LICENSE.txt)。
