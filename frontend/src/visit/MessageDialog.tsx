import { useEffect, useState } from "react"

import type { CustomerMessage } from "@/api/schemas"
import { Button } from "@/components/ui/button"
import {
  Dialog,
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog"
import { toast } from "@/components/ui/toast"
import { useUrlState } from "@/lib/use-url-state"
import { messageDialogState } from "@/visit/message-dialog"
import { SHEET_ON_PHONE, TOUCH } from "@/visit/sheet"

/** How long the copy button says "Kopioitu". */
const COPIED_MS = 2000

/**
 * "Muutos tallennettu": the message drafted for the customer after a change, open while the URL has
 * `?dialog=message`. The supervisor copies it into whatever they send messages with; nothing is sent from here.
 */
export function MessageDialog() {
  const url = useUrlState()
  const state = messageDialogState(url.dialog, url.message)

  const { closeDialog } = url
  useEffect(() => {
    if (state === "drop") {
      closeDialog()
    }
  }, [state, closeDialog])

  // The message stays in memory after the dialog closes, so it keeps showing while the dialog animates closed.
  return (
    <Dialog
      open={state === "open"}
      onOpenChange={(open) => {
        if (!open) {
          url.closeDialog()
        }
      }}
    >
      <DialogContent className={SHEET_ON_PHONE}>
        {url.message && <MessageDetails message={url.message} />}
      </DialogContent>
    </Dialog>
  )
}

function MessageDetails({ message }: { message: CustomerMessage }) {
  return (
    <>
      <DialogHeader>
        <DialogTitle>Muutos tallennettu</DialogTitle>
        <DialogDescription>
          Viesti asiakkaalle: {message.firstName}, {message.phone}
        </DialogDescription>
      </DialogHeader>
      {/* Plain text, never HTML, and selectable, so it can be copied by hand if the button fails. */}
      <p className="rounded-lg border bg-muted/50 p-3 whitespace-pre-line select-text">
        {message.text}
      </p>
      <div className="flex flex-wrap justify-between gap-2">
        <CopyButton text={message.text} />
        <DialogClose render={<Button className={TOUCH} />}>Valmis</DialogClose>
      </div>
      <p className="text-muted-foreground">
        Lähetys hoidettaisiin erillisellä viestipalvelulla, jota tässä demossa
        ei ole.
      </p>
    </>
  )
}

function CopyButton({ text }: { text: string }) {
  const [copied, setCopied] = useState(false)

  useEffect(() => {
    if (!copied) {
      return
    }
    const timer = setTimeout(() => setCopied(false), COPIED_MS)
    return () => clearTimeout(timer)
  }, [copied])

  async function copy() {
    try {
      // Only on HTTPS and localhost: elsewhere `navigator.clipboard` is undefined, and this throws.
      await navigator.clipboard.writeText(text)
      setCopied(true)
    } catch {
      toast.add({
        title: "Kopiointi ei onnistunut.",
        description: "Valitse teksti ja kopioi se itse.",
        type: "error",
      })
    }
  }

  return (
    <Button variant="outline" className={TOUCH} onClick={() => void copy()}>
      {copied ? "Kopioitu" : "Kopioi viesti"}
    </Button>
  )
}
