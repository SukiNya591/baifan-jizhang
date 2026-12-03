# -*- coding: utf-8 -*-
"""验证"添加未记录账单"对话框：标签是"备注"、占位符是"备注点什么……"。

做法：滚动到未记录账单区块 → 点「添加」→ dump 对话框控件的文本与 hint。
"""
import re
import subprocess
import time
import xml.etree.ElementTree as ET

ADB = r"D:\Android\Sdk\platform-tools\adb.exe"
PKG = "com.suqingyue.baifan"


def sh(cmd: list, timeout: int = 120) -> bytes:
    return subprocess.run([ADB, *cmd], capture_output=True, timeout=timeout).stdout


def dump_ui() -> ET.Element:
    sh(["shell", "rm", "-f", "/data/local/tmp/ui.xml"])
    sh(["shell", "uiautomator", "dump", "/data/local/tmp/ui.xml"])
    time.sleep(0.4)
    raw = sh(["exec-out", "cat", "/data/local/tmp/ui.xml"])
    xml = raw.decode("utf-8", "replace")
    i = max(xml.find("<?xml"), xml.find("<hierarchy"))
    return ET.fromstring(xml[i:].replace("\ufeff", ""))


def rid(el: ET.Element) -> str:
    return el.get("resource-id", "").split("/")[-1]


def bounds(el: ET.Element) -> tuple:
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", el.get("bounds", ""))
    return tuple(int(x) for x in m.groups()) if m else (0, 0, 0, 0)


def tap(x: int, y: int) -> None:
    sh(["shell", "input", "tap", str(x), str(y)])
    time.sleep(1.2)


sh(["shell", "am", "force-stop", PKG])
time.sleep(1)
sh(["shell", "monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1"])
time.sleep(5)

print("=== 滚到未记录账单，点「添加」 ===")
target = None
for i in range(12):
    root = dump_ui()
    for el in root.iter():
        if rid(el) == "btn_pending_add":
            target = bounds(el)
            break
    if target:
        print(f"  第 {i + 1} 次滚动后找到「添加」按钮 {target}")
        break
    sh(["shell", "input", "swipe", "540", "1700", "540", "600", "250"])
    time.sleep(0.9)

if not target:
    raise SystemExit("❌ 没找到「添加」按钮")

tap((target[0] + target[2]) // 2, (target[1] + target[3]) // 2)
time.sleep(1.5)

root = dump_ui()
print("\n=== 对话框里的文本与提示 ===")
texts = []
for el in root.iter():
    t = el.get("text", "")
    hint = el.get("hint", "") or el.get("content-desc", "")
    cls = el.get("class", "").split(".")[-1]
    if t or hint:
        texts.append((cls, t, hint))
        print(f"  {cls:14} text={t!r:24} hint={hint!r}")

all_text = " | ".join(f"{t}{h}" for _, t, h in texts)
print("\n=== 判定 ===")
checks = [
    ("标签含「备注」", "备注" in all_text),
    ("标签不再含「说明」", "说明" not in all_text),
    ("占位符是「备注点什么……」", "备注点什么……" in all_text),
    ("旧占位符已消失", "这笔是什么" not in all_text),
]
ok = True
for label, good in checks:
    ok = ok and good
    print(f"  {'✅' if good else '❌'} {label}")

sh(["shell", "screencap", "-p", "/data/local/tmp/dlg.png"])
subprocess.run(
    [ADB, "pull", "/data/local/tmp/dlg.png",
     r"D:\ADailyFolder\workfile\DSH\android-app\screenshots\android-pending-dialog.png"],
    capture_output=True,
)
print("\n  📸 screenshots/android-pending-dialog.png")

# 关掉对话框
sh(["shell", "input", "keyevent", "4"])
raise SystemExit(0 if ok else 1)
