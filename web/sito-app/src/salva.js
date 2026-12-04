// "Salva sul telefono": ridisegna il biglietto su una tela e lo salva come immagine PNG.
// Non è un biglietto del Wallet (servirebbero un account Apple o Google e un server che firma):
// è un'immagine da tenere nella galleria o nei file. Tutto avviene nel browser, niente viene inviato.
import { IMMAGINE } from "./immagini.js";
import { MARGINE, percorso } from "./qr.js";

const LARGA = 1080;
const ALTA = 1920;
const STACCO = 1300; // dove sta la linea tratteggiata
const ALTO_DISEGNO = 700;

function carica(indirizzo) {
  return new Promise((riuscito, fallito) => {
    const immagine = new Image();
    immagine.onload = () => riuscito(immagine);
    immagine.onerror = fallito;
    immagine.src = indirizzo;
  });
}

/** Scrive un testo centrato, rimpicciolendolo se è più largo dello spazio. */
function scrivi(c, testo, y, grandezza, colore, carattere = '"Space Grotesk", sans-serif') {
  let misura = grandezza;
  do {
    c.font = `700 ${misura}px ${carattere}`;
    misura -= 2;
  } while (c.measureText(testo).width > LARGA - 140 && misura > 18);
  c.fillStyle = colore;
  c.textAlign = "center";
  c.fillText(testo, LARGA / 2, y);
}

export async function disegnaBiglietto(biglietto) {
  const [disegno, logo] = await Promise.all([
    carica(IMMAGINE[biglietto.tipo]),
    carica("logo.svg"),
    document.fonts.ready
  ]);
  const tela = document.createElement("canvas");
  tela.width = LARGA;
  tela.height = ALTA;
  const c = tela.getContext("2d");

  c.fillStyle = "#121826";
  c.beginPath();
  c.roundRect(0, 0, LARGA, ALTA, 56);
  c.fill();

  // immagine in alto: riempie lo spazio senza deformarsi, ritagliando ciò che avanza ai lati
  c.save();
  c.beginPath();
  c.roundRect(0, 0, LARGA, ALTO_DISEGNO, [56, 56, 0, 0]);
  c.clip();
  const scala = Math.max(LARGA / disegno.width, ALTO_DISEGNO / disegno.height);
  const larga = LARGA / scala;
  const alta = ALTO_DISEGNO / scala;
  c.drawImage(disegno, (disegno.width - larga) / 2, (disegno.height - alta) / 2, larga, alta, 0, 0, LARGA, ALTO_DISEGNO);
  c.restore();

  const largoLogo = 170;
  c.drawImage(logo, 150, 740, largoLogo, largoLogo * (logo.height / logo.width));
  c.font = '700 66px "Space Grotesk", sans-serif';
  c.textAlign = "left";
  c.fillStyle = "#f4f4f5";
  c.fillText("ARCADE", 350, 817);
  c.fillStyle = biglietto.colore;
  c.fillText("Milano", 350 + c.measureText("ARCADE ").width, 817);

  scrivi(c, biglietto.nome, 935, 56, biglietto.colore);
  scrivi(c, biglietto.ruolo.toUpperCase(), 1012, 28, "#b0b6c4");
  scrivi(c, biglietto.intestatario, 1095, 76, "#ffffff");
  scrivi(c, biglietto.quando, 1178, 38, "#f4f4f5");
  scrivi(c, biglietto.dove, 1228, 34, "#b0b6c4");

  // linea tratteggiata e tacche
  c.strokeStyle = "rgba(255,255,255,.45)";
  c.lineWidth = 4;
  c.setLineDash([18, 16]);
  c.beginPath();
  c.moveTo(60, STACCO);
  c.lineTo(LARGA - 60, STACCO);
  c.stroke();
  c.setLineDash([]);
  c.globalCompositeOperation = "destination-out"; // buca davvero: lì l'immagine resta trasparente
  for (const x of [0, LARGA]) {
    c.beginPath();
    c.arc(x, STACCO, 46, 0, Math.PI * 2);
    c.fill();
  }
  c.globalCompositeOperation = "source-over";

  // QR su riquadro bianco
  const lato = 420;
  const x = (LARGA - lato) / 2;
  const y = STACCO + 50;
  c.fillStyle = "#fff";
  c.beginPath();
  c.roundRect(x, y, lato, lato, 24);
  c.fill();
  c.save();
  c.translate(x, y);
  c.scale(lato / (29 + MARGINE * 2), lato / (29 + MARGINE * 2));
  c.fillStyle = "#000";
  c.fill(new Path2D(percorso(biglietto.contenuto)));
  c.restore();

  scrivi(c, biglietto.codice, y + lato + 62, 46, "#ffffff", "ui-monospace, Consolas, monospace");
  scrivi(c, biglietto.nota.toUpperCase(), y + lato + 112, 28, "#c9cdd8");
  return tela;
}

export async function salvaBiglietto(biglietto) {
  const tela = await disegnaBiglietto(biglietto);
  const immagine = await new Promise((riuscito) => tela.toBlob(riuscito, "image/png"));
  const nome = "arcade-milano-" + biglietto.codice + ".png";
  const file = new File([immagine], nome, { type: "image/png" });

  // sul telefono, se il browser lo permette, si apre il menu "condividi" (da lì: salva immagine)
  if (window.matchMedia("(pointer: coarse)").matches && navigator.canShare?.({ files: [file] })) {
    try {
      await navigator.share({ files: [file], title: "Biglietto ARCADE Milano" });
      return;
    } catch (errore) {
      if (errore.name === "AbortError") return; // la persona ha chiuso il menu
    }
  }
  const indirizzo = URL.createObjectURL(immagine);
  const link = document.createElement("a");
  link.href = indirizzo;
  link.download = nome;
  link.click();
  setTimeout(() => URL.revokeObjectURL(indirizzo), 1000);
}
