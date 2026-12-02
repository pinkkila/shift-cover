import { useScenario } from "@/api/queries"
import { scenarioHint, TRY_ALSO } from "@/board/hint"
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert"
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

  // A failed refetch keeps the hint it had. Without any, the board shows the error where it needs the scenario's
  // date; the hint is only a hint.
  if (scenario.data === undefined) {
    return scenario.isError ? null : (
      // About the hint's height before the example has started, so the board doesn't jump when it arrives.
      <Skeleton className="h-48 w-full sm:h-20" />
    )
  }

  const hint = scenarioHint(scenario.data)
  const scenarioDate = scenario.data.date
  // An Alert, but as a note: role="alert" would make a screen reader announce the hint every time it changes.
  return (
    <Alert
      role="note"
      aria-labelledby="hint-title"
      className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between"
    >
      <div className="flex flex-col gap-0.5">
        <AlertTitle id="hint-title">Kokeile näin</AlertTitle>
        <AlertDescription className="flex flex-col gap-1">
          <div>
            {hint.parts.map((part) =>
              part.link === "log" ? (
                // A real link, so it opens in a new tab too; a plain click stays in the page with pushState.
                <a
                  key={part.text}
                  href={viewUrl(location.href, "log")}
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
          </div>
          <div>
            <strong className="font-medium">Kokeile myös:</strong> {TRY_ALSO}
          </div>
        </AlertDescription>
      </div>
      {hint.showStart && (
        // In petrol but not filled: a guide to the demo, not one of the app's actions, so the first screen's one
        // filled button is "Ilmoita poissaolo" (decision 10 of milestone 4b).
        <Button
          variant="outline"
          className="border-primary text-primary hover:bg-primary/10 hover:text-primary"
          onClick={() => url.openExample(scenarioDate)}
        >
          Aloita esimerkki
        </Button>
      )}
    </Alert>
  )
}
