import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig(({ mode }) => {
  const environment = loadEnv(mode, '.', 'VITE_');
  const apiBaseUrl = environment.VITE_API_BASE_URL?.trim();

  if (mode === 'production' && !apiBaseUrl) {
    throw new Error('VITE_API_BASE_URL is required for a production build.');
  }

  if (apiBaseUrl && !/^https?:\/\/[a-z0-9.-]+(?::\d{1,5})?\/?$/i.test(apiBaseUrl)) {
    throw new Error('VITE_API_BASE_URL must be an HTTP(S) origin without a path.');
  }

  // The production API origin is supplied by Vercel at build time. A static
  // vercel.json header cannot interpolate it, so emit the resource policy in
  // the HTML before any script or stylesheet is loaded.
  const apiOrigin = apiBaseUrl?.replace(/\/$/, '');
  const contentSecurityPolicy = [
    "default-src 'self'",
    "script-src 'self'",
    "style-src 'self' https://fonts.googleapis.com",
    "font-src 'self' https://fonts.gstatic.com",
    "img-src 'self' https: blob:",
    apiOrigin ? `connect-src 'self' ${apiOrigin}` : "connect-src 'self'",
    "object-src 'none'",
    "base-uri 'self'",
    "form-action 'self'",
  ].join('; ');

  return {
    plugins: [
      react(),
      {
        name: 'beautyshelf-production-csp',
        apply: 'build',
        transformIndexHtml: {
          order: 'pre',
          handler: () => [{
            tag: 'meta',
            attrs: { 'http-equiv': 'Content-Security-Policy', content: contentSecurityPolicy },
            injectTo: 'head-prepend',
          }],
        },
      },
    ],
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
