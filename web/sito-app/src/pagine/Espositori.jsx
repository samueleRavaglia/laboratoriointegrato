// La vetrina per le aziende. Il modulo di richiesta sta nella pagina Contatti;
// i dati veri del proprio stand stanno nell'area espositori (web/exhibitor-portal), con accesso.
import Rivela from "../componenti/Rivela.jsx";
import Scheda from "../componenti/Scheda.jsx";
import { useContatore, useVisibile } from "../effetti.js";
import { luogo, useLingua, useTesto } from "../lingua.js";

// 2025: dati del database (docs/weekly-status). 130 stand per il 2026: dal brief della fiera.
const NUMERI = [
  { valore: 110, testo: ["espositori nel 2025", "exhibitors in 2025"] },
  { valore: 54599, testo: ["presenze nel 2025", "visits in 2025"] },
  { valore: 130, testo: ["stand nel 2026", "booths in 2026"] }
];

// Quello che l'area espositori fa davvero (web/exhibitor-portal).
const VANTAGGI = [
  { titolo: ["Visite allo stand", "Booth visits"], testo: ["Le vedi ora per ora nell'area espositori.", "See them hour by hour in the exhibitor area."], colore: "var(--ciano)" },
  { titolo: ["Confronto anonimo", "Anonymous comparison"], testo: ["Le tue visite accanto alla media del padiglione, senza nomi degli altri.", "Your visits next to the hall average, with no other names."], colore: "var(--arancio)" },
  { titolo: ["Contatti con consenso", "Contacts with consent"], testo: ["Si usano solo i contatti di adulti che hanno dato il consenso.", "Only contacts of adults who gave consent are used."], colore: "var(--viola)" }
];

// Le posizioni degli stand dei dati del progetto. "chiusi" = lati con la parete (sopra, destra, sotto, sinistra).
const STAND = [
  { nome: ["Linea", "Inline"], testo: ["Un lato aperto sul corridoio.", "One side open to the aisle."], chiusi: ["sopra", "destra", "sinistra"] },
  { nome: ["Angolo", "Corner"], testo: ["Due lati aperti, all'incrocio.", "Two open sides, at a crossing."], chiusi: ["sopra", "sinistra"] },
  { nome: ["Penisola", "Peninsula"], testo: ["Tre lati aperti.", "Three open sides."], chiusi: ["sopra"] },
  { nome: ["Isola", "Island"], testo: ["Quattro lati aperti: si entra da ovunque.", "Four open sides: visitors come from everywhere."], chiusi: [] }
];

const TAPPE = [
  { titolo: ["Richiesta", "Request"], testo: ["Ci dici chi sei e che spazio ti serve.", "Tell us who you are and what space you need."] },
  { titolo: ["Preventivo", "Quote"], testo: ["L'ufficio commerciale ti propone stand e prezzo.", "Our sales office proposes a booth and a price."] },
  { titolo: ["Contratto", "Contract"], testo: ["Firma, acconto e saldo.", "Signature, deposit and balance."] },
  { titolo: ["In fiera", "At the fair"], testo: ["Le visite al tuo stand vengono registrate.", "Visits to your booth are recorded."] },
  { titolo: ["Dopo", "Afterwards"], testo: ["Guardi i risultati e valuti il rinnovo.", "Check the results and consider renewing."] }
];

const LATI = { sopra: "M10 10H90", destra: "M90 10V90", sotto: "M10 90H90", sinistra: "M10 10V90" };

/** Pianta vista dall'alto: linea piena = parete, tratteggio = lato aperto al pubblico. */
function Pianta({ chiusi }) {
  return (
    <svg className="pianta" viewBox="0 0 100 100" aria-hidden="true">
      <rect x="10" y="10" width="80" height="80" className="pianta-area" />
      {Object.entries(LATI).map(([lato, d]) => (
        <path key={lato} d={d} className={chiusi.includes(lato) ? "pianta-parete" : "pianta-aperto"} />
      ))}
    </svg>
  );
}

function Numero({ valore, testo }) {
  const t = useTesto();
  const lingua = useLingua();
  const [ref, visibile] = useVisibile(0.5);
  const mostrato = useContatore(valore, visibile);
  const scritto = (n) => n.toLocaleString(luogo(lingua), { useGrouping: "always" });
  return (
    <div ref={ref}>
      <span className="numero" aria-label={scritto(valore)}>{scritto(mostrato)}</span>
      <p>{t(...testo)}</p>
    </div>
  );
}

function Azioni() {
  const t = useTesto();
  return (
    <div className="azioni">
      <a className="bottone" href="#/contatti?per=stand">{t("Richiedi uno stand", "Request a booth")}</a>
      <a className="bottone vuoto" href="../exhibitor-portal/">{t("Entra nell'area espositori", "Enter the exhibitor area")}</a>
    </div>
  );
}

export default function Espositori() {
  const t = useTesto();
  return (
    <>
      <section className="esp-eroe">
        <img src="foto/espositori.jpg" alt={t("Visitatori a uno stand di videogiochi", "Visitors at a video game booth")} width="1600" height="1067" />
        <div className="contenitore esp-eroe-testo">
          <p className="occhiello">{t("Per le aziende", "For companies")}</p>
          <h1>{t("Porta il tuo stand ad ARCADE Milano", "Bring your booth to ARCADE Milano")}</h1>
          <p className="sotto">{t("Tre giorni, tre padiglioni e un pubblico che viene per provare, giocare e scoprire.", "Three days, three halls and an audience that comes to try, play and discover.")}</p>
          <Azioni />
        </div>
        <p className="credito contenitore">
          {t("Foto di repertorio", "Stock photo")} · Aaron Douglas / <a href="https://unsplash.com/photos/people-browsing-merchandise-at-an-indoor-convention-or-market-stall-ppIDJ8D_DRk" target="_blank" rel="noreferrer">Unsplash</a>
        </p>
      </section>

      <section className="esp-numeri" aria-label={t("La fiera in numeri", "The fair in numbers")}>
        <div className="contenitore">
          {NUMERI.map((n) => <Numero key={n.testo[0]} {...n} />)}
        </div>
      </section>

      <section className="sezione" aria-labelledby="t-vantaggi">
        <div className="contenitore">
          <p className="occhiello">{t("Perché esserci", "Why join")}</p>
          <h2 id="t-vantaggi">{t("Cosa ottieni", "What you get")}</h2>
          <div className="griglia">
            {VANTAGGI.map((v, i) => (
              <Rivela key={v.titolo[0]} ritardo={i * 140}>
                <Scheda colore={v.colore}><h3>{t(...v.titolo)}</h3><p>{t(...v.testo)}</p></Scheda>
              </Rivela>
            ))}
          </div>
        </div>
      </section>

      <section className="sezione" aria-labelledby="t-stand">
        <div className="contenitore">
          <p className="occhiello">{t("Gli spazi", "The spaces")}</p>
          <h2 id="t-stand">{t("Quattro tipi di stand", "Four booth types")}</h2>
          <p className="sotto">{t("Linea piena: parete. Linea tratteggiata: lato aperto al pubblico.", "Solid line: wall. Dashed line: side open to the public.")}</p>
          <div className="stand-tipi">
            {STAND.map((s, i) => (
              <Rivela key={s.nome[0]} ritardo={i * 100}>
                <article className="stand-tipo">
                  <Pianta chiusi={s.chiusi} />
                  <h3>{t(...s.nome)}</h3>
                  <p>{t(...s.testo)}</p>
                </article>
              </Rivela>
            ))}
          </div>
        </div>
      </section>

      <section className="sezione" aria-labelledby="t-tappe">
        <div className="contenitore">
          <p className="occhiello">{t("Come funziona", "How it works")}</p>
          <h2 id="t-tappe">{t("Dalla richiesta al rinnovo", "From request to renewal")}</h2>
          <ol className="tappe">
            {TAPPE.map((tappa) => (
              <li key={tappa.titolo[0]}><h3>{t(...tappa.titolo)}</h3><p>{t(...tappa.testo)}</p></li>
            ))}
          </ol>
          <Azioni />
        </div>
      </section>
    </>
  );
}
