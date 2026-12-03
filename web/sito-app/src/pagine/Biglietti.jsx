// Biglietteria dimostrativa: tutto avviene nel browser. Nessuna chiamata all'API, nessun pagamento,
// nessuna email, niente salvato. React mostra il testo dell'utente come testo, mai come HTML.
import { useEffect, useRef, useState } from "react";
import Coriandoli from "../componenti/Coriandoli.jsx";
import { DisegnoJoypad } from "../componenti/Joypad.jsx";
import RiflessoCard from "../componenti/RiflessoCard.jsx";
import { ATTIVITA } from "../dati.js";
import { useContatore } from "../effetti.js";
import { MARGINE, percorso } from "../qr.js";

// Tipi e nomi 2026 da data/reference/tipi_biglietto.csv (gli stessi di core.tipo_biglietto nel database);
// prezzo pieno 2025 dai biglietti venduti: da confermare per il 2026.
// Manca STAMPA (Accredito stampa, 0 €): è un accredito, non si compra.
const TIPI = [
  { codice: "INTERO", sfondo: "1 DAY", nome: "Giornaliero intero", nota: "Un giorno, una persona.", prezzo: 22, giorni: 1, colore: "#fe7a45" },
  { codice: "ABB3", sfondo: "3 DAYS", nome: "Abbonamento 3 giorni", nota: "Tutta la fiera, una persona.", prezzo: 49, giorni: 3, colore: "#9b87f5" },
  { codice: "VIP", sfondo: "VIP", nome: "VIP Experience", nota: "Un giorno, una persona.", prezzo: 89, giorni: 1, colore: "#ff5fa2" },
  { codice: "BUSINESS", sfondo: "BIZ", nome: "Business Day (venerdì mattina)", nota: "Solo venerdì mattina, una persona.", prezzo: 35, giorni: 1, giornoFisso: "2026-12-18", colore: "#6ea8fe" },
  { codice: "FAMILY", sfondo: "FAMILY", nome: "Family 2 adulti + 2 ragazzi", nota: "Un giorno, 4 persone.", prezzo: 60, giorni: 1, colore: "#4fd0e6" },
  { codice: "RIDOTTO", sfondo: "JUNIOR", nome: "Giornaliero ridotto 8-14 anni", nota: "Un giorno, una persona.", prezzo: 16, giorni: 1, colore: "#ffd166" },
  { codice: "U8", sfondo: "FREE", nome: "Gratuito under 8", nota: "Un giorno, bambini sotto gli 8 anni.", prezzo: 0, giorni: 1, colore: "#7ee2a8" }
];
const GIORNI = [
  { iso: "2026-12-18", breve: "Venerdì 18", lungo: "venerdì 18 dicembre 2026" },
  { iso: "2026-12-19", breve: "Sabato 19", lungo: "sabato 19 dicembre 2026" },
  { iso: "2026-12-20", breve: "Domenica 20", lungo: "domenica 20 dicembre 2026" }
];
const MASSIMO = 10;
const prezzoDi = (codice) => TIPI.find((t) => t.codice === codice).prezzo;
// Quanto si risparmia rispetto ai biglietti singoli: si calcola dai prezzi qui sopra.
const RISPARMI = {
  ABB3: { euro: 3 * prezzoDi("INTERO") - prezzoDi("ABB3"), su: "3 giornalieri" },
  FAMILY: { euro: 2 * prezzoDi("INTERO") + 2 * prezzoDi("RIDOTTO") - prezzoDi("FAMILY"), su: "2 interi + 2 ridotti" }
};
const euro = (n) => n.toLocaleString("it-IT") + " €";

// Codice casuale con il prefisso DEMO: non assomiglia ai codici veri letti dai tornelli (T25…, T26…).
function nuovoCodice() {
  const lettere = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  const casuali = crypto.getRandomValues(new Uint8Array(6));
  return "DEMO-26-" + Array.from(casuali, (n) => lettere[n % lettere.length]).join("");
}

function CodiceQR({ testo, etichetta }) {
  const lato = 29 + MARGINE * 2;
  return (
    <svg className="qr" viewBox={`0 0 ${lato} ${lato}`} shapeRendering="crispEdges" role="img" aria-label={etichetta}>
      <rect width={lato} height={lato} fill="#fff" />
      <path d={percorso(testo)} fill="#000" />
    </svg>
  );
}

/** Finto codice a barre decorativo: le larghezze dipendono dalle lettere del testo (non si legge con uno scanner). */
function Barre({ testo }) {
  const larghezze = Array.from({ length: 40 }, (_, i) => 1 + ((testo.charCodeAt(i % testo.length) * (i + 3)) % 4));
  return (
    <div className="pass-barre" aria-hidden="true">
      {larghezze.map((l, i) => <i key={i} style={{ flexGrow: l }} />)}
    </div>
  );
}

/** La card con cui si sceglie un tipo di biglietto: sopra il biglietto, sotto (la parte "da strappare") prezzo e tasti. */
function PassScelta({ tipo, quanti, cambia }) {
  const risparmio = RISPARMI[tipo.codice];
  return (
    <RiflessoCard colore={tipo.colore} className={"pass" + (quanti ? " scelta" : "")}>
      <span className="pass-sfondo" aria-hidden="true">{tipo.sfondo}</span>
      <div className="pass-testa">
        <span className="pass-distintivo"><DisegnoJoypad />{tipo.codice}</span>
        <span className="pass-stato"><span className="pass-punto" aria-hidden="true" />{tipo.giorni === 3 ? "3 giorni" : tipo.giornoFisso ? "venerdì" : "1 giorno"}</span>
      </div>
      <div className="pass-centro"><DisegnoJoypad /></div>
      <div className="pass-titolo">
        <h3>{tipo.nome}</h3>
        <p className="pass-nota">{tipo.nota}</p>
        {/* la riga c'è sempre, così le cinque card restano allineate */}
        <p className="pass-risparmio">{risparmio && <b>−{euro(risparmio.euro)} su {risparmio.su}</b>}</p>
      </div>
      <div className="pass-piede">
        <div className="pass-riga">
          <div>
            <span className="pass-etichetta">Prezzo</span>
            <span className="pass-valore">{tipo.prezzo === 0 ? "Gratis" : euro(tipo.prezzo)}</span>
          </div>
          <div className="quantita">
            <button type="button" aria-label={"Togli un biglietto: " + tipo.nome} onClick={() => cambia(tipo.codice, -1)}>−</button>
            <output key={quanti} className="salto">{quanti}</output>
            <button type="button" aria-label={"Aggiungi un biglietto: " + tipo.nome} onClick={() => cambia(tipo.codice, 1)}>+</button>
          </div>
        </div>
        <Barre testo={tipo.codice + tipo.nome} />
      </div>
    </RiflessoCard>
  );
}

/** Il biglietto emesso: stessa forma, con il QR su fondo bianco perché si possa leggere. */
function Biglietto({ biglietto, indice }) {
  return (
    <div className="pass-emesso" style={{ animationDelay: Math.min(indice, 8) * 160 + "ms" }}>
      <RiflessoCard colore={biglietto.colore} className="pass">
        <div className="pass-testa">
          <span className="pass-distintivo"><DisegnoJoypad />ARCADE Milano</span>
          <span className="pass-stato"><span className="pass-punto" aria-hidden="true" />Demo</span>
        </div>
        <div className="pass-centro">
          <div className="pass-qr">
            <CodiceQR testo={biglietto.contenuto} etichetta={"Codice QR del biglietto " + biglietto.codice} />
          </div>
        </div>
        <div className="pass-titolo">
          <h3>{biglietto.nome}</h3>
          <p className="pass-nota">{biglietto.quando}</p>
        </div>
        <div className="pass-piede">
          <div>
            <span className="pass-etichetta">Codice</span>
            <span className="pass-codice">{biglietto.codice}</span>
          </div>
          <Barre testo={biglietto.codice} />
          <span className="pass-demo">Non valido per l'ingresso</span>
        </div>
      </RiflessoCard>
    </div>
  );
}

export default function Biglietti() {
  const [quantita, setQuantita] = useState(() => Object.fromEntries(TIPI.map((t) => [t.codice, 0])));
  const [giorno, setGiorno] = useState(GIORNI[0].iso);
  const [nome, setNome] = useState("");
  const [email, setEmail] = useState("");
  const [errore, setErrore] = useState("");
  const [fase, setFase] = useState("scelta"); // scelta → pagamento → fatto
  const [emessi, setEmessi] = useState([]);
  // Da quale evento si arriva. Si accetta solo un nome presente nell'elenco: il testo dell'indirizzo non si mostra.
  const [interesse] = useState(() => {
    const per = new URLSearchParams(window.location.hash.split("?")[1]).get("per");
    return ATTIVITA.find((a) => a.foto === per);
  });
  const titolo = useRef(null);
  const attesa = useRef(0);

  const pezzi = TIPI.reduce((s, t) => s + quantita[t.codice], 0);
  const totale = TIPI.reduce((s, t) => s + t.prezzo * quantita[t.codice], 0);
  const totaleMostrato = useContatore(totale, true, 400);

  useEffect(() => () => clearTimeout(attesa.current), []);
  useEffect(() => {
    if (fase === "fatto") {
      window.scrollTo(0, 0);
      titolo.current?.focus();
    }
  }, [fase]);

  function cambia(codice, passo) {
    setQuantita((q) => ({ ...q, [codice]: Math.min(MASSIMO, Math.max(0, q[codice] + passo)) }));
    setErrore("");
  }

  function paga(evento) {
    evento.preventDefault(); // niente invio: la pagina fa tutto da sola
    if (pezzi === 0) {
      setErrore("Scegli almeno un biglietto.");
      return;
    }
    const nuovi = [];
    for (const tipo of TIPI) {
      // il giorno scelto, tranne per i tipi che valgono solo in un giorno preciso
      const valido = GIORNI.find((g) => g.iso === (tipo.giornoFisso ?? giorno));
      for (let i = 0; i < quantita[tipo.codice]; i++) {
        const codice = nuovoCodice();
        nuovi.push({
          codice,
          nome: tipo.nome,
          colore: tipo.colore,
          quando: tipo.giorni === 3 ? "18–20 dicembre 2026" : valido.lungo + (tipo.giornoFisso ? ", mattina" : ""),
          // Nel QR: codice, tipo e giorno (al massimo 42 caratteri, il limite di qr.js).
          contenuto: codice + " " + tipo.codice + " " + (tipo.giorni === 3 ? "18-20/12" : valido.iso.slice(8) + "/12")
        });
      }
    }
    setEmessi(nuovi);
    setFase("pagamento");
    attesa.current = setTimeout(() => setFase("fatto"), 1400); // solo scena: non si paga nulla
  }

  if (fase === "fatto") {
    return (
      <section className="sezione">
        <Coriandoli />
        <div className="contenitore pila">
          <div>
            <p className="occhiello">Pagamento simulato riuscito</p>
            <h1 ref={titolo} tabIndex={-1}>Ecco i tuoi biglietti</h1>
            <p className="sotto">Nessun addebito e nessuna email inviata: sotto vedi l'anteprima del messaggio che riceveresti.</p>
          </div>
          <div className="passi">
            {emessi.map((b, i) => <Biglietto key={b.codice} biglietto={b} indice={i} />)}
          </div>
          <div className="mail non-stampare">
            <p className="etichetta">Anteprima della mail (non inviata)</p>
            <dl>
              <dt>A</dt><dd>{email}</dd>
              <dt>Oggetto</dt><dd>I tuoi biglietti per ARCADE Milano 2026</dd>
            </dl>
            <p>
              Ciao {nome.trim()}, ecco i codici dei tuoi biglietti: {emessi.map((b) => b.codice).join(", ")}.
              Totale {euro(totale)} (simulato). Mostra il QR all'ingresso.
            </p>
          </div>
          <div className="azioni non-stampare senza-margine">
            <button type="button" className="bottone" onClick={() => window.print()}>Stampa o salva in PDF</button>
            <button type="button" className="bottone vuoto" onClick={() => window.location.reload()}>Nuovo acquisto</button>
          </div>
        </div>
      </section>
    );
  }

  return (
    <section className="sezione">
      <div className="contenitore">
        <p className="occhiello">18–20 dicembre 2026</p>
        <h1>Biglietti</h1>
        <p className="sotto">Scegli, lascia nome ed email e ricevi il codice QR. I prezzi sono indicativi: sono quelli del 2025.</p>
        <p className="avviso">Acquisto simulato: non viene chiesta nessuna carta, non si paga nulla e il biglietto non vale per l'ingresso.</p>
        {interesse && (
          <p className="interesse">
            Ti interessa: <b>{interesse.titolo}</b> (padiglione {interesse.padiglione}). Il biglietto è quello d'ingresso alla fiera:
            non ci sono biglietti separati per le singole attività.
          </p>
        )}

        <form className="pila modulo" onSubmit={paga}>
          <div className="passi">
            {TIPI.map((t) => <PassScelta key={t.codice} tipo={t} quanti={quantita[t.codice]} cambia={cambia} />)}
          </div>
          <p className="pass-fuori">Esiste anche l'Accredito stampa (gratuito), che non si compra da qui.</p>

          <fieldset>
            <legend>Giorno (non vale per l'abbonamento e per il Business Day)</legend>
            <div className="scelte">
              {GIORNI.map((g) => (
                <label key={g.iso}>
                  <input type="radio" name="giorno" value={g.iso} checked={giorno === g.iso} onChange={() => setGiorno(g.iso)} /> {g.breve}
                </label>
              ))}
            </div>
          </fieldset>

          <fieldset className="pila">
            <legend>I tuoi dati</legend>
            <div className="campi">
              <div className="campo">
                <label htmlFor="nome">Nome e cognome</label>
                <input id="nome" value={nome} onChange={(e) => setNome(e.target.value)} autoComplete="name" required maxLength={80} />
              </div>
              <div className="campo">
                <label htmlFor="email">Email</label>
                <input id="email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} autoComplete="email" required maxLength={120} />
              </div>
            </div>
            <label className="spunta"><input type="checkbox" required /> Ho almeno 18 anni.</label>
            <label className="spunta"><input type="checkbox" required /> Ho capito che è una dimostrazione: i dati restano in questa pagina e si perdono chiudendola.</label>
          </fieldset>

          <p className="errore" role="alert">{errore}</p>
          <div className="totale">
            <div>
              <span className="numero" aria-label={euro(totale)}>{euro(totaleMostrato)}</span>
              <p>{pezzi === 0 ? "Nessun biglietto scelto" : pezzi === 1 ? "1 biglietto" : pezzi + " biglietti"}</p>
            </div>
            <button type="submit" className="bottone" disabled={fase === "pagamento"}>
              {fase === "pagamento" ? <><span className="giro" aria-hidden="true" /> Pagamento simulato…</> : "Paga (simulato)"}
            </button>
          </div>
        </form>
      </div>
    </section>
  );
}
