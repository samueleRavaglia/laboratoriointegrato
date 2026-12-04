// Il biglietto acquistato: disegno della categoria, dati dell'intestatario e parte "da strappare" con il QR.
// È uguale a schermo e in stampa (vedi Tagliando.css).
import { useState } from "react";
import { IMMAGINE, SIGLA_EN } from "../immagini.js";
import { useTesto } from "../lingua.js";
import { MARGINE, percorso } from "../qr.js";
import { salvaBiglietto } from "../salva.js";
import { DisegnoJoypad } from "./Joypad.jsx";
import { Portafoglio } from "./Simboli.jsx";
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
  const t = useTesto();
  const [errore, setErrore] = useState(false);
  // nome, ruolo e data sono coppie: qui si prende la lingua del momento, anche per l'immagine salvata
  const testi = {
    nome: t(...biglietto.nome),
    ruolo: t(...biglietto.ruolo),
    quando: t(...biglietto.quando),
    dove: t("Milano", "Milan"),
    nota: t("Non valido per l'ingresso", "Not valid for entry")
  };

  function salva() {
    setErrore(false);
    salvaBiglietto({ ...biglietto, ...testi }).catch(() => setErrore(true));
  }

  return (
    <div className="tagliando-posto" style={{ "--colore": biglietto.colore, animationDelay: Math.min(indice, 8) * 140 + "ms" }}>
      <article className="tagliando">
        {/* immagine della categoria: è un elemento <img>, così esce anche in stampa */}
        <div className="tagliando-disegno">
          <img src={IMMAGINE[biglietto.tipo]} alt="" />
          <span>{t(biglietto.tipo, SIGLA_EN[biglietto.tipo] ?? biglietto.tipo)}</span>
        </div>

        <div className="tagliando-corpo">
          <p className="tagliando-marchio"><DisegnoJoypad /><span>ARCADE <b>Milano</b></span></p>
          <h3>{testi.nome}</h3>
          <p className="tagliando-persona">
            <span>{testi.ruolo}</span>
            <strong>{biglietto.intestatario}</strong>
          </p>
          <dl>
            <div><dt>{t("Quando", "When")}</dt><dd>{testi.quando}</dd></div>
            <div><dt>{t("Dove", "Where")}</dt><dd>{testi.dove}</dd></div>
          </dl>
        </div>

        <div className="tagliando-stacco">
          <CodiceQR testo={biglietto.contenuto} etichetta={t("Codice QR del biglietto ", "Ticket QR code ") + biglietto.codice} />
          <span className="tagliando-codice">{biglietto.codice}</span>
          <span className="tagliando-nota">{testi.nota}</span>
        </div>
      </article>

      <div className="tagliando-azioni non-stampare">
        <button type="button" className="bottone-salva" onClick={salva} aria-label={t("Salva sul telefono il biglietto di ", "Save to your phone the ticket of ") + biglietto.intestatario}>
          <Portafoglio />
          {t("Salva sul telefono", "Save to phone")}
        </button>
        <p className="errore" role="alert">{errore && t("Non sono riuscito a salvarlo: usa «Stampa o salva in PDF».", "Could not save it: use “Print or save as PDF”.")}</p>
      </div>
    </div>
  );
}
