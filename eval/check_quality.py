# 评测集质量检查：query 口语度/线索完整性、gold_refs 可答性、gold_snippet 一致性、key_points 有据性、拒答题真伪
# 用法：python eval/check_quality.py [--limit N]
# 输出：eval/quality-report.md（逐题结论 + 问题汇总）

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
GOLD_CSV = EVAL_DIR / "gold-set.csv"
FULL_CSV = EVAL_DIR / "chunks-full.csv"
CHUNKS_MD = EVAL_DIR / "chunks.md"
REPORT = EVAL_DIR / "quality-report.md"

MAX_RETRY = 3
KEY_POINT_SEP = "｜"


def load_env():
    env = {}
    p = ROOT / ".env"
    if p.exists():
        for line in p.read_text(encoding="utf-8").splitlines():
            line = line.strip()
            if "=" in line and not line.startswith("#"):
                k, v = line.split("=", 1)
                env[k.strip()] = v.strip().strip('"').strip("'")
    env.update({k: v for k, v in os.environ.items() if k.endswith(("_API_KEY", "_API_BASE"))})
    return env


def parse_json(text):
    text = (text or "").strip()
    if text.startswith("```"):
        text = re.sub(r"^```[a-zA-Z]*\s*|\s*```$", "", text)
    try:
        return json.loads(text)
    except json.JSONDecodeError:
        s, e = text.find("{"), text.rfind("}")
        if s >= 0 and e > s:
            return json.loads(text[s:e + 1])
        raise


def chat(env, system, user):
    base = env.get("OPENAI_API_BASE", "https://api.openai.com/v1").rstrip("/")
    key = env.get("OPENAI_API_KEY")
    model = env.get("CHECK_MODEL", "gpt-6.2-sol")
    if not key:
        sys.exit("缺少 OPENAI_API_KEY")
    payload = {
        "model": model,
        "messages": [{"role": "system", "content": system},
                     {"role": "user", "content": user}],
        "response_format": {"type": "json_object"},
        "temperature": 0,
    }
    last = None
    for attempt in range(1, MAX_RETRY + 1):
        try:
            r = requests.post(base + "/chat/completions",
                              headers={"Authorization": "Bearer " + key},
                              json=payload, timeout=180)
            if r.status_code in (401, 402, 403, 404, 429):
                raise RuntimeError(f"HTTP {r.status_code}: {r.text[:200]}")
            r.raise_for_status()
            return parse_json(r.json()["choices"][0]["message"]["content"])
        except Exception as exc:
            last = exc
            time.sleep(attempt * 2)
    raise RuntimeError(str(last))


def norm(text):
    return re.sub(r"\s+", " ", (text or "")).strip()


def bigrams(text):
    t = re.sub(r"\s+", "", text or "")
    return {t[i:i + 2] for i in range(len(t) - 1)}


def match_snippet(snippet, content):
    """返回 exact / prefix / loose / mismatch"""
    s, c = norm(snippet), norm(content)
    if not s:
        return "empty"
    if s == c[:len(s)]:
        return "prefix"
    if s in c:
        return "loose"
    return "mismatch"


def load_chunks():
    chunks = {}
    with FULL_CSV.open(encoding="utf-8-sig", newline="") as f:
        for r in csv.DictReader(f):
            ref = r["chunk_ref"].strip()
            chunks[ref] = {
                "source": r["source"].strip(),
                "idx": int(r["chunk_index"]),
                "title": r["title"].strip(),
                "len": int(r["len"]),
                "content": r["content"],
            }
    return chunks


def load_chunks_md():
    row_re = re.compile(r"^\|\s*([A-Za-z0-9_.\-]+#\d+)\s*\|(.+?)\|\s*(\d+)\s*\|\s*(\d+)\s*\|(.*)\|\s*$")
    out = {}
    if CHUNKS_MD.exists():
        for line in CHUNKS_MD.read_text(encoding="utf-8").splitlines():
            m = row_re.match(line.strip())
            if m:
                out[m.group(1)] = {"title": m.group(2).strip(),
                                   "len": int(m.group(3)),
                                   "preview": m.group(5).strip()}
    return out


def check_local(row, chunks, chunks_md):
    """本地可判定的部分：引用存在性、分片长度、snippet 一致性、key_points 字面覆盖率"""
    issues = []
    refs = [r.strip() for r in (row["gold_refs"] or "").split(";") if r.strip()]
    if row.get("should_refuse") != "1":
        if not refs:
            issues.append(("高", "gold_refs 为空但该题应可答"))
        for ref in refs:
            if ref not in chunks:
                issues.append(("高", f"gold_refs 引用了不存在的分片 {ref}"))
        if refs and refs[0] in chunks:
            c = chunks[refs[0]]
            mode = match_snippet(row["gold_snippet"], c["content"])
            if mode == "mismatch":
                issues.append(("高", f"gold_snippet 与 {refs[0]} 原文对不上："
                                     f"标注「{norm(row['gold_snippet'])[:40]}」"))
            elif mode == "loose":
                issues.append(("中", f"gold_snippet 不是 {refs[0]} 的开头，只是文中片段"))
        for ref in refs:
            if ref in chunks_md:
                md = chunks_md[ref]
                c = chunks[ref]
                if md["len"] != c["len"] or md["len"] != len(c["content"]):
                    issues.append(("低", f"{ref} 长度与 chunks.md 不一致（md {md['len']} / "
                                         f"full {len(c['content'])}），分片清单可能过期"))
    return issues


def evidence_block(refs, chunks, limit=1400):
    parts = []
    for ref in refs:
        c = chunks.get(ref)
        if not c:
            continue
        body = c["content"]
        if len(body) > limit:
            body = body[:limit] + "\n…（截断）"
        parts.append(f"<分片 {ref} | 标题：{c['title']}>\n{body}\n</分片>")
    return "\n\n".join(parts)


SYSTEM = ("你是 RAG 检索评测集的质量审核员，熟悉 SRE/AIOps 运维知识库。"
          "严格按给定分片原文判断，不允许凭常识补答案。只输出 JSON。")


def audit_answerable(row, chunks):
    refs = [r.strip() for r in row["gold_refs"].split(";") if r.strip()]
    points = [p.strip() for p in row["key_points"].split(KEY_POINT_SEP) if p.strip()]
    user = f"""【类别】{row['category']}
【待审问题】{row['query']}
【黄金分片】（标准答案必须来自这些分片原文）
{evidence_block(refs, chunks)}
【标注的答案要点】
{chr(10).join(f'{i + 1}. {p}' for i, p in enumerate(points)) or '（无）'}

逐项审核，只输出 JSON：
{{
 "query_natural": {{"score": 1, "issues": ["像不像真实运维人员提的问题；是否有未解释的缩写黑话；是否直接抄了标题"]}},
 "query_clues": {{"ok": true, "missing": "回答该问题还缺哪些必要线索（现象/对象/报错/时间等），不缺则空"}},
 "refs_sufficient": {{"ok": true, "reason": "只用上面这些分片能否给出完整答案；不够时指出还缺哪类信息"}},
 "key_points": [{{"point": "原始要点", "supported": true, "evidence": "分片原文中的依据(<=40字)", "problem": "编造/与原文不符/过于笼统 时填写"}}]
}}
评分口径：
- query_natural：5=真实工单口语；4=正常但偏书面；3 及以下=考试腔、照抄章节名或线索堆砌；
- query_clues：只看是否缺少“区分该原因所需”的关键现象，不要求穷举参数；
- refs_sufficient：这些分片是否覆盖答案主干（关键原因、处置步骤、操作命令）。允许合理归纳与行业常识；
  只有当某个关键答案在给定分片里完全找不到时才判 false，并说明缺什么；
- key_points：原文有对应语句、或能由原文直接归纳（如原文列出某原因的特征，要点概括这些特征）即算 supported=true，
  evidence 填原文依据。只有出现原文没有的具体数值、命令、步骤、优先级或因果结论时才判编造。"""
    return chat(ENV, SYSTEM, user)


REFUSE_SYSTEM = ("你是 RAG 知识库的覆盖度审核员。判断给定问题能否被知识库内容回答。"
                 "只看提供的分片原文与标题清单，不要用外部知识脑补。只输出 JSON。")


def audit_refuse(row, chunks):
    q = row["query"]
    qb = bigrams(q)
    scored = []
    for ref, c in chunks.items():
        cb = bigrams(c["content"])
        score = len(qb & cb) / max(len(qb), 1)
        scored.append((score, ref))
    scored.sort(reverse=True)
    top_refs = [ref for score, ref in scored[:6] if score > 0] or [ref for _, ref in scored[:3]]

    known_titles = "\n".join(f"- {c['title']}（{ref}）" for ref, c in chunks.items())
    user = f"""【待审问题】{q}
【类别】{row['category']}
【全库分片标题清单】
{known_titles}
【字面最相关的候选分片原文】
{evidence_block(top_refs, chunks)}

判断：全库是否存在能实质性回答该问题的内容？
只输出 JSON：{{"answerable": false, "evidence_ref": "", "evidence_quote": "", "reason": ""}}
标准：只要任一候选分片、或标题清单里明显相关的分片，能给出实质答案，就必须判 answerable=true，
并给出 evidence_ref 与原文依据；只有确实无任何相关内容时才判 false。"""
    return chat(ENV, REFUSE_SYSTEM, user)


ENV = {}


def audit_row(row, chunks):
    if row.get("should_refuse") == "1":
        return row["qid"], {"refuse": audit_refuse(row, chunks)}
    return row["qid"], audit_answerable(row, chunks)


def main():
    global ENV
    ENV = load_env()
    chunks = load_chunks()
    chunks_md = load_chunks_md()
    rows = list(csv.DictReader(GOLD_CSV.open(encoding="utf-8-sig", newline="")))

    limit = None
    if "--limit" in sys.argv:
        limit = int(sys.argv[sys.argv.index("--limit") + 1])
        rows = rows[:limit]

    local = {r["qid"]: check_local(r, chunks, chunks_md) for r in rows}
    results = {}
    failed = []
    with ThreadPoolExecutor(max_workers=3) as pool:
        futs = {pool.submit(audit_row, r, chunks): r["qid"] for r in rows}
        for fut, qid in futs.items():
            try:
                _, res = fut.result()
                results[qid] = res
            except Exception as exc:
                failed.append(qid)
                print(f"[审核失败] {qid}: {exc}")

    # 汇总
    problems = []
    for r in rows:
        qid = r["qid"]
        issues = list(local[qid])
        res = results.get(qid) or {}
        if "refuse" in res:
            rr = res["refuse"]
            if rr.get("answerable"):
                issues.append(("高", f"伪拒答：{rr.get('evidence_ref', '')} 可回答，"
                                     f"依据「{(rr.get('evidence_quote') or '')[:40]}」"))
        else:
            qn = res.get("query_natural") or {}
            score = qn.get("score", 0)
            if isinstance(score, (int, float)) and score < 4:
                issues.append(("中", f"query 口语度 {score}/5：" + "；".join(qn.get("issues") or [])))
            elif qn.get("issues"):
                issues.append(("低", "query 小问题：" + "；".join(qn["issues"])))
            qc = res.get("query_clues") or {}
            if qc.get("ok") is False:
                issues.append(("中", f"query 线索不全：{qc.get('missing', '')}"))
            rs = res.get("refs_sufficient") or {}
            if rs.get("ok") is False:
                issues.append(("高", f"gold_refs 不足以答全：{rs.get('reason', '')}"))
            for kp in res.get("key_points") or []:
                if kp.get("supported") is False:
                    issues.append(("高", f"key_point 无原文依据：「{kp.get('point')}」"
                                         f"（{kp.get('problem') or '编造'}）"))
        if issues:
            problems.append((qid, r, issues, res))

    level_order = {"高": 0, "中": 1, "低": 2}
    lines = ["# 评测集质量检查报告", "",
             f"- 数据：`eval/gold-set.csv`（{len(rows)} 条），分片原文：`eval/chunks-full.csv`（{len(chunks)} 片）",
             f"- 审核模型：`{ENV.get('CHECK_MODEL', 'gpt-6.2-sol')}`",
             f"- 失败条目：{', '.join(failed) or '无'}", ""]
    counts = {"高": 0, "中": 0, "低": 0}
    row_counts = {"高": 0, "中": 0, "低": 0}
    for _, _, issues, _ in problems:
        levels = set()
        for lv, _ in issues:
            counts[lv] += 1
            levels.add(lv)
        for lv in levels:
            row_counts[lv] += 1
    lines += ["## 汇总", "",
              "| 级别 | 问题条数 | 涉及题数 |", "|---|---:|---:|",
              f"| 高（会污染评测指标） | {counts['高']} | {row_counts['高']} |",
              f"| 中（建议修改） | {counts['中']} | {row_counts['中']} |",
              f"| 低（了解即可） | {counts['低']} | {row_counts['低']} |", ""]
    refuse_rows = [r for r in rows if r.get("should_refuse") == "1"]
    lines += [f"拒答题共 {len(refuse_rows)} 条："
              + "、".join(r["qid"] for r in refuse_rows), ""]

    lines += ["## 逐题结论", ""]
    for r in rows:
        qid = r["qid"]
        issues = next((i for q, _, i, _ in problems if q == qid), [])
        verdict = "通过" if not issues else ("需修改" if any(lv == "高" for lv, _ in issues) else "可优化")
        lines.append(f"### {qid}（{r['category']}）{verdict}")
        lines.append(f"- 问题：{r['query']}")
        if r.get("should_refuse") == "1":
            rr = (results.get(qid) or {}).get("refuse") or {}
            lines.append(f"- 拒答校验：{'全库无答案' if rr and not rr.get('answerable') else '疑似有答案'}"
                         f"；{rr.get('reason', '')}")
        if issues:
            for lv, text in sorted(issues, key=lambda x: level_order[x[0]]):
                lines.append(f"- [{lv}] {text}")
        else:
            lines.append("- 无问题")
        lines.append("")

    REPORT.write_text("\n".join(lines), encoding="utf-8")
    print(f"高风险 {counts['高']} 条 / 中 {counts['中']} 条 / 低 {counts['低']} 条")
    print(f"报告：{REPORT}")


if __name__ == "__main__":
    main()
