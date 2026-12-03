# -*- coding: utf-8 -*-
"""排查同类隐患：
  · StatsFragment 里剩下两处 GONE 是不是弹性位置
  · item_budget_row / item_stat_detail / item_category / dialog_convert_pending
    里的 weight=1 控件有没有被 GONE 掉的风险
"""
import io
import re

JAVA = r"D:\ADailyFolder\workfile\DSH\android-app\app\src\main\java\com\suqingyue\baifan\StatsFragment.java"
LAYOUTS = r"D:\ADailyFolder\workfile\DSH\android-app\app\src\main\res\layout"

s = io.open(JAVA, encoding="utf-8").read()
lines = s.split("\n")
for n in (356, 428):
    print(f"--- StatsFragment 第 {n} 行附近 ---")
    for i in range(max(0, n - 9), min(len(lines), n + 4)):
        print(f"  {i + 1}: {lines[i].rstrip()}")
    print()

print("=== 布局里的 weight=1 控件（潜在同类问题）===")
for name in [
    "item_budget_row.xml",
    "item_stat_detail.xml",
    "item_category.xml",
    "dialog_convert_pending.xml",
    "fragment_record.xml",
    "fragment_stats.xml",
    "item_expense.xml",
    "item_pending_bill.xml",
]:
    path = LAYOUTS + "\\" + name
    try:
        xml = io.open(path, encoding="utf-8").read()
    except OSError:
        print(f"  {name}: 读不到")
        continue
    # 逐个控件块找 weight=1
    hits = []
    for m in re.finditer(r"<(\w+)([^>]*?)/?>", xml):
        attrs = m.group(2)
        if 'android:layout_weight="1"' not in attrs:
            continue
        idm = re.search(r'android:id="@\+id/(\w+)"', attrs)
        hits.append(idm.group(1) if idm else "(无 id)")
    print(f"  {name}: {', '.join(hits) if hits else '（无）'}")
