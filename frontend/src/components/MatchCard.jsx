import { Link } from 'react-router-dom';
import { resolveImageUrl } from '../services/reportApi';
import { parseMatchReasons } from '../services/searchApi';

function getScoreTier(score) {
  if (score >= 75) return 'high';
  if (score >= 55) return 'medium';
  return 'low';
}

function MatchReportSummary({ report, type }) {
  const isFound = type === 'found';
  const id = isFound ? report.foundId : report.lostId;
  const location = isFound ? report.foundLocation : report.lostLocation;
  const date = isFound ? report.foundDate : report.lostDate;
  const detailPath = isFound ? `/found-items/${id}` : `/lost-items/${id}`;
  const imgSrc = resolveImageUrl(report.imageUrl);

  return (
    <div className={`match-side match-side-${type}`}>
      <div className="match-side-header">
        <span className={`type-badge type-${type}`}>
          {isFound ? 'FOUND' : 'LOST'} #{id}
        </span>
        <span className={`status-pill status-${report.reportStatus.toLowerCase()}`}>
          {report.reportStatus}
        </span>
      </div>

      <div className="match-side-content">
        <div className="match-thumb">
          {imgSrc ? (
            <img src={imgSrc} alt={report.itemName} loading="lazy" />
          ) : (
            <span className="thumb-fallback">{report.category.replace('_', ' ')}</span>
          )}
        </div>

        <div className="match-side-details">
          <h4 className="match-item-title">{report.itemName}</h4>
          <p className="match-item-meta">
            <span className="category-tag">{report.category.replace('_', ' ')}</span>
            {report.color && <span className="category-tag">{report.color}</span>}
            {report.brand && <span className="category-tag">{report.brand}</span>}
          </p>
          <p className="match-item-desc">{report.description}</p>
          <dl className="match-facts">
            <div>
              <dt>{isFound ? 'Found Location' : 'Lost Location'}</dt>
              <dd>{location}</dd>
            </div>
            <div>
              <dt>{isFound ? 'Date Found' : 'Date Lost'}</dt>
              <dd>{date}</dd>
            </div>
            <div>
              <dt>Reported By</dt>
              <dd>
                {report.reporterName} (@{report.reporterUsername})
              </dd>
            </div>
          </dl>
          <Link to={detailPath} className="btn btn-outline btn-sm">
            View {isFound ? 'Found' : 'Lost'} Report
          </Link>
        </div>
      </div>
    </div>
  );
}

export default function MatchCard({
  match,
  currentUser,
  contextType = null,
  onRefresh,
  onUpdateStatus,
  busy = false,
}) {
  const { lostReport, foundReport, matchId, matchScore, matchReason, matchStatus } = match;
  const reasons = parseMatchReasons(matchReason);
  const scoreTier = getScoreTier(matchScore);

  const isAdmin = currentUser?.role === 'ADMIN';
  const ownsLost = Boolean(currentUser && currentUser.userId === lostReport.reporterId);
  const ownsFound = Boolean(currentUser && currentUser.userId === foundReport.reporterId);

  const canRefreshLost = Boolean(onRefresh && (isAdmin || ownsLost) && contextType !== 'found');
  const canRefreshFound = Boolean(onRefresh && (isAdmin || ownsFound) && contextType !== 'lost');
  const showAdminDecisionControls = Boolean(onUpdateStatus && isAdmin);

  return (
    <article className="match-card" data-testid={`match-card-${matchId}`}>
      <div className="match-card-header">
        <div className="match-score-block">
          <div className={`match-score-badge score-${scoreTier}`}>
            <span className="score-value">{matchScore}</span>
            <span className="score-max">/100</span>
          </div>
          <div className="match-score-info">
            <div className="match-score-label-row">
              <span className="match-title">Match #{matchId}</span>
              <span className={`status-pill match-status-${matchStatus.toLowerCase()}`}>
                {matchStatus}
              </span>
            </div>
            <div className="score-bar" aria-hidden="true">
              <div
                className={`score-bar-fill score-${scoreTier}`}
                style={{ width: `${Math.max(0, Math.min(100, matchScore))}%` }}
              />
            </div>
          </div>
        </div>
      </div>

      {reasons.length > 0 && (
        <div className="match-reasons">
          <span className="info-label">Why these may match</span>
          <ul className="reason-list">
            {reasons.map((reason, idx) => (
              <li key={`${matchId}-reason-${idx}`} className="reason-chip">
                {reason}
              </li>
            ))}
          </ul>
        </div>
      )}

      <div className="match-comparison-grid">
        <MatchReportSummary report={lostReport} type="lost" />
        <MatchReportSummary report={foundReport} type="found" />
      </div>

      <p className="match-disclaimer">
        Possible matches are suggestions only and do not automatically confirm ownership.
      </p>

      {(canRefreshLost || canRefreshFound || showAdminDecisionControls) && (
        <div className="match-actions">
          <div className="match-actions-group">
            {canRefreshLost && (
              <button
                type="button"
                className="btn btn-outline btn-sm"
                disabled={busy}
                onClick={() => onRefresh('lost', lostReport.lostId)}
              >
                Refresh Lost #{lostReport.lostId}
              </button>
            )}
            {canRefreshFound && (
              <button
                type="button"
                className="btn btn-outline btn-sm"
                disabled={busy}
                onClick={() => onRefresh('found', foundReport.foundId)}
              >
                Refresh Found #{foundReport.foundId}
              </button>
            )}
          </div>

          {showAdminDecisionControls && (
            <div className="match-actions-group">
              {matchStatus !== 'CONFIRMED' && (
                <button
                  type="button"
                  className="btn btn-primary btn-sm"
                  disabled={busy}
                  onClick={() => onUpdateStatus(matchId, 'CONFIRMED')}
                >
                  Confirm Match
                </button>
              )}
              {matchStatus !== 'DISMISSED' && (
                <button
                  type="button"
                  className="btn btn-danger btn-sm"
                  disabled={busy}
                  onClick={() => onUpdateStatus(matchId, 'DISMISSED')}
                >
                  Dismiss Match
                </button>
              )}
            </div>
          )}
        </div>
      )}
    </article>
  );
}
