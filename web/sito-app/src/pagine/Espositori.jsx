// Modulo di contatto dimostrativo: non invia e non salva nulla, mostra solo un riepilogo.
// Per farlo arrivare davvero ai commerciali va collegato al back-office (Power Platform, BAD).
import { useEffect, useRef, useState } from "react";
import Rivela from "../componenti/Rivela.jsx";
import Scheda from "../componenti/Scheda.jsx";

// Quello che l'area espositori fa davvero (web/exhibitor-portal).
const VANTAGGI = [
  { titolo: "Visite allo stand", testo: "Le vedi ora per ora nell'area espositori.", colore: "var(--ciano)" },
  { titolo: "Confronto anonimo", testo: "Le tue visite accanto alla media del padiglione, senza nomi degli altri.", colore: "var(--arancio)" },
  { titolo: "Contatti con consenso", testo: "Scarichi solo i contatti di adulti che hanno dato il consenso.", colore: "var(--viola)" }
];

export default function Espositori() {
  const [richiesta, setRichiesta] = useState(null);
  const esito = useRef(null);

  useEffect(() => { if (richiesta) esito.current?.focus(); }, [richiesta]);

  function invia(evento) {
    evento.preventDefault();
    const dati = new FormData(evento.currentTarget);
    setRichiesta({ referente: dati.get("referente").trim(), azienda: dati.get("azienda").trim(), padiglione: dati.get("padiglione") });
  }

  return (
    <>
      <section className="sezione">
        <div className="contenitore">
          <p className="occhiello">Per le aziende</p>
          <h1>Porta il tuo stand</h1>
          <p className="sotto">Nel 2025 hanno partecipato 110 espositori e la fiera ha contato 54.599 presenze.</p>
          <div className="griglia">
            {VANTAGGI.map((v, i) => (
              <Rivela key={v.titolo} ritardo={i * 140}>
                <Scheda colore={v.colore}><h3>{v.titolo}</h3><p>{v.testo}</p></Scheda>
              </Rivela>
            ))}
          </div>
          <div className="azioni"><a className="bottone vuoto" href="../exhibitor-portal/">Hai già uno stand? Entra nell'area espositori</a></div>
        </div>
      </section>

      <section className="sezione" aria-labelledby="t-contatto">
        <div className="contenitore">
          <p className="occhiello">Contatto</p>
          <h2 id="t-contatto">Chiedi informazioni</h2>
          <p className="avviso">Modulo dimostrativo: la richiesta non viene inviata né salvata.</p>

          {richiesta ? (
            <div className="mail esito">
              <p className="etichetta">Richiesta compilata</p>
              <p ref={esito} tabIndex={-1}>
                Grazie {richiesta.referente}. La richiesta per {richiesta.azienda} ({richiesta.padiglione}) è compilata.
                Essendo una dimostrazione non è stata inviata a nessuno.
              </p>
            </div>
          ) : (
            <form className="pila modulo" onSubmit={invia}>
              <div className="campi">
                <div className="campo"><label htmlFor="azienda">Azienda</label><input id="azienda" name="azienda" required maxLength={100} autoComplete="organization" /></div>
                <div className="campo"><label htmlFor="referente">Nome e cognome</label><input id="referente" name="referente" required maxLength={80} autoComplete="name" /></div>
                <div className="campo"><label htmlFor="email">Email di lavoro</label><input id="email" name="email" type="email" required maxLength={120} autoComplete="email" /></div>
                <div className="campo">
                  <label htmlFor="padiglione">Padiglione che ti interessa</label>
                  <select id="padiglione" name="padiglione">
                    <option>Non so ancora</option>
                    <option>P1 · Console &amp; PC</option>
                    <option>P2 · Esports &amp; Community</option>
                    <option>P3 · Indie, Retro &amp; Cosplay</option>
                  </select>
                </div>
                <div className="campo largo"><label htmlFor="messaggio">Messaggio</label><textarea id="messaggio" name="messaggio" rows={4} maxLength={600} /></div>
              </div>
              <label className="spunta"><input type="checkbox" required /> Ho capito che è una dimostrazione.</label>
              <div><button type="submit" className="bottone">Invia richiesta (simulato)</button></div>
            </form>
          )}
        </div>
      </section>
    </>
  );
}
