// La pagina "La fiera": solo informazioni che il progetto ha davvero (brief e dati 2025).
// Quello che manca (sede, orari, programma, recapiti) è scritto "da comunicare": non va inventato.
import Rivela from "../componenti/Rivela.jsx";
import Scheda from "../componenti/Scheda.jsx";
import { PADIGLIONI } from "../dati.js";
import { useTesto } from "../lingua.js";

const INFORMAZIONI = [
  { titolo: ["Quando", "When"], testo: ["Da venerdì 18 a domenica 20 dicembre 2026.", "Friday 18 to Sunday 20 December 2026."] },
  { titolo: ["Dove", "Where"], testo: ["Milano. La sede sarà comunicata.", "Milan. The venue will be announced."] },
  { titolo: ["Orari", "Opening hours"], testo: ["Da comunicare.", "To be announced."] },
  { titolo: ["Contatti", "Contact"], testo: ["Email e telefono ufficiali da comunicare.", "Official email and phone to be announced."] }
];

// Le risposte seguono i tipi di biglietto del database; i prezzi sono quelli del 2025.
const DOMANDE = [
  {
    domanda: ["Quando si svolge ARCADE Milano?", "When is ARCADE Milano?"],
    risposta: ["Tre giorni: venerdì 18, sabato 19 e domenica 20 dicembre 2026.", "Three days: Friday 18, Saturday 19 and Sunday 20 December 2026."]
  },
  {
    domanda: ["Dove si svolge?", "Where is it held?"],
    risposta: ["A Milano. La sede precisa sarà comunicata.", "In Milan. The exact venue will be announced."]
  },
  {
    domanda: ["I bambini pagano il biglietto?", "Do children pay?"],
    risposta: ["Sotto gli 8 anni l'ingresso è gratuito. Dagli 8 ai 14 anni c'è il giornaliero ridotto (16 € nel 2025).", "Entry is free under 8. Ages 8 to 14 have a reduced day ticket (€16 in 2025)."]
  },
  {
    domanda: ["Un biglietto vale per tutti i giorni?", "Is a ticket valid every day?"],
    risposta: ["L'abbonamento vale per i tre giorni. Il Business Day vale solo il venerdì mattina. Gli altri biglietti valgono un giorno.", "The 3-day pass covers all three days. The Business Day ticket is for Friday morning only. Other tickets are valid for one day."]
  },
  {
    domanda: ["Cos'è il biglietto Family?", "What is the Family ticket?"],
    risposta: ["Un biglietto giornaliero per 2 adulti e 2 ragazzi (60 € nel 2025).", "A day ticket for 2 adults and 2 children (€60 in 2025)."]
  },
  {
    domanda: ["Posso comprare un biglietto vero da questo sito?", "Can I buy a real ticket on this site?"],
    risposta: ["No. L'acquisto è simulato: non si paga nulla e il codice non vale per l'ingresso.", "No. The purchase is simulated: nothing is charged and the code is not valid for entry."]
  },
  {
    domanda: ["Dov'è il programma degli eventi?", "Where is the event programme?"],
    risposta: ["Le attività sono nella pagina Eventi. Il programma con gli orari arriverà più avanti.", "Activities are on the Events page. The timed programme will come later."]
  }
];

export default function Fiera() {
  const t = useTesto();
  return (
    <>
      <section className="sezione">
        <div className="contenitore">
          <p className="occhiello">{t("La fiera", "The fair")}</p>
          <h1>{t("Videogioco e cultura pop a Milano", "Video games and pop culture in Milan")}</h1>
          <p className="sotto">
            {t("ARCADE Milano è il festival del videogioco e della cultura pop: tre giorni a fine dicembre, in tre padiglioni, tra console e PC, esports, community, giochi indipendenti, retro e cosplay.", "ARCADE Milano is the festival of video games and pop culture: three days in late December, across three halls, with consoles and PC, esports, communities, indie games, retro and cosplay.")}
          </p>

          <figure className="fiera-foto">
            <img src="foto/presenze.jpg" alt={t("Folla tra i banchi di una fiera al chiuso", "Crowd among the booths of an indoor fair")} width="1600" height="1067" />
            <figcaption className="credito">
              {t("Foto di repertorio", "Stock photo")} · Aaron Douglas / <a href="https://unsplash.com/photos/a-large-crowd-of-people-at-a-busy-indoor-convention-LStFhdDa7bc" target="_blank" rel="noreferrer">Unsplash</a>
            </figcaption>
          </figure>

          <div className="griglia">
            {Object.entries(PADIGLIONI).map(([sigla, p], i) => (
              <Rivela key={sigla} ritardo={i * 140}>
                <Scheda colore={p.colore}>
                  <span className="padiglione">{sigla}</span>
                  <h3>{t(...p.nome)}</h3>
                  <p>{t(...p.testo)}</p>
                </Scheda>
              </Rivela>
            ))}
          </div>
        </div>
      </section>

      <section className="sezione" aria-labelledby="t-informazioni">
        <div className="contenitore">
          <p className="occhiello">{t("Prima di partire", "Before you go")}</p>
          <h2 id="t-informazioni">{t("Informazioni", "Information")}</h2>
          <dl className="informazioni">
            {INFORMAZIONI.map((i) => (
              <div key={i.titolo[0]}><dt>{t(...i.titolo)}</dt><dd>{t(...i.testo)}</dd></div>
            ))}
          </dl>
        </div>
      </section>

      <section className="sezione" aria-labelledby="t-domande">
        <div className="contenitore">
          <p className="occhiello">FAQ</p>
          <h2 id="t-domande">{t("Domande frequenti", "Frequently asked questions")}</h2>
          {/* <details> apre e chiude da solo: funziona anche da tastiera senza codice */}
          <div className="domande">
            {DOMANDE.map((d) => (
              <details key={d.domanda[0]}>
                <summary>{t(...d.domanda)}</summary>
                <p>{t(...d.risposta)}</p>
              </details>
            ))}
          </div>
          <div className="azioni">
            <a className="bottone" href="#/biglietti">{t("Acquista biglietti", "Buy tickets")}</a>
            <a className="bottone vuoto" href="#/espositori">{t("Vuoi esporre?", "Want to exhibit?")}</a>
          </div>
        </div>
      </section>
    </>
  );
}
