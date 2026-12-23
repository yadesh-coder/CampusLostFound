import api from './api';

const API_ORIGIN = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8081/api').replace(/\/api\/?$/, '');

export function resolveImageUrl(imageUrl) {
  if (!imageUrl) return null;
  if (imageUrl.startsWith('http://') || imageUrl.startsWith('https://')) {
    return imageUrl;
  }
  return `${API_ORIGIN}${imageUrl}`;
}

export const CATEGORIES = [
  'ELECTRONICS',
  'ID_CARD',
  'BAG',
  'KEYS',
  'WALLET',
  'BOOKS',
  'CLOTHING',
  'ACCESSORIES',
  'OTHER',
];

export const ITEM_STATUSES = ['LOST', 'FOUND', 'CLAIMED', 'RETURNED', 'CLOSED'];
export const LOST_REPORT_STATUSES = ['ACTIVE', 'MATCHED', 'RESOLVED', 'CLOSED'];
export const FOUND_REPORT_STATUSES = ['ACTIVE', 'CLAIMED', 'CLOSED'];

export function createReportApi(type) {
  const base = type === 'found' ? '/found-reports' : '/lost-reports';

  return {
    list: () => api.get(base).then((r) => r.data),
    mine: () => api.get(`${base}/mine`).then((r) => r.data),
    get: (id) => api.get(`${base}/${id}`).then((r) => r.data),
    create: (payload) => api.post(base, payload).then((r) => r.data),
    update: (id, payload) => api.put(`${base}/${id}`, payload).then((r) => r.data),
    updateStatus: (id, payload) => api.patch(`${base}/${id}/status`, payload).then((r) => r.data),
    uploadImage: (id, file) => {
      const formData = new FormData();
      formData.append('file', file);
      return api
        .post(`${base}/${id}/image`, formData, {
          headers: { 'Content-Type': 'multipart/form-data' },
        })
        .then((r) => r.data);
    },
    remove: (id) => api.delete(`${base}/${id}`).then((r) => r.data),
  };
}
