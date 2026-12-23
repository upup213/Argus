<script setup lang="ts">
import { ref, watch, nextTick, onBeforeUnmount, computed } from "vue";
import {
  Activity,
  ArrowUp,
  Paperclip,
  Square,
  Server,
  BookOpen,
  Network,
  ArrowUpRight,
  X,
  PanelRight,
} from "@lucide/vue";
import { vault } from "./vault";
import { marked } from "marked";
import purify from "dompurify";
import { useDesk, headers, check } from "./store";
import InvestigationAsk, { type Ask, type Reply } from "./InvestigationAsk.vue";
type Change = {
  id: string;
  expiresAt: string;
  impact: {environment: string; deployment: string; host: string; service: string;
    revision: number; remaining: number; dependencies: string[]};
};
type Decision = {id: string; action: "CONFIRM" | "CANCEL"};
type Report = {
  path: string[];
  sources?: number[];
  facts: { tool: string; target: string; text: string }[];
  rounds: number; tools: number; models: number; tokens: number; unknownUsage: number; elapsedMs: number;
};
const toolNames: Record<string, string> = {
  INVENTORY: "服务清单", ASSET: "部署查询", TOPOLOGY: "依赖关系", MANUAL: "手册检索",
  CONSULT: "资料查询", REVIEW: "历史复盘", STATUS: "运行状态", ALERTS: "关联告警",
  RCA: "深度调查", INVESTIGATE: "监控可达性", EXPERIENCE: "已审核经验",
};
type Message = { change?: Change; user: boolean; text: string; steps?: string[]; ask?: Ask; closed?: boolean; report?: Report };
type Thread = {
  id: string;
  title: string;
  context: string;
  messages: Message[];
};
const d = useDesk();
function fresh(context = ""): Thread {
  const id = Array.from(crypto.getRandomValues(new Uint8Array(16)), (x) =>
    x.toString(16).padStart(2, "0"),
  ).join("");
  return { id, context, title: "", messages: [] };
}
const history = ref<Thread[]>([]),
  thread = ref(fresh()),
  input = ref(""),
  mode = ref("chat_stream"),
  list = ref<HTMLElement>(),
  file = ref<HTMLInputElement>(),
  side = ref(false),
  pending = ref(false);
let abort: AbortController | undefined;
onBeforeUnmount(() => abort?.abort());
watch(
  () => d.serial,
  () => {
    thread.value = fresh(d.focus);
    input.value = d.prompt;
    mode.value = "chat_stream";
    side.value = !!d.focus;
  },
);
function resume(h: Thread) {
  thread.value = h;
  input.value = "";
  side.value = !!h.context;
  scroll();
}
function remove(h: Thread) {
  if (pending.value) return;
  history.value = history.value.filter((x) => x.id !== h.id);
  void persist();
  if (h.id === thread.value.id) d.ask();
}
const saved = ref(false);
let archive: Awaited<ReturnType<typeof vault>> | undefined;
const owner = d.epoch;
async function toggle() {
  if (pending.value) return;
  if (saved.value) {
    if (confirm("删除此浏览器当前账号和环境的加密历史？")) {
      archive?.clear();
      archive = undefined;
      saved.value = false;
    }
    return;
  }
  if (!crypto.subtle) throw Error("本地加密需要 HTTPS 或 localhost");
  const db = await vault({ ...d.cred }, d.env);
  let older: Thread[];
  try {
    older = await db.read();
  } catch {
    if (!confirm("无法解密历史。删除旧存档并重新开始？")) return;
    db.clear();
    older = [];
  }
  if (owner !== d.epoch) return;
  archive = db;
  history.value = [
    ...history.value,
    ...older.filter((h) => !history.value.some((x) => x.id === h.id)),
  ];
  saved.value = true;
  await persist();
}
async function persist() {
  if (archive && owner === d.epoch)
    try {
      await archive.save(JSON.stringify(history.value.slice(0, 50)));
    } catch {
      d.notice = "本地会话保存失败，请检查浏览器存储空间";
    }
}
defineExpose({ history, resume, remove, toggle, saved, pending });
const linked = computed(() => {
  const text =
    thread.value.context +
    " " +
    thread.value.messages.map((x) => x.text).join(" ");
  return d.rows
    .filter(({ asset: a }) => text.includes(a.name) || text.includes(a.id))
    .slice(0, 12);
});
function render(s: string) {
  return purify.sanitize(marked.parse(s, { async: false }), {
    ALLOWED_TAGS: [
      "p",
      "br",
      "strong",
      "em",
      "ol",
      "ul",
      "li",
      "code",
      "pre",
      "h1",
      "h2",
      "h3",
      "h4",
      "blockquote",
      "table",
      "thead",
      "tbody",
      "tr",
      "th",
      "td",
      "hr",
      "del",
    ],
    ALLOWED_ATTR: [],
  });
}
async function scroll() {
  await nextTick();
  if (list.value) list.value.scrollTop = list.value.scrollHeight;
}
async function stream(
  r: Response,
  write: (s: string) => void,
  steps: (calls: string[]) => void,
  ask: (card: Ask) => void,
  change: (card: Change) => void,
  report: (data: Report) => void,
) {
  const reader = r.body!.pipeThrough(new TextDecoderStream()).getReader();
  let buf = "";
  try {
    while (true) {
      const part = await reader.read();
      buf += part.value || "";
      const lines = buf.split("\n");
      buf = part.done ? "" : lines.pop()!;
      for (const line of lines) {
        if (!line.startsWith("data:")) continue;
        const raw = line.slice(5).trim();
        if (raw === "[DONE]") return;
        const m = JSON.parse(raw);
        if (m.type === "done") return;
        if (m.type === "error") throw Error(m.data || "分析失败");
        if (m.type === "change") change(m.data);
        if (m.type === "ask") ask(m.data);
        if (m.type === "steps") steps(m.data);
        if (m.type === "report") report(m.data);
        if (m.type === "content") write(m.data);
      }
      if (part.done) throw Error("响应提前中断");
    }
  } finally {
    await reader.cancel().catch(() => {});
  }
}
function decide(message: Message, action: Decision["action"]) {
  const card = message.change;
  if (!card || message.closed || pending.value || card.impact.environment !== d.env) return;
  const target = card.impact.environment + "/" + card.impact.deployment;
  if (action === "CONFIRM" && !confirm("确认停用 " + target + " 的资产登记？实际服务将继续运行。")) return;
  return send(message, undefined, (action === "CONFIRM" ? "确认停用 " : "取消停用 ") + target, {id:card.id, action});
}
async function send(original?: Message, reply?: Reply, label?: string, decision?: Decision) {
  if (pending.value) return;
  if (!d.cred.key) {
    d.page = "系统设置";
    return;
  }
  if (reply && (original?.closed || reply.environment!==d.env)) return;
  const endpoint = (reply || decision) && mode.value==="ai_ops" ? "chat_stream" : mode.value;
  const ops = endpoint === "ai_ops";
  if (ops && !confirm("执行全局告警分析？该操作不限定当前环境。")) return;
  const t = thread.value,
    q = label || (ops ? "全局告警分析" : input.value.trim());
  if (!q) return;
  const question =
    (t.context && !original ? "环境 " + d.env + "，" + t.context + "。" : "") + q;
  if (question.length > 4096) {
    d.notice = "问题和上下文合计不能超过 4096 字";
    return;
  }
  if (!t.title) {
    t.title = q.slice(0, 36);
    history.value.unshift(t);
  }
  if (!original) input.value = "";
  pending.value = true;
  abort = new AbortController();
  t.messages.push({ user: true, text: q }, { user: false, text: "" });
  const answer = t.messages.at(-1)!;
  scroll();
  try {
    const h = headers(d.cred);
    h.set("Content-Type", "application/json");
    if (d.env && !ops) h.set("X-Asset-Environment", d.env);
    const r = await check(
      await fetch("/api/" + endpoint, {
        method: "POST",
        headers: h,
        signal: abort.signal,
        body: ops
          ? undefined
          : JSON.stringify({
              id: t.id,
              question,
              reply,
              decision,
              preset: d.preset,
              includeSteps: true,
              hybrid: true,
            }),
      }),
    );
    if (endpoint === "chat") {
      const data = (await r.json()).data;
      if (!data?.success) throw Error(data?.errorMessage || "问答失败");
      answer.text = data.answer;
      answer.steps = data.steps;
      answer.ask = data.ask;
      answer.change = data.change;
      answer.report = data.report;
    } else
      await stream(
        r,
        (s) => {
          answer.text += s;
          if (thread.value.id === t.id) scroll();
        },
        (calls) => (answer.steps = calls),
        (card) => (answer.ask = card),
        (card) => (answer.change = card),
        (data) => (answer.report = data),
      );
    if (original) original.closed = true;
  } catch (e) {
    answer.text +=
      "\n\n" + (abort.signal.aborted ? "已停止接收" : (e as Error).message);
  } finally {
    pending.value = false;
    void persist();
    scroll();
  }
}
async function upload() {
  const f = file.value?.files?.[0];
  if (!f) return;
  file.value!.value = "";
  if (!confirm("将文件上传至共享知识库？")) return;
  const form = new FormData();
  form.append("file", f);
  const r = await check(
    await fetch("/api/upload", {
      method: "POST",
      headers: headers(d.cred),
      body: form,
    }),
  );
  const result = await r.json();
  if (result.code !== 0) throw Error("上传失败");
  d.notice = "已上传 " + f.name;
}
const suggestions = [
  { icon: Server, name: "定位服务", q: "秒杀系统部署在哪些主机上？" },
  { icon: Network, name: "梳理依赖", q: "秒杀系统依赖哪些下游服务？" },
  { icon: BookOpen, name: "查询手册", q: "如何排查 Redis 连接超时？" },
];
</script>
<template>
  <div class="chat">
    <div class="conversation">
      <button class="panelToggle" aria-label="对话上下文" @click="side = !side">
        <PanelRight />
      </button>
      <div class="messages" ref="list" v-if="thread.messages.length">
        <article
          v-for="(m, i) in thread.messages"
          :key="i"
          :class="{ user: m.user }"
        >
          <template v-if="m.user">{{ m.text }}</template>
          <template v-else
            ><b class="row"><Activity /> Argus</b>
            <div class="markdown" v-html="render(m.text || '正在获取响应…')" />
            <details v-if="m.report" class="evidence">
              <summary>执行过程与证据 · {{ m.report.facts.length }} 条</summary>
              <div class="execution-path">{{ m.report.path.join(" → ") }}</div>
              <small>
                决策 {{ m.report.rounds }} 轮 · 工具 {{ m.report.tools }} 次 ·
                模型 {{ m.report.models }} 次 · {{ (m.report.elapsedMs / 1000).toFixed(1) }} 秒
                · 已报告 {{ m.report.tokens }} tokens
                <span v-if="m.report.unknownUsage">（{{ m.report.unknownUsage }} 次未报告用量）</span>
              </small>
              <div v-for="(fact, n) in m.report.facts" :key="n" class="fact">
                <b>{{ n + 1 }} · {{ toolNames[fact.tool] || fact.tool }}</b> {{ fact.target }}
                <small v-if="m.report.sources?.includes(n+1)"> · 回答已引用</small>
                <pre>{{ fact.text }}</pre>
              </div>
            </details>
            <details v-if="m.steps" class="calls">
              <summary>调用记录 · {{ m.steps.length }} 次</summary>
              <p v-if="!m.steps.length">
                模型、规划、执行、Prometheus、Loki 均未调用
              </p>
              <div class="step" v-for="(step, i) in m.steps" :key="i">
                {{ i + 1 }} · {{ step.split("@")[0] }}　+{{
                  step.split("@")[1]
                }}
                ms
              </div>
            </details>
          <section v-if="m.change" class="disable-card stack" aria-label="停用资产登记">
            <b>停用资产登记 · {{ m.change.impact.deployment }}</b>
            <div>{{ m.change.impact.environment }} · {{ m.change.impact.service }} · {{ m.change.impact.host }}</div>
            <div>版本 {{ m.change.impact.revision }}　启用 → 停用</div>
            <div>停用后该实例将从有效部署查询与调查范围移除。服务剩余 {{ m.change.impact.remaining }} 个有效实例。</div>
            <strong v-if="!m.change.impact.remaining">这是最后一个有效实例，后续调查可能无法定位服务。</strong>
            <div>相关依赖　{{ m.change.impact.dependencies.join("、") || "未登记" }}</div>
            <small>预览有效至 {{ new Date(m.change.expiresAt).toLocaleString() }}</small>
            <div v-if="!m.closed" class="row">
              <button :disabled="pending || m.change.impact.environment !== d.env" @click="decide(m,'CANCEL')">取消停用</button>
              <button class="primary" :disabled="pending || m.change.impact.environment !== d.env" @click="decide(m,'CONFIRM')">确认停用登记</button>
            </div>
          </section>
          <InvestigationAsk v-if="m.ask && !m.closed" :ask="m.ask" :busy="pending"
            @answer="(reply, label) => send(m, reply, label)" />
          </template>
        </article>
      </div>
      <div class="welcome" v-else>
        <div class="pulse"><Activity /></div>
        <h1>今天想排查什么？</h1>
        <p>从服务、告警或运维手册开始，和 Argus 一起调查。</p>
        <div class="suggestions">
          <button
            v-for="s in suggestions"
            :key="s.name"
            @click="
              input = s.q;
              mode = 'chat_stream';
            "
          >
            <component :is="s.icon" /><b>{{ s.name }}</b
            ><span>{{ s.q }}</span>
          </button>
        </div>
      </div>
      <div class="compose">
        <div class="row tag" v-if="thread.context">
          {{ d.env }} · {{ thread.context
          }}<button aria-label="移除上下文" @click="d.ask()"><X /></button>
        </div>
        <textarea
          v-model="input"
          :disabled="mode === 'ai_ops'"
          :placeholder="
            mode === 'ai_ops'
              ? '读取全局告警并分析'
              : '输入问题，Shift + Enter 换行'
          "
          @keydown.enter.exact="
            (e) => {
              if (!e.isComposing) {
                e.preventDefault();
                send();
              }
            }
          "
        />
        <div class="row">
          <input hidden ref="file" type="file" @change="d.run(upload)" /><button
            title="上传到共享知识库"
            :disabled="!d.cred.key || d.busy"
            @click="file?.click()"
          >
            <Paperclip />
          </button>
          <select aria-label="会话模式" v-model="mode" :disabled="pending">
            <option value="chat_stream">流式对话</option>
            <option value="chat">普通对话</option>
            <option value="ai_ops">全局告警分析</option>
          </select>
          <span class="grow" /><button
            class="primary"
            aria-label="停止"
            v-if="pending"
            @click="abort?.abort()"
          >
            <Square /></button
          ><button class="primary" aria-label="发送" v-else @click="send()">
            <ArrowUp />
          </button>
        </div>
      </div>
      <small>AI 分析可能存在偏差，请结合现场证据判断。</small>
    </div>
    <div class="context stack" v-if="side">
      <div class="row">
        <b>对话上下文</b><span class="grow" /><button @click="side = false">
          <X />
        </button>
      </div>
      <p>{{ thread.context || "未指定调查对象" }}</p>
      <h3>对话提及的资产</h3>
      <p v-if="!linked.length">暂无匹配资产</p>
      <button v-for="{ asset: a } in linked" :key="a.id" @click="d.open(a.id)">
        {{ a.name }} <ArrowUpRight />
      </button>
      <button @click="d.page = '告警事件'">
        查看告警事件 <ArrowUpRight />
      </button>
    </div>
  </div>
</template>

<style scoped>
.disable-card { border: 1px solid #c38a4070; border-radius: 12px; padding: 16px; margin-top: 12px; overflow-wrap: anywhere; }
.disable-card strong { color: #b75718; }
.disable-card .row { flex-wrap: wrap; }
</style>
