import { useEffect, useState } from "react";
import { PAGINE } from "../App.jsx";
import { DisegnoJoypad } from "./Joypad.jsx";

/** Barra in alto: sempre ferma e della stessa misura; scorrendo prende solo uno sfondo scuro. */
export default function Testata({ via }) {
  const [scorsa, setScorsa] = useState(false);
  const [avanzamento, setAvanzamento] = useState(0);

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

  return (
    <header className={scorsa ? "testata scorsa" : "testata"}>
      <div className="contenitore">
        <a className="marchio" href="#/">
          <DisegnoJoypad />
          <span>ARCADE <b>Milano</b></span>
        </a>
        <nav className="menu" aria-label="Sezioni del sito">
          {PAGINE.map((p) => (
            <a key={p.via} href={"#" + p.via} aria-current={p.via === via ? "page" : undefined}>{p.nome}</a>
          ))}
        </nav>
      </div>
      <div className="avanzamento" style={{ transform: `scaleX(${avanzamento})` }} aria-hidden="true" />
    </header>
  );
}
