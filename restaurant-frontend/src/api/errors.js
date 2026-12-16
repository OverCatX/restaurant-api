// Turns an API error into text that is safe and useful to show the user.
// Validation errors (400) come back as { field: message }.
export function errorMessage(err, fallback) {
  const data = err?.response?.data
  if (data && typeof data === 'object' && !Array.isArray(data)) {
    const messages = Object.values(data).filter((v) => typeof v === 'string')
    if (messages.length) return messages.join(' · ')
  }
  if (typeof data === 'string' && data.length < 200) return data
  return fallback
}
