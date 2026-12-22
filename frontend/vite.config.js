import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// In development, API calls are forwarded to the Spring Boot backend on port 8080.
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/api': 'http://localhost:8080',
      '/actuator': 'http://localhost:8080',
    },
  },
  test: {
    environment: 'node',
  },
})
