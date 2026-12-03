/** La riga sotto ogni foto: dice che è di repertorio e di chi è. */
export default function Credito({ autore, pagina }) {
  return (
    <figcaption className="credito">
      Foto di repertorio · {autore} / <a href={"https://unsplash.com/photos/" + pagina} target="_blank" rel="noreferrer">Unsplash</a>
    </figcaption>
  );
}
