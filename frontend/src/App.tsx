import { DayBoardPage } from "@/board/DayBoardPage"

export function App() {
  return (
    <div className="min-h-svh">
      <header className="border-b px-4 py-3">
        <h1 className="text-base font-semibold">Työnjohto (demo)</h1>
      </header>
      <main className="mx-auto max-w-7xl p-4">
        <DayBoardPage />
      </main>
    </div>
  )
}
