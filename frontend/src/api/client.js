import axios from 'axios';

const envBaseUrl = import.meta.env.VITE_API_BASE_URL?.trim().replace(/\/+$/, '');
const baseURL = envBaseUrl || (import.meta.env.DEV ? 'http://localhost:8080/api' : '/api');

if (!envBaseUrl && import.meta.env.PROD) {
  console.error('VITE_API_BASE_URL is not configured for production.');
}

const PUBLIC_AUTH_PATHS = ['/auth/login', '/auth/register'];

function isPublicAuthRequest(url = '') {
  const normalizedUrl = url.split('?')[0];
  return PUBLIC_AUTH_PATHS.some(
    (path) => normalizedUrl === path || normalizedUrl.endsWith(path)
  );
}

function getValidStoredToken() {
  const token = localStorage.getItem('expacker_token');
  if (!token || token === 'null' || token === 'undefined') {
    return null;
  }
  return token;
}

const client = axios.create({
  baseURL,
  timeout: 45000,
  headers: {
    'Content-Type': 'application/json',
  },
});

// Attach JWT Bearer token to protected API requests
client.interceptors.request.use(
  (config) => {
    if (isPublicAuthRequest(config.url)) {
      return config;
    }

    const token = getValidStoredToken();
    if (token) {
      config.headers = config.headers || {};
      config.headers.Authorization = `Bearer ${token}`;
    }

    return config;
  },
  (error) => Promise.reject(error)
);

// Handle expired or invalid JWT tokens safely without breaking public auth requests or causing loops
client.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status;
    const isPublicRequest = isPublicAuthRequest(error.config?.url);

    if (status === 401 && !isPublicRequest) {
      const hadSession = Boolean(getValidStoredToken() || error.config?.headers?.Authorization);
      localStorage.removeItem('expacker_token');
      localStorage.removeItem('expacker_user');

      if (hadSession) {
        window.dispatchEvent(new Event('expacker:unauthorized'));
      }

      const currentPath = window.location.pathname;
      if (!currentPath.startsWith('/login') && !currentPath.startsWith('/register')) {
        window.location.replace('/login');
      }
    }

    return Promise.reject(error);
  }
);

export function getApiErrorMessage(err, fallback = 'An unexpected error occurred. Please try again.') {
  if (err?.response?.data?.message) {
    return err.response.data.message;
  }
  if (err?.code === 'ECONNABORTED') {
    return 'Request timed out. The server may be waking up—please try again in a few seconds.';
  }
  if (!err?.response) {
    return 'Unable to reach the server. Please check your internet connection and API configuration.';
  }
  if (err.response.status >= 500) {
    return 'Server error occurred. Please try again shortly.';
  }
  return fallback;
}

export default client;
