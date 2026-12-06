# 重建评测集 v3：在现有 35 条基础上，新增“多证据题”（一次要 2 个片段才能答全）与补充单证据题。
#
# 目标：dev 120 / holdout 30，总计 150；其中多证据题约 60 条，用来测“证据完整率@5”。
# 数据来源：eval/chunks-full.csv（与 Milvus biz 索引一致）+ aiops-docs 原文。
#
# 用法：python eval/gen_eval_set_v3.py
# 输出：eval/gold-set-v3.csv + eval/gen-eval-set-v3.log.jsonl（不覆盖旧文件）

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
BASE = EVAL_DIR / "gold-set.csv"      # 复用现有 35 条种子（含 5 条拒答）；v2 是 150 条，不能用
OUT = EVAL_DIR / "gold-set-v3.csv"
AUDIT = EVAL_DIR / "gen-eval-set-v3.log.jsonl"
DOCS = ROOT / "aiops-docs"

DEV_TOTAL, HOLD_TOTAL = 120, 30

# 新增配额（不含现有 35 条）：多证据 / 单证据
MULTI_NEED = {"k8s": 22, "redis": 18, "rocketmq": 4, "root": 16}
SINGLE_NEED = {"k8s": 22, "redis": 20, "rocketmq": 6, "root": 7}
BUFFER = 4

INCIDENT = {"disk_high_usage.md", "cpu_high_usage.md", "memory_high_usage.md",
            "service_unavailable.md", "slow_response.md"}
SKIP_TITLE = ("告警名称", "问题描述", "联系方式", "参考文档", "相关告警", "升级机制", "目录")
SKIP_PATH = ("kubernetes-api", "release-notes", "contribute", "internals", "diagram-guide", "style")

CAUSE_KEYS = ("原因", "特征", "现象", "问题", "诊断", "排查", "故障", "根因", "原理", "概念", "概述",
              "简介", "背景", "前置", "前提", "cause", "symptom", "problem", "issue", "overview",
              "concept", "prerequisite", "diagnos", "troubleshoot", "why")
ACTION_KEYS = ("处理", "解决", "修复", "命令", "操作", "配置", "步骤", "验证", "预防", "清理", "示例",
               "实践", "注意事项", "升级", "扩容", "调优", "修复", "fix", "solution", "resolve",
               "command", "configur", "step", "verify", "prevent", "clean", "example", "practice",
               "tuning", "scale", "upgrade", "restart", "how")

HEAD_RE = re.compile(r"^(#{1,6})\s+(.+)$", re.M)
# 多证据题的 gold 不能取整个小节（可能上千字，chunk 无法覆盖 30%），截成与分片同量级的答案窗
MULTI_GOLD_CAP = 800

SYSTEM = "你是资深 SRE / AIOps 知识库评测专家，负责把知识库片段反向改写成真实用户提问，用于检索评测。只输出 JSON。"

SINGLE_PROMPT = """【来源】{source}
【原文片段】
{body}

任务：基于该片段写 1 条真实用户会问的问题（用于检索评测）。
要求：
1. 口语化，像工单或群里提问；不要照抄片段标题或整句，不要出现“根据文档/片段”字样；
2. 问题必须能由该片段直接回答；
3. category 从这些里选一个：现象判断/处置动作/命令操作/配置参数/概念解释/错误码/流程规范；
4. key_points 写 2-4 条要点，用“｜”分隔，每条不超过 25 字，必须来自片段；
5. answerable：该片段是否足以回答问题，布尔；
6. notes 一句话说明考察点。
只输出 JSON：{{"query":"...","category":"...","key_points":"...","answerable":true,"notes":"..."}}"""

MULTI_PROMPT = """【片段A·{ta}】
{a}

【片段B·{tb}】
{b}

任务：写 1 条真实运维问题，必须**同时用到 A 和 B 才能完整回答**（例如 A 用来判断现象/原因，B 给出处置命令/配置/验证/预防）。
要求：
1. 口语化、像工单提问；不要照抄标题或整句，不要出现“根据文档/片段”字样；不要直接把两段术语堆在一起；
2. category 从：现象判断/处置动作/命令操作/配置参数/概念解释/错误码/流程规范 中选一个；
3. key_points 写 3-5 条要点，必须同时覆盖 A 与 B，用“｜”分隔，每条不超过 25 字；
4. answerable：仅凭 A+B 能否回答，布尔；
5. uses_both：是否确实需要两块（只靠其中一块答不全），布尔；
6. notes 一句话说明为什么需要两块。
只输出 JSON：{{"query":"...","category":"...","key_points":"...","answerable":true,"uses_both":true,"notes":"..."}}"""


def load_env():
    if not (ROOT / ".env").exists():
        return
    for line in (ROOT / ".env").read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line and not line.startswith("#") and "=" in line:
            k, v = line.split("=", 1)
            os.environ.setdefault(k.strip(), v.strip().strip('"').strip("'"))


def flat(s, n=90):
    return re.sub(r"\s+", " ", s or "").strip()[:n]


def bigrams(s):
    s = re.sub(r"\s+", "", s)
    return {s[i:i + 2] for i in range(len(s) - 1)}


def sim(a, b):
    A, B = bigrams(a), bigrams(b)
    if not A or not B:
        return 0.0
    return len(A & B) / len(A | B)


def bucket_of(path):
    parts = path.relative_to(DOCS).parts
    if parts[0] == "crawled" and len(parts) > 1:
        return parts[1]
    return "root"


def name_map():
    m = {}
    for p in DOCS.rglob("*"):
        if p.is_file() and p.suffix.lower() in (".md", ".txt"):
            m.setdefault(p.name, []).append(p)
    return m


def read_raw(p):
    with open(p, encoding="utf-8", newline="") as f:
        return f.read()


def parse_sections(text):
    ms = list(HEAD_RE.finditer(text))
    out = []
    for i, m in enumerate(ms):
        start = m.start()
        end = ms[i + 1].start() if i + 1 < len(ms) else len(text)
        body = text[start:end]
        if len(body.strip()) < 80:
            continue
        out.append({"title": m.group(2).strip(), "start": start, "end": end, "body": body})
    return out


def classify(title):
    t = title.lower()
    if any(k in t for k in ACTION_KEYS):
        return "action"
    if any(k in t for k in CAUSE_KEYS):
        return "cause"
    return "other"


def best_pair(sections):
    causes = [s for s in sections if classify(s["title"]) == "cause" and len(s["body"]) >= 150]
    actions = [s for s in sections if classify(s["title"]) == "action" and len(s["body"]) >= 150]
    best, score = None, -1
    for c in causes:
        for a in actions:
            if c["start"] == a["start"]:
                continue
            sc = min(len(c["body"]), 1200) + min(len(a["body"]), 1200)
            if sc > score:
                best, score = (c, a), sc
    return best


def load_chunks(name_map_):
    by_file = {}
    with open(CHUNKS, encoding="utf-8-sig", newline="") as f:
        for row in csv.DictReader(f):
            paths = name_map_.get(row["source"])
            if not paths or len(paths) != 1:
                continue
            row["_path"] = paths[0]
            by_file.setdefault(row["source"], []).append(row)
    return by_file


def chat(session, key, model, prompt):
    url = "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions"
    payload = {"model": model, "messages": [{"role": "system", "content": SYSTEM},
               {"role": "user", "content": prompt}],
               "response_format": {"type": "json_object"}, "temperature": 0.85}
    headers = {"Authorization": f"Bearer {key}", "Content-Type": "application/json"}
    last = None
    for attempt in range(1, 4):
        try:
            r = session.post(url, headers=headers, json=payload, timeout=120)
            r.raise_for_status()
            c = r.json()["choices"][0]["message"]["content"]
            if c.strip().startswith("```"):
                c = re.sub(r"^```[a-zA-Z]*\s*|\s*```$", "", c.strip())
            return json.loads(c)
        except Exception as e:
            last = e
            time.sleep(attempt)
    raise RuntimeError(str(last))


def ref_for_span(chunks_of_file, span):
    """把原文区间映射到重叠最大的分片 ref。"""
    s, e = span
    best, bo = None, 0
    for c in chunks_of_file:
        cs, ce = int(c["start"]), int(c["end"])
        ov = max(0, min(ce, e) - max(cs, s))
        if ov > bo:
            best, bo = c, ov
    return f"{best['source']}#{best['chunk_index']}" if best else ""


def main():
    load_env()
    key = os.environ.get("DASHSCOPE_API_KEY")
    if not key:
        sys.exit("缺少 DASHSCOPE_API_KEY")
    model = os.environ.get("GEN_MODEL", "qwen-plus")

    nm = name_map()
    chunks_by_file = load_chunks(nm)

    # 现有 35 条
    base_rows = []
    header = None
    with open(BASE, encoding="utf-8-sig", newline="") as f:
        rd = csv.DictReader(f)
        header = list(rd.fieldnames)
        base_rows = list(rd)
    base_dev = sum(1 for r in base_rows if r["split"].strip() == "dev")
    new_dev = DEV_TOTAL - base_dev
    print(f"现有 {len(base_rows)} 条（dev={base_dev}），新增需 dev={new_dev}, holdout={HOLD_TOTAL - (len(base_rows) - base_dev)}")

    # ---- 多证据候选：每个文件 1 对互补小节 ----
    multi_docs = {b: [] for b in MULTI_NEED}
    for name, paths in nm.items():
        if len(paths) != 1:
            continue
        p = paths[0]
        b = bucket_of(p)
        if b not in multi_docs:
            continue
        if any(x in p.as_posix() for x in SKIP_PATH):
            continue
        if name not in chunks_by_file:
            continue
        try:
            text = read_raw(p)
        except Exception:
            continue
        pair = best_pair(parse_sections(text))
        if pair:
            multi_docs[b].append({"source": name, "path": p, "pair": pair})

    random.seed(11)
    multi_jobs = []
    for b, need in MULTI_NEED.items():
        docs = multi_docs[b][:]
        random.shuffle(docs)
        picked = docs[:need + BUFFER]
        for d in picked:
            d["bucket"] = b
        multi_jobs.extend(picked)
        print(f"[multi/{b}] 候选 {len(docs)}，选 {len(picked)}（需求 {need}）")

    # ---- 单证据候选：每文件 1 个分片（排除已用于 multi 的文件） ----
    used_multi = {d["source"] for d in multi_jobs}
    single_cands = {b: [] for b in SINGLE_NEED}
    for name, rows in chunks_by_file.items():
        if name in used_multi:
            continue
        p = rows[0]["_path"]
        b = bucket_of(p)
        if b not in single_cands:
            continue
        if any(x in p.as_posix() for x in SKIP_PATH):
            continue
        best = None
        for row in rows:
            if (row.get("title") or "").startswith(SKIP_TITLE):
                continue
            L = int(row["len"])
            if 300 <= L <= 1600:
                if best is None or -abs(L - 800) > -abs(int(best["len"]) - 800):
                    best = row
        if best:
            single_cands[b].append(best)
    single_jobs = []
    for b, need in SINGLE_NEED.items():
        cs = single_cands[b][:]
        random.shuffle(cs)
        picked = cs[:need + BUFFER]
        for r in picked:
            r["bucket"] = b
        single_jobs.extend(picked)
        print(f"[single/{b}] 候选 {len(cs)}，选 {len(picked)}（需求 {need}）")

    # ---- 生成 ----
    session = requests.Session()
    multi_rows, single_rows = [], []

    def run_multi(d):
        c, a = d["pair"]
        data = chat(session, key, model, MULTI_PROMPT.format(
            ta=c["title"], a=c["body"][:1200], tb=a["title"], b=a["body"][:1200]))
        if not (data.get("answerable") and data.get("uses_both") and (data.get("query") or "").strip()):
            return None
        refs = [ref_for_span(chunks_by_file[d["source"]], (c["start"], c["end"])),
                ref_for_span(chunks_by_file[d["source"]], (a["start"], a["end"]))]
        return {
            "qid_hint": None, "bucket": d["bucket"], "kind": "multi", "source": d["source"],
            "query": data["query"].strip(), "category": data.get("category", "").strip(),
            "gold_refs": ";".join([r for r in refs if r]),
            "gold_spans": (f"{d['source']}@{c['start']}-{min(c['end'], c['start'] + MULTI_GOLD_CAP)};"
                           f"{d['source']}@{a['start']}-{min(a['end'], a['start'] + MULTI_GOLD_CAP)}"),
            "gold_snippet": flat(c["body"]),
            "key_points": (data.get("key_points") or "").strip(),
            "notes": f"[{d['bucket']}] {data.get('notes','').strip()}",
        }

    def run_single(r):
        data = chat(session, key, model, SINGLE_PROMPT.format(source=r["source"], body=r["content"][:1600]))
        if not (data.get("answerable") and (data.get("query") or "").strip()):
            return None
        return {
            "qid_hint": None, "bucket": r["bucket"], "kind": "single", "source": r["source"],
            "query": data["query"].strip(), "category": data.get("category", "").strip(),
            "gold_refs": f"{r['source']}#{r['chunk_index']}",
            "gold_spans": f"{r['source']}@{r['start']}-{r['end']}",
            "gold_snippet": flat(r["content"]),
            "key_points": (data.get("key_points") or "").strip(),
            "notes": f"[{r['bucket']}] {data.get('notes','').strip()}",
        }

    with ThreadPoolExecutor(max_workers=4) as pool:
        mf = [pool.submit(run_multi, d) for d in multi_jobs]
        sf = [pool.submit(run_single, r) for r in single_jobs]
        for i, f in enumerate(mf + sf, 1):
            try:
                out = f.result()
                if out:
                    (multi_rows if out["kind"] == "multi" else single_rows).append(out)
            except Exception as e:
                print("  失败:", e)
            if i % 25 == 0:
                print(f"  生成 {i}/{len(mf)+len(sf)}")
    print(f"多证据可用 {len(multi_rows)}，单证据可用 {len(single_rows)}")

    # ---- 去重（跨全部新增） ----
    def dedup(items):
        kept = []
        for it in items:
            if any(sim(it["query"], k["query"]) >= 0.8 for k in kept):
                continue
            kept.append(it)
        return kept

    random.seed(23)
    multi_pool = dedup(multi_rows)
    single_pool = dedup(single_rows)
    random.shuffle(single_pool)

    target_new = DEV_TOTAL + HOLD_TOTAL - len(base_rows)   # = 150 - 35 = 115
    multi_final = multi_pool[:sum(MULTI_NEED.values())]     # 上限 60
    need_single = max(0, target_new - len(multi_final))
    single_final = single_pool[:need_single]
    new = multi_final + single_final
    print(f"去重后：multi={len(multi_final)} single新增={len(single_final)} total={len(new)}（目标 {target_new}）")

    if len(new) < target_new:
        print(f"[警告] 新增不足 {target_new}，实际 {len(new)}，总数会偏少")

    # ---- 分配 split：新题随机，满足 dev 总数 ----
    random.shuffle(new)
    base_hold = len(base_rows) - base_dev
    new_hold = HOLD_TOTAL - base_hold
    new_dev_cnt = len(new) - new_hold
    rows = list(base_rows)
    qn = 35
    for idx, x in enumerate(new):
        qn += 1
        rows.append({
            "qid": f"Q{qn:03d}", "query": x["query"], "category": x["category"],
            "split": "dev" if idx < new_dev_cnt else "holdout",
            "gold_refs": x["gold_refs"], "gold_spans": x["gold_spans"],
            "gold_snippet": x["gold_snippet"], "gold_relevance": "3",
            "key_points": x["key_points"], "should_refuse": "0",
            "notes": f"{x['notes']} ·{x['kind']}",
        })

    with open(OUT, "w", encoding="utf-8-sig", newline="") as f:
        w = csv.DictWriter(f, fieldnames=header)
        w.writeheader()
        for r in rows:
            w.writerow({k: (r.get(k) or "") for k in header})
    with open(AUDIT, "w", encoding="utf-8") as f:
        for x in new:
            f.write(json.dumps(x, ensure_ascii=False) + "\n")

    dev = sum(1 for r in rows if r["split"].strip() == "dev")
    hold = sum(1 for r in rows if r["split"].strip() == "holdout")
    print(f"写入 {len(rows)} 条 -> {OUT}（dev={dev}, holdout={hold}，multi={len(multi_final)}, single新增={len(single_final)}）")


if __name__ == "__main__":
    main()
