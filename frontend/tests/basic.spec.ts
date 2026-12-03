import { test, expect, type Page } from '@playwright/test';

async function login(page: Page) {
  await page.goto('/login');
  await page.getByPlaceholder('Email').fill('test@example.com');
  await page.getByPlaceholder('Password').fill('password');
  await page.locator('form').getByRole('button', { name: 'Sign In' }).click();
  await expect(page.getByRole('button', { name: 'Logout' })).toBeVisible({ timeout: 5000 });
}

async function openFirstEatery(page: Page) {
  const marker = page.locator('.leaflet-marker-icon').first();
  await expect(marker).toBeVisible({ timeout: 5000 });
  await marker.click();
  const sidebar = page.getByRole('dialog', { name: 'Eatery details' });
  await expect(sidebar).toBeVisible({ timeout: 5000 });
  return sidebar;
}

test.describe('SaLoB smoke tests', () => {
  test('homepage loads and shows map UI controls', async ({ page }) => {
    await page.goto('/');

    const modeToggle = page.getByRole('radiogroup', { name: 'Map mode' });
    await expect(modeToggle).toBeVisible();
    await expect(page.getByRole('radio', { name: 'Eatery' })).toBeVisible();
    await expect(page.getByRole('radio', { name: 'Food' })).toBeVisible();

    const searchBar = page.getByPlaceholder('Search eateries...');
    await expect(searchBar).toBeVisible();

    const fab = page.getByLabel('Submit price');
    await expect(fab).toBeVisible();

    const leafletMap = page.locator('.leaflet-container');
    await expect(leafletMap).toBeVisible();
  });

  test('mode toggle switches between eatery and food views', async ({ page }) => {
    await page.goto('/');

    await page.getByRole('radio', { name: 'Food' }).click();
    await expect(page.getByPlaceholder('Search foods to show on map... (max 5)')).toBeVisible({ timeout: 5000 });

    await page.getByRole('radio', { name: 'Eatery' }).click();
    await expect(page.getByPlaceholder('Search eateries...')).toBeVisible({ timeout: 5000 });
  });

  test('login page loads with branding', async ({ page }) => {
    await page.goto('/login');
    await expect(page.getByText('Keep Tabs on the Price of Living')).toBeVisible();
  });

  test('navbar shows the brand and login when signed out', async ({ page }) => {
    await page.goto('/');
    await expect(page.getByRole('link', { name: 'SaLoB' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Login' })).toBeVisible();
  });

  test('markers render on the map from bounds API', async ({ page }) => {
    const bounds = page.waitForResponse(
      (response) => response.url().includes('/api/eateries/within-bounds') && response.status() === 200,
    );
    await page.goto('/');
    await bounds;

    const leafletMap = page.locator('.leaflet-container');
    const markers = leafletMap.locator('.leaflet-marker-icon');
    await expect(markers.first()).toBeVisible({ timeout: 5000 });
  });

  test('clicking a marker opens eatery sidebar', async ({ page }) => {
    await page.goto('/');
    await openFirstEatery(page);
  });

  test('signed-out FAB opens the login prompt', async ({ page }) => {
    await page.goto('/');
    await page.getByLabel('Submit price').click();
    await expect(page.getByRole('dialog', { name: 'Login Required' })).toBeVisible();
  });

  test('authenticated FAB opens the submission wizard', async ({ page }) => {
    await login(page);
    await page.getByLabel('Submit price').click();

    const dialog = page.getByRole('dialog', { name: 'Submit Price Intelligence' });
    await expect(dialog).toBeVisible();
    await expect(dialog.getByPlaceholder('Search for hawker centre or market...')).toBeVisible();
  });

  test('submission wizard preselects the eatery opened in the sidebar', async ({ page }) => {
    await login(page);
    const sidebar = await openFirstEatery(page);

    await sidebar.getByRole('button', { name: /Submit Price/ }).click();

    const dialog = page.getByRole('dialog', { name: 'Submit Price Intelligence' });
    await expect(dialog).toBeVisible();
    await expect(dialog.getByText('Selected eatery')).toBeVisible();
  });

  test('eatery panel shows Report as Closed button', async ({ page }) => {
    await login(page);
    const sidebar = await openFirstEatery(page);
    await expect(sidebar.getByLabel('Report as closed')).toBeVisible();
  });

  test('food mode markers render from food entries API', async ({ page }) => {
    const bounds = page.waitForResponse(
      (response) => response.url().includes('/api/food-entries/within-bounds') && response.status() === 200,
    );
    await page.goto('/');
    await page.getByRole('radio', { name: 'Food' }).click();
    await bounds;

    const leafletMap = page.locator('.leaflet-container');
    const markers = leafletMap.locator('.leaflet-marker-icon');
    await expect(markers.first()).toBeVisible({ timeout: 5000 });
  });

  test('food entry detail page loads generated payload', async ({ page }) => {
    await page.goto('/food-entry/b2c3d4e5-e29b-41d4-a716-446655440001');
    await expect(page.getByRole('heading', { name: 'Chicken Rice' })).toBeVisible({ timeout: 5000 });
    await expect(page.getByText('Community Entries')).toBeVisible();
  });

  test('401 logs out and clears the stored token', async ({ page }) => {
    await login(page);

    await page.evaluate(() => localStorage.setItem('mock_expire_session', '1'));
    await page.reload();

    await expect(page.getByRole('button', { name: 'Login' })).toBeVisible({ timeout: 5000 });
    expect(await page.evaluate(() => localStorage.getItem('auth_token'))).toBeNull();
  });

  test('submission wizard submits an entry', async ({ page }) => {
    await login(page);
    await page.getByLabel('Submit price').click();

    const dialog = page.getByRole('dialog', { name: 'Submit Price Intelligence' });
    await expect(dialog).toBeVisible();

    const eaterySearch = dialog.getByPlaceholder('Search for hawker centre or market...');
    await eaterySearch.fill('Tian');
    await expect(dialog.getByText('Tian Tian Hainanese Chicken Rice')).toBeVisible({ timeout: 5000 });
    await dialog.getByText('Tian Tian Hainanese Chicken Rice').click();
    await expect(dialog.getByText('Selected eatery')).toBeVisible();

    const foodSearch = dialog.getByPlaceholder('e.g. Chicken Rice');
    await foodSearch.fill('Chicken');
    await expect(dialog.getByRole('button', { name: 'Chicken Rice' })).toBeVisible({ timeout: 5000 });
    await dialog.getByRole('button', { name: 'Chicken Rice' }).click();

    await dialog.getByPlaceholder('0.00').fill('5.50');
    const submit = page.waitForRequest(
      (request) => request.url().includes('/food-entries/submit') && request.method() === 'POST',
    );
    await dialog.getByRole('button', { name: 'Submit Entry' }).click();
    expect((await submit).postDataJSON()).toEqual({
      eateryId: 'a1b2c3d4-e29b-41d4-a716-446655440001',
      foodId: 'b2c3d4e5-e29b-41d4-a716-446655440001',
      priceSgCents: 550,
    });
    await expect(dialog.getByText('Price Submitted!')).toBeVisible({ timeout: 5000 });
  });

  test('vote retraction sends null', async ({ page }) => {
    await login(page);
    const sidebar = await openFirstEatery(page);

    const firstVote = page.waitForRequest(
      (request) => request.url().includes('/vote') && request.method() === 'POST',
    );
    const detailReload = page.waitForResponse((response) => {
      const url = new URL(response.url());
      return /\/api\/eateries\/[0-9a-f-]{36}$/.test(url.pathname) && response.request().method() === 'GET';
    });

    await sidebar.getByTitle('Upvote', { exact: true }).first().click();
    expect((await firstVote).postDataJSON()).toEqual({ isUpvote: true });
    await detailReload;
    await expect(sidebar.getByTitle('Remove upvote', { exact: true }).first()).toBeVisible();

    const secondVote = page.waitForRequest(
      (request) => request.url().includes('/vote') && request.method() === 'POST',
    );
    await sidebar.getByTitle('Remove upvote', { exact: true }).first().click();
    expect((await secondVote).postDataJSON()).toEqual({ isUpvote: null });
  });

  test.describe('visual smoke tests', () => {
    test('homepage default state screenshot', async ({ page }) => {
      const bounds = page.waitForResponse(
        (response) => response.url().includes('/api/eateries/within-bounds') && response.status() === 200,
      );
      await page.goto('/');
      await bounds;
      await expect(page.locator('.leaflet-marker-icon').first()).toBeVisible({ timeout: 5000 });
      await expect(page).toHaveScreenshot('homepage-default.png', { maxDiffPixels: 1000 });
    });

    test('eatery sidebar open screenshot', async ({ page }) => {
      await page.goto('/');
      const sidebar = await openFirstEatery(page);
      await expect(sidebar.getByText('Proprietary Pricing Index')).toBeVisible();
      await expect(page).toHaveScreenshot('homepage-sidebar-open.png', { maxDiffPixels: 1000 });
    });

    test('food mode screenshot', async ({ page }) => {
        const bounds = page.waitForResponse(
        (response) => response.url().includes('/api/food-entries/within-bounds') && response.status() === 200,
      );
      await page.goto('/');
      await page.getByRole('radio', { name: 'Food' }).click();
      await bounds;
      await expect(page.locator('.leaflet-marker-icon').first()).toBeVisible({ timeout: 5000 });
      await expect(page).toHaveScreenshot('homepage-food-mode.png', { maxDiffPixels: 1000 });
    });
  });
});
