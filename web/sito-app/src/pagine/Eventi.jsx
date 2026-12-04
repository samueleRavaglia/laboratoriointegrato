import { useEffect, useState } from "react";
import AccordionGallery from "../componenti/AccordionGallery.jsx";
import { ATTIVITA, PADIGLIONI } from "../dati.js";
import { useTesto } from "../lingua.js";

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
  const t = useTesto();
  const padiglione = PADIGLIONI[attivita.padiglione];
  return (
    <>
      <div className="evento-dove" style={{ "--colore": padiglione.colore }}>
        <span className="padiglione">{attivita.padiglione}</span>{t(...padiglione.nome)}
      </div>
      <h2>{t(...attivita.titolo)}</h2>
      <p className="evento-testo">{t(...attivita.testo)}</p>
      <dl className="evento-dati">
        <div><dt>{t("Quando", "When")}</dt><dd>{t("18–20 dicembre 2026", "18–20 December 2026")}</dd></div>
        <div><dt>{t("Orari", "Times")}</dt><dd>{attivita.orario ? t(...attivita.orario) : t("In arrivo", "Coming soon")}</dd></div>
        {/* prezzo del biglietto d'ingresso 2025: non esistono biglietti per singola attività */}
        <div><dt>{t("Ingresso intero", "Full ticket")}</dt><dd>{t("22 €", "€22")} <small>({t("prezzo 2025", "2025 price")})</small></dd></div>
      </dl>
      <a className="bottone" href={"#/biglietti?per=" + attivita.foto} aria-label={t("Compra il biglietto per ", "Buy a ticket for ") + t(...attivita.titolo)}>{t("Compra il biglietto", "Buy a ticket")}</a>
      <p className="credito">
        {t("Foto di repertorio", "Stock photo")} · {attivita.autore} / <a href={"https://unsplash.com/photos/" + attivita.pagina} target="_blank" rel="noreferrer">Unsplash</a>
      </p>
    </>
  );
}

export default function Eventi() {
  const t = useTesto();
  const stretto = useStretto();
  const items = ATTIVITA.map((a) => ({
    id: a.foto,
    titolo: t(...a.titolo),
    foto: "foto/" + a.foto + ".jpg",
    alt: t(...a.alt),
    dettagli: <Dettagli attivita={a} />
  }));

  return (
    <section className="sezione sezione-eventi">
      <div className="contenitore">
        <p className="occhiello">{t("18–20 dicembre 2026", "18–20 December 2026")}</p>
        <h1>{t("Eventi", "Events")}</h1>
        <p className="sotto">{stretto ? t("Tocca", "Tap") : t("Passa su", "Hover over")} {t("una foto per vedere i dettagli e comprare il biglietto.", "a photo to see the details and buy a ticket.")}</p>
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
  );
}
