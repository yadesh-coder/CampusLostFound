import { expect, test } from '@playwright/test';
import { getCreds, loginViaUi, logoutViaUi } from './helpers/test-helpers.js';

test.describe('Authentication & Route Protection', () => {
  test('login page loads cleanly', async ({ page }) => {
    await page.goto('/login');
    await expect(page.getByRole('heading', { name: 'Login' })).toBeVisible();
    await expect(page.getByLabel('Username or Email')).toBeVisible();
    await expect(page.getByLabel('Password')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Sign In' })).toBeVisible();
  });

  test('login form shows validation errors when submitted empty', async ({ page }) => {
    await page.goto('/login');
    await page.getByRole('button', { name: 'Sign In' }).click();
    await expect(page.getByText('Username or email is required.')).toBeVisible();
    await expect(page.getByText('Password is required.')).toBeVisible();
  });

  test('invalid credentials show error alert', async ({ page }) => {
    await page.goto('/login');
    await page.getByLabel('Username or Email').fill('nonexistent_pw_user');
    await page.getByLabel('Password').fill('InvalidPassword999');
    await page.getByRole('button', { name: 'Sign In' }).click();
    await expect(page.getByRole('alert')).toContainText(/invalid username or password/i);
    await expect(page).toHaveURL(/\/login$/);
  });

  test('registration form validates required fields and blocks ADMIN option', async ({ page }) => {
    await page.goto('/register');
    const roleOptions = await page.getByLabel('Account Role').locator('option').allTextContents();
    expect(roleOptions).toContain('Student');
    expect(roleOptions).toContain('Faculty');
    expect(roleOptions.join(' ')).not.toMatch(/admin/i);

    await page.getByRole('button', { name: 'Create Account' }).click();
    await expect(page.getByText('Full name must be at least 2 characters.')).toBeVisible();
    await expect(page.getByText('Please enter a valid email address.')).toBeVisible();
    await expect(page.getByText('Phone number must be exactly 10 digits.')).toBeVisible();
    await expect(page.getByText(/Username must be 4/i)).toBeVisible();
    await expect(page.getByText('Password must be at least 8 characters long.')).toBeVisible();
  });

  test('protected routes redirect unauthenticated users to login', async ({ page }) => {
    const routes = [
      '/dashboard',
      '/lost-items',
      '/found-items',
      '/my-reports',
      '/report-lost',
      '/report-found',
      '/faculty',
      '/admin',
    ];
    for (const route of routes) {
      await page.goto(route);
      await expect(page).toHaveURL(/\/login$/);
    }
  });

  test('valid STUDENT login, session persistence, and logout', async ({ page }) => {
    const creds = getCreds('student');
    test.skip(!creds.present, 'Set PW_STUDENT_USER and PW_STUDENT_PASS env vars to run live STUDENT login test.');

    await loginViaUi(page, creds.username, creds.password);
    await expect(page.locator('.navbar .role-pill.role-student')).toHaveText('STUDENT');

    // Verify token persists across reload
    await page.reload();
    await expect(page).toHaveURL(/\/dashboard$/);
    await expect(page.getByRole('heading', { name: /^Welcome,/ })).toBeVisible();

    await logoutViaUi(page);
    await page.goto('/dashboard');
    await expect(page).toHaveURL(/\/login$/);
  });

  test('valid FACULTY login and logout', async ({ page }) => {
    const creds = getCreds('faculty');
    test.skip(!creds.present, 'Set PW_FACULTY_USER and PW_FACULTY_PASS env vars to run live FACULTY login test.');

    await loginViaUi(page, creds.username, creds.password);
    await expect(page.locator('.navbar .role-pill.role-faculty')).toHaveText('FACULTY');
    await expect(page.getByRole('link', { name: 'Faculty Portal' })).toBeVisible();
    await expect(page.getByRole('link', { name: 'Admin Console' })).toHaveCount(0);

    await logoutViaUi(page);
  });

  test('valid ADMIN login and logout', async ({ page }) => {
    const creds = getCreds('admin');
    test.skip(!creds.present, 'Set PW_ADMIN_USER and PW_ADMIN_PASS env vars to run live ADMIN login test.');

    await loginViaUi(page, creds.username, creds.password);
    await expect(page.locator('.navbar .role-pill.role-admin')).toHaveText('ADMIN');
    await expect(page.getByRole('link', { name: 'Faculty Portal' })).toBeVisible();
    await expect(page.getByRole('link', { name: 'Admin Console' })).toBeVisible();

    await logoutViaUi(page);
  });
});
