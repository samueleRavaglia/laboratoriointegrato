// Mini gioco "Snake" in stile sala giochi. Tutto nel browser: non salva e non invia nulla.
// La partita sta in un ref (cambia a ogni passo), React ridisegna solo punteggio e scritte.
import { useCallback, useEffect, useRef, useState } from "react";
import "./Snake.css";

const COLONNE = 24;
const RIGHE = 14;
const LATO = 40; // pixel di una casella sulla tela
const VERSI = { su: { x: 0, y: -1 }, giu: { x: 0, y: 1 }, sinistra: { x: -1, y: 0 }, destra: { x: 1, y: 0 } };
const TASTI = { ArrowUp: "su", ArrowDown: "giu", ArrowLeft: "sinistra", ArrowRight: "destra", w: "su", s: "giu", a: "sinistra", d: "destra" };
const COLORI_CIBO = ["#fe7a45", "#9b87f5", "#ffd166", "#7ee2a8"];

const uguali = (a, b) => a.x === b.x && a.y === b.y;

function nuovoCibo(serpente) {
  const libere = [];
  for (let x = 0; x < COLONNE; x++) {
    for (let y = 0; y < RIGHE; y++) {
      if (!serpente.some((p) => uguali(p, { x, y }))) libere.push({ x, y });
    }
  }
  return libere[Math.floor(Math.random() * libere.length)] ?? null;
}

function nuovaPartita() {
  const serpente = [{ x: 6, y: 7 }, { x: 5, y: 7 }, { x: 4, y: 7 }];
  return { serpente, verso: VERSI.destra, coda: [], cibo: nuovoCibo(serpente), punti: 0 };
}

/** Fa avanzare di una casella. Restituisce false se la partita è finita. */
function passo(p) {
  p.verso = p.coda.shift() ?? p.verso;
  const testa = { x: p.serpente[0].x + p.verso.x, y: p.serpente[0].y + p.verso.y };
  const mangia = uguali(testa, p.cibo);
  const corpo = mangia ? p.serpente : p.serpente.slice(0, -1); // se non mangia, la coda si sposta
  const fuori = testa.x < 0 || testa.y < 0 || testa.x >= COLONNE || testa.y >= RIGHE;
  if (fuori || corpo.some((pezzo) => uguali(pezzo, testa))) return false;
  p.serpente = [testa, ...corpo];
  if (mangia) {
    p.punti += 1;
    p.cibo = nuovoCibo(p.serpente);
  }
  return p.cibo !== null;
}

function disegna(tela, p) {
  const c = tela.getContext("2d");
  c.fillStyle = "#0b0f16";
  c.fillRect(0, 0, tela.width, tela.height);
  c.fillStyle = "rgba(79, 208, 230, .12)";
  for (let x = 0; x < COLONNE; x++) for (let y = 0; y < RIGHE; y++) c.fillRect(x * LATO + LATO / 2 - 1, y * LATO + LATO / 2 - 1, 3, 3);

  const casella = (q, colore, margine) => {
    c.fillStyle = colore;
    c.fillRect(q.x * LATO + margine, q.y * LATO + margine, LATO - margine * 2, LATO - margine * 2);
  };
  if (p.cibo) casella(p.cibo, COLORI_CIBO[p.punti % COLORI_CIBO.length], 8);
  p.serpente.forEach((pezzo, i) => casella(pezzo, i === 0 ? "#fe7a45" : "#4fd0e6", i === 0 ? 2 : 4));
}

export default function Snake() {
  const tela = useRef(null);
  const zona = useRef(null);
  const partita = useRef(nuovaPartita());
  const [fase, setFase] = useState("pronto"); // pronto → gioco ⇄ pausa → finito
  const [tic, setTic] = useState(0);
  const [record, setRecord] = useState(0);
  const punti = partita.current.punti;

  useEffect(() => { disegna(tela.current, partita.current); }, []);

  // Un passo alla volta: più punti, più veloce.
  useEffect(() => {
    if (fase !== "gioco") return undefined;
    const attesa = setTimeout(() => {
      const continua = passo(partita.current);
      disegna(tela.current, partita.current);
      if (!continua) {
        setRecord((r) => Math.max(r, partita.current.punti));
        setFase("finito");
      }
      setTic((n) => n + 1);
    }, Math.max(75, 150 - partita.current.punti * 4));
    return () => clearTimeout(attesa);
  }, [fase, tic]);

  // Se si cambia scheda del browser il gioco si ferma.
  useEffect(() => {
    const nascosta = () => { if (document.hidden) setFase((f) => (f === "gioco" ? "pausa" : f)); };
    document.addEventListener("visibilitychange", nascosta);
    return () => document.removeEventListener("visibilitychange", nascosta);
  }, []);

  const gira = useCallback((nome) => {
    const p = partita.current;
    const nuovo = VERSI[nome];
    const ultimo = p.coda[p.coda.length - 1] ?? p.verso;
    const indietro = nuovo.x === -ultimo.x && nuovo.y === -ultimo.y;
    if (!indietro && nuovo !== ultimo && p.coda.length < 2) p.coda.push(nuovo);
  }, []);

  function gioca() {
    if (fase !== "pausa") {
      partita.current = nuovaPartita();
      disegna(tela.current, partita.current);
    }
    setFase("gioco");
    zona.current.focus({ preventScroll: true });
  }

  // Le frecce comandano il gioco solo quando il riquadro è attivo, così il resto della pagina scorre normalmente.
  function tasto(evento) {
    const nome = TASTI[evento.key];
    if (nome && fase === "gioco") {
      evento.preventDefault();
      gira(nome);
    } else if (evento.key === "Escape" && fase === "gioco") {
      setFase("pausa");
    }
  }

  function esce(evento) {
    if (!evento.currentTarget.contains(evento.relatedTarget)) setFase((f) => (f === "gioco" ? "pausa" : f));
  }

  return (
    <div ref={zona} className="snake" tabIndex={-1} onKeyDown={tasto} onBlur={esce}>
      <div className="snake-schermo">
        <canvas ref={tela} width={COLONNE * LATO} height={RIGHE * LATO} role="img" aria-label={"Campo di gioco Snake. Punti: " + punti} />
        {fase !== "gioco" && (
          <div className="snake-velo">
            <p className="snake-titolo">{fase === "finito" ? "Game over" : fase === "pausa" ? "Pausa" : "Snake"}</p>
            {fase === "finito" && <p>Hai fatto {punti} {punti === 1 ? "punto" : "punti"}.</p>}
            <div className="snake-azioni">
              <button type="button" className="bottone" onClick={gioca}>
                {fase === "finito" ? "Rigioca" : fase === "pausa" ? "Continua" : "Gioca"}
              </button>
              {fase === "finito" && <a className="bottone vuoto" href="#/biglietti">Compra il biglietto</a>}
            </div>
          </div>
        )}
      </div>

      <div className="snake-lato">
        <dl className="snake-punti">
          <div><dt>Punti</dt><dd>{punti}</dd></div>
          <div><dt>Record</dt><dd>{record}</dd></div>
        </dl>
        <div className="snake-croce" role="group" aria-label="Comandi del gioco">
          {Object.entries({ su: "▲", sinistra: "◀", giu: "▼", destra: "▶" }).map(([nome, freccia]) => (
            <button key={nome} type="button" className={"snake-" + nome} aria-label={nome === "giu" ? "giù" : nome} onPointerDown={() => gira(nome)} onClick={(e) => e.detail === 0 && gira(nome)}>{freccia}</button>
          ))}
        </div>
        <p className="snake-aiuto">Frecce o WASD per muoverti, Esc per la pausa. Il record vale finché resti sulla pagina.</p>
      </div>
    </div>
  );
}
