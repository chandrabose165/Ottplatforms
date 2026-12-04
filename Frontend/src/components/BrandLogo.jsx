function BrandLogo({ className, variant = 'navbar' }) {
  const isFullLogo = variant === 'full'

  return (
    <img
      alt={isFullLogo ? 'Zineflix streaming movies and shows' : 'Zineflix'}
      className={className}
      draggable="false"
      src={isFullLogo ? '/zineflix-logo.png' : '/zineflix-navbar-logo.png'}
    />
  )
}

export default BrandLogo
