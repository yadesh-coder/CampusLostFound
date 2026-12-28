import { useNavigate } from 'react-router-dom';
import ItemReportForm from '../components/ItemReportForm';
import { createReportApi } from '../services/reportApi';

const lostApi = createReportApi('lost');

export default function ReportLostPage() {
  const navigate = useNavigate();

  async function handleSubmit(payload, imageFile) {
    const created = await lostApi.create(payload);
    if (imageFile) {
      await lostApi.uploadImage(created.lostId, imageFile);
    }
    navigate(`/lost-items/${created.lostId}`);
  }

  return (
    <main className="page-container auth-layout">
      <section className="card auth-card auth-card-wide">
        <span className="badge">New Lost Report</span>
        <h1>Report a Lost Item</h1>
        <p className="muted">Share clear details to help others recognize your missing item.</p>
        <ItemReportForm
          type="lost"
          submitLabel="Submit Lost Report"
          onSubmit={handleSubmit}
          onCancel={() => navigate('/lost-items')}
        />
      </section>
    </main>
  );
}
