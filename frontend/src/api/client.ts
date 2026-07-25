// Instancia central de axios. Único punto de la app que habla con la API — los
// componentes consumen hooks de TanStack Query (api/queries/<recurso>.ts), nunca
// axios directo (00 §11 separación de concerns).
import axios from 'axios';
import type { AxiosError, InternalAxiosRequestConfig } from 'axios';
import i18n from 'i18next';
import { getAccess } from '../auth/tokenStore';
import { refreshTokens } from '../auth/refresh';

// Flag propia para evitar loops de refresh: cada request se reintenta a lo sumo una vez.
type RetriableRequestConfig = InternalAxiosRequestConfig & { _retried?: boolean };

export const client = axios.create({ baseURL: '/api' });

client.interceptors.request.use((config) => {
  const accessToken = getAccess();
  if (accessToken) {
    config.headers.Authorization = `Bearer ${accessToken}`;
  }
  // El backend localiza los mensajes de error por este header (00 §11 R41).
  config.headers['Accept-Language'] = i18n.language ?? 'es';
  return config;
});

client.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const config = error.config as RetriableRequestConfig | undefined;
    const status = error.response?.status;

    // Refresh-by-retry (N0-5): solo en 401 y solo una vez por request.
    // 403 nunca refresca — se propaga tal cual.
    if (status === 401 && config && !config._retried) {
      config._retried = true;
      await refreshTokens();

      const accessToken = getAccess();
      if (accessToken) {
        config.headers.Authorization = `Bearer ${accessToken}`;
      }

      return client(config);
    }

    return Promise.reject(error);
  },
);
