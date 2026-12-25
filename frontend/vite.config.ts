import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import { defineConfig } from 'vitest/config';

const backend = 'http://localhost:8080';

export default defineConfig({
  plugins: [react(), tailwindcss()],
  // Same paths as nginx.conf, so the browser always talks to one origin
  server: { proxy: { '/api': backend, '/actuator/health': backend } },
  test: { environment: 'jsdom' },
});
