import AdminPanel from '../components/AdminPanel.jsx'
import Icon from '../components/Icon.jsx'

function AdminPage({ onBack }) {
  return (
    <div className="min-h-screen bg-midnight-950 px-5 pb-12 text-white sm:px-8">
      <header className="mx-auto flex h-16 max-w-[1400px] items-center border-b border-white/[0.07]">
        <button
          className="flex items-center gap-2 text-sm font-semibold text-slate-300 transition hover:text-white"
          onClick={onBack}
          type="button"
        >
          <Icon name="chevronLeft" className="h-4 w-4" />
          Back to Cineflick
        </button>
      </header>
      <main className="mx-auto max-w-[1400px] pt-8 sm:pt-12">
        <p className="text-[10px] font-bold uppercase tracking-[0.25em] text-red-400">
          Administration
        </p>
        <h1 className="mb-6 mt-2 text-3xl font-black tracking-tight sm:text-4xl">
          Management workspace
        </h1>
        <AdminPanel />
      </main>
    </div>
  )
}

export default AdminPage
