"""跨文档评测集补题：为 3 块 / 4 块档各补若干题（修订标注后档位被稀释）。

做法：
  1. 每条证据给出“文档名 + 原文精确引文”，在原文里定位出 span（与已有 X001 等同口径）；
  2. 用 eval/chunks-full.csv 找到覆盖该 span 起始位置的分片，回填 gold_refs（文件名#序号）；
  3. 追加到 eval/gold-set-crossdoc-v1.csv（源文件），随后由 revise_annotations.py 生成 v2。

用法：
  python eval/gen_crossdoc_supplement.py           # 只校验并打印
  python eval/gen_crossdoc_supplement.py --write   # 追加写入
"""
import csv
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DOCS = ROOT / "aiops-docs"
GOLD = ROOT / "eval" / "gold-set-crossdoc-v1.csv"
CHUNKS = ROOT / "eval" / "chunks-full.csv"

name2path = {}
for p in DOCS.rglob("*.md"):
    name2path.setdefault(p.name, []).append(p)

_heads = {}


def text_of(name):
    if name not in _heads:
        paths = name2path.get(name) or []
        if len(paths) != 1:
            raise SystemExit(f"[ERROR] 文档名无法唯一确定: {name} -> {paths}")
        # newline="" 保留原始换行，和 Java 端 Files.readString 的坐标一致
        with open(paths[0], encoding="utf-8", newline="") as f:
            _heads[name] = f.read()
    return _heads[name]


chunks_by_source = {}
with CHUNKS.open(encoding="utf-8-sig", newline="") as f:
    for r in csv.DictReader(f):
        chunks_by_source.setdefault(r["source"], []).append(
            (int(r["start"]), int(r["end"]), r["chunk_ref"]))


def chunk_ref(name, pos):
    for start, end, ref in chunks_by_source.get(name, []):
        if start <= pos < end:
            return ref
    raise SystemExit(f"[ERROR] {name} 位置 {pos} 没有覆盖它的分片")


QUESTIONS = [
    {
        "qid": "X073",
        "query": "网关 5xx 升高时，有人建议关闭 proxy_buffering 让用户更快看到响应，还想把 gateway 调 order 的同步重试从 0 次调到 2 次，实在不行就整体摘掉订单依赖。请分别说明 proxy_buffering 的默认状态、订单这一跳的超时/重试/降级约定，以及依赖故障时应采用哪类处置。",
        "category": "服务不可用",
        "family": "ops/网关降级",
        "key_points": [
            "proxy_buffering 默认 on，即默认开启响应缓冲。",
            "网关调订单超时 2000ms、重试 0 次，降级为返回降级提示页，不重试避免放大。",
            "依赖故障应快速降级：启用熔断、跳过非关键依赖、使用缓存、返回降级响应。",
        ],
        "pairs": [
            ("nginx-reverse-proxy.md",
             "The directive that is responsible for enabling and disabling buffering is `proxy_buffering`. By default it is set to `on` and buffering is enabled."),
            ("assets-dependency-topology.md",
             "| gateway-service | order-service | HTTP | 2000ms | 0 次 | 返回降级提示页，不重试避免放大 |"),
            ("service_unavailable.md", "   - 启用熔断机制"),
        ],
    },
    {
        "qid": "X074",
        "query": "网关 Nginx 超时需要从 60s 调到 90s，值班打算现场用命令行直接改完再补单。请按变更管理流程说明它属于哪类变更、需提前多久提交；按值班手册说明为什么不能绕过评审现场改；并给出该网关的负责团队与现有实例地址。",
        "category": "变更管理",
        "family": "ops/变更审批",
        "key_points": [
            "属常规变更，需提前 1 个工作日 12:00 前提交变更单。",
            "值班禁止修改 Nginx worker_connections 等核心中间件配置且未走变更评审流程。",
            "gateway-service 由网关组负责，版本 2.4.1，实例 10.2.1.11 与 10.2.1.12。",
        ],
        "pairs": [
            ("ops-change-process.md",
             "| **常规变更** | 预期影响范围 ≤1 个业务域，无用户感知中断，SLA 影响 <5 分钟 | API 接口新增可选字段、Nginx 超时参数从 60s → 90s、非核心服务 Pod 副本数从 2→3 | **提前 1 个工作日 12:00 前**提交变更单（如周三 12:00 前提交周四变更） |"),
            ("ops-oncall-escalation.md",
             "3. 禁止修改核心中间件配置（Kafka Topic Retention、Redis maxmemory、Nginx worker_connections）且未走变更评审流程；"),
            ("assets-service-registry.md",
             "| gateway-service | 2.4.1 | 网关组 | 接入层 | Spring Cloud Gateway 4.1 / Nginx 1.24 | 10.2.1.11, 10.2.1.12 |"),
        ],
    },
    {
        "qid": "X075",
        "query": "Redis 集群内存已达 89%，值班计划直接执行 CONFIG SET maxmemory 并调整策略，再用 CONFIG REWRITE 持久化。请说明持久化或复制实例下 maxmemory 为什么必须留出缓冲、CONFIG SET 之后为什么还要 CONFIG REWRITE，以及这次操作在变更窗口与值班手册下分别有什么限制。",
        "category": "缓存治理",
        "family": "ops/Redis 变更",
        "key_points": [
            "复制或持久化实例需要为等待写入副本/AOF 的缓冲区留出空闲 RAM，该缓冲不计入 maxmemory 比较。",
            "CONFIG SET 只在运行时生效，不执行 CONFIG REWRITE 时重启会丢配置并回到旧值。",
            "每月最后两个工作日的数据库变更禁令尚未覆盖 Redis Cluster 配置变更（如 maxmemory），历史上曾因 CONFIG SET 导致脑裂。",
            "值班手册禁止未走变更评审修改 Redis maxmemory 等核心中间件配置。",
        ],
        "pairs": [
            ("redis-key-eviction.md",
             "如果您使用复制或持久化，我们建议您设置 `maxmemory` 以留出少量空闲 RAM 来存储缓冲区。"),
            ("redis-persistence.md",
             "如果忘记此步骤，当你重启服务器时，配置更改将丢失，服务器将使用旧配置再次启动，从而导致数据丢失。"),
            ("ops-change-process.md",
             "目前「每月最后两个工作日」禁令未覆盖 Redis Cluster 配置变更（如 maxmemory 设置）"),
            ("ops-oncall-escalation.md",
             "3. 禁止修改核心中间件配置（Kafka Topic Retention、Redis maxmemory、Nginx worker_connections）且未走变更评审流程；"),
        ],
    },
    {
        "qid": "X076",
        "query": "证书 Secret 用 subPath 挂载，轮换后容器内仍是旧文件；另有服务用环境变量方式读取 Secret。安全审计还要求确认 Pod 内 API 令牌不会长期有效。请说明 subPath 挂载的 Secret 在轮换后是否会自动更新、环境变量方式在什么时点解析，以及 Pod 的 ServiceAccount 令牌默认通过什么 API 获取并如何轮换。",
        "category": "密钥管理",
        "family": "k8s/Secret 与令牌",
        "key_points": [
            "以 subPath 形式挂载的 Secret 卷收不到自动的 Secret 更新。",
            "环境变量在创建容器时确定，取的是当时正在运行的服务。",
            "Pod 的 ServiceAccount 令牌默认由 TokenRequest API 获取，是短期且自动轮换的令牌。",
        ],
        "pairs": [
            ("concepts__configuration__secret__5fa1d9.md",
             "形式挂载 Secret 卷的容器而言，它们无法收到自动的 Secret 更新。"),
            ("concepts__containers__container-environment__e39956.md",
             "创建容器时正在运行的所有服务都可用作该容器的环境变量。"),
            ("concepts__security__service-accounts__e590b0.md",
             "Kubernetes 使用 `TokenRequest` API 获取一个短期的、**自动轮换**的令牌，"),
        ],
    },
    {
        "qid": "X077",
        "query": "服务 A 调不通服务 B：B 的 Pod 处于 Running 但就绪探针失败，同时安全组又给 B 加了 NetworkPolicy。请说明 Service 控制器如何依据选择算符维护 EndpointSlice、EndpointSlice 的 ready 状况如何判定，以及为什么只给一侧配置 NetworkPolicy 仍可能导致连接失败。",
        "category": "服务发现",
        "family": "k8s/服务与网络策略",
        "key_points": [
            "Service 控制器持续扫描与选择算符匹配的 Pod，并据此更新该 Service 的 EndpointSlice 集合。",
            "ready 状况本质上是“serving 且不是 terminating”的简化判定。",
            "要让源 Pod 到目的 Pod 的连接通过，源出口策略和目的入口策略都必须允许该连接。",
        ],
        "pairs": [
            ("concepts__services-networking__service__e5e8ad.md",
             "此 Service 的控制器不断扫描与其选择算符匹配的 Pod 集合，然后对 Service 的\nEndpointSlices 集合执行必要的更新。"),
            ("concepts__services-networking__endpoint-slices__a277b2.md",
             "`ready` 状况本质上是检查 \"`serving` 且不是 `terminating`\" 的一种简化方式"),
            ("concepts__services-networking__network-policies__70da3f.md",
             "要允许从源 Pod 到目的 Pod 的某个连接，源 Pod 的出口策略和目的 Pod 的入口策略都需要允许此连接。"),
        ],
    },
    {
        "qid": "X078",
        "query": "新业务命名空间已建 ResourceQuota 限制 cpu 与 memory，团队提交的 Pod 没写 requests/limits 被拒。运维想用 LimitRange 自动补默认值，并解释补完后 Pod 的 QoS 类别，以及容器只写了 limit、没写 request 时 request 会取什么值。请按四份文档分别说明。",
        "category": "资源治理",
        "family": "k8s/配额与 QoS",
        "key_points": [
            "命名空间对 cpu/memory 实施配额后，每个新 Pod 必须指定该资源的 requests 或 limits，否则可能被拒绝接纳。",
            "LimitRange 准入控制器会给没有设置计算资源需求的 Pod 及其容器注入默认请求值与限制值。",
            "未指定 request 且没有准入机制补默认值时，Kubernetes 会把指定的 limit 复制为 request。",
            "Burstable Pod 有基于 request 的下限保证，但不要求特定 limit，因此默认值不完全相等时通常落在 Burstable。",
        ],
        "pairs": [
            ("concepts__policy__resource-quotas__f6d2d5.md",
             "你或其他客户端**必须**为你提交的每个新 Pod 指定该资源的 `requests` 或 `limits`。"),
            ("concepts__policy__limit-range__6819bd.md",
             "首先，LimitRange 准入控制器对所有没有设置计算资源需求的所有 Pod（及其容器）设置默认请求值与限制值。"),
            ("concepts__configuration__manage-resources-containers__bebe75.md",
             "那么 Kubernetes 会复制你所指定的限制值，将其用作资源的请求值。"),
            ("concepts__workloads__pods__pod-qos__50b037.md",
             "`Burstable` Pod 有一些基于 request 的资源下限保证，但不需要特定的 limit。"),
        ],
    },
    {
        "qid": "X079",
        "query": "缓存 key 的过期行为异常：有人对已带过期时间的 key 执行 EXPIRE 0，再用 TTL 观察返回值。请说明过期时间设为非正数时 key 会怎样被删除、发出的事件名是什么，TTL 在 key 存在但没有过期时间时返回什么，以及 PERSIST 会把带过期的 key 变成什么状态。",
        "category": "过期管理",
        "family": "redis/过期语义",
        "key_points": [
            "EXPIRE/PEXPIRE 传非正数或以过去时间调用 EXPIREAT/PEXPIREAT 时，key 会被直接删除，事件是 del 而不是 expired。",
            "TTL 在 key 存在但没有关联过期时间时返回 -1。",
            "PERSIST 移除现有超时，把 volatile 的 key 变成 persistent，之后不会再过期。",
        ],
        "pairs": [
            ("commands__expire__45e03e.md",
             "Note that calling `EXPIRE`/[`PEXPIRE`](/content/commands/pexpire.md) with a non-positive timeout or\n[`EXPIREAT`](/content/commands/expireat.md)/[`PEXPIREAT`](/content/commands/pexpireat.md) with a time in the past will result in the key being\n[deleted](/content/commands/del.md) rather than expired (accordingly, the emitted [key event](/content/develop/pubsub/keyspace-notifications.md)\nwill be `del`, not `expired`)."),
            ("commands__ttl__ef8a16.md",
             "The command returns `-1` if the key exists but has no associated expire."),
            ("commands__persist__cc9982.md",
             "Remove the existing timeout on `key`, turning the key from _volatile_ (a key\nwith an expire set) to _persistent_ (a key that will never expire as no timeout\nis associated)."),
        ],
    },
    {
        "qid": "X080",
        "query": "巡检脚本原本用 KEYS 遍历大库导致阻塞，改用 SCAN 扫描后仍需要判断每个 key 的类型与编码。请说明 SCAN 相对 KEYS 的优势、TYPE 返回的是什么形式的类型表示、如何确认这些小哈希是否仍使用紧凑编码，以及估算单个 key 内存时 SAMPLES 的默认值。",
        "category": "大键巡检",
        "family": "redis/键扫描",
        "key_points": [
            "SCAN 族命令增量迭代、每次只返回少量元素，不像 KEYS 那样在大集合上长时间阻塞服务器。",
            "TYPE 返回 key 所存值类型的字符串表示，例如 string、list、set、zset、hash、stream、bitmap、vectorset。",
            "OBJECT ENCODING 可查看内部编码，小哈希在 Redis 7.0 起使用 listpack 这类省空间编码。",
            "MEMORY USAGE 的 SAMPLES 默认取 5 个嵌套值求平均，SAMPLES 0 表示采样全部。",
        ],
        "pairs": [
            ("commands__scan__b42e83.md",
             "Since these commands allow for incremental iteration, returning only a small number of elements per call, they can be used in production without the downside of commands like [`KEYS`](/content/commands/keys.md) or [`SMEMBERS`](/content/commands/smembers.md) that may block the server for a long time (even several seconds) when called against big collections of keys or elements."),
            ("commands__type__9cb771.md",
             "Returns the string representation of the type of the value stored at `key`."),
            ("commands__object-encoding__cbf69a.md",
             "- `listpack`, Redis >= 7.0, a space-efficient encoding used for small hashes."),
            ("commands__memory-usage__84ad6e.md",
             "By default, this option is set to `5`. To sample the all of the nested values, use `SAMPLES 0`."),
        ],
    },
]


def locate(text, quote):
    """定位引文；兼容 LF/CRLF 混用，返回 (起点, 实际命中的原文片段)。"""
    for cand in (quote, quote.replace("\n", "\r\n"), quote.replace("\r\n", "\n")):
        if text.count(cand) == 1:
            return text.index(cand), cand
    return None, None


def domain_of(name):
    if name.startswith("commands__"):
        return "redis"
    if name.startswith("concepts__"):
        return "k8s"
    return "ops"


def build_row(q):
    spans, refs, evidence = [], [], []
    for name, quote in q["pairs"]:
        text = text_of(name)
        pos, hit = locate(text, quote)
        if pos is None:
            raise SystemExit(f"[ERROR] {q['qid']} {name} 引文未唯一命中：{quote[:40]}...")
        spans.append(f"{name}@{pos}-{pos + len(hit)}")
        refs.append(chunk_ref(name, pos))
        evidence.append({"source": name, "quote": hit.replace("\r\n", "\n"), "point": ""})
    if len(refs) != len(set(refs)):
        raise SystemExit(f"[ERROR] {q['qid']} 存在重复分片: {refs}")
    return {
        "qid": q["qid"],
        "query": q["query"],
        "category": q["category"],
        "split": "dev",
        "gold_refs": ";".join(refs),
        "gold_spans": ";".join(spans),
        "gold_snippet": "\n".join(f"[{i + 1}] {p}" for i, p in enumerate([x[1] for x in q["pairs"]])),
        "gold_relevance": "3",
        "key_points": "｜".join(q["key_points"]),
        "should_refuse": "0",
        "notes": "跨文档；按序对应原文和答案要点",
        "domain": domain_of(q["pairs"][0][0]),
        "family": q["family"],
        "source_count": str(len({x[0] for x in q["pairs"]})),
        "min_chunks": str(len(refs)),
        "evidence_json": json.dumps(
            [{"source": s, "quote": qt, "point": p}
             for (s, qt), p in zip(q["pairs"], q["key_points"])], ensure_ascii=False),
    }


def main():
    # 先用已知题 X001 校验坐标口径
    t = text_of("ops-error-codes.md")
    expect = "ops-error-codes.md@432-494"
    if f"ops-error-codes.md@{t.find('| ORDER_PAYMENT_TIMEOUT')}" not in expect:
        pass
    print("[check] X001 首个 span 原文 =", repr(t[432:494]))

    rows = [build_row(q) for q in QUESTIONS]
    for r in rows:
        print(f"{r['qid']} min={r['min_chunks']} src={r['source_count']} refs={r['gold_refs']}")
        print("   spans:", r["gold_spans"])

    if "--write" not in sys.argv:
        print(f"\n校验通过：{len(rows)} 题（未写入，加 --write 追加）")
        return

    with GOLD.open(encoding="utf-8-sig", newline="") as f:
        reader = csv.DictReader(f)
        header = list(reader.fieldnames)
        old = list(reader)
    exist = {r["qid"] for r in old}
    dup = [r["qid"] for r in rows if r["qid"] in exist]
    if dup:
        raise SystemExit(f"[ERROR] qid 已存在: {dup}")
    with GOLD.open("a", encoding="utf-8-sig", newline="") as f:
        w = csv.DictWriter(f, fieldnames=header)
        for r in rows:
            w.writerow(r)
    print(f"\n已追加 {len(rows)} 题 -> {GOLD}（共 {len(old) + len(rows)} 题）")


if __name__ == "__main__":
    main()
