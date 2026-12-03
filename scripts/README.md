# 验证脚本

这些脚本用来**在模拟器上真实验证**改动，而不是只看代码对不对。
记账 App 的界面问题（按钮错位、文案不对）光读代码很容易漏，
所以这里保留了一套可重复运行的检查工具。

前置条件：模拟器已启动（`adb devices` 能看到设备）。

| 脚本 | 用途 |
| --- | --- |
| `verify-apk-strings.py` | 从**编译出来的 APK** 里核对字符串资源。只看源码不算数——中间目录可能残留上一轮合并的旧值，只有 APK 里的 resources.arsc 才是真正装到手机上的东西 |
| `verify-pending-alignment.py` | 验证"未记录账单：备注为空时按钮不再跑到左边"。会插两条测试数据（一条带备注、一条不带），对比两行按钮的 x 坐标是否一致，跑完自动清理 |
| `verify-pending-dialog.py` | 验证"添加未记录账单"对话框的标签是**备注**、占位符是**备注点什么……** |
| `audit-gone-layout.py` | 排查同类隐患：找出布局里所有 `layout_weight="1"` 的弹性占位控件，逐个确认有没有被 `setVisibility(GONE)` 掉 |

## 踩过的坑（这几个脚本里都处理了，改脚本前先看一眼）

**1. `adb shell` 会把参数拼成命令行丢给设备的 sh**

```bash
# ✗ 括号被 sh 当成语法
adb shell run-as <pkg> sqlite3 databases/baifan.db "SELECT COUNT(*) FROM pending_bill;"
#   → /system/bin/sh: syntax error: unexpected '('

# ✗ 套一层引号后，SQL 自己的单引号又被吃掉
adb shell run-as <pkg> sqlite3 databases/baifan.db "'...VALUES(11.1,'A',1);'"
#   → no such column: A

# ✅ 走标准输入，完全绕开 shell 解析
adb shell "printf '%s' 'SELECT COUNT(*) FROM pending_bill;' | run-as <pkg> sqlite3 databases/baifan.db"
```

**2. `adb shell cat` 拿到的内容可能是空的**

Windows 下会经历 CRLF 和代码页转换，中文和换行都可能被破坏。
读文件用 `adb exec-out cat`（不做转换）。

**3. `/sdcard/` 在 scoped storage 下对 shell 不可见**

`uiautomator dump /sdcard/ui.xml` 会嘴上说"dumped to ..."，
但 `cat` 却是 `No such file or directory`。改用 `/data/local/tmp/`。

**4. `uiautomator` 的 dump 里看不到 `INVISIBLE` 的控件**

这其实是**好事**：修复后备注为空的那个 TextView 被设成 `INVISIBLE`，
它不再出现在 hierarchy 里，但它占的弹性空间仍然保留，
所以后面按钮的坐标不变 —— 这正是我们要验证的现象。
反过来，如果它被 `GONE` 掉，按钮坐标就会变。

**5. 未记录账单在页面最底部**

固定次数的 `input swipe` 滚不到。用"滚到找到目标控件为止"的循环。
