import { expect, test } from '@playwright/test';
import {
  deleteCurrentReportViaUi,
  extractIdFromUrl,
  getCreds,
  loginViaUi,
  logoutViaUi,
  todayDateString,
} from './helpers/test-helpers.js';

test.describe('Role-Based Access Control (STUDENT, FACULTY, ADMIN)', () => {
  test('STUDENT cannot access /admin, /faculty, or edit another user report', async ({ page }) => {
    const student = getCreds('student');
    test.skip(!student.present, 'Set PW_STUDENT_USER and PW_STUDENT_PASS env vars to run.');

    await loginViaUi(page, student.username, student.password);

    // Dashboard RBAC endpoint checks
    await page.getByRole('button', { name: 'Test Faculty Endpoint' }).click();
    await expect(page.getByRole('status')).toContainText('HTTP 403');
    await page.getByRole('button', { name: 'Test Admin Endpoint' }).click();
    await expect(page.getByRole('status')).toContainText('HTTP 403');

    // Protected route denial
    await page.goto('/admin');
    await expect(page.getByRole('heading', { name: 'Access Denied' })).toBeVisible();
    await page.goto('/faculty');
    await expect(page.getByRole('heading', { name: 'Access Denied' })).toBeVisible();

    // Sample report owned by another user -> no Edit/Delete or Admin controls
    await page.goto('/lost-items/1');
    await expect(page.getByRole('heading', { name: 'Black Backpack', level: 1 })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Edit Report' })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Delete Report' })).toHaveCount(0);
    await expect(page.getByRole('heading', { name: 'Admin Status Controls' })).toHaveCount(0);
  });

  test('FACULTY can access /faculty, cannot access /admin, and cannot edit another user report', async ({ page }) => {
    const faculty = getCreds('faculty');
    test.skip(!faculty.present, 'Set PW_FACULTY_USER and PW_FACULTY_PASS env vars to run.');

    await loginViaUi(page, faculty.username, faculty.password);

    await page.goto('/faculty');
    await expect(page.locator('.alert-success')).toContainText('GRANTED');

    await page.goto('/admin');
    await expect(page.getByRole('heading', { name: 'Access Denied' })).toBeVisible();

    await page.goto('/lost-items/1');
    await expect(page.getByRole('heading', { name: 'Black Backpack', level: 1 })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Edit Report' })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Delete Report' })).toHaveCount(0);
    await expect(page.getByRole('heading', { name: 'Admin Status Controls' })).toHaveCount(0);
  });

  test('ADMIN updates status on PW_TEST_ report and sees 409 conflict protecting sample Black Backpack', async ({ page }) => {
    const student = getCreds('student');
    const admin = getCreds('admin');
    test.skip(!student.present || !admin.present, 'Set PW_STUDENT_* and PW_ADMIN_* env vars to run.');

    const title = `PW_TEST_RBAC_${Date.now()}`;
    let createdId = null;

    // 1. STUDENT creates test report
    await loginViaUi(page, student.username, student.password);
    await page.goto('/report-lost');
    await page.getByLabel('Item Name *').fill(title);
    await page.getByLabel('Category *').selectOption('BOOKS');
    await page.getByLabel('Lost Location *').fill('PW RBAC Library');
    await page.getByLabel('Date Lost *').fill(todayDateString());
    await page.getByLabel('Description *').fill('PW_TEST RBAC ownership and admin status verification.');
    await page.getByRole('button', { name: 'Submit Lost Report' }).click();
    await expect(page).toHaveURL(/\/lost-items\/\d+$/);
    createdId = extractIdFromUrl(page.url(), 'lost');
    await expect(page.getByRole('heading', { name: 'Admin Status Controls' })).toHaveCount(0);
    await logoutViaUi(page);

    try {
      // 2. ADMIN logs in, sees Admin Console, updates status on PW_TEST_ report
      await loginViaUi(page, admin.username, admin.password);
      await page.goto('/admin');
      await expect(page.locator('.alert-success')).toContainText('GRANTED');

      await page.goto(`/lost-items/${createdId}`);
      await expect(page.getByRole('heading', { name: 'Admin Status Controls' })).toBeVisible();
      await page.getByLabel('Report Status').selectOption('CLOSED');
      await page.getByLabel('Item Status').selectOption('CLOSED');
      await page.getByRole('button', { name: 'Update Status' }).click();
      await expect(page.locator('.alert-success')).toContainText(/status updated/i);
      await expect(page.getByText('Report: CLOSED')).toBeVisible();

      // 3. ADMIN attempts to delete referenced sample Black Backpack (LOST_ID=1) -> expects 409 Conflict
      await page.goto('/lost-items/1');
      await expect(page.getByRole('heading', { name: 'Black Backpack', level: 1 })).toBeVisible();
      page.once('dialog', (dialog) => dialog.accept());
      await page.getByRole('button', { name: 'Delete Report' }).click();
      await expect(page.locator('.alert-error')).toContainText(/cannot be deleted|referenced/i);
      await expect(page.getByRole('heading', { name: 'Black Backpack', level: 1 })).toBeVisible();

      // 4. Clean up ONLY the PW_TEST_ report
      await page.goto(`/lost-items/${createdId}`);
      await deleteCurrentReportViaUi(page);
      createdId = null;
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
