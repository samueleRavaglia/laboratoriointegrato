// Contatti. L'invio è simulato: il modulo non invia e non salva nulla, mostra solo un riepilogo.
// L'API non ha un endpoint per le richieste dal sito: per farle arrivare davvero servirebbe aggiungerlo
// oppure collegare il back-office (Power Platform, BAD). Email, telefono e sede ufficiali non ci sono ancora.
import { useEffect, useRef, useState } from "react";
import { luogo, useLingua, useTesto } from "../lingua.js";

const RECAPITI = [
  { titolo: ["Email", "Email"], testo: ["Da comunicare.", "To be announced."] },
  { titolo: ["Telefono", "Phone"], testo: ["Da comunicare.", "To be announced."] },
  { titolo: ["Dove", "Where"], testo: ["Milano. La sede sarà comunicata.", "Milan. The venue will be announced."] },
  { titolo: ["Quando", "When"], testo: ["Da venerdì 18 a domenica 20 dicembre 2026.", "Friday 18 to Sunday 20 December 2026."] }
];

// Le posizioni degli stand sono quelle dei dati del progetto (docs/data-dictionary: linea, angolo, penisola, isola).
const TIPI_STAND = [["Linea", "Inline"], ["Angolo", "Corner"], ["Penisola", "Peninsula"], ["Isola", "Island"]];
const PADIGLIONI_STAND = ["P1 · Console & PC", "P2 · Esports & Community", "P3 · Indie, Retro & Cosplay"];

export default function Contatti() {
  const t = useTesto();
  const lingua = useLingua();
  // "#/contatti?per=stand" (da Espositori) apre la richiesta di uno stand;
  // "?per=stampa" (dalla card Stampa) scrive già l'oggetto del messaggio.
  const [per] = useState(() => new URLSearchParams(window.location.hash.split("?")[1]).get("per"));
  // "&tipo=Angolo" (dalle schede degli stand): si accetta solo un tipo dell'elenco
  const [tipoScelto] = useState(() => {
    const voluto = new URLSearchParams(window.location.hash.split("?")[1]).get("tipo");
    return TIPI_STAND.some(([id]) => id === voluto) ? voluto : "";
  });
  const [stand, setStand] = useState(per === "stand");
  const [riepilogo, setRiepilogo] = useState(null);
  const esito = useRef(null);

  useEffect(() => { if (riepilogo) esito.current?.focus(); }, [riepilogo]);

  function invia(evento) {
    evento.preventDefault(); // nessun invio: si mostra solo il riepilogo
    const dati = new FormData(evento.currentTarget);
    const testo = (nome) => (dati.get(nome) ?? "").trim();
    // si tengono i valori scritti: le etichette del riepilogo seguono la lingua del momento
    setRiepilogo({
      stand,
      ...Object.fromEntries(["nome", "email", "azienda", "telefono", "settore", "padiglione", "tipo", "metratura", "budget", "oggetto", "messaggio"].map((k) => [k, testo(k)]))
    });
  }

  function righe(r) {
    const comuni = [[t("Nome e cognome", "Full name"), r.nome], ["Email", r.email], [t("Azienda", "Company"), r.azienda || t("non indicata", "not given")]];
    const tipo = TIPI_STAND.find((coppia) => coppia[0] === r.tipo);
    const budget = Number(r.budget).toLocaleString(luogo(lingua));
    const particolari = r.stand
      ? [
          [t("Telefono", "Phone"), r.telefono],
          [t("Settore", "Industry"), r.settore],
          [t("Padiglione", "Hall"), r.padiglione || t("Non so ancora", "Not sure yet")],
          [t("Tipo di stand", "Booth type"), tipo ? t(...tipo) : t("Non so ancora", "Not sure yet")],
          [t("Metratura", "Size"), r.metratura + " m²"],
          [t("Budget indicativo", "Indicative budget"), r.budget ? t(budget + " €", "€" + budget) : t("non indicato", "not given")]
        ]
      : [[t("Oggetto", "Subject"), r.oggetto]];
    return [...comuni, ...particolari, [t("Messaggio", "Message"), r.messaggio || t("nessuno", "none")]];
  }

  return (
    <section className="sezione">
      <div className="contenitore">
        <p className="occhiello">{t("Scrivici", "Write to us")}</p>
        <h1>{t("Contatti", "Contact")}</h1>
        <p className="sotto">{t("Per informazioni sulla fiera, oppure per avere un tuo stand.", "For information about the fair, or to get your own booth.")}</p>

        <div className="contatti">
          <div>
            <p className="avviso">{t("Invio simulato: il messaggio non viene inviato né salvato.", "Simulated sending: the message is neither sent nor saved.")}</p>

            {riepilogo ? (
              <div className="mail esito">
                <p className="etichetta">{t("Messaggio compilato, non inviato", "Message filled in, not sent")}</p>
                <p ref={esito} tabIndex={-1}>{t("Questo è il riepilogo. L'invio è simulato: non è arrivato a nessuno.", "This is the summary. Sending is simulated: nobody has received it.")}</p>
                <dl>
                  {righe(riepilogo).map(([voce, valore]) => (
                    <div key={voce} className="riga-riepilogo"><dt>{voce}</dt><dd>{valore}</dd></div>
                  ))}
                </dl>
                <div><button type="button" className="bottone vuoto" onClick={() => setRiepilogo(null)}>{t("Scrivi un altro messaggio", "Write another message")}</button></div>
              </div>
            ) : (
              <form className="pila modulo" onSubmit={invia}>
                <fieldset>
                  <legend>{t("Di cosa hai bisogno?", "What do you need?")}</legend>
                  <div className="scelte">
                    <label><input type="radio" name="motivo" checked={!stand} onChange={() => setStand(false)} /> {t("Informazioni", "Information")}</label>
                    <label><input type="radio" name="motivo" checked={stand} onChange={() => setStand(true)} /> {t("Voglio uno stand", "I want a booth")}</label>
                  </div>
                </fieldset>

                <div className="campi">
                  <div className="campo"><label htmlFor="nome">{t("Nome e cognome", "Full name")}</label><input id="nome" name="nome" required maxLength={80} autoComplete="name" /></div>
                  <div className="campo"><label htmlFor="email">Email</label><input id="email" name="email" type="email" required maxLength={120} autoComplete="email" /></div>
                  <div className="campo">
                    <label htmlFor="azienda">{stand ? t("Azienda", "Company") : t("Azienda (facoltativa)", "Company (optional)")}</label>
                    <input id="azienda" name="azienda" required={stand} maxLength={100} autoComplete="organization" />
                  </div>

                  {stand ? (
                    <>
                      <div className="campo"><label htmlFor="telefono">{t("Telefono", "Phone")}</label><input id="telefono" name="telefono" type="tel" required maxLength={30} pattern="[0-9 +\(\).\-]{6,}" title={t("Almeno 6 cifre; sono ammessi spazi, + ( ) . -", "At least 6 digits; spaces and + ( ) . - are allowed")} autoComplete="tel" /></div>
                      <div className="campo"><label htmlFor="settore">{t("Settore aziendale", "Industry")}</label><input id="settore" name="settore" required maxLength={80} /></div>
                      <div className="campo">
                        <label htmlFor="padiglione">{t("Padiglione che ti interessa", "Hall you are interested in")}</label>
                        <select id="padiglione" name="padiglione">
                          <option value="">{t("Non so ancora", "Not sure yet")}</option>
                          {PADIGLIONI_STAND.map((p) => <option key={p}>{p}</option>)}
                        </select>
                      </div>
                      <div className="campo">
                        <label htmlFor="tipo">{t("Tipo di stand", "Booth type")}</label>
                        <select id="tipo" name="tipo" defaultValue={tipoScelto}>
                          <option value="">{t("Non so ancora", "Not sure yet")}</option>
                          {TIPI_STAND.map((tipo) => <option key={tipo[0]} value={tipo[0]}>{t(...tipo)}</option>)}
                        </select>
                      </div>
                      <div className="campo"><label htmlFor="metratura">{t("Metratura desiderata (m²)", "Desired size (m²)")}</label><input id="metratura" name="metratura" type="number" required min={1} max={2000} step={1} inputMode="numeric" /></div>
                      <div className="campo"><label htmlFor="budget">{t("Budget indicativo in € (facoltativo)", "Indicative budget in € (optional)")}</label><input id="budget" name="budget" type="number" min={0} max={1000000} step={1} inputMode="numeric" /></div>
                    </>
                  ) : (
                    <div className="campo largo"><label htmlFor="oggetto">{t("Oggetto", "Subject")}</label><input id="oggetto" name="oggetto" required maxLength={120} defaultValue={per === "stampa" ? t("Accredito stampa", "Press accreditation") : ""} /></div>
                  )}

                  <div className="campo largo">
                    <label htmlFor="messaggio">{stand ? t("Messaggio (facoltativo)", "Message (optional)") : t("Messaggio", "Message")}</label>
                    <textarea id="messaggio" name="messaggio" rows={5} required={!stand} maxLength={600} />
                  </div>
                </div>

                <label className="spunta">
                  <input type="checkbox" required /> {t("Acconsento all'uso di questi dati per essere ricontattato. Per ora non vengono inviati né salvati.", "I agree to the use of this data to be contacted back. For now it is neither sent nor saved.")}
                </label>
                <div><button type="submit" className="bottone">{t("Invia (simulato)", "Send (simulated)")}</button></div>
              </form>
            )}
          </div>

          <aside aria-label={t("Recapiti", "Contact details")}>
            <dl className="recapiti">
              {RECAPITI.map((r) => (
                <div key={r.titolo[0]}><dt>{t(...r.titolo)}</dt><dd>{t(...r.testo)}</dd></div>
              ))}
            </dl>
          </aside>
        </div>
      </div>
    </section>
  );
}
