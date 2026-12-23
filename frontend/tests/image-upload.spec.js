import { expect, test } from '@playwright/test';
import {
  deleteCurrentReportViaUi,
  extractIdFromUrl,
  getCreds,
  loginViaUi,
  oversizedPngBuffer,
  todayDateString,
  validJpegBuffer,
  validPngBuffer,
} from './helpers/test-helpers.js';

test.describe('Image Upload Validation', () => {
  test('client rejects unsupported extension and >5MB file', async ({ page }) => {
    const creds = getCreds('student');
    test.skip(!creds.present, 'Set PW_STUDENT_USER and PW_STUDENT_PASS env vars to run.');

    await loginViaUi(page, creds.username, creds.password);
    await page.goto('/report-lost');

    // Unsupported extension (.txt)
    await page.locator('#rep-image').setInputFiles({
      name: 'notes.txt',
      mimeType: 'text/plain',
      buffer: Buffer.from('plain text file'),
    });
    await expect(page.getByText('Only JPEG, PNG, and WebP images are allowed.')).toBeVisible();

    // Oversized file (> 5 MB)
    await page.locator('#rep-image').setInputFiles({
      name: 'huge.png',
      mimeType: 'image/png',
      buffer: oversizedPngBuffer(),
    });
    await expect(page.getByText('Image must not exceed 5 MB.')).toBeVisible();
  });

  test('valid PNG & JPEG replace works and spoofed content is rejected by backend', async ({ page }) => {
    const creds = getCreds('student');
    test.skip(!creds.present, 'Set PW_STUDENT_USER and PW_STUDENT_PASS env vars to run.');

    const title = `PW_TEST_Image_${Date.now()}`;
    let createdId = null;

    await loginViaUi(page, creds.username, creds.password);
    await page.goto('/report-lost');

    try {
      await page.getByLabel('Item Name *').fill(title);
      await page.getByLabel('Category *').selectOption('ACCESSORIES');
      await page.getByLabel('Lost Location *').fill('PW Image Room');
      await page.getByLabel('Date Lost *').fill(todayDateString());
      await page.getByLabel('Description *').fill('PW_TEST image validation report.');
      await page.locator('#rep-image').setInputFiles({
        name: 'valid.png',
        mimeType: 'image/png',
        buffer: validPngBuffer(),
      });
      await page.getByRole('button', { name: 'Submit Lost Report' }).click();

      await expect(page).toHaveURL(/\/lost-items\/\d+$/);
      createdId = extractIdFromUrl(page.url(), 'lost');
      const img = page.locator('img.detail-image');
      await expect(img).toBeVisible();
      const firstSrc = await img.getAttribute('src');
      expect(firstSrc).toMatch(/\.png$/);

      // Replace with valid JPEG
      await page.locator('.detail-media input[type="file"]').setInputFiles({
        name: 'valid.jpg',
        mimeType: 'image/jpeg',
        buffer: validJpegBuffer(),
      });
      await expect(page.locator('.alert-success')).toContainText(/image updated/i);
      const secondSrc = await img.getAttribute('src');
      expect(secondSrc).toMatch(/\.jpg$/);
      expect(secondSrc).not.toEqual(firstSrc);

      // Replace with spoofed file (fake PNG containing plain text) -> backend rejects 400
      await page.locator('.detail-media input[type="file"]').setInputFiles({
        name: 'spoofed.png',
        mimeType: 'image/png',
        buffer: Buffer.from('not really a png image payload'),
      });
      await expect(page.locator('.alert-error')).toContainText(/not a valid png/i);

      // Original valid image reference remains intact
      await expect(img).toHaveAttribute('src', secondSrc);

      await deleteCurrentReportViaUi(page);
      createdId = null;
    } finally {
      if (createdId) {
        await page.goto(`/lost-items/${createdId}`);
        const delBtn = page.getByRole('button', { name: 'Delete Report' });
        if (await delBtn.isVisible().catch(() => false)) {
          await deleteCurrentReportViaUi(page);
        } else {
          console.error(`CLEANUP_REMAINING_LOST_ID=${createdId}`);
        }
      }
    }
  });
});
