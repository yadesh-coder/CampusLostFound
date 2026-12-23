import { useCallback, useEffect, useState } from 'react';
import MatchCard from '../components/MatchCard';
import { useAuth } from '../context/AuthContext';
import {
  MATCH_STATUSES,
  extractApiError,
  formatScanSummary,
  listMatches,
  refreshFoundMatches,
  refreshLostMatches,
  runFullMatchScan,
  updateMatchStatus,
} from '../services/searchApi';

export default function MatchesPage() {
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';

  const [filters, setFilters] = useState({ status: '', minScore: '' });
  const [appliedFilters, setAppliedFilters] = useState({ status: '', minScore: '' });
  const [validationError, setValidationError] = useState('');

  const [matches, setMatches] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');
  const [feedbackTone, setFeedbackTone] = useState('success');
  const [actionBusy, setActionBusy] = useState(false);

  const loadMatches = useCallback(async (queryFilters) => {
    setLoading(true);
    setError('');
    try {
      const data = await listMatches(queryFilters);
      setMatches(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load match suggestions.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadMatches(appliedFilters);
  }, [appliedFilters, loadMatches]);

  function handleFilterSubmit(e) {
    e.preventDefault();
    if (filters.minScore !== '') {
      const num = Number(filters.minScore);
      if (Number.isNaN(num) || num < 0 || num > 100) {
        setValidationError('Minimum score must be a number between 0 and 100.');
        return;
      }
    }
    setValidationError('');
    setAppliedFilters({
      status: filters.status,
      minScore: filters.minScore,
    });
  }

  function handleClearFilters() {
    setValidationError('');
    const cleared = { status: '', minScore: '' };
    setFilters(cleared);
    setAppliedFilters(cleared);
  }

  async function handleRefresh(reportType, reportId) {
    setFeedback('');
    setError('');
    setActionBusy(true);
    try {
      const summary = reportType === 'found'
        ? await refreshFoundMatches(reportId)
        : await refreshLostMatches(reportId);
      setFeedbackTone(summary?.truncated ? 'warning' : 'success');
      setFeedback(
        formatScanSummary(summary, `Refresh for ${reportType.toUpperCase()} #${reportId}`)
      );
      await loadMatches(appliedFilters);
    } catch (err) {
      setError(extractApiError(err, 'Unable to refresh matches for this report.'));
    } finally {
      setActionBusy(false);
    }
  }

  async function handleFullScan() {
    setFeedback('');
    setError('');
    setActionBusy(true);
    try {
      const summary = await runFullMatchScan();
      setFeedbackTone(summary?.truncated ? 'warning' : 'success');
      setFeedback(formatScanSummary(summary, 'Full match scan'));
      await loadMatches(appliedFilters);
    } catch (err) {
      setError(extractApiError(err, 'Unable to run the full match scan.'));
    } finally {
      setActionBusy(false);
    }
  }

  async function handleUpdateStatus(matchId, nextStatus) {
    setFeedback('');
    setError('');
    setActionBusy(true);
    try {
      const updated = await updateMatchStatus(matchId, nextStatus);
      setFeedbackTone('success');
      setFeedback(`Match #${matchId} marked as ${updated.matchStatus}.`);
      await loadMatches(appliedFilters);
    } catch (err) {
      setError(extractApiError(err, 'Unable to update match status.'));
    } finally {
      setActionBusy(false);
    }
  }

  return (
    <main className="page-container">
      <div className="section-header" style={{ marginBottom: 20 }}>
        <div>
          <span className="badge">Smart Suggestions</span>
          <h1>Possible Matches</h1>
          <p className="muted" style={{ marginBottom: 0 }}>
            Review candidate pairs between lost and found reports. Scores help prioritize review; ownership is never assigned automatically.
          </p>
        </div>

        {isAdmin && (
          <button
            type="button"
            className="btn btn-primary"
            disabled={actionBusy}
            onClick={handleFullScan}
          >
            {actionBusy ? 'Scanning…' : 'Run Full Match Scan'}
          </button>
        )}
      </div>

      <section className="card filter-card">
        <form onSubmit={handleFilterSubmit} noValidate>
          <div className="filter-grid filter-grid-compact">
            <div className="form-group">
              <label htmlFor="match-status-filter">Match Status</label>
              <select
                id="match-status-filter"
                value={filters.status}
                onChange={(e) => setFilters((prev) => ({ ...prev, status: e.target.value }))}
              >
                <option value="">All Statuses</option>
                {MATCH_STATUSES.map((s) => (
                  <option key={s} value={s}>
                    {s}
                  </option>
                ))}
              </select>
            </div>

            <div className="form-group">
              <label htmlFor="match-min-score">Minimum Score (0–100)</label>
              <input
                id="match-min-score"
                type="number"
                min="0"
                max="100"
                placeholder="e.g. 60"
                value={filters.minScore}
                onChange={(e) => {
                  setValidationError('');
                  setFilters((prev) => ({ ...prev, minScore: e.target.value }));
                }}
              />
            </div>

            <div className="form-actions match-filter-actions">
              <button type="submit" className="btn btn-primary" disabled={loading}>
                Apply Filters
              </button>
              <button type="button" className="btn btn-outline" onClick={handleClearFilters}>
                Clear Filters
              </button>
            </div>
          </div>

          {validationError && (
            <div className="alert alert-error" role="alert">
              {validationError}
            </div>
          )}
        </form>
      </section>

      {feedback && (
        <div
          className={`alert ${feedbackTone === 'warning' ? 'alert-warning' : 'alert-success'}`}
          role="status"
        >
          {feedback}
        </div>
      )}

      {error && (
        <div className="alert alert-error" role="alert">
          {error}
        </div>
      )}

      {loading && (
        <div className="card status-card" role="status" aria-live="polite">
          <div className="spinner" />
          <p className="muted" style={{ marginBottom: 0 }}>Loading match suggestions…</p>
        </div>
      )}

      {!loading && error && matches.length === 0 && (
        <div className="card status-card">
          <p className="muted">Could not load match suggestions.</p>
          <button
            type="button"
            className="btn btn-primary"
            onClick={() => loadMatches(appliedFilters)}
          >
            Retry Loading Matches
          </button>
        </div>
      )}

      {!loading && !error && matches.length === 0 && (
        <div className="card status-card">
          <h2>No Matches Found</h2>
          <p className="muted">
            No candidate pairs match the current filters. Try lowering the minimum score or clearing filters.
          </p>
          <button type="button" className="btn btn-outline" onClick={handleClearFilters}>
            Reset Filters
          </button>
        </div>
      )}

      {!loading && matches.length > 0 && (
        <>
          <div className="results-summary-bar">
            <p className="results-count" role="status">
              Showing <strong>{matches.length}</strong> match suggestion{matches.length === 1 ? '' : 's'}
            </p>
          </div>
          <div className="match-list">
            {matches.map((match) => (
              <MatchCard
                key={match.matchId}
                match={match}
                currentUser={user}
                onRefresh={handleRefresh}
                onUpdateStatus={handleUpdateStatus}
                busy={actionBusy}
              />
            ))}
          </div>
        </>
      )}
    </main>
  );
}
