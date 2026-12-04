import Clessidra from "../componenti/Clessidra.jsx";
import Credito from "../componenti/Credito.jsx";
import Joypad from "../componenti/Joypad.jsx";
import Rivela from "../componenti/Rivela.jsx";
import Scheda from "../componenti/Scheda.jsx";
import { PADIGLIONI } from "../dati.js";
import { useContatore, useVisibile } from "../effetti.js";

// Edizione 2025: gli stessi numeri del database (docs/weekly-status).
const NUMERI = [
  {
    valore: 54599, testo: "presenze nei tre giorni",
    foto: "presenze", alt: "Folla tra i banchi di una fiera al chiuso",
    autore: "Aaron Douglas", pagina: "a-large-crowd-of-people-at-a-busy-indoor-convention-LStFhdDa7bc"
  },
  {
    valore: 42556, testo: "biglietti venduti",
    foto: "venduti", alt: "Persone in coda ai tornelli di ingresso di una fiera",
    autore: "Laura Heimann", pagina: "people-lining-up-gyLrgS00gvw"
  },
  {
    valore: 110, testo: "espositori",
    foto: "espositori", alt: "Visitatori a uno stand di videogiochi",
    autore: "Aaron Douglas", pagina: "people-browsing-merchandise-at-an-indoor-convention-or-market-stall-ppIDJ8D_DRk"
  }
];

const NASTRO = ["18–20 dicembre 2026", "Console & PC", "Esports", "Community", "Indie", "Retro", "Cosplay", "Milano"];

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
  const [ref, visibile] = useVisibile(0.4);
  const mostrato = useContatore(valore, visibile, 2200);
  const scritto = (n) => n.toLocaleString("it-IT", { useGrouping: "always" });
  return (
    <figure ref={ref} className={"numero-foto" + (visibile ? " acceso" : "")}>
      <div className="numero-riquadro">
        <img src={"foto/" + foto + ".jpg"} alt={alt} loading="lazy" />
        <div className="numero-scritta">
          <span className="numero" aria-label={scritto(valore)}>{scritto(mostrato)}</span>
          <p>{testo}</p>
        </div>
      </div>
      <Credito autore={autore} pagina={pagina} />
    </figure>
  );
}

export default function Home() {
  const giorni = giorniAllaFiera();
  return (
    <>
      <section className="eroe">
        {/* foto da torneo scurita dietro a titolo e joypad: è solo uno sfondo, quindi alt vuoto */}
        <img className="eroe-foto" src="foto/esports.jpg" alt="" width="1600" height="1067" />

        <div className="contenitore eroe-contenuto">
          <div className="eroe-testo">
            <p className="occhiello entra" style={{ animationDelay: "100ms" }}>La fiera del videogioco</p>
            <h1 className="wordmark" aria-label="ARCADE Milano">
              <Lettere parola="ARCADE" inizio={200} className="chiara" />
              <Lettere parola="Milano" inizio={650} className="arancio" />
            </h1>
            <p className="date entra" style={{ animationDelay: "1100ms" }}>18–20 dicembre 2026</p>
            {giorni > 0 && (
              <p className="conto entra" style={{ animationDelay: "1250ms" }}>
                <Clessidra /> <span>Mancano <b>{giorni}</b> giorni</span>
              </p>
            )}
            <p className="sotto entra" style={{ animationDelay: "1350ms" }}>
              Console e PC, esports e community, indie, retro e cosplay: tre giorni in tre padiglioni.
            </p>
            <div className="azioni entra" style={{ animationDelay: "1500ms" }}>
              <a className="bottone" href="#/biglietti">Compra il biglietto</a>
              <a className="bottone vuoto" href="#/espositori">Vuoi esporre?</a>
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
              {NASTRO.map((voce) => <span key={voce}>{voce}<i>★</i></span>)}
            </div>
          ))}
        </div>
      </div>

      <section className="sezione" aria-labelledby="t-padiglioni">
        <div className="contenitore">
          <Rivela>
            <p className="occhiello">Dove andare</p>
            <h2 id="t-padiglioni">I tre padiglioni</h2>
            <div className="azioni invito-mappa"><a className="bottone" href="#/mappa">Esplora la mappa 3D →</a></div>
          </Rivela>
          <div className="griglia">
            {Object.entries(PADIGLIONI).map(([sigla, p], i) => (
              <Rivela key={sigla} ritardo={i * 140}>
                <article className="stanza" style={{ "--colore": p.colore }}>
                  <figure>
                    <div className="stanza-foto"><img src={"foto/" + p.foto + ".jpg"} alt={p.alt} loading="lazy" /></div>
                    <Credito autore={p.autore} pagina={p.pagina} />
                  </figure>
                  <div className="stanza-testo">
                    <span className="padiglione">{sigla}</span>
                    <h3>{p.nome}</h3>
                    <p>{p.testo}</p>
                    <a href={"#/mappa?p=" + sigla} aria-label={"Guarda sulla mappa 3D: " + p.nome}>Guardalo in 3D →</a>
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
            <p className="occhiello">L'edizione 2025</p>
            <h2 id="t-numeri">I numeri della fiera</h2>
          </Rivela>
          <div className="griglia">
            {NUMERI.map((n) => <Numero key={n.foto} {...n} />)}
          </div>
        </div>
      </section>

      <section className="sezione" aria-labelledby="t-info">
        <div className="contenitore">
          <Rivela>
            <p className="occhiello">Prima di partire</p>
            <h2 id="t-info">Informazioni</h2>
          </Rivela>
          <div className="griglia">
            <Rivela><Scheda><h3>Quando</h3><p>Da venerdì 18 a domenica 20 dicembre 2026. Orari in via di conferma.</p></Scheda></Rivela>
            <Rivela ritardo={140}><Scheda><h3>Dove</h3><p>Milano. La sede sarà comunicata.</p></Scheda></Rivela>
            <Rivela ritardo={280}><Scheda><h3>Famiglie</h3><p>Sotto gli 8 anni l'ingresso è gratuito. Il Family vale per 2 adulti e 2 ragazzi.</p></Scheda></Rivela>
          </div>
        </div>
      </section>
    </>
  );
}
