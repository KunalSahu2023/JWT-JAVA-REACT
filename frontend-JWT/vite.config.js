import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  devtools: {
    // Remove this `apply` property to enable devtools for build as well
    apply: 'serve',
  },
  plugins: [react()],
  server: {
    port: 5173,
    strictPort: true, //fail loudly instead of silently moving to 5174 (backend CORS only allow on 5173)
    // every request to /api/.. is forwarded to Spring Boot
    // The browser only talks to 5173, so the refresh cookie just works.
    proxy: {
      '/api': 'http://localhost:8080',
    }
  }
})
