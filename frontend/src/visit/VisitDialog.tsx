import { zodResolver } from "@hookform/resolvers/zod"
import { useQueryClient } from "@tanstack/react-query"
import { ChevronRightIcon } from "lucide-react"
import { useEffect, useRef, useState } from "react"
import { Controller, useForm } from "react-hook-form"

import {
  refreshVisits,
  useCancelVisit,
  useDayBoard,
  useReassign,
  useReschedule,
  useRescheduleOptions,
  useSubstitutes,
} from "@/api/queries"
import type {
  DayBoard,
  Slot,
  Substitutes,
  Visit,
  VisitChange,
} from "@/api/schemas"
import { ErrorBox } from "@/board/BoardStates"
import { PAST_DAY, visitBadge } from "@/board/badges"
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
  DialogBody,
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog"
import {
  Field,
  FieldError,
  FieldGroup,
  FieldLabel,
} from "@/components/ui/field"
import { Input } from "@/components/ui/input"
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
import {
  type MoveFieldError,
  MoveFormSchema,
  type MoveFormInput,
  moveFieldErrors,
} from "@/visit/move-form"
import { SHEET_ON_PHONE } from "@/visit/sheet"
import {
  canCancel,
  canMove,
  canReassign,
  slotLabel,
  type VisitErrorAction,
  visitErrorAction,
} from "@/visit/visit-dialog"

type CleanerName = Visit["assignedCleaner"]

/**
 * A failed action's message. It shows in the section whose action failed, so on a phone it is next to the button
 * that was pressed, not at the top of a tall sheet.
 */
type Problem = {
  section: "substitutes" | "move" | "cancel"
  message: string
  details: string[]
}

/**
 * The visit dialog, open while the URL has `?visit=`. The visit is read by its ID from the board's query data
 * (decision 8), so a refetch, e.g. after a 409, gives the dialog the current state and version.
 */
export function VisitDialog({ date }: { date: string }) {
  const url = useUrlState()
  // Focus starts on the dialog itself, as the WAI-ARIA practices advise for a long dialog: a screen reader reads its
  // title, and Tab goes to the first action. By default it would be the first control that has loaded, often the
  // move form's date, which on a phone also scrolls the sheet halfway down.
  const popupRef = useRef<HTMLDivElement>(null)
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
      <DialogContent
        ref={popupRef}
        initialFocus={popupRef}
        className={SHEET_ON_PHONE}
      >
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
  const reschedule = useReschedule()
  const cancelVisit = useCancelVisit()
  const [problem, setProblem] = useState<Problem | null>(null)
  // One change at a time: a second one would only get a 409.
  const busy =
    reassign.isPending || reschedule.isPending || cancelVisit.isPending
  const sections: Record<Problem["section"], boolean> = {
    substitutes: canReassign(visit, past),
    move: canMove(visit, past),
    cancel: canCancel(visit, past),
  }
  const { customer } = visit
  // "ma 30.11. klo 8.30–10.30 (2 h)"
  const when = `${formatShortDay(visit.date)} klo ${formatTime(visit.startTime)}–${formatTime(visit.endTime)} (${formatDuration(visit.startTime, visit.endTime)})`

  /**
   * The message first, then the refetch: the refetched board may no longer have the visit, and the dialog would
   * close itself under the message (decision 11 of milestone 3).
   */
  function saved(change: VisitChange) {
    onChanged(change)
    void refreshVisits(queryClient)
  }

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
      handle(visitErrorAction(error), "substitutes")
      return
    }
    saved(change)
  }

  /** Moves the visit. Resolves with a 400's field errors, which the form shows next to its fields. */
  async function move(slot: Slot): Promise<MoveFieldError[]> {
    setProblem(null)
    let change: VisitChange
    try {
      change = await reschedule.mutateAsync({
        visitId: visit.id,
        ...slot,
        version: visit.version,
      })
    } catch (error) {
      const fields = moveFieldErrors(error)
      if (fields.length === 0) {
        handle(visitErrorAction(error), "move")
      }
      return fields
    }
    saved(change)
    return []
  }

  async function cancel() {
    setProblem(null)
    let change: VisitChange
    try {
      change = await cancelVisit.mutateAsync({
        visitId: visit.id,
        version: visit.version,
      })
    } catch (error) {
      handle(visitErrorAction(error), "cancel")
      return
    }
    saved(change)
  }

  function handle(action: VisitErrorAction, section: Problem["section"]) {
    switch (action.kind) {
      case "none":
        return
      case "close":
        toast.add({ ...action.toast, type: "error" })
        onClose()
        void refreshVisits(queryClient)
        return
      case "show":
        setProblem({
          section,
          message: action.message,
          details: action.details,
        })
        if (action.refetch) {
          void refreshVisits(queryClient)
        }
    }
  }

  const moveProps: MoveSectionProps = {
    visit,
    busy,
    movingTo: reschedule.isPending ? reschedule.variables : undefined,
    problem: problem?.section === "move" ? problem : null,
    onMove: move,
  }

  return (
    <>
      <DialogHeader>
        <DialogTitle>
          {customer.firstName} {customer.lastName}
        </DialogTitle>
        <DialogDescription>{when}</DialogDescription>
      </DialogHeader>
      {/* More space between the zones than inside them, so the details, the suggestions and the move read apart. */}
      <DialogBody className="gap-6">
        <VisitFacts visit={visit} />
        {past && <p className="text-muted-foreground">{PAST_DAY}</p>}
        {!past && visit.status === "CANCELLED" && (
          <p className="text-muted-foreground">
            Peruttua käyntiä ei voi muuttaa.
          </p>
        )}
        {/* The refetch after a 409 or 422 can take away the section that failed, e.g. when someone else gave the
            visit a tuuraaja meanwhile: its message then shows here, so the reason never disappears with it. */}
        {problem && !sections[problem.section] && (
          <ProblemAlert problem={problem} />
        )}
        {sections.substitutes && (
          <Suggestions
            visit={visit}
            busy={busy}
            choosingId={
              reassign.isPending ? reassign.variables?.cleanerId : undefined
            }
            problem={problem?.section === "substitutes" ? problem : null}
            onChoose={choose}
          />
        )}
        {sections.move &&
          (sections.substitutes ? (
            <MoveUnderSuggestions {...moveProps} />
          ) : (
            <MoveSection {...moveProps} />
          ))}
        {sections.cancel && (
          <CancelSection
            busy={busy}
            cancelling={cancelVisit.isPending}
            problem={problem?.section === "cancel" ? problem : null}
            onCancel={cancel}
          />
        )}
      </DialogBody>
      <DialogFooter>
        <DialogClose render={<Button type="button" variant="outline" />}>
          Sulje
        </DialogClose>
      </DialogFooter>
    </>
  )
}

/** The address, the key handling and the pets, the notes, and whose visit it is: in a muted box, as context. */
function VisitFacts({ visit }: { visit: Visit }) {
  const { customer } = visit
  const pets = petsLabel(customer.pets)
  // The board's badge for an open or cancelled visit; a tuuraaja is named in the text instead.
  const badge = visit.status === "SCHEDULED" ? null : visitBadge(visit)
  return (
    <div className="flex flex-col gap-1 rounded-lg bg-muted/50 p-3">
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
  busy,
  choosingId,
  problem,
  onChoose,
}: {
  visit: Visit
  busy: boolean
  choosingId: number | undefined
  problem: Problem | null
  onChoose: (cleaner: CleanerName) => void
}) {
  const queryClient = useQueryClient()
  const substitutes = useSubstitutes(visit.id)
  return (
    <section
      aria-labelledby="substitutes-heading"
      className="flex flex-col gap-3"
    >
      <div className="flex flex-col gap-0.5">
        <h3 id="substitutes-heading" className="font-semibold">
          Tuuraajat
        </h3>
        <p className="text-muted-foreground">
          {keyHint(visit.customer.keyHandling)}
        </p>
      </div>
      {problem && <ProblemAlert problem={problem} />}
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
        <div className="flex flex-col gap-1">
          <Eligible
            eligible={substitutes.data.eligible}
            busy={busy}
            choosingId={choosingId}
            onChoose={onChoose}
          />
          {substitutes.data.blocked.length > 0 && (
            <Blocked blocked={substitutes.data.blocked} />
          )}
        </div>
      )}
    </section>
  )
}

function Eligible({
  eligible,
  busy,
  choosingId,
  onChoose,
}: {
  eligible: Substitutes["eligible"]
  busy: boolean
  choosingId: number | undefined
  onChoose: (cleaner: CleanerName) => void
}) {
  if (eligible.length === 0) {
    return <p>Yksikään siivooja ei voi tuurata tätä käyntiä.</p>
  }
  // Only the top suggestion is a primary button, so the ranking points at one action; the others are outline.
  return (
    <ol className="flex flex-col divide-y rounded-lg border">
      {eligible.map(({ cleaner, reasons }, index) => (
        <li key={cleaner.id} className="flex items-center gap-3 px-3 py-2.5">
          <div className="min-w-0 flex-1">
            <div className="font-medium">
              {index + 1}. {cleaner.firstName}
            </div>
            <div className="text-muted-foreground">
              {reasons.map((reason) => reason.text).join(" · ")}
            </div>
          </div>
          <Button
            variant={index === 0 ? "default" : "outline"}
            disabled={busy}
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
        render={<Button variant="ghost" className="-mx-2.5" />}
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

type MoveSectionProps = {
  visit: Visit
  busy: boolean
  movingTo: Slot | undefined
  problem: Problem | null
  onMove: (slot: Slot) => Promise<MoveFieldError[]>
}

/**
 * Siirrä toiseen aikaan under Tuuraajat (decision 9 of milestone 4b): one collapsed row while someone can take the
 * visit, because then the tuuraaja is the task and the move only the fallback. When nobody can, or the suggestions
 * can't be loaded, moving is the answer, so the section is open. It reads the same query as the suggestions, so it
 * sends no request of its own.
 */
function MoveUnderSuggestions(props: MoveSectionProps) {
  const substitutes = useSubstitutes(props.visit.id)
  const nobody = substitutes.isError || substitutes.data?.eligible.length === 0
  return <MoveSection {...props} collapsible={!nobody} />
}

/**
 * Siirrä toiseen aikaan: the vakiosiivooja's free times as buttons, and a time of the supervisor's own. Any visit
 * that isn't cancelled, on a day that isn't past, so this is also the normal workflow when a customer asks for
 * another time; there it is the visit's only action, and open.
 */
function MoveSection({
  collapsible = false,
  ...props
}: MoveSectionProps & { collapsible?: boolean }) {
  const { visit } = props
  // Every visit: the suggested times are the vakiosiivooja's, and a move always gives the visit back to them. The
  // name isn't inflected: "vakiosiivooja Aino", never "Ainolle".
  const backToVakiosiivooja = (
    <p className="text-muted-foreground">
      Uuteen aikaan käynnin hoitaa vakiosiivooja{" "}
      {visit.regularCleaner.firstName}.
    </p>
  )
  if (collapsible) {
    // A heading that holds the button which opens the section, as in the WAI-ARIA accordion pattern.
    return (
      <section aria-labelledby="move-heading">
        <Collapsible className="flex flex-col gap-3">
          <h3 id="move-heading">
            <CollapsibleTrigger
              render={
                <Button variant="ghost" className="-mx-2.5 font-semibold" />
              }
            >
              <ChevronRightIcon
                data-icon="inline-start"
                className="transition-transform group-data-[panel-open]/button:rotate-90"
              />
              Siirrä toiseen aikaan
            </CollapsibleTrigger>
          </h3>
          <CollapsibleContent className="flex flex-col gap-3">
            {backToVakiosiivooja}
            <MoveOptions {...props} />
          </CollapsibleContent>
        </Collapsible>
      </section>
    )
  }
  return (
    <section aria-labelledby="move-heading" className="flex flex-col gap-3">
      <div className="flex flex-col gap-0.5">
        <h3 id="move-heading" className="font-semibold">
          Siirrä toiseen aikaan
        </h3>
        {backToVakiosiivooja}
      </div>
      <MoveOptions {...props} />
    </section>
  )
}

/** The move's error, the suggested times and the form for a time of one's own. */
function MoveOptions({
  visit,
  busy,
  movingTo,
  problem,
  onMove,
}: MoveSectionProps) {
  const queryClient = useQueryClient()
  const options = useRescheduleOptions(visit.id)
  return (
    <>
      {problem && <ProblemAlert problem={problem} />}
      {options.isPending ? (
        <div className="flex flex-wrap gap-2" aria-busy="true">
          <Skeleton className="h-11 w-28 md:h-8" />
          <Skeleton className="h-11 w-28 md:h-8" />
          <Skeleton className="h-11 w-28 md:h-8" />
        </div>
      ) : options.isError ? (
        // Retrying refetches the board too: after a reset the visit is gone from it, and the dialog closes.
        <ErrorBox
          error={options.error}
          onRetry={() => void refreshVisits(queryClient)}
        />
      ) : options.data.slots.length === 0 ? (
        <p>Ei vapaita aikoja seuraavan neljän viikon aikana.</p>
      ) : (
        <div className="flex flex-wrap gap-2">
          {options.data.slots.map((slot) => (
            <Button
              key={`${slot.date} ${slot.startTime}`}
              variant="outline"
              disabled={busy}
              onClick={() => void onMove(slot)}
              aria-label={`Siirrä ${slotLabel(slot)}`}
            >
              {movingTo?.date === slot.date &&
              movingTo.startTime === slot.startTime
                ? "Siirretään…"
                : slotLabel(slot)}
            </Button>
          ))}
        </div>
      )}
      <MoveForm busy={busy} onMove={onMove} />
    </>
  )
}

/** A time of the supervisor's own: native inputs, so a phone opens its own pickers. */
function MoveForm({
  busy,
  onMove,
}: {
  busy: boolean
  onMove: (slot: Slot) => Promise<MoveFieldError[]>
}) {
  const form = useForm<MoveFormInput, unknown, Slot>({
    resolver: zodResolver(MoveFormSchema),
    defaultValues: { date: "", startTime: "" },
  })

  async function submit(slot: Slot) {
    const fieldErrors = await onMove(slot)
    fieldErrors.forEach(({ name, message }) => form.setError(name, { message }))
  }

  return (
    <form
      noValidate
      onSubmit={form.handleSubmit(submit)}
      className="flex flex-col gap-3 pt-2"
    >
      <p className="text-muted-foreground">Tai valitse päivä ja aika itse:</p>
      {/* A row each on a phone: on an iPhone the empty native date and time fields have a minimum width of their own,
          and side by side they overlapped (decision 12 of milestone 4b). */}
      <FieldGroup className="grid gap-3 sm:grid-cols-2">
        <Controller
          name="date"
          control={form.control}
          render={({ field, fieldState }) => (
            <Field data-invalid={fieldState.invalid}>
              <FieldLabel htmlFor="move-date">Päivämäärä</FieldLabel>
              <Input
                {...field}
                id="move-date"
                type="date"
                aria-invalid={fieldState.invalid}
              />
              <FieldError errors={[fieldState.error]} />
            </Field>
          )}
        />
        <Controller
          name="startTime"
          control={form.control}
          render={({ field, fieldState }) => (
            <Field data-invalid={fieldState.invalid}>
              <FieldLabel htmlFor="move-start">Aloitusaika</FieldLabel>
              <Input
                {...field}
                id="move-start"
                type="time"
                aria-invalid={fieldState.invalid}
              />
              <FieldError errors={[fieldState.error]} />
            </Field>
          )}
        />
      </FieldGroup>
      <Button
        type="submit"
        variant="outline-primary"
        disabled={busy}
        className="md:self-start"
      >
        {form.formState.isSubmitting ? "Siirretään…" : "Siirrä"}
      </Button>
    </form>
  )
}

/**
 * Peru käynti, the last resort for an open visit: a quiet text button that turns into the confirmation in place,
 * with no second dialog on top of the sheet. The focus follows each switch: to "Takaisin", the safe choice, when the
 * confirmation appears, and back to "Peru käynti" after "Takaisin".
 */
function CancelSection({
  busy,
  cancelling,
  problem,
  onCancel,
}: {
  busy: boolean
  cancelling: boolean
  problem: Problem | null
  onCancel: () => void
}) {
  const [step, setStep] = useState<"button" | "confirm" | "back">("button")
  return (
    <div className="flex flex-col gap-2">
      <Separator />
      {problem && <ProblemAlert problem={problem} />}
      {step === "confirm" ? (
        <div className="flex flex-col gap-2">
          <p className="font-medium">Perutaanko käynti?</p>
          <p className="text-muted-foreground">
            Peruttua käyntiä ei voi palauttaa.
          </p>
          <div className="flex flex-wrap gap-2">
            <Button variant="destructive" disabled={busy} onClick={onCancel}>
              {cancelling ? "Perutaan…" : "Peru käynti"}
            </Button>
            <Button
              variant="outline"
              disabled={busy}
              autoFocus
              onClick={() => setStep("back")}
            >
              Takaisin
            </Button>
          </div>
        </div>
      ) : (
        <Button
          variant="link"
          className="self-start px-0"
          disabled={busy}
          autoFocus={step === "back"}
          onClick={() => setStep("confirm")}
        >
          Peru käynti
        </Button>
      )}
    </div>
  )
}

function ProblemAlert({ problem }: { problem: Problem }) {
  return (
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
  )
}
