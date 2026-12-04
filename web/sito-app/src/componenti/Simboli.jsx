// Piccoli disegni nostri: uno per padiglione, e il portafoglio del pulsante sul biglietto.
// Prendono il colore del testo (currentColor).

const Disegno = ({ children }) => (
  <svg className="simbolo" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    {children}
  </svg>
);

/** P1 Console & PC: un joypad. */
const Joypad = () => (
  <Disegno>
    <path d="M7 7h10a5 5 0 0 1 5 5.4l-.4 3.4a2.6 2.6 0 0 1-4.4 1.5L15.5 15.5h-7l-1.7 1.8a2.6 2.6 0 0 1-4.4-1.5L2 12.4A5 5 0 0 1 7 7Z" />
    <path d="M7 9.5v3M5.5 11h3M16 10h.01M18 12h.01" />
  </Disegno>
);

/** P2 Esports & Community: una coppa. */
const Coppa = () => (
  <Disegno>
    <path d="M8 4h8v5a4 4 0 0 1-8 0V4ZM8 6H4.5a3 3 0 0 0 3.8 4.5M16 6h3.5a3 3 0 0 1-3.8 4.5M12 13v4M8.5 20h7M10 17h4v3h-4z" />
  </Disegno>
);

/** P3 Indie, Retro & Cosplay: un cabinato arcade. */
const Cabinato = () => (
  <Disegno>
    <path d="M6 21V6l2-3h8l2 3v4l-2 2v9M6 21h10M9 6h6v4H9zM9 14h4M10.5 14v-1.5M14 15h.01" />
  </Disegno>
);

export const SIMBOLO = { P1: Joypad, P2: Coppa, P3: Cabinato };

export const Portafoglio = () => (
  <Disegno>
    <path d="M3 7.5A2.5 2.5 0 0 1 5.500 5H17v3M3 7.500V17a2.5 2.5 0 0 0 2.5 2.5H19a2 2 0 0 0 2-2V10a2 2 0 0 0-2-2H5.500A2.500 2.500 0 0 1 3 7.5ZM16.5 14h.01" />
  </Disegno>
);
