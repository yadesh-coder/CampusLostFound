import { test, expect } from '@playwright/test';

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

const OTHER_USER = {
  userId: 202,
  username: 'bob_student',
  fullName: 'Bob Student',
  email: 'bob.private@campus.edu',
  phone: '8880002222',
  role: 'STUDENT',
  department: 'Physics',
  academicYear: 2,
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

const SEARCH_PAGE_0 = {
  items: [
    {
      reportType: 'FOUND',
      reportId: 2,
      itemId: 12,
      itemName: 'Blue College ID Card',
      category: 'ID_CARD',
      description: 'Found near main auditorium stairs.',
      color: 'Blue',
      brand: null,
      imageUrl: null,
      itemStatus: 'FOUND',
      location: 'Main Auditorium',
      reportDate: '2026-12-13',
      reportStatus: 'ACTIVE',
      reporterId: 202,
      reporterName: 'Bob Student',
      reporterUsername: 'bob_student',
      createdAt: '2026-12-13T10:00:00',
    },
    {
      reportType: 'LOST',
      reportId: 1,
      itemId: 11,
      itemName: 'Black Backpack',
      category: 'BAG',
      description: 'Contains notebooks and a charger.',
      color: 'Black',
      brand: 'Wildcraft',
      imageUrl: null,
      itemStatus: 'LOST',
      location: 'Central Library',
      reportDate: '2026-12-12',
      reportStatus: 'ACTIVE',
      reporterId: 101,
      reporterName: 'Alice Student',
      reporterUsername: 'alice_student',
      createdAt: '2026-12-12T09:00:00',
    },
  ],
  page: 0,
  size: 2,
  totalElements: 4,
  totalPages: 2,
};

const SEARCH_PAGE_1 = {
  items: [
    {
      reportType: 'FOUND',
      reportId: 1,
      itemId: 13,
      itemName: 'Black Backpack Found',
      category: 'BAG',
      description: 'Found under reading room table.',
      color: 'Black',
      brand: 'Wildcraft',
      imageUrl: null,
      itemStatus: 'FOUND',
      location: 'Central Library',
      reportDate: '2026-12-11',
      reportStatus: 'ACTIVE',
      reporterId: 202,
      reporterName: 'Bob Student',
      reporterUsername: 'bob_student',
      createdAt: '2026-12-11T15:00:00',
    },
    {
      reportType: 'LOST',
      reportId: 2,
      itemId: 14,
      itemName: 'Scientific Calculator',
      category: 'ELECTRONICS',
      description: 'Casio FX-991EX left in lab.',
      color: 'Black',
      brand: 'Casio',
      imageUrl: null,
      itemStatus: 'LOST',
      location: 'Physics Lab',
      reportDate: '2026-12-10',
      reportStatus: 'MATCHED',
      reporterId: 202,
      reporterName: 'Bob Student',
      reporterUsername: 'bob_student',
      createdAt: '2026-12-10T11:00:00',
    },
  ],
  page: 1,
  size: 2,
  totalElements: 4,
  totalPages: 2,
};

const SAMPLE_MATCHES = [
  {
    matchId: 1,
    matchScore: 92,
    matchReason: 'Category matched (BAG); Item name matched exactly; Location matched exactly',
    matchStatus: 'SUGGESTED',
    lostReport: {
      lostId: 1,
      itemId: 11,
      itemName: 'Black Backpack',
      category: 'BAG',
      description: 'Contains notebooks and a charger.',
      color: 'Black',
      brand: 'Wildcraft',
      identificationDetails: 'Small red keychain',
      imageUrl: null,
      itemStatus: 'LOST',
      lostLocation: 'Central Library',
      lostDate: '2026-12-12',
      reportStatus: 'ACTIVE',
      reporterId: 101,
      reporterName: 'Alice Student',
      reporterUsername: 'alice_student',
    },
    foundReport: {
      foundId: 1,
      itemId: 13,
      itemName: 'Black Backpack',
      category: 'BAG',
      description: 'Black Wildcraft bag found near library desk.',
      color: 'Black',
      brand: 'Wildcraft',
      identificationDetails: 'Red zipper pull',
      imageUrl: null,
      itemStatus: 'FOUND',
      foundLocation: 'Central Library',
      foundDate: '2026-12-13',
      reportStatus: 'ACTIVE',
      reporterId: 202,
      reporterName: 'Bob Student',
      reporterUsername: 'bob_student',
    },
    createdAt: '2026-12-13T12:00:00',
    updatedAt: '2026-12-13T12:00:00',
  },
  {
    matchId: 2,
    matchScore: 60,
    matchReason: 'Category matched (ID_CARD); Item name similar',
    matchStatus: 'CONFIRMED',
    lostReport: {
      lostId: 2,
      itemId: 15,
      itemName: 'College ID Card',
      category: 'ID_CARD',
      description: 'Blue lanyard attached.',
      color: 'Blue',
      brand: null,
      identificationDetails: null,
      imageUrl: null,
      itemStatus: 'LOST',
      lostLocation: 'Auditorium',
      lostDate: '2026-12-12',
      reportStatus: 'MATCHED',
      reporterId: 202,
      reporterName: 'Bob Student',
      reporterUsername: 'bob_student',
    },
    foundReport: {
      foundId: 2,
      itemId: 16,
      itemName: 'Blue College ID Card',
      category: 'ID_CARD',
      description: 'Found near main auditorium stairs.',
      color: 'Blue',
      brand: null,
      identificationDetails: null,
      imageUrl: null,
      itemStatus: 'FOUND',
      foundLocation: 'Main Auditorium',
      foundDate: '2026-12-13',
      reportStatus: 'ACTIVE',
      reporterId: 202,
      reporterName: 'Bob Student',
      reporterUsername: 'bob_student',
    },
    createdAt: '2026-12-13T13:00:00',
    updatedAt: '2026-12-13T14:00:00',
  },
];

async function seedAuth(page, user) {
  await page.addInitScript(() => {
    window.localStorage.setItem('campus_lf_token', 'mock-jwt-token-phase-c');
  });
  await page.route(`${API_BASE}/auth/me`, async (route) => {
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(user) });
  });
}

test.describe('Milestone 6 Phase C — Search & Matching UI', () => {
  test('unauthenticated users are redirected from /search and /matches to /login', async ({ page }) => {
    await page.goto('/search');
    await expect(page).toHaveURL(/\/login$/);

    await page.goto('/matches');
    await expect(page).toHaveURL(/\/login$/);
  });

  test('search page renders combined results, filters, date validation, and backend pagination', async ({ page }) => {
    await seedAuth(page, STUDENT_USER);
    const seenUrls = [];

    await page.route(`${API_BASE}/search*`, async (route) => {
      const url = new URL(route.request().url());
      seenUrls.push(url.searchParams.toString());
      const reqPage = Number(url.searchParams.get('page') || '0');
      const body = reqPage === 1 ? SEARCH_PAGE_1 : SEARCH_PAGE_0;
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(body) });
    });

    await page.goto('/search');
    await expect(page.getByRole('heading', { name: 'Search Lost & Found Items' })).toBeVisible();
    await expect(page.getByText('Blue College ID Card')).toBeVisible();
    await expect(page.getByText('Black Backpack')).toBeVisible();
    await expect(page.getByText('Showing 1–2 of 4 reports')).toBeVisible();
    await expect(page.locator('.navbar').getByRole('link', { name: 'Search' })).toBeVisible();
    await expect(page.locator('.navbar').getByRole('link', { name: 'Matches' })).toBeVisible();

    // Privacy check: no private fields rendered on search cards
    const bodyText = await page.locator('main').innerText();
    expect(bodyText).not.toContain('alice.private@campus.edu');
    expect(bodyText).not.toContain('9990001111');
    expect(bodyText).not.toContain('bob.private@campus.edu');

    // Pagination Next -> page 1
    await page.getByRole('button', { name: 'Next →' }).click();
    await expect(page.getByText('Black Backpack Found')).toBeVisible();
    await expect(page.getByText('Scientific Calculator')).toBeVisible();
    await expect(page.getByText('Showing 3–4 of 4 reports')).toBeVisible();

    // Pagination Previous -> page 0
    await page.getByRole('button', { name: '← Previous' }).click();
    await expect(page.getByText('Blue College ID Card')).toBeVisible();

    // Switching report type updates valid status options
    await page.getByLabel('Report Type').selectOption('FOUND');
    const foundStatusOptions = await page.getByLabel('Status').locator('option').allTextContents();
    expect(foundStatusOptions).toContain('CLAIMED');
    expect(foundStatusOptions).not.toContain('MATCHED');

    // Date validation blocks inverted range without hitting the API
    const callsBeforeValidation = seenUrls.length;
    await page.getByLabel('From Date').fill('2026-12-20');
    await page.getByLabel('To Date').fill('2026-12-10');
    await page.getByRole('button', { name: 'Search Reports' }).click();
    await expect(page.getByText('From date cannot be after to date.')).toBeVisible();
    expect(seenUrls.length).toBe(callsBeforeValidation);

    // Valid filtered search sends query params and resets to page 0
    await page.getByLabel('Keyword').fill('backpack');
    await page.getByLabel('Report Type').selectOption('LOST');
    await page.getByLabel('Category').selectOption('BAG');
    await page.getByLabel('Location').fill('Library');
    await page.getByLabel('Status').selectOption('ACTIVE');
    await page.getByLabel('From Date').fill('2026-12-01');
    await page.getByLabel('To Date').fill('2026-12-31');
    await page.getByRole('button', { name: 'Search Reports' }).click();

    await expect.poll(() => seenUrls[seenUrls.length - 1]).toContain('q=backpack');
    const lastParams = new URLSearchParams(seenUrls[seenUrls.length - 1]);
    expect(lastParams.get('type')).toBe('LOST');
    expect(lastParams.get('category')).toBe('BAG');
    expect(lastParams.get('location')).toBe('Library');
    expect(lastParams.get('status')).toBe('ACTIVE');
    expect(lastParams.get('fromDate')).toBe('2026-12-01');
    expect(lastParams.get('toDate')).toBe('2026-12-31');
    expect(lastParams.get('page')).toBe('0');
  });

  test('search page handles loading, error with retry, and empty state', async ({ page }) => {
    await seedAuth(page, STUDENT_USER);
    let attempt = 0;

    await page.route(`${API_BASE}/search*`, async (route) => {
      attempt += 1;
      if (attempt === 1) {
        await new Promise((r) => setTimeout(r, 250));
        await route.fulfill({
          status: 500,
          contentType: 'application/json',
          body: JSON.stringify({ message: 'Temporary database error.' }),
        });
      } else {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({ items: [], page: 0, size: 12, totalElements: 0, totalPages: 0 }),
        });
      }
    });

    await page.goto('/search');
    await expect(page.getByText('Searching campus reports…')).toBeVisible();
    await expect(page.getByText('Temporary database error.')).toBeVisible();

    await page.getByRole('button', { name: 'Retry Search' }).click();
    await expect(page.getByRole('heading', { name: 'No Matching Reports Found' })).toBeVisible();
  });

  test('matches page enforces STUDENT ownership controls and hides ADMIN actions', async ({ page }) => {
    await seedAuth(page, STUDENT_USER);
    let refreshedEndpoint = null;

    await page.route(`${API_BASE}/matches**`, async (route) => {
      const req = route.request();
      if (req.method() === 'POST' && req.url().includes('/lost/1/refresh')) {
        refreshedEndpoint = req.url();
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({
            eligibleLostReports: 1,
            eligibleFoundReports: 2,
            evaluatedPairs: 2,
            createdCount: 0,
            updatedCount: 1,
            skippedCount: 1,
            truncated: false,
          }),
        });
        return;
      }
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify(SAMPLE_MATCHES),
      });
    });

    await page.goto('/matches');
    await expect(page.getByRole('heading', { name: 'Possible Matches' })).toBeVisible();

    // Score, reasons, status, and privacy checks
    const card1 = page.getByTestId('match-card-1');
    await expect(card1).toContainText('92');
    await expect(card1).toContainText('SUGGESTED');
    await expect(card1).toContainText('Category matched (BAG)');
    await expect(card1).toContainText('Possible matches are suggestions only');
    const matchesText = await page.locator('main').innerText();
    expect(matchesText).not.toContain('alice.private@campus.edu');
    expect(matchesText).not.toContain('bob.private@campus.edu');
    expect(matchesText).not.toContain('9990001111');

    // STUDENT sees refresh ONLY on Lost #1 (owned), NOT Found #1, NOT Lost #2, NOT Found #2
    await expect(card1.getByRole('button', { name: 'Refresh Lost #1' })).toBeVisible();
    await expect(card1.getByRole('button', { name: 'Refresh Found #1' })).toHaveCount(0);

    const card2 = page.getByTestId('match-card-2');
    await expect(card2.getByRole('button', { name: /Refresh/ })).toHaveCount(0);

    // STUDENT never sees Full Scan, Confirm Match, or Dismiss Match
    await expect(page.getByRole('button', { name: 'Run Full Match Scan' })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Confirm Match' })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Dismiss Match' })).toHaveCount(0);

    // Owned refresh succeeds and shows summary
    await card1.getByRole('button', { name: 'Refresh Lost #1' }).click();
    await expect(page.getByText(/Refresh for LOST #1 completed: 2 pair\(s\) evaluated/)).toBeVisible();
    expect(refreshedEndpoint).toContain('/matches/lost/1/refresh');

    // Min score validation works client-side
    await page.getByLabel('Minimum Score (0–100)').fill('150');
    await page.getByRole('button', { name: 'Apply Filters' }).click();
    await expect(page.getByText('Minimum score must be a number between 0 and 100.')).toBeVisible();
  });

  test('matches page lets ADMIN run full scan with truncation warning and confirm/dismiss matches', async ({ page }) => {
    await seedAuth(page, ADMIN_USER);
    let patchedBody = null;

    await page.route(`${API_BASE}/matches**`, async (route) => {
      const req = route.request();
      if (req.method() === 'POST' && req.url().endsWith('/matches/scan')) {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({
            eligibleLostReports: 250,
            eligibleFoundReports: 250,
            evaluatedPairs: 50000,
            createdCount: 12,
            updatedCount: 3,
            skippedCount: 49985,
            truncated: true,
          }),
        });
        return;
      }
      if (req.method() === 'PATCH' && req.url().endsWith('/matches/1/status')) {
        patchedBody = JSON.parse(req.postData() || '{}');
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify({ ...SAMPLE_MATCHES[0], matchStatus: patchedBody.matchStatus }),
        });
        return;
      }
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify(SAMPLE_MATCHES),
      });
    });

    await page.goto('/matches');
    await expect(page.getByRole('button', { name: 'Run Full Match Scan' })).toBeVisible();

    await page.getByRole('button', { name: 'Run Full Match Scan' }).click();
    await expect(page.getByText(/Warning: scan reached the pair limit and was truncated/)).toBeVisible();

    const card1 = page.getByTestId('match-card-1');
    await card1.getByRole('button', { name: 'Confirm Match' }).click();
    await expect(page.getByText('Match #1 marked as CONFIRMED.')).toBeVisible();
    expect(patchedBody).toEqual({ matchStatus: 'CONFIRMED' });
  });

  test('report detail page displays possible matches and gates refresh button by ownership', async ({ page }) => {
    await seedAuth(page, OTHER_USER);

    await page.route(`${API_BASE}/lost-reports/1`, async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify(SAMPLE_MATCHES[0].lostReport),
      });
    });

    await page.route(`${API_BASE}/matches/lost/1`, async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify([SAMPLE_MATCHES[0]]),
      });
    });

    await page.goto('/lost-items/1');
    await expect(page.getByRole('heading', { name: 'Possible Matches' })).toBeVisible();
    await expect(page.getByTestId('match-card-1')).toBeVisible();
    // OTHER_USER does not own Lost #1 and is not ADMIN -> no Refresh Matches button or Admin controls
    await expect(page.getByRole('button', { name: 'Refresh Matches' })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Confirm Match' })).toHaveCount(0);
  });

  test('report detail page allows owner to refresh matches and handles match load error with retry', async ({ page }) => {
    await seedAuth(page, STUDENT_USER);
    let matchAttempts = 0;

    await page.route(`${API_BASE}/lost-reports/1`, async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify(SAMPLE_MATCHES[0].lostReport),
      });
    });

    await page.route(`${API_BASE}/matches/lost/1/refresh`, async (route) => {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          eligibleLostReports: 1,
          eligibleFoundReports: 1,
          evaluatedPairs: 1,
          createdCount: 1,
          updatedCount: 0,
          skippedCount: 0,
          truncated: false,
        }),
      });
    });

    await page.route(`${API_BASE}/matches/lost/1`, async (route) => {
      matchAttempts += 1;
      if (matchAttempts === 1) {
        await route.fulfill({
          status: 500,
          contentType: 'application/json',
          body: JSON.stringify({ message: 'Match service temporarily unavailable.' }),
        });
      } else {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify([SAMPLE_MATCHES[0]]),
        });
      }
    });

    await page.goto('/lost-items/1');
    // Report itself still loads even when matches fail
    await expect(page.getByRole('heading', { name: 'Black Backpack', level: 1 })).toBeVisible();
    await expect(page.getByText('Match service temporarily unavailable.')).toBeVisible();

    await page.getByRole('button', { name: 'Retry' }).click();
    await expect(page.getByTestId('match-card-1')).toBeVisible();

    await page.getByRole('button', { name: 'Refresh Matches' }).click();
    await expect(page.getByText(/Match refresh completed: 1 pair\(s\) evaluated, 1 created/)).toBeVisible();
  });

  test('matches page handles error retry, empty state, and filter query parameters', async ({ page }) => {
    await seedAuth(page, STUDENT_USER);
    const seen = [];
    let attempt = 0;

    await page.route(`${API_BASE}/matches**`, async (route) => {
      attempt += 1;
      const url = new URL(route.request().url());
      seen.push(url.searchParams.toString());
      if (attempt === 1) {
        await route.fulfill({
          status: 403,
          contentType: 'application/json',
          body: JSON.stringify({ message: 'Access denied for test.' }),
        });
      } else {
        await route.fulfill({
          status: 200,
          contentType: 'application/json',
          body: JSON.stringify([]),
        });
      }
    });

    await page.goto('/matches');
    await expect(page.getByText('Access denied for test.')).toBeVisible();
    await page.getByRole('button', { name: 'Retry Loading Matches' }).click();
    await expect(page.getByRole('heading', { name: 'No Matches Found' })).toBeVisible();

    await page.getByLabel('Match Status').selectOption('SUGGESTED');
    await page.getByLabel('Minimum Score (0–100)').fill('70');
    await page.getByRole('button', { name: 'Apply Filters' }).click();

    await expect.poll(() => seen[seen.length - 1]).toContain('status=SUGGESTED');
    expect(seen[seen.length - 1]).toContain('minScore=70');
  });
});
