// La pagina "La fiera": solo informazioni che il progetto ha davvero (brief e dati 2025).
// Quello che manca (sede, orari, programma, recapiti) è scritto "da comunicare": non va inventato.
import Rivela from "../componenti/Rivela.jsx";
import Scheda from "../componenti/Scheda.jsx";
import { PADIGLIONI } from "../dati.js";

const INFORMAZIONI = [
  { titolo: "Quando", testo: "Da venerdì 18 a domenica 20 dicembre 2026." },
  { titolo: "Dove", testo: "Milano. La sede sarà comunicata." },
  { titolo: "Orari", testo: "Da comunicare." },
  { titolo: "Contatti", testo: "Email e telefono ufficiali da comunicare." }
];

// Le risposte seguono i tipi di biglietto del database; i prezzi sono quelli del 2025.
const DOMANDE = [
  {
    domanda: "Quando si svolge ARCADE Milano?",
    risposta: "Tre giorni: venerdì 18, sabato 19 e domenica 20 dicembre 2026."
  },
  {
    domanda: "Dove si svolge?",
    risposta: "A Milano. La sede precisa sarà comunicata."
  },
  {
    domanda: "I bambini pagano il biglietto?",
    risposta: "Sotto gli 8 anni l'ingresso è gratuito. Dagli 8 ai 14 anni c'è il giornaliero ridotto (16 € nel 2025)."
  },
  {
    domanda: "Un biglietto vale per tutti i giorni?",
    risposta: "L'abbonamento vale per i tre giorni. Il Business Day vale solo il venerdì mattina. Gli altri biglietti valgono un giorno."
  },
  {
    domanda: "Cos'è il biglietto Family?",
    risposta: "Un biglietto giornaliero per 2 adulti e 2 ragazzi (60 € nel 2025)."
  },
  {
    domanda: "Posso comprare un biglietto vero da questo sito?",
    risposta: "No. L'acquisto è simulato: non si paga nulla e il codice non vale per l'ingresso."
  },
  {
    domanda: "Dov'è il programma degli eventi?",
    risposta: "Le attività sono nella pagina Eventi. Il programma con gli orari arriverà più avanti."
  }
];

export default function Fiera() {
  return (
    <>
      <section className="sezione">
        <div className="contenitore">
          <p className="occhiello">La fiera</p>
          <h1>Videogioco e cultura pop a Milano</h1>
          <p className="sotto">
            ARCADE Milano è il festival del videogioco e della cultura pop: tre giorni a fine dicembre, in tre padiglioni,
            tra console e PC, esports, community, giochi indipendenti, retro e cosplay.
          </p>

          <figure className="fiera-foto">
            <img src="foto/presenze.jpg" alt="Folla tra i banchi di una fiera al chiuso" width="1600" height="1067" />
            <figcaption className="credito">
              Foto di repertorio · Aaron Douglas / <a href="https://unsplash.com/photos/a-large-crowd-of-people-at-a-busy-indoor-convention-LStFhdDa7bc" target="_blank" rel="noreferrer">Unsplash</a>
            </figcaption>
          </figure>

          <div className="griglia">
            {Object.entries(PADIGLIONI).map(([sigla, p], i) => (
              <Rivela key={sigla} ritardo={i * 140}>
                <Scheda colore={p.colore}>
                  <span className="padiglione">{sigla}</span>
                  <h3>{p.nome}</h3>
                  <p>{p.testo}</p>
                </Scheda>
              </Rivela>
            ))}
          </div>
        </div>
      </section>

      <section className="sezione" aria-labelledby="t-informazioni">
        <div className="contenitore">
          <p className="occhiello">Prima di partire</p>
          <h2 id="t-informazioni">Informazioni</h2>
          <dl className="informazioni">
            {INFORMAZIONI.map((i) => (
              <div key={i.titolo}><dt>{i.titolo}</dt><dd>{i.testo}</dd></div>
            ))}
          </dl>
        </div>
      </section>

      <section className="sezione" aria-labelledby="t-domande">
        <div className="contenitore">
          <p className="occhiello">FAQ</p>
          <h2 id="t-domande">Domande frequenti</h2>
          {/* <details> apre e chiude da solo: funziona anche da tastiera senza codice */}
          <div className="domande">
            {DOMANDE.map((d) => (
              <details key={d.domanda}>
                <summary>{d.domanda}</summary>
                <p>{d.risposta}</p>
              </details>
            ))}
          </div>
          <div className="azioni">
            <a className="bottone" href="#/biglietti">Acquista biglietti</a>
            <a className="bottone vuoto" href="#/espositori">Vuoi esporre?</a>
          </div>
        </div>
      </section>
    </>
  );
}
