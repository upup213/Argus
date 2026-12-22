<script setup lang="ts">
import { ref, watch, defineAsyncComponent } from "vue";
import {
  MessagesSquare,
  Server,
  Network,
  BookOpen,
  Settings2,
  BellRing,
  Boxes,
  Plus,
  PanelLeft,
  ChevronDown,
  Trash2,
  ArrowRight,
  Activity,
} from "@lucide/vue";
import { useDesk, empty, headers, check } from "./store";
import Management from "./Management.vue";
import Chat from "./Chat.vue";
import Assets from "./Assets.vue";
import Events from "./Events.vue";
import Knowledge from "./Knowledge.vue";
const Topology = defineAsyncComponent(() => import("./Topology.vue"));
const d = useDesk(),
  nav = [MessagesSquare, BellRing, Server, Boxes, Network, BookOpen, Settings2];
const names = [
  "智能助手",
  "告警事件",
  "服务管理",
  "资产中心",
  "依赖拓扑",
  "知识中心",
  "系统设置",
];
const draft = ref(empty()),
  menu = ref(false),
  chat = ref<InstanceType<typeof Chat>>(),
  health = ref("");
watch(
  () => d.page,
  () => {
    menu.value = false;
    d.notice = "";
  },
);
async function connect() {
  const c = { ...draft.value };
  if (!!c.user !== !!c.token) throw Error("请同时填写账号和资产令牌");
  const path = "/api/assets/profile";
  const r = await fetch(path, { headers: headers(c), cache: "no-store" });
  if (c.user) await check(r);
  else if (r.status !== 403 && r.status !== 404) await check(r);
  const profile = c.user ? await r.json() : undefined;
  draft.value = empty();
  d.reset(c, profile, profile?.environments[0]);
  if (profile) await d.run(d.refresh);
}
function switchEnv(event: Event) {
  d.reset(d.cred, d.profile, (event.target as HTMLSelectElement).value);
  d.run(d.refresh);
}
async function probe() {
  health.value = (
    await (await check(await fetch("/actuator/health"))).json()
  ).status;
}
function go(name: string) {
  d.page = name;
  menu.value = false;
}
</script>
<template>
  <div class="shell" :class="{ menu }">
    <div class="shade" @click="menu = false"></div>
    <aside>
      <div class="brand">
        <span class="mark"><Activity /></span>Argus
      </div>
      <button
        class="primary new"
        @click="
          d.ask();
          menu = false;
        "
      >
        <Plus />新建对话
      </button>
      <nav>
        <button
          v-for="(name, i) in names.slice(0, -1)"
          :key="name"
          :disabled="d.busy"
          :class="{ active: d.page === name }"
          @click="go(name)"
        >
          <component :is="nav[i]" />{{ name }}
        </button>
      </nav>
      <div class="history">
        <small>最近对话</small>
        <p v-if="!chat?.history.length" class="muted">本次连接暂无会话</p>
        <div v-for="h in chat?.history" :key="h.id" class="row">
          <button
            class="cut"
            @click="
              chat?.resume(h);
              go(names[0]);
            "
          >
            {{ h.title }}</button><button
            aria-label="删除对话"
            @click="chat?.remove(h)"
          >
            <Trash2 />
          </button>
        </div>
      </div>
      <button :class="{ active: d.page === names[6] }" @click="go(names[6])">
        <Settings2 />系统设置
      </button>
    </aside>
    <main>
      <header>
        <button class="mobile" aria-label="菜单" @click="menu = true">
          <PanelLeft /></button
        ><b>{{ d.page }}</b
        ><span class="grow" />
        <select
          v-if="d.env"
          aria-label="切换环境"
          :value="d.env"
          @change="switchEnv"
          :disabled="d.busy"
        >
          <option v-for="e in d.profile?.environments" :key="e">{{ e }}</option>
        </select>
        <button @click="go(names[6])">
          <i class="avatar">{{
            d.cred.user.slice(0, 1).toUpperCase() || "A"
          }}</i>{{ d.cred.user || (d.cred.key ? "仅聊天" : "连接账号")
          }}<ChevronDown />
        </button>
      </header>
      <div v-if="d.notice" class="notice" role="alert">
        {{ d.notice }} <button @click="d.notice = ''">关闭</button>
      </div>
      <chat ref="chat" :key="d.epoch" v-show="d.page === names[0]" />
      <section v-if="d.page === names[6]" class="scroll">
        <h2>连接与权限</h2>
        <div class="grid">
          <form class="card stack" @submit.prevent="d.run(connect)">
            <h3>连接 Argus</h3>
            <p>
              凭据仅在当前页面内存中使用。切换身份、环境或刷新会关闭当前会话。请通过
              HTTPS 或本机访问。
            </p>
            <label
              >API Key<input
                v-model.trim="draft.key"
                type="password"
                autocomplete="off"
                required
            /></label>
            <label
              >资产账号<input
                v-model.trim="draft.user"
                placeholder="仅聊天可留空"
            /></label>
            <label
              >资产令牌<input
                v-model.trim="draft.token"
                type="password"
                autocomplete="off"
            /></label>
            <button class="primary" :disabled="d.busy">
              连接工作台 <ArrowRight />
            </button>
          </form>
          <div class="card stack">
            <h3>当前连接</h3>
            <p>身份　{{ d.cred.user || (d.cred.key ? "仅聊天" : "未连接") }}</p>
            <p>资产写入　{{ d.profile?.writer ? "已授权" : "未授权" }}</p>
            <p>现场调查　{{ d.profile?.investigate ? "已授权" : "未授权" }}</p>
            <label
              >通用对话模型参数<select v-model="d.preset">
                <option value="standard">标准 · 温度 0.7 · 2000 tokens</option>
                <option value="precise">低温 · 温度 0.3 · 8000 tokens</option>
              </select></label
            >
            <small>仅用于通用对话，意图分类和告警分析保持原配置。</small>
            <template v-if="d.cred.key"
              ><button
                class="outline"
                :disabled="d.busy || chat?.pending"
                @click="
                  d.run(async () => {
                    await chat?.toggle();
                  })
                "
              >
                {{ chat?.saved ? "停用并删除本地历史" : "启用并恢复本地历史" }}
              </button>
              <small
                >自选加密保存最近 50
                个会话。下次连接后用相同凭据和环境恢复，服务端上下文可能已过期。</small
              ></template
            >
            <p>RAG 模型　{{ d.profile?.model || "未读取" }}</p>
            <button class="outline" @click="d.run(probe)">
              检查服务健康 {{ health }}
            </button>
            <button
              v-if="d.cred.key"
              :disabled="d.busy"
              @click="
                draft = empty();
                d.reset();
              "
            >
              断开连接
            </button>
          </div>
        </div>
        <Management v-if="d.profile?.admin" :key="d.epoch" />
      </section>
      <section
        class="scroll"
        v-else-if="d.page !== names[0]"
        :key="d.epoch + '-' + d.page"
      >
        <div v-if="!d.env" class="card stack">
          <h2>连接资产账号</h2>
          <p>选择授权环境后即可使用{{ d.page }}。</p>
          <button class="primary" @click="go(names[6])">
            前往系统设置 <ArrowRight />
          </button>
        </div>
        <Events v-else-if="d.page === names[1]" /><Assets
          v-else-if="d.page === names[2] || d.page === names[3]"
        /><Topology v-else-if="d.page === names[4]" /><Knowledge v-else />
      </section>
    </main>
  </div>
</template>
