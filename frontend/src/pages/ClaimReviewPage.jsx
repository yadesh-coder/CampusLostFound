import { useCallback, useEffect, useState } from 'react';
import ClaimCard from '../components/ClaimCard';
import { useAuth } from '../context/AuthContext';
import { CLAIM_STATUSES, listAllClaims, reviewClaim } from '../services/claimApi';
import { extractApiError } from '../services/searchApi';

const STATUS_TABS = ['ALL', ...CLAIM_STATUSES];

export default function ClaimReviewPage() {
  const { user } = useAuth();

  const [statusFilter, setStatusFilter] = useState('PENDING');
  const [claims, setClaims] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');
  const [busy, setBusy] = useState(false);

  const loadClaims = useCallback(async (filter) => {
    setLoading(true);
    setError('');
    try {
      const data = await listAllClaims(filter);
      setClaims(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load claims for review.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadClaims(statusFilter);
  }, [statusFilter, loadClaims]);

  async function handleReview(claimId, decision, reviewNote) {
    setFeedback('');
    setError('');
    setBusy(true);
    try {
      const updated = await reviewClaim(claimId, { decision, reviewNote });
      if (decision === 'APPROVED') {
        setFeedback(
          `Claim #${claimId} approved. Found Report #${updated.foundReport.foundId} is now CLAIMED, and any competing pending claims were automatically rejected.`
        );
      } else {
        setFeedback(`Claim #${claimId} rejected.`);
      }
      await loadClaims(statusFilter);
    } catch (err) {
      setError(extractApiError(err, 'Unable to submit review decision.'));
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="page-container">
      <div className="section-header" style={{ marginBottom: 16 }}>
        <div>
          <span className="badge badge-danger">ADMIN ONLY</span>
          <h1>Claim Review Console</h1>
          <p className="muted" style={{ marginBottom: 0 }}>
            Review submitted ownership claims. Approving one claim marks the found item as claimed and automatically rejects all other pending claims for that found item.
          </p>
        </div>
      </div>

      <div className="tab-bar" role="tablist" aria-label="Filter claims by status">
        {STATUS_TABS.map((tab) => (
          <button
            key={tab}
            type="button"
            role="tab"
            aria-selected={statusFilter === tab}
            className={`tab-btn ${statusFilter === tab ? 'active' : ''}`}
            onClick={() => setStatusFilter(tab)}
          >
            {tab}
          </button>
        ))}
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
            onClick={() => loadClaims(statusFilter)}
          >
            Retry
          </button>
        </div>
      )}

      {loading && (
        <div className="card status-card" role="status" aria-live="polite">
          <div className="spinner" />
          <p className="muted" style={{ marginBottom: 0 }}>Loading claims…</p>
        </div>
      )}

      {!loading && !error && claims.length === 0 && (
        <div className="card status-card">
          <h2>No Claims Found</h2>
          <p className="muted">
            {statusFilter === 'ALL'
              ? 'There are no ownership claims in the system yet.'
              : `No ${statusFilter.toLowerCase()} claims at the moment.`}
          </p>
          {statusFilter !== 'ALL' && (
            <button type="button" className="btn btn-outline" onClick={() => setStatusFilter('ALL')}>
              View All Claims
            </button>
          )}
        </div>
      )}

      {!loading && claims.length > 0 && (
        <>
          <div className="results-summary-bar">
            <p className="results-count" role="status">
              Showing <strong>{claims.length}</strong> claim{claims.length === 1 ? '' : 's'}
            </p>
          </div>
          <div className="match-list">
            {claims.map((claim) => (
              <ClaimCard
                key={claim.claimId}
                claim={claim}
                currentUser={user}
                showAdminControls
                onReview={handleReview}
                busy={busy}
              />
            ))}
          </div>
        </>
      )}
    </main>
  );
}
