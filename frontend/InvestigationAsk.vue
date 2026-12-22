<script setup lang="ts">
import { ref, computed } from "vue";
export type Ask = {
  taskId: string;
  questionId: string;
  revision: number;
  environment: string;
  field: "DEPLOYMENT" | "INCIDENT";
  question: string;
  reason: string;
  expiresAt: string;
  options: { id: string; label: string }[];
};
export type Reply = Pick<Ask, "taskId" | "questionId" | "revision" | "environment"> & {
  action: "select" | "supplement" | "unsure" | "cancel";
  value?: string;
};
const props = defineProps<{ ask: Ask; busy: boolean }>();
const emit = defineEmits<{ answer: [reply: Reply, label: string] }>();
const choice = ref(""), extra = ref("");
const manual = computed(() => !props.ask.options.length || choice.value === "__manual__");
function answer(action: Reply["action"]) {
  if (props.busy) return;
  const { taskId, questionId, revision, environment, options } = props.ask;
  const option = options.find(o => o.id === choice.value);
  const value = action === "supplement" ? extra.value.trim() : action==="select" ? option?.id : undefined;
  if ((action==="select" || action==="supplement") && !value) return;
  const label = action==="cancel" ? "取消调查" : action==="unsure" ? "不确定" :
    action==="supplement" ? value! : option!.label;
  emit("answer", {taskId, questionId, revision, environment, action, value}, label);
}
</script>
<template>
  <fieldset class="investigation" :disabled="busy">
    <legend>{{ ask.question }}</legend>
    <p>{{ ask.reason }}</p>
    <label v-for="item in ask.options" :key="item.id">
      <input type="radio" v-model="choice" :name="ask.questionId" :value="item.id" />
      <span>{{ item.label }}</span>
    </label>
    <label v-if="ask.options.length">
      <input type="radio" v-model="choice" :name="ask.questionId" value="__manual__" />
      其他，手动补充
    </label>
    <input v-if="manual" type="text" v-model="extra" maxlength="128"
      aria-label="补充调查目标" :placeholder="ask.field==='INCIDENT'?'输入完整事件 UUID':'输入服务名或部署 ID'"
      @keydown.enter.prevent="answer('supplement')"/>
    <div class="actions">
      <button class="primary" :disabled="manual ? !extra.trim() : !choice" @click="answer(manual ? 'supplement' : 'select')">继续调查</button>
      <button @click="answer('unsure')">不确定</button>
      <button @click="answer('cancel')">取消调查</button>
    </div>
    <small>{{ ask.environment }} · 有效至 {{ new Date(ask.expiresAt).toLocaleString() }}</small>
  </fieldset>
</template>
<style scoped>
.investigation { min-width: 0; border: 1px solid var(--line); padding: 16px; margin: 16px 0 0; border-radius: 14px; }
legend { font-weight: 600; padding: 0 6px; color: var(--accent); }
p { margin: 0 0 12px; }
label { display: flex; align-items: center; gap: 10px; border-radius: 8px; padding: 10px; cursor: pointer; }
label:hover, label:has(:checked) { background: var(--pale); }
input[type=radio] { width: 16px; height: 16px; flex: none; accent-color: var(--accent); }
input[type=text] { width: 100%; margin-top: 8px; }
.actions { display: flex; flex-wrap: wrap; gap: 8px; margin: 14px 0; }
small { color: var(--muted); }
</style>
