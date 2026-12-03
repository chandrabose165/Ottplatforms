import ContentRow from '../components/ContentRow.jsx'
import PageHeader from '../components/PageHeader.jsx'

function isWildlifeContent(media) {
  const categories = [
    media.genre,
    media.contentCategory,
    ...(Array.isArray(media.tags) ? media.tags : []),
  ]

  return categories.some((category) => String(category || '').trim().toLowerCase() === 'wildlife')
}

function WildlifePage({ items = [], ...rowProps }) {
  const wildlifeItems = items.filter(isWildlifeContent)

  return (
    <div className="mx-auto max-w-[1440px]">
      <PageHeader title="Wildlife" icon="wildlife" />
      <ContentRow
        {...rowProps}
        emptyMessage="No wildlife titles available yet."
        hideEmoji
        items={wildlifeItems}
        title="Wildlife"
      />
    </div>
  )
}

export default WildlifePage
