import { defineConfig } from 'vite';
import vue from '@vitejs/plugin-vue';
import { resolve } from 'path';

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': resolve(__dirname, 'src'),
    },
  },
  server: {
    host: '0.0.0.0',
    port: 9530,
    proxy: {
      '/api/v1/kkumz': {
        target: process.env.VITE_API_TARGET || 'http://localhost:9580',
        changeOrigin: true,
      },
      '/api/v1/shop': {
        target: process.env.VITE_SHOP_API_TARGET || 'http://localhost:8201',
        changeOrigin: true,
      },
    },
  },
  build: {
    outDir: 'dist',
    sourcemap: false,
    chunkSizeWarningLimit: 1500,
  },
});
