<script setup lang="ts">
import { ref } from "vue";
import { useDesk } from "./store";
const d = useDesk();
type Rights = {
  enabled: boolean;
  writer: boolean;
  investigate: boolean;
  environments: string[];
};
type Account = {
  actor: string;
  ceiling: Rights;
  policy: { revision: number; value: Rights };
};
type Settings = {
  providers: { name: string; model: string; local: boolean }[];
  policy?: { revision: number; value: { cloud: string; report: string } };
};
const users = ref<Account[]>([]),
  settings = ref<Settings>();
async function load() {
  users.value = await d.request("assets/users");
  settings.value = await d.request("workspace/models");
}
async function save(account?: Account) {
  if (
    !confirm(
      account
        ? "更新 " + account.actor + " 在全部环境的权限？"
        : "更改所有环境后续告警的首选模型？",
    )
  )
    return;
  if (account)
    await d.request(
      "assets/users/" + encodeURIComponent(account.actor),
      "PUT",
      account.policy,
    );
  else await d.request("workspace/models", "PUT", settings.value!.policy);
  await load();
  d.notice = "设置已生效";
}
</script>
<template>
  <section class="card stack">
    <div class="row wrap">
      <h3>全局管理</h3>
      <button class="outline" @click="d.run(load)">加载管理配置</button>
    </div>
    <template v-if="settings">
      <h3>告警模型优先级</h3>
      <p>
        仅调整首选顺序，失败时仍会回退。供应商地址、模型名和密钥由部署配置提供。本地模型只生成简报。
      </p>
      <template v-if="settings.policy">
        <label v-for="key in ['cloud', 'report'] as const" :key="key"
          >{{ key === "cloud" ? "自主调查" : "独立报告" }}
          <select v-model="settings.policy.value[key]">
            <option value="">部署默认顺序</option>
            <option
              v-for="p in settings.providers.filter(
                (x) => key === 'report' || !x.local,
              )"
              :value="p.name"
              :key="p.name"
            >
              {{ p.name }} · {{ p.model }}
            </option>
          </select></label
        >
        <button class="primary" :disabled="d.busy" @click="d.run(() => save())">
          保存模型优先级
        </button></template
      >
      <p v-else>此实例未开启供应商容灾。</p>
      <h3>账号与授权</h3>
      <p>
        仅管理已配置账号，权限不能超过部署授权上限。保存后会重新加载全部设置。
      </p>
      <div class="card stack" v-for="u in users" :key="u.actor">
        <b>{{ u.actor }} · v{{ u.policy.revision }}</b>
        <div class="row wrap">
          <label
            ><input
              type="checkbox"
              v-model="u.policy.value.enabled"
            />启用账号</label
          >
          <label
            ><input
              type="checkbox"
              :disabled="!u.ceiling.writer"
              v-model="u.policy.value.writer"
            />资产写入与审核</label
          >
          <label
            ><input
              type="checkbox"
              :disabled="!u.ceiling.investigate"
              v-model="u.policy.value.investigate"
            />现场调查</label
          >
        </div>
        <div class="row wrap">
          环境<label v-for="e in u.ceiling.environments"
            ><input
              type="checkbox"
              v-model="u.policy.value.environments"
              :value="e"
            />{{ e }}</label
          >
        </div>
        <button
          class="outline"
          :disabled="d.busy"
          @click="d.run(() => save(u))"
        >
          保存 {{ u.actor }} 的权限
        </button>
      </div></template
    >
  </section>
</template>
