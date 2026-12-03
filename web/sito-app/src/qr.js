// Codice QR senza librerie, solo il caso che serve qui: versione 3 (29×29), correzione d'errore M,
// modalità byte (al massimo 42 byte), maschera 0. Standard ISO/IEC 18004.
//   1. i dati diventano 44 byte (modalità, lunghezza, testo, riempimento);
//   2. si calcolano 26 byte di correzione Reed-Solomon;
//   3. si disegnano le parti fisse (i tre quadrati, le linee di sincronismo, il quadratino di allineamento);
//   4. i 70 byte si scrivono a zig-zag nelle caselle libere, invertendo quelle con (riga + colonna) pari.
const LATO = 29, BYTE_DATI = 44, BYTE_CORREZIONE = 26, MASSIMO_TESTO = 42;
const FORMATO = 0b101010000010010; // livello M e maschera 0, già con il loro codice di controllo

// Moltiplicazione nel campo di Galois GF(256) usato dal Reed-Solomon dei QR.
function per(a, b) {
  let r = 0;
  for (let i = 7; i >= 0; i--) {
    r = (r << 1) ^ ((r >>> 7) * 0x11d);
    r ^= ((b >>> i) & 1) * a;
  }
  return r & 0xff;
}

function correzione(dati) {
  // Polinomio generatore di grado 26
  const generatore = new Array(BYTE_CORREZIONE).fill(0);
  generatore[BYTE_CORREZIONE - 1] = 1;
  let radice = 1;
  for (let i = 0; i < BYTE_CORREZIONE; i++) {
    for (let j = 0; j < BYTE_CORREZIONE; j++) {
      generatore[j] = per(generatore[j], radice);
      if (j + 1 < BYTE_CORREZIONE) generatore[j] ^= generatore[j + 1];
    }
    radice = per(radice, 2);
  }
  // Resto della divisione dei dati per il generatore
  const resto = new Array(BYTE_CORREZIONE).fill(0);
  for (const byte of dati) {
    const fattore = byte ^ resto.shift();
    resto.push(0);
    generatore.forEach((c, i) => { resto[i] ^= per(c, fattore); });
  }
  return resto;
}

function byteDati(testo) {
  const caratteri = new TextEncoder().encode(testo);
  if (caratteri.length > MASSIMO_TESTO) throw new Error("Testo troppo lungo per il QR: " + caratteri.length + " byte");
  const bit = [];
  const aggiungi = (valore, quanti) => { for (let i = quanti - 1; i >= 0; i--) bit.push((valore >>> i) & 1); };
  aggiungi(0b0100, 4);             // modalità byte
  aggiungi(caratteri.length, 8);   // lunghezza
  caratteri.forEach((c) => aggiungi(c, 8));
  aggiungi(0, Math.min(4, BYTE_DATI * 8 - bit.length)); // terminatore
  while (bit.length % 8 !== 0) bit.push(0);
  const byte = [];
  for (let i = 0; i < bit.length; i += 8) byte.push(parseInt(bit.slice(i, i + 8).join(""), 2));
  for (let riempi = 0xec; byte.length < BYTE_DATI; riempi ^= 0xec ^ 0x11) byte.push(riempi);
  return byte;
}

// Restituisce la griglia 29×29: true = casella nera.
export function matrice(testo) {
  const nera = Array.from({ length: LATO }, () => new Array(LATO).fill(false));
  const fissa = Array.from({ length: LATO }, () => new Array(LATO).fill(false));
  const metti = (riga, colonna, colore) => {
    if (riga < 0 || colonna < 0 || riga >= LATO || colonna >= LATO) return;
    nera[riga][colonna] = colore;
    fissa[riga][colonna] = true;
  };

  // Linee di sincronismo (riga 6 e colonna 6)
  for (let i = 0; i < LATO; i++) { metti(6, i, i % 2 === 0); metti(i, 6, i % 2 === 0); }
  // I tre quadrati di posizione, con il bordo bianco intorno
  for (const [r, c] of [[3, 3], [3, LATO - 4], [LATO - 4, 3]]) {
    for (let dr = -4; dr <= 4; dr++) {
      for (let dc = -4; dc <= 4; dc++) {
        const d = Math.max(Math.abs(dr), Math.abs(dc));
        metti(r + dr, c + dc, d !== 2 && d !== 4);
      }
    }
  }
  // Quadratino di allineamento (versione 3: centro in 22, 22)
  for (let dr = -2; dr <= 2; dr++) {
    for (let dc = -2; dc <= 2; dc++) metti(22 + dr, 22 + dc, Math.max(Math.abs(dr), Math.abs(dc)) !== 1);
  }
  // Informazione di formato, scritta due volte
  const f = (i) => ((FORMATO >>> i) & 1) === 1;
  for (let i = 0; i <= 5; i++) metti(i, 8, f(i));
  metti(7, 8, f(6)); metti(8, 8, f(7)); metti(8, 7, f(8));
  for (let i = 9; i < 15; i++) metti(8, 14 - i, f(i));
  for (let i = 0; i < 8; i++) metti(8, LATO - 1 - i, f(i));
  for (let i = 8; i < 15; i++) metti(LATO - 15 + i, 8, f(i));
  metti(LATO - 8, 8, true); // casella sempre nera

  // Dati e correzione a zig-zag: coppie di colonne da destra, saltando la colonna 6
  const dati = byteDati(testo);
  const tutti = dati.concat(correzione(dati));
  let n = 0;
  for (let destra = LATO - 1; destra >= 1; destra -= 2) {
    if (destra === 6) destra = 5;
    const salendo = ((destra + 1) & 2) === 0;
    for (let passo = 0; passo < LATO; passo++) {
      const riga = salendo ? LATO - 1 - passo : passo;
      for (const colonna of [destra, destra - 1]) {
        if (fissa[riga][colonna]) continue;
        let colore = false;
        if (n < tutti.length * 8) colore = ((tutti[n >>> 3] >>> (7 - (n & 7))) & 1) === 1;
        n++;
        if ((riga + colonna) % 2 === 0) colore = !colore; // maschera 0
        nera[riga][colonna] = colore;
      }
    }
  }
  return nera;
}

export const MARGINE = 4; // caselle bianche intorno, richieste dai lettori

/** Il percorso SVG delle caselle nere, margine compreso. */
export function percorso(testo) {
  let d = "";
  matrice(testo).forEach((riga, r) => riga.forEach((nera, c) => {
    if (nera) d += "M" + (c + MARGINE) + " " + (r + MARGINE) + "h1v1h-1z";
  }));
  return d;
}
