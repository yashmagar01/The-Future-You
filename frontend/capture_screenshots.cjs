const { chromium } = require('playwright');

(async () => {
  const browser = await chromium.launch({ headless: true });
  const context = await browser.newContext();
  const page = await context.newPage();
  
  const routes = [
    { path: '/', name: 'home', waitFor: 'h1' },
    { path: '/login', name: 'login', waitFor: 'h1' },
    { path: '/signup', name: 'signup', waitFor: 'h1' },
    { path: '/waitlist', name: 'waitlist', waitFor: 'h1' },
    { path: '/about', name: 'about', waitFor: 'h1' },
    { path: '/contact', name: 'contact', waitFor: 'h1' },
    { path: '/privacy-policy', name: 'privacy', waitFor: 'h1' },
    { path: '/terms', name: 'terms', waitFor: 'h1' },
  ];
  
  const viewports = [
    { width: 1440, height: 900, suffix: 'desktop' },
    { width: 375, height: 667, suffix: 'mobile' },
    { width: 768, height: 1024, suffix: 'tablet' },
  ];
  
  for (const route of routes) {
    try {
      await page.goto(`http://localhost:5173${route.path}`, { waitUntil: 'networkidle', timeout: 30000 });
      if (route.waitFor) {
        await page.waitForSelector(route.waitFor, { timeout: 10000 });
      }
      await page.waitForTimeout(1000);
      
      for (const vp of viewports) {
        await page.setViewportSize({ width: vp.width, height: vp.height });
        await page.waitForTimeout(500);
        await page.screenshot({ 
          path: `C:/Users/Yash/OneDrive/Desktop/yash-reflections-mvp/docs/anti-slop/screenshots/baseline/${route.name}-${vp.suffix}.png`,
          fullPage: true 
        });
        console.log(`Captured ${route.name}-${vp.suffix}`);
      }
    } catch (e) {
      console.error(`Failed ${route.path}:`, e.message);
    }
  }
  
  await browser.close();
})();
