<script setup lang="ts">
import { ref, computed, onMounted } from "vue";
import { useDesk, type Incident } from "./store";
const d = useDesk(),
  rows = ref<Incident[]>([]),
  q = ref(""),
  detail = ref<{
    report?: string;
    related?: { id: string; alert_name: string }[];
    review: string;
    steps: {
      attempt: number;
      round: number;
      at: string;
      stage: string;
      outcome: string;
      elapsed: number;
    }[];
  }>(),
  current = ref<Incident>();
const visible = computed(() =>
  rows.value.filter((x) =>
    (x.alert_name + " " + x.service + " " + x.id)
      .toLowerCase()
      .includes(q.value.toLowerCase()),
  ),
);
async function show(x: Incident) {
  current.value = x;
  d.incident = x.id;
  detail.value = undefined;
  detail.value = await d.request("workspace/events/" + x.id);
}
async function jump(id: string) {
  let event = rows.value.find((x) => x.id === id);
  if (!event) event = await d.request("workspace/events/" + id + "/summary");
  if (event) await show(event);
}
async function load() {
  rows.value = await d.request("workspace/events");
  if (d.incident) await jump(d.incident);
  else if (rows.value.length) await show(rows.value[0]);
  else current.value = undefined;
}
onMounted(() => d.run(load));
</script>
<template>
  <div class="row">
    <h2>近期告警</h2>
    <span class="grow" /><button class="outline" @click="d.run(load)">
      刷新
    </button>
  </div>
  <div class="split">
    <div class="card">
      <input placeholder="搜索最近 200 条事件" v-model="q" />
      <p v-if="!visible.length">暂无匹配告警</p>
      <button
        class="entry"
        v-for="x in visible"
        :key="x.id"
        :class="{ active: x.id === current?.id }"
        @click="d.run(() => show(x))"
      >
        <span
          >{{ x.alert_name
          }}<small
            >{{ x.service }} ·
            {{ new Date(x.starts_at).toLocaleString() }}</small
          ></span
        ><span class="grow" /><span
          :class="x.status === 'resolved' ? 'tag' : 'danger'"
          >{{ x.status === "resolved" ? "恢复" : "告警" }}</span
        >
      </button>
    </div>
    <div class="card stack" v-if="current">
      <h3>{{ current.alert_name }} {{ current.drill ? "· 演练" : "" }}</h3>
      <small>{{ current.id }}</small>
      <p>
        分析状态 {{ current.analysis_status }} · 重复计数
        {{ current.repeat_count }}
      </p>
      <button
        class="primary"
        @click="d.ask('事件 ' + current!.id, '请复盘这个事件 ' + current!.id)"
      >
        继续调查
      </button>
      <template v-if="detail"
        ><h3>事件复盘</h3>
        <pre>{{ detail.review }}</pre>
        <h3>模型分析报告</h3>
        <pre v-if="detail.report">{{ detail.report }}</pre>
        <p v-else>暂无成功分析报告</p>
        <template v-if="detail.related?.length"
          ><h3>同一事件的其他告警</h3>
          <button
            class="outline"
            v-for="r in detail.related"
            :key="r.id"
            @click="d.run(() => jump(r.id))"
          >
            {{ r.alert_name }} · {{ r.id.slice(0, 8) }}
          </button></template
        >
        <h3>取证时间线 · {{ detail.steps.length }} 步</h3>
        <p v-if="!detail.steps.length">暂无取证步骤</p>
        <div class="step" v-for="s in detail.steps">
          <small v-if="s.attempt"
            >尝试 {{ s.attempt }} · 轮次 {{ s.round }}</small
          >{{ s.stage }} · {{ s.outcome
          }}<small
            >{{ new Date(s.at).toLocaleString() }} · {{ s.elapsed }} ms</small
          >
        </div></template
      >
    </div>
  </div>
</template>
