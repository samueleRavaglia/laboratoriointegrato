// La pianta della mappa 3D: l'unico file da cambiare se arrivano le posizioni vere (o quelle della mappa del BAD).
//
// È uno SCHEMA ILLUSTRATIVO: la sede e la disposizione dei padiglioni non sono ancora note, le misure le abbiamo
// scelte noi (più grande il padiglione, più grande il blocco). Anche alberi, parcheggio e arredi sono decorazione.
// Di vero ci sono i nomi degli ingressi, che sono i varchi del sistema: P1 Nord e Sud, P2 Ovest, P3 Est.
//
// Unità: punti della pianta (non metri). x da ovest a est, y da nord a sud. Stessi nomi delle colonne dello
// stand in Dataverse (x, y, larghezza, profondita), così i numeri si copiano senza tradurli.
// Negli arredi: l = larghezza, p = profondità, h = altezza, z = quanto è sollevato da terra.

export const PIANTA = { larghezza: 1000, profondita: 620 };

// etichetta = a che punto della profondità sta il cartello del nome (0 in fondo, 1 davanti)
export const EDIFICI = [
  { sigla: "P2", x: 90, y: 180, larghezza: 250, profondita: 280, altezza: 84, etichetta: 0.12, insegna: "ESPORTS & COMMUNITY" },
  { sigla: "P1", x: 390, y: 130, larghezza: 300, profondita: 350, altezza: 104, etichetta: 0.68, insegna: "CONSOLE & PC" },
  { sigla: "P3", x: 750, y: 215, larghezza: 180, profondita: 215, altezza: 72, etichetta: 0.05, insegna: "INDIE · RETRO · COSPLAY" }
];

// asse = lungo quale direzione si apre l'arco ("x" per gli ingressi a nord e sud, "y" per est e ovest)
export const INGRESSI = [
  { padiglione: "P1", nome: ["Nord", "North"], x: 540, y: 46, asse: "x" },
  { padiglione: "P1", nome: ["Sud", "South"], x: 540, y: 552, asse: "x" },
  { padiglione: "P2", nome: ["Ovest", "West"], x: 48, y: 320, asse: "y" },
  { padiglione: "P3", nome: ["Est", "East"], x: 966, y: 322, asse: "y" }
];

// Vialetti dall'ingresso al muro del padiglione e tra i padiglioni: solo orizzontali o verticali.
export const VIALETTI = [
  { x1: 540, y1: 30, x2: 540, y2: 130 },
  { x1: 540, y1: 480, x2: 540, y2: 590 },
  { x1: 22, y1: 320, x2: 90, y2: 320 },
  { x1: 930, y1: 322, x2: 988, y2: 322 },
  { x1: 340, y1: 322, x2: 390, y2: 322 },
  { x1: 690, y1: 322, x2: 750, y2: 322 }
];

// --- fuori ------------------------------------------------------------------------------------
export const AIUOLE = [
  { x: 24, y: 486, l: 330, p: 92 },
  { x: 728, y: 28, l: 244, p: 160 },
  { x: 370, y: 28, l: 130, p: 78 }
];

export const PARCHEGGIO = { x: 70, y: 34, l: 270, p: 112 };

export const AUTO = [
  ["#fe7a45", 0, 0], ["#4fd0e6", 1, 0], ["#f2f0ea", 3, 0], ["#9b87f5", 4, 0], ["#e8c15a", 6, 0],
  ["#f2f0ea", 1, 1], ["#e2605c", 2, 1], ["#4fd0e6", 5, 1]
].map(([colore, posto, fila]) => ({ x: PARCHEGGIO.x + 12 + posto * 37, y: PARCHEGGIO.y + 12 + fila * 62, colore }));

export const ALBERI = [
  [48, 516], [92, 556], [150, 514], [214, 552], [276, 520], [326, 558],
  [750, 56], [800, 120], [854, 54], [906, 128], [950, 62], [944, 164], [772, 168],
  [396, 56], [466, 78], [40, 80], [40, 196], [972, 222], [970, 424], [612, 62], [660, 82]
];

export const LAMPIONI = [[500, 100], [580, 100], [500, 522], [580, 522], [366, 262], [366, 392], [720, 262], [720, 392]];

export const PIAZZA = { x: 744, y: 462, l: 206, p: 108 };

// --- dentro i padiglioni (posizioni relative all'angolo nord-ovest) ----------------------------
const griglia = (righe, colonne, faiUno) =>
  Array.from({ length: righe * colonne }, (_, i) => faiUno(Math.floor(i / colonne), i % colonne, i));

const MAGLIE = ["#fe7a45", "#4fd0e6", "#9b87f5", "#f2f0ea", "#e8c15a", "#e2605c", "#7ee2a8"];
const maglia = (i) => MAGLIE[(i * 5 + 2) % MAGLIE.length];
const SCHERMI = ["#4fd0e6", "#fe7a45", "#9b87f5", "#7ee2a8"];

const persona = (x, y, i, z = 0) => ({ tipo: "persona", x, y, z, colore: maglia(i) });

export const ARREDI = {
  P1: [
    // maxischermo sul fondo e file di postazioni: tavolo, monitor acceso, sedia e qualche giocatore
    { tipo: "piano", classe: "maxi", x: 34, y: 14, l: 232, h: 58, z: 16 },
    ...griglia(4, 5, (r, c) => ({ tipo: "solido", classe: "tavolo", x: 30 + c * 52, y: 58 + r * 72, l: 36, p: 18, h: 15 })),
    ...griglia(4, 5, (r, c, i) => ({ tipo: "piano", classe: "monitor", x: 37 + c * 52, y: 62 + r * 72, l: 22, h: 17, z: 17, colore: SCHERMI[(i + r) % 4] })),
    ...griglia(4, 5, (r, c) => ({ tipo: "lastra", classe: "sedia", x: 41 + c * 52, y: 80 + r * 72, l: 14, p: 12, h: 9 })),
    ...griglia(4, 5, (r, c, i) => persona(48 + c * 52, 90 + r * 72, i)).filter((_, i) => i % 3 !== 1)
  ],
  P2: [
    // palco con due squadre, maxischermo, torri con le luci e il pubblico
    { tipo: "solido", classe: "palco", x: 22, y: 16, l: 206, p: 78, h: 20 },
    { tipo: "piano", classe: "maxi", x: 50, y: 22, l: 150, h: 74, z: 20 },
    { tipo: "piano", classe: "monitor", x: 26, y: 34, l: 20, h: 46, z: 20, colore: "#fe7a45" },
    { tipo: "piano", classe: "monitor", x: 204, y: 34, l: 20, h: 46, z: 20, colore: "#fe7a45" },
    ...[34, 58, 82, 154, 178, 202].map((x) => ({ tipo: "solido", classe: "tavolo", x, y: 68, l: 16, p: 9, h: 9, z: 20 })),
    ...[42, 66, 90, 162, 186, 210].map((x, i) => persona(x, 62, i, 20)),
    { tipo: "piano", classe: "traliccio", x: 18, y: 100, l: 6, h: 108, z: 0 },
    { tipo: "piano", classe: "traliccio", x: 226, y: 100, l: 6, h: 108, z: 0 },
    { tipo: "piano", classe: "traliccio", x: 18, y: 100, l: 214, h: 7, z: 101 },
    { tipo: "piano", classe: "fascio", x: 36, y: 100, l: 56, h: 82, z: 20 },
    { tipo: "piano", classe: "fascio", x: 158, y: 100, l: 56, h: 82, z: 20 },
    ...griglia(5, 8, (r, c, i) => persona(40 + c * 25 + (r % 2) * 6, 132 + r * 29, i))
  ],
  P3: [
    // cabinati arcade: mobile, schermo acceso e insegna
    ...griglia(2, 4, (r, c) => ({ tipo: "solido", classe: "cabinato", x: 18 + c * 40, y: 20 + r * 52, l: 24, p: 18, h: 34 })),
    ...griglia(2, 4, (r, c, i) => ({ tipo: "piano", classe: "monitor", x: 21 + c * 40, y: 39 + r * 52, l: 18, h: 13, z: 17, colore: SCHERMI[i % 4] })),
    ...griglia(2, 4, (r, c) => ({ tipo: "piano", classe: "insegna", x: 18 + c * 40, y: 38 + r * 52, l: 24, h: 8, z: 34 })),
    ...[[30, 54], [110, 54], [70, 108], [150, 108]].map(([x, y], i) => persona(x, y, i + 3)),
    // banchi degli studi indie con la tenda
    { tipo: "solido", classe: "tavolo", x: 16, y: 136, l: 62, p: 22, h: 14 },
    { tipo: "tendone", x: 12, y: 124, l: 70, p: 34, z: 44 },
    { tipo: "solido", classe: "tavolo", x: 102, y: 136, l: 62, p: 22, h: 14 },
    { tipo: "tendone", x: 98, y: 124, l: 70, p: 34, z: 44 },
    // passerella cosplay
    { tipo: "solido", classe: "palco", x: 52, y: 170, l: 76, p: 32, h: 9 },
    persona(70, 186, 1, 9), persona(90, 186, 5, 9), persona(110, 186, 2, 9),
    persona(40, 190, 4), persona(144, 192, 6)
  ]
};

// persone ferme fuori: in piazza e agli ingressi
export const FUORI = [
  [770, 486], [786, 498], [826, 540], [842, 528], [912, 488], [898, 546], [866, 480],
  [516, 74], [564, 78], [512, 530], [570, 524], [66, 292], [70, 350], [950, 294], [946, 352]
].map(([x, y], i) => persona(x, y, i));
