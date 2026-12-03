// Il biglietto acquistato: disegno della categoria, dati dell'intestatario e parte "da strappare" con il QR.
// È uguale a schermo e in stampa (vedi Tagliando.css).
import { useState } from "react";
import { IMMAGINE } from "../immagini.js";
import { MARGINE, percorso } from "../qr.js";
import { salvaBiglietto } from "../salva.js";
import { DisegnoJoypad } from "./Joypad.jsx";
import "./Tagliando.css";

function CodiceQR({ testo, etichetta }) {
  const lato = 29 + MARGINE * 2;
  return (
    <svg className="qr" viewBox={`0 0 ${lato} ${lato}`} shapeRendering="crispEdges" role="img" aria-label={etichetta}>
      <rect width={lato} height={lato} fill="#fff" />
      <path d={percorso(testo)} fill="#000" />
    </svg>
  );
}

export default function Tagliando({ biglietto, indice }) {
  const [errore, setErrore] = useState("");

  function salva() {
    setErrore("");
    salvaBiglietto(biglietto).catch(() => setErrore("Non sono riuscito a salvarlo: usa «Stampa o salva in PDF»."));
  }

  return (
    <div className="tagliando-posto" style={{ "--colore": biglietto.colore, animationDelay: Math.min(indice, 8) * 140 + "ms" }}>
      <article className="tagliando">
        {/* immagine della categoria: è un elemento <img>, così esce anche in stampa */}
        <div className="tagliando-disegno">
          <img src={IMMAGINE[biglietto.tipo]} alt="" />
          <span>{biglietto.tipo}</span>
        </div>

        <div className="tagliando-corpo">
          <p className="tagliando-marchio"><DisegnoJoypad /><span>ARCADE <b>Milano</b></span></p>
          <h3>{biglietto.nome}</h3>
          <p className="tagliando-persona">
            <span>{biglietto.ruolo}</span>
            <strong>{biglietto.intestatario}</strong>
          </p>
          <dl>
            <div><dt>Quando</dt><dd>{biglietto.quando}</dd></div>
            <div><dt>Dove</dt><dd>Milano</dd></div>
          </dl>
        </div>

        <div className="tagliando-stacco">
          <CodiceQR testo={biglietto.contenuto} etichetta={"Codice QR del biglietto " + biglietto.codice} />
          <span className="tagliando-codice">{biglietto.codice}</span>
          <span className="tagliando-nota">Non valido per l'ingresso</span>
        </div>
      </article>

      <div className="tagliando-azioni non-stampare">
        <button type="button" className="bottone vuoto" onClick={salva} aria-label={"Salva sul telefono il biglietto di " + biglietto.intestatario}>
          Salva sul telefono
        </button>
        <p className="errore" role="alert">{errore}</p>
      </div>
    </div>
  );
}
