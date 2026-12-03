// Biglietteria con acquisto simulato: tutto avviene nel browser. Nessuna chiamata all'API, nessun pagamento,
// nessuna email, niente salvato. React mostra il testo dell'utente come testo, mai come HTML.
import { useEffect, useRef, useState } from "react";
import Coriandoli from "../componenti/Coriandoli.jsx";
import { DisegnoJoypad } from "../componenti/Joypad.jsx";
import RiflessoCard from "../componenti/RiflessoCard.jsx";
import Tagliando from "../componenti/Tagliando.jsx";
import { ATTIVITA } from "../dati.js";
import { IMMAGINE } from "../immagini.js";
import { useContatore } from "../effetti.js";

// Tipi e nomi 2026 da data/reference/tipi_biglietto.csv (gli stessi di core.tipo_biglietto nel database);
// prezzo pieno 2025 dai biglietti venduti: da confermare per il 2026.
// L'ottavo tipo, STAMPA (Accredito stampa, 0 €), non si compra: ha una card a parte che porta ai Contatti.
const TIPI = [
  { codice: "INTERO", sfondo: "1 DAY", nome: "Giornaliero intero", nota: "Un giorno, una persona.", prezzo: 22, giorni: 1, colore: "#fe7a45" },
  { codice: "ABB3", sfondo: "3 DAYS", nome: "Abbonamento 3 giorni", nota: "Tutta la fiera, una persona.", prezzo: 49, giorni: 3, colore: "#9b87f5" },
  { codice: "VIP", sfondo: "VIP", nome: "VIP Experience", nota: "Un giorno, una persona.", prezzo: 89, giorni: 1, colore: "#ff5fa2" },
  { codice: "BUSINESS", sfondo: "BIZ", nome: "Business Day (venerdì mattina)", nota: "Solo venerdì mattina, una persona.", prezzo: 35, giorni: 1, giornoFisso: "2026-12-18", colore: "#6ea8fe" },
  { codice: "FAMILY", sfondo: "FAMILY", nome: "Family 2 adulti + 2 ragazzi", nota: "Un giorno, 4 persone.", prezzo: 60, giorni: 1, colore: "#4fd0e6" },
  { codice: "RIDOTTO", sfondo: "JUNIOR", nome: "Giornaliero ridotto 8-14 anni", nota: "Un giorno, una persona.", prezzo: 16, giorni: 1, colore: "#ffd166" },
  { codice: "U8", sfondo: "FREE", nome: "Gratuito under 8", nota: "Un giorno, bambini sotto gli 8 anni.", prezzo: 0, giorni: 1, colore: "#7ee2a8" }
];
// Cosa si scrive accanto al nome sul biglietto. Per Ridotto e Under 8 il nome è dell'adulto che accompagna:
// non si raccolgono nomi di minori.
const RUOLI = { FAMILY: "Intestatario", RIDOTTO: "Adulto accompagnatore", U8: "Adulto accompagnatore" };
const ruoloDi = (codice) => RUOLI[codice] ?? "Intestatario";
const MINORI = ["RIDOTTO", "U8"]; // lì il nome è quello dell'adulto che accompagna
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

// Codice casuale con il prefisso AM26: non assomiglia ai codici veri letti dai tornelli (T25…, T26…).
function nuovoCodice() {
  const lettere = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  const casuali = crypto.getRandomValues(new Uint8Array(6));
  return "AM26-" + Array.from(casuali, (n) => lettere[n % lettere.length]).join("");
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
        <span className="pass-marchio"><DisegnoJoypad />{tipo.codice}</span>
        <span className="pass-durata">{tipo.giorni === 3 ? "3 giorni" : tipo.giornoFisso ? "venerdì" : "1 giorno"}</span>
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

/** L'ottava categoria: l'accredito stampa non si compra, si chiede dalla pagina Contatti. */
function PassStampa() {
  return (
    <RiflessoCard colore="#c9d1e3" className="pass">
      <div className="pass-testa">
        <span className="pass-marchio"><DisegnoJoypad />STAMPA</span>
        <span className="pass-durata">su richiesta</span>
      </div>
      <div className="pass-centro"><img className="pass-foto" src={IMMAGINE.STAMPA} alt="Un microfono su un'asta, sfondo scuro" /></div>
      <div className="pass-titolo">
        <h3>Accredito stampa</h3>
        <p className="pass-nota">Riservato ai giornalisti accreditati.</p>
        <p className="pass-risparmio" />
      </div>
      <div className="pass-piede">
        {/* niente prezzo: l'accredito si chiede, non si compra */}
        <div className="pass-riga pass-riga-centro">
          <a className="bottone vuoto pass-richiedi" href="#/contatti?per=stampa">Richiedi</a>
        </div>
        <Barre testo="STAMPAAccredito" />
      </div>
    </RiflessoCard>
  );
}

export default function Biglietti() {
  const [quantita, setQuantita] = useState(() => Object.fromEntries(TIPI.map((t) => [t.codice, 0])));
  const [giorno, setGiorno] = useState(GIORNI[0].iso);
  const [nome, setNome] = useState("");
  const [email, setEmail] = useState("");
  const [intestatari, setIntestatari] = useState({}); // chiave "TIPO-numero" → nome scritto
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
  // un elemento per ogni biglietto scelto; la chiave resta uguale, così il nome scritto non si perde
  const scelti = TIPI.flatMap((tipo) =>
    Array.from({ length: quantita[tipo.codice] }, (_, i) => ({ tipo, numero: i + 1, chiave: tipo.codice + "-" + i })));
  // Per non far scrivere due volte lo stesso nome: il primo biglietto da adulto e quelli dei minori
  // prendono il nome di chi compra, finché non lo si cambia.
  const primoAdulto = scelti.find((s) => !MINORI.includes(s.tipo.codice))?.chiave;
  const diChiCompra = (s) => s.chiave === primoAdulto || MINORI.includes(s.tipo.codice);
  const nomeSu = (s) => intestatari[s.chiave] ?? (diChiCompra(s) ? nome : "");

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
    if (scelti.some((s) => !nomeSu(s).trim())) {
      setErrore("Scrivi un nome per ogni biglietto.");
      return;
    }
    const nuovi = scelti.map((scelto) => {
      const { tipo } = scelto;
      // il giorno scelto, tranne per i tipi che valgono solo in un giorno preciso
      const valido = GIORNI.find((g) => g.iso === (tipo.giornoFisso ?? giorno));
      const codice = nuovoCodice();
      return {
        codice,
        tipo: tipo.codice,
        nome: tipo.nome,
        colore: tipo.colore,
        ruolo: ruoloDi(tipo.codice),
        intestatario: nomeSu(scelto).trim(),
        quando: tipo.giorni === 3 ? "18–20 dicembre 2026" : valido.lungo + (tipo.giornoFisso ? ", mattina" : ""),
        // Nel QR: codice, tipo e giorno, mai il nome (al massimo 42 caratteri, il limite di qr.js).
        contenuto: codice + " " + tipo.codice + " " + (tipo.giorni === 3 ? "18-20/12" : valido.iso.slice(8) + "/12")
      };
    });
    setEmessi(nuovi);
    setFase("pagamento");
    attesa.current = setTimeout(() => setFase("fatto"), 1400); // solo scena: non si paga nulla
  }

  if (fase === "fatto") {
    return (
      <section className="sezione">
        <Coriandoli />
        <div className="contenitore pila">
          <div className="non-stampare">
            <p className="occhiello">Pagamento simulato riuscito</p>
            <h1 ref={titolo} tabIndex={-1}>Ecco i tuoi biglietti</h1>
            <p className="sotto">Nessun addebito e nessuna email inviata: sotto vedi l'anteprima del messaggio che riceveresti.</p>
          </div>
          <div className="tagliandi">
            {emessi.map((b, i) => <Tagliando key={b.codice} biglietto={b} indice={i} />)}
          </div>
          <div className="mail non-stampare">
            <p className="etichetta">Anteprima della mail (non inviata)</p>
            <dl>
              <dt>A</dt><dd>{email}</dd>
              <dt>Oggetto</dt><dd>I tuoi biglietti per ARCADE Milano 2026</dd>
            </dl>
            <p>
              Ciao {nome.trim()}, ecco i tuoi biglietti: {emessi.map((b) => b.codice + " (" + b.intestatario + ")").join(", ")}.
              Totale {euro(totale)}, pagamento simulato: questi biglietti non valgono per l'ingresso.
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
        <p className="sotto">Scegli, scrivi la tua email e i nomi, e ricevi i biglietti con il codice QR. I prezzi sono indicativi: sono quelli del 2025.</p>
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
            <PassStampa />
          </div>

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
                <label htmlFor="nome">Il tuo nome e cognome</label>
                <input id="nome" value={nome} onChange={(e) => setNome(e.target.value)} autoComplete="name" required maxLength={80} />
              </div>
              <div className="campo">
                <label htmlFor="email">Email</label>
                <input id="email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} autoComplete="email" required maxLength={120} />
              </div>
            </div>
          </fieldset>

          {scelti.length > 0 && (
            <fieldset className="pila">
              <legend>Un nome per ogni biglietto</legend>
              <p className="nota-nomi">Il tuo nome è già inserito dove serve: cambialo se un biglietto è per un'altra persona. Per Ridotto e Under 8 va l'adulto che accompagna.</p>
              <div className="campi">
                {scelti.map((s) => {
                  const { tipo, numero, chiave } = s;
                  return (
                    <div key={chiave} className="campo campo-nome" style={{ "--colore": tipo.colore }}>
                      <label htmlFor={"int-" + chiave}>{tipo.nome} · {numero}: {ruoloDi(tipo.codice).toLowerCase()}</label>
                      <input
                        id={"int-" + chiave}
                        value={nomeSu(s)}
                        onChange={(e) => { setIntestatari((prima) => ({ ...prima, [chiave]: e.target.value })); setErrore(""); }}
                        placeholder="Nome e cognome"
                        autoComplete="off"
                        required
                        maxLength={60}
                      />
                      {diChiCompra(s) && intestatari[chiave] === undefined && <span className="col-tuo-nome">Con il tuo nome: puoi cambiarlo.</span>}
                    </div>
                  );
                })}
              </div>
            </fieldset>
          )}

          <div className="pila">
            <label className="spunta"><input type="checkbox" required /> Ho almeno 18 anni.</label>
            <label className="spunta"><input type="checkbox" required /> Ho capito che l'acquisto è simulato: i dati restano in questa pagina e si perdono chiudendola.</label>
          </div>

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
