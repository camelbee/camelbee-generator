import { test, expect } from '@playwright/test';

// Visual + behavioral smoke test for the generator UI.
// Guards the MUI-based screens (AppBar, ProjectForm, DesignCanvas, Menu,
// DetailDialog, Snackbar/Alert) against regressions on dependency bumps
// such as the MUI 5 -> 7 upgrade. Screenshots land in e2e/screenshots/.
const SHOTS = 'screenshots';

test.beforeEach(async ({ page }) => {
  await page.goto('/');
  await expect(page.getByText('CAMEL BEE')).toBeVisible();
});

test('main view renders the app shell, form and canvas', async ({ page }) => {
  await expect(page.getByText('GENERATOR')).toBeVisible();
  await expect(page.getByRole('button', { name: /Generate Microservice/i })).toBeVisible();
  // ProjectForm (left) renders MUI TextField inputs.
  await expect(page.getByRole('textbox').first()).toBeVisible();
  await page.screenshot({ path: `${SHOTS}/01-main.png`, fullPage: true });
});

test('generate with empty design surfaces a validation Alert', async ({ page }) => {
  await page.getByRole('button', { name: /Generate Microservice/i }).click();
  const alert = page.getByRole('alert').first();
  await expect(alert).toBeVisible();
  await expect(alert).toContainText(/required|Add at least one/i);
  await page.screenshot({ path: `${SHOTS}/02-validation.png` });
});

test('Add Interface menu opens and lists interface options', async ({ page }) => {
  await page.getByLabel('Add Interface').click();
  const menu = page.getByRole('menu');
  await expect(menu).toBeVisible();
  await expect(page.getByRole('menuitem').first()).toBeVisible();
  await page.screenshot({ path: `${SHOTS}/03-add-interface-menu.png` });
});

test('adding an interface and opening its settings shows the DetailDialog', async ({ page }) => {
  await page.getByLabel('Add Interface').click();
  await page.getByRole('menuitem').first().click();
  // The added node exposes a settings (cog) IconButton that opens DetailDialog.
  await page.locator('[data-testid="SettingsIcon"]').first().click();
  const dialog = page.getByRole('dialog');
  await expect(dialog).toBeVisible();
  await page.screenshot({ path: `${SHOTS}/04-detail-dialog.png` });
});
