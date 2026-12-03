import { useEffect, useState } from "react";
import AccordionGallery from "../componenti/AccordionGallery.jsx";
import Rivela from "../componenti/Rivela.jsx";
import Snake from "../componenti/Snake.jsx";
import { ATTIVITA, PADIGLIONI } from "../dati.js";

/** true quando lo schermo è stretto: la galleria passa in verticale. */
function useStretto() {
  const [stretto, setStretto] = useState(() => window.matchMedia("(max-width: 760px)").matches);
  useEffect(() => {
    const domanda = window.matchMedia("(max-width: 760px)");
    const cambia = () => setStretto(domanda.matches);
    domanda.addEventListener("change", cambia);
    return () => domanda.removeEventListener("change", cambia);
  }, []);
  return stretto;
}

/** Quello che si legge sulla foto aperta. */
function Dettagli({ attivita }) {
  const padiglione = PADIGLIONI[attivita.padiglione];
  return (
    <>
      <div className="evento-dove" style={{ "--colore": padiglione.colore }}>
        <span className="padiglione">{attivita.padiglione}</span>{padiglione.nome}
      </div>
      <h2>{attivita.titolo}</h2>
      <p className="evento-testo">{attivita.testo}</p>
      <dl className="evento-dati">
        <div><dt>Quando</dt><dd>18–20 dicembre 2026</dd></div>
        <div><dt>Orari</dt><dd>{attivita.orario ?? "In arrivo"}</dd></div>
        {/* prezzo del biglietto d'ingresso 2025: non esistono biglietti per singola attività */}
        <div><dt>Ingresso intero</dt><dd>22 € <small>(prezzo 2025)</small></dd></div>
      </dl>
      <a className="bottone" href={"#/biglietti?per=" + attivita.foto} aria-label={"Compra il biglietto per " + attivita.titolo}>Compra il biglietto</a>
      <p className="credito">
        Foto di repertorio · {attivita.autore} / <a href={"https://unsplash.com/photos/" + attivita.pagina} target="_blank" rel="noreferrer">Unsplash</a>
      </p>
    </>
  );
}

export default function Eventi() {
  const stretto = useStretto();
  const items = ATTIVITA.map((a) => ({
    id: a.foto,
    titolo: a.titolo,
    foto: "foto/" + a.foto + ".jpg",
    alt: a.alt,
    dettagli: <Dettagli attivita={a} />
  }));

  return (
    <>
    <section className="sezione sezione-eventi">
      <div className="contenitore">
        <p className="occhiello">18–20 dicembre 2026</p>
        <h1>Eventi</h1>
        <p className="sotto">{stretto ? "Tocca" : "Passa su"} una foto per vedere i dettagli e comprare il biglietto.</p>
        <div className="galleria">
          <AccordionGallery
            items={items}
            verticale={stretto}
            quota={stretto ? 0.6 : 0.52}
            altezza={stretto ? "820px" : "clamp(500px, 100svh - 300px, 700px)"}
          />
        </div>
      </div>
    </section>

    <section className="sezione" aria-labelledby="t-gioco">
      <div className="contenitore">
        <Rivela>
          <p className="occhiello">Pausa arcade</p>
          <h2 id="t-gioco">Mentre aspetti la fiera, gioca</h2>
        </Rivela>
        <Snake />
      </div>
    </section>
    </>
  );
}
