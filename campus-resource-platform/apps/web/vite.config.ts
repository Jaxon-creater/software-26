import { defineConfig } from "vite";
import vue from "@vitejs/plugin-vue";
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      "/api/m1": { target: "http://127.0.0.1:8081" },
      "/api/m2": { target: "http://127.0.0.1:8082" },
      "/api/m3": { target: "http://127.0.0.1:8083" },
      "/api": { target: "http://127.0.0.1:8080" },
    },
  },
});
