# 用 LLM 生成语料（错误码、复盘、流程、手册节选）
# 用法：
#   python eval/llm_gen.py smoke                 连通性测试
#   python eval/llm_gen.py codes 订单            生成一批错误码
# 说明：只从环境变量读 key；每次生成记录到 eval/gen-log.jsonl

import json
import os
import sys
import time
from pathlib import Path
from urllib import request, error

ROOT = Path(__file__).resolve().parent.parent
LOG = ROOT / "eval" / "gen-log.jsonl"


def load_env():
    env_file = ROOT / ".env"
    if not env_file.exists():
        return
    for line in env_file.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        k, v = line.split("=", 1)
        k, v = k.strip(), v.strip()
        # 兼容 .env 笔误：OPENAI_API_BASE 被写了两次，第二行实际是 key
        if k == "OPENAI_API_BASE" and v.startswith("sk-"):
            os.environ.setdefault("OPENAI_API_KEY", v)
            continue
        os.environ.setdefault(k, v)


def chat(prompt, system=None, model=None, temperature=0.8, max_tokens=4000, retries=3):
    provider = os.environ.get("GEN_PROVIDER", "dashscope")
    if provider == "deepseek":
        url = "https://api.deepseek.com/v1/chat/completions"
        auth = os.environ.get("DEEPSEEK_API_KEY", "")
        model = model or os.environ.get("GEN_MODEL", "deepseek-chat")
    else:
        url = "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions"
        auth = os.environ.get("DASHSCOPE_API_KEY", "")
        model = model or os.environ.get("GEN_MODEL", "qwen-plus")

    print(f"  -> {provider} model={model} key={auth[:6]}...{auth[-4:]}", file=sys.stderr)

    messages = []
    if system:
        messages.append({"role": "system", "content": system})
    messages.append({"role": "user", "content": prompt})

    body = json.dumps({
        "model": model,
        "messages": messages,
        "temperature": temperature,
        "max_tokens": max_tokens,
    }).encode("utf-8")

    last = None
    for attempt in range(retries):
        try:
            req = request.Request(url, data=body, method="POST", headers={
                "Content-Type": "application/json",
                "Authorization": f"Bearer {auth}",
            })
            with request.urlopen(req, timeout=180) as resp:
                data = json.loads(resp.read().decode("utf-8"))
            text = data["choices"][0]["message"]["content"]
            log(model, prompt, text)
            return text
        except (error.HTTPError, error.URLError, KeyError, json.JSONDecodeError) as e:
            last = e
            wait = 2 ** attempt
            print(f"  重试 {attempt + 1}/{retries}，{wait}s 后继续：{e}", file=sys.stderr)
            time.sleep(wait)
    raise RuntimeError(f"调用失败：{last}")


def log(model, prompt, output):
    with LOG.open("a", encoding="utf-8") as f:
        f.write(json.dumps({
            "ts": time.strftime("%Y-%m-%d %H:%M:%S"),
            "model": model,
            "prompt_head": prompt[:80],
            "output_chars": len(output),
        }, ensure_ascii=False) + "\n")


def strip_json(text):
    t = text.strip()
    if t.startswith("```"):
        t = t.split("\n", 1)[1] if "\n" in t else t
        if t.rstrip().endswith("```"):
            t = t.rstrip()[:-3]
    start = min([i for i in (t.find("["), t.find("{")) if i >= 0], default=-1)
    if start > 0:
        t = t[start:]
    return t.strip()


def parse_json(text):
    """容错解析：模型常在日志路径里写 \\var\\log 这类非法转义。"""
    import re
    t = strip_json(text)
    try:
        return json.loads(t)
    except json.JSONDecodeError:
        fixed = re.sub(r'\\(?!["\\/bfnrtu])', r'\\\\', t)
        return json.loads(fixed)


SYSTEM_CODES = (
    "你是资深 SRE，负责编写公司内部的业务错误码手册。"
    "只输出 JSON 数组，不要任何解释文字。"
    "每个元素包含字段：code, httpStatus, service, meaning, commonCause, action。"
    "要求：code 用大写下划线命名且以模块前缀开头；commonCause 写具体技术原因；"
    "action 写可执行的排查动作，提到具体指标或日志关键字。"
)

MODULE_HINT = {
    "订单": "order-service（订单创建、取消、超时、重复提交、状态流转）",
    "支付": "payment-service（支付、退款、对账、回调、幂等、渠道超时）",
    "库存": "inventory-service（扣减、回补、同步、锁竞争、超卖）",
    "搜索": "search-service（索引、查询超时、结果为空、ES 集群异常）",
    "网关": "gateway-service（路由、限流、鉴权透传、上下游超时、连接数）",
    "用户": "user-service（注册、登录、资料、账号状态）",
    "通用": "跨服务通用错误（参数校验、限流、熔断、超时、序列化、数据库连接）",
}


def task_codes(module, count=15):
    hint = MODULE_HINT.get(module, MODULE_HINT["通用"])
    prompt = (
        f"生成 {count} 个「{module}」模块的业务错误码，覆盖：{hint}。\n"
        "要求贴近真实生产系统：包含至少 3 个因配置错误或依赖故障引发的错误码，"
        "至少 2 个与并发或幂等相关的错误码。"
    )
    text = chat(prompt, system=SYSTEM_CODES, max_tokens=3500)
    data = parse_json(text)
    out = ROOT / "eval" / "codes" / f"codes-{module}.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"{module}: {len(data)} 条 -> {out.relative_to(ROOT)}")
    return data


def list_models():
    base = os.environ.get("OPENAI_API_BASE", "").rstrip("/")
    auth = (os.environ.get("OPENAI_API_KEY")
            or os.environ.get("MIMIO_API_KEY")
            or os.environ.get("DASHSCOPE_API_KEY", ""))
    if not base:
        print("OPENAI_API_BASE 未设置，跳过")
        return
    for path in ("/models",):
        try:
            req = request.Request(base + path, headers={"Authorization": f"Bearer {auth}"})
            with request.urlopen(req, timeout=30) as resp:
                data = json.loads(resp.read().decode("utf-8"))
            ids = [m.get("id") for m in data.get("data", [])]
            print(f"{base}{path} -> {len(ids)} 个模型")
            print(", ".join(ids[:40]))
            return
        except Exception as e:
            print(f"{base}{path} 失败：{e}")


def probe(url, auth, model, timeout=40):
    body = json.dumps({
        "model": model,
        "messages": [{"role": "user", "content": "回复：ok"}],
        "max_tokens": 10,
        "temperature": 0,
    }).encode("utf-8")
    try:
        req = request.Request(url, data=body, method="POST", headers={
            "Content-Type": "application/json",
            "Authorization": f"Bearer {auth}",
        })
        with request.urlopen(req, timeout=timeout) as resp:
            data = json.loads(resp.read().decode("utf-8"))
        text = data["choices"][0]["message"]["content"].strip()
        return True, f"OK -> {text[:40]}"
    except Exception as e:
        return False, str(e)[:120]


def diagnose():
    candidates = [
        ("dashscope", "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions",
         os.environ.get("DASHSCOPE_API_KEY", ""), "qwen-plus"),
        ("deepseek", "https://api.deepseek.com/v1/chat/completions",
         os.environ.get("DEEPSEEK_API_KEY", ""), "deepseek-chat"),
        ("iagent", (os.environ.get("OPENAI_API_BASE", "").rstrip("/") or "-") + "/chat/completions",
         os.environ.get("OPENAI_API_KEY", ""), "gpt-4o-mini"),
        ("mimo", "https://api.mimo.ai/v1/chat/completions",
         os.environ.get("MIMIO_API_KEY", ""), "mimo-chat"),
    ]
    for name, url, auth, model in candidates:
        if not auth:
            print(f"{name:10s} 跳过（无 key）")
            continue
        ok, msg = probe(url, auth, model)
        print(f"{name:10s} {'✓' if ok else '✗'} {msg}")


DOC_SPECS = {
    "postmortems": (
        "ops-incident-postmortems.md",
        "写一份公司内部故障复盘合集，包含 6 个不同故障的复盘。每个复盘用 ## 标题，"
        "内容包含：故障时间与持续时长、影响范围（哪些服务、多少用户）、"
        "发现方式（哪个告警先响）、时间线（精确到分钟）、根因分析、"
        "处置过程、改进项（含负责人角色与截止时间）、遗留问题。"
        "故障类型要分散：支付超时、Redis 内存打满、磁盘 inode 耗尽、"
        "发布导致服务不可用、MQ 堆积、数据库连接数打满。"
        "要求有具体数值和命令，允许出现「待跟进」「TODO」这类未完成项。"
    ),
    "change": (
        "ops-change-process.md",
        "写公司内部的变更管理流程文档。包含：变更分类（常规/紧急/重大）、"
        "审批角色与时限、变更窗口（哪些时段禁止发布）、灰度与回滚要求、"
        "变更失败后的处理约定、变更单必填字段。"
        "要有具体的时间数字（如提前 1 个工作日提交）、具体的审批人角色名。"
        "允许存在一条「历史遗留」说明，解释某个流程为何与其他流程不一致。"
    ),
    "oncall": (
        "ops-oncall-escalation.md",
        "写公司内部的值班与告警升级手册。包含：值班排班规则、"
        "交接要求、P1/P2/P3 故障的定级标准与响应时限、升级路径（几分钟未响应升级给谁）、"
        "重大故障的通报范围、值班期间禁止操作。"
        "要有具体分钟数、具体角色名。允许出现一条「争议条款」说明，"
        "解释某条规则在实际执行中被放宽过。"
    ),
    "mw-redis": (
        "mw-redis.md",
        "写 Redis 7.0 运维手册节选。包含：内存淘汰策略配置、"
        "主从延迟排查、连接数打满的处理、常见错误码"
        "（如 LOADING、MISCONF、OOM command not allowed、READONLY）、"
        "慢查询与 bigkey 排查命令。给具体配置项名与命令。"
    ),
    "mw-mysql": (
        "mw-mysql.md",
        "写 MySQL 8.0 运维手册节选。包含：慢查询定位、"
        "连接数打满（Too many connections）处理、主从复制延迟判断、"
        "锁等待与死锁排查、常见错误码（1040、1205、1213、2003）。"
        "给具体命令与参数名。"
    ),
    "mw-springboot": (
        "mw-springboot.md",
        "写 Spring Boot 3.2 应用运维手册节选。包含：启动失败常见原因、"
        "OOM 与堆转储、线程池打满排查、GC 参数调整、Actuator 常用端点、"
        "常见异常（OutOfMemoryError、NoClassDefFoundError、Connection pool exhausted）。"
        "给具体参数名与命令。"
    ),
    "mw-nginx": (
        "mw-nginx.md",
        "写 Nginx 1.24 运维手册节选。包含：502/504 区别与排查、"
        "upstream 超时配置项（proxy_connect_timeout、proxy_read_timeout）、"
        "连接数与 worker 配置、缓冲区导致的流式失效、"
        "常见 error.log 关键字。给具体配置项名。"
    ),
    "mw-mq": (
        "mw-mq.md",
        "写 RocketMQ 5.x 运维手册节选。包含：消费堆积排查、"
        "重复消费与幂等、死信队列处理、消息积压的应急扩容、"
        "常见错误码与日志关键字。给具体命令与参数名。"
    ),
    "mw-k8s": (
        "mw-k8s.md",
        "写 Kubernetes 运维手册节选。包含：Pod 反复重启排查（CrashLoopBackOff）、"
        "探针配置不当的影响、资源 limit 与 OOMKilled、镜像拉取失败、"
        "常用 kubectl 命令。给具体命令与字段名。"
    ),
}

SYSTEM_DOC = (
    "你是资深 SRE，正在编写公司内部运维文档。"
    "要求：全中文；有具体数值、指标名、命令或配置项；"
    "不同小节的结构可以不完全统一，允许出现「备注」「遗留问题」「待跟进」这类非标准小节；"
    "不要写成教程科普口吻，要像真实内部文档那样直接、带历史痕迹。"
    "直接输出 Markdown 正文，不要加代码块包裹。"
)


def task_doc(kind):
    file_name, prompt = DOC_SPECS[kind]
    text = chat(prompt, system=SYSTEM_DOC, max_tokens=4000)
    body = text.strip()
    if body.startswith("```"):
        body = body.split("\n", 1)[1] if "\n" in body else body
        body = body.rstrip()
        if body.endswith("```"):
            body = body[:-3]
    out = ROOT / "aiops-docs" / file_name
    out.write_text(body.strip() + "\n", encoding="utf-8")
    print(f"{kind}: {len(body)} 字符 -> aiops-docs/{file_name}")


def main():
    load_env()
    if len(sys.argv) < 2 or sys.argv[1] == "smoke":
        text = chat("只回复四个字：接口正常", max_tokens=20, temperature=0)
        print("smoke:", text.strip())
        return
    cmd = sys.argv[1]
    if cmd == "diagnose":
        diagnose()
    elif cmd == "models":
        list_models()
    elif cmd == "doc":
        for kind in sys.argv[2:]:
            if kind not in DOC_SPECS:
                print(f"未知文档类型：{kind}，可选：{', '.join(DOC_SPECS)}")
                continue
            task_doc(kind)
    elif cmd == "codes":
        module = sys.argv[2] if len(sys.argv) > 2 else "通用"
        count = int(sys.argv[3]) if len(sys.argv) > 3 else 15
        task_codes(module, count)
    else:
        print(f"未知命令：{cmd}")


if __name__ == "__main__":
    main()
