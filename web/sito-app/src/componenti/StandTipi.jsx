// I quattro tipi di stand, uno accanto all'altro, disegnati in 3D con la stessa inquadratura: così si confrontano
// a colpo d'occhio. Sono SVG calcolati qui (assonometria con luci sfumate), senza immagini né librerie.
import { useTesto } from "../lingua.js";
import Rivela from "./Rivela.jsx";
import "./StandTipi.css";

const L = 200;      // lato dello stand
const H = 92;       // altezza delle pareti
const SP = 9;       // spessore delle pareti
const COS = Math.cos(Math.PI / 6);

const punto = (x, y, z = 0) => [(x - y) * COS, (x + y) / 2 - z];
const poli = (...punti) => punti.map((q) => punto(...q).map((v) => v.toFixed(1)).join(",")).join(" ");

/** Un solido con la luce dall'alto a sinistra: cima chiara, lato sinistro medio, lato destro in ombra. */
function Solido({ x, y, z = 0, l, d, h, tinta, n }) {
  return (
    <g>
      <polygon fill={`url(#${tinta}-s-${n})`} points={poli([x, y + d, z], [x + l, y + d, z], [x + l, y + d, z + h], [x, y + d, z + h])} />
      <polygon fill={`url(#${tinta}-d-${n})`} points={poli([x + l, y, z], [x + l, y + d, z], [x + l, y + d, z + h], [x + l, y, z + h])} />
      <polygon fill={`url(#${tinta}-c-${n})`} points={poli([x, y, z + h], [x + l, y, z + h], [x + l, y + d, z + h], [x, y + d, z + h])} />
    </g>
  );
}

/** Una figura semplice, come un manichino di un rendering. */
function Figura({ x, y, tinta, n }) {
  const [sx, sy] = punto(x, y);
  return (
    <g transform={`translate(${sx} ${sy})`}>
      <ellipse cx="3" cy="2" rx="14" ry="7" fill={`url(#ombra-${n})`} />
      <path d="M-8 -2 C-9 -30 9 -30 8 -2 C4 2 -4 2 -8 -2 Z" fill={`url(#${tinta}-corpo-${n})`} />
      <circle cx="0" cy="-34" r="7.5" fill={`url(#${tinta}-testa-${n})`} />
    </g>
  );
}

const TINTE = {
  muro: ["#ffffff", "#dfe4f2", "#c3cbe0", "#a7b0ca", "#8d97b5", "#75809f"],
  pavimento: ["#3a4566", "#2e3857", "#252e49", "#1f273f", "#1a2136", "#151b2d"],
  arancio: ["#ffa57e", "#fe7a45", "#e8662f", "#c9501d", "#a8400f", "#8a3208"],
  ciano: ["#a8f1ff", "#4fd0e6", "#35b4cc", "#2393aa", "#19778c", "#0f5d6e"],
  scuro: ["#4a5578", "#2c3452", "#1d2440", "#141a30", "#0f1426", "#0a0e1c"]
};

/** Le sfumature, con un nome diverso per ogni disegno (n) perché stanno nella stessa pagina. */
function Sfumature({ n }) {
  const sfuma = (id, a, b, verticale = true) => (
    <linearGradient key={id} id={`${id}-${n}`} x1="0" y1="0" x2={verticale ? "0" : "1"} y2={verticale ? "1" : "0"}>
      <stop offset="0" stopColor={a} />
      <stop offset="1" stopColor={b} />
    </linearGradient>
  );
  return (
    <defs>
      {Object.entries(TINTE).map(([nome, c]) => [
        sfuma(nome + "-c", c[0], c[1], false),
        sfuma(nome + "-s", c[2], c[3]),
        sfuma(nome + "-d", c[4], c[5]),
        sfuma(nome + "-corpo", c[1], c[4], false),
        <radialGradient key={nome + "-testa"} id={`${nome}-testa-${n}`} cx="0.35" cy="0.3" r="0.8">
          <stop offset="0" stopColor={c[0]} />
          <stop offset="1" stopColor={c[3]} />
        </radialGradient>
      ])}
      <radialGradient id={`ombra-${n}`}>
        <stop offset="0" stopColor="#000" stopOpacity="0.55" />
        <stop offset="1" stopColor="#000" stopOpacity="0" />
      </radialGradient>
    </defs>
  );
}

// i quattro lati: da dove a dove, e verso dove si esce
const LATI = {
  sopra: { da: [0, 0], a: [L, 0], fuori: [0, -1] },
  sinistra: { da: [0, 0], a: [0, L], fuori: [-1, 0] },
  destra: { da: [L, 0], a: [L, L], fuori: [1, 0] },
  sotto: { da: [0, L], a: [L, L], fuori: [0, 1] }
};

/** Il lato aperto: una striscia luminosa sul bordo e una freccia che entra. */
function Aperto({ lato }) {
  const { da, a, fuori } = LATI[lato];
  const meta = [(da[0] + a[0]) / 2, (da[1] + a[1]) / 2];
  const lungo = [(a[0] - da[0]) / L, (a[1] - da[1]) / L];
  const q = (avanti, fianco) => [meta[0] + fuori[0] * avanti + lungo[0] * fianco, meta[1] + fuori[1] * avanti + lungo[1] * fianco, 0];
  return (
    <g>
      <polyline className="bordo-3d" points={poli([...da, 1], [...a, 1])} />
      <polygon className="freccia-3d" points={poli(q(16, 0), q(38, 24), q(38, 9), q(62, 9), q(62, -9), q(38, -9), q(38, -24))} />
    </g>
  );
}

function Stand({ chiusi, n, titolo }) {
  const chiuso = (lato) => chiusi.includes(lato);
  return (
    <svg viewBox="-206 -108 412 346" role="img" aria-label={titolo}>
      <Sfumature n={n} />
      <ellipse cx="0" cy="118" rx="215" ry="112" fill={`url(#ombra-${n})`} />
      <Solido x={0} y={0} z={-14} l={L} d={L} h={14} tinta="pavimento" n={n} />
      {!chiuso("sopra") && <Aperto lato="sopra" />}
      {!chiuso("sinistra") && <Aperto lato="sinistra" />}
      {chiuso("sinistra") && <Solido x={0} y={0} l={SP} d={L} h={H} tinta="muro" n={n} />}
      {chiuso("sopra") && <Solido x={0} y={0} l={L} d={SP} h={H} tinta="muro" n={n} />}

      {/* arredo uguale in tutti: schermo, bancone, tre persone */}
      <Solido x={92} y={30} l={7} d={7} h={26} tinta="scuro" n={n} />
      <Solido x={52} y={30} z={26} l={88} d={7} h={48} tinta="scuro" n={n} />
      <polygon fill={`url(#ciano-c-${n})`} points={poli([57, 37.5, 31], [135, 37.5, 31], [135, 37.5, 69], [57, 37.5, 69])} />
      <Figura x={60} y={92} tinta="ciano" n={n} />
      <Figura x={108} y={104} tinta="muro" n={n} />
      <Solido x={92} y={128} l={72} d={26} h={30} tinta="arancio" n={n} />
      <Solido x={92} y={128} z={30} l={72} d={26} h={4} tinta="muro" n={n} />
      <Figura x={56} y={150} tinta="arancio" n={n} />

      {/* davanti la parete è bassa, così l'interno si vede */}
      {chiuso("destra") && <g opacity="0.9"><Solido x={L - SP} y={SP} l={SP} d={L - SP} h={H * 0.34} tinta="muro" n={n} /></g>}
      {chiuso("sotto") && <g opacity="0.9"><Solido x={0} y={L - SP} l={L} d={SP} h={H * 0.34} tinta="muro" n={n} /></g>}
      {!chiuso("destra") && <Aperto lato="destra" />}
      {!chiuso("sotto") && <Aperto lato="sotto" />}
    </svg>
  );
}

export default function StandTipi({ tipi }) {
  const t = useTesto();
  return (
    <div className="stand-3d">
      {tipi.map((tipo, i) => {
        const aperti = 4 - tipo.chiusi.length;
        const lati = aperti === 1 ? t("1 lato aperto", "1 open side") : t(aperti + " lati aperti", aperti + " open sides");
        return (
          <Rivela key={tipo.nome[0]} ritardo={(i % 2) * 120}>
            <article className={"scheda-3d" + (aperti === 4 ? " migliore" : "")}>
              {aperti === 4 && <span className="primato">{t("Il più visibile", "Most visible")}</span>}
              <Stand chiusi={tipo.chiusi} n={i} titolo={t("Stand ", "Booth: ") + t(...tipo.nome) + ", " + lati} />
              <div className="scheda-3d-testo">
                <h3>{t(...tipo.nome)}</h3>
                <p>{t(...tipo.testo)}</p>
                <div className="visibilita">
                  <span>{t("Visibilità", "Visibility")}</span>
                  <span className="tacche" aria-hidden="true">{[1, 2, 3, 4].map((k) => <i key={k} className={k <= aperti ? "piena" : ""} />)}</span>
                  <b>{lati}</b>
                </div>
                <a className={"bottone" + (aperti === 4 ? "" : " vuoto")} href={"#/contatti?per=stand&tipo=" + tipo.nome[0]} aria-label={t("Richiedi lo stand ", "Request the booth: ") + t(...tipo.nome)}>
                  {t("Richiedi", "Request")}
                </a>
              </div>
            </article>
          </Rivela>
        );
      })}
    </div>
  );
}
