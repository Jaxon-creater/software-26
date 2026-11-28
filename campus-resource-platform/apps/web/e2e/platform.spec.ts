import { test, expect, Page } from "@playwright/test";
async function login(page: Page, username: string) {
  await page.goto("/login");
  await page.locator('input[autocomplete="username"]').fill(username);
  await page
    .locator('input[autocomplete="current-password"]')
    .fill(process.env.E2E_PASSWORD || "Campus2026!");
  await page.getByRole("button", { name: "进入工作台" }).click();
  await expect(page).toHaveURL(/\/$/);
  await expect(page.getByRole("heading", { name: /你好/ })).toBeVisible();
}
test("学生从页面查询、预约、取消和查看历史", async ({ page }) => {
  const errors: string[] = [];
  page.on("pageerror", (e) => errors.push(e.message));
  await login(page, "student");
  const token = await page.evaluate(() =>
    sessionStorage.getItem("campus-token"),
  );
  const prior = await page.request.get("/api/m1/reservations", {
    headers: { Authorization: `Bearer ${token}` },
  });
  for (const r of await prior.json()) {
    if (["BOOKED", "CHECKED_IN"].includes(r.status))
      await page.request.post(`/api/m1/reservations/${r.id}/cancel`, {
        headers: { Authorization: `Bearer ${token}` },
      });
  }
  await page.getByRole("link", { name: "找个好座位" }).click();
  await expect(
    page.getByRole("heading", { name: "找个好座位", exact: true }),
  ).toBeVisible();
  await expect(
    page.getByRole("button", { name: "预约此座位" }).first(),
  ).toBeVisible();
  const posted = page.waitForResponse(
    (r) =>
      r.url().endsWith("/api/m1/reservations") &&
      r.request().method() === "POST",
  );
  await page.getByRole("button", { name: "预约此座位" }).first().click();
  await page.getByRole("button", { name: "确认预约", exact: true }).click();
  expect((await posted).status()).toBe(200);
  await expect(
    page.getByText("预约成功，请在我的预约中查看并按时签到"),
  ).toBeVisible();
  await page
    .locator(".sidebar")
    .getByRole("link", { name: "我的预约" })
    .click();
  const row = page
    .locator(".el-table__row")
    .filter({ hasText: "待签到" })
    .first();
  await expect(row).toBeVisible();
  await row.getByRole("button", { name: "取消", exact: true }).click();
  await page
    .locator(".el-message-box")
    .getByRole("button", { name: "确定", exact: true })
    .click();
  await expect(page.getByText("预约已取消", { exact: true })).toBeVisible();
  await expect(
    page.getByRole("button", { name: "再次预约" }).first(),
  ).toBeVisible();
  expect(errors).toEqual([]);
});
test("管理员所有业务与管理页面均能加载", async ({ page }) => {
  const errors: string[] = [];
  const failed: string[] = [];
  page.on("pageerror", (e) => errors.push(e.message));
  page.on("response", (r) => {
    if (r.url().includes("/api/") && r.status() >= 400)
      failed.push(`${r.status()} ${r.url()}`);
  });
  await login(page, "admin");
  for (const [path, title] of [
    ["/seats", "找个好座位"],
    ["/reservations", "我的预约"],
    ["/applications", "整教室申请"],
    ["/repairs", "报修与维修"],
    ["/notifications", "消息中心"],
    ["/admin/resources", "空间与座位"],
    ["/admin/users", "用户管理"],
    ["/admin/roles", "角色与权限"],
    ["/admin/policy", "管理策略"],
    ["/admin/stats", "运营统计"],
    ["/admin/audit", "审计与状态追溯"],
    ["/admin/checkin", "教室签到屏"],
  ]) {
    await page.goto(path!);
    await expect(
      page.getByRole("heading", { name: title, exact: true }),
    ).toBeVisible();
    await page.waitForTimeout(250);
  }
  await expect(page.locator(".daily-code")).toHaveText(/^\d{6}$/);
  await page.goto("/");
  await expect(page.getByRole("heading", { name: /你好/ })).toBeVisible();
  await page.screenshot({
    path: "../../.run/screenshots/dashboard.png",
    fullPage: true,
  });
  expect(errors).toEqual([]);
  expect(failed).toEqual([]);
});
test("报修表单可提交并取消未处理工单", async ({ page }) => {
  await login(page, "student");
  await page
    .locator(".sidebar")
    .getByRole("link", { name: "报修与维修" })
    .click();
  await page.getByRole("button", { name: "+ 上报故障" }).click();
  await page.locator("main .el-select").first().click();
  await page.getByRole("option").first().click();
  const text = `浏览器验收-${Date.now()}`;
  await page.getByPlaceholder("描述故障位置及现象").fill(text);
  await page.getByRole("button", { name: "提交报修", exact: true }).click();
  await expect(page.getByText("报修已提交", { exact: true })).toBeVisible();
  const row = page.locator(".el-table__row").filter({ hasText: text });
  await expect(row).toBeVisible();
  await row.getByRole("button", { name: "取消", exact: true }).click();
  await page
    .locator(".el-message-box")
    .getByRole("button", { name: "确定", exact: true })
    .click();
  await expect(row.getByText(/取消同步中|已取消/)).toBeVisible();
});
test("手机尺寸能打开导航和座位查询", async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await login(page, "student");
  await page.getByRole("button", { name: "切换导航" }).click();
  await page.getByRole("link", { name: "找个好座位" }).click();
  await expect(
    page.getByRole("button", { name: "查询可用座位" }),
  ).toBeVisible();
  await expect(page.locator(".seat-card").first()).toBeVisible();
  await page.screenshot({
    path: "../../.run/screenshots/mobile-seats.png",
    fullPage: true,
  });
});
