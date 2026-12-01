import Icon from './Icon.jsx'

function PageHeader({ title, icon }) {
  return (
    <div className="mb-7 flex items-center gap-3">
      <div className="grid h-9 w-9 place-items-center rounded-xl bg-blue-500/20 text-blue-400">
        <Icon name={icon} className="h-5 w-5" />
      </div>
      <h1 className="text-2xl font-black tracking-tight text-white">{title}</h1>
    </div>
  )
}

export default PageHeader
