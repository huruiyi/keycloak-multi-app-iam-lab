import { chromium } from "playwright";
import assert from "node:assert/strict";

const chapter = Number(process.argv[2]);
assert.ok(
  Number.isInteger(chapter) && chapter >= 1 && chapter <= 8,
  "请指定 1 至 8 章",
);
const writes = process.argv.includes("--write-fixtures");
const browser = await chromium.launch();
try {
  if (chapter <= 2) {
    const ctx = await browser.newContext();
    ctx.setDefaultTimeout(5000);
    for (const port of chapter === 1 ? [18101] : [18201, 18202]) {
      const origin = "http://localhost:" + port;
      const page = await ctx.newPage();
      await page.goto(origin);
      await page.fill("[name=username]", "zhangsan");
      await page.fill("[name=password]", "zhangsan");
      await page.click("button[type=submit]");
      console.log(page.url());
      assert.equal(new URL(page.url()).pathname, "/");
      let get = async (url) => {
        let res = await ctx.request.get(origin + url);
        assert.equal(res.status(), 200);
        return res.json();
      };
      const user = await get("/api/me");
      assert.equal(user.username, "zhangsan");
      if (writes) {
        let before = await get("/api/records");
        const token = await page
          .locator('input[name="_csrf"]')
          .first()
          .inputValue();
        const post = async (url) =>
          (
            await ctx.request.post(origin + url, {
              form: { _csrf: token },
              maxRedirects: 0,
            })
          ).status();
        assert.equal(await post("/records/demo"), 302);
        let records = await get("/api/records");
        assert.equal(records.length, before.length + 1);
        let id = records.find((r) => !before.some((b) => b.id === r.id)).id;
        for (let i = 0; i < 2; i++)
          assert.equal(await post("/records/" + id + "/approve"), 302);
        assert.equal(
          (await get("/api/records")).find((r) => r.id === id).status,
          "APPROVED",
        );
      }
      assert.equal(
        (
          await ctx.request.post(origin + "/logout", {
            form: {
              _csrf: await page
                .locator("input[name=_csrf]")
                .first()
                .inputValue(),
            },
            maxRedirects: 0,
          })
        ).status(),
        302,
      );
      console.log("PASS", port);
    }
  } else if (chapter < 8) {
    const i = chapter;
    const ctx = await browser.newContext();
    ctx.setDefaultTimeout(8000);
    let subject;
    for (const n of [1, 2]) {
      const name = i === 7 ? "staff" : "zhangsan",
        o = "http://localhost:" + (18000 + 100 * i + n);
      const page = await ctx.newPage();
      await page.goto(o);
      if (n === 1 || i === 7) {
        await page.fill("#username", name);
        await page.fill("#password", name);
        await page.click("#kc-login");
      }
      await page.waitForURL((url) => url.origin === o);
      console.log(o, new URL(page.url()).pathname);
      const me = await ctx.request.get(o + "/api/me");
      assert.equal(me.status(), 200);
      const u = await me.json();
      assert.equal(u.username, name);
      assert.ok(u.subject);
      if (subject) assert.equal(u.subject === subject, i !== 7);
      subject = u.subject;
      if (i >= 4 && i <= 6) {
        if (i >= 5) {
          assert.equal(
            (await ctx.request.get(o + "/api/records")).status(),
            403,
          );
          const option = await page
            .locator("select[name=tenantId] option")
            .evaluateAll((opts) =>
              opts.map((e) => e.value).filter((v) => Number(v) > 0),
            );
          assert.ok(option.length > 0);
          const token = await page
            .locator("input[name=_csrf]")
            .first()
            .inputValue();
          assert.equal(
            (
              await ctx.request.post(o + "/tenant", {
                form: { tenantId: option[0], _csrf: token },
                maxRedirects: 0,
              })
            ).status(),
            302,
          );
        }
        const records = await ctx.request.get(o + "/api/records");
        console.log("records", records.status());
        assert.equal(records.status(), 200);
        assert.equal((await records.json()).length, n === 1 ? 2 : 1);
      }
      console.log("PASS", i, n);
    }
  } else {
    for (const n of [1, 2, 3]) {
      const ctx = await browser.newContext();
      ctx.setDefaultTimeout(8000);
      const name = n === 3 ? "iam-admin" : "zhangsan",
        o = "http://localhost:1880" + n;
      const page = await ctx.newPage();
      page.on("response", (res) => {
        if (
          res.url().startsWith(o + "/api/") ||
          res.url().startsWith(o + "/admin/")
        )
          console.log(res.status(), res.url().slice(o.length));
      });
      await page.goto(o);
      await page.fill("#username", name);
      await page.fill("#password", name);
      await page.click("#kc-login");
      await page.waitForURL((url) => url.origin === o);
      await page
        .getByText("北辰科技", { exact: true })
        .first()
        .waitFor({ state: "attached" });
      const snapshots = [];
      for (const path of n === 3
        ? [
            "/admin/model?app=erp&tenant=1",
            "/admin/policy?id=1",
            "/admin/events?app=erp&tenant=1",
            "/admin/usage?tenant=1&menu=1&action=read",
            "/admin/effective?tenant=1&app=erp&subject=zhangsan",
          ]
        : [
            "/api/me",
            "/api/documents/" +
              (n === 1 ? "purchase:order" : "office:expense") +
              "?tenant=1",
            "/api/documents/" +
              (n === 1 ? "purchase:order" : "office:expense") +
              "/export?tenant=1",
          ]) {
        const r = await ctx.request.get(o + path);
        console.log(path, r.status());
        let json = await r.json();
        assert.equal(
          r.status(),
          path.startsWith("/admin/effective") ? 403 : 200,
        );
        assert.ok(json);
      }

      if (!writes || n === 2) continue;
      const headers = {
        "X-CSRF-TOKEN": await page
          .locator("meta[name=csrf]")
          .getAttribute("content"),
      };
      const post = async (path, data, expected) => {
        const r = await ctx.request.post(o + path, { data, headers });
        console.log(path, r.status());
        assert.equal(r.status(), expected);
      };
      const read = async (path) => (await ctx.request.get(o + path)).json();
      if (n === 1) {
        const base = "/api/documents/purchase:order",
          query = "?tenant=1",
          before = (await read(base + query)).rows;
        const { title, amount, details } = before.find((x) =>
          x.actions.includes("approve"),
        );
        const input = { title, amount, details };
        await post(
          base + "/import" + query,
          [input, { ...input, title: "" }],
          400,
        );
        assert.deepEqual((await read(base + query)).rows, before);
        await post(base + query, input, 200);
        const created = (await read(base + query)).rows[0];
        assert.equal(created.title, title);
        const row = before.find((x) => x.actions.includes("approve"));
        const path =
          base + "/" + row.id + "/approve" + query + "&version=" + row.version;
        await post(path, {}, 200);
        await post(path, {}, 409);
      } else {
        let model = await read("/admin/model?app=erp&tenant=1");
        let m = model.modules[0];
        const data = {
          op: "saveModule",
          app: "erp",
          tenant: 1,
          revision: model.revision,
          id: m.id,
          name: m.name,
        };
        await post("/admin/change", data, 200);
        await post("/admin/change", data, 409);
        assert.equal(
          (await read("/admin/model?app=erp&tenant=1")).revision,
          model.revision + 1,
        );
      }
    }
  }
} finally {
  await browser.close();
}
