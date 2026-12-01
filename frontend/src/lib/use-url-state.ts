import { useEffect, useMemo, useSyncExternalStore } from "react"

import type { CustomerMessage } from "@/api/schemas"
import * as urlState from "@/lib/url-state"
import type { HistoryStep, UrlState } from "@/lib/url-state"

// The URL is the only source of the board's date, the view and the open dialog: components read it through this
// hook and never keep a copy in React state. pushState and replaceState fire no event, so the hook is told about its
// own changes, and about Back and Forward through popstate.

const listeners = new Set<() => void>()

/**
 * A Back is on its way: until its popstate, the URL still shows the dialog. Closing again in that moment would go
 * back twice and could leave the demo, e.g. when a failed action closes the dialog and the refetched board then
 * no longer has the visit (decision 12), or when React's StrictMode runs an effect twice.
 */
let backPending = false

/**
 * The message of the last change, for the message dialog. Only in memory, never in the URL or `history.state`
 * (decision 10 of milestone 3): drafted messages aren't stored, and a reload forgets it.
 */
let message: CustomerMessage | null = null

function subscribe(listener: () => void): () => void {
  listeners.add(listener)
  window.addEventListener("popstate", listener)
  return () => {
    listeners.delete(listener)
    window.removeEventListener("popstate", listener)
  }
}

function getSearch(): string {
  return window.location.search
}

function getMessage(): CustomerMessage | null {
  return message
}

function apply(steps: HistoryStep[]): void {
  for (const step of steps) {
    switch (step.kind) {
      case "push":
        window.history.pushState(step.state, "", step.url)
        break
      case "replace":
        window.history.replaceState(step.state, "", step.url)
        break
      case "back":
        // The URL changes later, with a popstate event, which re-renders the readers.
        backPending = true
        window.addEventListener(
          "popstate",
          () => {
            backPending = false
          },
          { once: true }
        )
        window.history.back()
        break
    }
  }
  listeners.forEach((listener) => listener())
}

const actions = {
  setDate(date: string) {
    apply([urlState.changeDate(location.href, history.state, date)])
  },
  openVisit(visitId: number, date: string) {
    apply(urlState.openVisit(location.href, history.state, visitId, date))
  },
  openAbsenceDialog() {
    apply([urlState.openAbsenceDialog(location.href)])
  },
  openResetDialog() {
    apply([urlState.openResetDialog(location.href)])
  },
  /** "Aloita esimerkki": the absence dialog filled in for the example, on the scenario date. */
  openExample(scenarioDate: string) {
    apply(urlState.openExample(location.href, history.state, scenarioDate))
  },
  showView(view: urlState.View) {
    const step = urlState.showView(location.href, view)
    if (step) {
      apply([step])
    }
  },
  showDay(date: string) {
    apply([urlState.showDay(location.href, date)])
  },
  /** After a change: the message dialog, on the visit's day now (decision 11 of milestone 3). */
  showMessage(
    customerMessage: CustomerMessage,
    boardDate: string,
    visitDate: string
  ) {
    // Before the steps notify the readers, so they never see the dialog's URL without its message.
    message = customerMessage
    apply(
      urlState.showMessage(location.href, history.state, boardDate, visitDate)
    )
  },
  closeDialog() {
    if (!backPending) {
      apply([urlState.closeDialog(location.href, history.state)])
    }
  },
}

/**
 * The date and the open dialog from the URL, the message of the last change, and the actions that change them. The
 * actions never change.
 */
export function useUrlState(): UrlState & {
  message: CustomerMessage | null
} & typeof actions {
  const search = useSyncExternalStore(subscribe, getSearch)
  const shownMessage = useSyncExternalStore(subscribe, getMessage)
  const state = useMemo(() => urlState.readUrlState(search), [search])

  useEffect(() => {
    const step = urlState.dropInvalidDialog(location.href, history.state)
    if (step) {
      apply([step])
    }
  }, [search])

  return { ...state, message: shownMessage, ...actions }
}
