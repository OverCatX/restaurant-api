import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import mkcert from 'vite-plugin-mkcert'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), mkcert()],
  server: {
    https: {}, // IMPORTANT: the backend cookie is Secure, so the frontend must use HTTPS too
    port: 3001,
    strictPort: true, // must match the CORS origin allowed by the backend
    headers: {
      'X-Content-Type-Options': 'nosniff',
      'X-Frame-Options': 'DENY',
      // Google Identity Services needs the origin in the referrer
      'Referrer-Policy': 'strict-origin-when-cross-origin',
    },
  },
})
