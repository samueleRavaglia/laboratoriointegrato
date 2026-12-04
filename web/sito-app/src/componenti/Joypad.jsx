import { useEffect, useRef, useState } from "react";
import { movimentoRidotto } from "../effetti.js";
import { useTesto } from "../lingua.js";

const COLORI = ["#fe7a45", "#4fd0e6", "#9b87f5", "#f2f0ea", "#ffd166"];
const SAGOMA = "M352 338 L650 297 C735 285 797 330 822 420 L846 515 C860 574 829 605 788 605 C776 605 766 602 756 597 "
  + "L671 557 L403 594 L332 655 C318 668 303 674 288 674 C251 674 227 646 226 605 L224 520 C222 420 268 350 352 338 Z";

/** Il joypad di ARCADE Milano disegnato in SVG (stesso disegno del logo). */
export function DisegnoJoypad() {
  return (
    <svg className="disegno-joypad" viewBox="214 284 648 400" aria-hidden="true">
      <path className="corpo" d={SAGOMA} />
      <path className="scia" d={SAGOMA} pathLength="100" />
      <g className="croce">
        <g transform="rotate(-8 350 492)">
          <rect x="332" y="438" width="36" height="108" rx="6" />
          <rect x="296" y="474" width="108" height="36" rx="6" />
        </g>
      </g>
      <g className="trattini" transform="rotate(-8 522 464)">
        <rect x="472" y="456" width="40" height="16" rx="8" />
        <rect x="532" y="456" width="40" height="16" rx="8" />
      </g>
      <circle className="tasto t1" cx="665" cy="406" r="22" />
      <circle className="tasto t2" cx="722" cy="448" r="22" />
      <circle className="tasto t3" cx="679" cy="505" r="22" />
      <circle className="tasto t4" cx="622" cy="462" r="22" />
    </svg>
  );
}

/**
 * Il joypad vivo della home: galleggia, si inclina in 3D verso il mouse, i tasti si accendono a turno;
 * al clic (o con Invio) vibra e sprizza pixel.
 */
export default function Joypad() {
  const t = useTesto();
  const ref = useRef(null);
  const [scoppi, setScoppi] = useState([]);
  const [premuto, setPremuto] = useState(0);
  const prossimo = useRef(0);
  const timer = useRef([]);

  useEffect(() => {
    const segui = (e) => {
      if (!ref.current || e.pointerType === "touch" || movimentoRidotto()) return;
      const r = ref.current.getBoundingClientRect();
      const dx = (e.clientX - (r.left + r.width / 2)) / window.innerWidth;
      const dy = (e.clientY - (r.top + r.height / 2)) / window.innerHeight;
      ref.current.style.setProperty("--ry", Math.max(-28, Math.min(28, dx * 55)) + "deg");
      ref.current.style.setProperty("--rx", Math.max(-22, Math.min(22, -dy * 45)) + "deg");
    };
    window.addEventListener("pointermove", segui);
    const daPulire = timer.current;
    return () => {
      window.removeEventListener("pointermove", segui);
      daPulire.forEach(clearTimeout);
    };
  }, []);

  function premi() {
    setPremuto((n) => n + 1);
    if (movimentoRidotto()) return;
    const id = ++prossimo.current;
    const pixel = Array.from({ length: 34 }, (_, i) => {
      const angolo = (i / 34) * Math.PI * 2 + Math.random() * 0.3;
      const raggio = 120 + Math.random() * 150;
      return {
        x: Math.cos(angolo) * raggio, y: Math.sin(angolo) * raggio,
        lato: 6 + Math.round(Math.random() * 8), colore: COLORI[i % COLORI.length]
      };
    });
    setScoppi((lista) => [...lista, { id, pixel }]);
    timer.current.push(setTimeout(() => setScoppi((lista) => lista.filter((s) => s.id !== id)), 900));
  }

  return (
    <div className="joypad-zona" ref={ref}>
      <button type="button" className="joypad" onClick={premi} aria-label={t("Joypad di ARCADE Milano: premi per un effetto", "ARCADE Milano joypad: press for an effect")}>
        {/* key: cambiandola l'animazione della vibrazione riparte a ogni clic */}
        <span key={premuto} className={premuto ? "joypad-corpo vibra" : "joypad-corpo"}>
          <DisegnoJoypad />
        </span>
      </button>
      {scoppi.map((scoppio) => (
        <div key={scoppio.id} className="scoppio" aria-hidden="true">
          {scoppio.pixel.map((p, i) => (
            <i key={i} style={{ "--x": p.x + "px", "--y": p.y + "px", width: p.lato, height: p.lato, background: p.colore }} />
          ))}
        </div>
      ))}
      <p className="invito" aria-hidden="true">{t("Premi il joypad", "Press the joypad")}</p>
    </div>
  );
}
