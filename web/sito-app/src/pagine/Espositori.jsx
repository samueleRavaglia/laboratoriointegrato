// La vetrina per le aziende. Il modulo di richiesta sta nella pagina Contatti;
// i dati veri del proprio stand stanno nell'area espositori (web/exhibitor-portal), con accesso.
import Rivela from "../componenti/Rivela.jsx";
import Scheda from "../componenti/Scheda.jsx";
import { useContatore, useVisibile } from "../effetti.js";

// 2025: dati del database (docs/weekly-status). 130 stand per il 2026: dal brief della fiera.
const NUMERI = [
  { valore: 110, testo: "espositori nel 2025" },
  { valore: 54599, testo: "presenze nel 2025" },
  { valore: 130, testo: "stand nel 2026" }
];

// Quello che l'area espositori fa davvero (web/exhibitor-portal).
const VANTAGGI = [
  { titolo: "Visite allo stand", testo: "Le vedi ora per ora nell'area espositori.", colore: "var(--ciano)" },
  { titolo: "Confronto anonimo", testo: "Le tue visite accanto alla media del padiglione, senza nomi degli altri.", colore: "var(--arancio)" },
  { titolo: "Contatti con consenso", testo: "Si usano solo i contatti di adulti che hanno dato il consenso.", colore: "var(--viola)" }
];

// Le posizioni degli stand dei dati del progetto. "chiusi" = lati con la parete (sopra, destra, sotto, sinistra).
const STAND = [
  { nome: "Linea", testo: "Un lato aperto sul corridoio.", chiusi: ["sopra", "destra", "sinistra"] },
  { nome: "Angolo", testo: "Due lati aperti, all'incrocio.", chiusi: ["sopra", "sinistra"] },
  { nome: "Penisola", testo: "Tre lati aperti.", chiusi: ["sopra"] },
  { nome: "Isola", testo: "Quattro lati aperti: si entra da ovunque.", chiusi: [] }
];

const TAPPE = [
  { titolo: "Richiesta", testo: "Ci dici chi sei e che spazio ti serve." },
  { titolo: "Preventivo", testo: "L'ufficio commerciale ti propone stand e prezzo." },
  { titolo: "Contratto", testo: "Firma, acconto e saldo." },
  { titolo: "In fiera", testo: "Le visite al tuo stand vengono registrate." },
  { titolo: "Dopo", testo: "Guardi i risultati e valuti il rinnovo." }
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
  const [ref, visibile] = useVisibile(0.5);
  const mostrato = useContatore(valore, visibile);
  const scritto = (n) => n.toLocaleString("it-IT", { useGrouping: "always" });
  return (
    <div ref={ref}>
      <span className="numero" aria-label={scritto(valore)}>{scritto(mostrato)}</span>
      <p>{testo}</p>
    </div>
  );
}

function Azioni() {
  return (
    <div className="azioni">
      <a className="bottone" href="#/contatti?per=stand">Richiedi uno stand</a>
      <a className="bottone vuoto" href="../exhibitor-portal/">Entra nell'area espositori</a>
    </div>
  );
}

export default function Espositori() {
  return (
    <>
      <section className="esp-eroe">
        <img src="foto/espositori.jpg" alt="Visitatori a uno stand di videogiochi" width="1600" height="1067" />
        <div className="contenitore esp-eroe-testo">
          <p className="occhiello">Per le aziende</p>
          <h1>Porta il tuo stand ad ARCADE Milano</h1>
          <p className="sotto">Tre giorni, tre padiglioni e un pubblico che viene per provare, giocare e scoprire.</p>
          <Azioni />
        </div>
        <p className="credito contenitore">
          Foto di repertorio · Aaron Douglas / <a href="https://unsplash.com/photos/people-browsing-merchandise-at-an-indoor-convention-or-market-stall-ppIDJ8D_DRk" target="_blank" rel="noreferrer">Unsplash</a>
        </p>
      </section>

      <section className="esp-numeri" aria-label="La fiera in numeri">
        <div className="contenitore">
          {NUMERI.map((n) => <Numero key={n.testo} {...n} />)}
        </div>
      </section>

      <section className="sezione" aria-labelledby="t-vantaggi">
        <div className="contenitore">
          <p className="occhiello">Perché esserci</p>
          <h2 id="t-vantaggi">Cosa ottieni</h2>
          <div className="griglia">
            {VANTAGGI.map((v, i) => (
              <Rivela key={v.titolo} ritardo={i * 140}>
                <Scheda colore={v.colore}><h3>{v.titolo}</h3><p>{v.testo}</p></Scheda>
              </Rivela>
            ))}
          </div>
        </div>
      </section>

      <section className="sezione" aria-labelledby="t-stand">
        <div className="contenitore">
          <p className="occhiello">Gli spazi</p>
          <h2 id="t-stand">Quattro tipi di stand</h2>
          <p className="sotto">Linea piena: parete. Linea tratteggiata: lato aperto al pubblico.</p>
          <div className="stand-tipi">
            {STAND.map((s, i) => (
              <Rivela key={s.nome} ritardo={i * 100}>
                <article className="stand-tipo">
                  <Pianta chiusi={s.chiusi} />
                  <h3>{s.nome}</h3>
                  <p>{s.testo}</p>
                </article>
              </Rivela>
            ))}
          </div>
        </div>
      </section>

      <section className="sezione" aria-labelledby="t-tappe">
        <div className="contenitore">
          <p className="occhiello">Come funziona</p>
          <h2 id="t-tappe">Dalla richiesta al rinnovo</h2>
          <ol className="tappe">
            {TAPPE.map((t) => (
              <li key={t.titolo}><h3>{t.titolo}</h3><p>{t.testo}</p></li>
            ))}
          </ol>
          <Azioni />
        </div>
      </section>
    </>
  );
}
