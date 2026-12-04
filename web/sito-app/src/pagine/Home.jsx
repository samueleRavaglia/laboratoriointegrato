import Clessidra from "../componenti/Clessidra.jsx";
import Credito from "../componenti/Credito.jsx";
import Joypad from "../componenti/Joypad.jsx";
import Rivela from "../componenti/Rivela.jsx";
import Scheda from "../componenti/Scheda.jsx";
import { PADIGLIONI } from "../dati.js";
import { luogo, useLingua, useTesto } from "../lingua.js";
import { useContatore, useVisibile } from "../effetti.js";

// Edizione 2025: gli stessi numeri del database (docs/weekly-status).
const NUMERI = [
  {
    valore: 54599, testo: ["presenze nei tre giorni", "visits over three days"],
    foto: "presenze", alt: ["Folla tra i banchi di una fiera al chiuso", "Crowd among the booths of an indoor fair"],
    autore: "Aaron Douglas", pagina: "a-large-crowd-of-people-at-a-busy-indoor-convention-LStFhdDa7bc"
  },
  {
    valore: 42556, testo: ["biglietti venduti", "tickets sold"],
    foto: "venduti", alt: ["Persone in coda ai tornelli di ingresso di una fiera", "People queuing at the entry turnstiles of a fair"],
    autore: "Laura Heimann", pagina: "people-lining-up-gyLrgS00gvw"
  },
  {
    valore: 110, testo: ["espositori", "exhibitors"],
    foto: "espositori", alt: ["Visitatori a uno stand di videogiochi", "Visitors at a video game booth"],
    autore: "Aaron Douglas", pagina: "people-browsing-merchandise-at-an-indoor-convention-or-market-stall-ppIDJ8D_DRk"
  }
];

const NASTRO = [["18–20 dicembre 2026", "18–20 December 2026"], "Console & PC", "Esports", "Community", "Indie", "Retro", "Cosplay", "Milano"];

function giorniAllaFiera() {
  const oggi = new Date();
  const inizio = new Date(2026, 11, 18);
  return Math.ceil((inizio - new Date(oggi.getFullYear(), oggi.getMonth(), oggi.getDate())) / 86400000);
}

/** Le lettere entrano una alla volta; per chi legge con la voce resta una parola sola (aria-label sul titolo). */
function Lettere({ parola, inizio, className }) {
  return (
    <span className={"parola " + className} aria-hidden="true">
      {[...parola].map((lettera, i) => (
        <span key={i} className="lettera" style={{ animationDelay: inizio + i * 70 + "ms" }}>{lettera}</span>
      ))}
    </span>
  );
}

/** Foto grande con il numero sopra: quando entra nello schermo il numero conta da zero. */
function Numero({ valore, testo, foto, alt, autore, pagina }) {
  const t = useTesto();
  const lingua = useLingua();
  const [ref, visibile] = useVisibile(0.4);
  const mostrato = useContatore(valore, visibile, 2200);
  const scritto = (n) => n.toLocaleString(luogo(lingua), { useGrouping: "always" });
  return (
    <figure ref={ref} className={"numero-foto" + (visibile ? " acceso" : "")}>
      <div className="numero-riquadro">
        <img src={"foto/" + foto + ".jpg"} alt={t(...alt)} loading="lazy" />
        <div className="numero-scritta">
          <span className="numero" aria-label={scritto(valore)}>{scritto(mostrato)}</span>
          <p>{t(...testo)}</p>
        </div>
      </div>
      <Credito autore={autore} pagina={pagina} />
    </figure>
  );
}

export default function Home() {
  const t = useTesto();
  const giorni = giorniAllaFiera();
  return (
    <>
      <section className="eroe">
        {/* foto da torneo scurita dietro a titolo e joypad: è solo uno sfondo, quindi alt vuoto */}
        <img className="eroe-foto" src="foto/esports.jpg" alt="" width="1600" height="1067" />

        <div className="contenitore eroe-contenuto">
          <div className="eroe-testo">
            <p className="occhiello entra" style={{ animationDelay: "100ms" }}>{t("La fiera del videogioco", "The video game fair")}</p>
            <h1 className="wordmark" aria-label="ARCADE Milano">
              <Lettere parola="ARCADE" inizio={200} className="chiara" />
              <Lettere parola="Milano" inizio={650} className="arancio" />
            </h1>
            <p className="date entra" style={{ animationDelay: "1100ms" }}>{t("18–20 dicembre 2026", "18–20 December 2026")}</p>
            {giorni > 0 && (
              <p className="conto entra" style={{ animationDelay: "1250ms" }}>
                <Clessidra /> <span>{t("Mancano ", "")}<b>{giorni}</b>{t(" giorni", " days to go")}</span>
              </p>
            )}
            <p className="sotto entra" style={{ animationDelay: "1350ms" }}>
              {t("Console e PC, esports e community, indie, retro e cosplay: tre giorni in tre padiglioni.", "Consoles and PC, esports and community, indie, retro and cosplay: three days in three halls.")}
            </p>
            <div className="azioni entra" style={{ animationDelay: "1500ms" }}>
              <a className="bottone" href="#/biglietti">{t("Compra il biglietto", "Buy a ticket")}</a>
              <a className="bottone vuoto" href="#/espositori">{t("Vuoi esporre?", "Want to exhibit?")}</a>
            </div>
          </div>
          <Joypad />
        </div>
      </section>

      {/* due copie uguali una dopo l'altra: lo scorrimento riparte senza salti */}
      <div className="nastro" aria-hidden="true">
        <div className="nastro-corsa">
          {[0, 1].map((copia) => (
            <div key={copia}>
              {NASTRO.map((voce, i) => <span key={i}>{Array.isArray(voce) ? t(...voce) : voce}<i>★</i></span>)}
            </div>
          ))}
        </div>
      </div>

      <section className="sezione" aria-labelledby="t-padiglioni">
        <div className="contenitore">
          <Rivela>
            <p className="occhiello">{t("Dove andare", "Where to go")}</p>
            <h2 id="t-padiglioni">{t("I tre padiglioni", "The three halls")}</h2>
            <div className="azioni invito-mappa"><a className="bottone" href="#/mappa">{t("Esplora la mappa 3D →", "Explore the 3D map →")}</a></div>
          </Rivela>
          <div className="griglia">
            {Object.entries(PADIGLIONI).map(([sigla, p], i) => (
              <Rivela key={sigla} ritardo={i * 140}>
                <article className="stanza" style={{ "--colore": p.colore }}>
                  <figure>
                    <div className="stanza-foto"><img src={"foto/" + p.foto + ".jpg"} alt={t(...p.alt)} loading="lazy" /></div>
                    <Credito autore={p.autore} pagina={p.pagina} />
                  </figure>
                  <div className="stanza-testo">
                    <span className="padiglione">{sigla}</span>
                    <h3>{t(...p.nome)}</h3>
                    <p>{t(...p.testo)}</p>
                    <a href={"#/mappa?p=" + sigla} aria-label={t("Guarda sulla mappa 3D: ", "View on the 3D map: ") + t(...p.nome)}>{t("Guardalo in 3D →", "See it in 3D →")}</a>
                  </div>
                </article>
              </Rivela>
            ))}
          </div>
        </div>
      </section>

      <section className="sezione" aria-labelledby="t-numeri">
        <div className="contenitore">
          <Rivela>
            <p className="occhiello">{t("L'edizione 2025", "The 2025 edition")}</p>
            <h2 id="t-numeri">{t("I numeri della fiera", "The fair in numbers")}</h2>
          </Rivela>
          <div className="griglia">
            {NUMERI.map((n) => <Numero key={n.foto} {...n} />)}
          </div>
        </div>
      </section>

      <section className="sezione" aria-labelledby="t-info">
        <div className="contenitore">
          <Rivela>
            <p className="occhiello">{t("Prima di partire", "Before you go")}</p>
            <h2 id="t-info">{t("Informazioni", "Information")}</h2>
          </Rivela>
          <div className="griglia">
            <Rivela><Scheda><h3>{t("Quando", "When")}</h3><p>{t("Da venerdì 18 a domenica 20 dicembre 2026. Orari in via di conferma.", "Friday 18 to Sunday 20 December 2026. Opening hours to be confirmed.")}</p></Scheda></Rivela>
            <Rivela ritardo={140}><Scheda><h3>{t("Dove", "Where")}</h3><p>{t("Milano. La sede sarà comunicata.", "Milan. The venue will be announced.")}</p></Scheda></Rivela>
            <Rivela ritardo={280}><Scheda><h3>{t("Famiglie", "Families")}</h3><p>{t("Sotto gli 8 anni l'ingresso è gratuito. Il Family vale per 2 adulti e 2 ragazzi.", "Free entry under 8. The Family ticket covers 2 adults and 2 children.")}</p></Scheda></Rivela>
          </div>
        </div>
      </section>
    </>
  );
}
