import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ADMIN_ACTIVITY_LIMITS, getAdminDashboard } from '../services/adminApi';
import { extractApiError } from '../services/searchApi';

function formatTimestamp(value) {
  if (!value) return '—';
  try {
    return new Date(value).toLocaleString();
  } catch {
    return String(value);
  }
}

function formatEventLabel(eventType) {
  if (!eventType) return 'ACTIVITY';
  return eventType.replace(/_/g, ' ');
}

function BreakdownSection({ title, total, items, tone = 'primary' }) {
  const entries = Object.entries(items || {});
  const maxVal = Math.max(1, ...entries.map(([, val]) => Number(val) || 0));

  return (
    <section className="card admin-stat-card">
      <div className="admin-stat-header">
        <h2>{title}</h2>
        <span className="admin-stat-total" aria-label={`${title} total`}>
          {total ?? 0}
        </span>
      </div>
      <div className="admin-breakdown-list">
        {entries.map(([label, count]) => {
          const numeric = Number(count) || 0;
          const pct = total > 0 ? Math.round((numeric / maxVal) * 100) : 0;
          return (
            <div className="admin-breakdown-row" key={label}>
              <div className="admin-breakdown-label-row">
                <span className="admin-breakdown-label">{label}</span>
                <span className="admin-breakdown-count">{numeric}</span>
              </div>
              <div className="admin-bar-track" aria-hidden="true">
                <div
                  className={`admin-bar-fill admin-bar-${tone}`}
                  style={{ width: `${pct}%` }}
                />
              </div>
            </div>
          );
        })}
      </div>
    </section>
  );
}

export default function AdminDashboardPage() {
  const [activityLimit, setActivityLimit] = useState(10);
  const [dashboard, setDashboard] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadDashboard = useCallback(async (limit) => {
    setLoading(true);
    setError('');
    try {
      const data = await getAdminDashboard(limit);
      setDashboard(data);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load admin dashboard statistics.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadDashboard(activityLimit);
  }, [activityLimit, loadDashboard]);

  return (
    <main className="page-container">
      <div className="section-header" style={{ marginBottom: 20 }}>
        <div>
          <span className="badge badge-danger">ADMIN ONLY</span>
          <h1>Admin Dashboard</h1>
          <p className="muted" style={{ marginBottom: 0 }}>
            Live overview of campus users, lost and found reports, claims, matches, and recent activity.
          </p>
        </div>

        <div className="form-actions" style={{ marginTop: 0 }}>
          <Link to="/admin/users" className="btn btn-primary btn-sm">
            Manage Users
          </Link>
          <Link to="/admin/claims" className="btn btn-outline btn-sm">
            Review Claims
          </Link>
          <button
            type="button"
            className="btn btn-outline btn-sm"
            disabled={loading}
            onClick={() => loadDashboard(activityLimit)}
          >
            {loading ? 'Refreshing…' : 'Refresh'}
          </button>
        </div>
      </div>

      {loading && (
        <div className="card status-card" role="status" aria-live="polite">
          <div className="spinner" />
          <p className="muted" style={{ marginBottom: 0 }}>Loading dashboard statistics…</p>
        </div>
      )}

      {!loading && error && (
        <div className="card status-card" role="alert">
          <div className="alert alert-error">{error}</div>
          <button
            type="button"
            className="btn btn-primary"
            onClick={() => loadDashboard(activityLimit)}
          >
            Retry
          </button>
        </div>
      )}

      {!loading && !error && dashboard && (
        <>
          <section className="admin-kpi-strip" aria-label="Key metrics">
            <div className="admin-kpi-card">
              <span className="info-label">Total Users</span>
              <span className="admin-kpi-value">{dashboard.users.total}</span>
              <span className="admin-kpi-sub">
                {dashboard.users.active} active · {dashboard.users.inactive} inactive
              </span>
            </div>
            <div className="admin-kpi-card">
              <span className="info-label">Lost Reports</span>
              <span className="admin-kpi-value">{dashboard.lostReports.total}</span>
              <span className="admin-kpi-sub">
                {dashboard.lostReports.byStatus?.ACTIVE ?? 0} active
              </span>
            </div>
            <div className="admin-kpi-card">
              <span className="info-label">Found Reports</span>
              <span className="admin-kpi-value">{dashboard.foundReports.total}</span>
              <span className="admin-kpi-sub">
                {dashboard.foundReports.byStatus?.ACTIVE ?? 0} active
              </span>
            </div>
            <div className="admin-kpi-card">
              <span className="info-label">Pending Claims</span>
              <span className="admin-kpi-value">{dashboard.claims.byStatus?.PENDING ?? 0}</span>
              <span className="admin-kpi-sub">
                {dashboard.claims.total} total claims
              </span>
            </div>
            <div className="admin-kpi-card">
              <span className="info-label">Matches</span>
              <span className="admin-kpi-value">{dashboard.matches.total}</span>
              <span className="admin-kpi-sub">
                {dashboard.matches.byStatus?.SUGGESTED ?? 0} suggested
              </span>
            </div>
          </section>

          <div className="admin-stats-grid">
            <BreakdownSection
              title="Users by Role"
              total={dashboard.users.total}
              items={dashboard.users.byRole}
              tone="primary"
            />
            <BreakdownSection
              title="Lost Reports"
              total={dashboard.lostReports.total}
              items={dashboard.lostReports.byStatus}
              tone="danger"
            />
            <BreakdownSection
              title="Found Reports"
              total={dashboard.foundReports.total}
              items={dashboard.foundReports.byStatus}
              tone="success"
            />
            <BreakdownSection
              title="Items"
              total={dashboard.items.total}
              items={dashboard.items.byStatus}
              tone="navy"
            />
            <BreakdownSection
              title="Claims"
              total={dashboard.claims.total}
              items={dashboard.claims.byStatus}
              tone="warning"
            />
            <BreakdownSection
              title="Matches"
              total={dashboard.matches.total}
              items={dashboard.matches.byStatus}
              tone="primary"
            />
          </div>

          <section className="card" style={{ marginTop: 22 }} aria-labelledby="recent-activity-heading">
            <div className="section-header" style={{ marginBottom: 14 }}>
              <div>
                <h2 id="recent-activity-heading">Recent Activity</h2>
                <p className="muted" style={{ marginBottom: 0, fontSize: '0.88rem' }}>
                  Latest events derived from existing campus records (newest first).
                </p>
              </div>
              <div className="form-group" style={{ marginBottom: 0, minWidth: 140 }}>
                <label htmlFor="activity-limit">Show Events</label>
                <select
                  id="activity-limit"
                  value={activityLimit}
                  onChange={(e) => setActivityLimit(Number(e.target.value))}
                >
                  {ADMIN_ACTIVITY_LIMITS.map((n) => (
                    <option key={n} value={n}>
                      Latest {n}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            {dashboard.recentActivity.length === 0 ? (
              <p className="muted" style={{ marginBottom: 0 }}>
                No recent activity recorded yet.
              </p>
            ) : (
              <div className="table-scroll">
                <table className="admin-table">
                  <thead>
                    <tr>
                      <th>Event</th>
                      <th>ID</th>
                      <th>Description</th>
                      <th>Actor</th>
                      <th>Timestamp</th>
                    </tr>
                  </thead>
                  <tbody>
                    {dashboard.recentActivity.map((item, idx) => (
                      <tr key={`${item.eventType}-${item.entityId}-${idx}`}>
                        <td>
                          <span className="category-tag">
                            {formatEventLabel(item.eventType)}
                          </span>
                        </td>
                        <td>#{item.entityId}</td>
                        <td>{item.description}</td>
                        <td>
                          {item.actorUsername
                            ? `${item.actorName || item.actorUsername} (@${item.actorUsername})`
                            : 'System'}
                        </td>
                        <td className="nowrap-cell">{formatTimestamp(item.timestamp)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </>
      )}
    </main>
  );
}
