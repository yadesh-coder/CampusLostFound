import { expect, test } from '@playwright/test';

const API_BASE = process.env.PW_API_BASE || 'http://localhost:8081/api';

const ADMIN_USER = {
  userId: 1,
  username: 'campus_admin',
  fullName: 'Campus Admin',
  email: 'admin@campus.edu',
  phone: '9000000001',
  role: 'ADMIN',
  department: 'Administration',
  academicYear: null,
  active: true,
};

const STUDENT_USER = {
  userId: 10,
  username: 'alice_s',
  fullName: 'Alice Student',
  email: 'alice@campus.edu',
  phone: '9000000010',
  role: 'STUDENT',
  department: 'Computer Science',
  academicYear: 3,
  active: true,
};

const FACULTY_USER = {
  userId: 20,
  username: 'dr_sharma',
  fullName: 'Dr. Sharma',
  email: 'sharma@campus.edu',
  phone: '9000000020',
  role: 'FACULTY',
  department: 'Physics',
  academicYear: null,
  active: true,
};

const SAMPLE_DASHBOARD = {
  users: {
    total: 6,
    active: 5,
    inactive: 1,
    byRole: { STUDENT: 4, FACULTY: 1, ADMIN: 1 },
  },
  lostReports: {
    total: 2,
    byStatus: { ACTIVE: 2, MATCHED: 0, RESOLVED: 0, CLOSED: 0 },
  },
  foundReports: {
    total: 2,
    byStatus: { ACTIVE: 2, CLAIMED: 0, CLOSED: 0 },
  },
  items: {
    total: 4,
    byStatus: { LOST: 2, FOUND: 2, CLAIMED: 0, RETURNED: 0, CLOSED: 0 },
  },
  claims: {
    total: 1,
    byStatus: { PENDING: 1, APPROVED: 0, REJECTED: 0 },
  },
  matches: {
    total: 2,
    byStatus: { SUGGESTED: 2, CONFIRMED: 0, DISMISSED: 0 },
  },
  recentActivity: [
    {
      eventType: 'CLAIM_SUBMITTED',
      entityId: 1,
      description: 'Submitted claim for: Black Backpack',
      actorUsername: 'aarav_k',
      actorName: 'Aarav Kumar',
      timestamp: '2026-12-22T14:15:00',
    },
    {
      eventType: 'MATCH_UPDATED',
      entityId: 2,
      description: 'Match SUGGESTED (score 80): College ID Card / Blue College ID Card',
      actorUsername: null,
      actorName: null,
      timestamp: '2026-12-22T14:10:00',
    },
  ],
};

const SAMPLE_USERS_PAGE_0 = {
  items: [
    {
      userId: 1,
      fullName: 'Campus Admin',
      username: 'campus_admin',
      email: 'admin@campus.edu',
      phone: '9000000001',
      department: 'Administration',
      academicYear: null,
      role: 'ADMIN',
      active: true,
      createdAt: '2026-12-01T09:00:00',
    },
    {
      userId: 10,
      fullName: 'Alice Student',
      username: 'alice_s',
      email: 'alice@campus.edu',
      phone: '9000000010',
      department: 'Computer Science',
      academicYear: 3,
      role: 'STUDENT',
      active: true,
      createdAt: '2026-12-05T10:00:00',
    },
    {
      userId: 11,
      fullName: 'Inactive Bob',
      username: 'bob_inactive',
      email: 'bob@campus.edu',
      phone: '9000000011',
      department: 'Mechanical',
      academicYear: 2,
      role: 'STUDENT',
      active: false,
      createdAt: '2026-12-04T10:00:00',
    },
  ],
  page: 0,
  size: 12,
  totalElements: 15,
  totalPages: 2,
};

const SAMPLE_USERS_PAGE_1 = {
  items: [
    {
      userId: 20,
      fullName: 'Dr. Sharma',
      username: 'dr_sharma',
      email: 'sharma@campus.edu',
      phone: '9000000020',
      department: 'Physics',
      academicYear: null,
      role: 'FACULTY',
      active: true,
      createdAt: '2026-12-02T10:00:00',
    },
  ],
  page: 1,
  size: 12,
  totalElements: 15,
  totalPages: 2,
};

const SAMPLE_USER_DETAIL = {
  user: SAMPLE_USERS_PAGE_0.items[1],
  lostReportCount: 2,
  foundReportCount: 1,
  claimsSubmittedCount: 3,
  claimsReviewedCount: 0,
};

async function seedAuth(page, user) {
  await page.addInitScript(() => {
    window.localStorage.setItem('campus_lf_token', 'mock-jwt-token-m8-phase-c');
  });
  await page.route(`${API_BASE}/auth/me`, async (route) => {
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(user) });
  });
}

test.describe('Milestone 8 Phase C — Admin Dashboard & User Management UI', () => {
  test('unauthenticated users are redirected from admin dashboard and user routes to /login', async ({ page }) => {
    await page.goto('/admin/dashboard');
    await expect(page).toHaveURL(/\/login$/);

    await page.goto('/admin/users');
    await expect(page).toHaveURL(/\/login$/);

    await page.goto('/admin/users/10');
    await expect(page).toHaveURL(/\/login$/);
  });

  test('STUDENT and FACULTY cannot access admin routes or see admin links', async ({ page }) => {
    await seedAuth(page, STUDENT_USER);
    await page.goto('/admin/dashboard');
    await expect(page.getByRole('heading', { name: 'Access Denied' })).toBeVisible();
    await expect(page.locator('.navbar').getByRole('link', { name: 'Admin Dashboard' })).toHaveCount(0);
    await expect(page.locator('.navbar').getByRole('link', { name: 'Users' })).toHaveCount(0);

    await page.goto('/admin/users');
    await expect(page.getByRole('heading', { name: 'Access Denied' })).toBeVisible();

    await seedAuth(page, FACULTY_USER);
    await page.goto('/admin/dashboard');
    await expect(page.getByRole('heading', { name: 'Access Denied' })).toBeVisible();
    await page.goto('/admin/users/10');
    await expect(page.getByRole('heading', { name: 'Access Denied' })).toBeVisible();
  });

  test('ADMIN opens dashboard, sees all stats and privacy-safe recent activity, and handles retry', async ({ page }) => {
    const consoleErrors = [];
    page.on('console', (msg) => {
      if (msg.type() === 'error') consoleErrors.push(msg.text());
    });

    await seedAuth(page, ADMIN_USER);
    let attempt = 0;

    await page.route(`${API_BASE}/admin/dashboard**`, async (route) => {
      attempt += 1;
      if (attempt === 1) {
        await new Promise((r) => setTimeout(r, 150));
        await route.fulfill({
          status: 500,
          contentType: 'application/json',
          body: JSON.stringify({ message: 'Dashboard temporarily unavailable.' }),
        });
        return;
      }
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify(SAMPLE_DASHBOARD),
      });
    });

    await page.goto('/admin/dashboard');
    await expect(page.getByText('Loading dashboard statistics…')).toBeVisible();
    await expect(page.getByText('Dashboard temporarily unavailable.')).toBeVisible();

    await page.getByRole('button', { name: 'Retry' }).click();
    await expect(page.getByRole('heading', { name: 'Admin Dashboard' })).toBeVisible();
    await expect(page.locator('.navbar').getByRole('link', { name: 'Admin Dashboard' })).toBeVisible();
    await expect(page.locator('.navbar').getByRole('link', { name: 'Users' })).toBeVisible();

    // Verify all 6 stat sections appear
    await expect(page.getByRole('heading', { name: 'Users by Role' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Lost Reports' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Found Reports' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Items' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Claims' })).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Matches' })).toBeVisible();

    // Verify recent activity + privacy (no email, phone, or passwordHash in activity table)
    const activitySection = page.locator('section[aria-labelledby="recent-activity-heading"]');
    await expect(activitySection).toContainText('Submitted claim for: Black Backpack');
    await expect(activitySection).toContainText('Aarav Kumar (@aarav_k)');
    await expect(activitySection).toContainText('System');
    const actText = await activitySection.innerText();
    expect(actText).not.toContain('admin@campus.edu');
    expect(actText).not.toContain('alice@campus.edu');
    expect(actText).not.toContain('9000000001');
    expect(actText).not.toContain('passwordHash');

    // No unexpected console errors after retry succeeds (ignore the intentional 500 fetch log)
    expect(consoleErrors.filter((e) => !e.includes('500'))).toEqual([]);
  });

  test('ADMIN searches, filters by role and status, paginates, and sees empty state', async ({ page }) => {
    await seedAuth(page, ADMIN_USER);
    const queries = [];

    await page.route(`${API_BASE}/admin/users**`, async (route) => {
      const url = new URL(route.request().url());
      queries.push(url.searchParams.toString());
      const q = url.searchParams.get('q') || '';
      const reqPage = Number(url.searchParams.get('page') || '0');
      if (q === 'nobody-matches') {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({ items: [], page: 0, size: 12, totalElements: 0, totalPages: 0 }),
        });
        return;
      }
      const body = reqPage === 1 ? SAMPLE_USERS_PAGE_1 : SAMPLE_USERS_PAGE_0;
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(body) });
    });

    await page.goto('/admin/users');
    await expect(page.getByRole('heading', { name: 'User Management' })).toBeVisible();
    await expect(page.getByTestId('user-row-10')).toContainText('alice@campus.edu');
    await expect(page.getByTestId('user-row-10')).toContainText('9000000010');
    await expect(page.getByText('Showing 1–12 of 15 users')).toBeVisible();

    // Ensure no role-update or hard-delete controls exist
    await expect(page.getByRole('button', { name: /Delete/i })).toHaveCount(0);
    await expect(page.getByRole('button', { name: /Change Role/i })).toHaveCount(0);

    // Pagination Next -> page 1
    await page.getByRole('button', { name: 'Next →' }).click();
    await expect(page.getByTestId('user-row-20')).toContainText('Dr. Sharma');
    await expect.poll(() => queries[queries.length - 1]).toContain('page=1');

    // Role filter resets to page 0
    await page.getByLabel('Role').selectOption('FACULTY');
    await expect.poll(() => queries[queries.length - 1]).toContain('role=FACULTY');
    expect(queries[queries.length - 1]).toContain('page=0');

    // Active/Inactive filter
    await page.getByLabel('Account Status').selectOption('INACTIVE');
    await expect.poll(() => queries[queries.length - 1]).toContain('active=false');

    // Debounced search returning empty state
    await page.getByLabel('Search Users').fill('nobody-matches');
    await expect(page.getByRole('heading', { name: 'No Users Found' })).toBeVisible();
    await expect.poll(() => queries[queries.length - 1]).toContain('q=nobody-matches');
  });

  test('ADMIN opens user details, activates and deactivates accounts with confirmation, and sees 409 conflicts', async ({ page }) => {
    await seedAuth(page, ADMIN_USER);
    let usersState = SAMPLE_USERS_PAGE_0.items.map((u) => ({ ...u }));
    let lastPatch = null;

    await page.route(`${API_BASE}/admin/users**`, async (route) => {
      const req = route.request();
      const url = new URL(req.url());

      if (req.method() === 'PATCH' && url.pathname.endsWith('/status')) {
        lastPatch = { path: url.pathname, body: JSON.parse(req.postData() || '{}') };
        if (url.pathname.endsWith('/users/1/status')) {
          await route.fulfill({
            status: 409,
            contentType: 'application/json',
            body: JSON.stringify({ message: 'You cannot deactivate your own administrator account.' }),
          });
          return;
        }
        if (url.pathname.endsWith('/users/99/status')) {
          await route.fulfill({
            status: 409,
            contentType: 'application/json',
            body: JSON.stringify({ message: 'Cannot deactivate the last active administrator account.' }),
          });
          return;
        }
        const targetId = Number(url.pathname.split('/')[4]);
        usersState = usersState.map((u) =>
          u.userId === targetId ? { ...u, active: lastPatch.body.active } : u
        );
        const updated = usersState.find((u) => u.userId === targetId);
        await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(updated) });
        return;
      }

      if (url.pathname.endsWith('/users/10')) {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({ ...SAMPLE_USER_DETAIL, user: usersState.find((u) => u.userId === 10) }),
        });
        return;
      }

      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          items: [
            ...usersState,
            {
              userId: 99,
              fullName: 'Last Admin',
              username: 'last_admin',
              email: 'lastadmin@campus.edu',
              phone: '9000000099',
              department: 'Admin',
              academicYear: null,
              role: 'ADMIN',
              active: true,
              createdAt: '2026-12-01T08:00:00',
            },
          ],
          page: 0,
          size: 12,
          totalElements: 4,
          totalPages: 1,
        }),
      });
    });

    await page.goto('/admin/users');

    // Cancel confirmation dialog leaves status untouched
    await page.getByTestId('user-row-10').getByRole('button', { name: 'Deactivate' }).click();
    await expect(page.getByRole('dialog')).toBeVisible();
    await page.getByRole('button', { name: 'Cancel' }).click();
    await expect(page.getByRole('dialog')).toHaveCount(0);
    expect(lastPatch).toBeNull();

    // Deactivate eligible student #10
    await page.getByTestId('user-row-10').getByRole('button', { name: 'Deactivate' }).click();
    await page.getByRole('button', { name: 'Confirm Deactivate' }).click();
    await expect(page.getByText('User @alice_s is now INACTIVE.')).toBeVisible();
    expect(lastPatch).toEqual({ path: '/api/admin/users/10/status', body: { active: false } });

    // Activate inactive student #11
    await page.getByTestId('user-row-11').getByRole('button', { name: 'Activate' }).click();
    await page.getByRole('button', { name: 'Confirm Activate' }).click();
    await expect(page.getByText('User @bob_inactive is now ACTIVE.')).toBeVisible();

    // Self-deactivation 409 conflict displayed safely
    await page.getByTestId('user-row-1').getByRole('button', { name: 'Deactivate' }).click();
    await page.getByRole('button', { name: 'Confirm Deactivate' }).click();
    await expect(page.getByText('You cannot deactivate your own administrator account.')).toBeVisible();

    // Last-active-admin 409 conflict displayed safely
    await page.getByTestId('user-row-99').getByRole('button', { name: 'Deactivate' }).click();
    await page.getByRole('button', { name: 'Confirm Deactivate' }).click();
    await expect(page.getByText('Cannot deactivate the last active administrator account.')).toBeVisible();

    // Open user details page and verify counts + back link
    await page.getByTestId('user-row-10').getByRole('link', { name: 'View' }).click();
    await expect(page).toHaveURL(/\/admin\/users\/10$/);
    await expect(page.getByRole('heading', { name: 'Alice Student' })).toBeVisible();
    await expect(page.getByText('Computer Science')).toBeVisible();
    await expect(page.getByText('Year 3')).toBeVisible();
    await expect(page.getByText('Lost Reports')).toBeVisible();
    await expect(page.getByText('Claims Submitted')).toBeVisible();
    await expect(page.getByRole('link', { name: '← Back to User Management' })).toBeVisible();
  });
});
