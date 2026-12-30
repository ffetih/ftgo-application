import react from '@vitejs/plugin-react';
import { defineConfig } from 'vitest/config';

export default defineConfig({
  plugins: [react()],
  // the images are built at the same time, so the tests can be slow there
  test: { environment: 'jsdom', testTimeout: 60_000 },
});
