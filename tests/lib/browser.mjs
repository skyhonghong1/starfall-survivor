// 统一的浏览器驱动外壳：CI 用 playwright，本地没装 playwright 时退回 puppeteer-core + 本机 Chrome。
// 对外暴露同一套方法，测试代码不用关心底层是谁。
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
const LAUNCH_ARGS = ['--disable-dev-shm-usage', '--autoplay-policy=no-user-gesture-required'];

async function detectDriver() {
  try {
    return { name: 'playwright', mod: await import('playwright') };
  } catch {}
  try {
    return { name: 'puppeteer-core', mod: await import('puppeteer-core') };
  } catch {}
  // 本机把 puppeteer-core 装在别处时，用 PUPPETEER_CORE 指过去即可
  if (process.env.PUPPETEER_CORE) {
    return { name: 'puppeteer-core', mod: require(process.env.PUPPETEER_CORE) };
  }
  throw new Error('找不到浏览器驱动：请 npm i -D playwright（CI）或在本机装 puppeteer-core + Chrome（可用 PUPPETEER_CORE 指定路径）');
}

export async function launch() {
  const { name, mod } = await detectDriver();
  if (name === 'playwright') return launchPlaywright(mod);
  return launchPuppeteer(mod);
}

function normalizeConsole(cb) {
  return (msg) => {
    const type = typeof msg.type === 'function' ? msg.type() : msg.type();
    const text = typeof msg.text === 'function' ? msg.text() : msg.text();
    cb({ type, text });
  };
}

async function launchPlaywright({ chromium }) {
  const browser = await chromium.launch({ args: LAUNCH_ARGS });
  const PAGE_DEFAULTS = { width: 1280, height: 720, dpr: 1, mobile: false, touch: false };

  return {
    driver: 'playwright',
    async newPage(opts = {}) {
      const o = { ...PAGE_DEFAULTS, ...opts };
      const context = await browser.newContext({
        viewport: { width: o.width, height: o.height },
        deviceScaleFactor: o.dpr,
        isMobile: o.mobile,
        hasTouch: o.touch,
      });
      const page = await context.newPage();
      let cdp = null;
      const session = async () => (cdp ||= await context.newCDPSession(page));
      return {
        page,
        async goto(url) {
          await page.goto(url, { waitUntil: 'load' });
        },
        evaluate: (fn, arg) => page.evaluate(fn, arg),
        screenshot: (file) => page.screenshot({ path: file }),
        async setViewport(v) {
          await page.setViewportSize({ width: v.width, height: v.height });
          // context 创建时已经是移动端/高清屏的话，额外模拟只会和 playwright 自己的设置打架，
          // 只有“创建时是桌面、后来要求变成移动端”才需要手动补上。
          const wantsMobile = v.isMobile ?? o.mobile;
          const wantsTouch = v.hasTouch ?? o.touch;
          const wantsDpr = v.deviceScaleFactor ?? o.dpr;
          if (wantsMobile !== o.mobile || wantsTouch !== o.touch || wantsDpr !== o.dpr) {
            const s = await session();
            await s.send('Emulation.setDeviceMetricsOverride', {
              width: v.width,
              height: v.height,
              deviceScaleFactor: wantsDpr,
              mobile: wantsMobile,
            });
            await s.send('Emulation.setTouchEmulationEnabled', {
              enabled: wantsTouch,
              maxTouchPoints: 5,
            });
          }
        },
        onError: (cb) => page.on('pageerror', (e) => cb(e)),
        onConsole: (cb) => page.on('console', normalizeConsole(cb)),
        mouseMove: (x, y) => page.mouse.move(x, y),
        keyboardPress: (key) => page.keyboard.press(key),
        bringToFront: () => page.bringToFront(),
        async createCDPSession() {
          const s = await session();
          return { send: (method, params) => s.send(method, params) };
        },
        close: () => context.close(),
      };
    },
    close: () => browser.close(),
  };
}

async function launchPuppeteer(pptr) {
  const executablePath = process.env.CHROME_PATH
    || 'C:/Program Files/Google/Chrome/Application/chrome.exe';
  const browser = await pptr.launch({ executablePath, headless: true, args: LAUNCH_ARGS });

  return {
    driver: 'puppeteer-core',
    async newPage(opts = {}) {
      const page = await browser.newPage();
      if (opts.width) {
        await page.setViewport({
          width: opts.width,
          height: opts.height ?? 720,
          deviceScaleFactor: opts.dpr ?? 1,
          isMobile: !!opts.mobile,
          hasTouch: !!opts.touch,
        });
      }
      return {
        page,
        async goto(url) {
          await page.goto(url, { waitUntil: 'load' });
        },
        evaluate: (fn, arg) => page.evaluate(fn, arg),
        screenshot: (file) => page.screenshot({ path: file }),
        setViewport: (v) => page.setViewport({
          width: v.width,
          height: v.height,
          deviceScaleFactor: v.deviceScaleFactor ?? 1,
          isMobile: !!v.isMobile,
          hasTouch: !!v.hasTouch,
        }),
        onError: (cb) => page.on('pageerror', (e) => cb(e)),
        onConsole: (cb) => page.on('console', normalizeConsole(cb)),
        mouseMove: (x, y) => page.mouse.move(x, y),
        keyboardPress: (key) => page.keyboard.press(key),
        bringToFront: () => page.bringToFront(),
        createCDPSession: () => page.createCDPSession(),
        close: () => page.close(),
      };
    },
    close: () => browser.close(),
  };
}
