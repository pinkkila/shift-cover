import { zodResolver } from "@hookform/resolvers/zod"
import { useRef, useState } from "react"
import { Controller, useForm } from "react-hook-form"

import {
  ABSENCE_TYPES,
  AbsenceFormSchema,
  type AbsenceFormInput,
  absenceSavedToast,
  blankValues,
  exampleValues,
  saveErrors,
} from "@/absence/absence-form"
import {
  type ReportAbsenceRequest,
  useDayBoard,
  useReportAbsence,
  useScenario,
} from "@/api/queries"
import { Alert, AlertDescription } from "@/components/ui/alert"
import { Button } from "@/components/ui/button"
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
  FieldDescription,
  FieldError,
  FieldGroup,
  FieldLabel,
} from "@/components/ui/field"
import { Input } from "@/components/ui/input"
import { NativeSelect, NativeSelectOption } from "@/components/ui/native-select"
import { Skeleton } from "@/components/ui/skeleton"
import { toast } from "@/components/ui/toast"
import { parseIsoDate } from "@/lib/dates"
import { useUrlState } from "@/lib/use-url-state"

type Kind = "absence" | "example"

/**
 * "Ilmoita poissaolo", open while the URL has `?dialog=absence`, or `?dialog=example` when "Aloita esimerkki"
 * opened it filled in for the example. Closing it, with a button, Escape or the phone's Back, goes through the URL
 * (decision 12 of milestone 2).
 */
export function AbsenceDialog({ boardDate }: { boardDate: string }) {
  const url = useUrlState()
  // Focus starts on the first field, Siivooja. While the cleaners load it is disabled, and the default would skip to
  // "Alkaen", so the dialog itself takes the focus instead.
  const popupRef = useRef<HTMLDivElement>(null)
  const scenario = useScenario()
  const openKind: Kind | null =
    url.dialog?.kind === "absence" || url.dialog?.kind === "example"
      ? url.dialog.kind
      : null

  // While the dialog animates closed, it keeps the form it had, instead of switching to a blank one.
  const [shownKind, setShownKind] = useState(openKind)
  if (openKind !== null && openKind !== shownKind) {
    setShownKind(openKind)
  }

  // The example's values come from the scenario. If it can't be loaded, the blank form is still usable.
  const values =
    shownKind !== "example"
      ? blankValues(boardDate)
      : scenario.data
        ? exampleValues(scenario.data)
        : scenario.isError
          ? blankValues(boardDate)
          : null

  return (
    <Dialog
      open={openKind !== null}
      onOpenChange={(open) => {
        if (!open) {
          url.closeDialog()
        }
      }}
    >
      <DialogContent
        ref={popupRef}
        initialFocus={() =>
          popupRef.current?.querySelector<HTMLElement>(
            "#absence-cleaner:enabled"
          ) ?? popupRef.current
        }
      >
        <DialogHeader>
          <DialogTitle>Ilmoita poissaolo</DialogTitle>
          <DialogDescription>
            Siivoojan käynnit poissaolon aikana merkitään avoimiksi, ja niille
            etsitään tuuraaja.
          </DialogDescription>
        </DialogHeader>
        {values ? (
          <AbsenceForm
            key={shownKind}
            defaultValues={values}
            onSaved={url.closeDialog}
          />
        ) : (
          <FormSkeleton />
        )}
      </DialogContent>
    </Dialog>
  )
}

/** While the example's scenario loads: one bar per field. */
function FormSkeleton() {
  return (
    <DialogBody aria-busy="true" aria-label="Ladataan">
      {Array.from({ length: 4 }, (_, index) => (
        <Skeleton key={index} className="h-11 w-full md:h-8" />
      ))}
    </DialogBody>
  )
}

/**
 * Mounted each time the dialog opens, so it always starts from the values it opened with: the board's date, or the
 * example.
 */
function AbsenceForm({
  defaultValues,
  onSaved,
}: {
  defaultValues: AbsenceFormInput
  onSaved: () => void
}) {
  const cleaners = useCleaners()
  const report = useReportAbsence()
  const [formErrors, setFormErrors] = useState<string[]>([])
  const form = useForm<AbsenceFormInput, unknown, ReportAbsenceRequest>({
    resolver: zodResolver(AbsenceFormSchema),
    defaultValues,
  })

  async function save(request: ReportAbsenceRequest) {
    setFormErrors([])
    try {
      const response = await report.mutateAsync(request)
      toast.add({
        ...absenceSavedToast(response.affectedVisits.length),
        type: "success",
      })
      onSaved()
    } catch (error) {
      const shown = saveErrors(error)
      shown.fields.forEach(({ name, message }) =>
        form.setError(name, { message })
      )
      setFormErrors(shown.form)
    }
  }

  // The form fills the rest of the dialog, so on a short screen its fields scroll and its buttons stay in view.
  return (
    <form
      noValidate
      onSubmit={form.handleSubmit(save)}
      className="flex min-h-0 flex-1 flex-col gap-4"
    >
      <DialogBody>
        <FieldGroup>
          <Controller
            name="cleanerId"
            control={form.control}
            render={({ field, fieldState }) => (
              <Field data-invalid={fieldState.invalid}>
                <FieldLabel htmlFor="absence-cleaner">Siivooja</FieldLabel>
                <NativeSelect
                  {...field}
                  id="absence-cleaner"
                  aria-invalid={fieldState.invalid}
                  disabled={!cleaners.list}
                  className="w-full"
                >
                  <NativeSelectOption value="">
                    {cleaners.placeholder}
                  </NativeSelectOption>
                  {cleaners.list?.map((cleaner) => (
                    <NativeSelectOption
                      key={cleaner.id}
                      value={String(cleaner.id)}
                    >
                      {cleaner.firstName}
                    </NativeSelectOption>
                  ))}
                </NativeSelect>
                <FieldError errors={[fieldState.error]} />
              </Field>
            )}
          />
          <Controller
            name="startDate"
            control={form.control}
            render={({ field, fieldState }) => (
              <Field data-invalid={fieldState.invalid}>
                <FieldLabel htmlFor="absence-start">Alkaen</FieldLabel>
                <Input
                  {...field}
                  id="absence-start"
                  type="date"
                  aria-invalid={fieldState.invalid}
                  onChange={(event) => {
                    field.onChange(event)
                    // A later start takes the end with it, so the range never turns backwards by accident.
                    const start = event.target.value
                    if (
                      parseIsoDate(start) &&
                      form.getValues("endDate") < start
                    ) {
                      form.setValue("endDate", start)
                    }
                  }}
                />
                <FieldError errors={[fieldState.error]} />
              </Field>
            )}
          />
          <Controller
            name="endDate"
            control={form.control}
            render={({ field, fieldState }) => (
              <Field data-invalid={fieldState.invalid}>
                <FieldLabel htmlFor="absence-end">Päättyen</FieldLabel>
                <Input
                  {...field}
                  id="absence-end"
                  type="date"
                  aria-invalid={fieldState.invalid}
                />
                <FieldError errors={[fieldState.error]} />
              </Field>
            )}
          />
          <Controller
            name="type"
            control={form.control}
            render={({ field, fieldState }) => (
              <Field data-invalid={fieldState.invalid}>
                <FieldLabel htmlFor="absence-type">
                  Poissaolon tyyppi
                </FieldLabel>
                <NativeSelect
                  {...field}
                  id="absence-type"
                  aria-invalid={fieldState.invalid}
                  aria-describedby="absence-type-description"
                  className="w-full"
                >
                  <NativeSelectOption value="">
                    Valitse poissaolon tyyppi
                  </NativeSelectOption>
                  {ABSENCE_TYPES.map((type) => (
                    <NativeSelectOption key={type.value} value={type.value}>
                      {type.label}
                    </NativeSelectOption>
                  ))}
                </NativeSelect>
                <FieldDescription id="absence-type-description">
                  Syytä ei kysytä, eikä tyyppiä näytetä päivänäkymässä.
                </FieldDescription>
                <FieldError errors={[fieldState.error]} />
              </Field>
            )}
          />
        </FieldGroup>
        {formErrors.length > 0 && (
          <Alert variant="destructive">
            <AlertDescription>
              {formErrors.map((message) => (
                <p key={message}>{message}</p>
              ))}
            </AlertDescription>
          </Alert>
        )}
      </DialogBody>
      <DialogFooter>
        <DialogClose render={<Button type="button" variant="outline" />}>
          Peruuta
        </DialogClose>
        <Button type="submit" disabled={form.formState.isSubmitting}>
          {form.formState.isSubmitting ? "Tallennetaan…" : "Tallenna"}
        </Button>
      </DialogFooter>
    </form>
  )
}

/**
 * The cleaners from the scenario date's board: it is always a weekday, so the board is fetched (the board skips
 * weekends), and it is usually already loaded.
 */
function useCleaners() {
  const scenario = useScenario()
  const board = useDayBoard(scenario.data?.date)
  const failed = scenario.isError || board.isError
  return {
    list: board.data?.cleaners,
    placeholder: board.data
      ? "Valitse siivooja"
      : failed
        ? "Siivoojia ei saatu ladattua"
        : "Ladataan…",
  }
}
