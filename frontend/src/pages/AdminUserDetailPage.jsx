import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { getAdminUserDetail, updateAdminUserStatus } from '../services/adminApi';
import { extractApiError } from '../services/searchApi';

function formatDateTime(value) {
  if (!value) return '—';
  try {
    return new Date(value).toLocaleString();
  } catch {
    return String(value);
  }
}

export default function AdminUserDetailPage() {
  const { userId } = useParams();
  const { user: currentUser } = useAuth();

  const [detail, setDetail] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');
  const [busy, setBusy] = useState(false);
  const [confirmOpen, setConfirmOpen] = useState(false);

  const loadDetail = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await getAdminUserDetail(userId);
      setDetail(data);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load user details.'));
    } finally {
      setLoading(false);
    }
  }, [userId]);

  useEffect(() => {
    loadDetail();
  }, [loadDetail]);

  async function handleConfirmToggle() {
    if (!detail || busy) return;
    const nextActive = !detail.user.active;
    setConfirmOpen(false);
    setBusy(true);
    setError('');
    setFeedback('');
    try {
      const updated = await updateAdminUserStatus(detail.user.userId, nextActive);
      setFeedback(
        `Account @${updated.username} is now ${updated.active ? 'ACTIVE' : 'INACTIVE'}.`
      );
      await loadDetail();
    } catch (err) {
      setError(extractApiError(err, 'Unable to update account status.'));
    } finally {
      setBusy(false);
    }
  }

  if (loading) {
    return (
      <main className="page-container">
        <div className="card status-card" role="status">
          <div className="spinner" />
          <p className="muted" style={{ marginBottom: 0 }}>Loading user details…</p>
        </div>
      </main>
    );
  }

  if (error && !detail) {
    return (
      <main className="page-container">
        <div className="card status-card" role="alert">
          <div className="alert alert-error">{error}</div>
          <Link to="/admin/users" className="btn btn-primary">
            Back to User Management
          </Link>
        </div>
      </main>
    );
  }

  const u = detail.user;
  const isSelf = Boolean(currentUser && currentUser.userId === u.userId);

  return (
    <main className="page-container">
      <div style={{ marginBottom: 14 }}>
        <Link to="/admin/users">← Back to User Management</Link>
      </div>

      <section className="card">
        <div className="section-header" style={{ marginBottom: 16 }}>
          <div>
            <span className="badge badge-danger">ADMIN ONLY</span>
            <h1>
              {u.fullName} {isSelf && <span className="self-tag">You</span>}
            </h1>
            <p className="muted" style={{ marginBottom: 0 }}>
              @{u.username} · User ID #{u.userId}
            </p>
          </div>
          <div className="form-actions" style={{ marginTop: 0, alignItems: 'center' }}>
            <span className={`role-pill role-lg role-${u.role.toLowerCase()}`}>
              {u.role}
            </span>
            <span className={`status-pill ${u.active ? 'user-active' : 'user-inactive'}`}>
              {u.active ? 'ACTIVE' : 'INACTIVE'}
            </span>
          </div>
        </div>

        {feedback && (
          <div className="alert alert-success" role="status">
            {feedback}
          </div>
        )}
        {error && (
          <div className="alert alert-error" role="alert">
            {error}
          </div>
        )}

        <div className="profile-grid" style={{ marginBottom: 22 }}>
          <div className="info-box">
            <span className="info-label">Email</span>
            <span className="info-value">{u.email}</span>
          </div>
          <div className="info-box">
            <span className="info-label">Phone</span>
            <span className="info-value">{u.phone}</span>
          </div>
          <div className="info-box">
            <span className="info-label">Department</span>
            <span className="info-value">{u.department || 'Not specified'}</span>
          </div>
          <div className="info-box">
            <span className="info-label">Academic Year</span>
            <span className="info-value">
              {u.academicYear ? `Year ${u.academicYear}` : 'Not applicable'}
            </span>
          </div>
          <div className="info-box">
            <span className="info-label">Account Created</span>
            <span className="info-value">{formatDateTime(u.createdAt)}</span>
          </div>
        </div>

        <h2 style={{ marginBottom: 12 }}>Activity Counts</h2>
        <div className="admin-kpi-strip" style={{ marginBottom: 22 }}>
          <div className="admin-kpi-card">
            <span className="info-label">Lost Reports</span>
            <span className="admin-kpi-value">{detail.lostReportCount}</span>
          </div>
          <div className="admin-kpi-card">
            <span className="info-label">Found Reports</span>
            <span className="admin-kpi-value">{detail.foundReportCount}</span>
          </div>
          <div className="admin-kpi-card">
            <span className="info-label">Claims Submitted</span>
            <span className="admin-kpi-value">{detail.claimsSubmittedCount}</span>
          </div>
          <div className="admin-kpi-card">
            <span className="info-label">Claims Reviewed</span>
            <span className="admin-kpi-value">{detail.claimsReviewedCount}</span>
          </div>
        </div>

        <div className="form-actions">
          <button
            type="button"
            className={`btn ${u.active ? 'btn-danger' : 'btn-primary'}`}
            disabled={busy}
            onClick={() => setConfirmOpen(true)}
          >
            {busy ? 'Updating…' : u.active ? 'Deactivate Account' : 'Activate Account'}
          </button>
          <Link to="/admin/users" className="btn btn-outline">
            Return to Users
          </Link>
        </div>
      </section>

      {confirmOpen && (
        <div
          className="modal-backdrop"
          role="dialog"
          aria-modal="true"
          aria-labelledby="detail-confirm-title"
        >
          <div className="modal-card">
            <h2 id="detail-confirm-title">
              {u.active ? 'Deactivate Account?' : 'Activate Account?'}
            </h2>
            <p className="muted" style={{ marginBottom: 16 }}>
              {u.active
                ? `Deactivating ${u.fullName} (@${u.username}) will immediately block sign-in and invalidate active sessions.`
                : `Restore account access for ${u.fullName} (@${u.username})?`}
            </p>
            <div className="form-actions" style={{ justifyContent: 'flex-end' }}>
              <button
                type="button"
                className="btn btn-outline btn-sm"
                onClick={() => setConfirmOpen(false)}
              >
                Cancel
              </button>
              <button
                type="button"
                className={`btn btn-sm ${u.active ? 'btn-danger' : 'btn-primary'}`}
                onClick={handleConfirmToggle}
              >
                Confirm {u.active ? 'Deactivate' : 'Activate'}
              </button>
            </div>
          </div>
        </div>
      )}
    </main>
  );
}
