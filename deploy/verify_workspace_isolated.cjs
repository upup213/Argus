const { chromium } = require("../frontend/node_modules/playwright");
(async () => {
  if (process.env.ARGUS_ISOLATED_FIXTURE !== "true")
    throw Error("Use only on the isolated synthetic fixture");
  const [key, users, q] = JSON.parse(require("fs").readFileSync(0, "utf8"));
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
  try {
    await login("admin");
    stage = "admin";
    await click("系统设置");
    await click("加载管理配置");
    await see("保存 bob 的权限");
    await see("保存模型优先级");
    console.log("admin UI PASS");
    await login("alice");
    stage = "lookup";
    for (const mode of ["chat", "chat_stream"]) {
      await click("新建对话");
      await page.getByLabel("会话模式").selectOption(mode);
      const ask = async (question, expected, index) => {
        await page.locator(".compose textarea").fill(question);
        await click("发送");
        await page
          .locator(".markdown")
          .nth(index)
          .filter({ hasText: expected })
          .waitFor();
        await page
          .locator(".calls summary")
          .nth(index)
          .filter({ hasText: "0 次" })
          .waitFor();
      };
      await ask("40400 是什么？", "请提供错误码对应的服务名称", 0);
      await ask("秒杀系统部署在哪？", "seckill-01", 1);
      await ask("9981 是什么？", "UAT_ERROR", 2);
      await ask("错误码 40400 什么意思？", "未登记", 3);
      await ask("查手册 环境=verified-51 workspacecheck", "revision 1", 4);
      console.log(
        mode,
        "scoped code, missing scope, missing code and manual PASS",
      );
    }
    stage = "direct";
    for (const mode of ["chat", "chat_stream"]) {
      await click("新建对话");
      await page.getByLabel("会话模式").selectOption(mode);
      await page.locator(".compose textarea").fill(q);
      await click("发送");
      await see("个样本抓取成功");
      await page.locator(".calls summary").click();
      await see("PROMETHEUS");
      console.log(mode, "live samples PASS");
    }
    stage = "model";
    await page
      .locator(".compose textarea")
      .fill("刚才那个实例过去十分钟有没有掉线？");
    await click("发送");
    await page.locator(".calls summary").nth(1).waitFor({ timeout: 45000 });
    await page.locator(".calls summary").nth(1).click();
    await page.locator(".calls").nth(1).getByText(/MODEL/).first().waitFor();
    await page
      .locator(".markdown")
      .nth(1)
      .filter({ hasText: "个样本抓取成功" })
      .waitFor({ timeout: 35000 });
    console.log(
      "model follow-up",
      await page.locator(".calls").nth(1).innerText(),
    );
    stage = "knowledge";
    await click("告警事件");
    await page.getByText("经验编辑与纠正", { exact: false }).click();
    for (const [k, v] of [
      ["异常类型", "Timeout"],
      ["根因", "cache"],
      ["适用条件", "read"],
      ["处理方式", "retry"],
      ["验证方法", "measure"],
      ["变更原因", "verified"],
    ])
      await page.getByLabel(k, { exact: true }).fill(v);
    await click("提交经验审核");
    await see("已提交");
    await login("bob");
    await click("知识中心");
    await click("历史经验");
    await page.getByText("原因　verified", { exact: false }).first().waitFor();
    if (
      (await page
        .getByRole("button", { name: "批准", exact: true })
        .count()) !== 1
    )
      throw Error("Unexpected review queue");
    await click("批准");
    await see("审核完成");
    await see("根因　cache");
    console.log("UI approval PASS");
  } catch (e) {
    console.log("FAIL", stage, e.name);
    process.exitCode = 1;
  } finally {
    await browser.close();
  }
})();
