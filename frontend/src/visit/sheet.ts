// The layout the visit dialog and the message dialog share.

/** 44 px touch targets on a phone. */
export const TOUCH = "h-11 md:h-8"

/**
 * A full-height sheet on a phone, a dialog from 768 px. The same Base UI dialog, only placed differently, so it
 * closes the same way everywhere (decision 12 of milestone 2). `content-start` keeps the rows at the top of the tall
 * sheet.
 */
export const SHEET_ON_PHONE =
  "top-0 left-0 h-dvh max-w-none translate-x-0 translate-y-0 content-start overflow-y-auto rounded-none " +
  "sm:max-w-none md:top-1/2 md:left-1/2 md:h-auto md:max-h-[85dvh] md:max-w-lg md:-translate-x-1/2 " +
  "md:-translate-y-1/2 md:rounded-xl"
