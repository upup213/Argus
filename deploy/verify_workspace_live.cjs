const { chromium } = require("../frontend/node_modules/playwright");
(async () => {
  const assert = require("node:assert/strict");
  const [key, token] = JSON.parse(require("fs").readFileSync(0, "utf8"));
  if (!/^[0-9]{1,5}$/.test(process.argv[2]) || Number(process.argv[2]) > 65535)
    throw Error("Invalid forwarded port");
  const pin = process.env.ARGUS_WEB_TEST_SPKI;
  if (pin && !/^[a-zA-Z0-9+/]{43}=$/.test(pin)) throw Error("Invalid test certificate SPKI");
  const browser = await chromium.launch({
    channel: "chrome",
    args: pin ? ["--ignore-certificate-errors-spki-list=" + pin] : [],
  });
  const page = await browser.newPage();
  const click = (name) =>
    page.getByRole("button", { name, exact: true }).first().click();
  let stage = "home";
  const traces = [],
    errors = [];
  page.on("pageerror", (e) => errors.push(e.name));
  page.on("response", (r) => {
    if (/\/api\/chat(_stream)?$/.test(r.url()))
      traces.push(r.headers()["x-trace-id"]);
    if (r.status() >= 400) errors.push(r.status());
  });
  page.setDefaultTimeout(25000);
  try {
    await page.goto((pin ? "https" : "http") + "://127.0.0.1:" + process.argv[2]);
    await click("系统设置");
    stage = "connect";
    for (const [k, v] of [
      ["API Key", key],
      ["资产账号", "real-reader"],
      ["资产令牌", token],
    ])
      await page.getByLabel(k).fill(v);
    await click("连接工作台");
    await page.getByLabel("切换环境").waitFor();
    await click("系统设置");
    await click("启用并恢复本地历史");
    await page.getByText("停用并删除本地历史").waitFor();
    stage = "services";
    await click("服务管理");
    await page.locator(".entry").first().waitFor();
    assert.ok((await page.locator(".entry").count()) >= 4);
    stage = "assets";
    await click("资产中心");
    await page.locator(".entry").first().waitFor();
    console.log(
      "assets",
      await page.locator(".entry").count(),
      "edit",
      await page.getByText("编辑", { exact: true }).count(),
    );
    assert.equal(await page.getByText("编辑", { exact: true }).count(), 0);
    await click("知识中心");
    await click("历史经验");
    assert.equal(await page.getByText("批准", { exact: true }).count(), 0);
    stage = "graph";
    await click("依赖拓扑");
    await page.locator("canvas").waitFor();
    stage = "events";
    await click("告警事件");
    await page.locator(".step").first().waitFor();
    console.log(
      "real events",
      await page.locator(".entry").count(),
      "steps",
      await page.locator(".step").count(),
    );
    await page.getByText("模型分析报告", { exact: true }).waitFor();
    await page.getByText("事件复盘", { exact: true }).waitFor();
    assert.equal(
      await page.getByText("提交经验审核", { exact: true }).count(),
      0,
    );
    stage = "chat";
    await click("新建对话");
    for (const mode of ["chat_stream", "chat"]) {
      stage = mode;
      await page.getByLabel("会话模式").selectOption(mode);
      await page.locator(".compose textarea").fill("秒杀系统部署在哪？");
      await click("发送");
      await page
        .locator(".markdown")
        .last()
        .filter({ hasText: "seckill-01" })
        .waitFor();
      await page
        .locator(".calls summary")
        .filter({ hasText: "0 次" })
        .waitFor();
      assert.equal(await page.locator(".calls").count(), 1);
      const stored = await page.evaluate(() =>
        JSON.stringify([localStorage, sessionStorage]),
      );
      for (const secret of [key, token, "秒杀系统部署在哪", "seckill-01"])
        assert.ok(!stored.includes(secret));
      console.log(mode, "PASS with evidence");
      await click("新建对话");
    }
    stage = "reload";
    await page.reload();
    await click("系统设置");
    for (const [k, v] of [
      ["API Key", key],
      ["资产账号", "real-reader"],
      ["资产令牌", token],
    ])
      await page.getByLabel(k).fill(v);
    await click("连接工作台");
    await page.getByLabel("切换环境").waitFor();
    await click("系统设置");
    await click("启用并恢复本地历史");
    await page.locator(".history .cut").first().click();
    await page.locator(".markdown").filter({ hasText: "seckill-01" }).waitFor();
    assert.equal(errors.length, 0);
    assert.equal(new Set(traces).size, 2);
    assert.ok(traces.every((t) => /^[0-9a-f-]{36}$/.test(t)));
    console.log(JSON.stringify({ traces, errors, encryptedReload: true }));
  } catch (e) {
    console.log("FAIL", stage, e.name);
    process.exitCode = 1;
  } finally {
    await browser.close();
  }
})();
