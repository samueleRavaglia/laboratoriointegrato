import { useVisibile } from "../effetti.js";

/** Il contenuto sale e compare quando entra nello schermo. "ritardo" in millisecondi per farli in fila. */
export default function Rivela({ children, ritardo = 0, className = "" }) {
  const [ref, visibile] = useVisibile(0.15);
  return (
    <div ref={ref} className={"rivela " + (visibile ? "visto " : "") + className} style={{ transitionDelay: ritardo + "ms" }}>
      {children}
    </div>
  );
}
