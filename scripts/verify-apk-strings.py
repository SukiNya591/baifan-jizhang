# -*- coding: utf-8 -*-
"""从编译出来的 APK 里确认字符串真的改了。

为什么不看中间文件：中间目录里可能还留着上一轮合并的旧值，
只有 APK 里的 resources.arsc 才是真正装到手机上的东西。

做法：优先用 aapt2（SDK 自带）解析 resources.arsc；没有就退回
在 APK 的二进制资源里搜 UTF-16 字符串。
"""
import glob
import os
import re
import subprocess
import zipfile

APK = r"D:\ADailyFolder\workfile\DSH\android-app\app\build\outputs\apk\debug\app-debug.apk"
SDK = r"D:\Android\Sdk"


def find_aapt2() -> str | None:
    hits = glob.glob(os.path.join(SDK, "build-tools", "*", "aapt2.exe"))
    hits.sort(reverse=True)
    return hits[0] if hits else None


print(f"APK: {APK}")
print(f"  大小 {os.path.getsize(APK) / 1024 / 1024:.1f}MB")

aapt2 = find_aapt2()
print(f"\naapt2: {aapt2 or '未找到'}")

found = {}
if aapt2:
    try:
        out = subprocess.run(
            [aapt2, "dump", "resources", APK],
            capture_output=True,
            timeout=180,
        ).stdout.decode("utf-8", "replace")
        print(f"  解析出 {len(out)} 字符的资源表")
        # 逐行扫描而不是写正则：aapt2 的输出是
        #     resource 0x7f100108 string/pending_note
        #         () "备注"
        # 值在**下一行**。注意必须**精确匹配整个名字** ——
        # `string/pending_note` 是 `string/pending_note_hint` 的前缀，
        # 用 in 判断会把两者的值串在一起（踩过）。
        lines = out.splitlines()
        for i, line in enumerate(lines):
            for name in ("pending_note", "pending_note_hint"):
                if not re.search(rf'string/{name}(\s|$)', line):
                    continue
                # 值可能在同一行（部分 aapt2 版本），否则在下一行
                val_m = re.search(r'"([^"]*)"', line)
                if not val_m and i + 1 < len(lines):
                    val_m = re.search(r'"([^"]*)"', lines[i + 1])
                if val_m:
                    found[name] = val_m.group(1)
    except Exception as e:  # noqa: BLE001
        print(f"  aapt2 失败：{e}")

if not found:
    # 退回：直接在 arsc 的二进制里找 UTF-16 字符串
    print("\n退回二进制搜索…")
    with zipfile.ZipFile(APK) as z:
        try:
            data = z.read("resources.arsc")
        except KeyError:
            data = b""
    print(f"  resources.arsc {len(data)} 字节")
    for name, expect in (("pending_note", "备注"), ("pending_note_hint", "备注点什么……")):
        name_b = name.encode("utf-16-le")
        idx = data.find(name_b)
        hit = False
        if idx >= 0:
            # 名字后面通常紧跟值
            window = data[idx : idx + 200]
            hit = expect.encode("utf-16-le") in window
        found[name] = expect if hit else None
        print(f"  在 arsc 中找到 {name}: {idx >= 0}，其邻近是否含 {expect!r}: {hit}")

print("\n=== 结果 ===")
ok = True
for name, expect in (("pending_note", "备注"), ("pending_note_hint", "备注点什么……")):
    got = found.get(name)
    good = got == expect
    ok = ok and good
    print(f"  {'✅' if good else '❌'} {name} = {got!r}（期望 {expect!r}）")

print("\n=== 旧值是否已消失 ===")
for old in ("说明", "这笔是什么(可不填)"):
    with zipfile.ZipFile(APK) as z:
        blob = z.read("resources.arsc")
    present = old.encode("utf-16-le") in blob
    print(f"  {'❌ 仍存在' if present else '✅ 已消失'}: {old!r}")

raise SystemExit(0 if ok else 1)
