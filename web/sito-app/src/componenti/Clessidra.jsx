/** Piccola clessidra: la sabbia scende, poi si capovolge e ricomincia (tutto in CSS). */
export default function Clessidra() {
  return (
    <svg className="clessidra" viewBox="0 0 20 28" aria-hidden="true">
      <g className="clessidra-giro">
        <path className="sabbia sopra" d="M5.5 6.5H14.5C13.6 9.8 11 11 10 13.5C9 11 6.4 9.8 5.5 6.5Z" />
        <path className="sabbia sotto" d="M5.5 24C6.4 20.6 8.8 19 10 17.5C11.2 19 13.6 20.6 14.5 24Z" />
        <line className="filo" x1="10" y1="13.5" x2="10" y2="23" />
        <path className="vetro" d="M4 3H16C16 9 11.2 11.4 11.2 14C11.2 16.6 16 19 16 25H4C4 19 8.8 16.6 8.8 14C8.8 11.4 4 9 4 3Z" />
        <path className="tappi" d="M2.5 2.5H17.5M2.5 25.5H17.5" />
      </g>
    </svg>
  );
}
