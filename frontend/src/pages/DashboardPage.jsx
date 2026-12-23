import { useState } from 'react';
import { useAuth } from '../context/AuthContext';
import api from '../services/api';

export default function DashboardPage() {
  const { user } = useAuth();
  const [checkResult, setCheckResult] = useState(null);
  const [checking, setChecking] = useState(false);

  async function testRoleEndpoint(area, path) {
    setChecking(true);
    setCheckResult(null);
    try {
      const res = await api.get(path);
      setCheckResult({
        ok: true,
        area,
        status: res.status,
        message: `Access granted (${res.data.area}) for ${res.data.user}.`,
      });
    } catch (err) {
      setCheckResult({
        ok: false,
        area,
        status: err.response?.status || 'ERR',
        message: err.response?.data?.message || 'Request failed.',
      });
    } finally {
      setChecking(false);
    }
  }

  return (
    <main className="page-container">
      <section className="card">
        <div className="section-header">
          <div>
            <span className="badge">Authenticated Session</span>
            <h1>Welcome, {user.fullName}</h1>
            <p className="muted">Loaded securely from GET /api/auth/me using your JWT.</p>
          </div>
          <span className={`role-pill role-lg role-${user.role.toLowerCase()}`}>
            {user.role}
          </span>
        </div>

        <div className="profile-grid">
          <div className="info-box">
            <span className="info-label">Username</span>
            <span className="info-value">{user.username}</span>
          </div>
          <div className="info-box">
            <span className="info-label">Email</span>
            <span className="info-value">{user.email}</span>
          </div>
          <div className="info-box">
            <span className="info-label">Phone</span>
            <span className="info-value">{user.phone}</span>
          </div>
          <div className="info-box">
            <span className="info-label">Department</span>
            <span className="info-value">{user.department || 'Not specified'}</span>
          </div>
          {user.role === 'STUDENT' && (
            <div className="info-box">
              <span className="info-label">Academic Year</span>
              <span className="info-value">
                {user.academicYear ? `Year ${user.academicYear}` : 'Not specified'}
              </span>
            </div>
          )}
          <div className="info-box">
            <span className="info-label">Account Status</span>
            <span className="info-value">{user.active ? 'Active' : 'Inactive'}</span>
          </div>
        </div>
      </section>

      <section className="card" style={{ marginTop: 20 }}>
        <h2>Role-Based Access Verification</h2>
        <p className="muted">
          Test live backend authorization rules enforced by Spring Security (not just the UI).
        </p>

        <div className="hero-actions" style={{ marginBottom: 16 }}>
          <button
            type="button"
            className="btn btn-outline"
            disabled={checking}
            onClick={() => testRoleEndpoint('FACULTY', '/auth/access/faculty')}
          >
            Test Faculty Endpoint
          </button>
          <button
            type="button"
            className="btn btn-outline"
            disabled={checking}
            onClick={() => testRoleEndpoint('ADMIN', '/auth/access/admin')}
          >
            Test Admin Endpoint
          </button>
        </div>

        {checkResult && (
          <div
            className={`alert ${checkResult.ok ? 'alert-success' : 'alert-error'}`}
            role="status"
          >
            <strong>
              {checkResult.area} Endpoint → HTTP {checkResult.status}:
            </strong>{' '}
            {checkResult.message}
          </div>
        )}
      </section>
    </main>
  );
}
