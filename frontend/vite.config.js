import react from '@vitejs/plugin-react';
import { loadEnv } from 'vite';
import { defineConfig } from 'vitest/config';

export default defineConfig(({ mode }) => ({
  plugins: [react()],
  server: {
    port: 5173,
    // The browser only talks to Vite, which passes /api on to Spring Boot. Keeping the original Host header
    // makes the request same-origin for Spring, so no CORS setup is needed on any port.
    proxy: {
      '/api': {
        target: loadEnv(mode, process.cwd(), '').VITE_PROXY_TARGET || 'http://localhost:8080',
        changeOrigin: false,
      },
    },
  },
  test: {
    environment: 'jsdom',
    setupFiles: './src/test/setup.js',
    testTimeout: 20000,
    coverage: {
      reporter: ['text', 'lcov'],
      include: ['src/**/*.{js,jsx}'],
      exclude: ['src/main.jsx', 'src/test/**', 'src/**/*.test.{js,jsx}'],
    },
  },
}));
