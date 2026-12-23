function Icon({ children }) {
  return (
    <svg
      className="icon"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      {children}
    </svg>
  )
}

export function WrenchIcon() {
  return (
    <Icon>
      <path d="M14.7 6.3a4 4 0 0 0-5.4 5.2L3 17.8 6.2 21l6.3-6.3a4 4 0 0 0 5.2-5.4l-2.6 2.6-2.8-.4-.4-2.8z" />
    </Icon>
  )
}

export function MicIcon() {
  return (
    <Icon>
      <rect x="9" y="3" width="6" height="11" rx="3" />
      <path d="M5 11a7 7 0 0 0 14 0M12 18v3" />
    </Icon>
  )
}

export function SpeakerIcon({ muted }) {
  return (
    <Icon>
      <path d="M4 9v6h4l5 4V5L8 9z" />
      <path d={muted ? 'm17 9 5 6m0-6-5 6' : 'M17 8a6 6 0 0 1 0 8'} />
    </Icon>
  )
}

export function SendIcon() {
  return (
    <Icon>
      <path d="M4 12 20 4l-5 16-3-7z" />
    </Icon>
  )
}
