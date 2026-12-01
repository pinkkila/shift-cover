import { useQueryClient } from "@tanstack/react-query"
import { cn } from "cn"
import { ChevronRightIcon } from "lucide-react"
import { useEffect, useState } from "react"

import {
  refreshVisits,
  useDayBoard,
  useReassign,
  useSubstitutes,
} from "@/api/queries"
import type { DayBoard, Substitutes, Visit, VisitChange } from "@/api/schemas"
import { ErrorBox } from "@/board/BoardStates"
import { visitBadge } from "@/board/badges"
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert"
import { Badge } from "@/components/ui/badge"
import { Button } from "@/components/ui/button"
import {
  Collapsible,
  CollapsibleContent,
  CollapsibleTrigger,
} from "@/components/ui/collapsible"
import {
  Dialog,
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog"
import { Separator } from "@/components/ui/separator"
import { Skeleton } from "@/components/ui/skeleton"
import { toast } from "@/components/ui/toast"
import {
  formatDuration,
  formatShortDay,
  formatTime,
  isWeekend,
} from "@/lib/dates"
import { keyHandlingLabel, keyHint, petsLabel } from "@/lib/labels"
import { useUrlState } from "@/lib/use-url-state"
import { SHEET_ON_PHONE, TOUCH } from "@/visit/sheet"
import {
  canReassign,
  type VisitErrorAction,
  visitErrorAction,
} from "@/visit/visit-dialog"

type CleanerName = Visit["assignedCleaner"]

/**
 * The visit dialog, open while the URL has `?visit=`. The visit is read by its ID from the board's query data
 * (decision 8), so a refetch, e.g. after a 409, gives the dialog the current state and version.
 */
export function VisitDialog({ date }: { date: string }) {
  const url = useUrlState()
  const openId = url.dialog?.kind === "visit" ? url.dialog.visitId : null
  const weekend = isWeekend(date)
  const board = useDayBoard(weekend ? undefined : date)

  // While the dialog animates closed, it keeps showing the last visit: its ID, never a copy of the visit.
  const [shownId, setShownId] = useState(openId)
  if (openId !== null && openId !== shownId) {
    setShownId(openId)
  }
  const visit =
    board.data && shownId !== null ? findVisit(board.data, shownId) : undefined

  // Decision 12: a visit that isn't on the day's board (e.g. from before a reset) is dropped from the URL.
  const missing =
    openId !== null &&
    (weekend ||
      (board.data !== undefined && findVisit(board.data, openId) === undefined))
  const { closeDialog } = url
  useEffect(() => {
    if (missing) {
      closeDialog()
    }
  }, [missing, closeDialog])

  // The message dialog on the visit's day now. The URL changes before the board is refetched (decision 11 of
  // milestone 3).
  const showChange = (change: VisitChange) =>
    url.showMessage(change.customerMessage, date, change.date)

  return (
    <Dialog
      open={openId !== null && visit !== undefined}
      onOpenChange={(open) => {
        if (!open) {
          url.closeDialog()
        }
      }}
    >
      <DialogContent className={SHEET_ON_PHONE}>
        {visit && board.data && (
          <VisitDetails
            key={visit.id}
            visit={visit}
            past={board.data.past}
            onChanged={showChange}
            onClose={url.closeDialog}
          />
        )}
      </DialogContent>
    </Dialog>
  )
}

function findVisit(board: DayBoard, visitId: number): Visit | undefined {
  for (const cleaner of board.cleaners) {
    const visit = cleaner.visits.find((candidate) => candidate.id === visitId)
    if (visit) {
      return visit
    }
  }
  return undefined
}

/** Mounted once per visit, so a message from one visit never shows on another. */
function VisitDetails({
  visit,
  past,
  onChanged,
  onClose,
}: {
  visit: Visit
  past: boolean
  /** Shows the message of a change that was saved. */
  onChanged: (change: VisitChange) => void
  onClose: () => void
}) {
  const queryClient = useQueryClient()
  const reassign = useReassign()
  const [problem, setProblem] = useState<{
    message: string
    details: string[]
  } | null>(null)
  const { customer } = visit
  // "ma 30.11. klo 8.30–10.30 (2 h)"
  const when = `${formatShortDay(visit.date)} klo ${formatTime(visit.startTime)}–${formatTime(visit.endTime)} (${formatDuration(visit.startTime, visit.endTime)})`

  async function choose(cleaner: CleanerName) {
    setProblem(null)
    let change: VisitChange
    try {
      change = await reassign.mutateAsync({
        visitId: visit.id,
        cleanerId: cleaner.id,
        version: visit.version,
      })
    } catch (error) {
      handle(visitErrorAction(error))
      return
    }
    // The message first, then the refetch: the refetched board may no longer have the visit (decision 11 of
    // milestone 3).
    onChanged(change)
    void refreshVisits(queryClient)
  }

  function handle(action: VisitErrorAction) {
    switch (action.kind) {
      case "none":
        return
      case "close":
        toast.add({ ...action.toast, type: "error" })
        onClose()
        void refreshVisits(queryClient)
        return
      case "show":
        setProblem({ message: action.message, details: action.details })
        if (action.refetch) {
          void refreshVisits(queryClient)
        }
    }
  }

  return (
    <>
      <DialogHeader>
        <DialogTitle>
          {customer.firstName} {customer.lastName}
        </DialogTitle>
        <DialogDescription>{when}</DialogDescription>
      </DialogHeader>
      <VisitFacts visit={visit} />
      {past && (
        <p className="text-muted-foreground">Mennyttä päivää ei voi muuttaa.</p>
      )}
      {problem && (
        <Alert variant="destructive">
          <AlertTitle>{problem.message}</AlertTitle>
          {problem.details.length > 0 && (
            <AlertDescription>
              <ul>
                {problem.details.map((detail) => (
                  <li key={detail}>{detail}</li>
                ))}
              </ul>
            </AlertDescription>
          )}
        </Alert>
      )}
      {canReassign(visit, past) && (
        <Suggestions
          visit={visit}
          choosingId={
            reassign.isPending ? reassign.variables?.cleanerId : undefined
          }
          onChoose={choose}
        />
      )}
      <DialogFooter>
        <DialogClose
          render={<Button type="button" variant="outline" className={TOUCH} />}
        >
          Sulje
        </DialogClose>
      </DialogFooter>
    </>
  )
}

/** The address, the key handling and the pets, the notes, and whose visit it is. */
function VisitFacts({ visit }: { visit: Visit }) {
  const { customer } = visit
  const pets = petsLabel(customer.pets)
  // The board's badge for an open or cancelled visit; a tuuraaja is named in the text instead.
  const badge = visit.status === "SCHEDULED" ? null : visitBadge(visit)
  return (
    <div className="flex flex-col gap-1.5">
      <p>
        {customer.streetAddress}, {customer.postalCode} {customer.city} ·{" "}
        {keyHandlingLabel(customer.keyHandling)}
        {pets && ` · ${pets}`}
      </p>
      {customer.notes && <p>Huom: {customer.notes}</p>}
      <p className="flex flex-wrap items-center gap-x-2 gap-y-1">
        {badge && <Badge variant={badge.variant}>{badge.label}</Badge>}
        <span>
          Vakiosiivooja: {visit.regularCleaner.firstName}
          {visit.status === "SCHEDULED" &&
            visit.substitute &&
            ` · Tuuraaja: ${visit.assignedCleaner.firstName}`}
        </span>
      </p>
    </div>
  )
}

/** The ranked suggestions with their reasons, and the blocked cleaners collapsed with theirs. */
function Suggestions({
  visit,
  choosingId,
  onChoose,
}: {
  visit: Visit
  choosingId: number | undefined
  onChoose: (cleaner: CleanerName) => void
}) {
  const queryClient = useQueryClient()
  const substitutes = useSubstitutes(visit.id)
  return (
    <section
      aria-labelledby="substitutes-heading"
      className="flex flex-col gap-2"
    >
      <Separator />
      <h3 id="substitutes-heading" className="font-medium">
        Tuuraajat
      </h3>
      <p className="text-muted-foreground">
        {keyHint(visit.customer.keyHandling)}
      </p>
      {substitutes.isPending ? (
        <div className="flex flex-col gap-2" aria-busy="true">
          <Skeleton className="h-11 w-full" />
          <Skeleton className="h-11 w-full" />
        </div>
      ) : substitutes.isError ? (
        // Retrying refetches the board too: after a reset the visit is gone from it, and the dialog closes.
        <ErrorBox
          error={substitutes.error}
          onRetry={() => void refreshVisits(queryClient)}
        />
      ) : (
        <>
          <Eligible
            eligible={substitutes.data.eligible}
            choosingId={choosingId}
            onChoose={onChoose}
          />
          {substitutes.data.blocked.length > 0 && (
            <Blocked blocked={substitutes.data.blocked} />
          )}
        </>
      )}
    </section>
  )
}

function Eligible({
  eligible,
  choosingId,
  onChoose,
}: {
  eligible: Substitutes["eligible"]
  choosingId: number | undefined
  onChoose: (cleaner: CleanerName) => void
}) {
  if (eligible.length === 0) {
    return <p>Yksikään siivooja ei voi tuurata tätä käyntiä.</p>
  }
  return (
    <ol className="flex flex-col divide-y">
      {eligible.map(({ cleaner, reasons }, index) => (
        <li key={cleaner.id} className="flex items-center gap-3 py-2">
          <div className="min-w-0 flex-1">
            <div className="font-medium">
              {index + 1}. {cleaner.firstName}
            </div>
            <div className="text-muted-foreground">
              {reasons.map((reason) => reason.text).join(" · ")}
            </div>
          </div>
          <Button
            className={TOUCH}
            disabled={choosingId !== undefined}
            onClick={() => onChoose(cleaner)}
            aria-label={`Valitse ${cleaner.firstName}`}
          >
            {choosingId === cleaner.id ? "Valitaan…" : "Valitse"}
          </Button>
        </li>
      ))}
    </ol>
  )
}

/** Collapsed but one tap away: who can't take the visit, and why. */
function Blocked({ blocked }: { blocked: Substitutes["blocked"] }) {
  return (
    <Collapsible>
      <CollapsibleTrigger
        render={<Button variant="ghost" className={cn(TOUCH, "-mx-2.5")} />}
      >
        <ChevronRightIcon
          data-icon="inline-start"
          className="transition-transform group-data-[panel-open]/button:rotate-90"
        />
        Ei käytettävissä ({blocked.length})
      </CollapsibleTrigger>
      <CollapsibleContent>
        <ul className="flex flex-col gap-1 pt-1">
          {blocked.map(({ cleaner, blockers }) => (
            <li key={cleaner.id}>
              <span className="font-medium">{cleaner.firstName}</span> –{" "}
              {blockers.map((blocker) => blocker.message).join(", ")}
            </li>
          ))}
        </ul>
      </CollapsibleContent>
    </Collapsible>
  )
}
