const DEFAULT_API_URL = 'https://inventory-request-management-system-tmqo.onrender.com';

function resolveApiBaseUrl() {
  const raw = (import.meta.env.VITE_API_BASE_URL || DEFAULT_API_URL).trim();
  const trimmed = raw.replace(/\/+$/, '');
  if (!trimmed) {
    return `${DEFAULT_API_URL}/api`;
  }
  if (trimmed === '/api') {
    return '/api';
  }
  const withoutApi = trimmed.endsWith('/api') ? trimmed.slice(0, -4) : trimmed;
  if (withoutApi.startsWith('/')) {
    return `${withoutApi}/api`;
  }
  const withProtocol =
    withoutApi.startsWith('http://') || withoutApi.startsWith('https://')
      ? withoutApi
      : `https://${withoutApi}`;
  return `${withProtocol}/api`;
}

export const API_BASE_URL = resolveApiBaseUrl();

export class ApiError extends Error {
  constructor(message, status, fieldErrors = null) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

let activeRequests = 0;
let slowTimerId = null;
let isBackendWaking = false;
const wakeListeners = new Set();

function notifyWakeListeners(nextState) {
  if (isBackendWaking === nextState) {
    return;
  }
  isBackendWaking = nextState;
  wakeListeners.forEach((listener) => listener(nextState));
}

function beginRequestTracking() {
  activeRequests += 1;
  if (activeRequests === 1 && slowTimerId === null) {
    slowTimerId = window.setTimeout(() => {
      slowTimerId = null;
      if (activeRequests > 0) {
        notifyWakeListeners(true);
      }
    }, 2500);
  }
}

function endRequestTracking() {
  activeRequests = Math.max(0, activeRequests - 1);
  if (activeRequests === 0) {
    if (slowTimerId !== null) {
      window.clearTimeout(slowTimerId);
      slowTimerId = null;
    }
    notifyWakeListeners(false);
  }
}

export function subscribeSlowBackend(listener) {
  wakeListeners.add(listener);
  listener(isBackendWaking);
  return () => {
    wakeListeners.delete(listener);
  };
}

function formatErrorMessage(status, data) {
  if (data?.fieldErrors && typeof data.fieldErrors === 'object') {
    const entries = Object.values(data.fieldErrors).filter(Boolean);
    if (entries.length > 0) {
      return entries.join(' · ');
    }
  }
  if (data?.message) {
    return data.message;
  }
  if (status === 401) {
    return 'Session expired or unauthorized. Please sign in again.';
  }
  if (status === 403) {
    return 'You do not have permission to perform this action.';
  }
  return `Request failed with status ${status}`;
}

export async function apiRequest(path, { method = 'GET', body, token } = {}) {
  const headers = {
    Accept: 'application/json',
  };

  if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }

  const normalizedPath = path.startsWith('/') ? path : `/${path}`;
  beginRequestTracking();

  try {
    const response = await fetch(`${API_BASE_URL}${normalizedPath}`, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });

    if (response.status === 204) {
      return null;
    }

    let data = null;
    const contentType = response.headers.get('content-type') || '';
    if (contentType.includes('application/json')) {
      data = await response.json();
    } else {
      const text = await response.text();
      data = text ? { message: text } : null;
    }

    if (!response.ok) {
      if (response.status === 401 && token) {
        window.dispatchEvent(new CustomEvent('irms:unauthorized'));
      }
      throw new ApiError(
        formatErrorMessage(response.status, data),
        response.status,
        data?.fieldErrors || null
      );
    }

    return data;
  } catch (err) {
    if (err instanceof ApiError) {
      throw err;
    }
    throw new ApiError(
      'Unable to reach the backend server. If Render is waking up, please retry in a few seconds.',
      0
    );
  } finally {
    endRequestTracking();
  }
}
