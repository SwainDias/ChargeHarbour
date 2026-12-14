import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";

const target = process.env.CHARGEHARBOUR_API_TARGET || "http://127.0.0.1:8080";
const origin = new URL(target).origin;

function forwardOrigin(proxyRequest, request) {
  if (request.headers.origin === "http://" + request.headers.host) {
    proxyRequest.setHeader("Origin", origin);
  }
}

const proxy = {
  "/api": {
    target,
    changeOrigin: true,
    configure: (server) => server.on("proxyReq", forwardOrigin),
  },
  "/ws": {
    target,
    ws: true,
    changeOrigin: true,
    configure: (server) => server.on("proxyReqWs", forwardOrigin),
  },
};

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: { proxy },
  preview: { proxy },
});
