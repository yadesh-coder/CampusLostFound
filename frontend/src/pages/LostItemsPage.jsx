import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import ReportCard from '../components/ReportCard';
import { createReportApi } from '../services/reportApi';

const lostApi = createReportApi('lost');

export default function LostItemsPage() {
  const [reports, setReports] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    lostApi
      .list()
      .then(setReports)
      .catch((err) => setError(err.response?.data?.message || 'Unable to load lost item reports.'))
      .finally(() => setLoading(false));
  }, []);

  return (
    <main className="page-container">
      <div className="section-header" style={{ marginBottom: 22 }}>
        <div>
          <span className="badge">Campus Reports</span>
          <h1>Lost Items</h1>
          <p className="muted" style={{ marginBottom: 0 }}>
            Browse items reported lost across campus.
          </p>
        </div>
        <Link to="/report-lost" className="btn btn-primary">
          + Report Lost Item
        </Link>
      </div>

      {loading && <div className="card status-card"><div className="spinner" /><p className="muted">Loading lost reports…</p></div>}
      {error && <div className="alert alert-error">{error}</div>}
      {!loading && !error && reports.length === 0 && (
        <div className="card status-card">
          <p className="muted">No lost item reports yet.</p>
          <Link to="/report-lost" className="btn btn-primary">Report First Lost Item</Link>
        </div>
      )}
      {!loading && !error && reports.length > 0 && (
        <div className="report-grid">
          {reports.map((report) => (
            <ReportCard key={report.lostId} report={report} type="lost" />
          ))}
        </div>
      )}
    </main>
  );
}
