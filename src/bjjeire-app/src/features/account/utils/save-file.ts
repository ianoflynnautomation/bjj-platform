/** Long enough for every browser to start the download before the URL goes. */
const REVOKE_AFTER_MS = 10_000

/**
 * Saves text as a file through a temporary link: the export needs the
 * account's token, so a plain link cannot fetch it. The link is in the page
 * while it is clicked, and its URL is revoked later: Safari drops a download
 * whose URL is revoked as soon as the click returns.
 */
export function saveFile(text: string, fileName: string, type: string): void {
  const url = URL.createObjectURL(new Blob([text], { type }))
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  link.hidden = true
  document.body.append(link)
  link.click()
  link.remove()
  setTimeout(() => URL.revokeObjectURL(url), REVOKE_AFTER_MS)
}
