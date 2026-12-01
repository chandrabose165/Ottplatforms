import { useMemo, useState } from 'react'
import ContentRow from '../components/ContentRow.jsx'
import GenrePills from '../components/GenrePills.jsx'
import PageHeader from '../components/PageHeader.jsx'

function CatalogBrowsePage({ type, items, favorites, onFavorite, onSelect }) {
  const [activeGenre, setActiveGenre] = useState('All')
  const pageTitle = type === 'Movie' ? 'Movies' : 'Series'
  const icon = type === 'Movie' ? 'movie' : 'tv'
  const filteredItems = useMemo(
    () => items.filter((media) =>
      activeGenre === 'All' || media.genre.toLowerCase() === activeGenre.toLowerCase()
    ),
    [activeGenre, items],
  )

  return (
    <>
      <PageHeader title={pageTitle} icon={icon} />
      <GenrePills active={activeGenre} onChange={setActiveGenre} />
      <ContentRow
        title={`All ${pageTitle}`}
        items={filteredItems}
        emptyMessage={`No ${pageTitle.toLowerCase()} found in this category.`}
        favorites={favorites}
        onFavorite={onFavorite}
        onSelect={onSelect}
      />
    </>
  )
}

export default CatalogBrowsePage
