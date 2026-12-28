import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import ReportCard from '../components/ReportCard';
import { createReportApi } from '../services/reportApi';

const lostApi = createReportApi('lost');
const foundApi = createReportApi('found');

export default function MyReportsPage() {
  const [tab, setTab] = useState('lost');
  const [lost, setLost] = useState([]);
  const [found, setFound] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    Promise.all([lostApi.mine(), foundApi.mine()])
      .then(([l, f]) => {
        setLost(l);
        setFound(f);
      })
      .catch((err) => setError(err.response?.data?.message || 'Unable to load your reports.'))
      .finally(() => setLoading(false));
  }, []);

  const currentList = tab === 'lost' ? lost : found;

  return (
    <main className="page-container">
      <div className="section-header" style={{ marginBottom: 18 }}>
        <div>
          <span className="badge">Personal History</span>
          <h1>My Reports</h1>
          <p className="muted" style={{ marginBottom: 0 }}>
            View, edit, or manage the lost and found reports you submitted.
          </p>
        </div>
        <div className="hero-actions" style={{ marginBottom: 0 }}>
          <Link to="/report-lost" className="btn btn-primary btn-sm">+ Report Lost</Link>
          <Link to="/report-found" className="btn btn-outline btn-sm">+ Report Found</Link>
        </div>
      </div>

      <div className="tab-bar">
        <button
          type="button"
          className={`tab-btn ${tab === 'lost' ? 'active' : ''}`}
          onClick={() => setTab('lost')}
        >
          Lost Reports ({lost.length})
        </button>
        <button
          type="button"
          className={`tab-btn ${tab === 'found' ? 'active' : ''}`}
          onClick={() => setTab('found')}
        >
          Found Reports ({found.length})
        </button>
      </div>

      {loading && <div className="card status-card"><div className="spinner" /><p className="muted">Loading your reports…</p></div>}
      {error && <div className="alert alert-error">{error}</div>}
      {!loading && !error && currentList.length === 0 && (
        <div className="card status-card">
          <p className="muted">You haven&apos;t submitted any {tab} reports yet.</p>
          <Link to={tab === 'lost' ? '/report-lost' : '/report-found'} className="btn btn-primary">
            Submit {tab === 'lost' ? 'Lost' : 'Found'} Report
          </Link>
        </div>
      )}
      {!loading && !error && currentList.length > 0 && (
        <div className="report-grid">
          {currentList.map((report) => (
            <ReportCard
              key={tab === 'lost' ? report.lostId : report.foundId}
              report={report}
              type={tab}
            />
          ))}
        </div>
      )}
    </main>
  );
}
