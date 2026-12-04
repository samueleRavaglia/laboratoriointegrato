import { useTesto } from "../lingua.js";

/** La riga sotto ogni foto: dice che è di repertorio e di chi è. */
export default function Credito({ autore, pagina }) {
  const t = useTesto();
  return (
    <figcaption className="credito">
      {t("Foto di repertorio", "Stock photo")} · {autore} / <a href={"https://unsplash.com/photos/" + pagina} target="_blank" rel="noreferrer">Unsplash</a>
    </figcaption>
  );
}
