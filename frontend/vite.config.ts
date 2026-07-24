import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig(({ mode }) => {
  const environment = loadEnv(mode, '.', 'VITE_');
  const apiBaseUrl = environment.VITE_API_BASE_URL?.trim();

  if (mode === 'production' && !apiBaseUrl) {
    throw new Error('VITE_API_BASE_URL is required for a production build.');
  }

  if (apiBaseUrl && !/^https?:\/\/[^/\s]+\/?$/i.test(apiBaseUrl)) {
    throw new Error('VITE_API_BASE_URL must be an HTTP(S) origin without a path.');
  }

  return {
    plugins: [react()],
    server: {
      port: 5173,
      proxy: {
        '/api': {
          target: 'http://localhost:8080',
          changeOrigin: true,
        },
      },
    },
  };
});
