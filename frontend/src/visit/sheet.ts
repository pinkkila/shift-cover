/**
 * The visit dialog's placement: a full-height sheet on a phone, a dialog from 768 px. The same Base UI dialog, only
 * placed differently, so it closes the same way everywhere (decision 12 of milestone 2). Its body scrolls and its
 * footer stays at the bottom of the screen, as in every dialog (`DialogBody`).
 */
export const SHEET_ON_PHONE =
  "top-0 left-0 h-dvh max-h-none max-w-none translate-x-0 translate-y-0 rounded-none sm:max-w-none " +
  "md:top-1/2 md:left-1/2 md:h-auto md:max-h-[85dvh] md:max-w-lg md:-translate-x-1/2 md:-translate-y-1/2 " +
  "md:rounded-xl"
