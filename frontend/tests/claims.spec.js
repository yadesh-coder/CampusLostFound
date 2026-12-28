import { expect, test } from '@playwright/test';

const API_BASE = process.env.PW_API_BASE || 'http://localhost:8081/api';

const STUDENT_USER = {
  userId: 101,
  username: 'alice_student',
  fullName: 'Alice Student',
  email: 'alice.private@campus.edu',
  phone: '9990001111',
  role: 'STUDENT',
  department: 'Computer Science',
  academicYear: 3,
  active: true,
};

const FACULTY_USER = {
  userId: 150,
  username: 'dr_sharma',
  fullName: 'Dr. Sharma',
  email: 'sharma.private@campus.edu',
  phone: '8881112222',
  role: 'FACULTY',
  department: 'Physics',
  academicYear: null,
  active: true,
};

const ADMIN_USER = {
  userId: 1,
  username: 'campus_admin',
  fullName: 'Campus Admin',
  email: 'admin.private@campus.edu',
  phone: '7770003333',
  role: 'ADMIN',
  department: 'Administration',
  academicYear: null,
  active: true,
};

const ACTIVE_FOUND_REPORT = {
  foundId: 1,
  itemId: 100,
  itemName: 'Black Backpack',
  category: 'BAG',
  description: 'Laptop backpack found near row 3 desk.',
  color: 'Black',
  brand: 'Wildcraft',
  identificationDetails: 'Blue rubber keychain',
  imageUrl: null,
  itemStatus: 'FOUND',
  foundLocation: 'Computer Lab',
  foundDate: '2026-12-11',
  reportStatus: 'ACTIVE',
  reporterId: 202,
  reporterName: 'Bob Finder',
  reporterUsername: 'bob_finder',
  createdAt: '2026-12-11T10:00:00',
  updatedAt: '2026-12-11T10:00:00',
};

const MY_LOST_REPORT = {
  lostId: 2,
  itemId: 200,
  itemName: 'Black Backpack',
  category: 'BAG',
  description: 'Lost laptop backpack in lab.',
  color: 'Black',
  brand: 'Wildcraft',
  identificationDetails: 'Blue keychain',
  imageUrl: null,
  itemStatus: 'LOST',
  lostLocation: 'Computer Lab',
  lostDate: '2026-12-10',
  reportStatus: 'ACTIVE',
  reporterId: 101,
  reporterName: 'Alice Student',
  reporterUsername: 'alice_student',
  createdAt: '2026-12-10T09:00:00',
  updatedAt: '2026-12-10T09:00:00',
};

const PENDING_CLAIM_A = {
  claimId: 10,
  status: 'PENDING',
  claimDescription: 'Blue rubber keychain on the front zipper and Python notebook inside.',
  reviewNote: null,
  reviewedAt: null,
  createdAt: '2026-12-14T10:00:00',
  updatedAt: '2026-12-14T10:00:00',
  claimant: { userId: 101, fullName: 'Alice Student', username: 'alice_student' },
  reviewedBy: null,
  foundReport: ACTIVE_FOUND_REPORT,
  lostReport: MY_LOST_REPORT,
};

const PENDING_CLAIM_B = {
  claimId: 11,
  status: 'PENDING',
  claimDescription: 'Black bag left during lab session on row 3.',
  reviewNote: null,
  reviewedAt: null,
  createdAt: '2026-12-14T11:00:00',
  updatedAt: '2026-12-14T11:00:00',
  claimant: { userId: 150, fullName: 'Dr. Sharma', username: 'dr_sharma' },
  reviewedBy: null,
  foundReport: ACTIVE_FOUND_REPORT,
  lostReport: null,
};

const ADMIN_OWN_CLAIM = {
  claimId: 12,
  status: 'PENDING',
  claimDescription: 'Admin own submitted claim should not be self-reviewable.',
  reviewNote: null,
  reviewedAt: null,
  createdAt: '2026-12-14T12:00:00',
  updatedAt: '2026-12-14T12:00:00',
  claimant: { userId: 1, fullName: 'Campus Admin', username: 'campus_admin' },
  reviewedBy: null,
  foundReport: ACTIVE_FOUND_REPORT,
  lostReport: null,
};

const APPROVED_CLAIM = {
  ...PENDING_CLAIM_A,
  status: 'APPROVED',
  reviewNote: 'Serial number verified.',
  reviewedAt: '2026-12-15T09:00:00',
  reviewedBy: { userId: 1, fullName: 'Campus Admin', username: 'campus_admin' },
  foundReport: { ...ACTIVE_FOUND_REPORT, reportStatus: 'CLAIMED', itemStatus: 'CLAIMED' },
};

const AUTO_REJECTED_CLAIM = {
  ...PENDING_CLAIM_B,
  status: 'REJECTED',
  reviewNote: 'Another claim for this item was approved.',
  reviewedAt: '2026-12-15T09:00:00',
  reviewedBy: { userId: 1, fullName: 'Campus Admin', username: 'campus_admin' },
  foundReport: { ...ACTIVE_FOUND_REPORT, reportStatus: 'CLAIMED', itemStatus: 'CLAIMED' },
};

async function seedAuth(page, user) {
  await page.addInitScript(() => {
    window.localStorage.setItem('campus_lf_token', 'mock-jwt-token-m7-phase-c');
  });
  await page.route(`${API_BASE}/auth/me`, async (route) => {
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(user) });
  });
}

test.describe('Milestone 7 Phase C — Claim Management UI', () => {
  test('unauthenticated users are redirected from claim routes to /login', async ({ page }) => {
    await page.goto('/claims/new?foundId=1');
    await expect(page).toHaveURL(/\/login$/);

    await page.goto('/my-claims');
    await expect(page).toHaveURL(/\/login$/);

    await page.goto('/admin/claims');
    await expect(page).toHaveURL(/\/login$/);
  });

  test('student validates and submits a claim with optional lost report from found detail page', async ({ page }) => {
    await seedAuth(page, STUDENT_USER);
    let submittedPayload = null;

    await page.route(`${API_BASE}/found-reports/1`, async (route) => {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ACTIVE_FOUND_REPORT) });
    });
    await page.route(`${API_BASE}/matches/found/1`, async (route) => {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify([]) });
    });
    await page.route(`${API_BASE}/lost-reports/mine`, async (route) => {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify([MY_LOST_REPORT]) });
    });
    await page.route(`${API_BASE}/claims**`, async (route) => {
      if (route.request().method() === 'POST') {
        submittedPayload = JSON.parse(route.request().postData() || '{}');
        await route.fulfill({ status: 201, contentType: 'application/json', body: JSON.stringify(PENDING_CLAIM_A) });
        return;
      }
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify([PENDING_CLAIM_A]) });
    });

    await page.goto('/found-items/1');
    await expect(page.getByRole('heading', { name: 'Black Backpack', level: 1 })).toBeVisible();
    await expect(page.locator('.navbar').getByRole('link', { name: 'My Claims' })).toBeVisible();
    await expect(page.locator('.navbar').getByRole('link', { name: 'Claim Review' })).toHaveCount(0);

    await page.getByRole('link', { name: 'Claim This Item' }).click();
    await expect(page).toHaveURL(/\/claims\/new\?foundId=1$/);

    // Client-side validation (< 10 chars)
    await page.getByLabel(/Ownership Details/).fill('too short');
    await page.getByRole('button', { name: 'Submit Claim' }).click();
    await expect(page.getByText('Ownership details must be between 10 and 1000 characters.')).toBeVisible();

    // Valid submission with optional lost report
    await page.getByLabel(/Ownership Details/).fill('Blue rubber keychain on the front zipper and Python notebook inside.');
    await page.getByLabel('Link Your Lost Report (optional)').selectOption('2');
    await page.getByRole('button', { name: 'Submit Claim' }).click();

    await expect(page).toHaveURL(/\/my-claims$/);
    await expect(page.getByText(/Claim #10 submitted successfully/)).toBeVisible();
    expect(submittedPayload).toEqual({
      foundId: 1,
      lostId: 2,
      claimDescription: 'Blue rubber keychain on the front zipper and Python notebook inside.',
    });

    // Privacy check
    const bodyText = await page.locator('main').innerText();
    expect(bodyText).not.toContain('alice.private@campus.edu');
    expect(bodyText).not.toContain('9990001111');
  });

  test('faculty can submit a claim and cannot access /admin/claims', async ({ page }) => {
    await seedAuth(page, FACULTY_USER);

    await page.route(`${API_BASE}/found-reports/1`, async (route) => {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ACTIVE_FOUND_REPORT) });
    });
    await page.route(`${API_BASE}/lost-reports/mine`, async (route) => {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify([]) });
    });
    await page.route(`${API_BASE}/claims**`, async (route) => {
      if (route.request().method() === 'POST') {
        await route.fulfill({ status: 201, contentType: 'application/json', body: JSON.stringify(PENDING_CLAIM_B) });
        return;
      }
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify([PENDING_CLAIM_B]) });
    });

    await page.goto('/admin/claims');
    await expect(page.getByRole('heading', { name: 'Access Denied' })).toBeVisible();
    await expect(page.locator('.navbar').getByRole('link', { name: 'Claim Review' })).toHaveCount(0);

    await page.goto('/claims/new?foundId=1');
    await page.getByLabel(/Ownership Details/).fill('Faculty black bag left during lab session on row 3.');
    await page.getByRole('button', { name: 'Submit Claim' }).click();
    await expect(page).toHaveURL(/\/my-claims$/);
    await expect(page.getByTestId('claim-card-11')).toBeVisible();
  });

  test('self-claim is prevented in both detail page and submit claim page', async ({ page }) => {
    const ownerUser = { ...STUDENT_USER, userId: 202, username: 'bob_finder', fullName: 'Bob Finder' };
    await seedAuth(page, ownerUser);

    await page.route(`${API_BASE}/found-reports/1`, async (route) => {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(ACTIVE_FOUND_REPORT) });
    });
    await page.route(`${API_BASE}/matches/found/1`, async (route) => {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify([]) });
    });
    await page.route(`${API_BASE}/lost-reports/mine`, async (route) => {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify([]) });
    });

    await page.goto('/found-items/1');
    await expect(page.getByRole('heading', { name: 'Black Backpack', level: 1 })).toBeVisible();
    await expect(page.getByRole('link', { name: 'Claim This Item' })).toHaveCount(0);

    await page.goto('/claims/new?foundId=1');
    await expect(page.getByText('You cannot submit a claim for a found report you created.')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Submit Claim' })).toHaveCount(0);
  });

  test('my claims handles loading, error retry, empty state, tabs, and withdraw ownership rules', async ({ page }) => {
    await seedAuth(page, STUDENT_USER);
    let getAttempt = 0;
    const myApprovedClaim = { ...APPROVED_CLAIM, claimId: 13 };
    let claimsData = [PENDING_CLAIM_A, myApprovedClaim];

    await page.route(`${API_BASE}/claims**`, async (route) => {
      const req = route.request();
      if (req.method() === 'DELETE' && req.url().endsWith('/claims/10')) {
        claimsData = [myApprovedClaim];
        await route.fulfill({ status: 204 });
        return;
      }
      if (req.url().endsWith('/claims/mine')) {
        getAttempt += 1;
        if (getAttempt === 1) {
          await new Promise((r) => setTimeout(r, 200));
          await route.fulfill({
            status: 500,
            contentType: 'application/json',
            body: JSON.stringify({ message: 'Temporary claim service error.' }),
          });
          return;
        }
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify(claimsData),
        });
      }
    });

    await page.goto('/my-claims');
    await expect(page.getByText('Loading your claims…')).toBeVisible();
    await expect(page.getByText('Temporary claim service error.')).toBeVisible();

    await page.getByRole('button', { name: 'Retry' }).click();
    await expect(page.getByTestId('claim-card-10')).toBeVisible();
    await expect(page.getByTestId('claim-card-13')).toBeVisible();
    // Approved claim never renders Withdraw Claim button
    await expect(page.getByTestId('claim-card-13').getByRole('button', { name: 'Withdraw Claim' })).toHaveCount(0);

    await page.getByRole('tab', { name: /^REJECTED/ }).click();
    await expect(page.getByRole('heading', { name: 'No Claims Found' })).toBeVisible();

    await page.getByRole('tab', { name: /^PENDING/ }).click();
    page.once('dialog', (dialog) => dialog.accept());
    await page.getByTestId('claim-card-10').getByRole('button', { name: 'Withdraw Claim' }).click();
    await expect(page.getByText('Claim #10 was withdrawn.')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Withdraw Claim' })).toHaveCount(0);
  });

  test('admin reviews competing claims with approval auto-rejection note, rejection, and self-review block', async ({ page }) => {
    await seedAuth(page, ADMIN_USER);
    let claimsState = [PENDING_CLAIM_A, PENDING_CLAIM_B, ADMIN_OWN_CLAIM];
    let lastFilter = null;
    let lastReview = null;

    await page.route(`${API_BASE}/claims**`, async (route) => {
      const req = route.request();
      const url = new URL(req.url());
      if (req.method() === 'PATCH' && req.url().includes('/review')) {
        lastReview = { url: req.url(), body: JSON.parse(req.postData() || '{}') };
        if (req.url().endsWith('/claims/10/review')) {
          claimsState = [APPROVED_CLAIM, AUTO_REJECTED_CLAIM, ADMIN_OWN_CLAIM];
          await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(APPROVED_CLAIM) });
          return;
        }
      }
      lastFilter = url.searchParams.get('status') || 'ALL';
      const filtered = lastFilter === 'ALL'
        ? claimsState
        : claimsState.filter((c) => c.status === lastFilter);
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(filtered) });
    });

    await page.goto('/admin/claims');
    await expect(page.locator('.navbar').getByRole('link', { name: 'Claim Review' })).toBeVisible();
    await expect(page.locator('.section-header').getByText(/automatically rejects all other pending claims/i)).toBeVisible();

    // Admin cannot review own claim
    const selfCard = page.getByTestId('claim-card-12');
    await expect(selfCard).toContainText('Administrators cannot review their own claims.');
    await expect(selfCard.getByRole('button', { name: 'Approve Claim' })).toHaveCount(0);

    // Privacy check on admin console
    const text = await page.locator('main').innerText();
    expect(text).not.toContain('alice.private@campus.edu');
    expect(text).not.toContain('sharma.private@campus.edu');
    expect(text).not.toContain('9990001111');

    // Approve claim #10 with note -> competing claim #11 becomes REJECTED
    const card10 = page.getByTestId('claim-card-10');
    await card10.getByLabel(/Review Note/).fill('Serial number verified.');
    page.once('dialog', (dialog) => dialog.accept());
    await card10.getByRole('button', { name: 'Approve Claim' }).click();

    await expect(page.getByText(/Claim #10 approved\. Found Report #1 is now CLAIMED/)).toBeVisible();
    expect(lastReview.body).toEqual({ decision: 'APPROVED', reviewNote: 'Serial number verified.' });

    // Switch to REJECTED tab -> confirm competing claim #11 shows exact auto-rejection note
    await page.getByRole('tab', { name: 'REJECTED' }).click();
    await expect.poll(() => lastFilter).toBe('REJECTED');
    await expect(page.getByTestId('claim-card-11')).toContainText('Another claim for this item was approved.');
  });

  test('admin can manually reject a pending claim with review note', async ({ page }) => {
    await seedAuth(page, ADMIN_USER);
    let claimsState = [PENDING_CLAIM_B];
    let patched = null;

    await page.route(`${API_BASE}/claims**`, async (route) => {
      const req = route.request();
      if (req.method() === 'PATCH' && req.url().endsWith('/claims/11/review')) {
        patched = JSON.parse(req.postData() || '{}');
        const rejected = {
          ...PENDING_CLAIM_B,
          status: 'REJECTED',
          reviewNote: patched.reviewNote,
          reviewedAt: '2026-12-15T10:00:00',
          reviewedBy: { userId: 1, fullName: 'Campus Admin', username: 'campus_admin' },
        };
        claimsState = [rejected];
        await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(rejected) });
        return;
      }
      const status = new URL(req.url()).searchParams.get('status') || 'ALL';
      const filtered = status === 'ALL' ? claimsState : claimsState.filter((c) => c.status === status);
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(filtered) });
    });

    await page.goto('/admin/claims');
    const card = page.getByTestId('claim-card-11');
    await card.getByLabel(/Review Note/).fill('Description did not match item.');
    page.once('dialog', (dialog) => dialog.accept());
    await card.getByRole('button', { name: 'Reject Claim' }).click();

    await expect(page.getByText('Claim #11 rejected.')).toBeVisible();
    expect(patched).toEqual({ decision: 'REJECTED', reviewNote: 'Description did not match item.' });

    await page.getByRole('tab', { name: 'REJECTED' }).click();
    await expect(page.getByTestId('claim-card-11')).toContainText('Description did not match item.');
  });

  test('student is denied access to /admin/claims', async ({ page }) => {
    await seedAuth(page, STUDENT_USER);
    await page.goto('/admin/claims');
    await expect(page.getByRole('heading', { name: 'Access Denied' })).toBeVisible();
  });
});
