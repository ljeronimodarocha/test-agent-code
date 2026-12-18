import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// Ferramenta de DESENVOLVIMENTO (D-021 / ADR-014): o proxy /api -> gateway
// local (port-forward 8088) remove o prefixo /api. Em produção o papel é do
// nginx (task 05: ui/Dockerfile + nginx.conf, proxy /api/* -> http://gateway:8088).
export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      "/api": {
        target: "http://localhost:8088",
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api/, ""),
      },
    },
  },
});