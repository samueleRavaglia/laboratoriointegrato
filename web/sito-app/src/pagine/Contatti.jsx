// Contatti. L'invio è simulato: il modulo non invia e non salva nulla, mostra solo un riepilogo.
// L'API non ha un endpoint per le richieste dal sito: per farle arrivare davvero servirebbe aggiungerlo
// oppure collegare il back-office (Power Platform, BAD). Email, telefono e sede ufficiali non ci sono ancora.
import { useEffect, useRef, useState } from "react";

const RECAPITI = [
  { titolo: "Email", testo: "Da comunicare." },
  { titolo: "Telefono", testo: "Da comunicare." },
  { titolo: "Dove", testo: "Milano. La sede sarà comunicata." },
  { titolo: "Quando", testo: "Da venerdì 18 a domenica 20 dicembre 2026." }
];

// Le posizioni degli stand sono quelle dei dati del progetto (docs/data-dictionary: linea, angolo, penisola, isola).
const TIPI_STAND = ["Linea", "Angolo", "Penisola", "Isola"];

export default function Contatti() {
  // "#/contatti?per=stand" (da Espositori) apre la richiesta di uno stand;
  // "?per=stampa" (dalla card Stampa) scrive già l'oggetto del messaggio.
  const [per] = useState(() => new URLSearchParams(window.location.hash.split("?")[1]).get("per"));
  const [stand, setStand] = useState(per === "stand");
  const [riepilogo, setRiepilogo] = useState(null);
  const esito = useRef(null);

  useEffect(() => { if (riepilogo) esito.current?.focus(); }, [riepilogo]);

  function invia(evento) {
    evento.preventDefault(); // nessun invio: si mostra solo il riepilogo
    const dati = new FormData(evento.currentTarget);
    const testo = (nome) => (dati.get(nome) ?? "").trim();
    const comuni = [["Nome e cognome", testo("nome")], ["Email", testo("email")], ["Azienda", testo("azienda") || "non indicata"]];
    const particolari = stand
      ? [
          ["Telefono", testo("telefono")],
          ["Settore", testo("settore")],
          ["Padiglione", testo("padiglione")],
          ["Tipo di stand", testo("tipo")],
          ["Metratura", testo("metratura") + " m²"],
          ["Budget indicativo", testo("budget") ? Number(testo("budget")).toLocaleString("it-IT") + " €" : "non indicato"]
        ]
      : [["Oggetto", testo("oggetto")]];
    setRiepilogo([...comuni, ...particolari, ["Messaggio", testo("messaggio") || "nessuno"]]);
  }

  return (
    <section className="sezione">
      <div className="contenitore">
        <p className="occhiello">Scrivici</p>
        <h1>Contatti</h1>
        <p className="sotto">Per informazioni sulla fiera, oppure per avere un tuo stand.</p>

        <div className="contatti">
          <div>
            <p className="avviso">Invio simulato: il messaggio non viene inviato né salvato.</p>

            {riepilogo ? (
              <div className="mail esito">
                <p className="etichetta">Messaggio compilato, non inviato</p>
                <p ref={esito} tabIndex={-1}>Questo è il riepilogo. L'invio è simulato: non è arrivato a nessuno.</p>
                <dl>
                  {riepilogo.map(([voce, valore]) => (
                    <div key={voce} className="riga-riepilogo"><dt>{voce}</dt><dd>{valore}</dd></div>
                  ))}
                </dl>
                <div><button type="button" className="bottone vuoto" onClick={() => setRiepilogo(null)}>Scrivi un altro messaggio</button></div>
              </div>
            ) : (
              <form className="pila modulo" onSubmit={invia}>
                <fieldset>
                  <legend>Di cosa hai bisogno?</legend>
                  <div className="scelte">
                    <label><input type="radio" name="motivo" checked={!stand} onChange={() => setStand(false)} /> Informazioni</label>
                    <label><input type="radio" name="motivo" checked={stand} onChange={() => setStand(true)} /> Voglio uno stand</label>
                  </div>
                </fieldset>

                <div className="campi">
                  <div className="campo"><label htmlFor="nome">Nome e cognome</label><input id="nome" name="nome" required maxLength={80} autoComplete="name" /></div>
                  <div className="campo"><label htmlFor="email">Email</label><input id="email" name="email" type="email" required maxLength={120} autoComplete="email" /></div>
                  <div className="campo">
                    <label htmlFor="azienda">{stand ? "Azienda" : "Azienda (facoltativa)"}</label>
                    <input id="azienda" name="azienda" required={stand} maxLength={100} autoComplete="organization" />
                  </div>

                  {stand ? (
                    <>
                      <div className="campo"><label htmlFor="telefono">Telefono</label><input id="telefono" name="telefono" type="tel" required maxLength={30} pattern="[0-9 +\(\).\-]{6,}" title="Almeno 6 cifre; sono ammessi spazi, + ( ) . -" autoComplete="tel" /></div>
                      <div className="campo"><label htmlFor="settore">Settore aziendale</label><input id="settore" name="settore" required maxLength={80} /></div>
                      <div className="campo">
                        <label htmlFor="padiglione">Padiglione che ti interessa</label>
                        <select id="padiglione" name="padiglione">
                          <option>Non so ancora</option>
                          <option>P1 · Console &amp; PC</option>
                          <option>P2 · Esports &amp; Community</option>
                          <option>P3 · Indie, Retro &amp; Cosplay</option>
                        </select>
                      </div>
                      <div className="campo">
                        <label htmlFor="tipo">Tipo di stand</label>
                        <select id="tipo" name="tipo">
                          <option>Non so ancora</option>
                          {TIPI_STAND.map((tipo) => <option key={tipo}>{tipo}</option>)}
                        </select>
                      </div>
                      <div className="campo"><label htmlFor="metratura">Metratura desiderata (m²)</label><input id="metratura" name="metratura" type="number" required min={1} max={2000} step={1} inputMode="numeric" /></div>
                      <div className="campo"><label htmlFor="budget">Budget indicativo in € (facoltativo)</label><input id="budget" name="budget" type="number" min={0} max={1000000} step={1} inputMode="numeric" /></div>
                    </>
                  ) : (
                    <div className="campo largo"><label htmlFor="oggetto">Oggetto</label><input id="oggetto" name="oggetto" required maxLength={120} defaultValue={per === "stampa" ? "Accredito stampa" : ""} /></div>
                  )}

                  <div className="campo largo">
                    <label htmlFor="messaggio">{stand ? "Messaggio (facoltativo)" : "Messaggio"}</label>
                    <textarea id="messaggio" name="messaggio" rows={5} required={!stand} maxLength={600} />
                  </div>
                </div>

                <label className="spunta">
                  <input type="checkbox" required /> Acconsento all'uso di questi dati per essere ricontattato. Per ora non vengono inviati né salvati.
                </label>
                <div><button type="submit" className="bottone">Invia (simulato)</button></div>
              </form>
            )}
          </div>

          <aside aria-label="Recapiti">
            <dl className="recapiti">
              {RECAPITI.map((r) => (
                <div key={r.titolo}><dt>{r.titolo}</dt><dd>{r.testo}</dd></div>
              ))}
            </dl>
          </aside>
        </div>
      </div>
    </section>
  );
}
