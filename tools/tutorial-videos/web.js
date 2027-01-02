// Drives the web app in a headless Chrome (DevTools on port 9333) and keeps its frames, for web.py.
// One JSON command per line on stdin, one "ok" line back: {"preferences":json} {"click":[x,y]} {"text":"..."} {"goto":url} {"sleep":ms} {"frames":dir}
const fs = require('fs');
const sleep = ms => new Promise(r => setTimeout(r, ms));

(async () => {
  const pages = await (await fetch('http://127.0.0.1:9333/json')).json();
  const ws = new WebSocket(pages.find(p => p.type === 'page').webSocketDebuggerUrl);
  await new Promise(r => ws.onopen = r);
  let id = 0, folder = null, count = 0;
  const waiting = new Map();
  const send = (method, params = {}) => new Promise(r => { waiting.set(++id, r); ws.send(JSON.stringify({ id, method, params })); });
  const save = (data, time) => {
    const name = `${folder}/${String(++count).padStart(5, '0')}.jpg`;
    fs.writeFileSync(name, Buffer.from(data, 'base64'));
    fs.appendFileSync(`${folder}/frames.txt`, `${time} ${name}\n`);
  };
  ws.onmessage = e => {
    const m = JSON.parse(e.data);
    if (m.method === 'Page.screencastFrame') {
      if (folder) save(m.params.data, m.params.metadata.timestamp);
      send('Page.screencastFrameAck', { sessionId: m.params.sessionId });
    } else waiting.get(m.id)?.(m);
  };
  await send('Page.enable');
  await send('Emulation.setDeviceMetricsOverride', { width: 720, height: 800, deviceScaleFactor: 1.5, mobile: false });
  for await (const line of require('readline').createInterface({ input: process.stdin })) {
    const c = JSON.parse(line);
    if (c.preferences) await send('Page.addScriptToEvaluateOnNewDocument', { source:
      `if (!localStorage.getItem('dev_grading_scale_preferences')) localStorage.setItem('dev_grading_scale_preferences', ${JSON.stringify(c.preferences)});` });
    if (c.goto) { await send('Page.navigate', { url: c.goto }); await sleep(8000); }
    if (c.click) {
      const [x, y] = c.click;
      for (const type of ['mouseMoved', 'mousePressed', 'mouseReleased'])
        await send('Input.dispatchMouseEvent', { type, x, y, button: 'left', clickCount: 1 });
      await sleep(1300);
    }
    if (c.text) for (const character of c.text) { await send('Input.insertText', { text: character }); await sleep(60); }
    if (c.sleep) await sleep(c.sleep);
    if (c.frames) {
      folder = c.frames;
      const shot = await send('Page.captureScreenshot', { format: 'jpeg', quality: 92 });
      save(shot.result.data, Date.now() / 1000);
      await send('Page.startScreencast', { format: 'jpeg', quality: 92, maxWidth: 1080, maxHeight: 1200 });
    }
    console.log('ok');
  }
  process.exit(0);
})();
