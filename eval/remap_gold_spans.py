# 把 eval/gold-set.csv 里旧的 gold_refs（文件名#chunkIndex）重映射为 gold_spans（文件名@起-止）。
#
# 背景：gold_refs 依赖 chunkIndex，切分参数一改就失效。gold_spans 存的是答案片段在原文中的字符区间，
# 与切分无关，切分参数变化时不用重新标注。
#
# 做法：用 gold_snippet 在 gold_refs 指向的原文文件里定位，命中后把字符区间写入新增的 gold_spans 列。
#       snippet 是人工压缩过的（空白被合并），所以用「按空白拆 token + \s+ 连接」的宽松正则匹配。
#       多 ref 题目：snippet 通常只对应其中一个区域，能定位到哪个就写哪个；定位不到的 ref 记 MISSING。
#
# 用法：python eval/remap_gold_spans.py
# 输出：原地更新 eval/gold-set.csv（新增 gold_spans 列），并在控制台打印逐题结果。

import csv
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
GOLD = ROOT / "eval" / "gold-set.csv"
DOCS = ROOT / "aiops-docs"

# 文件名 -> 路径（语料扁平化命名，一般唯一）
name2path = {}
for p in DOCS.rglob("*"):
    if p.is_file() and p.suffix.lower() in (".md", ".txt"):
        name2path.setdefault(p.name, p)

_cache = {}


def read_doc(name):
    p = name2path.get(name)
    if p is None:
        return None
    # 必须按原始字节读取（newline="" 不做 \r\n -> \n 转换），否则 CRLF 文件的字符下标会和
    # Java 端（Files.readString 保留 \r\n）不一致，导致 gold span 与分片 span 坐标系错位。
    if name not in _cache:
        with open(p, encoding="utf-8", newline="") as f:
            _cache[name] = f.read()
    return _cache[name]


HEADING = re.compile(r"^(#{1,6})\s.*$", re.M)
# 展开后的答案区间上限；避免把整篇文档当作 gold，也避免区间过大导致覆盖判定失真
MAX_SPAN = 2500


def expand_to_section(text, start, end):
    """把 snippet 命中的小区间扩展到它所在的标题小节；过长时退回 snippet 附近窗口。"""
    headings = [(m.start(), len(m.group(1))) for m in HEADING.finditer(text)]
    line_start = text.rfind("\n", 0, start) + 1

    sec_start, sec_level = 0, 99
    for pos, level in headings:
        if pos <= line_start:
            sec_start, sec_level = pos, level
        else:
            break
    sec_end = len(text)
    for pos, level in headings:
        if pos >= end and level <= sec_level:
            sec_end = pos
            break

    if sec_end - sec_start <= MAX_SPAN:
        return sec_start, sec_end
    # 小节过大：取 snippet 附近的窗口
    return max(sec_start, start - 100), min(sec_end, end + 600)


def locate_snippet(text, snippet, expand=True):
    """在 text 中按“空白宽松”的方式定位 snippet，返回 (start, end) 或 None。"""
    tokens = snippet.split()
    if not tokens:
        return None
    pattern = r"\s+".join(re.escape(t) for t in tokens)
    m = re.search(pattern, text)
    if not m:
        return None
    if expand:
        return expand_to_section(text, m.start(), m.end())
    return m.start(), m.end()


def ref_files(gold_refs):
    files = []
    for part in gold_refs.split(";"):
        part = part.strip()
        if not part:
            continue
        name = part.split("#", 1)[0].strip()
        if name and name not in files:
            files.append(name)
    return files


def main():
    with open(GOLD, encoding="utf-8-sig", newline="") as f:
        reader = csv.DictReader(f)
        rows = list(reader)
        fields = list(reader.fieldnames)

    if "gold_spans" not in fields:
        # 插到 gold_refs 后面，便于阅读
        idx = fields.index("gold_refs") + 1 if "gold_refs" in fields else len(fields)
        fields.insert(idx, "gold_spans")

    ok = miss = skip = 0
    for row in rows:
        if "gold_spans" not in row:
            row["gold_spans"] = ""
        if row.get("should_refuse", "0").strip() == "1":
            row["gold_spans"] = ""
            skip += 1
            continue
        snippet = (row.get("gold_snippet") or "").strip()
        refs = ref_files(row.get("gold_refs", ""))
        if not snippet or not refs:
            row["gold_spans"] = ""
            miss += 1
            print(f"[MISS] {row.get('qid')}: 无 snippet 或 无 ref")
            continue

        spans = []
        for name in refs:
            text = read_doc(name)
            if not text:
                continue
            loc = locate_snippet(text, snippet)
            if loc:
                spans.append(f"{name}@{loc[0]}-{loc[1]}")

        if spans:
            row["gold_spans"] = ";".join(spans)
            ok += 1
            lengths = ",".join(str(int(s.split("@")[1].split("-")[1]) - int(s.split("@")[1].split("-")[0])) for s in spans)
            print(f"[ OK ] {row.get('qid')}: {row['gold_spans']}  (len={lengths})")
        else:
            row["gold_spans"] = ""
            miss += 1
            print(f"[MISS] {row.get('qid')}: snippet 在 {refs} 中未定位到")

    with open(GOLD, "w", encoding="utf-8-sig", newline="") as f:
        writer = csv.DictWriter(f, fieldnames=fields)
        writer.writeheader()
        for row in rows:
            writer.writerow(row)

    print(f"\n完成：回填 {ok} 条，未定位 {miss} 条，跳过(拒答) {skip} 条 -> {GOLD}")


if __name__ == "__main__":
    main()
