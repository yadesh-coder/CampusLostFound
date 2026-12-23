import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import ReportCard from '../components/ReportCard';
import { CATEGORIES } from '../services/reportApi';
import {
  REPORT_TYPES,
  SEARCH_PAGE_SIZES,
  extractApiError,
  getStatusOptionsForType,
  searchReports,
} from '../services/searchApi';

function readFiltersFromParams(searchParams) {
  const rawType = (searchParams.get('type') || 'ALL').toUpperCase();
  const type = REPORT_TYPES.includes(rawType) ? rawType : 'ALL';
  const rawSize = Number(searchParams.get('size'));
  const size = SEARCH_PAGE_SIZES.includes(rawSize) ? rawSize : 12;
  const rawPage = Number(searchParams.get('page'));
  const page = Number.isInteger(rawPage) && rawPage >= 0 ? rawPage : 0;

  return {
    q: searchParams.get('q') || '',
    type,
    category: searchParams.get('category') || '',
    location: searchParams.get('location') || '',
    status: searchParams.get('status') || '',
    fromDate: searchParams.get('fromDate') || '',
    toDate: searchParams.get('toDate') || '',
    page,
    size,
  };
}

function toQueryParams(filters) {
  const params = new URLSearchParams();
  if (filters.q.trim()) params.set('q', filters.q.trim());
  if (filters.type && filters.type !== 'ALL') params.set('type', filters.type);
  if (filters.category) params.set('category', filters.category);
  if (filters.location.trim()) params.set('location', filters.location.trim());
  if (filters.status) params.set('status', filters.status);
  if (filters.fromDate) params.set('fromDate', filters.fromDate);
  if (filters.toDate) params.set('toDate', filters.toDate);
  if (filters.page > 0) params.set('page', String(filters.page));
  if (filters.size !== 12) params.set('size', String(filters.size));
  return params;
}

function toReportCardProps(item) {
  const isFound = item.reportType === 'FOUND';
  const normalized = isFound
    ? {
        ...item,
        foundId: item.reportId,
        foundLocation: item.location,
        foundDate: item.reportDate,
      }
    : {
        ...item,
        lostId: item.reportId,
        lostLocation: item.location,
        lostDate: item.reportDate,
      };
  return { report: normalized, type: isFound ? 'found' : 'lost' };
}

export default function SearchPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [formState, setFormState] = useState(() => readFiltersFromParams(searchParams));
  const [validationError, setValidationError] = useState('');
  const [result, setResult] = useState({
    items: [],
    page: 0,
    size: 12,
    totalElements: 0,
    totalPages: 0,
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [retryCount, setRetryCount] = useState(0);

  const activeFilters = readFiltersFromParams(searchParams);

  useEffect(() => {
    setFormState(readFiltersFromParams(searchParams));
  }, [searchParams]);

  const loadResults = useCallback(async (filters) => {
    setLoading(true);
    setError('');
    try {
      const data = await searchReports(filters);
      setResult({
        items: Array.isArray(data?.items) ? data.items : [],
        page: typeof data?.page === 'number' ? data.page : filters.page,
        size: typeof data?.size === 'number' ? data.size : filters.size,
        totalElements: typeof data?.totalElements === 'number' ? data.totalElements : 0,
        totalPages: typeof data?.totalPages === 'number' ? data.totalPages : 0,
      });
    } catch (err) {
      setError(extractApiError(err, 'Unable to search reports right now.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    const filters = readFiltersFromParams(searchParams);
    if (filters.fromDate && filters.toDate && filters.fromDate > filters.toDate) {
      setValidationError('From date cannot be after to date.');
      setLoading(false);
      return;
    }
    setValidationError('');
    loadResults(filters);
  }, [searchParams, retryCount, loadResults]);

  const statusOptions = getStatusOptionsForType(formState.type);

  function handleFieldChange(field, value) {
    setValidationError('');
    setFormState((prev) => {
      const next = { ...prev, [field]: value };
      if (field === 'type') {
        const validStatuses = getStatusOptionsForType(value);
        if (next.status && !validStatuses.includes(next.status)) {
          next.status = '';
        }
      }
      return next;
    });
  }

  function handleSubmit(e) {
    e.preventDefault();
    if (formState.fromDate && formState.toDate && formState.fromDate > formState.toDate) {
      setValidationError('From date cannot be after to date.');
      return;
    }
    setValidationError('');
    setSearchParams(toQueryParams({ ...formState, page: 0 }));
  }

  function handleClear() {
    const cleared = {
      q: '',
      type: 'ALL',
      category: '',
      location: '',
      status: '',
      fromDate: '',
      toDate: '',
      page: 0,
      size: 12,
    };
    setValidationError('');
    setFormState(cleared);
    setSearchParams(new URLSearchParams());
  }

  function handlePageChange(nextPage) {
    if (nextPage < 0 || nextPage >= result.totalPages) return;
    setSearchParams(toQueryParams({ ...activeFilters, page: nextPage }));
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  function handleRetry() {
    setRetryCount((c) => c + 1);
  }

  const startItem = result.totalElements === 0 ? 0 : result.page * result.size + 1;
  const endItem = Math.min(result.totalElements, (result.page + 1) * result.size);

  return (
    <main className="page-container">
      <div className="section-header" style={{ marginBottom: 20 }}>
        <div>
          <span className="badge">Combined Search</span>
          <h1>Search Lost &amp; Found Items</h1>
          <p className="muted" style={{ marginBottom: 0 }}>
            Search across all campus lost and found reports using keyword, category, location, status, and date filters.
          </p>
        </div>
      </div>

      <section className="card filter-card">
        <form onSubmit={handleSubmit} noValidate>
          <div className="filter-grid">
            <div className="form-group">
              <label htmlFor="search-q">Keyword</label>
              <input
                id="search-q"
                type="search"
                value={formState.q}
                onChange={(e) => handleFieldChange('q', e.target.value)}
                placeholder="Item name or description…"
              />
            </div>

            <div className="form-group">
              <label htmlFor="search-type">Report Type</label>
              <select
                id="search-type"
                value={formState.type}
                onChange={(e) => handleFieldChange('type', e.target.value)}
              >
                {REPORT_TYPES.map((t) => (
                  <option key={t} value={t}>
                    {t === 'ALL' ? 'All Reports' : t === 'LOST' ? 'Lost Only' : 'Found Only'}
                  </option>
                ))}
              </select>
            </div>

            <div className="form-group">
              <label htmlFor="search-category">Category</label>
              <select
                id="search-category"
                value={formState.category}
                onChange={(e) => handleFieldChange('category', e.target.value)}
              >
                <option value="">All Categories</option>
                {CATEGORIES.map((cat) => (
                  <option key={cat} value={cat}>
                    {cat.replace('_', ' ')}
                  </option>
                ))}
              </select>
            </div>

            <div className="form-group">
              <label htmlFor="search-location">Location</label>
              <input
                id="search-location"
                type="text"
                value={formState.location}
                onChange={(e) => handleFieldChange('location', e.target.value)}
                placeholder="e.g. Library, Lab, Cafeteria"
              />
            </div>

            <div className="form-group">
              <label htmlFor="search-status">Status</label>
              <select
                id="search-status"
                value={formState.status}
                onChange={(e) => handleFieldChange('status', e.target.value)}
              >
                <option value="">All Statuses</option>
                {statusOptions.map((s) => (
                  <option key={s} value={s}>
                    {s}
                  </option>
                ))}
              </select>
            </div>

            <div className="form-group">
              <label htmlFor="search-from-date">From Date</label>
              <input
                id="search-from-date"
                type="date"
                value={formState.fromDate}
                onChange={(e) => handleFieldChange('fromDate', e.target.value)}
              />
            </div>

            <div className="form-group">
              <label htmlFor="search-to-date">To Date</label>
              <input
                id="search-to-date"
                type="date"
                value={formState.toDate}
                onChange={(e) => handleFieldChange('toDate', e.target.value)}
              />
            </div>

            <div className="form-group">
              <label htmlFor="search-size">Results per page</label>
              <select
                id="search-size"
                value={formState.size}
                onChange={(e) => handleFieldChange('size', Number(e.target.value))}
              >
                {SEARCH_PAGE_SIZES.map((sz) => (
                  <option key={sz} value={sz}>
                    {sz} per page
                  </option>
                ))}
              </select>
            </div>
          </div>

          {validationError && (
            <div className="alert alert-error" role="alert">
              {validationError}
            </div>
          )}

          <div className="form-actions">
            <button type="submit" className="btn btn-primary" disabled={loading}>
              {loading ? 'Searching…' : 'Search Reports'}
            </button>
            <button type="button" className="btn btn-outline" onClick={handleClear}>
              Clear Filters
            </button>
          </div>
        </form>
      </section>

      {loading && (
        <div className="card status-card" role="status" aria-live="polite">
          <div className="spinner" />
          <p className="muted" style={{ marginBottom: 0 }}>Searching campus reports…</p>
        </div>
      )}

      {!loading && error && (
        <div className="card status-card" role="alert">
          <div className="alert alert-error">{error}</div>
          <button type="button" className="btn btn-primary" onClick={handleRetry}>
            Retry Search
          </button>
        </div>
      )}

      {!loading && !error && !validationError && result.items.length === 0 && (
        <div className="card status-card">
          <h2>No Matching Reports Found</h2>
          <p className="muted">Try broadening your keyword, date range, or filter selections.</p>
          <button type="button" className="btn btn-outline" onClick={handleClear}>
            Reset All Filters
          </button>
        </div>
      )}

      {!loading && !error && !validationError && result.items.length > 0 && (
        <>
          <div className="results-summary-bar">
            <p className="results-count" role="status">
              Showing <strong>{startItem}–{endItem}</strong> of <strong>{result.totalElements}</strong> report{result.totalElements === 1 ? '' : 's'}
            </p>
            <p className="results-page-label">
              Page {result.page + 1} of {Math.max(1, result.totalPages)}
            </p>
          </div>

          <div className="report-grid">
            {result.items.map((item) => {
              const { report, type } = toReportCardProps(item);
              return (
                <ReportCard
                  key={`${item.reportType}-${item.reportId}`}
                  report={report}
                  type={type}
                  showTypeBadge
                />
              );
            })}
          </div>

          {result.totalPages > 1 && (
            <nav className="pagination-bar" aria-label="Search results pagination">
              <button
                type="button"
                className="btn btn-outline btn-sm"
                disabled={result.page <= 0}
                onClick={() => handlePageChange(result.page - 1)}
              >
                ← Previous
              </button>
              <span className="pagination-info">
                Page {result.page + 1} of {result.totalPages}
              </span>
              <button
                type="button"
                className="btn btn-outline btn-sm"
                disabled={result.page + 1 >= result.totalPages}
                onClick={() => handlePageChange(result.page + 1)}
              >
                Next →
              </button>
            </nav>
          )}
        </>
      )}
    </main>
  );
}
