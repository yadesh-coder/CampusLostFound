import { useNavigate } from 'react-router-dom';
import ItemReportForm from '../components/ItemReportForm';
import { createReportApi } from '../services/reportApi';

const foundApi = createReportApi('found');

export default function ReportFoundPage() {
  const navigate = useNavigate();

  async function handleSubmit(payload, imageFile) {
    const created = await foundApi.create(payload);
    if (imageFile) {
      await foundApi.uploadImage(created.foundId, imageFile);
    }
    navigate(`/found-items/${created.foundId}`);
  }

  return (
    <main className="page-container auth-layout">
      <section className="card auth-card auth-card-wide">
        <span className="badge">New Found Report</span>
        <h1>Report a Found Item</h1>
        <p className="muted">Help return a found belonging to its rightful owner.</p>
        <ItemReportForm
          type="found"
          submitLabel="Submit Found Report"
          onSubmit={handleSubmit}
          onCancel={() => navigate('/found-items')}
        />
      </section>
    </main>
  );
}
