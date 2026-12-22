<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount } from "vue";
import { useDesk } from "./store";
import { init, use } from "echarts/core";
import { GraphChart } from "echarts/charts";
import { CanvasRenderer } from "echarts/renderers";
use([GraphChart, CanvasRenderer]);
const d = useDesk(),
  el = ref<HTMLElement>();
const services = d.rows
  .map((x) => x.asset)
  .filter((a) => a.kind === "SERVICE" && a.active);
const ids = new Set(services.map((a) => a.id));
const edges = d.rows
  .map((x) => x.asset)
  .filter(
    (a) =>
      a.active &&
      a.kind === "DEPENDENCY" &&
      ids.has(a.service!) &&
      ids.has(a.targetService!),
  );
let dispose: () => void;
onMounted(() => {
  if (!el.value) return;
  const graph = init(el.value);
  const observer = new ResizeObserver(() => graph.resize());
  observer.observe(el.value);
  graph.setOption({
    series: [
      {
        type: "graph",
        layout: "circular",
        roam: true,
        draggable: true,
        symbolSize: 34,
        label: { show: true, position: "bottom", fontSize: 14 },
        edgeSymbol: ["none", "arrow"],
        edgeSymbolSize: 10,
        lineStyle: {
          width: 2,
          color: "#769991",
          opacity: 0.9,
          curveness: 0.12,
        },
        emphasis: { focus: "adjacency" },
        data: services.map((a) => ({
          id: a.id,
          name: a.name,
          itemStyle: { color: a.id === d.selected ? "#df8126" : "#087e73" },
        })),
        links: edges.map((a) => ({
          source: a.service,
          target: a.targetService,
        })),
      },
    ],
  });
  graph.on("click", (p) => {
    if (p.dataType === "node") d.open((p.data as { id: string }).id);
  });
  dispose = () => {
    observer.disconnect();
    graph.dispose();
  };
});
onBeforeUnmount(() => dispose?.());
</script>
<template>
  <h2>服务依赖拓扑</h2>
  <p>
    {{ services.length }} 个启用服务 · {{ edges.length }} 条直接依赖 ·
    箭头指向下游，点击节点查看资产
  </p>
  <div class="card graph" v-if="services.length" ref="el"></div>
  <p v-else>当前环境没有启用的服务</p>
  <div class="row wrap">
    <button class="outline" v-for="a in services" @click="d.open(a.id)">
      {{ a.name }}
    </button>
  </div>
</template>
