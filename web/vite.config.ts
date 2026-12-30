import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import { VitePWA } from "vite-plugin-pwa";

// M0 scaffold: PWA manifest + SW registration stub only.
// base stays "/" — nginx serves web under its own path later (M0 brief).
export default defineConfig({
  plugins: [
    react(),
    VitePWA({
      registerType: "autoUpdate",
      manifest: {
        name: "Cultured",
        short_name: "Cultured",
        description: "Personal ferment & curing tracker",
        theme_color: "#1c1917",
        background_color: "#fafaf9",
        display: "standalone",
        icons: [
          { src: "icon-192.png", sizes: "192x192", type: "image/png" },
          { src: "icon-512.png", sizes: "512x512", type: "image/png" },
        ],
      },
      workbox: {
        globPatterns: ["**/*.{js,css,html,svg,png,woff2}"],
      },
    }),
  ],
});
