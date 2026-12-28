import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import {
  ADMIN_USER_PAGE_SIZES,
  USER_ROLES,
  listAdminUsers,
  updateAdminUserStatus,
} from '../services/adminApi';
import { extractApiError } from '../services/searchApi';

function formatDate(value) {
  if (!value) return '—';
  try {
    return new Date(value).toLocaleDateString();
  } catch {
    return String(value);
  }
}

export default function AdminUsersPage() {
  const { user: currentUser } = useAuth();

  const [searchInput, setSearchInput] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [roleFilter, setRoleFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(12);

  const [result, setResult] = useState({
    items: [],
    page: 0,
    size: 12,
    totalElements: 0,
    totalPages: 0,
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');
  const [busyUserId, setBusyUserId] = useState(null);
  const [confirmTarget, setConfirmTarget] = useState(null);

  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedQuery(searchInput.trim());
      setPage(0);
    }, 300);
    return () => clearTimeout(timer);
  }, [searchInput]);

  const loadUsers = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const params = {
        q: debouncedQuery,
        role: roleFilter,
        page,
        size,
      };
      if (statusFilter === 'ACTIVE') params.active = true;
      if (statusFilter === 'INACTIVE') params.active = false;

      const data = await listAdminUsers(params);
      setResult({
        items: Array.isArray(data?.items) ? data.items : [],
        page: typeof data?.page === 'number' ? data.page : page,
        size: typeof data?.size === 'number' ? data.size : size,
        totalElements: typeof data?.totalElements === 'number' ? data.totalElements : 0,
        totalPages: typeof data?.totalPages === 'number' ? data.totalPages : 0,
      });
    } catch (err) {
      setError(extractApiError(err, 'Unable to load users.'));
    } finally {
      setLoading(false);
    }
  }, [debouncedQuery, roleFilter, statusFilter, page, size]);

  useEffect(() => {
    loadUsers();
  }, [loadUsers]);

  function handleRoleChange(value) {
    setRoleFilter(value);
    setPage(0);
  }

  function handleStatusChange(value) {
    setStatusFilter(value);
    setPage(0);
  }

  function handleSizeChange(value) {
    setSize(Number(value));
    setPage(0);
  }

  function handleClearFilters() {
    setSearchInput('');
    setDebouncedQuery('');
    setRoleFilter('');
    setStatusFilter('');
    setSize(12);
    setPage(0);
  }

  async function handleConfirmStatusChange() {
    if (!confirmTarget || busyUserId !== null) return;
    const { target, nextActive } = confirmTarget;
    setConfirmTarget(null);
    setBusyUserId(target.userId);
    setFeedback('');
    setError('');
    try {
      const updated = await updateAdminUserStatus(target.userId, nextActive);
      setFeedback(
        `User @${updated.username} is now ${updated.active ? 'ACTIVE' : 'INACTIVE'}.`
      );
      await loadUsers();
    } catch (err) {
      setError(extractApiError(err, 'Unable to update user status.'));
    } finally {
      setBusyUserId(null);
    }
  }

  const startItem = result.totalElements === 0 ? 0 : result.page * result.size + 1;
  const endItem = Math.min(result.totalElements, (result.page + 1) * result.size);

  return (
    <main className="page-container">
      <div className="section-header" style={{ marginBottom: 20 }}>
        <div>
          <span className="badge badge-danger">ADMIN ONLY</span>
          <h1>User Management</h1>
          <p className="muted" style={{ marginBottom: 0 }}>
            Search, filter, inspect, and activate or deactivate campus accounts. Role changes and account deletion are disabled to preserve audit integrity.
          </p>
        </div>
        <Link to="/admin/dashboard" className="btn btn-outline btn-sm">
          ← Back to Dashboard
        </Link>
      </div>

      <section className="card filter-card">
        <div className="filter-grid">
          <div className="form-group">
            <label htmlFor="admin-user-search">Search Users</label>
            <input
              id="admin-user-search"
              type="search"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              placeholder="Name, username, or email…"
            />
          </div>

          <div className="form-group">
            <label htmlFor="admin-user-role">Role</label>
            <select
              id="admin-user-role"
              value={roleFilter}
              onChange={(e) => handleRoleChange(e.target.value)}
            >
              <option value="">All Roles</option>
              {USER_ROLES.map((r) => (
                <option key={r} value={r}>
                  {r}
                </option>
              ))}
            </select>
          </div>

          <div className="form-group">
            <label htmlFor="admin-user-status">Account Status</label>
            <select
              id="admin-user-status"
              value={statusFilter}
              onChange={(e) => handleStatusChange(e.target.value)}
            >
              <option value="">All Statuses</option>
              <option value="ACTIVE">Active</option>
              <option value="INACTIVE">Inactive</option>
            </select>
          </div>

          <div className="form-group">
            <label htmlFor="admin-user-size">Rows per page</label>
            <select
              id="admin-user-size"
              value={size}
              onChange={(e) => handleSizeChange(e.target.value)}
            >
              {ADMIN_USER_PAGE_SIZES.map((n) => (
                <option key={n} value={n}>
                  {n} per page
                </option>
              ))}
            </select>
          </div>
        </div>

        <div className="form-actions" style={{ marginTop: 0 }}>
          <button type="button" className="btn btn-outline btn-sm" onClick={handleClearFilters}>
            Clear Filters
          </button>
        </div>
      </section>

      {feedback && (
        <div className="alert alert-success" role="status">
          {feedback}
        </div>
      )}

      {error && (
        <div className="alert alert-error" role="alert">
          {error}{' '}
          <button
            type="button"
            className="btn btn-outline btn-sm"
            style={{ marginLeft: 8 }}
            onClick={loadUsers}
          >
            Retry
          </button>
        </div>
      )}

      {loading && (
        <div className="card status-card" role="status" aria-live="polite">
          <div className="spinner" />
          <p className="muted" style={{ marginBottom: 0 }}>Loading users…</p>
        </div>
      )}

      {!loading && !error && result.items.length === 0 && (
        <div className="card status-card">
          <h2>No Users Found</h2>
          <p className="muted">Try adjusting your search query or filters.</p>
          <button type="button" className="btn btn-outline" onClick={handleClearFilters}>
            Reset Filters
          </button>
        </div>
      )}

      {!loading && result.items.length > 0 && (
        <section className="card" style={{ padding: 20 }}>
          <div className="results-summary-bar" style={{ marginTop: 0 }}>
            <p className="results-count" role="status">
              Showing <strong>{startItem}–{endItem}</strong> of <strong>{result.totalElements}</strong> user{result.totalElements === 1 ? '' : 's'}
            </p>
            <p className="results-page-label">
              Page {result.page + 1} of {Math.max(1, result.totalPages)}
            </p>
          </div>

          <div className="table-scroll">
            <table className="admin-table">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Full Name</th>
                  <th>Username</th>
                  <th>Email</th>
                  <th>Phone</th>
                  <th>Role</th>
                  <th>Status</th>
                  <th>Created</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {result.items.map((u) => {
                  const isSelf = Boolean(currentUser && currentUser.userId === u.userId);
                  const isBusy = busyUserId === u.userId;
                  return (
                    <tr key={u.userId} data-testid={`user-row-${u.userId}`}>
                      <td>{u.userId}</td>
                      <td>
                        <strong>{u.fullName}</strong>
                        {isSelf && <span className="self-tag">You</span>}
                      </td>
                      <td>@{u.username}</td>
                      <td>{u.email}</td>
                      <td className="nowrap-cell">{u.phone}</td>
                      <td>
                        <span className={`role-pill role-${u.role.toLowerCase()}`}>
                          {u.role}
                        </span>
                      </td>
                      <td>
                        <span className={`status-pill ${u.active ? 'user-active' : 'user-inactive'}`}>
                          {u.active ? 'ACTIVE' : 'INACTIVE'}
                        </span>
                      </td>
                      <td className="nowrap-cell">{formatDate(u.createdAt)}</td>
                      <td>
                        <div className="table-actions">
                          <Link
                            to={`/admin/users/${u.userId}`}
                            className="btn btn-outline btn-sm"
                          >
                            View
                          </Link>
                          <button
                            type="button"
                            className={`btn btn-sm ${u.active ? 'btn-danger' : 'btn-primary'}`}
                            disabled={isBusy || busyUserId !== null}
                            onClick={() =>
                              setConfirmTarget({ target: u, nextActive: !u.active })
                            }
                          >
                            {isBusy
                              ? 'Saving…'
                              : u.active
                              ? 'Deactivate'
                              : 'Activate'}
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          {result.totalPages > 1 && (
            <nav className="pagination-bar" aria-label="User list pagination">
              <button
                type="button"
                className="btn btn-outline btn-sm"
                disabled={result.page <= 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
              >
                ← Previous
              </button>
              <span className="pagination-info">
                Page {result.page + 1} of {result.totalPages}
              </span>
              <button
                type="button"
                className="btn btn-outline btn-sm"
                disabled={result.page + 1 >= result.totalPages}
                onClick={() => setPage((p) => p + 1)}
              >
                Next →
              </button>
            </nav>
          )}
        </section>
      )}

      {confirmTarget && (
        <div
          className="modal-backdrop"
          role="dialog"
          aria-modal="true"
          aria-labelledby="confirm-status-title"
        >
          <div className="modal-card">
            <h2 id="confirm-status-title">
              {confirmTarget.nextActive ? 'Activate Account?' : 'Deactivate Account?'}
            </h2>
            <p className="muted" style={{ marginBottom: 16 }}>
              {confirmTarget.nextActive
                ? `Restore access for ${confirmTarget.target.fullName} (@${confirmTarget.target.username})?`
                : `Deactivating ${confirmTarget.target.fullName} (@${confirmTarget.target.username}) will immediately block sign-in and invalidate active sessions.`}
            </p>
            <div className="form-actions" style={{ justifyContent: 'flex-end' }}>
              <button
                type="button"
                className="btn btn-outline btn-sm"
                onClick={() => setConfirmTarget(null)}
              >
                Cancel
              </button>
              <button
                type="button"
                className={`btn btn-sm ${confirmTarget.nextActive ? 'btn-primary' : 'btn-danger'}`}
                onClick={handleConfirmStatusChange}
              >
                Confirm {confirmTarget.nextActive ? 'Activate' : 'Deactivate'}
              </button>
            </div>
          </div>
        </div>
      )}
    </main>
  );
}
