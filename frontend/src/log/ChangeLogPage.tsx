import { cn } from "cn"

import { useChangeLog } from "@/api/queries"
import type { ChangeLogEntry } from "@/api/schemas"
import { ErrorBox, Notice } from "@/board/BoardStates"
import { buttonVariants } from "@/components/ui/button"
import { Skeleton } from "@/components/ui/skeleton"
import { formatShortDay } from "@/lib/dates"
import { isPlainClick } from "@/lib/links"
import { dayUrl } from "@/lib/url-state"
import { useUrlState } from "@/lib/use-url-state"
import { entryTime, isFull, LOG_LIMIT } from "@/log/change-log"

/**
 * Muutosloki: every change, the newest first, each with a link to the day it concerns. This is the audit trail the
 * supervisor reads; the technical logs are for developers and never show here.
 */
export function ChangeLogPage() {
  const url = useUrlState()
  const log = useChangeLog()
  return (
    <section aria-labelledby="log-heading" className="flex flex-col gap-3">
      <h2 id="log-heading" className="text-base font-semibold">
        Muutosloki
      </h2>
      {/* A failed refetch keeps the log it had; the error shows only when there is nothing to show. */}
      {log.data === undefined ? (
        log.isError ? (
          <ErrorBox error={log.error} onRetry={() => log.refetch()} />
        ) : (
          <div className="flex flex-col gap-2" aria-busy="true">
            {Array.from({ length: 4 }, (_, index) => (
              <Skeleton key={index} className="h-12 w-full" />
            ))}
          </div>
        )
      ) : log.data.events.length === 0 ? (
        <Notice>Ei vielä muutoksia.</Notice>
      ) : (
        <>
          <ol className="divide-y rounded-lg border">
            {log.data.events.map((entry) => (
              <LogEntry key={entry.id} entry={entry} onShowDay={url.showDay} />
            ))}
          </ol>
          {isFull(log.data.events) && (
            <p className="text-sm text-muted-foreground">
              Näytetään {LOG_LIMIT} uusinta muutosta.
            </p>
          )}
        </>
      )}
    </section>
  )
}

function LogEntry({
  entry,
  onShowDay,
}: {
  entry: ChangeLogEntry
  onShowDay: (date: string) => void
}) {
  // On a phone the time and "Näytä päivä" share the first line and the summary gets the whole width below them;
  // from 640 px all three are on one line. The order in the page stays time, summary, link.
  return (
    <li className="grid grid-cols-[1fr_auto] items-center gap-x-3 px-3 py-2 text-sm sm:grid-cols-[auto_1fr_auto]">
      <span className="col-start-1 row-start-1 text-muted-foreground tabular-nums">
        {entryTime(entry)}
      </span>
      <span className="col-span-2 row-start-2 pb-1 sm:col-span-1 sm:col-start-2 sm:row-start-1 sm:pb-0">
        {entry.summary}
      </span>
      {/* A real link, so it opens in a new tab too; a plain click stays in the page with pushState. */}
      <a
        href={dayUrl(location.href, entry.boardDate)}
        aria-label={`Näytä päivä ${formatShortDay(entry.boardDate)}`}
        className={cn(
          buttonVariants({ variant: "link" }),
          "col-start-2 row-start-1 px-0 sm:col-start-3"
        )}
        onClick={(event) => {
          if (isPlainClick(event)) {
            event.preventDefault()
            onShowDay(entry.boardDate)
          }
        }}
      >
        Näytä päivä
      </a>
    </li>
  )
}
