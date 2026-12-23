import { chromium } from "playwright";
import { preview } from "vite";
import assert from "node:assert/strict";
const server = await preview({
  preview: { host: "127.0.0.1", port: 4179, strictPort: true },
});
const browser = await chromium.launch({
  channel: process.env.CHROME_CHANNEL || "chrome",
});
try {
  const page = await browser.newPage();
  page.setDefaultTimeout(5000);
  let releaseCatalog;
  const catalogGate = new Promise((resolve) => { releaseCatalog = resolve; });
  const errors = [],
    calls = [];
  page.on("pageerror", (e) => errors.push(e.message));
  await page.route("**/api/**", async (route) => {
    const req = route.request(),
      url = new URL(req.url()),
      path = url.pathname.slice(5);
    calls.push([path, req.postData(), url.search]);
    if (path === "assets/profile")
      return route.fulfill({
        json: {
          writer: true,
          investigate: false,
          environments: ["dev", "lab"],
          model: "sample",
        },
      });
    assert.equal(req.headers()["x-asset-token"], "test-token");
    if (path === "chat_stream")
      assert.equal(req.headers()["x-asset-environment"], "dev");
    if (path === "chat_stream")
      return route.fulfill({
        contentType: "text/event-stream",
        body: 'data: {"type":"session","data":"x"}\r\n\r\ndata: {"type":"content","data":"流式成功<img src=x>"}\n\ndata: {"type":"report","data":{"path":["快速查询","模型归纳"],"rounds":1,"models":2,"tools":1,"elapsedMs":800,"tokens":300,"facts":[{"tool":"ASSET","target":"dev","text":"证据文本<img src=x>"}]}}\n\ndata: {"type":"steps","data":["MODEL@3","LOKI@42"]}\n\ndata: {"type":"done"}\n\n',
      });
    if (path === "chat")
      return route.fulfill({
        json: { data: { success: true, answer: "普通成功", report: {path:["ReAct 探索"],rounds:2,models:3,tools:1,elapsedMs:920,tokens:350,facts:[{tool:"TOPOLOGY",target:"dev",text:"缓存依赖"}]} } },
      });
    const env = url.searchParams.get("env");
    assert.ok(["dev", "lab"].includes(env));
    const assets = [
      { id: "svc", kind: "SERVICE", name: env + "应用" },
      { id: "cache", kind: "SERVICE", name: "缓存" },
      {
        id: "link",
        kind: "DEPENDENCY",
        name: "访问缓存",
        service: "svc",
        targetService: "cache",
      },
    ];
    if (path === "assets" && req.method() === "PUT")
      return route.fulfill({ json: 2 });
    if (path === "assets")
      return route.fulfill({
        json: Object.fromEntries(
          assets.map((a) => [
            a.id,
            { revision: 1, asset: { ...a, active: true } },
          ]),
        ),
      });
    if (path === "workspace/events")
      return route.fulfill({
        json: [
          {
            id: "e1",
            alert_name: "高延迟",
            status: "resolved",
            starts_at: "2026-01-01",
          },
        ],
      });
    if (path === "workspace/events/e1")
      return route.fulfill({
        json: {
          report: "已脱敏分析",
          review: "已恢复",
          steps: [{ at: "2026-01-01", stage: "取证完成", elapsed: 120 }],
        },
      });
    if (path === "workspace/events/e1/knowledge")
      return route.fulfill({ json: {} });
    if (path === "workspace/proposals") return route.fulfill({ json: [] });
    if (path === "workspace/experience")
      return route.fulfill({
        json: [{ id: "e1", name: "案例", version: 2, cause: "缓存故障" }],
      });
    if (path === "assets/history/cache")
      return route.fulfill({
        json: [{ revision: 1, actor: "editor", asset: { id: "cache" } }],
      });
    if (path === "manuals") {
      await catalogGate;
      return route.fulfill({
        json: [{ id: "manual", activeVersion: 1, generation: 1 }],
      });
    }
    if (path === "manuals/manual/versions")
      return route.fulfill({ json: [{ version: 1, title: "手册" }] });
    if (path === "manuals/manual/versions/1")
      return route.fulfill({ json: { title: "手册", markdown: "正文" } });
    errors.push(path);
    await route.abort();
  });
  const click = (name) =>
    page.getByRole("button", { name, exact: true }).first().click();
  const see = (s) => page.getByText(s, { exact: false }).first().waitFor();
  await page.goto("http://127.0.0.1:4179");
  await see("今天想排查什么");
  await page.screenshot({ path: "../target/workbench.png" });
  await click("系统设置");
  for (const [k, v] of [
    ["API Key", "key"],
    ["资产账号", "reader"],
    ["资产令牌", "test-token"],
  ])
    await page.getByLabel(k).fill(v);
  await click("连接工作台");
  await page.getByLabel("切换环境").waitFor();
  await click("系统设置");
  await click("启用并恢复本地历史");
  await see("停用并删除本地历史");
  await page.getByLabel("通用对话模型参数").selectOption("precise");
  await click("服务管理");
  await see("dev应用");
  await click("AI 调查");
  await click("发送");
  await see("流式成功");
  assert.equal(JSON.parse(calls.find(c=>c[0]==="chat_stream")[1]).hybrid,true);
  assert.equal(await page.locator(".fact pre").isVisible(), false);
  await page.locator(".evidence summary").click();
  await see("证据文本");
  assert.equal(await page.locator(".fact img").count(),0);
  await page.locator(".calls summary").click();
  await see("LOKI");
  assert.equal(
    JSON.parse(calls.find((c) => c[0] === "chat_stream")[1]).preset,
    "precise",
  );
  assert.equal(await page.locator("article img").count(), 0);
  assert.match(calls.find((c) => c[0] === "chat_stream")[1], /dev应用/);
  await page.getByLabel("会话模式").selectOption("chat");
  await page.locator(".compose textarea").fill("测试");
  await click("发送");
  await see("普通成功");
  await page.locator(".evidence summary").last().click();
  await see("缓存依赖");
  await click("告警事件");
  await see("取证完成");
  await see("已脱敏分析");
  await click("继续调查");
  await see("事件 e1");
  await click("依赖拓扑");
  await page.locator("canvas").waitFor();
  await click("缓存");
  await see("资产版本");
  await click("资产历史");
  await see("editor");
  await click("编辑");
  page.once("dialog", (x) => x.accept());
  await click("保存");
  await see("已保存");
  assert.ok(
    calls.some((c) => c[0] === "assets" && c[2].includes("expected=1")),
  );
  await click("知识中心");
  const historyTab = page.getByRole("button", { name: "历史经验", exact: true });
  await historyTab.waitFor();
  assert.ok(await historyTab.isDisabled());
  const openHistory = click("历史经验");
  releaseCatalog();
  await openHistory;
  await see("缓存故障");
  assert.equal(calls.filter(([path]) => path === "workspace/proposals").length, 1);
  await click("手册");
  await page.getByText("manual").click();
  await page.waitForFunction(
    () => document.querySelector(".editor")?.value === "正文",
  );
  await click("历史经验");
  await see("缓存故障");
  const data = await page.evaluate(() => JSON.stringify(localStorage));
  assert.match(data, /argus.history/);
  assert.doesNotMatch(data, /test-token|普通成功|dev应用/);
  await page.getByLabel("切换环境").selectOption("lab");
  await see("本次连接暂无会话");
  await click("服务管理");
  await see("lab应用");
  assert.equal(await page.getByText("dev应用").count(), 0);
  await page.getByLabel("切换环境").selectOption("dev");
  await click("系统设置");
  await click("启用并恢复本地历史");
  await see("停用并删除本地历史");
  await page.locator(".history .cut").first().click();
  await see("普通成功");
  await page.setViewportSize({ width: 390, height: 844 });
  await click("菜单");
  await click("智能助手");
  assert.ok(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= innerWidth,
    ),
  );
  assert.deepEqual(errors, []);
  console.log("PASS workspace browser flows");
} finally {
  await browser.close();
  await server.close();
}
