import { useEffect, useRef } from "react";
import { movimentoRidotto } from "../effetti.js";
import { disegnaRiflesso, tintaDa } from "./riflesso.js";
import "./RiflessoCard.css";

const GRADI = 9; // inclinazione massima
const RAGGIO = 24; // come border-radius nel CSS

/**
 * Card di metallo che si inclina verso il mouse (o il dito) e riflette la luce nel suo colore.
 * Il movimento è una "molla" calcolata qui; React non ridisegna nulla mentre la card si muove.
 * Si disegna solo quando serve: a riposo non consuma niente.
 */
export default function RiflessoCard({ children, colore = "var(--arancio)", className = "" }) {
  const radice = useRef(null);
  const corpo = useRef(null);
  const tela = useRef(null);

  useEffect(() => {
    const esterno = radice.current;
    const box = corpo.current;
    const canvas = tela.current;
    const tinta = tintaDa(getComputedStyle(esterno).getPropertyValue("--colore"));
    const fermo = movimentoRidotto();
    const x = { p: 0, v: 0, meta: 0 }; // posizione, velocità, dove vuole arrivare (da -1 a 1)
    const y = { p: 0, v: 0, meta: 0 };
    const luce = { p: 0, meta: 0 };
    const punto = { x: 0, y: 0 };
    let richiesta = 0;
    let ultimo = 0;
    let lentoFino = 0;

    function disegna() {
      const largo = box.offsetWidth;
      const alto = box.offsetHeight;
      if (!largo || !alto) return;
      // sui telefoni un pixel per punto basta e costa meno della metà
      const scala = window.matchMedia("(pointer: coarse)").matches ? 1 : Math.min(window.devicePixelRatio || 1, 1.5);
      const w = Math.round(largo * scala);
      const h = Math.round(alto * scala);
      if (canvas.width !== w || canvas.height !== h) {
        canvas.width = w;
        canvas.height = h;
      }
      const angolo = (GRADI * Math.PI) / 180;
      disegnaRiflesso(canvas, {
        largo, alto, raggio: RAGGIO, tinta,
        rotazioneX: y.p * angolo, rotazioneY: -x.p * angolo,
        bagliore: 0.5 * luce.p, puntoX: punto.x, puntoY: punto.y
      });
    }

    function passo(ora) {
      richiesta = 0;
      const dt = Math.min(0.05, Math.max(0, (ora - ultimo) / 1000));
      ultimo = ora;
      const lento = ora < lentoFino;
      for (const asse of [x, y]) {
        // molla smorzata, in due mezzi passi per stabilità
        for (let i = 0; i < 2; i++) {
          asse.v += ((lento ? 24 : 120) * (asse.meta - asse.p) - (lento ? 9 : 16) * asse.v) * (dt / 2);
          asse.p += asse.v * (dt / 2);
        }
      }
      luce.p += (luce.meta - luce.p) * (1 - Math.exp(-dt / (lento ? 0.9 : 0.3)));

      const siMuove = [x, y].some((a) => Math.abs(a.meta - a.p) > 0.001 || Math.abs(a.v) > 0.001)
        || Math.abs(luce.meta - luce.p) > 0.005;
      if (!siMuove) {
        x.p = x.meta; y.p = y.meta; x.v = 0; y.v = 0; luce.p = luce.meta;
      }
      esterno.style.setProperty("--rc-rx", (y.p * GRADI).toFixed(2) + "deg");
      esterno.style.setProperty("--rc-ry", (-x.p * GRADI).toFixed(2) + "deg");
      disegna();
      if (siMuove) richiesta = requestAnimationFrame(passo);
    }

    function sveglia() {
      if (richiesta) return;
      ultimo = performance.now();
      richiesta = requestAnimationFrame(passo);
    }

    function punta(evento) {
      const r = esterno.getBoundingClientRect();
      const nx = Math.max(-1, Math.min(1, ((evento.clientX - r.left) / r.width) * 2 - 1));
      const ny = Math.max(-1, Math.min(1, ((evento.clientY - r.top) / r.height) * 2 - 1));
      punto.x = nx * box.offsetWidth * 0.5;
      punto.y = ny * box.offsetHeight * 0.5;
      x.meta = nx; y.meta = ny; luce.meta = 1; lentoFino = 0;
      sveglia();
    }

    function lascia() {
      x.meta = 0; y.meta = 0; luce.meta = 0;
      sveglia();
    }

    const misura = new ResizeObserver(disegna);
    misura.observe(box);

    let entrata;
    if (!fermo) {
      esterno.addEventListener("pointermove", punta);
      esterno.addEventListener("pointerdown", punta);
      esterno.addEventListener("pointerleave", lascia);
      esterno.addEventListener("pointercancel", lascia);
      // la prima volta che si vede, la card arriva inclinata e si raddrizza piano
      entrata = new IntersectionObserver(([voce]) => {
        if (!voce.isIntersecting) return;
        entrata.disconnect();
        x.p = 0.6; y.p = -0.5; luce.p = 1;
        punto.x = 0.3 * box.offsetWidth;
        punto.y = -0.25 * box.offsetHeight;
        lentoFino = performance.now() + 1400;
        sveglia();
      }, { threshold: 0.2 });
      entrata.observe(esterno);
    }

    return () => {
      cancelAnimationFrame(richiesta);
      misura.disconnect();
      entrata?.disconnect();
      esterno.removeEventListener("pointermove", punta);
      esterno.removeEventListener("pointerdown", punta);
      esterno.removeEventListener("pointerleave", lascia);
      esterno.removeEventListener("pointercancel", lascia);
    };
  }, [colore]);

  return (
    <article ref={radice} className={"riflesso " + className} style={{ "--colore": colore }}>
      <div ref={corpo} className="riflesso-corpo">
        <canvas ref={tela} className="riflesso-tela" aria-hidden="true" />
        <div className="riflesso-contenuto">{children}</div>
        <span className="riflesso-bordo" aria-hidden="true" />
      </div>
    </article>
  );
}
