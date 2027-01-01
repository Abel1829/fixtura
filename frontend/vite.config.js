import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// The website runs on 5173 and the backend on 8081.
// The proxy forwards every /api request to the backend,
// so the browser sees one address and we need no CORS settings.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      "/api": "http://localhost:8081",
    },
  },
});
