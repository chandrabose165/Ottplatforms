const image = (id) =>
  `https://images.unsplash.com/${id}?auto=format&fit=crop&w=1000&q=85`

export const gameCatalog = [
  {
    id: 'neon-drift',
    title: 'Neon Drift',
    category: 'Racing',
    description: 'Own the night in a high-speed race through a city that never sleeps.',
    players: '1–4 players',
    image: image('photo-1492144534655-ae79c964c9d7'),
    accent: 'from-blue-500/35',
  },
  {
    id: 'starfall',
    title: 'Starfall: Outpost',
    category: 'Adventure',
    description: 'Explore a forgotten world and uncover the signal beneath the ice.',
    players: '1 player',
    image: image('photo-1446776811953-b23d57bd21aa'),
    accent: 'from-violet-500/35',
  },
  {
    id: 'tactics-lab',
    title: 'Tactics Lab',
    category: 'Strategy',
    description: 'Build your squad, outthink your rivals, and claim the arena.',
    players: '1–2 players',
    image: image('photo-1511512578047-dfb367046420'),
    accent: 'from-amber-500/35',
  },
  {
    id: 'wordweave',
    title: 'Wordweave',
    category: 'Puzzle',
    description: 'A relaxing puzzle journey where every word changes the world.',
    players: '1 player',
    image: image('photo-1519681393784-d120267933ba'),
    accent: 'from-emerald-500/35',
  },
  {
    id: 'rift-runners',
    title: 'Rift Runners',
    category: 'Action',
    description: 'Team up for a fast, fearless run through shifting dimensions.',
    players: '1–4 players',
    image: image('photo-1518709268805-4e9042af9f23'),
    accent: 'from-rose-500/35',
  },
  {
    id: 'wild-atlas',
    title: 'Wild Atlas',
    category: 'Adventure',
    description: 'Find your own path across a vast and beautiful wilderness.',
    players: '1 player',
    image: image('photo-1470770841072-f978cf4d019e'),
    accent: 'from-teal-500/35',
  },
]
