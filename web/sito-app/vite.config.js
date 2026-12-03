import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// Il sito compilato va in web/sito-react/, che nginx serve così com'è (http://localhost:8081/sito-react/).
// base "./": i percorsi sono relativi, quindi la cartella si può rinominare senza ricompilare.
// Nomi fissi dei file: nginx non tiene la cache, e in Git si vede cosa cambia.
export default defineConfig({
  base: "./",
  plugins: [react()],
  build: {
    outDir: "../sito-react",
    emptyOutDir: true,
    rollupOptions: {
      output: {
        entryFileNames: "assets/sito.js",
        chunkFileNames: "assets/[name].js",
        assetFileNames: "assets/sito.[ext]"
      }
    }
  }
});
