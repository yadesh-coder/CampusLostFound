import { expect, test } from '@playwright/test';
import {
  deleteCurrentReportViaUi,
  extractIdFromUrl,
  getCreds,
  loginViaUi,
  todayDateString,
  validJpegBuffer,
} from './helpers/test-helpers.js';

test.describe('Found Items End-to-End', () => {
  test('sample found reports load and details open', async ({ page }) => {
    const creds = getCreds('student');
    test.skip(!creds.present, 'Set PW_STUDENT_USER and PW_STUDENT_PASS env vars to run.');

    await loginViaUi(page, creds.username, creds.password);
    await page.getByRole('link', { name: 'Found Items' }).click();
    await expect(page).toHaveURL(/\/found-items$/);
    await expect(page.getByRole('heading', { name: 'Black Backpack' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Blue College ID Card' })).toBeVisible();

    await page.getByRole('article').filter({ hasText: 'Blue College ID Card' }).getByRole('link', { name: 'View Details' }).click();
    await expect(page).toHaveURL(/\/found-items\/\d+$/);
    await expect(page.getByRole('heading', { name: 'Blue College ID Card', level: 1 })).toBeVisible();
    await expect(
      page.locator('.detail-info .info-box').filter({ hasText: 'Found Location' }).locator('.info-value')
    ).toContainText('Main Block');
  });

  test('create, validate, upload JPEG, view in My Reports, edit, and delete PW_TEST_ found report', async ({ page }) => {
    const creds = getCreds('student');
    test.skip(!creds.present, 'Set PW_STUDENT_USER and PW_STUDENT_PASS env vars to run.');

    const title = `PW_TEST_Found_${Date.now()}`;
    const updatedLoc = 'PW Test Updated Hall';
    let createdId = null;

    await loginViaUi(page, creds.username, creds.password);
    await page.goto('/report-found');

    // Required-field validation
    await page.getByRole('button', { name: 'Submit Found Report' }).click();
    await expect(page.getByText('Item name must be at least 2 characters.')).toBeVisible();
    await expect(page.getByText('Description must be at least 5 characters.')).toBeVisible();
    await expect(page.getByText('Location must be at least 2 characters.')).toBeVisible();

    try {
      await page.getByLabel('Item Name *').fill(title);
      await page.getByLabel('Category *').selectOption('KEYS');
      await page.getByLabel('Found Location *').fill('PW Test Gate');
      await page.getByLabel('Date Found *').fill(todayDateString());
      await page.getByLabel('Description *').fill('PW_TEST automated found item verification.');
      await page.locator('#rep-image').setInputFiles({
        name: 'pw-found.jpg',
        mimeType: 'image/jpeg',
        buffer: validJpegBuffer(),
      });
      await page.getByRole('button', { name: 'Submit Found Report' }).click();

      await expect(page).toHaveURL(/\/found-items\/\d+$/);
      createdId = extractIdFromUrl(page.url(), 'found');
      await expect(page.getByRole('heading', { name: title })).toBeVisible();
      await expect(page.locator('img.detail-image')).toBeVisible();

      // Verify in My Reports (Found tab)
      await page.getByRole('link', { name: 'My Reports' }).click();
      await page.getByRole('button', { name: /^Found Reports/ }).click();
      await expect(page.getByRole('heading', { name: title })).toBeVisible();
      await page.getByRole('article').filter({ hasText: title }).getByRole('link', { name: 'View Details' }).click();

      // Edit own report
      await page.getByRole('button', { name: 'Edit Report' }).click();
      await page.getByLabel('Found Location *').fill(updatedLoc);
      await page.getByRole('button', { name: 'Save Changes' }).click();
      await expect(page.locator('.alert-success')).toContainText(/updated/i);
      await expect(page.getByText(updatedLoc)).toBeVisible();

      // Delete own test report
      await deleteCurrentReportViaUi(page);
      createdId = null;
      await expect(page.getByRole('heading', { name: title })).toHaveCount(0);
    } finally {
      if (createdId) {
        await page.goto(`/found-items/${createdId}`);
        const delBtn = page.getByRole('button', { name: 'Delete Report' });
        const canDelete = await delBtn.waitFor({ state: 'visible', timeout: 5000 }).then(() => true).catch(() => false);
        if (canDelete) {
          await deleteCurrentReportViaUi(page);
        } else {
          console.error(`CLEANUP_REMAINING_FOUND_ID=${createdId}`);
        }
      }
    }
  });
});
