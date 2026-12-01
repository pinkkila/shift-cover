import { cn } from "cn"

import { DayBoardPage } from "@/board/DayBoardPage"
import { buttonVariants } from "@/components/ui/button"
import { ResetDemo } from "@/demo/ResetDemo"
import { isPlainClick } from "@/lib/links"
import { type View, viewUrl } from "@/lib/url-state"
import { useUrlState } from "@/lib/use-url-state"
import { ChangeLogPage } from "@/log/ChangeLogPage"

const VIEWS: readonly { view: View; label: string }[] = [
  { view: "board", label: "Päivänäkymä" },
  { view: "log", label: "Muutosloki" },
]

/**
 * The header with the two views, the view in the URL, and "Nollaa demo". Switching views is navigation, so the views
 * are links (decision 13 of milestone 3): a plain click pushes the view, and a new tab opens it too.
 */
export function App() {
  const url = useUrlState()
  return (
    <div className="min-h-svh">
      {/* From 768 px: the title, the views, and "Nollaa demo" at the right end, in the order the keyboard reaches
          them. On a phone the views move to a row of their own below, and "Nollaa demo" sits next to the title. The
          border spans the window; the content sits in the page's own container, so it lines up with the page. */}
      <header className="border-b">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center gap-x-6 gap-y-2 px-4 py-3">
          <h1 className="text-base font-semibold">Työnjohto (demo)</h1>
          <nav
            aria-label="Näkymät"
            className="order-last flex w-full gap-1 md:order-none md:w-auto"
          >
            {VIEWS.map(({ view, label }) => {
              const active = url.view === view
              return (
                <a
                  key={view}
                  href={viewUrl(location.href, view)}
                  aria-current={active ? "page" : undefined}
                  // The current view in the accent colour, keyed on aria-current, which says the same to a screen reader.
                  className={cn(
                    buttonVariants({ variant: "ghost" }),
                    "aria-[current=page]:bg-primary/10 aria-[current=page]:text-primary"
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
          <div className="ml-auto">
            <ResetDemo />
          </div>
        </div>
      </header>
      <main className="mx-auto max-w-7xl p-4">
        {url.view === "log" ? <ChangeLogPage /> : <DayBoardPage />}
      </main>
    </div>
  )
}
