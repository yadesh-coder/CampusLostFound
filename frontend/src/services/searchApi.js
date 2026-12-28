import api from './api';
import { FOUND_REPORT_STATUSES, LOST_REPORT_STATUSES } from './reportApi';

export const REPORT_TYPES = ['ALL', 'LOST', 'FOUND'];
export const MATCH_STATUSES = ['SUGGESTED', 'CONFIRMED', 'DISMISSED'];
export const ALL_REPORT_STATUSES = ['ACTIVE', 'MATCHED', 'CLAIMED', 'RESOLVED', 'CLOSED'];
export const SEARCH_PAGE_SIZES = [6, 12, 24];

export function getStatusOptionsForType(type) {
  if (type === 'LOST') return LOST_REPORT_STATUSES;
  if (type === 'FOUND') return FOUND_REPORT_STATUSES;
  return ALL_REPORT_STATUSES;
}

export function extractApiError(err, fallback = 'Something went wrong. Please try again.') {
  const status = err.response?.status;
  const serverMessage = err.response?.data?.message;

  if (status === 401) {
    return serverMessage || 'Your session has expired. Please sign in again.';
  }
  if (status === 403) {
    return serverMessage || 'You do not have permission to perform this action.';
  }
  if (status === 404) {
    return serverMessage || 'The requested resource was not found.';
  }
  if (status >= 500) {
    return serverMessage || 'Server error while processing your request. Please retry shortly.';
  }
  if (!err.response) {
    return 'Unable to reach the server. Please check your connection and retry.';
  }
  return serverMessage || fallback;
}

export function parseMatchReasons(rawReason) {
  if (!rawReason || typeof rawReason !== 'string') return [];
  return rawReason
    .split(/[;|]/)
    .map((part) => part.trim())
    .filter(Boolean);
}

export function formatScanSummary(summary, label = 'Match scan') {
  if (!summary) return `${label} completed.`;
  const base = `${label} completed: ${summary.evaluatedPairs} pair(s) evaluated, ${summary.createdCount} created, ${summary.updatedCount} updated, ${summary.skippedCount} skipped.`;
  if (summary.truncated) {
    return `${base} Warning: scan reached the pair limit and was truncated — narrow eligible reports to inspect the rest.`;
  }
  return base;
}

function buildCleanParams(params) {
  const cleaned = {};
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && String(value).trim() !== '') {
      cleaned[key] = typeof value === 'string' ? value.trim() : value;
    }
  });
  return cleaned;
}

export function searchReports(params = {}) {
  return api
    .get('/search', { params: buildCleanParams(params) })
    .then((r) => r.data);
}

export function listMatches(params = {}) {
  return api
    .get('/matches', { params: buildCleanParams(params) })
    .then((r) => r.data);
}

export function getMatchesForLost(lostId) {
  return api.get(`/matches/lost/${lostId}`).then((r) => r.data);
}

export function getMatchesForFound(foundId) {
  return api.get(`/matches/found/${foundId}`).then((r) => r.data);
}

export function refreshLostMatches(lostId) {
  return api.post(`/matches/lost/${lostId}/refresh`).then((r) => r.data);
}

export function refreshFoundMatches(foundId) {
  return api.post(`/matches/found/${foundId}/refresh`).then((r) => r.data);
}

export function runFullMatchScan() {
  return api.post('/matches/scan').then((r) => r.data);
}

export function updateMatchStatus(matchId, matchStatus) {
  return api
    .patch(`/matches/${matchId}/status`, { matchStatus })
    .then((r) => r.data);
}
