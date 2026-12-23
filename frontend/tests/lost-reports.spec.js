import { expect, test } from '@playwright/test';
import {
  deleteCurrentReportViaUi,
  extractIdFromUrl,
  getCreds,
  loginViaUi,
  todayDateString,
  validPngBuffer,
} from './helpers/test-helpers.js';

test.describe('Lost Items End-to-End', () => {
  test('sample lost reports load, details open, and missing report shows 404 message', async ({ page }) => {
    const creds = getCreds('student');
    test.skip(!creds.present, 'Set PW_STUDENT_USER and PW_STUDENT_PASS env vars to run.');

    await loginViaUi(page, creds.username, creds.password);
    await page.getByRole('link', { name: 'Lost Items' }).click();
    await expect(page).toHaveURL(/\/lost-items$/);
    await expect(page.getByRole('heading', { name: 'Black Backpack' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'College ID Card' })).toBeVisible();

    await page.getByRole('article').filter({ hasText: 'Black Backpack' }).getByRole('link', { name: 'View Details' }).click();
    await expect(page).toHaveURL(/\/lost-items\/\d+$/);
    await expect(page.getByRole('heading', { name: 'Black Backpack', level: 1 })).toBeVisible();
    await expect(
      page.locator('.detail-info .info-box').filter({ hasText: 'Lost Location' }).locator('.info-value')
    ).toContainText('Computer Lab');

    // Missing report shows 404 error cleanly
    await page.goto('/lost-items/999999');
    await expect(page.locator('.alert-error')).toContainText(/not found/i);
  });

  test('create, validate, upload PNG, view in My Reports, edit, and delete PW_TEST_ lost report', async ({ page }) => {
    const creds = getCreds('student');
    test.skip(!creds.present, 'Set PW_STUDENT_USER and PW_STUDENT_PASS env vars to run.');

    const title = `PW_TEST_Lost_${Date.now()}`;
    const updatedDesc = 'PW_TEST updated lost report description verified by Playwright.';
    let createdId = null;

    await loginViaUi(page, creds.username, creds.password);
    await page.goto('/report-lost');

    // Required-field validation
    await page.getByRole('button', { name: 'Submit Lost Report' }).click();
    await expect(page.getByText('Item name must be at least 2 characters.')).toBeVisible();
    await expect(page.getByText('Description must be at least 5 characters.')).toBeVisible();
    await expect(page.getByText('Location must be at least 2 characters.')).toBeVisible();

    try {
      await page.getByLabel('Item Name *').fill(title);
      await page.getByLabel('Category *').selectOption('ELECTRONICS');
      await page.getByLabel('Lost Location *').fill('PW Test Lab');
      await page.getByLabel('Date Lost *').fill(todayDateString());
      await page.getByLabel('Color (optional)').fill('Black');
      await page.getByLabel('Brand (optional)').fill('TestBrand');
      await page.getByLabel('Description *').fill('PW_TEST automated lost item verification.');
      await page.locator('#rep-image').setInputFiles({
        name: 'pw-lost.png',
        mimeType: 'image/png',
        buffer: validPngBuffer(),
      });
      await page.getByRole('button', { name: 'Submit Lost Report' }).click();

      await expect(page).toHaveURL(/\/lost-items\/\d+$/);
      createdId = extractIdFromUrl(page.url(), 'lost');
      await expect(page.getByRole('heading', { name: title })).toBeVisible();

      // Verify uploaded image renders
      const img = page.locator('img.detail-image');
      await expect(img).toBeVisible();
      const loaded = await img.evaluate((el) => el.complete && el.naturalWidth > 0);
      expect(loaded).toBeTruthy();

      // Verify visible in My Reports
      await page.getByRole('link', { name: 'My Reports' }).click();
      await expect(page.getByRole('heading', { name: title })).toBeVisible();
      await page.getByRole('article').filter({ hasText: title }).getByRole('link', { name: 'View Details' }).click();

      // Edit own report
      await page.getByRole('button', { name: 'Edit Report' }).click();
      await page.getByLabel('Description *').fill(updatedDesc);
      await page.getByRole('button', { name: 'Save Changes' }).click();
      await expect(page.locator('.alert-success')).toContainText(/updated/i);
      await expect(page.getByText(updatedDesc)).toBeVisible();

      // Delete own test report
      await deleteCurrentReportViaUi(page);
      createdId = null;
      await expect(page.getByRole('heading', { name: title })).toHaveCount(0);
    } finally {
      if (createdId) {
        await page.goto(`/lost-items/${createdId}`);
        const delBtn = page.getByRole('button', { name: 'Delete Report' });
        const canDelete = await delBtn.waitFor({ state: 'visible', timeout: 5000 }).then(() => true).catch(() => false);
        if (canDelete) {
          await deleteCurrentReportViaUi(page);
        } else {
          console.error(`CLEANUP_REMAINING_LOST_ID=${createdId}`);
        }
      }
    }
  });
});
