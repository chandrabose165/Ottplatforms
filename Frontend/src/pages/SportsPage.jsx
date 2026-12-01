import PageHeader from '../components/PageHeader.jsx'

function SportsPage() {
  return (
    <>
      <PageHeader title="Sports" icon="sports" />
      <div className="grid min-h-60 place-items-center rounded-2xl border border-dashed border-white/10 text-slate-500">
        Live sports coming soon 🏏
      </div>
    </>
  )
}

export default SportsPage
