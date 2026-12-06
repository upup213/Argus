# 基于 eval/chunks.md 分片清单 + aiops-docs 原文，用 DeepSeek 生成 30 条检索评测 query
# 用法：python eval/gen_queries.py
# 输出：覆盖写 eval/gold-set.csv（首次运行会备份为 eval/gold-set.csv.bak）

import csv
import json
import os
import re
import sys
import time
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import requests

ROOT = Path(__file__).resolve().parent.parent
EVAL_DIR = ROOT / "eval"
CHUNKS_MD = EVAL_DIR / "chunks.md"
GOLD_CSV = EVAL_DIR / "gold-set.csv"
DOCS_DIR = ROOT / "aiops-docs"

MAX_RETRY = 3

CATEGORY_OF = {
    "cpu_high_usage.md": "CPU",
    "disk_high_usage.md": "磁盘",
    "memory_high_usage.md": "内存",
    "service_unavailable.md": "服务不可用",
    "slow_response.md": "慢响应",
}

HEADER = ["qid", "query", "category", "split", "gold_refs", "gold_snippet",
          "gold_relevance", "key_points", "should_refuse", "notes"]

# 30 条评测集的槽位规划：existing=沿用已有 query，gen=按分片生成，refuse=无答案题
PLAN = [
    ("Q001", "磁盘", "keep", None),
    ("Q002", "磁盘", "annotate", None),
    ("Q003", "磁盘", "annotate", None),
    ("Q004", "CPU", "gen", None),
    ("Q005", "CPU", "gen", None),
    ("Q006", "内存", "gen", None),
    ("Q007", "内存", "gen", None),
    ("Q008", "服务不可用", "gen", None),
    ("Q009", "服务不可用", "gen", None),
    ("Q010", "慢响应", "gen", None),
    ("Q011", "磁盘", "gen", None),
    ("Q012", "磁盘", "gen", None),
    ("Q013", "磁盘", "refuse", None),
    ("Q014", "CPU", "gen", None),
    ("Q015", "CPU", "gen", None),
    ("Q016", "CPU", "gen", None),
    ("Q017", "CPU", "refuse", None),
    ("Q018", "内存", "gen", None),
    ("Q019", "内存", "gen", None),
    ("Q020", "内存", "gen", None),
    ("Q021", "内存", "refuse", None),
    ("Q022", "服务不可用", "gen", None),
    ("Q023", "服务不可用", "gen", None),
    ("Q024", "服务不可用", "gen", None),
    ("Q025", "服务不可用", "refuse", None),
    ("Q026", "慢响应", "gen", None),
    ("Q027", "慢响应", "gen", None),
    ("Q028", "慢响应", "gen", None),
    ("Q029", "慢响应", "gen", None),
    ("Q030", "慢响应", "refuse", None),
]

SOURCE_OF_CATEGORY = {v: k for k, v in CATEGORY_OF.items()}

# 拒答题手写：必须是语料确实没覆盖的主题，模型自动生成容易写成“文档里其实有答案”的伪拒答
REFUSE_ROWS = {
    "Q013": ("磁盘空间还有 40%，但 iostat 显示某块数据盘 util 长期 100%、await 超过 200ms，"
             "怎么判断是云盘 IOPS 被打满还是业务写入放大？",
             "文档只覆盖磁盘容量占用与清理，没有磁盘 IO 性能瓶颈的判断与调优。"),
    "Q017": ("Kubernetes 里某个 Java Pod 的 CPU 长期卡在 limits 被 CFS 限流，但节点整体 CPU 只有 40%，"
             "怎么用 cgroup 的 cpu.stat、cpu.max 判断是限流导致变慢，并调整 requests/limits？",
             "文档只覆盖主机层 CPU 高告警，没有容器 CFS 限流与 requests/limits 配置。"),
    "Q021": ("Java 进程堆内存正常，但系统可用内存持续下降、kswapd0 占 CPU 很高，"
             "怀疑是 Page Cache 或透明大页（THP），怎么判断并调整内核参数？",
             "文档只覆盖 JVM 堆内存过高，没有 Page Cache 与透明大页等内核层内存问题。"),
    "Q025": ("服务恢复后，怎么计算并上报本次故障的 SLO 错误预算消耗，要不要触发错误预算燃烧率告警？",
             "文档只覆盖排查、紧急处理、验证与复盘，没有 SLO 错误预算与燃烧率告警。"),
    "Q030": ("核心接口 P99 在固定时段从 120ms 涨到 800ms，CPU、内存、慢查询都正常，只有连接池等待队列在涨，"
             "怎么按 QPS 和平均 RT 反推线程池与连接池大小，并设计压测验证？",
             "文档只覆盖慢响应的通用排查与处置，没有线程池/连接池容量推导与压测方案。"),
}

ROW_RE = re.compile(
    r"^\|\s*([A-Za-z0-9_.\-]+)#(\d+)\s*\|(.+?)\|\s*(\d+)\s*\|\s*(\d+)\s*\|(.*)\|\s*$"
)

HEADING_RE = re.compile(r"^(#{1,6})\s+(.+)$", re.MULTILINE)
MAX_SIZE = 800
OVERLAP = 100


def load_keys():
    """.env 优先，其次环境变量。DeepSeek 余额不足时自动切 DashScope"""
    env_file = ROOT / ".env"
    keys = {}
    if env_file.exists():
        for line in env_file.read_text(encoding="utf-8").splitlines():
            line = line.strip()
            if "=" in line and not line.startswith("#"):
                k, v = line.split("=", 1)
                keys[k.strip()] = v.strip().strip('"').strip("'")
    for k, v in os.environ.items():
        if k.endswith("_API_KEY") and v:
            keys[k] = v
    if not keys.get("DEEPSEEK_API_KEY") and not keys.get("DASHSCOPE_API_KEY"):
        sys.exit("未找到 DEEPSEEK_API_KEY / DASHSCOPE_API_KEY（.env 或环境变量）")
    return keys


PROVIDERS = [
    ("deepseek", "https://api.deepseek.com/chat/completions",
     os.environ.get("DEEPSEEK_MODEL", "deepseek-chat"), "DEEPSEEK_API_KEY"),
    ("dashscope", "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions",
     os.environ.get("DASHSCOPE_MODEL", "qwen3-max"), "DASHSCOPE_API_KEY"),
]

SKIP_PROVIDER_STATUS = {401, 402, 403, 404, 429}


def parse_json(text):
    text = text.strip()
    if text.startswith("```"):
        text = re.sub(r"^```[a-zA-Z]*\s*|\s*```$", "", text)
    try:
        return json.loads(text)
    except json.JSONDecodeError:
        start, end = text.find("{"), text.rfind("}")
        if start >= 0 and end > start:
            return json.loads(text[start:end + 1])
        raise


def jtrim(s):
    """等价 Java String.trim()：只裁掉 <= 空格的字符"""
    i, j = 0, len(s)
    while i < j and s[i] <= " ":
        i += 1
    while j > i and s[j - 1] <= " ":
        j -= 1
    return s[i:j]


def split_sections(content):
    """复刻 DocumentChunkService.splitByHeadings"""
    sections, last_end, title = [], 0, None
    for m in HEADING_RE.finditer(content):
        if last_end < m.start():
            body = jtrim(content[last_end:m.start()])
            if body:
                sections.append((title, body, last_end))
        title = m.group(2).strip()
        last_end = m.start()
    if last_end < len(content):
        body = jtrim(content[last_end:])
        if body:
            sections.append((title, body, last_end))
    if not sections:
        sections.append((None, content, 0))
    return sections


def overlap_text(text):
    """复刻 DocumentChunkService.getOverlapText"""
    size = min(OVERLAP, len(text))
    if size <= 0:
        return ""
    tail = text[len(text) - size:]
    last_end = max(tail.rfind("。"), tail.rfind("？"), tail.rfind("！"))
    if last_end > size // 2:
        return jtrim(tail[last_end + 1:])
    return jtrim(tail)


def chunk_document(content):
    """复刻 DocumentChunkService.chunkDocument（maxSize=800，overlap=100）"""
    chunks, global_idx = [], 0
    for title, text, start in split_sections(content):
        if len(text) <= MAX_SIZE:
            chunks.append({"idx": global_idx, "title": title, "text": text,
                           "len": len(text), "start": start})
            global_idx += 1
            continue
        paras = [p for p in (jtrim(x) for x in re.split(r"\n\n+", text)) if p]
        cur, cur_start, cur_idx = "", start, global_idx
        for para in paras:
            if cur and len(cur) + len(para) > MAX_SIZE:
                body = jtrim(cur)
                chunks.append({"idx": cur_idx, "title": title, "text": body,
                               "len": len(body), "start": cur_start})
                cur_idx += 1
                overlap = overlap_text(body)
                cur_start = cur_start + len(body) - len(overlap)
                cur = overlap
            cur += para + "\n\n"
        if cur:
            body = jtrim(cur)
            chunks.append({"idx": cur_idx, "title": title, "text": body,
                           "len": len(body), "start": cur_start})
            cur_idx += 1
        global_idx = cur_idx
    return chunks


def parse_chunks():
    """按 DocumentChunkService 规则重建全部分片，并与 chunks.md 交叉校验"""
    docs = {}
    for path in sorted(DOCS_DIR.glob("*.md")):
        docs[path.name] = chunk_document(path.read_text(encoding="utf-8"))

    # 与 chunks.md 对照，只告警不阻断（chunks.md 可能未随原文更新）
    stale = {}
    if CHUNKS_MD.exists():
        recorded = {}
        for line in CHUNKS_MD.read_text(encoding="utf-8").splitlines():
            m = ROW_RE.match(line.strip())
            if m:
                recorded.setdefault(m.group(1), []).append(
                    (int(m.group(2)), int(m.group(4)), m.group(6).strip()))
        for source, rows in recorded.items():
            mine = docs.get(source, [])
            diff = 0
            for idx, length, preview in rows:
                c = next((x for x in mine if x["idx"] == idx), None)
                if c is None or c["len"] != length or flat_preview(c["text"]) != preview:
                    diff += 1
            if diff and source in docs:
                stale[source] = diff
    for source, diff in stale.items():
        print(f"[提示] {source} 与 chunks.md 有 {diff} 片不一致，"
              f"可能原文已改动，本脚本以当前原文重建的分片为准"
              f"（建议重跑 mvn -q -Dtest=ChunkDumpTest test 刷新清单）")
    return docs


def flat_preview(text, n=50):
    flat = re.sub(r"\s+", " ", text).strip().replace("|", "｜")
    return flat[:n] + "…" if len(flat) > n else flat


def title_priority(title):
    """出题优先级：原因类 > 处置类 > 命令/验证类 > 查询步骤类，避免全是“参数怎么填”"""
    if title.startswith(("步骤", "排查步骤")):
        return 3
    if title.startswith("原因"):
        return 0
    if any(k in title for k in ("紧急", "立即", "短期", "长期", "预防", "复盘")):
        return 1
    if any(k in title for k in ("命令", "清单", "监控指标", "验证", "查看", "生成",
                                "清理", "删除", "压缩", "查找", "检查", "配置")):
        return 2
    return 3


def pick_anchors(chunks, count):
    """挑选有实质内容、彼此不重叠的分片作为出题锚点"""
    skip = ("告警名称", "问题描述", "联系方式", "参考文档", "相关告警", "升级机制")
    pool = [c for c in chunks if c["len"] >= 120 and not c["title"].startswith(skip)]
    pool = [c for c in pool if "联系方式" not in c["title"]]

    picked = []
    # 按优先级分档：同档里先挑不相邻的，不够再补齐，最后才降档
    for tier in (0, 1, 2, 3):
        group = [c for c in pool if title_priority(c["title"]) == tier]
        group.sort(key=lambda c: -c["len"])
        for c in group:
            if c in picked:
                continue
            if all(abs(c["idx"] - p["idx"]) > 1 for p in picked):
                picked.append(c)
            if len(picked) == count:
                return picked
        for c in group:
            if c not in picked:
                picked.append(c)
            if len(picked) == count:
                return picked
    if len(picked) < count:
        sys.exit(f"锚点不足：需要 {count} 个，仅找到 {len(picked)} 个")
    return picked


def chunk_index_lines(chunks):
    return "\n".join(f"- {c['title']} (#{c['idx']})" for c in chunks)


def chat(keys, system, user):
    last_err = None
    for name, url, model, key_name in PROVIDERS:
        api_key = keys.get(key_name)
        if not api_key:
            continue
        payload = {
            "model": model,
            "messages": [
                {"role": "system", "content": system},
                {"role": "user", "content": user},
            ],
            "response_format": {"type": "json_object"},
            "temperature": 0.7,
        }
        headers = {"Authorization": f"Bearer {api_key}", "Content-Type": "application/json"}
        for attempt in range(1, MAX_RETRY + 1):
            try:
                resp = requests.post(url, headers=headers, json=payload, timeout=120)
                if resp.status_code in SKIP_PROVIDER_STATUS:
                    print(f"[跳过] {name} 返回 {resp.status_code}，尝试下一个通道")
                    last_err = f"{name} {resp.status_code}"
                    break
                resp.raise_for_status()
                return parse_json(resp.json()["choices"][0]["message"]["content"])
            except Exception as exc:  # 重试到上限后切下一个通道，不空转
                last_err = exc
                time.sleep(attempt)
    raise RuntimeError(f"所有通道均失败：{last_err}")


SYSTEM = (
    "你是资深 SRE / AIOps 知识库评测专家，负责把内部运维手册的分片反向改写成真实用户提问，"
    "用于检索系统评测。只输出 JSON，不要输出任何解释。"
)

GEN_PROMPT = """【文档】{source}（类别：{category}）

【目标分片】{source}#{idx} 标题：{title}
{body}

【本文档全部分片索引】
{index}

任务：基于目标分片写 1 条真实运维人员会问的问题。
要求：
1. 口语化，像工单或群里提问，不要照抄分片标题，不要出现“根据文档”“第几片”之类字样；
2. 问题必须能由目标分片回答，可以结合分片里的现象、阈值、命令来问；不要只问“参数怎么填”，
   尽量从现象判断、处置动作、命令操作、预防复发等不同角度出题；
3. 从上面的分片索引里选出回答该问题真正需要的分片 1-3 个，最主要的放第一个；
4. key_points 写成 2-4 条标准答案要点，用“｜”分隔，每条不超过 25 字；
5. notes 用一句话说明这条问题考察什么。

只输出 JSON：{{"query": "...", "refs": ["{source}#{idx}"], "key_points": "...", "notes": "..."}}"""

ANNOTATE_PROMPT = """【文档】{source}（类别：{category}）
【已有问题】{query}

【本文档全部分片索引】
{index}

任务：为这条已有问题标注检索评测用的黄金分片。
要求：
1. refs 给出真正回答该问题必需的分片 1-3 个，最主要的放第一个，必须来自上面的索引；
2. key_points 写成 2-4 条标准答案要点，用“｜”分隔，每条不超过 25 字；
3. notes 用一句话说明答案分布在哪个环节。

只输出 JSON：{{"refs": ["{source}#0"], "key_points": "...", "notes": "..."}}"""

def build_task(spec, docs, existing):
    qid, category, mode, _ = spec
    source = SOURCE_OF_CATEGORY[category]
    chunks = docs[source]
    row = existing.get(qid, {})
    if mode == "keep":
        return qid, category, mode, None, row
    if mode == "annotate":
        query = row.get("query", "").strip()
        user = ANNOTATE_PROMPT.format(source=source, category=category, query=query,
                                      index=chunk_index_lines(chunks))
        return qid, category, mode, user, row
    return qid, category, mode, None, row  # gen 由锚点分配器填充，refuse 用 REFUSE_ROWS


def run_one(keys, qid, category, mode, user, anchor, chunks):
    source = SOURCE_OF_CATEGORY[category]
    if mode == "refuse":
        query, notes = REFUSE_ROWS[qid]
        return {
            "qid": qid, "query": query, "category": category, "split": "dev",
            "gold_refs": "", "gold_snippet": "", "gold_relevance": "",
            "key_points": "", "should_refuse": "1", "notes": notes,
        }
    if mode == "gen":
        idx_lines = chunk_index_lines(chunks)
        user = GEN_PROMPT.format(source=source, category=category, idx=anchor["idx"],
                                 title=anchor["title"], body=anchor["text"], index=idx_lines)
    data = chat(keys, SYSTEM, user)

    # 标题型碎片分片（如“## 排查步骤”）不放进黄金引用；非主分片只保留原因/处置/命令类，
    # 避免把“查日志的步骤”当成“为什么 CPU 高”的答案
    usable = {c["idx"] for c in chunks if c["len"] >= 20}
    title_of = {c["idx"]: c["title"] for c in chunks}
    refs = data.get("refs") or []
    valid = []
    for ref in refs:
        m = re.match(r"^([A-Za-z0-9_.\-]+)#(\d+)$", str(ref).strip())
        if not m or m.group(1) != source:
            continue
        idx = int(m.group(2))
        if idx in usable and f"{source}#{idx}" not in valid:
            valid.append(f"{source}#{idx}")
    if not valid:
        raise RuntimeError("LLM 未给出有效黄金分片")
    if mode == "gen":
        primary = f"{source}#{anchor['idx']}"
    else:
        primary = valid[0]
    valid = ([primary] + [
        r for r in valid
        if r != primary and title_priority(title_of[int(r.split("#")[1])]) <= 2
    ])[:3]

    primary_idx = int(valid[0].split("#")[1])
    snippet_src = next(c["text"] for c in chunks if c["idx"] == primary_idx)
    snippet = re.sub(r"\s+", " ", snippet_src).strip()[:80]

    query = (data.get("query") or "").strip() if mode == "gen" else None
    return {
        "qid": qid, "query": query, "category": category, "split": "dev",
        "gold_refs": ";".join(valid), "gold_snippet": snippet, "gold_relevance": "3",
        "key_points": (data.get("key_points") or "").strip(),
        "should_refuse": "0",
        "notes": (data.get("notes") or "").strip(),
    }


def main():
    keys = load_keys()
    docs = parse_chunks()
    existing = {}
    with GOLD_CSV.open(encoding="utf-8-sig", newline="") as f:
        for r in csv.DictReader(f):
            existing[r["qid"]] = r

    # 给 gen 槽位分配锚点，同一文档内不重复
    need = {}
    for spec in PLAN:
        if spec[2] == "gen":
            need[spec[1]] = need.get(spec[1], 0) + 1
    anchors = {}
    for category, n in need.items():
        picks = pick_anchors(docs[SOURCE_OF_CATEGORY[category]], n)
        anchors[category] = picks

    cursor = {c: 0 for c in anchors}

    jobs = []
    for spec in PLAN:
        qid, category, mode, _ = spec
        _, _, _, user, row = build_task(spec, docs, existing)
        anchor = None
        if mode == "gen":
            anchor = anchors[category][cursor[category]]
            cursor[category] += 1
        jobs.append((qid, category, mode, user, anchor))

    results = {}
    failures = []
    chunks_of = {cat: docs[src] for cat, src in SOURCE_OF_CATEGORY.items()}

    with ThreadPoolExecutor(max_workers=4) as pool:
        futs = {}
        for qid, category, mode, user, anchor in jobs:
            row = existing.get(qid, {})
            if mode == "keep":
                results[qid] = row
                continue
            fut = pool.submit(run_one, keys, qid, category, mode, user,
                              anchor, chunks_of[category])
            futs[fut] = (qid, row)
        for fut, (qid, row) in futs.items():
            try:
                out = fut.result()
                if out.get("query") in (None, ""):
                    out["query"] = (row.get("query") or "").strip()
                results[qid] = out
            except Exception as exc:
                failures.append(qid)
                print(f"[失败] {qid}: {exc}")

    filled = sum(1 for s in PLAN if s[0] in results)
    if failures:
        print(f"完成 {filled}/{len(PLAN)} 条，失败：{', '.join(failures)}")
        print("存在失败条目，本次未覆盖 gold-set.csv，修复后重跑即可")
        return

    if GOLD_CSV.exists():
        (EVAL_DIR / "gold-set.csv.bak").write_bytes(GOLD_CSV.read_bytes())

    with GOLD_CSV.open("w", encoding="utf-8-sig", newline="") as f:
        w = csv.DictWriter(f, fieldnames=HEADER)
        w.writeheader()
        for spec in PLAN:
            w.writerow({k: results[spec[0]].get(k, "") or "" for k in HEADER})

    print(f"完成 {filled}/{len(PLAN)} 条")
    print(f"输出：{GOLD_CSV}")


if __name__ == "__main__":
    main()
