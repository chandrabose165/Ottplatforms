const paths = {
  bell: <><path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9" /><path d="M10 21h4" /></>,
  bookmark: <path d="M6 4.75A1.75 1.75 0 0 1 7.75 3h8.5A1.75 1.75 0 0 1 18 4.75V21l-6-4-6 4z" />,
  check: <path d="m5 12 4 4L19 6" />,
  chevronRight: <path d="m9 18 6-6-6-6" />,
  chevronLeft: <path d="m15 18-6-6 6-6" />,
  chevronDown: <path d="m6 9 6 6 6-6" />,
  close: <path d="m18 6-12 12M6 6l12 12" />,
  clock: <><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" /></>,
  crown: <path d="M2 20h20M4 20 4 9l8-6 8 6v11" />,
  download: <><path d="M12 3v14M5 17l7 7 7-7" /><path d="M3 21h18" /></>,
  grid: <><rect x="3" y="3" width="7" height="7" rx="1" /><rect x="14" y="3" width="7" height="7" rx="1" /><rect x="3" y="14" width="7" height="7" rx="1" /><rect x="14" y="14" width="7" height="7" rx="1" /></>,
  forward10: <><path d="M21 12a9 9 0 1 1-3-6.7" /><path d="M21 3v6h-6" /><path d="M10.5 10.5v5M14.5 12c0-1.1.7-1.5 1.5-1.5s1.5.4 1.5 1.5v2c0 1.1-.7 1.5-1.5 1.5s-1.5-.4-1.5-1.5z" /></>,
  fullscreen: <><path d="M8 3H5a2 2 0 0 0-2 2v3m18 0V5a2 2 0 0 0-2-2h-3m0 18h3a2 2 0 0 0 2-2v-3M3 16v3a2 2 0 0 0 2 2h3" /></>,
  fullscreenExit: <><path d="M8 3v3a2 2 0 0 1-2 2H3m18 0h-3a2 2 0 0 1-2-2V3m0 18v-3a2 2 0 0 1 2-2h3M3 16h3a2 2 0 0 1 2 2v3" /></>,
  gamepad: <><path d="M6 11h4m-2-2v4" /><path d="M15.5 10h.01M18 12.5h.01" /><path d="M6.5 7h11a4.5 4.5 0 0 1 4.4 5.4l-.7 3.2a2.8 2.8 0 0 1-4.7 1.4l-2-1.8h-5l-2 1.8a2.8 2.8 0 0 1-4.7-1.4l-.7-3.2A4.5 4.5 0 0 1 6.5 7Z" /></>,
  heart: <path d="M20.8 8.6c0 4.4-8.8 10-8.8 10s-8.8-5.6-8.8-10A4.6 4.6 0 0 1 12 6.3a4.6 4.6 0 0 1 8.8 2.3Z" />,
  home: <><path d="m3 10 9-7 9 7" /><path d="M5 9v11h14V9M9 20v-6h6v6" /></>,
  info: <><circle cx="12" cy="12" r="9" /><path d="M12 11v5M12 8h.01" /></>,
  eye: <><path d="M2 12s3.6-6 10-6 10 6 10 6-3.6 6-10 6-10-6-10-6Z" /><circle cx="12" cy="12" r="3" /></>,
  eyeOff: <><path d="M2 12s3.6-6 10-6 10 6 10 6-3.6 6-10 6-10-6-10-6Z" /><path d="m3 3 18 18" /></>,
  kids: <><circle cx="12" cy="12" r="9" /><path d="M9 10h.01M15 10h.01M9.5 15a4 4 0 0 0 5 0" /></>,
  live: <><circle cx="12" cy="12" r="3" /><path d="M5.6 5.6a9 9 0 0 0 0 12.8M18.4 5.6a9 9 0 0 1 0 12.8" /></>,
  list: <><path d="M9 6h11M9 12h11M9 18h11" /><circle cx="4" cy="6" r="1" /><circle cx="4" cy="12" r="1" /><circle cx="4" cy="18" r="1" /></>,
  logout: <><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" /><polyline points="16,17 21,12 16,7" /><line x1="21" y1="12" x2="9" y2="12" /></>,
  menu: <><path d="M4 6h16M4 12h16M4 18h16" /></>,
  movie: <><rect x="3" y="5" width="18" height="14" rx="2" /><path d="m7 5 4 5m2-5 4 5m-6 4 4 5m2-5 4 5" /></>,
  mute: <><path d="M11 5 6 9H2v6h4l5 4V5z" /><line x1="23" y1="9" x2="17" y2="15" /><line x1="17" y1="9" x2="23" y2="15" /></>,
  pause: <><rect x="6" y="4" width="4" height="16" /><rect x="14" y="4" width="4" height="16" /></>,
  pip: <><rect x="2" y="4" width="20" height="15" rx="2" /><rect x="11" y="10" width="9" height="7" rx="1" fill="currentColor" stroke="none" /></>,
  play: <path d="m8 5 12 7-12 7z" fill="currentColor" stroke="none" />,
  plus: <><path d="M12 5v14M5 12h14" /></>,
  restart: <><path d="M3 12a9 9 0 1 0 3-6.7" /><path d="M3 3v6h6" /></>,
  rewind10: <><path d="M3 12a9 9 0 1 0 3-6.7" /><path d="M3 3v6h6" /><path d="M10.5 10.5v5M14.5 12c0-1.1.7-1.5 1.5-1.5s1.5.4 1.5 1.5v2c0 1.1-.7 1.5-1.5 1.5s-1.5-.4-1.5-1.5z" /></>,
  search: <><circle cx="10.8" cy="10.8" r="6.8" /><path d="m16 16 4.5 4.5" /></>,
  settings: <><circle cx="12" cy="12" r="3" /><path d="m19.4 15 .1.1 1.4 1.1-1.4 2.4-1.7-.7a8 8 0 0 1-1.6.9l-.3 1.8h-2.8l-.3-1.8a8 8 0 0 1-1.6-.9l-1.7.7-1.4-2.4 1.4-1.1a7 7 0 0 1 0-1.9l-1.4-1.1 1.4-2.4 1.7.7a8 8 0 0 1 1.6-.9l.3-1.8h2.8l.3 1.8a8 8 0 0 1 1.6.9l1.7-.7 1.4 2.4-1.4 1.1a7 7 0 0 1-.1 1.8Z" transform="translate(-1 -1)" /></>,
  shield: <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />,
  speed: <><path d="M12 14l4-4" /><path d="M3.34 19a10 10 0 1 1 17.32 0" /></>,
  sports: <circle cx="12" cy="12" r="9" />,
  star: <path d="m12 3 2.8 5.7 6.2.9-4.5 4.4 1.1 6.2-5.6-3-5.6 3 1.1-6.2L3 9.6l6.2-.9z" />,
  subtitles: <><rect x="2" y="5" width="20" height="14" rx="2" /><path d="M7 11h4M7 15h2M13 15h4M15 11h2" /></>,
  tv: <><rect x="2" y="7" width="20" height="13" rx="2" /><path d="M9 7V3M15 7V3" /></>,
  trendingUp: <><polyline points="23 6 13.5 15.5 8.5 10.5 1 18" /><polyline points="17 6 23 6 23 12" /></>,
  user: <><circle cx="12" cy="8" r="3.5" /><path d="M5 20a7 7 0 0 1 14 0" /></>,
  volume: <><path d="M11 5 6 9H2v6h4l5 4V5z" /><path d="M19.07 4.93a10 10 0 0 1 0 14.14M15.54 8.46a5 5 0 0 1 0 7.07" /></>,
  wifi: <><path d="M5 12.55a11 11 0 0 1 14.08 0" /><path d="M1.42 9a16 16 0 0 1 21.16 0" /><path d="M8.53 16.11a6 6 0 0 1 6.95 0" /><circle cx="12" cy="20" r="1" /></>,
  wildlife: <><path d="M20 4c-8 0-13 3-13 9a7 7 0 0 0 7 7c6 0 9-5 9-13V4z" /><path d="M3 21c3-5 7-8 13-11" /></>,
  zap: <path d="M13 2 3 14h9l-1 8 10-12h-9l1-8z" />,
}

function Icon({ name, className = 'h-5 w-5', size }) {
  return (
    <svg
      aria-hidden="true"
      className={className}
      fill="none"
      height={size}
      stroke="currentColor"
      strokeLinecap="round"
      strokeLinejoin="round"
      strokeWidth="1.7"
      viewBox="0 0 24 24"
      width={size}
    >
      {paths[name] || paths.info}
    </svg>
  )
}

export default Icon
