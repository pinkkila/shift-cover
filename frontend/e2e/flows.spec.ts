import type { Page } from "@playwright/test"

import { expect, scenarioDate, test } from "./fixtures.ts"

// The two main flows, found by role and Finnish name as a user finds them. They work on any day: the suggestions
// and the free times depend on today, so the tests read them from the page. DemoScenarioTests pins the details.

/**
 * The visit dialog, by one of its sections. Its name is the customer's, which the test doesn't know beforehand, and
 * a toast is a dialog too (Base UI), so "the dialog" alone may find two.
 */
function visitDialog(page: Page, section: string) {
  return page
    .getByRole("dialog")
    .filter({ has: page.getByRole("heading", { name: section }) })
}

test("the exception: Aino's absence from the hint, and her first visit to the top suggestion", async ({
  page,
  request,
}) => {
  const date = await scenarioDate(request)
  await page.goto("/")

  // "Aloita esimerkki" opens the absence dialog, filled in for the example.
  const hint = page.getByRole("note", { name: "Kokeile näin" })
  await hint.getByRole("button", { name: "Aloita esimerkki" }).click()
  const absence = page.getByRole("dialog", { name: "Ilmoita poissaolo" })
  await expect(
    absence.getByLabel("Siivooja").locator("option:checked")
  ).toHaveText("Aino")
  await expect(absence.getByLabel("Alkaen")).toHaveValue(date)
  await expect(absence.getByLabel("Päättyen")).toHaveValue(date)
  await expect(absence.getByLabel("Poissaolon tyyppi")).toHaveValue(
    "SICK_LEAVE"
  )
  await absence.getByRole("button", { name: "Tallenna" }).click()
  await expect(absence).toBeHidden()
  await expect(hint).toContainText("Ainon poissaolo on jo ilmoitettu.")

  // The most urgent open visit, and its top suggestion.
  const panel = page.getByRole("region", { name: /^Avoimet käynnit/ })
  await panel.getByRole("button").first().click()
  const visit = visitDialog(page, "Tuuraajat")
  const customer = await visit.getByRole("heading", { level: 2 }).innerText()
  const choose = visit.getByRole("button", { name: /^Valitse / }).first()
  const tuuraaja = (await choose.getAttribute("aria-label"))!.replace(
    "Valitse ",
    ""
  )
  await choose.click()

  const message = page.getByRole("dialog", { name: "Muutos tallennettu" })
  await expect(message).toContainText(`hoitaa tuuraajana ${tuuraaja}.`)
  await message.getByRole("button", { name: "Valmis" }).click()
  await expect(message).toBeHidden()

  // The visit is now on the tuuraaja's row, with the badge.
  const lastName = customer.split(" ").at(-1)!
  const row = page.getByRole("group", { name: tuuraaja })
  await expect(
    row.getByRole("button").filter({ hasText: lastName })
  ).toContainText("Tuuraaja")
})

test("the normal workflow: Back closes a visit, and a visit moves to a suggested time", async ({
  page,
  request,
}) => {
  const date = await scenarioDate(request)
  await page.goto("/")
  const day = page.getByLabel("Valitse päivä")
  await expect(day).toHaveValue(date)

  // The scenario day is fixed, so the test can name Bea. Her first visit is with its vakiosiivooja.
  const bea = page.getByRole("group", { name: "Bea" })
  await bea.getByRole("button").first().click()
  const visit = visitDialog(page, "Siirrä toiseen aikaan")
  const customer = await visit.getByRole("heading", { level: 2 }).innerText()

  // The phone's Back closes the dialog and stays on the board, on the same day.
  await page.goBack()
  await expect(visit).toBeHidden()
  await expect(day).toHaveValue(date)
  await expect(bea).toBeVisible()

  // Moved to the first suggested time, e.g. "ti 1.12. 8.00".
  await bea.getByRole("button").first().click()
  const slot = visit.getByRole("button", { name: /^Siirrä / }).first()
  const [weekday, dayAndMonth, time] = (await slot.getAttribute("aria-label"))!
    .replace("Siirrä ", "")
    .split(" ")
  await slot.click()

  const message = page.getByRole("dialog", { name: "Muutos tallennettu" })
  await expect(message).toContainText(
    `Käyntisi on siirretty: ${weekday} ${dayAndMonth} klo ${time}.`
  )
  await message.getByRole("button", { name: "Valmis" }).click()
  await expect(message).toBeHidden()

  // "Valmis" shows the visit's new day, with the visit at its new time on Bea's row.
  await expect(
    page.getByRole("navigation", { name: "Päivän valinta" })
  ).toContainText(`${weekday} ${dayAndMonth}`)
  const lastName = customer.split(" ").at(-1)!
  await expect(
    bea
      .getByRole("button")
      .filter({ hasText: `${time}–` })
      .filter({ hasText: lastName })
  ).toBeVisible()
})
