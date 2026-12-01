import { describe, expect, it } from "vitest"

import type { CustomerMessage } from "@/api/schemas"
import type { Dialog } from "@/lib/url-state"
import { messageDialogState } from "@/visit/message-dialog"

const MESSAGE: CustomerMessage = {
  firstName: "Liisa",
  phone: "040 000 0001",
  text: "Hei Liisa! Käyntisi on siirretty: ti 1.12. klo 12.00.",
}

describe("messageDialogState", () => {
  it("is open while the URL has the dialog and the message is in memory", () => {
    expect(messageDialogState({ kind: "message" }, MESSAGE)).toBe("open")
  })

  it("drops the parameter after a reload, because the message is never stored", () => {
    expect(messageDialogState({ kind: "message" }, null)).toBe("drop")
  })

  it.each<[string, Dialog | null]>([
    ["no dialog", null],
    ["the visit dialog", { kind: "visit", visitId: 41 }],
    ["the absence dialog", { kind: "absence" }],
  ])("is closed with %s, even with a message in memory", (_, dialog) => {
    expect(messageDialogState(dialog, MESSAGE)).toBe("closed")
  })
})
