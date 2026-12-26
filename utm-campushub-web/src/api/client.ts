import axios from 'axios';
import { ApiResponse, TokenResponse } from '../types/api';

const BASE_URL = (
  import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1'
).replace(/\/$/, '');

export const apiClient = axios.create({
  baseURL: BASE_URL,
  timeout: 10000,
  headers: {
    'Content-Type': 'application/json'
  }
});

let refreshPromise: Promise<TokenResponse> | null = null;

function clearAuthAndReload() {
  localStorage.removeItem('campushub_access_token');
  localStorage.removeItem('campushub_refresh_token');
  window.location.reload();
}

// Request interceptor: attach Bearer token & automatic X-Idempotency-Key on mutating requests
apiClient.interceptors.request.use((config) => {
  const token = localStorage.getItem('campushub_access_token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  if (
    config.method &&
    ['post', 'put'].includes(config.method.toLowerCase()) &&
    !config.url?.includes('/auth/') &&
    !config.headers['X-Idempotency-Key']
  ) {
    config.headers['X-Idempotency-Key'] = crypto.randomUUID();
  }
  return config;
});

// Response interceptor: single-flight Refresh Token rotation on HTTP 401
apiClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config;
    if (
      error.response?.status === 401 &&
      originalRequest &&
      !originalRequest._retry &&
      !originalRequest.url?.includes('/auth/')
    ) {
      originalRequest._retry = true;
      const refreshToken = localStorage.getItem('campushub_refresh_token');
      if (refreshToken) {
        try {
          if (!refreshPromise) {
            refreshPromise = axios
              .post<ApiResponse<TokenResponse>>(`${BASE_URL}/auth/refresh`, { refreshToken })
              .then((res) => {
                const tokens = res.data.data;
                localStorage.setItem('campushub_access_token', tokens.accessToken);
                localStorage.setItem('campushub_refresh_token', tokens.refreshToken);
                return tokens;
              })
              .finally(() => {
                refreshPromise = null;
              });
          }
          const tokens = await refreshPromise;
          originalRequest.headers.Authorization = `Bearer ${tokens.accessToken}`;
          return apiClient(originalRequest);
        } catch {
          clearAuthAndReload();
        }
      }
    }
    const serverMessage = error.response?.data?.message || error.message || 'Request failed';
    return Promise.reject(new Error(serverMessage));
  }
);
