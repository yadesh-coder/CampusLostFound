import { useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { submitClaim } from '../services/claimApi';
import { createReportApi, resolveImageUrl } from '../services/reportApi';
import { extractApiError } from '../services/searchApi';

const foundApi = createReportApi('found');
const lostApi = createReportApi('lost');

export default function SubmitClaimPage() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const { user } = useAuth();

  const foundId = searchParams.get('foundId') || '';
  const initialLostId = searchParams.get('lostId') || '';

  const [foundReport, setFoundReport] = useState(null);
  const [myLostReports, setMyLostReports] = useState([]);
  const [lostId, setLostId] = useState(initialLostId);
  const [claimDescription, setClaimDescription] = useState('');
  const [fieldError, setFieldError] = useState('');
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [submitError, setSubmitError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!foundId) {
      setLoadError('No found report was specified. Please select a found item first.');
      setLoading(false);
      return;
    }

    let active = true;
    setLoading(true);
    setLoadError('');

    Promise.all([foundApi.get(foundId), lostApi.mine().catch(() => [])])
      .then(([foundData, lostList]) => {
        if (!active) return;
        setFoundReport(foundData);
        const eligible = (Array.isArray(lostList) ? lostList : []).filter(
          (r) =>
            (r.reportStatus === 'ACTIVE' || r.reportStatus === 'MATCHED') &&
            r.itemStatus === 'LOST'
        );
        setMyLostReports(eligible);
        if (initialLostId && !eligible.some((r) => String(r.lostId) === String(initialLostId))) {
          setLostId('');
        }
      })
      .catch((err) => {
        if (!active) return;
        setLoadError(extractApiError(err, 'Unable to load the selected found report.'));
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [foundId, initialLostId]);

  async function handleSubmit(e) {
    e.preventDefault();
    const trimmed = claimDescription.trim();
    if (trimmed.length < 10 || trimmed.length > 1000) {
      setFieldError('Ownership details must be between 10 and 1000 characters.');
      return;
    }
    setFieldError('');
    setSubmitError('');
    setSubmitting(true);

    try {
      const payload = {
        foundId: Number(foundId),
        claimDescription: trimmed,
      };
      if (lostId) {
        payload.lostId = Number(lostId);
      }
      const created = await submitClaim(payload);
      navigate('/my-claims', {
        state: {
          feedback: `Claim #${created.claimId} submitted successfully and is pending administrator review.`,
        },
      });
    } catch (err) {
      setSubmitError(extractApiError(err, 'Unable to submit your claim.'));
      setSubmitting(false);
    }
  }

  if (loading) {
    return (
      <main className="page-container">
        <div className="card status-card" role="status">
          <div className="spinner" />
          <p className="muted" style={{ marginBottom: 0 }}>Loading found report details…</p>
        </div>
      </main>
    );
  }

  if (loadError || !foundReport) {
    return (
      <main className="page-container">
        <div className="card status-card" role="alert">
          <div className="alert alert-error">{loadError || 'Found report not found.'}</div>
          <Link to="/found-items" className="btn btn-primary">
            Browse Found Items
          </Link>
        </div>
      </main>
    );
  }

  const isOwnReport = Boolean(user && user.userId === foundReport.reporterId);
  const isAvailable =
    foundReport.reportStatus === 'ACTIVE' && foundReport.itemStatus === 'FOUND';
  const imgSrc = resolveImageUrl(foundReport.imageUrl);

  return (
    <main className="page-container">
      <div style={{ marginBottom: 14 }}>
        <Link to={`/found-items/${foundReport.foundId}`}>← Back to Found Report</Link>
      </div>

      <section className="card auth-card-wide" style={{ margin: '0 auto' }}>
        <span className="badge">Ownership Claim</span>
        <h1>Submit Claim</h1>
        <p className="muted">
          Provide specific proof of ownership so an administrator can verify your claim.
        </p>

        <div className="claim-target-summary">
          <div className="match-thumb">
            {imgSrc ? (
              <img src={imgSrc} alt={foundReport.itemName} />
            ) : (
              <span className="thumb-fallback">{foundReport.category.replace('_', ' ')}</span>
            )}
          </div>
          <div>
            <div className="report-meta-top" style={{ marginBottom: 6 }}>
              <span className="type-badge type-found">FOUND #{foundReport.foundId}</span>
              <span className={`status-pill status-${foundReport.reportStatus.toLowerCase()}`}>
                {foundReport.reportStatus}
              </span>
              <span className="category-tag">{foundReport.category.replace('_', ' ')}</span>
            </div>
            <h2 style={{ marginBottom: 4 }}>{foundReport.itemName}</h2>
            <p className="muted" style={{ marginBottom: 0, fontSize: '0.9rem' }}>
              Found at <strong>{foundReport.foundLocation}</strong> on{' '}
              <strong>{foundReport.foundDate}</strong> · Reported by {foundReport.reporterName} (@
              {foundReport.reporterUsername})
            </p>
          </div>
        </div>

        {isOwnReport && (
          <div className="alert alert-warning" role="alert">
            You cannot submit a claim for a found report you created.
          </div>
        )}

        {!isOwnReport && !isAvailable && (
          <div className="alert alert-warning" role="alert">
            This found report is currently <strong>{foundReport.reportStatus}</strong> and is no longer available for claims.
          </div>
        )}

        {submitError && (
          <div className="alert alert-error" role="alert">
            {submitError}
          </div>
        )}

        {!isOwnReport && isAvailable && (
          <form onSubmit={handleSubmit} noValidate>
            <div className="form-group">
              <label htmlFor="claim-description">
                Ownership Details * ({claimDescription.trim().length}/1000)
              </label>
              <textarea
                id="claim-description"
                rows={5}
                maxLength={1000}
                className={fieldError ? 'input-error' : ''}
                value={claimDescription}
                onChange={(e) => {
                  setFieldError('');
                  setClaimDescription(e.target.value);
                }}
                placeholder="Describe unique marks, contents, serial number, stickers, or where/when you lost this item…"
              />
              {fieldError && <span className="field-error">{fieldError}</span>}
            </div>

            <div className="form-group">
              <label htmlFor="claim-lost-id">Link Your Lost Report (optional)</label>
              <select
                id="claim-lost-id"
                value={lostId}
                onChange={(e) => setLostId(e.target.value)}
              >
                <option value="">No linked lost report</option>
                {myLostReports.map((lr) => (
                  <option key={lr.lostId} value={lr.lostId}>
                    LOST #{lr.lostId} — {lr.itemName} ({lr.lostLocation}, {lr.lostDate})
                  </option>
                ))}
              </select>
            </div>

            <div className="form-actions">
              <button type="submit" className="btn btn-primary" disabled={submitting}>
                {submitting ? 'Submitting…' : 'Submit Claim'}
              </button>
              <Link to={`/found-items/${foundReport.foundId}`} className="btn btn-outline">
                Cancel
              </Link>
            </div>
          </form>
        )}
      </section>
    </main>
  );
}
