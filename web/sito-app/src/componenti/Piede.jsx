import { useTesto } from "../lingua.js";

export default function Piede() {
  const t = useTesto();
  return (
    <footer className="piede">
      <div className="contenitore">
        <span>ARCADE Milano · {t("18–20 dicembre 2026", "18–20 December 2026")}</span>
      </div>
    </footer>
  );
}
