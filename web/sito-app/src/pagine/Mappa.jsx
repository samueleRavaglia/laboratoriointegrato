// La pagina "Mappa": i tre padiglioni in 3D, con la scheda di quello scelto.
// Il padiglione scelto si può passare nell'indirizzo (#/mappa?p=P2), come fanno le card della home.
import { useEffect, useState } from "react";
import Credito from "../componenti/Credito.jsx";
import Mappa3D from "../componenti/Mappa3D.jsx";
import { ATTIVITA, PADIGLIONI } from "../dati.js";
import { INGRESSI } from "../mappa.js";

const SIGLE = ["P1", "P2", "P3"];

function dallIndirizzo() {
  const p = new URLSearchParams(window.location.hash.split("?")[1]).get("p");
  return SIGLE.includes(p) ? p : null;
}

function Scheda({ sigla }) {
  const dati = PADIGLIONI[sigla];
  return (
    // key: cambiando padiglione la scheda rientra con l'animazione
    <article key={sigla} className="scheda-pad" style={{ "--c": dati.colore }}>
      <figure>
        <img src={"foto/" + dati.foto + ".jpg"} alt={dati.alt} />
        <Credito autore={dati.autore} pagina={dati.pagina} />
      </figure>
      <div className="scheda-pad-testo">
        <span className="occhiello">{sigla}</span>
        <h2>{dati.nome}</h2>
        <p>{dati.testo}</p>
        <h3>Cosa trovi</h3>
        <ul>
          {ATTIVITA.filter((a) => a.padiglione === sigla).map((a) => <li key={a.titolo}><b>{a.titolo}</b>: {a.testo}</li>)}
        </ul>
        <h3>Da dove entri</h3>
        <div className="ingressi-pad">
          {INGRESSI.filter((i) => i.padiglione === sigla).map((i) => <span key={i.nome}>Ingresso {i.nome}</span>)}
        </div>
        <div className="azioni">
          <a className="bottone" href="#/biglietti">Compra il biglietto</a>
          <a className="bottone vuoto" href="#/eventi">Vedi gli eventi</a>
        </div>
      </div>
    </article>
  );
}

export default function Mappa() {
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
        <p className="occhiello">Dove andare</p>
        <h1>Esplora i padiglioni</h1>
        <p className="sotto">Trascina per girare la fiera, tocca un padiglione per aprirlo e guardare dentro.</p>

        <div className="scelta-pad" role="group" aria-label="Scegli un padiglione">
          <button type="button" aria-pressed={!scelto} onClick={() => setScelto(null)}>Tutta la fiera</button>
          {SIGLE.map((s) => (
            <button key={s} type="button" style={{ "--c": PADIGLIONI[s].colore }} aria-pressed={scelto === s} onClick={() => setScelto(s)}>
              <i aria-hidden="true" />{s} · {PADIGLIONI[s].nome}
            </button>
          ))}
        </div>

        <div className="mappa-griglia">
          <div>
            <Mappa3D scelto={scelto} onScegli={setScelto} />
            <p className="mappa-nota">Schema illustrativo, non la piantina ufficiale: sede e disposizione dei padiglioni saranno comunicate.</p>
          </div>
          <div aria-live="polite">
            {scelto ? <Scheda sigla={scelto} /> : (
              <div className="elenco-pad">
                {SIGLE.map((s) => (
                  <button key={s} type="button" style={{ "--c": PADIGLIONI[s].colore }} onClick={() => setScelto(s)}>
                    <b>{s} · {PADIGLIONI[s].nome}</b>
                    <span>{PADIGLIONI[s].testo}</span>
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
