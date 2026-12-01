import { ChevronLeft, ChevronRight } from "lucide-react"

import { Button } from "@/components/ui/button"
import { addDays, formatDay, parseIsoDate } from "@/lib/dates"

/**
 * Previous day, the day itself and next day. The day is a native date input laid over the Finnish label, so a tap
 * opens the phone's own date picker and its value is already "YYYY-MM-DD".
 */
export function DateNav({
  date,
  onChange,
}: {
  date: string
  onChange: (date: string) => void
}) {
  return (
    <nav aria-label="Päivän valinta" className="flex items-center gap-2">
      <Button
        variant="outline"
        size="icon"
        aria-label="Edellinen päivä"
        onClick={() => onChange(addDays(date, -1))}
      >
        <ChevronLeft />
      </Button>
      <label className="relative flex h-11 min-w-36 items-center justify-center rounded-lg border px-3 text-sm font-medium has-focus-visible:border-ring has-focus-visible:ring-3 has-focus-visible:ring-ring/50 md:h-8">
        <span>{formatDay(date)}</span>
        <input
          type="date"
          aria-label="Valitse päivä"
          className="absolute inset-0 cursor-pointer opacity-0"
          value={date}
          onClick={(event) => {
            try {
              event.currentTarget.showPicker()
            } catch {
              // Not supported or not allowed here: the input still works with the keyboard.
            }
          }}
          onChange={(event) => {
            if (parseIsoDate(event.target.value)) {
              onChange(event.target.value)
            }
          }}
        />
      </label>
      <Button
        variant="outline"
        size="icon"
        aria-label="Seuraava päivä"
        onClick={() => onChange(addDays(date, 1))}
      >
        <ChevronRight />
      </Button>
    </nav>
  )
}
