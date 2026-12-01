import { cn } from "cn"

import { DayBoardPage } from "@/board/DayBoardPage"
import { buttonVariants } from "@/components/ui/button"
import { isPlainClick } from "@/lib/links"
import { type View, viewUrl } from "@/lib/url-state"
import { useUrlState } from "@/lib/use-url-state"
import { ChangeLogPage } from "@/log/ChangeLogPage"

const VIEWS: readonly { view: View; label: string }[] = [
  { view: "board", label: "Päivänäkymä" },
  { view: "log", label: "Muutosloki" },
]

/**
 * The header with the two views, and the view in the URL. Switching views is navigation, so the views are links
 * (decision 13 of milestone 3): a plain click pushes the view, and a new tab opens it too.
 */
export function App() {
  const url = useUrlState()
  return (
    <div className="min-h-svh">
      <header className="flex flex-wrap items-center gap-x-6 gap-y-2 border-b px-4 py-3">
        <h1 className="text-base font-semibold">Työnjohto (demo)</h1>
        <nav aria-label="Näkymät" className="flex gap-1">
          {VIEWS.map(({ view, label }) => {
            const active = url.view === view
            return (
              <a
                key={view}
                href={viewUrl(location.href, view)}
                aria-current={active ? "page" : undefined}
                className={cn(
                  buttonVariants({ variant: active ? "secondary" : "ghost" }),
                  "h-11 md:h-8"
                )}
                onClick={(event) => {
                  if (isPlainClick(event)) {
                    event.preventDefault()
                    url.showView(view)
                  }
                }}
              >
                {label}
              </a>
            )
          })}
        </nav>
      </header>
      <main className="mx-auto max-w-7xl p-4">
        {url.view === "log" ? <ChangeLogPage /> : <DayBoardPage />}
      </main>
    </div>
  )
}
