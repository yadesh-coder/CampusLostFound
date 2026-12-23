import { Link, Navigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function ProtectedRoute({ allowedRoles, children }) {
  const { isAuthenticated, user, loading } = useAuth();

  if (loading) {
    return (
      <main className="page-container">
        <div className="card status-card">
          <div className="spinner" aria-label="Loading" />
          <p className="muted">Verifying your session…</p>
        </div>
      </main>
    );
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }

  if (allowedRoles && !allowedRoles.includes(user.role)) {
    return (
      <main className="page-container">
        <section className="card status-card">
          <span className="badge badge-danger">403 Forbidden</span>
          <h1>Access Denied</h1>
          <p className="muted">
            Your account role (<strong>{user.role}</strong>) does not have permission to view this page.
          </p>
          <Link to="/dashboard" className="btn btn-primary">
            Return to Dashboard
          </Link>
        </section>
      </main>
    );
  }

  return children;
}
