import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function HomePage() {
  const { isAuthenticated, user } = useAuth();

  return (
    <main className="page-container">
      <section className="hero-card">
        <span className="badge">University Portal · Milestone 4</span>
        <h1>Campus Lost &amp; Found</h1>
        <p className="hero-subtitle">
          A secure campus portal for students, faculty, and administrators to report lost
          belongings, record found items, and verify ownership claims.
        </p>

        <div className="hero-actions">
          {isAuthenticated ? (
            <Link to="/dashboard" className="btn btn-primary">
              Go to Dashboard ({user.username})
            </Link>
          ) : (
            <>
              <Link to="/register" className="btn btn-primary">
                Create Account
              </Link>
              <Link to="/login" className="btn btn-outline">
                Sign In
              </Link>
            </>
          )}
        </div>

        <div className="info-grid">
          <div className="info-box">
            <span className="info-label">Student &amp; Faculty</span>
            <span className="info-value">Self-registration with BCrypt &amp; JWT</span>
          </div>
          <div className="info-box">
            <span className="info-label">Admin Protection</span>
            <span className="info-value">Controlled provisioning · RBAC enforced</span>
          </div>
          <div className="info-box">
            <span className="info-label">Database</span>
            <span className="info-value">Oracle 11g XE (dedicated schema)</span>
          </div>
        </div>
      </section>
    </main>
  );
}
