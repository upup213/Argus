import { defineStore } from "pinia";
import { ref, computed } from "vue";
export type Asset = {
  id: string;
  name: string;
  kind: string;
  active: boolean;
  aliases?: string[];
  host?: string;
  service?: string;
  targetService?: string;
  prometheus?: Labels;
  loki?: Labels;
};
type Labels = { job: string; instance: string; serviceName?: string };
export type Row = { asset: Asset; revision: number };
export type Incident = {
  id: string;
  alert_name: string;
  starts_at: string;
  status: string;
  service: string;
  analysis_status: string;
  repeat_count: number;
  drill: boolean;
};
type Profile = {
  admin?: boolean;
  environments: string[];
  writer: boolean;
  investigate: boolean;
  model: string;
};
export type Credentials = { key: string; user: string; token: string };
export const empty = () => ({ key: "", user: "", token: "" });
export function headers(c: Credentials) {
  const h = new Headers();
  if (c.key) h.set("X-API-Key", c.key);
  if (c.user && c.token) {
    h.set("X-Asset-User", c.user);
    h.set("X-Asset-Token", c.token);
  }
  return h;
}
export async function check(r: Response) {
  if (!r.ok)
    throw Error(
      (
        {
          401: "API Key 无效",
          403: "没有访问权限，请检查身份和环境",
          404: "未找到记录或接口未启用",
          409: "版本冲突，请刷新后重试",
          400: "参数不合法，请检查输入",
        } as Record<number, string>
      )[r.status] || "请求失败 HTTP " + r.status,
    );
  return r;
}
export const useDesk = defineStore("desk", () => {
  const preset = ref("standard");
  const page = ref("智能助手"),
    env = ref(""),
    cred = ref(empty()),
    profile = ref<Profile>(),
    epoch = ref(0),
    notice = ref(""),
    busy = ref(false);
  const rows = ref<Row[]>([]),
    selected = ref(""),
    incident = ref(""),
    focus = ref(""),
    prompt = ref(""),
    serial = ref(0);
  const current = computed(() =>
    rows.value.find((r) => r.asset.id === selected.value),
  );
  let scope = new AbortController();
  function reset(c = empty(), p?: Profile, e = "") {
    scope.abort();
    preset.value = "standard";
    scope = new AbortController();
    epoch.value++;
    cred.value = c;
    profile.value = p;
    env.value = e;
    rows.value = [];
    selected.value =
      incident.value =
      focus.value =
      prompt.value =
      notice.value =
        "";
    busy.value = false;
    page.value = "智能助手";
  }
  async function request(
    path: string,
    method = "GET",
    body?: unknown,
    params: Record<string, string> = {},
  ) {
    if (!env.value) throw Error("请先在系统设置中连接资产账号");
    const h = headers(cred.value);
    if (body !== undefined) h.set("Content-Type", "application/json");
    const r = await check(
      await fetch(
        "/api/" +
          path +
          "?" +
          new URLSearchParams({ ...params, env: env.value }),
        {
          headers: h,
          method,
          body: JSON.stringify(body),
          signal: scope.signal,
          cache: "no-store",
        },
      ),
    );
    const t = await r.text();
    return t ? JSON.parse(t) : null;
  }
  async function run(fn: () => Promise<void>) {
    if (busy.value) return;
    const id = epoch.value;
    busy.value = true;
    notice.value = "";
    try {
      await fn();
    } catch (e) {
      if (id === epoch.value) notice.value = (e as Error).message;
    } finally {
      if (id === epoch.value) busy.value = false;
    }
  }
  async function refresh() {
    rows.value = Object.values(await request("assets"));
  }
  function open(id: string) {
    selected.value = id;
    page.value = "资产中心";
  }
  function ask(context = "", question = "") {
    focus.value = context;
    prompt.value = question;
    serial.value++;
    page.value = "智能助手";
  }
  return {
    preset,
    page,
    env,
    cred,
    profile,
    epoch,
    notice,
    busy,
    rows,
    selected,
    incident,
    current,
    focus,
    prompt,
    serial,
    reset,
    request,
    run,
    refresh,
    open,
    ask,
  };
});
