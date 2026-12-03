// Gli effetti riutilizzati dalle pagine. Tutti rispettano "riduci animazioni" del sistema operativo.
import { useEffect, useRef, useState } from "react";

export const movimentoRidotto = () => window.matchMedia("(prefers-reduced-motion: reduce)").matches;

/** Diventa true la prima volta che l'elemento entra nello schermo. */
export function useVisibile(soglia = 0.2) {
  const ref = useRef(null);
  const [visibile, setVisibile] = useState(false);
  useEffect(() => {
    const osservatore = new IntersectionObserver(([voce]) => {
      if (voce.isIntersecting) {
        setVisibile(true);
        osservatore.disconnect();
      }
    }, { threshold: soglia });
    osservatore.observe(ref.current);
    return () => osservatore.disconnect();
  }, [soglia]);
  return [ref, visibile];
}

/** Conta da 0 fino al valore quando parte diventa true. */
export function useContatore(valore, parte, durata = 1600) {
  const [mostrato, setMostrato] = useState(0);
  const precedente = useRef(0);
  useEffect(() => {
    if (!parte) return undefined;
    const da = precedente.current;
    precedente.current = valore;
    if (movimentoRidotto()) {
      setMostrato(valore);
      return undefined;
    }
    let richiesta;
    const inizio = performance.now();
    const passo = (ora) => {
      const t = Math.min(1, (ora - inizio) / durata);
      const morbido = 1 - Math.pow(1 - t, 3); // parte veloce, arriva piano
      setMostrato(Math.round(da + (valore - da) * morbido));
      if (t < 1) richiesta = requestAnimationFrame(passo);
    };
    richiesta = requestAnimationFrame(passo);
    return () => cancelAnimationFrame(richiesta);
  }, [valore, parte, durata]);
  return mostrato;
}
