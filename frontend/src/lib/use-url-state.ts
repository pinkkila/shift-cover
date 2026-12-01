import { useEffect, useMemo, useSyncExternalStore } from "react"

import * as urlState from "@/lib/url-state"
import type { HistoryStep, UrlState } from "@/lib/url-state"

// The URL is the only source of the board's date and the open dialog: components read it through this hook and
// never keep a copy in React state. pushState and replaceState fire no event, so the hook is told about its own
// changes, and about Back and Forward through popstate.

const listeners = new Set<() => void>()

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
  closeDialog() {
    apply([urlState.closeDialog(location.href, history.state)])
  },
}

/** The date and the open dialog from the URL, and the actions that change them. The actions never change. */
export function useUrlState(): UrlState & typeof actions {
  const search = useSyncExternalStore(subscribe, getSearch)
  const state = useMemo(() => urlState.readUrlState(search), [search])

  useEffect(() => {
    const step = urlState.dropInvalidDialog(location.href, history.state)
    if (step) {
      apply([step])
    }
  }, [search])

  return { ...state, ...actions }
}
