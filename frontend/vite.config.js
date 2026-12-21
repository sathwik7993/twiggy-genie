import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// in dev, send api and mcp calls to the spring boot app
export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/api': 'http://localhost:8080',
      '/mcp': 'http://localhost:8080',
    },
  },
})
