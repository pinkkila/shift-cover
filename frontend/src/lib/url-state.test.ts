import { describe, expect, it } from "vitest"

import {
  DIALOG_ENTRY,
  changeDate,
  closeDialog,
  dropInvalidDialog,
  isDialogEntry,
  openAbsenceDialog,
  openExample,
  openResetDialog,
  openVisit,
  readUrlState,
  showDay,
  showMessage,
  showView,
} from "@/lib/url-state"

const BASE = "https://example.com/"

describe("reading the URL", () => {
  it("reads a valid date and an open visit", () => {
    expect(readUrlState("?date=2026-12-02&visit=41")).toEqual({
      date: "2026-12-02",
      view: "board",
      dialog: { kind: "visit", visitId: 41 },
    })
  })

  it("reads Muutosloki, and keeps the board's date for when the board is shown again", () => {
    expect(readUrlState("?date=2026-12-02&view=log")).toEqual({
      date: "2026-12-02",
      view: "log",
      dialog: null,
    })
  })

  it.each(["", "?view=", "?view=board", "?view=other"])(
    "shows the board for %j, so an unknown view never leaves the page empty",
    (search) => {
      expect(readUrlState(search).view).toBe("board")
    }
  )

  it("opens no dialog in Muutosloki: the dialogs belong to the board", () => {
    expect(readUrlState("?view=log&visit=41").dialog).toBeNull()
    expect(readUrlState("?view=log&dialog=absence").dialog).toBeNull()
    expect(readUrlState("?view=log&dialog=example").dialog).toBeNull()
  })

  it.each(["?dialog=reset", "?view=log&dialog=reset"])(
    'reads the "Nollaa demo" confirmation on either view: %s',
    (search) => {
      expect(readUrlState(search).dialog).toEqual({ kind: "reset" })
    }
  )

  it("reads the absence dialog", () => {
    expect(readUrlState("?dialog=absence").dialog).toEqual({ kind: "absence" })
  })

  it("reads the example's absence dialog, so a reload keeps it filled in", () => {
    expect(readUrlState("?date=2026-12-01&dialog=example").dialog).toEqual({
      kind: "example",
    })
  })

  it("reads the message dialog", () => {
    expect(readUrlState("?date=2026-12-01&dialog=message").dialog).toEqual({
      kind: "message",
    })
  })

  it.each(["", "?view=log", "?date=", "?date=abc", "?date=2026-02-30"])(
    "has no date for %j, so the board opens on the scenario date",
    (search) => {
      expect(readUrlState(search).date).toBeNull()
    }
  )

  it.each([
    "?visit=abc",
    "?visit=0",
    "?visit=-1",
    "?visit=4.5",
    "?visit=",
    "?visit=1234567890123456",
    "?dialog=other",
  ])("opens no dialog for %j", (search) => {
    expect(readUrlState(search).dialog).toBeNull()
  })
})

describe("changing the date", () => {
  it("replaces the entry and keeps the rest of the URL and the history state", () => {
    expect(
      changeDate(`${BASE}?view=log&date=2026-11-30`, DIALOG_ENTRY, "2026-12-01")
    ).toEqual({
      kind: "replace",
      url: `${BASE}?view=log&date=2026-12-01`,
      state: DIALOG_ENTRY,
    })
  })
})

describe("opening a dialog", () => {
  it("replaces the date with the visit's date, then pushes the visit as a marked entry", () => {
    // Opened from the panel while the board shows another day.
    expect(
      openVisit(`${BASE}?date=2026-11-30`, null, 41, "2026-12-01")
    ).toEqual([
      { kind: "replace", url: `${BASE}?date=2026-12-01`, state: null },
      {
        kind: "push",
        url: `${BASE}?date=2026-12-01&visit=41`,
        state: DIALOG_ENTRY,
      },
    ])
  })

  it("sets the date even when the URL had none (the board was on the scenario date)", () => {
    expect(openVisit(BASE, null, 41, "2026-11-30")[1]).toMatchObject({
      url: `${BASE}?date=2026-11-30&visit=41`,
    })
  })

  it("pushes the absence dialog as a marked entry", () => {
    expect(openAbsenceDialog(`${BASE}?date=2026-11-30`)).toEqual({
      kind: "push",
      url: `${BASE}?date=2026-11-30&dialog=absence`,
      state: DIALOG_ENTRY,
    })
  })

  it('moves the board to the scenario date for "Aloita esimerkki", then pushes the example as a marked entry', () => {
    // The reviewer had browsed to another day.
    expect(openExample(`${BASE}?date=2026-12-03`, null, "2026-12-01")).toEqual([
      { kind: "replace", url: `${BASE}?date=2026-12-01`, state: null },
      {
        kind: "push",
        url: `${BASE}?date=2026-12-01&dialog=example`,
        state: DIALOG_ENTRY,
      },
    ])
    // So closing it goes back to the board on the scenario date.
    expect(
      closeDialog(`${BASE}?date=2026-12-01&dialog=example`, DIALOG_ENTRY)
    ).toEqual({ kind: "back" })
  })

  it("sets the scenario date for the example even when the URL had none", () => {
    expect(openExample(BASE, null, "2026-12-01")[1]).toMatchObject({
      url: `${BASE}?date=2026-12-01&dialog=example`,
    })
  })

  it.each([
    ["the board", "?date=2026-11-30"],
    ["Muutosloki", "?date=2026-11-30&view=log"],
  ])(
    'pushes the "Nollaa demo" confirmation as a marked entry on %s',
    (_, search) => {
      expect(openResetDialog(`${BASE}${search}`)).toEqual({
        kind: "push",
        url: `${BASE}${search}&dialog=reset`,
        state: DIALOG_ENTRY,
      })
    }
  )

  it("closes the confirmation in Muutosloki like on the board, and stays in the log", () => {
    const open = `${BASE}?date=2026-11-30&view=log&dialog=reset`

    expect(closeDialog(open, DIALOG_ENTRY)).toEqual({ kind: "back" })
    expect(closeDialog(open, null)).toEqual({
      kind: "replace",
      url: `${BASE}?date=2026-11-30&view=log`,
      state: null,
    })
  })
})

describe("closing a dialog", () => {
  it("goes back when the app pushed the entry, so no stale entry is left", () => {
    expect(
      closeDialog(`${BASE}?date=2026-11-30&visit=41`, DIALOG_ENTRY)
    ).toEqual({ kind: "back" })
  })

  it.each([
    ["a shared link or a new tab", null],
    ["someone else's history state", { other: true }],
  ])(
    "replaces the parameter away when opened from %s, because Back would leave the demo",
    (_, state) => {
      expect(closeDialog(`${BASE}?date=2026-11-30&visit=41`, state)).toEqual({
        kind: "replace",
        url: `${BASE}?date=2026-11-30`,
        state,
      })
    }
  )

  it("recognises only its own mark", () => {
    expect(isDialogEntry(DIALOG_ENTRY)).toBe(true)
    expect(isDialogEntry({ ...DIALOG_ENTRY })).toBe(true)
    expect(isDialogEntry(null)).toBe(false)
    expect(isDialogEntry("shiftCoverDialog")).toBe(false)
    expect(isDialogEntry({ shiftCoverDialog: "true" })).toBe(false)
  })
})

describe("showing the message after a change", () => {
  const VISIT_OPEN = `${BASE}?date=2026-12-01&visit=41`

  it("replaces the visit's entry on the same day and keeps its mark, so closing goes back to the board", () => {
    const steps = showMessage(
      VISIT_OPEN,
      DIALOG_ENTRY,
      "2026-12-01",
      "2026-12-01"
    )

    expect(steps).toEqual([
      {
        kind: "replace",
        url: `${BASE}?date=2026-12-01&dialog=message`,
        state: DIALOG_ENTRY,
      },
    ])
    expect(
      closeDialog(`${BASE}?date=2026-12-01&dialog=message`, DIALOG_ENTRY)
    ).toEqual({
      kind: "back",
    })
  })

  it("keeps a visit opened from a link unmarked, so closing the message replaces its parameter away", () => {
    expect(showMessage(VISIT_OPEN, null, "2026-12-01", "2026-12-01")).toEqual([
      {
        kind: "replace",
        url: `${BASE}?date=2026-12-01&dialog=message`,
        state: null,
      },
    ])
    expect(closeDialog(`${BASE}?date=2026-12-01&dialog=message`, null)).toEqual(
      {
        kind: "replace",
        url: `${BASE}?date=2026-12-01`,
        state: null,
      }
    )
  })

  it("after a move to another day, makes the visit's entry the board on that day and pushes the message on top", () => {
    expect(
      showMessage(VISIT_OPEN, DIALOG_ENTRY, "2026-12-01", "2026-12-03")
    ).toEqual([
      { kind: "replace", url: `${BASE}?date=2026-12-03`, state: null },
      {
        kind: "push",
        url: `${BASE}?date=2026-12-03&dialog=message`,
        state: DIALOG_ENTRY,
      },
    ])
  })

  it("keeps someone else's history state on the new day's board entry", () => {
    expect(
      showMessage(VISIT_OPEN, { other: true }, "2026-12-01", "2026-12-03")[0]
    ).toEqual({
      kind: "replace",
      url: `${BASE}?date=2026-12-03`,
      state: { other: true },
    })
  })
})

describe("switching the view", () => {
  it("pushes Muutosloki, keeping the board's date", () => {
    expect(showView(`${BASE}?date=2026-12-01`, "log")).toEqual({
      kind: "push",
      url: `${BASE}?date=2026-12-01&view=log`,
      state: null,
    })
  })

  it("pushes the board back without the view", () => {
    expect(showView(`${BASE}?date=2026-12-01&view=log`, "board")).toEqual({
      kind: "push",
      url: `${BASE}?date=2026-12-01`,
      state: null,
    })
  })

  it.each([
    ["the board", BASE, "board"],
    ["Muutosloki", `${BASE}?view=log`, "log"],
  ] as const)("takes no step when %s is already shown", (_, href, view) => {
    expect(showView(href, view)).toBeNull()
  })

  it('pushes the board on the entry\'s date for "Näytä päivä", so Back returns to the log', () => {
    expect(showDay(`${BASE}?date=2026-12-01&view=log`, "2026-12-03")).toEqual({
      kind: "push",
      url: `${BASE}?date=2026-12-03`,
      state: null,
    })
  })
})

describe("dropping a dialog parameter that opens nothing", () => {
  it.each(["?date=2026-11-30&visit=abc", "?date=2026-11-30&dialog=other"])(
    "removes it from %s",
    (search) => {
      expect(dropInvalidDialog(`${BASE}${search}`, null)).toEqual({
        kind: "replace",
        url: `${BASE}?date=2026-11-30`,
        state: null,
      })
    }
  )

  it("removes a dialog from Muutosloki and stays there", () => {
    expect(
      dropInvalidDialog(`${BASE}?date=2026-11-30&view=log&visit=41`, null)
    ).toEqual({
      kind: "replace",
      url: `${BASE}?date=2026-11-30&view=log`,
      state: null,
    })
  })

  it.each([
    "?date=2026-11-30",
    "?date=2026-11-30&visit=41",
    "?dialog=absence",
    "?dialog=example",
    "?dialog=message",
    "?dialog=reset",
    "?date=2026-11-30&view=log&dialog=reset",
  ])("leaves %s alone", (search) => {
    expect(dropInvalidDialog(`${BASE}${search}`, null)).toBeNull()
  })
})
