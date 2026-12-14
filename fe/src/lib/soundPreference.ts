const KEY = 'fish-caring:completion-sound'

/** Whether to play the "ting" when a task is completed. On unless the user turned it off on this device. */
export function isCompletionSoundOn(): boolean {
  try {
    return window.localStorage.getItem(KEY) !== 'off'
  } catch {
    return true
  }
}

export function setCompletionSound(on: boolean): void {
  try {
    if (on) window.localStorage.removeItem(KEY)
    else window.localStorage.setItem(KEY, 'off')
  } catch {
    // the choice just will not be remembered
  }
}
