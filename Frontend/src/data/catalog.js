export const catalog = []

export const featuredTitles = []

export const subscriptionPlans = [
  {
    id: 'mobile',
    name: 'Mobile',
    price: '₹149',
    period: '/month',
    quality: 'HD Quality',
    devices: '1 Device',
    features: ['HD Streaming', '1 Screen', 'Mobile & Tablet', 'Ads included'],
    color: 'from-slate-700 to-slate-800',
    highlight: false,
  },
  {
    id: 'premium',
    name: 'Premium',
    price: '₹299',
    period: '/month',
    quality: 'Full HD',
    devices: '2 Devices',
    features: ['Full HD Streaming', '2 Screens', 'All Devices', 'Ad-free'],
    color: 'from-blue-700 to-blue-900',
    highlight: true,
    badge: 'Most Popular',
  },
  {
    id: 'family',
    name: 'Family',
    price: '₹499',
    period: '/month',
    quality: '4K Quality',
    devices: '6 Devices',
    features: ['4K Ultra HD', '6 Screens', 'All Devices', 'Ad-free + Downloads'],
    color: 'from-purple-700 to-purple-900',
    highlight: false,
  },
]
