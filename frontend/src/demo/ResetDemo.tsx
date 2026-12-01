import { useState } from "react"

import { useResetDemo } from "@/api/queries"
import { Alert, AlertDescription } from "@/components/ui/alert"
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from "@/components/ui/alert-dialog"
import { Button } from "@/components/ui/button"
import { toast } from "@/components/ui/toast"
import { resetErrorMessage } from "@/demo/reset-demo"
import { useUrlState } from "@/lib/use-url-state"

/** 44 px touch targets on a phone. */
const TOUCH = "h-11 md:h-8"

/**
 * "Nollaa demo" in the header, on both views, and its confirmation, open while the URL has `?dialog=reset`. An alert
 * dialog, because the reset can't be undone and changes the demo for everyone: it announces itself as one and doesn't
 * close on a tap outside it. Closing it, with "Peruuta", Escape or the phone's Back, goes through the URL.
 */
export function ResetDemo() {
  const url = useUrlState()
  return (
    <>
      <Button variant="outline" className={TOUCH} onClick={url.openResetDialog}>
        Nollaa demo
      </Button>
      <AlertDialog
        open={url.dialog?.kind === "reset"}
        onOpenChange={(open) => {
          if (!open) {
            url.closeDialog()
          }
        }}
      >
        <AlertDialogContent>
          <ResetConfirmation onDone={url.closeDialog} />
        </AlertDialogContent>
      </AlertDialog>
    </>
  )
}

/** Mounted each time the dialog opens, so an earlier failure's message never shows again. */
function ResetConfirmation({ onDone }: { onDone: () => void }) {
  const reset = useResetDemo()
  const [error, setError] = useState<string | null>(null)

  async function confirm() {
    setError(null)
    try {
      // Resolves once everything on the screen has been fetched again.
      await reset.mutateAsync()
    } catch (failure) {
      setError(resetErrorMessage(failure))
      return
    }
    // The view and the date stay as they were; "Aloita esimerkki" takes the reviewer to the example.
    onDone()
    toast.add({ title: "Demo nollattiin.", type: "success" })
  }

  return (
    <>
      <AlertDialogHeader>
        <AlertDialogTitle>Nollataanko demo?</AlertDialogTitle>
        <AlertDialogDescription>
          Kaikki muutokset poistuvat kaikilta kokeilijoilta.
        </AlertDialogDescription>
      </AlertDialogHeader>
      {error && (
        <Alert variant="destructive">
          <AlertDescription>{error}</AlertDescription>
        </Alert>
      )}
      <AlertDialogFooter>
        <AlertDialogCancel className={TOUCH} disabled={reset.isPending}>
          Peruuta
        </AlertDialogCancel>
        <AlertDialogAction
          variant="destructive"
          className={TOUCH}
          disabled={reset.isPending}
          onClick={() => void confirm()}
        >
          {reset.isPending ? "Nollataan…" : "Nollaa demo"}
        </AlertDialogAction>
      </AlertDialogFooter>
    </>
  )
}
