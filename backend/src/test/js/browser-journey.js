const { spawn } = require('node:child_process');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const assert = require('node:assert/strict');

const [base, email, password, ownerEmail, reset360, reset768, reset1280, operatorEmail, ...applicants] = process.argv.slice(2);
const resetLinks = [reset360, reset768, reset1280];
const chrome = process.env.CHROME_BIN;
if (!chrome) throw new Error('CHROME_BIN must point to a Chrome executable');
const profile = fs.mkdtempSync(path.join(os.tmpdir(), 'booking-browser-'));
const browser = spawn(chrome, ['--headless=new', '--disable-gpu', '--no-first-run',
  '--remote-debugging-port=0', `--user-data-dir=${profile}`, 'about:blank'], { stdio: 'ignore' });
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms));

async function waitFor(fn, description) {
  for (let i = 0; i < 200; i++) {
    const value = await fn();
    if (value) return value;
    await sleep(50);
  }
  throw new Error(`Timed out: ${description}`);
}

async function main() {
  const portFile = path.join(profile, 'DevToolsActivePort');
  await waitFor(() => fs.existsSync(portFile), 'Chrome startup');
  const port = fs.readFileSync(portFile, 'utf8').split('\n')[0];
  const targets = await (await fetch(`http://127.0.0.1:${port}/json`)).json();
  const socket = new WebSocket(targets.find(target => target.type === 'page').webSocketDebuggerUrl);
  await new Promise((resolve, reject) => { socket.onopen = resolve; socket.onerror = reject; });
  let nextId = 0;
  const pending = new Map();
  socket.onmessage = event => {
    const message = JSON.parse(event.data);
    if (!pending.has(message.id)) return;
    const { resolve, reject } = pending.get(message.id);
    pending.delete(message.id);
    if (message.error) reject(new Error(message.error.message));
    else resolve(message.result);
  };
  const call = (method, params = {}) => new Promise((resolve, reject) => {
    const id = ++nextId;
    pending.set(id, { resolve, reject });
    socket.send(JSON.stringify({ id, method, params }));
  });
  const evaluate = async expression => {
    const result = await call('Runtime.evaluate', { expression, returnByValue: true });
    if (result.exceptionDetails) throw new Error(result.exceptionDetails.text);
    return result.result.value;
  };
  const ready = async (urlPart, selector) => {
    try {
      await waitFor(() => evaluate(
        `location.pathname.includes(${JSON.stringify(urlPart)}) && document.readyState === 'complete' && !!document.querySelector(${JSON.stringify(selector)})`),
        `${urlPart} ${selector}`);
    } catch (error) {
      const state = await evaluate('({url: location.pathname, heading: document.querySelector("h1")?.textContent, active: document.activeElement?.tagName})');
      throw new Error(`${error.message}; state: ${JSON.stringify(state)}`);
    }
  };
  const key = async (name, code) => {
    const down = { type: name === 'Enter' ? 'keyDown' : 'rawKeyDown', key: name, code: name, windowsVirtualKeyCode: code };
    if (name === 'Enter') { down.text = '\r'; down.unmodifiedText = '\r'; }
    await call('Input.dispatchKeyEvent', down);
    await call('Input.dispatchKeyEvent', { type: 'keyUp', key: name, code: name, windowsVirtualKeyCode: code });
  };
  const enter = () => key('Enter', 13);
  const tab = () => key('Tab', 9);
  const focus = async selector => {
    assert.equal(await evaluate(`!!document.querySelector(${JSON.stringify(selector)})`), true, selector);
    for (let i = 0; i < 400; i++) {
      if (await evaluate(`document.activeElement === document.querySelector(${JSON.stringify(selector)})`)) return;
      await tab();
    }
    throw new Error(`Keyboard focus did not reach ${selector}`);
  };
  const dateTime = async (selector, digits) => {
    await focus(selector);
    for (const [index, char] of [...digits].entries()) {
      if (index === 8) await key('ArrowRight', 39);
      await call('Input.dispatchKeyEvent', {
        type: 'keyDown', key: char, code: `Digit${char}`,
        text: char, unmodifiedText: char, windowsVirtualKeyCode: char.toUpperCase().charCodeAt(0)
      });
      await call('Input.dispatchKeyEvent', { type: 'keyUp', key: char });
    }
    return evaluate(`document.querySelector(${JSON.stringify(selector)}).value`);
  };
  const checkWidth = async width => {
    const dimensions = await evaluate('({innerWidth, scrollWidth: document.documentElement.scrollWidth})');
    assert.equal(dimensions.innerWidth, width);
    assert.ok(dimensions.scrollWidth <= width, `${width}px has horizontal overflow: ${dimensions.scrollWidth}`);
  };
  const logout = async () => {
    await call('Page.navigate', { url: `${base}/logout` });
    await ready('/logout', 'form button');
    await focus('form button');
    await enter();
    await ready('/login', '#username');
  };
  const login = async account => {
    await focus('#username');
    await call('Input.insertText', { text: account });
    await tab();
    await call('Input.insertText', { text: password });
    await tab();
    await enter();
    await ready('/', '#home-query');
  };

  try {
    await call('Page.enable');
    await call('Page.navigate', { url: `${base}/login` });
    await ready('/login', '#username');
    await focus('#username');
    await call('Input.insertText', { text: email });
    await tab();
    assert.equal(await evaluate('document.activeElement.id'), 'password');
    await call('Input.insertText', { text: password });
    await tab();
    await enter();
    await ready('/', '#home-query');

    for (const [index, width] of [360, 768, 1280].entries()) {
      await call('Emulation.setDeviceMetricsOverride', { width, height: 900, deviceScaleFactor: 1, mobile: false });
      await call('Page.navigate', { url: base });
      await ready('/', '#home-query');
      await checkWidth(width);
      await focus('#home-query');
      await call('Input.insertText', { text: 'Teszt Rendelo' });
      await tab();
      await enter();
      await ready('/providers', '.card h2 a');
      await checkWidth(width);
      await focus('.card h2 a');
      await enter();
      await ready('/providers/', '.slot-option button');
      await checkWidth(width);
      await focus('.slot-option button');
      await enter();
      await ready('/bookings/', 'a.button');
      assert.match(await evaluate('document.body.innerText'), /CONFIRMED/);
      await checkWidth(width);
      await focus('a.button');
      await enter();
      await ready('/bookings/mine', 'form[action$="/cancel"] button');
      await checkWidth(width);
      await focus('form[action$="/cancel"] button');
      await enter();
      await waitFor(() => evaluate(`document.readyState === 'complete' &&
        [...document.querySelectorAll('.card .meta')].filter(e => e.textContent.trim() === 'CANCELLED').length === ${index + 1} &&
        !document.querySelector('form[action$="/cancel"]')`), 'cancellation');
      console.log(`${width}px: keyboard search, booking, confirmation and cancellation PASS`);
    }
    await logout();
    for (const [index, width] of [360, 768, 1280].entries()) {
      await call('Emulation.setDeviceMetricsOverride', { width, height: 900, deviceScaleFactor: 1, mobile: false });
      await call('Page.navigate', { url: `${base}/register` });
      await ready('/register', '#email');
      await checkWidth(width);
      await focus('#email');
      await call('Input.insertText', { text: `registration-${width}-${Date.now()}@example.test` });
      await tab();
      await call('Input.insertText', { text: password });
      await tab();
      await call('Input.insertText', { text: password });
      await tab();
      await enter();
      await waitFor(() => evaluate('location.pathname === "/register" && document.readyState === "complete" && !document.querySelector("#email")'), 'registration');
      await call('Page.navigate', { url: `${base}/password/reset` });
      await ready('/password/reset', '#email');
      await checkWidth(width);
      await focus('#email');
      await call('Input.insertText', { text: `reset-${width}@example.test` });
      await tab();
      await enter();
      await waitFor(() => evaluate('location.pathname === "/password/reset" && document.readyState === "complete" && !document.querySelector("#email")'), 'password reset request');
      await call('Page.navigate', { url: `${base}${resetLinks[index]}` });
      await ready('/password/reset/form', '#new-password');
      await checkWidth(width);
      await focus('#new-password');
      await call('Input.insertText', { text: 'new-browser-password' });
      await tab();
      await call('Input.insertText', { text: 'new-browser-password' });
      await tab();
      await enter();
      await waitFor(() => evaluate('location.pathname === "/password/reset/form" && document.readyState === "complete" && !document.querySelector("#new-password")'), 'password reset completion');
      console.log(`${width}px: keyboard registration and password reset PASS`);
    }
    await call('Page.navigate', { url: `${base}/login` });
    await ready('/login', '#username');
    await focus('#username');
    await call('Input.insertText', { text: ownerEmail });
    await tab();
    await call('Input.insertText', { text: password });
    await tab();
    await enter();
    await ready('/', '#home-query');
    for (const width of [360, 768, 1280]) {
      await call('Emulation.setDeviceMetricsOverride', { width, height: 900, deviceScaleFactor: 1, mobile: false });
      for (const [url, message] of [['/bookings/mine', 'hozzáférése'], ['/nonexistent-page', 'nem található']]) {
        await call('Page.navigate', { url: `${base}${url}` });
        await ready(url, 'main a.button');
        assert.ok((await evaluate('document.querySelector("main h1").textContent')).includes(message));
        await checkWidth(width);
        await focus('main a.button');
        await enter();
        await ready('/', '#home-query');
      }
      console.log(`${width}px: keyboard 403 and 404 recovery PASS`);
      await call('Page.navigate', { url: `${base}/provider/profile` });
      await ready('/provider/profile', '#display-name');
      await checkWidth(width);
      await focus('#display-name');
      await focus('form[action="/provider/profile"] button');
      await enter();
      await ready('/provider/profile', '.notice-success');
      await focus('form[action="/provider/profile/suspend"] button');
      await enter();
      await ready('/provider/profile', 'form[action="/provider/profile/publish"] button');
      await focus('form[action="/provider/profile/publish"] button');
      await enter();
      await ready('/provider/profile', 'form[action="/provider/profile/suspend"] button');
      await focus('a[href="/provider/services"]');
      await enter();
      await ready('/provider/services', '#service-name');
      await checkWidth(width);
      await focus('form[action^="/provider/services/"] button');
      await enter();
      await ready('/provider/services', '.notice-success');
      await focus('#service-name');
      await call('Input.insertText', { text: `Vizsgalat ${width}` });
      await focus('#service-duration');
      await call('Input.insertText', { text: '30' });
      await focus('form[action="/provider/services"] button');
      await enter();
      await waitFor(() => evaluate(`document.readyState === 'complete' &&
        [...document.querySelectorAll('.card h2')].some(e => e.textContent.trim() === 'Vizsgalat ${width}')`),
        'service creation');
      await ready('/provider/services', '.notice-success');
      await call('Page.navigate', { url: `${base}/provider/availability` });
      await ready('/provider/availability', '#starts-at');
      await checkWidth(width);
      assert.equal(await dateTime('#starts-at', '010120901000'), '2090-01-01T10:00');
      assert.equal(await dateTime('#ends-at', '010120901030'), '2090-01-01T10:30');
      const count = await evaluate('document.querySelectorAll(\'form[action$="/edit"]\').length');
      await focus('form[action="/provider/availability"] button');
      await enter();
      await waitFor(() => evaluate(`document.readyState === 'complete' &&
        document.querySelectorAll('form[action$="/edit"]').length === ${count + 1}`), 'slot creation');
      const action = await evaluate(`[...document.querySelectorAll('article.card')].find(
        e => e.innerText.includes('2090. 01. 01.')).querySelector('form[action$="/edit"]').getAttribute('action')`);
      assert.ok(action);
      assert.equal(await dateTime(`form[action="${action}"] input[name="startsAt"]`, '010120901100'), '2090-01-01T11:00');
      assert.equal(await dateTime(`form[action="${action}"] input[name="endsAt"]`, '010120901130'), '2090-01-01T11:30');
      await focus(`form[action="${action}"] button`);
      await enter();
      await waitFor(() => evaluate(`document.readyState === 'complete' &&
        document.querySelector('form[action="${action}"]').closest('article').innerText.includes('11:00')`), 'slot rescheduling');
      const closeAction = action.replace(/\/edit$/, '/close');
      await focus(`form[action="${closeAction}"] button`);
      await enter();
      await waitFor(() => evaluate(`document.readyState === 'complete' &&
        !document.querySelector('form[action="${action}"]')`), 'slot closure');
      await call('Page.navigate', { url: `${base}/provider/bookings` });
      await ready('/provider/bookings', 'form[action$="/cancel"] button');
      await checkWidth(width);
      const before = await evaluate('document.querySelectorAll(\'form[action$="/cancel"]\').length');
      await focus('form[action$="/cancel"] button');
      await enter();
      await waitFor(() => evaluate(`document.readyState === 'complete' &&
        document.querySelectorAll('form[action$="/cancel"]').length === ${before - 1}`), 'provider cancellation');
      console.log(`${width}px: keyboard profile, service, slot lifecycle and provider cancellation PASS`);
    }
    await logout();
    for (const [index, width] of [360, 768, 1280].entries()) {
      await call('Emulation.setDeviceMetricsOverride', { width, height: 900, deviceScaleFactor: 1, mobile: false });
      await login(applicants[index]);
      await call('Page.navigate', { url: `${base}/provider-approval` });
      await ready('/provider-approval', 'form button');
      await checkWidth(width);
      await focus('form button');
      await enter();
      await ready('/provider-approval', '.notice-success');
      await logout();
      await login(operatorEmail);
      await call('Page.navigate', { url: `${base}/operator/provider-approvals` });
      await ready('/operator/provider-approvals', 'button[value="approve"]');
      await checkWidth(width);
      await focus('button[value="approve"]');
      await enter();
      await waitFor(() => evaluate('document.readyState === "complete" && !document.querySelector(\'button[value="approve"]\')'), 'provider approval');
      await logout();
      console.log(`${width}px: keyboard provider application and operator approval PASS`);
    }
    await call('Browser.close');
    socket.close();
  } finally {
    socket.close();
  }
}

main().catch(error => { console.error(error); process.exitCode = 1; }).finally(async () => {
  if (browser.exitCode === null) browser.kill();
  await Promise.race([new Promise(resolve => browser.once('exit', resolve)), sleep(3000)]);
  fs.rmSync(profile, { recursive: true, force: true, maxRetries: 5, retryDelay: 100 });
});
