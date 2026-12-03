// 사용: node web_shot.mjs <chromePath> <baseUrl> <outDir> <ID...>
// 헤드리스 Chrome 1개를 재사용하고 페이지마다 새 탭에서 ?scene=page:<ID> 를 캡처한다. 캡처가 멈추면(wasm 메인 스레드 정지) 브라우저를 SIGKILL 하고 다음 페이지에서 새로 띄운다.
import { spawn } from "node:child_process";
import { writeFileSync } from "node:fs";
const [chrome, base, out, ...ids] = process.argv.slice(2);
const port = 9333;
const http = `http://127.0.0.1:${port}`;
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
let proc = null;
process.on("unhandledRejection", () => {});

async function ensureBrowser() {
  if (proc) return;
  proc = spawn(chrome, [...(process.env.HEADED ? [] : ["--headless=new"]), `--remote-debugging-port=${port}`, "--no-first-run", "--hide-scrollbars", "--window-size=402,874",
    "--use-angle=metal", "--ignore-gpu-blocklist", "--user-data-dir=" + out + "/.profile", "about:blank"], { stdio: "ignore" });
  for (let i = 0; i < 100; i++) { try { await fetch(`${http}/json/version`); return; } catch { await sleep(200); } }
}

async function shot(id) {
  await ensureBrowser();
  const tab = await (await fetch(`${http}/json/new?about:blank`, { method: "PUT" })).json();
  const ws = new WebSocket(tab.webSocketDebuggerUrl);
  await new Promise((r) => (ws.onopen = r));
  let n = 0; const pending = new Map(); const errors = [];
  ws.onmessage = (m) => {
    const d = JSON.parse(m.data);
    if (d.id && pending.has(d.id)) pending.get(d.id)(d.result ?? {});
    else if (d.method === "Runtime.exceptionThrown") errors.push(d.params.exceptionDetails.exception?.description ?? d.params.exceptionDetails.text);
    else if (d.method === "Runtime.consoleAPICalled" && d.params.type === "error") errors.push(d.params.args.map((a) => a.value ?? a.description).join(" "));
  };
  const send = (method, params = {}, timeout = 5000) => new Promise((r) => {
    const i = ++n; pending.set(i, r); ws.send(JSON.stringify({ id: i, method, params })); setTimeout(() => r({}), timeout);
  });
  await send("Runtime.enable"); await send("Page.enable");
  await send("Emulation.setDeviceMetricsOverride", { width: 402, height: 874, deviceScaleFactor: 2, mobile: false });
  await send("Page.navigate", { url: `${base}/?scene=page:${id}` });
  await sleep(Number(process.env.WAIT_MS ?? 6000));
  const { data } = await send("Page.captureScreenshot", { format: "png" }, 25000);
  if (data) writeFileSync(`${out}/${id}.png`, Buffer.from(data, "base64"));
  const real = errors.filter((e) => !e.includes("wasmExports"));
  if (real.length) writeFileSync(`${out}/${id}.log`, real.join("\n"));
  console.log(data ? "captured" : "HANG(no screenshot) error", id, real.length ? `console errors=${real.length}` : "");
  if (data) { ws.close(); await fetch(`${http}/json/close/${tab.id}`).catch(() => {}); }
  else { proc.kill("SIGKILL"); proc = null; await sleep(1000); }
}
for (const id of ids) {
  const timedOut = Symbol();
  const r = await Promise.race([shot(id), sleep(70000).then(() => timedOut)]);
  if (r === timedOut) { console.log("HANG(watchdog) error", id); proc?.kill("SIGKILL"); proc = null; await sleep(1000); }
}
proc?.kill("SIGKILL");
process.exit(0);
