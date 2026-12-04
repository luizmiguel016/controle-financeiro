export default function BrandLogo() {
  return (
    <div className="brand-logo" aria-label="FinLM">
      <svg
        className="brand-symbol"
        viewBox="0 0 40 40"
        fill="none"
        aria-hidden="true"
      >
        <rect width="40" height="40" rx="11" fill="#208566" />

        <path
          d="M11 27V20M19 27V14M27 27V18"
          stroke="white"
          strokeWidth="3"
          strokeLinecap="round"
        />
      </svg>

      <span className="brand-name">
        Fin<span>LM</span>
      </span>
    </div>
  )
}
