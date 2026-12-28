import { expect } from '@playwright/test';

export const API_BASE = process.env.PW_API_BASE || 'http://localhost:8081/api';

export function getCreds(role) {
  const key = role.toUpperCase();
  const username = process.env[`PW_${key}_USER`] || '';
  const password = process.env[`PW_${key}_PASS`] || '';
  return { username, password, present: Boolean(username && password) };
}

export async function loginViaUi(page, username, password) {
  await page.goto('/login');
  await page.getByLabel('Username or Email').fill(username);
  await page.getByLabel('Password').fill(password);
  await page.getByRole('button', { name: 'Sign In' }).click();
  await expect(page).toHaveURL(/\/dashboard$/);
  await expect(page.getByRole('heading', { name: /^Welcome,/ })).toBeVisible();
}

export async function logoutViaUi(page) {
  await page.getByRole('button', { name: 'Logout' }).click();
  await expect(page).toHaveURL(/\/login$/);
}

export async function deleteCurrentReportViaUi(page) {
  page.once('dialog', (dialog) => dialog.accept());
  await page.getByRole('button', { name: 'Delete Report' }).click();
  await expect(page).toHaveURL(/\/(lost|found)-items$/);
}

export function extractIdFromUrl(url, kind) {
  const match = url.match(new RegExp(`/${kind}-items/(\\d+)`));
  return match ? match[1] : null;
}

// Valid minimal 1x1 PNG buffer (no dangerous content)
export function validPngBuffer() {
  return Buffer.from(
    '89504e470d0a1a0a0000000d49484452000000010000000108060000001f15c489' +
      '0000000a49444154789c63000100000500010d0a2db40000000049454e44ae426082',
    'hex'
  );
}

// Valid minimal JPEG header + EOI buffer
export function validJpegBuffer() {
  return Buffer.from([
    0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10, 0x4a, 0x46, 0x49, 0x46, 0x00, 0x01,
    0x01, 0x01, 0x00, 0x48, 0x00, 0x48, 0x00, 0x00, 0xff, 0xd9,
  ]);
}

// Oversized (> 5 MB) PNG-prefixed buffer
export function oversizedPngBuffer() {
  const png = validPngBuffer();
  const buf = Buffer.alloc(5 * 1024 * 1024 + 1024, 0);
  png.copy(buf, 0);
  return buf;
}

export function todayDateString() {
  return new Date().toISOString().split('T')[0];
}
