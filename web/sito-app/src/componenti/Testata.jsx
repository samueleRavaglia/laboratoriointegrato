import { useEffect, useRef, useState } from "react";
import { PAGINE } from "../App.jsx";
import { DisegnoJoypad } from "./Joypad.jsx";

/**
 * Barra in alto: sempre ferma e della stessa misura; scorrendo prende solo uno sfondo scuro.
 * Sugli schermi stretti le voci stanno in un menu che si apre con il pulsante a tre righe.
 */
export default function Testata({ via }) {
  const [scorsa, setScorsa] = useState(false);
  const [avanzamento, setAvanzamento] = useState(0);
  const [aperto, setAperto] = useState(false);
  const pulsante = useRef(null);

  useEffect(() => {
    const scorri = () => {
      const massimo = document.documentElement.scrollHeight - window.innerHeight;
      setScorsa(window.scrollY > 10);
      setAvanzamento(massimo > 0 ? window.scrollY / massimo : 0);
    };
    scorri();
    window.addEventListener("scroll", scorri, { passive: true });
    return () => window.removeEventListener("scroll", scorri);
  }, [via]);

  // Cambiando pagina il menu si chiude.
  useEffect(() => { setAperto(false); }, [via]);

  // Con il menu aperto, Esc lo chiude e riporta il punto di lettura sul pulsante.
  useEffect(() => {
    if (!aperto) return undefined;
    const tasto = (evento) => {
      if (evento.key === "Escape") {
        setAperto(false);
        pulsante.current.focus();
      }
    };
    window.addEventListener("keydown", tasto);
    return () => window.removeEventListener("keydown", tasto);
  }, [aperto]);

  const chiudi = () => setAperto(false);

  return (
    <header className={"testata" + (scorsa ? " scorsa" : "") + (aperto ? " menu-aperto" : "")}>
      <div className="contenitore">
        <a className="marchio" href="#/" onClick={chiudi}>
          <DisegnoJoypad />
          <span>ARCADE <b>Milano</b></span>
        </a>
        <div className="testata-destra">
          <nav id="menu-sito" className="menu" aria-label="Sezioni del sito">
            {PAGINE.map((p) => (
              <a key={p.via} href={"#" + p.via} aria-current={p.via === via ? "page" : undefined} onClick={chiudi}>{p.nome}</a>
            ))}
            {/* sul telefono il pulsante d'acquisto sta in fondo al menu */}
            <a className="bottone menu-acquista" href="#/biglietti" onClick={chiudi}>Acquista biglietti</a>
          </nav>
          <a className="bottone testata-acquista" href="#/biglietti">Acquista biglietti</a>
          <button
            ref={pulsante}
            type="button"
            className="hamburger"
            aria-expanded={aperto}
            aria-controls="menu-sito"
            aria-label={aperto ? "Chiudi il menu" : "Apri il menu"}
            onClick={() => setAperto(!aperto)}
          >
            <span /><span /><span />
          </button>
        </div>
      </div>
      <div className="avanzamento" style={{ transform: `scaleX(${avanzamento})` }} aria-hidden="true" />
    </header>
  );
}
