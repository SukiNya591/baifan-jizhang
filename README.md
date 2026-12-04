# 白饭记账

一个很小的 Android 记账 App：**今天花了多少、今天进账多少**，一天一屏就能看完。

原生 Java + XML View（没有用 Compose），不联网、没有账号、没有广告，数据只躺在自己手机的 SQLite 里。

<table>
<tr>
<td><img src="docs/android-pending-dialog.png" width="260" alt="未记录账单"></td>
<td><img src="docs/android-pending-alignment.png" width="260" alt="记账页"></td>
</tr>
</table>

## 功能

**记账页**

- 按天记账，五个分类：早饭 / 午饭 / 晚饭 / 其他食品消费 / 其他消费
- 顶部「今日消费」「今日收入」两个胶囊按钮切换；收入模式下面只剩当日备注与收入明细
- 收入只记金额 + 备注（不分类），每行右侧有修改、删除
- 未记录账单：先记下金额，之后再「计入」某一天，期间不计入任何统计
- 当日备注：每天一段随笔，改完自动保存
- 日期条可以左右滑，有记录的日期带小圆点

**统计页**

- 三个选项卡：支出 / 收入 / 收支并计
- 三个范围：今日 / 本周 / 本月
- 支出：分类与占比（点「查询」看当天明细）+ 花销与预算
- 收入：收入明细直接列出，不用再点查询 + 净收入目标
- 收支并计：分类与占比（末尾补一行收入占比）+ 两张卡，可在设置里分别关掉

**预算与目标**

- 花销额度按 今天 / 本周 / 本月 三档设，超过额度变红并显示超额金额与百分比
- 净收入目标 = 收入 − 花销；没到目标时黄色长条从左往右长，达到或超过目标整条变绿

**设置**

- 记账页 / 统计页 / 设置页各自的背景图，可调背景透明度与文本框透明度
- 另存数据（指定文件后每次改动自动写入）、导出、导入（覆盖 / 合并）、清空
- 「收支并计统计」两个开关：控制收支并计页显示花销与预算、净收入

## 技术栈

| | |
| --- | --- |
| 语言 | Java 17 |
| UI | 原生 View + Fragment + Material Components |
| 数据 | SQLite（手写 `Db` 封装，无 Room），单表 `expense` 用 `type` 区分支出/收入 |
| 最低版本 | Android 7.0（minSdk 24），targetSdk 36 |
| 依赖 | appcompat、material、constraintlayout、recyclerview、fragment（无第三方 SDK） |

## 构建

前置：JDK 17 或 21、Android SDK（platform 36、build-tools 36）。

```bash
# 1. 在根目录建 local.properties,写自己 SDK 的路径
#    sdk.dir=D\:\\Android\\Sdk        (Windows 记得转义)

# 2. 出调试包
./gradlew assembleDebug
# 产物: app/build/outputs/apk/debug/app-debug.apk
```

> 注意：AGP 只认 JDK 17/21。如果 PATH 里的 `java` 是更新的版本，要显式指定
> `JAVA_HOME` 再跑 gradlew，否则会报 "Unsupported class file major version"。
>
> 另外，如果克隆到的目录路径**带中文**（比如 `E:\Github资源库\白饭记账`），AGP 会直接拒绝构建并提示
> "Your project path contains non-ASCII characters"。本仓库的 `gradle.properties` 已经加了
> `android.overridePathCheck=true` 跳过这个检查（纯 Java 工程不含 NDK，跳过是安全的）；
> 要是还遇到怪问题，把工程挪到纯英文路径最稳妥。

## 安装包

`release/白饭记账-v2.3.0-debug.apk`（versionCode 29，debug 签名）。

- 直接侧载就能装，但它是 **debug 签名**：同一个包名、换一台电脑签出的包**不能覆盖安装**，需要先卸载（会清数据）。
- 数据都在 `/data/data/com.suqingyue.baifan/databases/baifan.db`，卸载即删除。想留数据就用「设置 → 导出」备份成 JSON。

## 版本记录

| 版本 | 变更 |
| --- | --- |
| 2.3.0 | 收支并计里「净支出」与「净收入」互相抵消（收入抵花销、花销抵收入）；「收入」页改为总收入统计，卡片改名「收入统计」；统计页预算卡标题区分为 支出统计 / 净支出 / 收入统计 / 净收入；设置页新增「更新内容」 |
| 2.2.0 | 收入行加修改/删除按钮（点金额不再有反应）；修正净收入长条——没到目标黄条从左长，达到目标整条变绿 |
| 2.1.0 | 新增「收支并计统计」两个开关；统计页的净收入卡改叫「净收入」；修复数据卡与净收入卡的透明度不跟随设置的问题 |
| 2.0.0 | 版本号规整 |
| 1.12.0 | 加入收入记账：支出/收入切换、收入明细、收支并计、净收入目标 |
| 1.11.0 | 基础记账：分类流水、当日备注、未记录账单、花销额度、背景图与透明度 |

## 目录

```
app/src/main/java/com/suqingyue/baifan/
├── MainActivity.java        三个页签的容器
├── RecordFragment.java      记账页(日期条 / 分类卡片 / 收入 / 未记录账单 / 备注)
├── StatsFragment.java       统计页(三选项卡 / 分类占比 / 收入明细 / 预算与净收入)
├── SettingsFragment.java    设置页(背景 / 数据 / 收支并计开关)
├── Db.java                  SQLite 封装 + JSON 备份导入导出
├── Budget.java / StatsPrefs.java   额度、目标、开关(SharedPreferences)
├── Dates.java / Expense.java / Category.java / Ui.java
├── ExpenseAdapter.java / PendingAdapter.java
└── ...

scripts/                     模拟器验证脚本(见 scripts/README.md)
docs/                        截图
release/                     打好的安装包
```

## 关于 scripts/

`scripts/` 里是开发时用来**在模拟器上真实验证 UI** 的脚本（核对 APK 里的字符串、对比按钮坐标、排查被 `GONE` 掉的弹性布局等）。不是 App 的一部分，但踩过的坑都写在 `scripts/README.md` 里了。

## 许可证

还没选。想开源成公共项目的话建议补一个（MIT / Apache-2.0 都合适），加之前这份代码默认保留所有权利。
