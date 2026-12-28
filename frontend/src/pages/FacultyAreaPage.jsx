import { useEffect, useState } from 'react';
import api from '../services/api';

export default function FacultyAreaPage() {
  const [status, setStatus] = useState({ loading: true, data: null, error: '' });

  useEffect(() => {
    api
      .get('/auth/access/faculty')
      .then((res) => setStatus({ loading: false, data: res.data, error: '' }))
      .catch((err) =>
        setStatus({
          loading: false,
          data: null,
          error: err.response?.data?.message || 'Access denied.',
        })
      );
  }, []);

  return (
    <main className="page-container">
      <section className="card">
        <span className="badge">FACULTY &amp; ADMIN</span>
        <h1>Faculty Portal</h1>
        <p className="muted">Protected route verified against the backend RBAC endpoint.</p>
        {status.loading && <p className="muted">Checking permissions…</p>}
        {status.data && (
          <div className="alert alert-success">
            Backend verified access: <strong>{status.data.access}</strong> ({status.data.area}) for{' '}
            <strong>{status.data.user}</strong>.
          </div>
        )}
        {status.error && <div className="alert alert-error">{status.error}</div>}
      </section>
    </main>
  );
}
