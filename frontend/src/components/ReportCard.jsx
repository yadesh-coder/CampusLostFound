import { Link } from 'react-router-dom';
import { resolveImageUrl } from '../services/reportApi';

export default function ReportCard({ report, type, showTypeBadge = false }) {
  const isFound = type === 'found';
  const id = isFound ? report.foundId : report.lostId;
  const location = isFound ? report.foundLocation : report.lostLocation;
  const date = isFound ? report.foundDate : report.lostDate;
  const detailPath = isFound ? `/found-items/${id}` : `/lost-items/${id}`;
  const imgSrc = resolveImageUrl(report.imageUrl);

  return (
    <article className="report-card">
      <div className="report-thumb">
        {imgSrc ? (
          <img src={imgSrc} alt={report.itemName} loading="lazy" />
        ) : (
          <span className="thumb-fallback">{report.category.replace('_', ' ')}</span>
        )}
      </div>

      <div className="report-body">
        <div className="report-meta-top">
          {showTypeBadge && (
            <span className={`type-badge type-${isFound ? 'found' : 'lost'}`}>
              {isFound ? 'FOUND' : 'LOST'}
            </span>
          )}
          <span className={`status-pill status-${report.reportStatus.toLowerCase()}`}>
            {report.reportStatus}
          </span>
          <span className="category-tag">{report.category.replace('_', ' ')}</span>
        </div>

        <h3 className="report-title">{report.itemName}</h3>
        <p className="report-desc">{report.description}</p>

        <dl className="report-facts">
          <div>
            <dt>Location</dt>
            <dd>{location}</dd>
          </div>
          <div>
            <dt>{isFound ? 'Date Found' : 'Date Lost'}</dt>
            <dd>{date}</dd>
          </div>
          <div>
            <dt>Reported By</dt>
            <dd>{report.reporterName}</dd>
          </div>
        </dl>

        <Link to={detailPath} className="btn btn-outline btn-sm btn-full">
          View Details
        </Link>
      </div>
    </article>
  );
}
