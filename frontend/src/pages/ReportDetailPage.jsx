import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import ItemReportForm from '../components/ItemReportForm';
import MatchCard from '../components/MatchCard';
import { useAuth } from '../context/AuthContext';
import {
  FOUND_REPORT_STATUSES,
  ITEM_STATUSES,
  LOST_REPORT_STATUSES,
  createReportApi,
  resolveImageUrl,
} from '../services/reportApi';
import {
  extractApiError,
  formatScanSummary,
  getMatchesForFound,
  getMatchesForLost,
  refreshFoundMatches,
  refreshLostMatches,
  updateMatchStatus,
} from '../services/searchApi';

export default function ReportDetailPage({ type }) {
  const isFound = type === 'found';
  const apiClient = createReportApi(type);
  const { id } = useParams();
  const navigate = useNavigate();
  const { user } = useAuth();

  const [report, setReport] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');
  const [editing, setEditing] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [statusForm, setStatusForm] = useState({ reportStatus: '', itemStatus: '' });

  const [matches, setMatches] = useState([]);
  const [matchesLoading, setMatchesLoading] = useState(true);
  const [matchesError, setMatchesError] = useState('');
  const [matchFeedback, setMatchFeedback] = useState('');
  const [matchFeedbackTone, setMatchFeedbackTone] = useState('success');
  const [matchBusy, setMatchBusy] = useState(false);

  async function loadReportMatches(targetType, targetId) {
    setMatchesLoading(true);
    setMatchesError('');
    try {
      const data = targetType === 'found'
        ? await getMatchesForFound(targetId)
        : await getMatchesForLost(targetId);
      setMatches(Array.isArray(data) ? data : []);
    } catch (err) {
      setMatchesError(extractApiError(err, 'Unable to load possible matches.'));
    } finally {
      setMatchesLoading(false);
    }
  }

  useEffect(() => {
    setLoading(true);
    setError('');
    setFeedback('');
    setEditing(false);
    setMatches([]);
    setMatchesError('');
    setMatchFeedback('');
    apiClient
      .get(id)
      .then((data) => {
        setReport(data);
        setStatusForm({ reportStatus: data.reportStatus, itemStatus: data.itemStatus });
      })
      .catch((err) => setError(extractApiError(err, 'Report not found.')))
      .finally(() => setLoading(false));
    loadReportMatches(type, id);
  }, [id, type]);

  if (loading) {
    return (
      <main className="page-container">
        <div className="card status-card"><div className="spinner" /><p className="muted">Loading report…</p></div>
      </main>
    );
  }

  if (error && !report) {
    return (
      <main className="page-container">
        <div className="card status-card">
          <div className="alert alert-error">{error}</div>
          <Link to={isFound ? '/found-items' : '/lost-items'} className="btn btn-primary">
            Back to List
          </Link>
        </div>
      </main>
    );
  }

  const canModify = user && (user.userId === report.reporterId || user.role === 'ADMIN');
  const isAdmin = user && user.role === 'ADMIN';
  const reportStatuses = isFound ? FOUND_REPORT_STATUSES : LOST_REPORT_STATUSES;
  const imgSrc = resolveImageUrl(report.imageUrl);
  const listPath = isFound ? '/found-items' : '/lost-items';

  async function handleEdit(payload, imageFile) {
    setError('');
    setFeedback('');
    let updated = await apiClient.update(id, payload);
    if (imageFile) {
      updated = await apiClient.uploadImage(id, imageFile);
    }
    setReport(updated);
    setEditing(false);
    setFeedback('Report updated successfully.');
  }

  async function handleImageReplace(e) {
    const file = e.target.files?.[0];
    if (!file) return;
    setError('');
    setFeedback('');
    setUploading(true);
    try {
      const updated = await apiClient.uploadImage(id, file);
      setReport(updated);
      setFeedback('Image updated successfully.');
    } catch (err) {
      setError(err.response?.data?.message || 'Failed to upload image.');
    } finally {
      setUploading(false);
      e.target.value = '';
    }
  }

  async function handleStatusSave(e) {
    e.preventDefault();
    setError('');
    setFeedback('');
    try {
      const updated = await apiClient.updateStatus(id, statusForm);
      setReport(updated);
      setFeedback('Status updated by administrator.');
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to update status.');
    }
  }

  async function handleDelete() {
    if (!window.confirm('Are you sure you want to permanently delete this report?')) {
      return;
    }
    setError('');
    setDeleting(true);
    try {
      await apiClient.remove(id);
      navigate(listPath);
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to delete report.');
      setDeleting(false);
    }
  }

  async function handleRefreshMatches(targetType = type, targetId = id) {
    setMatchFeedback('');
    setMatchesError('');
    setMatchBusy(true);
    try {
      const summary = targetType === 'found'
        ? await refreshFoundMatches(targetId)
        : await refreshLostMatches(targetId);
      setMatchFeedbackTone(summary?.truncated ? 'warning' : 'success');
      setMatchFeedback(formatScanSummary(summary, 'Match refresh'));
      await loadReportMatches(type, id);
    } catch (err) {
      setMatchesError(extractApiError(err, 'Unable to refresh matches.'));
    } finally {
      setMatchBusy(false);
    }
  }

  async function handleMatchStatusUpdate(matchId, nextStatus) {
    setMatchFeedback('');
    setMatchesError('');
    setMatchBusy(true);
    try {
      const updated = await updateMatchStatus(matchId, nextStatus);
      setMatchFeedbackTone('success');
      setMatchFeedback(`Match #${matchId} marked as ${updated.matchStatus}.`);
      await loadReportMatches(type, id);
    } catch (err) {
      setMatchesError(extractApiError(err, 'Unable to update match status.'));
    } finally {
      setMatchBusy(false);
    }
  }

  return (
    <main className="page-container">
      <div style={{ marginBottom: 14 }}>
        <Link to={listPath}>← Back to {isFound ? 'Found Items' : 'Lost Items'}</Link>
      </div>

      <section className="card">
        {feedback && <div className="alert alert-success">{feedback}</div>}
        {error && <div className="alert alert-error">{error}</div>}

        {editing ? (
          <>
            <h1>Edit {isFound ? 'Found' : 'Lost'} Report</h1>
            <ItemReportForm
              type={type}
              initialValues={report}
              submitLabel="Save Changes"
              onSubmit={handleEdit}
              onCancel={() => setEditing(false)}
            />
          </>
        ) : (
          <div className="detail-layout">
            <div className="detail-media">
              {imgSrc ? (
                <img src={imgSrc} alt={report.itemName} className="detail-image" />
              ) : (
                <div className="detail-image-placeholder">
                  No Image Uploaded
                </div>
              )}
              {canModify && (
                <label className="btn btn-outline btn-sm btn-full" style={{ marginTop: 10 }}>
                  {uploading ? 'Uploading…' : imgSrc ? 'Replace Image' : 'Upload Image'}
                  <input
                    type="file"
                    accept="image/jpeg,image/png,image/webp"
                    onChange={handleImageReplace}
                    disabled={uploading}
                    style={{ display: 'none' }}
                  />
                </label>
              )}
            </div>

            <div className="detail-info">
              <div className="report-meta-top" style={{ marginBottom: 8 }}>
                <span className={`status-pill status-${report.reportStatus.toLowerCase()}`}>
                  Report: {report.reportStatus}
                </span>
                <span className="category-tag">Item: {report.itemStatus}</span>
                <span className="category-tag">{report.category.replace('_', ' ')}</span>
              </div>

              <h1>{report.itemName}</h1>
              <p className="muted" style={{ marginBottom: 18 }}>{report.description}</p>

              <div className="profile-grid" style={{ marginBottom: 20 }}>
                <div className="info-box">
                  <span className="info-label">{isFound ? 'Found Location' : 'Lost Location'}</span>
                  <span className="info-value">{isFound ? report.foundLocation : report.lostLocation}</span>
                </div>
                <div className="info-box">
                  <span className="info-label">{isFound ? 'Date Found' : 'Date Lost'}</span>
                  <span className="info-value">{isFound ? report.foundDate : report.lostDate}</span>
                </div>
                <div className="info-box">
                  <span className="info-label">Color</span>
                  <span className="info-value">{report.color || 'Not specified'}</span>
                </div>
                <div className="info-box">
                  <span className="info-label">Brand</span>
                  <span className="info-value">{report.brand || 'Not specified'}</span>
                </div>
                <div className="info-box">
                  <span className="info-label">Identification Details</span>
                  <span className="info-value">{report.identificationDetails || 'None provided'}</span>
                </div>
                <div className="info-box">
                  <span className="info-label">Reported By</span>
                  <span className="info-value">{report.reporterName} (@{report.reporterUsername})</span>
                </div>
              </div>

              {isFound &&
                user &&
                user.userId !== report.reporterId &&
                report.reportStatus === 'ACTIVE' &&
                report.itemStatus === 'FOUND' && (
                  <div className="form-actions" style={{ marginBottom: 8 }}>
                    <Link
                      to={`/claims/new?foundId=${report.foundId}`}
                      className="btn btn-primary"
                    >
                      Claim This Item
                    </Link>
                  </div>
                )}

              {canModify && (
                <div className="form-actions">
                  <button type="button" className="btn btn-primary" onClick={() => setEditing(true)}>
                    Edit Report
                  </button>
                  <button
                    type="button"
                    className="btn btn-danger"
                    onClick={handleDelete}
                    disabled={deleting}
                  >
                    {deleting ? 'Deleting…' : 'Delete Report'}
                  </button>
                </div>
              )}

              {isAdmin && (
                <form className="admin-status-box" onSubmit={handleStatusSave}>
                  <h3>Admin Status Controls</h3>
                  <div className="form-grid">
                    <div className="form-group">
                      <label htmlFor="adm-rep-status">Report Status</label>
                      <select
                        id="adm-rep-status"
                        value={statusForm.reportStatus}
                        onChange={(e) => setStatusForm((p) => ({ ...p, reportStatus: e.target.value }))}
                      >
                        {reportStatuses.map((s) => (
                          <option key={s} value={s}>{s}</option>
                        ))}
                      </select>
                    </div>
                    <div className="form-group">
                      <label htmlFor="adm-item-status">Item Status</label>
                      <select
                        id="adm-item-status"
                        value={statusForm.itemStatus}
                        onChange={(e) => setStatusForm((p) => ({ ...p, itemStatus: e.target.value }))}
                      >
                        {ITEM_STATUSES.map((s) => (
                          <option key={s} value={s}>{s}</option>
                        ))}
                      </select>
                    </div>
                  </div>
                  <button type="submit" className="btn btn-outline btn-sm">
                    Update Status
                  </button>
                </form>
              )}
            </div>
          </div>
        )}
      </section>

      <section className="card" style={{ marginTop: 22 }} aria-labelledby="possible-matches-heading">
        <div className="section-header" style={{ marginBottom: 16 }}>
          <div>
            <span className="badge">Smart Suggestions</span>
            <h2 id="possible-matches-heading">Possible Matches</h2>
            <p className="muted" style={{ marginBottom: 0 }}>
              Candidate {isFound ? 'lost' : 'found'} reports that may match this item. Matches are suggestions only.
            </p>
          </div>
          {canModify && (
            <button
              type="button"
              className="btn btn-outline btn-sm"
              disabled={matchBusy || matchesLoading}
              onClick={() => handleRefreshMatches(type, id)}
            >
              {matchBusy ? 'Refreshing…' : 'Refresh Matches'}
            </button>
          )}
        </div>

        {matchFeedback && (
          <div
            className={`alert ${matchFeedbackTone === 'warning' ? 'alert-warning' : 'alert-success'}`}
            role="status"
          >
            {matchFeedback}
          </div>
        )}

        {matchesError && (
          <div className="alert alert-error" role="alert">
            {matchesError}{' '}
            <button
              type="button"
              className="btn btn-outline btn-sm"
              style={{ marginLeft: 8 }}
              onClick={() => loadReportMatches(type, id)}
            >
              Retry
            </button>
          </div>
        )}

        {matchesLoading && (
          <div className="status-card" role="status" aria-live="polite" style={{ margin: '12px auto' }}>
            <div className="spinner" />
            <p className="muted" style={{ marginBottom: 0 }}>Checking possible matches…</p>
          </div>
        )}

        {!matchesLoading && !matchesError && matches.length === 0 && (
          <p className="muted" style={{ marginBottom: 0 }}>
            No possible matches found for this report yet.
          </p>
        )}

        {!matchesLoading && matches.length > 0 && (
          <div className="match-list">
            {matches.map((match) => (
              <MatchCard
                key={match.matchId}
                match={match}
                currentUser={user}
                contextType={type}
                onRefresh={handleRefreshMatches}
                onUpdateStatus={handleMatchStatusUpdate}
                busy={matchBusy}
              />
            ))}
          </div>
        )}
      </section>
    </main>
  );
}
