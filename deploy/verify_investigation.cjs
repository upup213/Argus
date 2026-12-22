const { chromium } = require("../frontend/node_modules/playwright");
(async () => {
  if (process.env.ARGUS_ISOLATED_FIXTURE !== "true")
    throw Error("Use only on the isolated synthetic fixture");
  const pipe = require("node:readline")
    .createInterface({ input: process.stdin })
    [Symbol.asyncIterator]();
  const [key, users] = JSON.parse((await pipe.next()).value);
  if (!/^[0-9]{1,5}$/.test(process.argv[2]) || Number(process.argv[2]) > 65535)
    throw Error("Invalid forwarded port");
  const browser = await chromium.launch({ channel: "chrome" });
  const page = await browser.newPage();
  const click = (name) =>
    page.getByRole("button", { name, exact: true }).first().click();
  const see = (t) => page.getByText(t, { exact: false }).first().waitFor();
  page.setDefaultTimeout(25000);
  let stage = "start";
  page.on("dialog", (x) => x.accept());
  async function login(actor) {
    await page.goto("http://127.0.0.1:" + process.argv[2]);
    await click("系统设置");
    for (const [k, v] of [
      ["API Key", key],
      ["资产账号", actor],
      ["资产令牌", users[actor]],
    ])
      await page.getByLabel(k).fill(v);
    await click("连接工作台");
    await page.getByLabel("切换环境").waitFor();
  }
  const assert = require("node:assert/strict");
  page.setDefaultTimeout(75000);
  const results = [],
    replies = [];
  page.on("request", (r) => {
    if (/\/api\/chat(_stream)?$/.test(r.url()) && r.postDataJSON().reply)
      replies.push(r.postDataJSON().reply);
  });
  async function received(check) {
    for (let i = 0; i < 80; i++) {
      if (check()) return;
      await page.waitForTimeout(50);
    }
    assert.ok(check(), "missing matching response");
  }
  await page.exposeFunction("recordInvestigation", (body) => {
    results.push({
      id: body.taskId || body.task || body.ask?.taskId,
      ask: body.ask,
      steps: body.steps || [],
    });
  });
  // Capture a copy before the UI releases its reader at done.
  await page.addInitScript(() => {
    const original = window.fetch;
    window.fetch = async (...args) => {
      const r = await original(...args);
      if (/\/api\/chat(_stream)?$/.test(r.url)) {
        r.clone()
          .text()
          .then((raw) => {
            const body = r.url.endsWith("chat")
              ? JSON.parse(raw).data
              : Object.fromEntries(
                  raw
                    .split("\n")
                    .filter((l) => l.startsWith("data:"))
                    .map((l) => JSON.parse(l.slice(5)))
                    .map((x) => [x.type, x.data]),
                );
            window.recordInvestigation(body);
          });
      }
      return r;
    };
  });
  async function send(text) {
    await page.locator(".compose textarea").fill(text);
    await click("发送");
    await page.getByRole("button", { name: "发送", exact: true }).waitFor();
  }
  const card = page.locator(".investigation");
  async function start(mode) {
    await click("新建对话");
    await page.getByLabel("会话模式").selectOption(mode);
    await send("秒杀系统部署在哪？");
    await see("seckill-01");
    await send("帮我查这次连接超时的原因");
    if (process.argv[3] === "single") {
      await see("只读调查");
      assert.equal(await card.count(), 0);
      await assertEvidence();
      return;
    }
    await card.waitFor();
    assert.match(await card.innerText(), /这次想调查哪起事件/);
    assert.doesNotMatch(await card.innerText(), /根因|工具|解释|关联/);
    assert.equal(await card.locator("input[type=radio]").count(), 3);
  }
  async function assertEvidence() {
    await page.locator(".calls summary").last().click();
    const s = await page.locator(".calls").last().innerText();
    for (const entry of ["PLANNER", "EXECUTOR", "PROMETHEUS", "LOKI"])
      assert.ok(s.includes(entry), entry);
    assert.doesNotMatch(
      await page.locator(".markdown").last().innerText(),
      /请判断|选择工具|请确认|[？?]/,
    );
  }
  try {
    await login("alice");
    await click("系统设置");
    await click("启用并恢复本地历史");
    await see("停用并删除本地历史");
    for (const mode of ["chat", "chat_stream"]) {
      if (process.argv[3] === "registry") {
        stage = mode + " registry";
        await click("新建对话");
        await page.getByLabel("会话模式").selectOption(mode);
        await send("Redis 部署在哪？");
        await see("deployment-redis-01");
        await send("把旧实例停用");
        const box = page.locator(".disable-card").last();
        assert.match(await box.innerText(), /deployment-redis-01/);
        await click("取消停用");
        await see("已取消，资产登记未变更");
        const id = mode === "chat" ? "ui-old-chat" : "ui-old-stream";
        await send("停用部署 ID " + id + " 的资产登记");
        await see("停用资产登记 · " + id);
        assert.match(await box.innerText(), /剩余 .* 个有效实例/);
        await click("确认停用登记");
        await see("已停用 verified-51/" + id);
        assert.equal(await box.getByRole("button").count(), 0);
        console.log(stage, "previous cancel, named confirmation PASS");
        continue;
      }
      stage = mode + " target";
      await start(mode);
      if (process.argv[3] === "single") {
        console.log(stage, "no ask live PASS");
        continue;
      }
      stage = mode + " resume";
      await received(() => results.at(-1)?.ask);
      const ask = results.at(-1).ask;
      assert.equal(ask.field, "INCIDENT");
      if (mode === "chat_stream") {
        await login("alice");
        await click("系统设置");
        await click("启用并恢复本地历史");
        await see("停用并删除本地历史");
        await page.locator(".history .cut").first().click();
        await card.waitFor();
        await card.getByText("其他，手动补充").click();
        await page.getByLabel("补充调查目标").fill(ask.options[0].id);
      } else await card.locator("input").first().check();
      await card.getByRole("button", { name: "继续调查" }).evaluate((el) => {
        el.click();
        el.click();
      });
      await see(ask.options[0].id);
      await page.getByRole("button", { name: "发送", exact: true }).waitFor();
      await assertEvidence();
      assert.equal(await card.count(), 0);
      assert.equal(replies.filter((x) => x.taskId === ask.taskId).length, 1);
      await received(() => results.some((x) => x.id === ask.taskId && !x.ask));
      assert.equal(results.at(-1).id, ask.taskId);
      assert.equal(
        results.filter((x) => x.id === ask.taskId && !x.ask).length,
        1,
      );
      assert.equal(await page.locator("article").count(), 6);
      console.log(stage, ask.taskId, "PASS");
    }
    if (!["single","registry"].includes(process.argv[3])) {
      stage = "cancel";
      await start("chat_stream");
      await click("取消调查");
      await see("调查已取消");
      assert.equal(await card.count(), 0);
      await received(
        () =>
          results.at(-1)?.id === replies.at(-1)?.taskId && !results.at(-1)?.ask,
      );
      assert.equal(results.at(-1).steps.length, 0);
      console.log("cancel PASS");
      stage = "unsure";
      await start("chat");
      await click("不确定");
      await see("未选择具体事件");
      await assertEvidence();
      assert.equal(await card.count(), 0);
      console.log("unsure PASS");

      stage = "access revoked";
      await start("chat_stream");
      const api = "http://127.0.0.1:" + process.argv[2] + "/api/assets/users";
      const headers = {
        "X-API-Key": key,
        "X-Asset-User": "admin",
        "X-Asset-Token": users.admin,
      };
      const change = async (enabled) => {
        const r = await page.request.get(api, { headers });
        assert.equal(r.status(), 200);
        const policy = (await r.json()).find((x) => x.actor === "alice").policy;
        assert.equal(policy.value.investigate, !enabled);
        policy.value.investigate = enabled;
        const updated = await page.request.put(api + "/alice", {
          headers,
          data: policy,
        });
        assert.equal(updated.status(), 200);
      };
      await change(false);
      try {
        await card.locator("input").first().check();
        await card.getByRole("button", { name: "继续调查" }).click();
        await see("没有当前环境的现场调查权限");
        assert.equal(await card.count(), 0);
        assert.match(
          await page.locator(".calls summary").last().innerText(),
          /0 次/,
        );
      } finally {
        await change(true);
      }
      console.log("revocation PASS");

      if (process.argv[3] === "expiry") {
        stage = "expiry";
        await start("chat");
        await received(() => results.at(-1)?.ask);
        console.log("EXPIRE", results.at(-1).id);
        assert.equal((await pipe.next()).value, "expired");
        await card.locator("input").first().check();
        await card.getByRole("button", { name: "继续调查" }).click();
        await see("问题已失效");
        assert.match(
          await page.locator(".calls summary").last().innerText(),
          /0 次/,
        );
        assert.equal(await card.count(), 0);
        console.log("expiry PASS");
      }
    }
  } catch (e) {
    console.log("FAIL", stage, e.name, e.message.slice(0, 200));
    process.exitCode = 1;
  } finally {
    await browser.close();
    process.stdin.destroy();
  }
})();
