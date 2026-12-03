import { test, expect } from '@playwright/test';

// Covers the two client-side additions around the canvas:
//  - the design survives a page reload
//  - the "Recent microservices" panel lists past generations and loads one back
const SHOTS = 'screenshots';

const emptyInterfaces = /Click \+ to add an interface/i;

const SEEDED_HISTORY = [
  {
    id: 'gen-seeded-1',
    at: new Date().toISOString(),
    filename: 'orders-service.zip',
    design: {
      project: { artifactId: 'orders-service', framework: 'QUARKUS' },
      interfaces: [{ id: 'ifc-1', type: 'REST', details: ['JSON'], operations: ['CRO'] }],
      backends: [{ id: 'bk-2', type: 'MOCK', detail: 'JSON' }],
      connections: { CRO: ['bk-2'] },
    },
  },
];

test('the design is still on the canvas after a reload', async ({ page }) => {
  await page.goto('/');
  await page.getByLabel('Add Interface').click();
  await page.getByRole('menuitem').first().click();
  await expect(page.getByText(emptyInterfaces)).toHaveCount(0);

  await page.reload();

  // A reload must not wipe the selection.
  await expect(page.getByText(emptyInterfaces)).toHaveCount(0);
  await page.screenshot({ path: `${SHOTS}/05-design-survives-reload.png`, fullPage: true });
});

test('recent microservices panel shows the empty state when nothing was generated', async ({ page }) => {
  await page.goto('/');
  await page.getByRole('button', { name: 'Recent microservices' }).click();

  await expect(page.getByText(/Nothing here yet/i)).toBeVisible();
});

test('a past generation can be loaded back onto the canvas', async ({ page }) => {
  await page.addInitScript((history) => {
    localStorage.setItem('camelbee-history', JSON.stringify(history));
  }, SEEDED_HISTORY);

  await page.goto('/');
  await expect(page.getByText(emptyInterfaces)).toBeVisible();

  await page.getByRole('button', { name: 'Recent microservices' }).click();
  await expect(page.getByText('orders-service')).toBeVisible();
  await page.screenshot({ path: `${SHOTS}/06-history-panel.png` });

  await page.getByRole('button', { name: 'Load orders-service' }).click();

  // Everything the user had selected comes back, not just the cards: the interface with its
  // format and operations, the backend, and the project fields.
  await expect(page.getByText(emptyInterfaces)).toHaveCount(0);
  await expect(page.getByText(/Click \+ to add a backend/i)).toHaveCount(0);
  await expect(page.getByLabel(/Artifact ID/)).toHaveValue('orders-service');
  // The CRO chip on the interface card is the operation that was connected when it was generated.
  await expect(page.getByText('CRO', { exact: true }).first()).toBeVisible();
  await page.screenshot({ path: `${SHOTS}/07-history-loaded.png`, fullPage: true });
});

test('an entry can be removed from the recent list', async ({ page }) => {
  await page.addInitScript((history) => {
    localStorage.setItem('camelbee-history', JSON.stringify(history));
  }, SEEDED_HISTORY);

  await page.goto('/');
  await page.getByRole('button', { name: 'Recent microservices' }).click();
  await page.getByRole('button', { name: 'Remove orders-service' }).click();

  await expect(page.getByText(/Nothing here yet/i)).toBeVisible();
});
