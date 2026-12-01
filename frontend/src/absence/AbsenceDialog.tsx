import { zodResolver } from "@hookform/resolvers/zod"
import { useState } from "react"
import { Controller, useForm } from "react-hook-form"

import {
  ABSENCE_TYPES,
  AbsenceFormSchema,
  type AbsenceFormInput,
  absenceSavedToast,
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
import { toast } from "@/components/ui/toast"
import { parseIsoDate } from "@/lib/dates"
import { useUrlState } from "@/lib/use-url-state"

// 44 px touch targets on a phone. The native select's height is on its inner element.
const TOUCH_INPUT = "h-11 md:h-8"
const TOUCH_SELECT =
  "w-full *:data-[slot=native-select]:h-11 md:*:data-[slot=native-select]:h-8"

/**
 * "Ilmoita poissaolo", open while the URL has `?dialog=absence`. Closing it, with a button, Escape or the phone's
 * Back, goes through the URL (decision 12).
 */
export function AbsenceDialog({ boardDate }: { boardDate: string }) {
  const url = useUrlState()
  return (
    <Dialog
      open={url.dialog?.kind === "absence"}
      onOpenChange={(open) => {
        if (!open) {
          url.closeDialog()
        }
      }}
    >
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Ilmoita poissaolo</DialogTitle>
          <DialogDescription>
            Siivoojan käynnit poissaolon aikana merkitään avoimiksi, ja niille
            etsitään tuuraaja.
          </DialogDescription>
        </DialogHeader>
        <AbsenceForm boardDate={boardDate} onSaved={url.closeDialog} />
      </DialogContent>
    </Dialog>
  )
}

/** Mounted each time the dialog opens, so it always starts from the board's date. */
function AbsenceForm({
  boardDate,
  onSaved,
}: {
  boardDate: string
  onSaved: () => void
}) {
  const cleaners = useCleaners()
  const report = useReportAbsence()
  const [formErrors, setFormErrors] = useState<string[]>([])
  const form = useForm<AbsenceFormInput, unknown, ReportAbsenceRequest>({
    resolver: zodResolver(AbsenceFormSchema),
    defaultValues: {
      cleanerId: "",
      startDate: boardDate,
      endDate: boardDate,
      type: "",
    },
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

  return (
    <form
      noValidate
      onSubmit={form.handleSubmit(save)}
      className="flex flex-col gap-4"
    >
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
                className={TOUCH_SELECT}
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
                className={TOUCH_INPUT}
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
                className={TOUCH_INPUT}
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
              <FieldLabel htmlFor="absence-type">Poissaolon tyyppi</FieldLabel>
              <NativeSelect
                {...field}
                id="absence-type"
                aria-invalid={fieldState.invalid}
                aria-describedby="absence-type-description"
                className={TOUCH_SELECT}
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
      <DialogFooter>
        <DialogClose
          render={
            <Button type="button" variant="outline" className={TOUCH_INPUT} />
          }
        >
          Peruuta
        </DialogClose>
        <Button
          type="submit"
          disabled={form.formState.isSubmitting}
          className={TOUCH_INPUT}
        >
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
