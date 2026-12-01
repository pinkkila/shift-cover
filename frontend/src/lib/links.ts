/**
 * A plain left click, which the app handles itself with `pushState`. A click with a modifier or the middle button
 * is left to the browser, so a link still opens in a new tab or window.
 */
export function isPlainClick(event: {
  button: number
  metaKey: boolean
  ctrlKey: boolean
  shiftKey: boolean
  altKey: boolean
}): boolean {
  return (
    event.button === 0 &&
    !event.metaKey &&
    !event.ctrlKey &&
    !event.shiftKey &&
    !event.altKey
  )
}
