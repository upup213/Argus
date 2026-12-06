# 基于“已入库索引”扩充检索评测集：现有 35 条 + 新增，目标 dev 120 / holdout 30。
#
# 数据来源：eval/chunks-full.csv（由 ChunkDumpTest 按真实切分导出，start/end 已按原文对齐），
#           其内容与 Milvus 中 biz 集合一致。
# 做法（文档优先）：按语料簇分层，每个文件挑 1 个“有实质内容”的分片作为锚点，
#           让模型把锚点反向改写成真实用户提问，gold 用该分片的原文 span（source@start-end）。
#
# 用法：python eval/gen_eval_set.py
# 输出：eval/gold-set-v2.csv（不覆盖 gold-set.csv）+ eval/gen-eval-set.log.jsonl（逐条审计）

import csv
import json
import os
import random
import re
import sys
import time
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import requests

ROOT = Path(__file__).resolve().parent.parent
EVAL_DIR = ROOT / "eval"
CHUNKS = EVAL_DIR / "chunks-full.csv"
GOLD = EVAL_DIR / "gold-set.csv"
OUT = EVAL_DIR / "gold-set-v2.csv"
AUDIT = EVAL_DIR / "gen-eval-set.log.jsonl"
DOCS = ROOT / "aiops-docs"

# 新增配额（不含现有 35 条）：dev + holdout
QUOTA = {
    "k8s":      {"dev": 41, "holdout": 8},
    "redis":    {"dev": 38, "holdout": 9},
    "rocketmq": {"dev": 8,  "holdout": 1},
    "root":     {"dev": 8,  "holdout": 2},
}

INCIDENT = {"disk_high_usage.md", "cpu_high_usage.md", "memory_high_usage.md",
            "service_unavailable.md", "slow_response.md"}

SKIP_TITLE = ("告警名称", "问题描述", "联系方式", "参考文档", "相关告警", "升级机制", "目录")
# 排除与“运维知识库检索”无关的文档：API 字段表、版本变更日志、文档贡献指南、Redis C 源码内部实现
SKIP_PATH = ("kubernetes-api", "release-notes", "contribute", "internals", "diagram-guide", "style")

HEADER = None  # 从现有 gold-set.csv 读取，保持一致

SYSTEM = ("你是资深 SRE / AIOps 知识库评测专家，负责把知识库片段反向改写成真实用户提问，"
          "用于检索系统评测。只输出 JSON，不要任何解释。")

PROMPT = """【来源】{source}
【原文片段】
{body}

任务：基于该片段写 1 条真实用户会问的问题（用于检索评测）。
要求：
1. 口语化，像工单或群里提问；不要照抄片段标题或整句，不要出现“根据文档/片段/第几段”字样；
2. 问题必须能由该片段直接回答；从现象判断、处置动作、命令操作、配置参数、概念解释等角度发问；
3. category 从这些里选一个：现象判断/处置动作/命令操作/配置参数/概念解释/错误码/流程规范；
4. key_points 写 2-4 条标准答案要点，用“｜”分隔，每条不超过 25 字，必须来自片段；
5. answerable：该片段是否足以回答问题，布尔；
6. notes 一句话说明考察点。

只输出 JSON：{{"query":"...","category":"...","key_points":"...","answerable":true,"notes":"..."}}"""


def load_env():
    if not (ROOT / ".env").exists():
        return
    for line in (ROOT / ".env").read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        k, v = line.split("=", 1)
        os.environ.setdefault(k.strip(), v.strip().strip('"').strip("'"))


def bucket_of(path):
    parts = path.relative_to(DOCS).parts
    if parts[0] == "crawled" and len(parts) > 1:
        return parts[1]  # k8s / redis / rocketmq
    return "root"


def is_incident(path):
    return path.parent == DOCS and path.name in INCIDENT


def build_name_map():
    m = {}
    for p in DOCS.rglob("*"):
        if p.is_file() and p.suffix.lower() in (".md", ".txt"):
            m.setdefault(p.name, []).append(p)
    return m


def flat(text, n=90):
    s = re.sub(r"\s+", " ", text).strip()
    return s[:n]


def _bigrams(s):
    s = re.sub(r"\s+", "", s)
    return {s[i:i + 2] for i in range(len(s) - 1)}


def _sim(a, b):
    A, B = _bigrams(a), _bigrams(b)
    if not A or not B:
        return 0.0
    return len(A & B) / len(A | B)


def dedup(items, threshold=0.8):
    """按题目字符二元组 Jaccard 去重，保留先出现的。"""
    kept = []
    for it in items:
        q = it["_data"].get("query", "")
        if any(_sim(q, k["_data"].get("query", "")) >= threshold for k in kept):
            continue
        kept.append(it)
    return kept


def pick_anchors(name_map, bucket, need):
    """每个文件挑 1 个有实质内容的分片作为锚点，按文件多样性抽样。"""
    by_file = {}
    with open(CHUNKS, encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            name = row["source"]
            paths = name_map.get(name)
            if not paths or len(paths) != 1:
                continue  # 跳过缺失或同名歧义
            path = paths[0]
            if bucket_of(path) != bucket or is_incident(path):
                continue
            if any(x in path.as_posix() for x in SKIP_PATH):
                continue
            title = row.get("title") or ""
            if title.startswith(SKIP_TITLE):
                continue
            length = int(row["len"])
            if not (300 <= length <= 1600):
                continue
            # 每文件保留“最像答案段落”的候选：长度接近 800 的优先
            score = -abs(length - 800)
            cur = by_file.get(name)
            if cur is None or score > cur["_score"]:
                row["_score"] = score
                by_file[name] = row

    candidates = list(by_file.values())
    random.seed(42)
    random.shuffle(candidates)
    # 若不足，放宽长度再补
    if len(candidates) < need:
        with open(CHUNKS, encoding="utf-8-sig", newline="") as f:
            for row in csv.DictReader(f):
                name = row["source"]
                paths = name_map.get(name)
                if not paths or len(paths) != 1:
                    continue
                path = paths[0]
                if bucket_of(path) != bucket or is_incident(path):
                    continue
                if any(x in path.as_posix() for x in SKIP_PATH):
                    continue
                if name in {c["source"] for c in candidates}:
                    continue
                length = int(row["len"])
                if 120 <= length <= 3500:
                    candidates.append(row)
    if len(candidates) < need:
        sys.exit(f"[{bucket}] 锚点不足：需要 {need}，只有 {len(candidates)}")
    return candidates[:need]


def chat(session, api_key, model, prompt):
    payload = {
        "model": model,
        "messages": [{"role": "system", "content": SYSTEM},
                     {"role": "user", "content": prompt}],
        "response_format": {"type": "json_object"},
        "temperature": 0.8,
    }
    headers = {"Authorization": f"Bearer {api_key}", "Content-Type": "application/json"}
    url = "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions"
    last = None
    for attempt in range(1, 4):
        try:
            r = session.post(url, headers=headers, json=payload, timeout=120)
            if r.status_code in (401, 402, 403, 404, 429):
                raise RuntimeError(f"HTTP {r.status_code}: {r.text[:120]}")
            r.raise_for_status()
            content = r.json()["choices"][0]["message"]["content"]
            if content.strip().startswith("```"):
                content = re.sub(r"^```[a-zA-Z]*\s*|\s*```$", "", content.strip())
            return json.loads(content)
        except Exception as e:
            last = e
            time.sleep(attempt)
    raise RuntimeError(str(last))


def gen_one(session, api_key, model, bucket, anchor):
    data = chat(session, api_key, model,
                PROMPT.format(source=anchor["source"], body=anchor["content"][:1600]))
    return {
        "bucket": bucket,
        "source": anchor["source"],
        "chunk_index": anchor["chunk_index"],
        "start": anchor["start"],
        "end": anchor["end"],
        "content": anchor["content"],
        "_data": data,
    }


def main():
    load_env()
    api_key = os.environ.get("DASHSCOPE_API_KEY")
    if not api_key:
        sys.exit("缺少 DASHSCOPE_API_KEY")
    model = os.environ.get("GEN_MODEL", "qwen-plus")

    name_map = build_name_map()

    existing = []
    global HEADER
    with open(GOLD, encoding="utf-8-sig", newline="") as f:
        reader = csv.DictReader(f)
        HEADER = list(reader.fieldnames)
        for r in reader:
            existing.append(r)
    print(f"现有 {len(existing)} 条，表头 {HEADER}")

    # 选锚点（带缓冲，去重/不可答后仍能凑够配额）
    BUFFER = 5
    anchors = []
    for bucket, q in QUOTA.items():
        need = q["dev"] + q["holdout"] + BUFFER
        picks = pick_anchors(name_map, bucket, need)
        for a in picks:
            a["bucket"] = bucket
        anchors.extend(picks)
        print(f"[{bucket}] 选 {len(picks)} 个锚点（需求 {need}）")

    # 生成
    session = requests.Session()
    results = []
    failures = []
    with ThreadPoolExecutor(max_workers=4) as pool:
        futs = {pool.submit(gen_one, session, api_key, model, a["bucket"], a): a for a in anchors}
        for i, (fut, a) in enumerate(futs.items(), 1):
            try:
                results.append(fut.result())
            except Exception as e:
                failures.append((a["source"], str(e)))
            if i % 20 == 0:
                print(f"  已生成 {i}/{len(anchors)}")

    print(f"生成完成 {len(results)}/{len(anchors)}，失败 {len(failures)}")
    if failures:
        for x in failures[:10]:
            print("  失败：", x)

    # 过滤 answerable + 去重
    usable = [r for r in results if r["_data"].get("answerable") is True
              and (r["_data"].get("query") or "").strip()]
    usable = dedup(usable)
    print(f"可用（answerable=true 且去重后）{len(usable)}/{len(results)}")
    if len(usable) < sum(q["dev"] + q["holdout"] for q in QUOTA.values()):
        print("[警告] 可用数量少于目标，按实际数量写入（缺口可重跑补）")

    # 分配 split：按 bucket 顺序，前 dev 个 dev，其余 holdout
    random.seed(7)
    random.shuffle(usable)
    by_bucket = {b: [] for b in QUOTA}
    for r in usable:
        by_bucket[r["bucket"]].append(r)

    new_rows = []
    qid = 35
    for bucket, q in QUOTA.items():
        items = by_bucket[bucket]
        for i, r in enumerate(items):
            if i >= q["dev"] + q["holdout"]:
                break
            split = "dev" if i < q["dev"] else "holdout"
            d = r["_data"]
            qid += 1
            new_rows.append({
                "qid": f"Q{qid:03d}",
                "query": d["query"].strip(),
                "category": d.get("category", "").strip() or bucket,
                "split": split,
                "gold_refs": f"{r['source']}#{r['chunk_index']}",
                "gold_spans": f"{r['source']}@{r['start']}-{r['end']}",
                "gold_snippet": flat(r["content"]),
                "gold_relevance": "3",
                "key_points": (d.get("key_points") or "").strip(),
                "should_refuse": "0",
                "notes": f"[{bucket}] " + (d.get("notes") or "").strip(),
            })

    rows = existing + new_rows
    with open(OUT, "w", encoding="utf-8-sig", newline="") as f:
        w = csv.DictWriter(f, fieldnames=HEADER)
        w.writeheader()
        for r in rows:
            w.writerow({k: (r.get(k) or "") for k in HEADER})

    with open(AUDIT, "w", encoding="utf-8") as f:
        for r in new_rows:
            f.write(json.dumps(r, ensure_ascii=False) + "\n")

    dev = sum(1 for r in rows if r["split"].strip() == "dev")
    hold = sum(1 for r in rows if r["split"].strip() == "holdout")
    print(f"写入 {len(rows)} 条 -> {OUT}（dev={dev}, holdout={hold}）")


if __name__ == "__main__":
    main()
