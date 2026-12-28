import { useCallback, useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import ClaimCard from '../components/ClaimCard';
import { useAuth } from '../context/AuthContext';
import { CLAIM_STATUSES, listMyClaims, withdrawClaim } from '../services/claimApi';
import { extractApiError } from '../services/searchApi';

const TABS = ['ALL', ...CLAIM_STATUSES];

export default function MyClaimsPage() {
  const { user } = useAuth();
  const location = useLocation();

  const [claims, setClaims] = useState([]);
  const [statusTab, setStatusTab] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState(() => location.state?.feedback || '');
  const [busy, setBusy] = useState(false);

  const loadClaims = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await listMyClaims();
      setClaims(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load your claims.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadClaims();
  }, [loadClaims]);

  async function handleWithdraw(claimId) {
    setFeedback('');
    setError('');
    setBusy(true);
    try {
      await withdrawClaim(claimId);
      setFeedback(`Claim #${claimId} was withdrawn.`);
      await loadClaims();
    } catch (err) {
      setError(extractApiError(err, 'Unable to withdraw this claim.'));
    } finally {
      setBusy(false);
    }
  }

  const filtered =
    statusTab === 'ALL' ? claims : claims.filter((c) => c.status === statusTab);

  return (
    <main className="page-container">
      <div className="section-header" style={{ marginBottom: 20 }}>
        <div>
          <span className="badge">Claim Tracking</span>
          <h1>My Claims</h1>
          <p className="muted" style={{ marginBottom: 0 }}>
            Track ownership claims you have submitted and view administrator review decisions.
          </p>
        </div>
        <Link to="/found-items" className="btn btn-primary">
          Browse Found Items
        </Link>
      </div>

      <div className="tab-bar" role="tablist" aria-label="Filter my claims by status">
        {TABS.map((tab) => {
          const count =
            tab === 'ALL' ? claims.length : claims.filter((c) => c.status === tab).length;
          return (
            <button
              key={tab}
              type="button"
              role="tab"
              aria-selected={statusTab === tab}
              className={`tab-btn ${statusTab === tab ? 'active' : ''}`}
              onClick={() => setStatusTab(tab)}
            >
              {tab} ({count})
            </button>
          );
        })}
      </div>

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
            onClick={loadClaims}
          >
            Retry
          </button>
        </div>
      )}

      {loading && (
        <div className="card status-card" role="status" aria-live="polite">
          <div className="spinner" />
          <p className="muted" style={{ marginBottom: 0 }}>Loading your claims…</p>
        </div>
      )}

      {!loading && !error && filtered.length === 0 && (
        <div className="card status-card">
          <h2>No Claims Found</h2>
          <p className="muted">
            {statusTab === 'ALL'
              ? 'You have not submitted any ownership claims yet.'
              : `You have no ${statusTab.toLowerCase()} claims.`}
          </p>
          {statusTab === 'ALL' ? (
            <Link to="/found-items" className="btn btn-primary">
              Browse Found Items
            </Link>
          ) : (
            <button type="button" className="btn btn-outline" onClick={() => setStatusTab('ALL')}>
              Show All Claims
            </button>
          )}
        </div>
      )}

      {!loading && filtered.length > 0 && (
        <div className="match-list">
          {filtered.map((claim) => (
            <ClaimCard
              key={claim.claimId}
              claim={claim}
              currentUser={user}
              showWithdraw
              onWithdraw={handleWithdraw}
              busy={busy}
            />
          ))}
        </div>
      )}
    </main>
  );
}
