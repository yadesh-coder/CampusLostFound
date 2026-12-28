import { useState } from 'react';
import { Link } from 'react-router-dom';
import { resolveImageUrl } from '../services/reportApi';

function formatDateTime(value) {
  if (!value) return '';
  try {
    return new Date(value).toLocaleString();
  } catch {
    return String(value);
  }
}

export default function ClaimCard({
  claim,
  currentUser,
  showWithdraw = false,
  showAdminControls = false,
  onWithdraw,
  onReview,
  busy = false,
}) {
  const [reviewNote, setReviewNote] = useState('');
  const [noteError, setNoteError] = useState('');

  const {
    claimId,
    status,
    claimDescription,
    reviewNote: savedReviewNote,
    reviewedAt,
    createdAt,
    claimant,
    reviewedBy,
    foundReport,
    lostReport,
  } = claim;

  const isAdmin = currentUser?.role === 'ADMIN';
  const isOwner = Boolean(currentUser && claimant && currentUser.userId === claimant.userId);
  const isPending = status === 'PENDING';
  const foundImg = resolveImageUrl(foundReport?.imageUrl);

  const canWithdraw = Boolean(showWithdraw && onWithdraw && isOwner && isPending);
  const canReview = Boolean(showAdminControls && onReview && isAdmin && isPending && !isOwner);
  const adminSelfClaim = Boolean(showAdminControls && isAdmin && isPending && isOwner);

  function handleDecision(decision) {
    const trimmed = reviewNote.trim();
    if (trimmed.length > 500) {
      setNoteError('Review note must not exceed 500 characters.');
      return;
    }
    setNoteError('');
    const promptMsg =
      decision === 'APPROVED'
        ? `Approve Claim #${claimId}? This will mark the found report as CLAIMED and automatically reject all other pending claims for this item.`
        : `Reject Claim #${claimId}?`;
    if (!window.confirm(promptMsg)) {
      return;
    }
    onReview(claimId, decision, trimmed);
  }

  function handleWithdrawClick() {
    if (!window.confirm(`Withdraw your pending Claim #${claimId}?`)) {
      return;
    }
    onWithdraw(claimId);
  }

  return (
    <article className="claim-card" data-testid={`claim-card-${claimId}`}>
      <div className="claim-card-header">
        <div className="claim-title-row">
          <span className="match-title">Claim #{claimId}</span>
          <span className={`status-pill claim-status-${status.toLowerCase()}`}>
            {status}
          </span>
        </div>
        {createdAt && (
          <span className="claim-timestamp">Submitted: {formatDateTime(createdAt)}</span>
        )}
      </div>

      <div className="claim-body-grid">
        <div className="match-side match-side-found">
          <div className="match-side-header">
            <span className="type-badge type-found">FOUND #{foundReport.foundId}</span>
            <span className={`status-pill status-${foundReport.reportStatus.toLowerCase()}`}>
              {foundReport.reportStatus}
            </span>
          </div>
          <div className="match-side-content">
            <div className="match-thumb">
              {foundImg ? (
                <img src={foundImg} alt={foundReport.itemName} loading="lazy" />
              ) : (
                <span className="thumb-fallback">{foundReport.category.replace('_', ' ')}</span>
              )}
            </div>
            <div className="match-side-details">
              <h3 className="match-item-title">{foundReport.itemName}</h3>
              <dl className="match-facts">
                <div>
                  <dt>Found Location</dt>
                  <dd>{foundReport.foundLocation}</dd>
                </div>
                <div>
                  <dt>Date Found</dt>
                  <dd>{foundReport.foundDate}</dd>
                </div>
                <div>
                  <dt>Reported By</dt>
                  <dd>
                    {foundReport.reporterName} (@{foundReport.reporterUsername})
                  </dd>
                </div>
              </dl>
              <Link to={`/found-items/${foundReport.foundId}`} className="btn btn-outline btn-sm">
                View Found Report
              </Link>
            </div>
          </div>
        </div>

        <div className="claim-details-panel">
          <div className="claim-field">
            <span className="info-label">Claimant</span>
            <p className="claim-field-value">
              {claimant.fullName} (@{claimant.username})
            </p>
          </div>

          <div className="claim-field">
            <span className="info-label">Ownership Details</span>
            <p className="claim-description">{claimDescription}</p>
          </div>

          {lostReport && (
            <div className="claim-linked-lost">
              <span className="info-label">Linked Lost Report</span>
              <p className="claim-field-value">
                <Link to={`/lost-items/${lostReport.lostId}`}>
                  LOST #{lostReport.lostId}: {lostReport.itemName}
                </Link>{' '}
                <span className={`status-pill status-${lostReport.reportStatus.toLowerCase()}`}>
                  {lostReport.reportStatus}
                </span>
              </p>
            </div>
          )}

          {!isPending && (
            <div className="claim-review-summary">
              <span className="info-label">Review Decision</span>
              <p className="claim-field-value">
                <strong>{status}</strong>
                {reviewedBy && (
                  <>
                    {' '}by {reviewedBy.fullName} (@{reviewedBy.username})
                  </>
                )}
                {reviewedAt && (
                  <span className="claim-timestamp"> · {formatDateTime(reviewedAt)}</span>
                )}
              </p>
              {savedReviewNote && (
                <p className="claim-review-note">Note: {savedReviewNote}</p>
              )}
            </div>
          )}
        </div>
      </div>

      {adminSelfClaim && (
        <div className="alert alert-warning" style={{ marginTop: 14, marginBottom: 0 }}>
          Administrators cannot review their own claims.
        </div>
      )}

      {canReview && (
        <div className="claim-admin-review-box">
          <p className="claim-policy-note">
            Approving this claim automatically rejects all other pending claims for Found Report #{foundReport.foundId}.
          </p>
          <div className="form-group" style={{ marginBottom: 10 }}>
            <label htmlFor={`review-note-${claimId}`}>Review Note (optional, max 500 chars)</label>
            <textarea
              id={`review-note-${claimId}`}
              rows={2}
              maxLength={500}
              value={reviewNote}
              onChange={(e) => {
                setNoteError('');
                setReviewNote(e.target.value);
              }}
              placeholder="Explain why this claim is approved or rejected…"
              disabled={busy}
            />
            {noteError && <span className="field-error">{noteError}</span>}
          </div>
          <div className="form-actions">
            <button
              type="button"
              className="btn btn-primary btn-sm"
              disabled={busy}
              onClick={() => handleDecision('APPROVED')}
            >
              {busy ? 'Processing…' : 'Approve Claim'}
            </button>
            <button
              type="button"
              className="btn btn-danger btn-sm"
              disabled={busy}
              onClick={() => handleDecision('REJECTED')}
            >
              {busy ? 'Processing…' : 'Reject Claim'}
            </button>
          </div>
        </div>
      )}

      {canWithdraw && (
        <div className="match-actions">
          <span className="muted" style={{ marginBottom: 0, fontSize: '0.84rem' }}>
            You can withdraw this claim while it is still pending review.
          </span>
          <button
            type="button"
            className="btn btn-danger btn-sm"
            disabled={busy}
            onClick={handleWithdrawClick}
          >
            {busy ? 'Withdrawing…' : 'Withdraw Claim'}
          </button>
        </div>
      )}
    </article>
  );
}
