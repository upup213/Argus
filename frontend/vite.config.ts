import { defineConfig } from "vite";
import vue from "@vitejs/plugin-vue";
export default defineConfig({
  plugins: [vue()],
  build: { assetsDir: "vendor/workspace" },
  server: {
    proxy: {
      "/api": "http://127.0.0.1:9900",
      "/actuator": "http://127.0.0.1:9900",
    },
  },
});
