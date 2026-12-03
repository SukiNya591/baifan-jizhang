# -*- coding: utf-8 -*-
"""在模拟器上验证"未记录账单：备注为空时按钮不再跑到左边"。

为什么要插两条数据对比：
  只插一条看不出问题 —— 必须**同一屏上**同时存在"有备注"和"无备注"两行，
  比较「计入」按钮的 x 坐标。修复前无备注那行会明显靠左。

踩过的坑（都写在代码里了）：
  · `adb shell ... sqlite3 "SQL(带括号)"` → 设备的 sh 把括号当语法报错
  · 套一层引号后 SQL 里的 'A' 又被吃掉 → 报 no such column: A
    ✅ 最终做法：printf | run-as sqlite3（走标准输入）
  · 未记录账单在页面最底部，固定次数的 swipe 滚不到 → 改成"滚到找到为止"
"""
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET

ADB = r"D:\Android\Sdk\platform-tools\adb.exe"
PKG = "com.suqingyue.baifan"
DB = "databases/baifan.db"
ROOT = r"D:\ADailyFolder\workfile\DSH\android-app"

NOTE_WITH = "带备注的测试"
NOTE_NONE = ""


def sh(cmd: list, timeout: int = 120) -> bytes:
    return subprocess.run([ADB, *cmd], capture_output=True, timeout=timeout).stdout


def sql(statement: str, timeout: int = 120) -> str:
    """走标准输入执行 SQL —— 见文件头的说明，这是唯一稳定的写法。"""
    escaped = statement.replace("'", "'\"'\"'")
    out = sh(["shell", f"printf '%s' '{escaped}' | run-as {PKG} sqlite3 {DB}"], timeout=timeout)
    return out.decode("utf-8", "replace").strip()


def dump_ui() -> ET.Element:
    sh(["shell", "rm", "-f", "/data/local/tmp/ui.xml"])
    sh(["shell", "uiautomator", "dump", "/data/local/tmp/ui.xml"])
    time.sleep(0.4)
    raw = sh(["exec-out", "cat", "/data/local/tmp/ui.xml"])
    xml = raw.decode("utf-8", "replace")
    i = max(xml.find("<?xml"), xml.find("<hierarchy"))
    return ET.fromstring(xml[i:].replace("\ufeff", ""))


def bounds(el: ET.Element) -> tuple:
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", el.get("bounds", ""))
    return tuple(int(x) for x in m.groups()) if m else (0, 0, 0, 0)


def rid(el: ET.Element) -> str:
    return el.get("resource-id", "").split("/")[-1]


def launch() -> None:
    sh(["shell", "am", "force-stop", PKG])
    time.sleep(1)
    sh(["shell", "monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1"])
    time.sleep(5)


def scroll_until(target_rid: str, max_tries: int = 12) -> ET.Element | None:
    """往下滚，直到界面上出现目标控件（未记录账单在页面最底部）"""
    for i in range(max_tries):
        root = dump_ui()
        if any(rid(el) == target_rid for el in root.iter()):
            print(f"  第 {i + 1} 次滚动后找到 {target_rid}")
            return root
        # 从下往上滑 = 内容往下走
        sh(["shell", "input", "swipe", "540", "1700", "540", "600", "250"])
        time.sleep(0.9)
    return None


print("=== 1) 插入两条测试数据（一条带备注、一条不带）===")
sql(f"DELETE FROM pending_bill WHERE note='{NOTE_WITH}' OR note=''")
sql(f"INSERT INTO pending_bill(amount,note,created_at) VALUES(11.10,'{NOTE_WITH}',{int(time.time() * 1000)})")
sql(f"INSERT INTO pending_bill(amount,note,created_at) VALUES(22.20,'{NOTE_NONE}',{int(time.time() * 1000) + 1})")
rows = sql("SELECT id||'|'||amount||'|'||note FROM pending_bill ORDER BY id")
print("  pending_bill：")
for line in rows.split("\n"):
    if line.strip():
        print(f"    {line}")

print("\n=== 2) 重启 App，滚到未记录账单区块 ===")
launch()
root = scroll_until("btn_pending_convert")
if root is None:
    print("  ❌ 没滚到未记录账单区块")
    sql(f"DELETE FROM pending_bill WHERE note='{NOTE_WITH}' OR note=''")
    raise SystemExit(1)

rows_data = {}
for el in root.iter():
    r = rid(el)
    if r in ("txt_pending_amount", "txt_pending_note", "btn_pending_convert", "btn_pending_delete"):
        rows_data.setdefault(r, []).append((bounds(el), el.get("text", "")))

print("\n=== 3) 控件位置 ===")
for r in ("txt_pending_amount", "txt_pending_note", "btn_pending_convert", "btn_pending_delete"):
    for b, t in rows_data.get(r, []):
        print(f"  {r:20} x={b[0]:>5} y={b[1]:>5}  text={t!r}")
    if r == "txt_pending_note" and not rows_data.get(r):
        print(f"  {r:20} （dump 里不存在 —— 备注为空的那行被 INVISIBLE 隐藏，符合预期）")

cx = [b[0] for b, _ in rows_data.get("btn_pending_convert", [])]
dx = [b[0] for b, _ in rows_data.get("btn_pending_delete", [])]
print(f"\n=== 4) 横向对比（{len(cx)} 行）===")
print(f"  「计入」x: {cx}")
print(f"  「删除」x: {dx}")
if len(cx) >= 2:
    same = len(set(cx)) == 1 and len(set(dx)) == 1
    if same:
        print("\n  ✅ 备注为空 / 不为空时按钮位置完全一致 —— 原 bug 已修复")
    else:
        print(f"\n  ❌ 位置不一致（差 {max(cx) - min(cx)}px）—— 还有 GONE 之类的问题")
else:
    print(f"\n  ⚠ 只拿到 {len(cx)} 行，无法对比")

sh(["shell", "screencap", "-p", "/data/local/tmp/pending.png"])
local = os.path.join(ROOT, "screenshots", "android-pending-alignment.png")
os.makedirs(os.path.dirname(local), exist_ok=True)
sh(["pull", "/data/local/tmp/pending.png", local])
print("\n  📸 screenshots/android-pending-alignment.png")

print("\n=== 5) 清理测试数据 ===")
sql(f"DELETE FROM pending_bill WHERE note='{NOTE_WITH}' OR note=''")
print("  剩余条数：", sql("SELECT COUNT(*) FROM pending_bill") or "0")
