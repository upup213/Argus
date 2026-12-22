<script setup lang="ts">
import { ref, onMounted } from "vue";
import { useDesk } from "./store";
const d = useDesk(),
  tab = ref("手册"),
  catalog = ref<{ id: string; generation: number; activeVersion?: number }[]>(
    [],
  ),
  versions = ref<{ version: number; title: string }[]>([]);
const id = ref(""),
  title = ref(""),
  markdown = ref(""),
  version = ref(0),
  generation = ref(0),
  dep = ref(""),
  code = ref(""),
  result = ref<unknown>(),
  packet = ref("");
async function load() {
  catalog.value = await d.request("manuals");
}
const query = ref(""),
  hits = ref<{ title: string; id: string; content: string }[]>();
onMounted(() => {
  if (d.profile?.writer) d.run(load);
});
async function search() {
  hits.value = await d.request("manuals/search", "GET", undefined, {
    query: query.value,
  });
}
const compare = ref(""),
  compareVersion = ref(0);
type Proposal = {
  id: string;
  event: string;
  author: string;
  draft: {
    action: string;
    version: number;
    reason: string;
    errorCode: string;
    cause: string;
    appliesWhen: string;
    remedy: string;
    verification: string;
  };
};
const proposals = ref<Proposal[]>([]);
async function experience() {
  cases.value = await d.request("workspace/experience");
  if (d.profile?.writer)
    proposals.value = await d.request("workspace/proposals");
}
async function decide(id: string, approve: boolean) {
  if (!confirm(approve ? "批准并立即生效？" : "拒绝这次变更？")) return;
  await d.request("workspace/proposals/" + id + "/review", "POST", undefined, {
    approve: String(approve),
  });
  await experience();
  d.notice = "审核完成";
}
const cases = ref<
  {
    id: string;
    name: string;
    version: number;
    cause: string;
    applies: string;
    remedy: string;
    verification: string;
  }[]
>([]);
async function older() {
  const page = await d.request(
    "manuals/" + id.value + "/versions",
    "GET",
    undefined,
    { before: String(versions.value.at(-1)!.version) },
  );
  versions.value.push(...page);
  if (!page.length) d.notice = "已到最早版本";
}
async function compareWith() {
  compare.value = "";
  if (compareVersion.value)
    compare.value = (
      await d.request(
        "manuals/" + id.value + "/versions/" + compareVersion.value,
      )
    ).markdown;
}
async function reviewError(uuid: string, approve: boolean) {
  if (!confirm((approve ? "批准" : "拒绝") + "词典候选 " + uuid + "？")) return;
  await d.request("assets/error-sync/" + uuid + "/review", "POST", undefined, {
    approve: String(approve),
  });
  await errors("候选列表");
}
function clear() {
  compare.value = "";
  compareVersion.value = 0;
  id.value = title.value = markdown.value = "";
  version.value = 0;
  versions.value = [];
}
async function read(n: number) {
  const v = await d.request("manuals/" + id.value + "/versions/" + n);
  title.value = v.title;
  markdown.value = v.markdown;
  version.value = n;
}
async function select(key: string, n?: number) {
  clear();
  id.value = key;
  const s = catalog.value.find((x) => x.id === key)!;
  generation.value = s.generation;
  versions.value = await d.request("manuals/" + key + "/versions");
  if (versions.value.length)
    await read(n || s.activeVersion || versions.value[0].version);
}
async function change(method: string) {
  const key = id.value;
  if (!/^[\w.-]{1,64}$/.test(key) || [".", ".."].includes(key))
    throw Error("手册 ID 无效");
  const draft = method === "POST";
  if (
    !confirm(
      d.env +
        " / " +
        key +
        " " +
        (draft
          ? "保存新草稿"
          : method === "PUT"
            ? "发布已保存版本 v" + version.value
            : "撤回当前发布") +
        "？",
    )
  )
    return;
  const n = draft
    ? await d.request("manuals/" + key + "/versions", "POST", {
        title: title.value,
        markdown: markdown.value,
      })
    : undefined;
  if (!draft)
    await d.request("manuals/" + key + "/active", method, undefined, {
      expected: String(generation.value),
      version: String(version.value),
    });
  await load();
  await select(key, n);
  d.notice = "操作成功";
}
async function errors(action: string) {
  if (!dep.value) throw Error("请先选择部署");
  const path = "assets/" + dep.value;
  if (action === "查询") {
    if (!/^-?\d+$/.test(code.value)) throw Error("请输入数字错误码");
    result.value = await d.request(path + "/error-codes/" + code.value);
  } else if (action === "候选列表")
    result.value = await d.request(path + "/error-sync");
  else if (confirm("向 " + dep.value + " 提交 Git 导出审核包？"))
    result.value = await d.request(
      path + "/error-sync",
      "POST",
      JSON.parse(packet.value),
    );
}
</script>
<template>
  <div class="row">
    <button
      v-for="t in ['手册', '错误码词典', '历史经验']"
      :class="{ active: tab === t }"
      :disabled="d.busy"
      @click="
        tab = t;
        if (t === '历史经验')
          d.run(async () => {
            await experience();
          });
      "
    >
      {{ t }}
    </button>
  </div>
  <form class="row" v-if="tab === '手册'" @submit.prevent="d.run(search)">
    <input v-model.trim="query" placeholder="搜索已发布手册" required /><button
      class="primary"
      style="flex: none"
    >
      检索
    </button>
  </form>
  <template v-if="hits && tab === '手册'"
    ><p v-if="!hits.length">暂无匹配</p>
    <div class="card" v-for="hit in hits">
      <b>{{ hit.title }}</b>
      <pre>{{ hit.content }}</pre>
    </div></template
  >
  <div class="split" v-if="d.profile?.writer && tab === '手册'">
    <div class="card">
      <button class="outline" v-if="d.profile?.writer" @click="clear">
        新建手册
      </button>
      <p v-if="!catalog.length">暂无手册</p>
      <button
        class="entry"
        v-for="m in catalog"
        :class="{ active: m.id === id }"
        @click="d.run(() => select(m.id))"
      >
        {{ m.id
        }}<small>{{
          m.activeVersion ? "v" + m.activeVersion : "未发布"
        }}</small>
      </button>
    </div>
    <div class="card stack" v-if="id || d.profile?.writer">
      <label
        >手册 ID<input
          v-model.trim="id"
          :disabled="!!versions.length || !d.profile?.writer"
      /></label>
      <select
        v-if="versions.length"
        aria-label="历史版本"
        :value="version"
        @change="
          d.run(() => read(Number(($event.target as HTMLSelectElement).value)))
        "
      >
        <option v-for="v in versions" :value="v.version">
          v{{ v.version }} · {{ v.title }}
        </option>
      </select>
      <template v-if="versions.length">
        <button v-if="versions.length % 20 === 0" @click="d.run(older)">
          加载更早版本
        </button>
        <label
          >对照版本<select
            v-model.number="compareVersion"
            @change="d.run(compareWith)"
          >
            <option :value="0">关闭对照</option>
            <option v-for="v in versions" :value="v.version">
              v{{ v.version }} · {{ v.title }}
            </option>
          </select></label
        >
        <div class="grid" v-if="compare">
          <pre>
v{{ compareVersion }}
{{ compare }}</pre>
          <pre>
当前编辑内容
{{ markdown }}</pre>
        </div></template
      >
      <input
        v-model="title"
        placeholder="标题"
        :readonly="!d.profile?.writer"
      /><textarea
        class="editor"
        v-model="markdown"
        :readonly="!d.profile?.writer"
        placeholder="Markdown 正文"
      />
      <div class="row wrap" v-if="d.profile?.writer">
        <button class="primary" @click="d.run(() => change('POST'))">
          保存草稿
        </button>
        <template v-if="version"
          ><button @click="d.run(() => change('PUT'))">
            发布 v{{ version }}</button
          ><button @click="d.run(() => change('DELETE'))">
            撤回生效版本
          </button></template
        >
      </div>
    </div>
  </div>
  <div v-if="tab === '错误码词典'" class="card stack">
    <select
      v-model="dep"
      @change="
        result = undefined;
        packet = '';
      "
    >
      <option value="">选择部署</option>
      <option
        v-for="{ asset: a } in d.rows.filter(
          (r) => r.asset.kind === 'DEPLOYMENT',
        )"
        :value="a.id"
      >
        {{ a.name }}
      </option>
    </select>
    <input v-model.trim="code" placeholder="数字错误码" /><button
      class="primary"
      @click="d.run(() => errors('查询'))"
    >
      查询
    </button>
    <template v-if="d.profile?.writer">
      <textarea v-model="packet" placeholder="Git 导出审核包 JSON" />
      <div class="row">
        <button
          v-for="a in ['候选列表', '提交审核包']"
          @click="d.run(() => errors(a))"
        >
          {{ a }}
        </button>
      </div></template
    >
    <template v-if="Array.isArray(result)"
      ><p v-if="!result.length">暂无候选</p>
      <div v-for="item in result" :key="item.id">
        <pre>{{ item }}</pre>
        <div class="row" v-if="item.decision === 'PENDING'">
          <button
            v-for="ok in [true, false]"
            @click="d.run(() => reviewError(item.id, ok))"
          >
            {{ ok ? "批准" : "拒绝" }}
          </button>
        </div>
      </div></template
    >
    <pre v-else-if="result">{{ result }}</pre>
  </div>
  <template v-if="tab === '历史经验'"
    ><template v-if="d.profile?.writer"
      ><h3>待审核经验 · {{ proposals.length }}</h3>
      <div class="card stack" v-for="p in proposals" :key="p.id">
        <b
          >{{ p.author }} · {{ p.draft.action }} · 基于 v{{
            p.draft.version
          }}</b
        ><small>{{ p.event }}</small>
        <p>原因　{{ p.draft.reason }}</p>
        <template v-if="p.draft.action !== 'REVOKE'"
          ><p>异常　{{ p.draft.errorCode }}</p>
          <p>根因　{{ p.draft.cause }}</p>
          <p>适用条件　{{ p.draft.appliesWhen }}</p>
          <p>处置　{{ p.draft.remedy }}</p>
          <p>验证　{{ p.draft.verification }}</p></template
        >
        <div class="row wrap">
          <button
            class="outline"
            @click="
              d.incident = p.event;
              d.page = '告警事件';
            "
          >
            查看事件</button
          ><span v-if="p.author === d.cred.user">等待他人审批</span>
          <template v-else
            ><button
              v-for="ok in [true, false]"
              :disabled="d.busy"
              @click="d.run(() => decide(p.id, ok))"
            >
              {{ ok ? "批准" : "拒绝" }}
            </button></template
          >
        </div>
      </div></template
    >
    <p>最近 100 条已确认或纠正的非演练经验</p>
    <p v-if="!cases.length">暂无已确认经验</p>
    <div class="card stack" v-for="c in cases" :key="c.id">
      <h3>{{ c.name }} · v{{ c.version }}</h3>
      <p>适用条件　{{ c.applies }}</p>
      <p>根因　{{ c.cause }}</p>
      <p>处理　{{ c.remedy }}</p>
      <p>验证　{{ c.verification }}</p>
      <button
        class="outline"
        @click="
          d.incident = c.id;
          d.page = '告警事件';
        "
      >
        查看原始事件
      </button>
    </div></template
  >
</template>
