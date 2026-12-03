import { useEffect, useRef } from "react";
import { movimentoRidotto } from "../effetti.js";

const COLORI = ["#fe7a45", "#4fd0e6", "#9b87f5", "#f2f0ea", "#ffd166"];

/** Coriandoli per qualche secondo sopra la pagina; non intercettano i clic. */
export default function Coriandoli() {
  const ref = useRef(null);

  useEffect(() => {
    if (movimentoRidotto()) return undefined;
    const tela = ref.current;
    const contesto = tela.getContext("2d");
    tela.width = window.innerWidth;
    tela.height = window.innerHeight;
    const pezzi = Array.from({ length: 180 }, () => ({
      x: tela.width / 2 + (Math.random() - 0.5) * 200,
      y: tela.height * 0.35,
      vx: (Math.random() - 0.5) * 16,
      vy: -Math.random() * 16 - 3,
      lato: 5 + Math.random() * 8,
      giro: Math.random() * Math.PI,
      colore: COLORI[Math.floor(Math.random() * COLORI.length)]
    }));
    const inizio = performance.now();
    let richiesta;
    const disegna = (ora) => {
      contesto.clearRect(0, 0, tela.width, tela.height);
      for (const p of pezzi) {
        p.vy += 0.34;      // gravità
        p.vx *= 0.99;      // aria
        p.x += p.vx;
        p.y += p.vy;
        p.giro += 0.15;
        contesto.save();
        contesto.translate(p.x, p.y);
        contesto.rotate(p.giro);
        contesto.fillStyle = p.colore;
        contesto.fillRect(-p.lato / 2, -p.lato / 4, p.lato, p.lato / 2);
        contesto.restore();
      }
      if (ora - inizio < 3500) richiesta = requestAnimationFrame(disegna);
      else contesto.clearRect(0, 0, tela.width, tela.height);
    };
    richiesta = requestAnimationFrame(disegna);
    return () => cancelAnimationFrame(richiesta);
  }, []);

  return <canvas ref={ref} className="coriandoli" aria-hidden="true" />;
}
