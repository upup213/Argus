"""按逐块移除复判结果修订两套开发集标注（不覆盖原文件）。

输出：
  eval/gold-set-v3-v2.csv
  eval/gold-set-crossdoc-v2.csv
  eval/evidence_ablation/annotation_revision_summary.json
  eval/evidence_ablation/recomputed_metrics.json

原则：
  1. 保留原 query / gold_refs / gold_spans / key_points，只追加新列；
  2. 只有“全材料答对且有据”的题才据删块结果推导必要/可选证据，其余标记 not_audited；
  3. 单次采样 + 裁判可能误判，推导结果标记为 candidate，需人工复核；
  4. 已知裁判错误（X001）用人工结论覆盖，并记录依据。
"""
import csv
import json
import re
from collections import Counter, defaultdict
from pathlib import Path

OUTDIR = Path(__file__).resolve().parent.parent
ROOT = OUTDIR.parent

# 人工已核对并确认自动裁判有误的题：只覆盖对应条件
MANUAL_OVERRIDES = {
    "X001": {
        "drop assets-dependency-topology.md#1": False,  # 自动判通过，人工核对实为未答全
        "reason": "自动裁判把参考原文中的“写入重试队列”计入实际答案；人工核对确认该条件未答全。",
    }
}


def read_csv(path):
    with path.open(encoding="utf-8-sig", newline="") as f:
        rows = list(csv.DictReader(f))
        return list(rows[0].keys()), rows


def span_pieces(manifest_q):
    """span -> 覆盖它的真实 chunk ref 列表"""
    out = {}
    for s in manifest_q.get("spans", []):
        out[s["span"]] = [p["ref"] for p in s.get("pieces", [])]
    return out


def piece_verdict(audit, ref):
    """返回 loss / optional / unresolved"""
    cond = audit.get("drop " + ref)
    if not cond or cond.get("passed") is None:
        return "unresolved"
    return "optional" if cond["passed"] is True else "loss"


def derive(qid, dataset, manifest_q, audit):
    spans = span_pieces(manifest_q)
    ov = MANUAL_OVERRIDES.get(qid, {})
    full = audit.get("full") or {}
    full_passed = full.get("passed")
    basis = {"full_passed": full_passed, "spans": {}, "manual": ov.get("reason")}

    required, optional, unresolved = [], [], []
    for span, refs in spans.items():
        verdicts = []
        for ref in refs:
            key = "drop " + ref
            if qid in MANUAL_OVERRIDES and key in ov:
                v = "optional" if ov[key] is True else "loss"
            else:
                v = piece_verdict(audit, ref)
            verdicts.append((ref, v))
        basis["spans"][span] = verdicts
        if any(v == "loss" for _, v in verdicts):
            required.append(span)
        elif verdicts and all(v == "optional" for _, v in verdicts):
            optional.append(span)
        else:
            unresolved.append(span)

    if full_passed is not True:
        # 全材料都没能通过，无法据此判断必要性，全部按原标注视为必需
        return list(spans), [], list(spans), "not_audited", basis
    kept = required + unresolved
    if not kept:
        # 删掉全部证据仍通过：多为凭常识作答或裁判误差，保守保留原标注待人工复核
        basis["suspect"] = "所有证据删后仍通过，无法确认必要性"
        return list(spans), [], list(spans), "audited_suspect", basis
    if len(spans) - len(kept) >= 2:
        # 一次判定有 2 块以上可省，降幅过大，单次采样不足以据此改标注
        basis["suspect"] = f"候选仅需 {len(kept)} 块（原 {len(spans)} 块），降幅过大待复核"
        basis["candidate_required"] = kept
        return list(spans), [], list(spans), "audited_suspect", basis
    if unresolved:
        status = "audited_partial"
    else:
        status = "audited"
    # 待审的 span 暂按必需处理，避免误删证据
    return kept, optional, unresolved, status, basis


def build_points(row, dataset, spans):
    """必答要点与可接受证据。crossdoc 有逐点原文映射；v3 只能给出粗粒度映射。"""
    if dataset == "crossdoc":
        ev = json.loads(row.get("evidence_json") or "[]")
        span_list = [s for s in (row.get("gold_spans") or "").split(";") if s]
        points = []
        for i, e in enumerate(ev):
            span = span_list[i] if i < len(span_list) else ""
            points.append({"point": e.get("point", ""), "evidence": [span] if span else []})
        return points, "exact"
    kp = [p.strip() for p in (row.get("key_points") or "").split("｜") if p.strip()]
    span_list = [s for s in (row.get("gold_spans") or "").split(";") if s]
    points = [{"point": p, "evidence": span_list} for p in kp]
    return points, "coarse"


def cov(spans_gold, top):
    """返回 top 前 K 覆盖的 gold span 集合"""
    got = set()
    for sp in spans_gold:
        m = re.fullmatch(r"(.+)@(\d+)-(\d+)", sp)
        if not m:
            continue
        src, a, b = m.group(1), int(m.group(2)), int(m.group(3))
        need = 0.3 * (b - a)
        for c in top:
            if c["source"] != src:
                continue
            inter = min(b, int(c["end"])) - max(a, int(c["start"]))
            if inter >= need:
                got.add(sp)
                break
    return got


def main():
    chunks = {}
    with (OUTDIR / "chunks-full.csv").open(encoding="utf-8-sig", newline="") as f:
        for r in csv.DictReader(f):
            chunks[r["chunk_ref"]] = r
    manifest = json.loads((OUTDIR / "evidence_ablation/manifest.json").read_text(encoding="utf-8"))
    manifest_by_qid = {q["qid"]: q for q in manifest["questions"]}
    audit_by_qid = {}
    for p in (OUTDIR / "evidence_ablation/audit_results").glob("*.json"):
        try:
            audit_by_qid[p.stem] = json.loads(p.read_text(encoding="utf-8"))
        except Exception:
            pass

    summary = {}
    revised_rows = {}

    for name, dataset in (("gold-set-v3.csv", "v3"), ("gold-set-crossdoc-v1.csv", "crossdoc")):
        header, rows = read_csv(OUTDIR / name)
        new_header = header + [
            "required_points", "point_evidence", "required_spans", "optional_spans",
            "min_chunks_original", "min_chunks_audited", "review_status", "review_basis",
        ]
        out_rows = []
        stats = Counter()
        tier_change = Counter()
        for row in rows:
            qid = row["qid"]
            out = dict(row)
            spans = [s for s in (row.get("gold_spans") or "").split(";") if s]
            orig_min = row.get("min_chunks") or str(len(spans))
            mq = manifest_by_qid.get(qid)
            audit = audit_by_qid.get(qid)

            if row.get("should_refuse") == "1" or row.get("split") != "dev" or not spans or not mq or not audit:
                req, opt, unres, status, basis = spans, [], [], "not_audited", {"reason": "无复判数据或非可答 dev 题"}
                audited_min = orig_min
            else:
                req, opt, unres, status, basis = derive(qid, dataset, mq, audit)
                audited_min = str(len(req))

            points, precision = build_points(row, dataset, spans)
            out["required_points"] = json.dumps([p["point"] for p in points], ensure_ascii=False)
            out["point_evidence"] = json.dumps(
                {"precision": precision, "points": points}, ensure_ascii=False)
            out["required_spans"] = ";".join(req)
            out["optional_spans"] = ";".join(opt)
            out["min_chunks_original"] = orig_min
            out["min_chunks_audited"] = audited_min
            out["review_status"] = status
            out["review_basis"] = json.dumps(basis, ensure_ascii=False)
            out_rows.append(out)

            stats[status] += 1
            if status in ("audited", "audited_partial") and row.get("split") == "dev" and row.get("should_refuse") != "1":                tier_change[(orig_min, audited_min)] += 1

        target = OUTDIR / (
            "gold-set-crossdoc-v2.csv" if dataset == "crossdoc" else name.replace(".csv", "-v2.csv"))
        with target.open("w", encoding="utf-8-sig", newline="") as f:
            w = csv.DictWriter(f, fieldnames=new_header)
            w.writeheader()
            w.writerows(out_rows)
        summary[dataset] = {
            "file": str(target.relative_to(ROOT)),
            "review_status": dict(stats),
            "min_chunks_change": {f"{a}->{b}": n for (a, b), n in sorted(tier_change.items())},
        }
        revised_rows[dataset] = out_rows

    # ---- 离线复算：旧完整率 vs 仅必需证据完整率 ----
    arms = {
        "v3": (OUTDIR / "dev_paired_full.jsonl", ["baseline", "B", "C", "adaptive"]),
        "crossdoc": (OUTDIR / "crossdoc_paired_full.jsonl", ["baseline", "B", "C", "adaptive"]),
    }
    # 自适应实验只保存了 final8，单独并入
    adaptive = {"v3": [], "crossdoc": []}
    for p in (OUTDIR / "adaptive_eval_results").glob("*.json"):
        if p.stem in ("summary", "inputs"):
            continue
        try:
            rec = json.loads(p.read_text(encoding="utf-8"))
        except Exception:
            continue
        if "final8" not in rec or "qid" not in rec:
            continue
        ds = "v3" if rec["qid"].startswith("Q") else "crossdoc"
        adaptive[ds].append({"qid": rec["qid"], "arm": "adaptive", "top10": rec["final8"]})

    recompute = {}
    for dataset, (path, arm_names) in arms.items():
        rows_by_qid = {r["qid"]: r for r in revised_rows[dataset]}
        data = [json.loads(s) for s in path.read_text(encoding="utf-8").splitlines()]
        data += adaptive[dataset]
        recompute[dataset] = {}
        for arm in arm_names:
            recs = [r for r in data if r["arm"] == arm]
            res = {}
            for k in (5, 8):
                old_n = new_n = aud_n = aud_new_n = 0
                n = aud_n_total = 0
                for r in recs:
                    row = rows_by_qid.get(r["qid"])
                    if not row:
                        continue
                    top = [chunks[c] for c in r.get("top10", [])[:k] if c in chunks]
                    gold = [s for s in (row.get("gold_spans") or "").split(";") if s]
                    if not gold:
                        continue
                    n += 1
                    old_n += int(len(cov(gold, top)) == len(gold))
                    req = [s for s in (row.get("required_spans") or "").split(";") if s]
                    new_n += int(len(cov(req, top)) == len(req))
                    if row["review_status"] in ("audited", "audited_partial"):
                        aud_n_total += 1
                        aud_n += int(len(cov(gold, top)) == len(gold))
                        aud_new_n += int(len(cov(req, top)) == len(req))
                res[f"@{k}"] = {
                    "n": n,
                    "complete_original": round(old_n / n, 4) if n else None,
                    "complete_required": round(new_n / n, 4) if n else None,
                    "audited_n": aud_n_total,
                    "audited_original": round(aud_n / aud_n_total, 4) if aud_n_total else None,
                    "audited_required": round(aud_new_n / aud_n_total, 4) if aud_n_total else None,
                }
            recompute[dataset][arm] = res

    (OUTDIR / "evidence_ablation/annotation_revision_summary.json").write_text(
        json.dumps(summary, indent=2, ensure_ascii=False), encoding="utf-8")
    (OUTDIR / "evidence_ablation/recomputed_metrics.json").write_text(
        json.dumps(recompute, indent=2, ensure_ascii=False), encoding="utf-8")
    print(json.dumps(summary, indent=2, ensure_ascii=False))
    print(json.dumps(recompute, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    main()
