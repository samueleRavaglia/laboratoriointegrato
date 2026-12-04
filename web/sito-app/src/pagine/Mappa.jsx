// La pagina "Mappa": i tre padiglioni in 3D, con la scheda di quello scelto.
// Il padiglione scelto si può passare nell'indirizzo (#/mappa?p=P2), come fanno le card della home.
import { useEffect, useState } from "react";
import Credito from "../componenti/Credito.jsx";
import Mappa3D from "../componenti/Mappa3D.jsx";
import { SIMBOLO } from "../componenti/Simboli.jsx";
import { ATTIVITA, PADIGLIONI } from "../dati.js";
import { useTesto } from "../lingua.js";
import { INGRESSI } from "../mappa.js";

const SIGLE = ["P1", "P2", "P3"];

function dallIndirizzo() {
  const p = new URLSearchParams(window.location.hash.split("?")[1]).get("p");
  return SIGLE.includes(p) ? p : null;
}

function Scheda({ sigla }) {
  const t = useTesto();
  const dati = PADIGLIONI[sigla];
  return (
    // key: cambiando padiglione la scheda rientra con l'animazione
    <article key={sigla} className="scheda-pad" style={{ "--c": dati.colore }}>
      <figure>
        <img src={"foto/" + dati.foto + ".jpg"} alt={t(...dati.alt)} />
        <Credito autore={dati.autore} pagina={dati.pagina} />
      </figure>
      <div className="scheda-pad-testo">
        <span className="occhiello">{sigla}</span>
        <h2>{t(...dati.nome)}</h2>
        <p>{t(...dati.testo)}</p>
        <h3>{t("Cosa trovi", "What you will find")}</h3>
        <ul>
          {ATTIVITA.filter((a) => a.padiglione === sigla).map((a) => <li key={a.foto}><b>{t(...a.titolo)}</b>: {t(...a.testo)}</li>)}
        </ul>
        <h3>{t("Da dove entri", "How to get in")}</h3>
        <div className="ingressi-pad">
          {INGRESSI.filter((i) => i.padiglione === sigla).map((i) => <span key={i.nome[0]}>{t("Ingresso " + i.nome[0], i.nome[1] + " entrance")}</span>)}
        </div>
        <div className="azioni">
          <a className="bottone" href="#/biglietti">{t("Compra il biglietto", "Buy a ticket")}</a>
          <a className="bottone vuoto" href="#/eventi">{t("Vedi gli eventi", "See the events")}</a>
        </div>
      </div>
    </article>
  );
}

export default function Mappa() {
  const t = useTesto();
  const [scelto, setScelto] = useState(dallIndirizzo);

  // se l'indirizzo cambia mentre si è già sulla mappa, si segue l'indirizzo
  useEffect(() => {
    const cambia = () => { if (window.location.hash.startsWith("#/mappa")) setScelto(dallIndirizzo()); };
    window.addEventListener("hashchange", cambia);
    return () => window.removeEventListener("hashchange", cambia);
  }, []);

  return (
    <section className="sezione">
      <div className="contenitore">
        <p className="occhiello">{t("Dove andare", "Where to go")}</p>
        <h1>{t("Esplora i padiglioni", "Explore the halls")}</h1>
        <p className="sotto">{t("Trascina per girare la fiera, tocca un padiglione per aprirlo e guardare dentro.", "Drag to rotate the fair, tap a hall to open it and look inside.")}</p>

        <div className="scelta-pad" role="group" aria-label={t("Scegli un padiglione", "Choose a hall")}>
          <button type="button" aria-pressed={!scelto} onClick={() => setScelto(null)}>{t("Tutta la fiera", "Whole fair")}</button>
          {SIGLE.map((s) => {
            const Simbolo = SIMBOLO[s];
            return (
              <button key={s} type="button" style={{ "--c": PADIGLIONI[s].colore }} aria-pressed={scelto === s} onClick={() => setScelto(s)}>
                <Simbolo />{s} · {t(...PADIGLIONI[s].nome)}
              </button>
            );
          })}
        </div>

        <div className="mappa-griglia">
          <div>
            <Mappa3D scelto={scelto} onScegli={setScelto} />
            <p className="mappa-nota">{t("Schema illustrativo, non la piantina ufficiale: sede e disposizione dei padiglioni saranno comunicate.", "Illustrative scheme, not the official floor plan: venue and hall layout will be announced.")}</p>
          </div>
          <div aria-live="polite">
            {scelto ? <Scheda sigla={scelto} /> : (
              <div className="elenco-pad">
                {SIGLE.map((s) => (
                  <button key={s} type="button" style={{ "--c": PADIGLIONI[s].colore }} onClick={() => setScelto(s)}>
                    <b>{s} · {t(...PADIGLIONI[s].nome)}</b>
                    <span>{t(...PADIGLIONI[s].testo)}</span>
                  </button>
                ))}
              </div>
            )}
          </div>
        </div>
      </div>
    </section>
  );
}
