import RiflessoCard from "./RiflessoCard.jsx";

/** Scheda di testo: una card riflettente con la riga del suo colore in alto. */
export default function Scheda({ children, colore = "var(--arancio)", className = "" }) {
  return <RiflessoCard colore={colore} className={"scheda " + className}>{children}</RiflessoCard>;
}
