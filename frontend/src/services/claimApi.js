import api from './api';

export const CLAIM_STATUSES = ['PENDING', 'APPROVED', 'REJECTED'];

export function submitClaim(payload) {
  return api.post('/claims', payload).then((r) => r.data);
}

export function listAllClaims(status = '') {
  const params = {};
  if (status && status !== 'ALL') {
    params.status = status;
  }
  return api.get('/claims', { params }).then((r) => r.data);
}

export function listMyClaims() {
  return api.get('/claims/mine').then((r) => r.data);
}

export function getClaimById(claimId) {
  return api.get(`/claims/${claimId}`).then((r) => r.data);
}

export function listClaimsForFoundReport(foundId) {
  return api.get(`/claims/found/${foundId}`).then((r) => r.data);
}

export function reviewClaim(claimId, payload) {
  return api.patch(`/claims/${claimId}/review`, payload).then((r) => r.data);
}

export function withdrawClaim(claimId) {
  return api.delete(`/claims/${claimId}`).then((r) => r.data);
}
