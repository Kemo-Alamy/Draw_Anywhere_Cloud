"use client";
import "@fontsource/ballet/latin-400.css";
import "@fontsource/montserrat/latin-900.css";

/** Animated "Kemo DEVELOPER" signature: writes itself, holds ~2s, fades and writes again. Pure CSS, no JS loop. */
export default function Signature() {
  return (
    <div className="sig" aria-label="Kemo Developer" role="img">
      <svg viewBox="0 0 600 320" aria-hidden="true">
        <defs>
          <clipPath id="sigDev"><rect className="sig-reveal" x="315" y="165" width="0" height="55" /></clipPath>
        </defs>
        <g transform="translate(0 40)">
          <text className="sig-name" x="300" y="130" textAnchor="middle">Kemo</text>
          <path className="sig-line" d="M100 155 C170 225,210 215,270 165 S400 150,520 155" />
          <path className="sig-flourish" d="M145 140 C220 115,300 120,460 90" />
          <text className="sig-dev" x="320" y="205" clipPath="url(#sigDev)">DEVELOPER</text>
        </g>
      </svg>
    </div>
  );
}
