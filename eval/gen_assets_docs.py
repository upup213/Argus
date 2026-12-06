# 从 eval/world-model.json 渲染 A 类资产文档到 aiops-docs/
# 用法：python eval/gen_assets_docs.py
# 说明：只做模板填充，不调用模型；跨表数据全部来自同一份 world-model，保证一致。

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MODEL = ROOT / "eval" / "world-model.json"
OUT = ROOT / "aiops-docs"


def head(title, meta):
    return (
        f"# {title}\n\n"
        f"> 数据性质：{meta['dataNature']}\n"
        f"> 适用范围：评测与演示\n"
        f"> 版本：{meta['version']}　最后更新：{meta['updated']}\n\n"
    )


def render_services(m, meta):
    lines = [head("服务清单与版本", meta), "## 服务总表\n\n"]
    lines.append("| 服务名 | 版本 | 负责人 | 层级 | 技术栈 | 部署实例 |\n")
    lines.append("|---|---|---|---|---|---|\n")
    for s in m["services"]:
        lines.append(
            f"| {s['name']} | {s['version']} | {s['owner']} | {s['tier']} | "
            f"{s['stack']} | {', '.join(s['instances'])} |\n"
        )
    lines.append("\n## 服务说明\n\n")
    for s in m["services"]:
        deps = "、".join(s["dependsOn"]) if s["dependsOn"] else "无下游依赖"
        lines.append(
            f"- **{s['name']}**：归属于{s['owner']}，位于{s['tier']}，"
            f"使用 {s['stack']}，当前版本 {s['version']}，"
            f"部署在 {len(s['instances'])} 台实例上，下游依赖 {deps}。\n"
        )
    lines.append(
        "\n## 版本管理约定\n\n"
        "服务版本采用语义化版本号。发版需走变更流程，预发验证通过后再上生产。"
        "同一服务的多个实例在灰度期间允许存在版本差异，全量发布完成后必须对齐。\n"
    )
    return "".join(lines)


def render_instances(m, meta):
    lines = [head("服务器资产清单", meta), "## 实例总表\n\n"]
    lines.append("| 实例 IP | 主机名 | 环境 | 可用区 | CPU | 内存 | 磁盘 | 操作系统 | 运行服务 |\n")
    lines.append("|---|---|---|---|---|---|---|---|---|\n")
    for i in m["instances"]:
        lines.append(
            f"| {i['ip']} | {i['hostname']} | {i['env']} | {i['zone']} | {i['cpu']} | "
            f"{i['mem']} | {i['disk']} | {i['os']} | {', '.join(i['services'])} |\n"
        )
    lines.append("\n## 重点实例说明\n\n")
    for i in m["instances"]:
        if i["env"] == "prod":
            lines.append(
                f"- **{i['ip']}（{i['hostname']}）**：{i['note']}。"
                f"配置 {i['cpu']} / {i['mem']} / 磁盘 {i['disk']}，位于 {i['zone']}，"
                f"运行 {', '.join(i['services'])}。\n"
            )
    lines.append(
        "\n## 环境划分\n\n"
        "生产环境使用 10.2.0.0/16 网段，预发使用 10.3.0.0/16，测试使用 10.4.0.0/16。"
        "测试环境配置远低于生产，压测结果不能直接用于容量评估。\n"
    )
    return "".join(lines)


def render_deps(m, meta):
    lines = [head("服务依赖拓扑", meta), "## 调用关系总表\n\n"]
    lines.append("| 调用方 | 被调方 | 协议 | 超时 | 重试 | 降级策略 |\n")
    lines.append("|---|---|---|---|---|---|\n")
    for d in m["dependencies"]:
        lines.append(
            f"| {d['from']} | {d['to']} | {d['protocol']} | {d['timeoutMs']}ms | "
            f"{d['retry']} 次 | {d['fallback']} |\n"
        )
    lines.append("\n## 关键链路说明\n\n")
    lines.append(
        "- 网关层是唯一外部入口，所有请求先经过 **gateway-service** 鉴权后再转发；\n"
        "- 下单链路为 **gateway → order → payment / inventory**，其中支付超时不重试，"
        "直接写入重试队列，避免重复扣款；\n"
        "- 报表服务对订单服务设置 5 秒超时且不重试，超时后使用昨日快照；\n"
        "- 中间件（MySQL、Redis、MQ、ES）为共用依赖，任一故障都可能引发跨服务级联问题。\n"
    )
    return "".join(lines)


def render_alerts(m, meta):
    lines = [head("告警规则清单", meta), "## 告警规则总表\n\n"]
    lines.append("| 告警名 | 所属服务 | 指标 | 阈值 | 持续时长 | 级别 | 处置手册 |\n")
    lines.append("|---|---|---|---|---|---|---|\n")
    for a in m["alerts"]:
        lines.append(
            f"| {a['name']} | {a['service']} | {a['metric']} | {a['threshold']} | "
            f"{a['duration']} | {a['severity']} | {a['runbook']} |\n"
        )
    lines.append("\n## 处置约定\n\n")
    lines.append(
        "- 每条告警都有对应的处置手册（runbook），排查时先按手册执行，再按需扩展到其他文档；\n"
        "- P1 告警 5 分钟内未响应需升级值班主管，P2 告警 30 分钟内未恢复需升级；\n"
        "- 同一实例同类告警在冷却窗口内重复触发属正常现象，不重复派单。\n"
    )
    return "".join(lines)


def load_generated_codes():
    codes = []
    d = ROOT / "eval" / "codes"
    if d.exists():
        for f in sorted(d.glob("codes-*.json")):
            try:
                codes.extend(json.loads(f.read_text(encoding="utf-8")))
            except json.JSONDecodeError:
                print(f"跳过损坏文件：{f.name}")
    return codes


def render_errors(m, meta):
    merged, seen = [], set()
    for c in m["errorCodes"] + load_generated_codes():
        code = c.get("code")
        if not code or code in seen:
            continue
        seen.add(code)
        merged.append(c)

    lines = [head("业务错误码手册", meta)]
    lines.append(
        "本手册按服务模块维护，覆盖订单、支付、库存、搜索、网关、用户及跨服务通用错误。\n"
        "错误码统一采用「模块前缀_动作_原因」命名，HTTP 状态码仅作参考，"
        "网关侧会根据业务语义做统一映射。\n\n"
        "维护约定：新增错误码需同步更新告警规则与值班手册；"
        "已废弃的错误码不删除，标注「已废弃」并保留原义，避免历史日志无法解读。\n\n"
    )

    groups = {}
    for c in merged:
        groups.setdefault(c.get("service", "通用"), []).append(c)

    lines.append("## 错误码速查总表\n\n")
    page = 0
    for i in range(0, len(merged), 15):
        chunk = merged[i:i + 15]
        page += 1
        if page > 1:
            lines.append(f"\n### 速查总表（续 {page}）\n\n")
        else:
            lines.append("### 速查总表（1）\n\n")
        lines.append("| 错误码 | HTTP | 所属服务 | 含义 |\n|---|---|---|---|\n")
        for c in chunk:
            lines.append(f"| {c['code']} | {c.get('httpStatus', '-')} | {c.get('service', '-')} | {c['meaning']} |\n")
        lines.append("\n")

    for service, items in groups.items():
        lines.append(f"\n## {service} 错误码明细\n\n")
        for i in range(0, len(items), 4):
            part = items[i:i + 4]
            idx = i // 4 + 1
            lines.append(f"### {service} 明细（{idx}/{ (len(items) + 3) // 4 }）\n\n")
            lines.append("| 错误码 | HTTP | 含义 |\n|---|---|---|\n")
            for c in part:
                lines.append(f"| {c['code']} | {c.get('httpStatus', '-')} | {c['meaning']} |\n")
            lines.append("\n")
            for c in part:
                lines.append(
                    f"- **{c['code']}**（HTTP {c.get('httpStatus', '-')}）：{c['meaning']}。"
                    f"常见原因：{c.get('commonCause', '待补充')}。"
                    f"处理动作：{c.get('action', '待补充')}。\n\n"
                )
            lines.append("\n")
    return "".join(lines)


def main():
    model = json.loads(MODEL.read_text(encoding="utf-8"))
    meta = model["meta"]
    docs = {
        "assets-service-registry.md": render_services(model, meta),
        "assets-server-inventory.md": render_instances(model, meta),
        "assets-dependency-topology.md": render_deps(model, meta),
        "ops-alert-rules.md": render_alerts(model, meta),
        "ops-error-codes.md": render_errors(model, meta),
    }
    OUT.mkdir(parents=True, exist_ok=True)
    for name, content in docs.items():
        (OUT / name).write_text(content, encoding="utf-8")
        print(f"生成 {name}  {len(content)} 字符")


if __name__ == "__main__":
    main()
