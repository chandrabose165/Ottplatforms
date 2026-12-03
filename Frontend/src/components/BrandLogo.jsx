function BrandLogo({ className, variant = 'navbar' }) {
  const isFullLogo = variant === 'full'

  return (
    <img
      alt={isFullLogo ? 'Cineflick streaming movies and shows' : 'Cineflick'}
      className={className}
      draggable="false"
      src={isFullLogo ? '/cineflick-logo.png' : '/cineflick-navbar-logo.png'}
    />
  )
}

export default BrandLogo
