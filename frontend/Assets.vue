<script setup lang="ts">
import { ref, computed, watch } from "vue";
import { RefreshCw, Plus, ArrowUpRight } from "@lucide/vue";
import { useDesk, type Row, type Asset } from "./store";
const d = useDesk(),
  services = d.page === "服务管理";
const kinds: Record<string, string> = {
  SERVICE: "服务",
  HOST: "主机",
  DEPLOYMENT: "部署",
  DEPENDENCY: "依赖",
};
const q = ref(""),
  kind = ref(services ? "SERVICE" : ""),
  editing = ref(false),
  rev = ref(0),
  a = ref<Asset>(),
  aliases = ref(""),
  tab = ref("资源"),
  snapshot = ref(""),
  preview = ref<any>(),
  candidates = ref<any[]>([]);
const items = computed(() => d.rows.map((r) => r.asset));
const visible = computed(() =>
  d.rows.filter(
    ({ asset: x }) =>
      (!kind.value || kind.value === x.kind) &&
      (x.id + " " + x.name).toLowerCase().includes(q.value.toLowerCase()),
  ),
);
const related = computed(() =>
  items.value.filter(
    (x) =>
      [x.host, x.service, x.targetService].includes(a.value?.id) ||
      [a.value?.host, a.value?.service, a.value?.targetService].includes(x.id),
  ),
);
const selectedIds = ref<string[]>([]);
const revisions = ref<{ revision: number; actor: string; asset: Asset }[]>([]);
async function history() {
  const id = a.value!.id;
  const items = await d.request("assets/history/" + id);
  if (a.value?.id === id) revisions.value = items;
}
async function restore(revision: number) {
  const id = a.value!.id;
  if (!confirm("将 " + id + " v" + revision + " 提交为恢复候选？")) return;
  await d.request(
    "assets/history/" + id + "/restore-candidate",
    "POST",
    undefined,
    { revision: String(revision) },
  );
  d.notice = "已提交恢复候选";
}
async function reviewSelection(approve: boolean) {
  const ids = selectedIds.value.filter((id) =>
    candidates.value.some((c) => c.id === id && c.decision === "PENDING"),
  );
  if (
    !ids.length ||
    !confirm(
      (approve ? "批准" : "拒绝") + d.env + " 的 " + ids.length + " 项候选？",
    )
  )
    return;
  await d.request("assets/candidates/review-batch", "POST", ids, {
    approve: String(approve),
  });
  selectedIds.value = [];
  candidates.value = await d.request("assets/candidates");
  await d.refresh();
}
function select(row?: Row, edit = false) {
  revisions.value = [];
  a.value = row
    ? JSON.parse(JSON.stringify(row.asset))
    : { id: "", name: "", kind: kind.value || "SERVICE", active: true };
  rev.value = row?.revision || 0;
  aliases.value = a.value?.aliases?.join(", ") || "";
  editing.value = edit;
  if (edit && a.value) {
    a.value.prometheus ??= { job: "", instance: "" };
    a.value.loki ??= { job: "", instance: "", serviceName: "" };
  }
}
watch(
  visible,
  (rows) => {
    const row = rows.find((r) => r.asset.id === d.selected) || rows[0];
    if (row) select(row);
    else a.value = undefined;
  },
  { immediate: true },
);
watch(snapshot, () => (preview.value = undefined));
async function save(candidate: boolean) {
  const x = a.value!;
  const asset: Asset = {
    id: x.id,
    kind: x.kind,
    name: x.name,
    active: x.active,
  };
  if (x.kind === "SERVICE")
    asset.aliases = aliases.value
      .split(",")
      .map((s) => s.trim())
      .filter(Boolean);
  if (x.kind === "DEPENDENCY" || x.kind === "DEPLOYMENT")
    asset.service = x.service;
  if (x.kind === "DEPENDENCY") asset.targetService = x.targetService;
  if (x.kind === "DEPLOYMENT") {
    asset.host = x.host;
    for (const key of ["prometheus", "loki"] as const)
      if (Object.values(x[key]!).some(Boolean)) asset[key] = x[key];
  }
  if (
    !confirm(d.env + " / " + x.id + (candidate ? " 提交审核？" : " 保存变更？"))
  )
    return;
  if (candidate)
    await d.request("assets/candidates", "POST", {
      asset,
      expected: rev.value,
      source: "manifest:workspace",
    });
  else await d.request("assets", "PUT", asset, { expected: String(rev.value) });
  d.notice = candidate ? "已提交审核" : "已保存";
  d.selected = x.id;
  await d.refresh();
}
async function review(id: string, approve: boolean) {
  if (!confirm((approve ? "批准" : "拒绝") + "该候选？")) return;
  await d.request("assets/candidates/" + id + "/review", "POST", undefined, {
    approve: String(approve),
  });
  candidates.value = await d.request("assets/candidates");
  await d.refresh();
}
async function batch() {
  const changes = preview.value.changes;
  if (changes.some((c: any) => c.status === "CONFLICT"))
    throw Error("请先解决冲突");
  const drafts = changes
    .filter((c: any) => ["CREATE", "UPDATE"].includes(c.status))
    .map((c: any) => c.draft);
  if (!drafts.length) throw Error("没有可提交的变更");
  if (confirm("提交 " + drafts.length + " 条候选？")) {
    await d.request("assets/candidates/batch", "POST", drafts);
    snapshot.value = "";
    d.notice = "已提交审核";
  }
}
</script>
<template>
  <div class="row wrap">
    <h2>{{ services ? "服务目录" : "资产清单" }}</h2>
    <span class="grow" />
    <template v-if="d.profile?.writer && !services"
      ><button
        v-for="t in ['资源', '导入', '审核']"
        :class="{ active: tab === t }"
        @click="
          tab = t;
          if (t === '审核')
            d.run(async () => {
              candidates = await d.request('assets/candidates');
            });
        "
      >
        {{ t }}
      </button></template
    >
    <button aria-label="刷新资产" @click="d.run(d.refresh)">
      <RefreshCw />
    </button>
    <button
      class="primary"
      v-if="d.profile?.writer"
      @click="
        tab = '资源';
        select(undefined, true);
      "
    >
      <Plus />新增
    </button>
  </div>
  <div v-if="tab === '资源'" class="split">
    <div class="card">
      <div class="row">
        <input v-model="q" placeholder="搜索名称或 ID" /><select
          v-if="!services"
          v-model="kind"
        >
          <option value="">全部类型</option>
          <option v-for="(name, k) in kinds" :value="k">{{ name }}</option>
        </select>
      </div>
      <p v-if="!visible.length">暂无匹配记录</p>
      <button
        class="entry"
        v-for="r in visible"
        :key="r.asset.id"
        :class="{ active: a?.id === r.asset.id }"
        @click="
          d.selected = r.asset.id;
          select(r);
        "
      >
        <span
          >{{ r.asset.name }}<small>{{ r.asset.id }}</small></span
        ><span class="grow" />{{ kinds[r.asset.kind] }}
      </button>
    </div>
    <div class="card stack" v-if="a && !editing">
      <div class="row wrap">
        <h2>{{ a.name }}</h2>
        <span class="tag">{{ a.active ? "已启用" : "已停用" }}</span>
      </div>
      <p>{{ a.id }} · {{ kinds[a.kind] }} · 资产版本 v{{ rev }}</p>
      <div v-if="a.aliases?.length">别名　{{ a.aliases.join("、") }}</div>
      <div v-if="a.kind === 'DEPENDENCY'">
        {{ a.service }} → {{ a.targetService }}
      </div>
      <div v-if="a.kind === 'DEPLOYMENT'">
        <p>
          Prometheus　{{ a.prometheus?.job || "未绑定" }}
          {{ a.prometheus?.instance }}
        </p>
        <p>
          Loki　{{ a.loki?.job || "未绑定" }} {{ a.loki?.instance }}
          {{ a.loki?.serviceName }}
        </p>
      </div>
      <div class="row wrap">
        <button
          class="primary"
          @click="
            d.ask(
              kinds[a!.kind] + ' ' + a!.name + ' (' + a!.id + ')',
              '请帮我排查当前异常',
            )
          "
        >
          AI 调查 <ArrowUpRight />
        </button>
        <button class="outline" @click="d.page = '依赖拓扑'">依赖拓扑</button>
        <button
          v-if="d.profile?.writer"
          @click="select({ asset: a!, revision: rev }, true)"
        >
          编辑
        </button>
      </div>
      <button v-if="d.profile?.writer" class="outline" @click="d.run(history)">
        资产历史
      </button>
      <details v-for="v in revisions" :key="v.revision">
        <summary>v{{ v.revision }} · {{ v.actor }}</summary>
        <pre>{{ v.asset }}</pre>
        <button @click="d.run(() => restore(v.revision))">提交恢复候选</button>
      </details>
      <h3>关联资产</h3>
      <button
        class="entry"
        v-for="x in related"
        @click="
          d.open(x.id);
          q = '';
          kind = '';
          select(d.current);
        "
      >
        {{ x.name }} · {{ kinds[x.kind] }} <ArrowUpRight />
      </button>
      <p v-if="!related.length">暂无直接关联</p>
    </div>
    <form
      v-if="a && editing"
      class="card stack"
      @submit.prevent="d.run(() => save(false))"
    >
      <label
        >类型<select v-model="a.kind" :disabled="!!rev || services">
          <option v-for="(name, k) in kinds" :value="k">{{ name }}</option>
        </select></label
      >
      <label
        >资产 ID<input
          v-model.trim="a.id"
          :disabled="!!rev"
          required
          pattern="[a-zA-Z0-9_.\-]{1,64}" /></label
      ><label>名称<input required v-model.trim="a.name" /></label>
      <label><input type="checkbox" v-model="a.active" />启用</label>
      <label v-if="a.kind === 'SERVICE'"
        >别名（逗号分隔）<input v-model="aliases"
      /></label>
      <label v-if="['DEPLOYMENT', 'DEPENDENCY'].includes(a.kind)"
        >所属服务<select v-model="a.service" required>
          <option
            v-for="x in items.filter((x) => x.kind === 'SERVICE')"
            :value="x.id"
          >
            {{ x.name }}
          </option>
        </select></label
      >
      <label v-if="a.kind === 'DEPENDENCY'"
        >目标服务<select v-model="a.targetService" required>
          <option
            v-for="x in items.filter((x) => x.kind === 'SERVICE')"
            :value="x.id"
          >
            {{ x.name }}
          </option>
        </select></label
      >
      <template v-if="a.kind === 'DEPLOYMENT' && a.prometheus && a.loki">
        <label
          >主机<select v-model="a.host" required>
            <option
              v-for="x in items.filter((x) => x.kind === 'HOST')"
              :value="x.id"
            >
              {{ x.name }}
            </option>
          </select></label
        >
        <label
          >Prometheus<input
            v-model.trim="a.prometheus.job"
            placeholder="job" /><input
            v-model.trim="a.prometheus.instance"
            placeholder="instance"
        /></label>
        <label
          >Loki<input v-model.trim="a.loki.job" placeholder="job" /><input
            v-model.trim="a.loki.instance"
            placeholder="instance" /><input
            v-model.trim="a.loki.serviceName"
            placeholder="serviceName"
        /></label>
      </template>
      <div class="row wrap">
        <button class="primary" :disabled="d.busy">保存</button
        ><button type="button" @click="d.run(() => save(true))">提交审核</button
        ><button
          type="button"
          @click="
            a = undefined;
            editing = false;
          "
        >
          取消
        </button>
      </div>
    </form>
  </div>
  <div class="card stack" v-if="tab === '导入'">
    <textarea v-model="snapshot" placeholder="粘贴资产快照 JSON" /><button
      @click="
        d.run(async () => {
          preview = await d.request(
            'assets/imports/preview',
            'POST',
            JSON.parse(snapshot),
          );
        })
      "
    >
      预览变更
    </button>
    <pre v-if="preview">{{ preview }}</pre>
    <button class="primary" v-if="preview" @click="d.run(batch)">
      提交候选
    </button>
  </div>
  <template v-if="tab === '审核'"
    ><p v-if="!candidates.length">暂无候选</p>
    <div class="row" v-if="selectedIds.length">
      <button
        v-for="ok in [true, false]"
        @click="d.run(() => reviewSelection(ok))"
      >
        批量{{ ok ? "批准" : "拒绝" }} ({{ selectedIds.length }})
      </button>
    </div>
    <div class="card" v-for="c in candidates" :key="c.id">
      <input
        aria-label="选择候选"
        type="checkbox"
        v-if="c.decision === 'PENDING'"
        v-model="selectedIds"
        :value="c.id"
      />
      <b>{{ c.actor }} · {{ c.source }} · {{ c.decision }}</b>
      <pre>{{ c.asset }}</pre>
      <div class="row" v-if="c.decision === 'PENDING'">
        <button
          v-for="ok in [true, false]"
          @click="d.run(() => review(c.id, ok))"
        >
          {{ ok ? "批准" : "拒绝" }}
        </button>
      </div>
    </div></template
  >
</template>
