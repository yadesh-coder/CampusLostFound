import api from './api';

export const USER_ROLES = ['STUDENT', 'FACULTY', 'ADMIN'];
export const ADMIN_ACTIVITY_LIMITS = [10, 20, 30];
export const ADMIN_USER_PAGE_SIZES = [12, 24, 50];

function cleanParams(params) {
  const cleaned = {};
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && String(value).trim() !== '') {
      cleaned[key] = typeof value === 'string' ? value.trim() : value;
    }
  });
  return cleaned;
}

export function getAdminDashboard(activityLimit = 10) {
  return api
    .get('/admin/dashboard', { params: { activityLimit } })
    .then((r) => r.data);
}

export function listAdminUsers(params = {}) {
  return api
    .get('/admin/users', { params: cleanParams(params) })
    .then((r) => r.data);
}

export function getAdminUserDetail(userId) {
  return api.get(`/admin/users/${userId}`).then((r) => r.data);
}

export function updateAdminUserStatus(userId, active) {
  return api
    .patch(`/admin/users/${userId}/status`, { active })
    .then((r) => r.data);
}
