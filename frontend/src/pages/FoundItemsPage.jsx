import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import ReportCard from '../components/ReportCard';
import { createReportApi } from '../services/reportApi';

const foundApi = createReportApi('found');

export default function FoundItemsPage() {
  const [reports, setReports] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    foundApi
      .list()
      .then(setReports)
      .catch((err) => setError(err.response?.data?.message || 'Unable to load found item reports.'))
      .finally(() => setLoading(false));
  }, []);

  return (
    <main className="page-container">
      <div className="section-header" style={{ marginBottom: 22 }}>
        <div>
          <span className="badge">Campus Reports</span>
          <h1>Found Items</h1>
          <p className="muted" style={{ marginBottom: 0 }}>
            Browse belongings turned in or found on campus.
          </p>
        </div>
        <Link to="/report-found" className="btn btn-primary">
          + Report Found Item
        </Link>
      </div>

      {loading && <div className="card status-card"><div className="spinner" /><p className="muted">Loading found reports…</p></div>}
      {error && <div className="alert alert-error">{error}</div>}
      {!loading && !error && reports.length === 0 && (
        <div className="card status-card">
          <p className="muted">No found item reports yet.</p>
          <Link to="/report-found" className="btn btn-primary">Report First Found Item</Link>
        </div>
      )}
      {!loading && !error && reports.length > 0 && (
        <div className="report-grid">
          {reports.map((report) => (
            <ReportCard key={report.foundId} report={report} type="found" />
          ))}
        </div>
      )}
    </main>
  );
}
