import { useScenario } from "@/api/queries"
import { scenarioHint, TRY_ALSO } from "@/board/hint"
import { Button } from "@/components/ui/button"
import { Skeleton } from "@/components/ui/skeleton"
import { isPlainClick } from "@/lib/links"
import { viewUrl } from "@/lib/url-state"
import { useUrlState } from "@/lib/use-url-state"

/**
 * "Kokeile näin": what to try, following how far the example has got. The demo is shared, so the state can change
 * under the reviewer; the scenario is fetched again after every change and when the window gets focus.
 */
export function ScenarioHint() {
  const url = useUrlState()
  const scenario = useScenario()

  if (scenario.isPending) {
    // About the hint's height before the example has started, so the board doesn't jump when it arrives.
    return <Skeleton className="h-48 w-full sm:h-16" />
  }
  if (scenario.isError) {
    // The board shows the error where it needs the scenario's date; the hint is only a hint.
    return null
  }

  const hint = scenarioHint(scenario.data)
  const scenarioDate = scenario.data.date
  return (
    <section
      aria-labelledby="hint-heading"
      className="flex flex-col gap-3 rounded-lg border bg-muted/50 px-4 py-3 text-sm sm:flex-row sm:items-center sm:justify-between"
    >
      <div className="flex flex-col gap-1">
        <p>
          <strong id="hint-heading" className="font-semibold">
            Kokeile näin:
          </strong>{" "}
          {hint.parts.map((part) =>
            part.link === "log" ? (
              // A real link, so it opens in a new tab too; a plain click stays in the page with pushState.
              <a
                key={part.text}
                href={viewUrl(location.href, "log")}
                className="font-medium underline underline-offset-3"
                onClick={(event) => {
                  if (isPlainClick(event)) {
                    event.preventDefault()
                    url.showView("log")
                  }
                }}
              >
                {part.text}
              </a>
            ) : (
              <span key={part.text}>{part.text}</span>
            )
          )}
        </p>
        <p>
          <strong className="font-semibold">Kokeile myös:</strong> {TRY_ALSO}
        </p>
      </div>
      {hint.showStart && (
        <Button
          className="h-11 shrink-0 md:h-8"
          onClick={() => url.openExample(scenarioDate)}
        >
          Aloita esimerkki
        </Button>
      )}
    </section>
  )
}
